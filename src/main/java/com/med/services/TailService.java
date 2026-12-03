package com.med.services;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.med.model.Activity;
import com.med.model.Patient;
import com.med.model.Tail;
import com.med.model.Talon;

@Service
public class TailService {

    private HashMap<Integer, Boolean> semafor = new HashMap<Integer, Boolean>();

    @Autowired
    ProcedureService procedureService;

    @Autowired
    PatientService patientService;

    @Autowired
    TalonService talonService;

    @Autowired
    UserService userService;

    @Autowired
    QueueRulesService queueRulesService;

    @Autowired
    DispatcherService dispatcherService;

    @Autowired
    SettingsService settingsService;

    @PostConstruct
    void init() {
        procedureService.getAll().stream().forEach(pr -> semafor.put(pr.getId(), false));
    }

    public void refreshProcedures() {
        procedureService.getAll().stream().forEach(pr -> semafor.put(pr.getId(), false));

    }

    public HashMap<Integer, Boolean> setAllSemafors(List<Talon> talonsForToday) {
	    // Iterate over all procedures (not only those known at startup),
	    // so procedures created while the server runs get a signal too.
	    procedureService.getAll().stream().forEach(procedure -> {
	    	// capacity rules: shared equipment, linked machines (see QueueRulesService)
	    	semafor.put(procedure.getId(), queueRulesService.isVacant(procedure, talonsForToday));
		});
	    return semafor;
    }

    public void setSemaforSignal(int procedureId, boolean signal) {
        this.semafor.put(procedureId, signal);
    }

    public boolean getSemaforSignal(int procedureId) {
        Boolean signal = this.semafor.get(procedureId);
        if (signal == null) {
            // procedure was added after startup - calculate its signal now
            this.setAllSemafors(talonService.getTalonsForToday());
            signal = this.semafor.get(procedureId);
        }
        return signal != null && signal;
    }

    public Tail getTail(int procedureId) {
        List<Tail> tails = this.getTails();
        return (tails == null) ? null 
        		: tails.stream().filter(tail -> tail.getProcedureId() == procedureId).findFirst().orElse(null);
    }

    // Form the procedures queues with patients, who are active and on this procedure
    public List<Tail> getTails() {

        List<Talon> talonsForToday = talonService.getTalonsForToday();
  //      List<Talon> preProcessedTalons = this.getPreprocessedTalons(talonsForToday);
//        List<Tail> tails = preProcessedTalons.stream().filter(talon ->
        // recalculate vacancy first, so the queues show the current state (not the previous call's)
        this.setAllSemafors(talonsForToday);

        // ordering rules are advice only: every patient is visible in all his queues
        // (the automatic dispatcher below puts the recommended patients first)
        List<Talon> allowed = talonsForToday;

        List<Tail> tails = allowed.stream().filter(talon ->
            talon.getActivity().equals(Activity.ACTIVE)
         || talon.getActivity().equals(Activity.ON_PROCEDURE)
         || talon.getActivity().equals(Activity.INVITED) )
            .collect(Collectors.groupingBy(Talon::getProcedure)).entrySet().stream()
            .filter(tail -> tail.getKey() != null)
                .map(tail -> new Tail(
                tail.getKey().getId(),
                tail.getKey().getName(),
                tail.getKey().getProcedureType(),
                talonService.toPatientList(tail.getValue()).stream()
                	.filter(patient -> patient.getDelta() != null)
                    .sorted(
                        ( Comparator.comparing(Patient::getActivityLevel)
                              // priority: new logic - "Бізнес" first, other statuses equal;
                              // original logic - status weight (Іноземець > ВІП > Бізнес > ...)
                              .thenComparing(patient -> queueRulesService.on()
                                  ? (patient.getStatus() == com.med.model.Status.BUSINESS ? 1 : 0)
                                  : patient.getStatusLevel())
                              .thenComparing(Patient::getDelta) ).reversed()
                ).collect(Collectors.toList()),
                getSemaforSignal(tail.getKey().getId())
            ) ).collect(Collectors.toList());

        this.setAllSemafors(talonsForToday);

        // advice for doctors: "краще після: ..." (the rules never forbid anything)
        java.util.Map<String, List<Talon>> byPatient = talonsForToday.stream()
            .collect(Collectors.groupingBy(Talon::getPatientId));
        tails.forEach(tail -> tail.getPatients().forEach(p -> {
            if (p.getTalon() != null && p.getTalon().getActivity() == Activity.ACTIVE)
                p.getTalon().setWaitingFor(queueRulesService.getBlocker(p.getTalon(),
                    byPatient.getOrDefault(p.getId(), java.util.Collections.emptyList())));
        }));

        // automatic dispatcher: patients for whom this procedure is the recommended next one go first
        // (in planned order); on procedure and manually invited (blue arrow) patients always stay on top
        if (queueRulesService.on() && settingsService.get().isAutoDispatchOn()) {
            DispatcherService.DayPlan plan = dispatcherService.planTodayCached();
            java.util.Map<String, DispatcherService.Step> next = new java.util.HashMap<>();
            plan.patients.forEach(p -> { if (p.next != null) next.put(p.patientId, p.next); });
            // advice: a patient who had better do another procedure first goes to the end of this queue
            // (he stays visible and any doctor can take him)
            tails.forEach(tail -> {
                List<Patient> sorted = new java.util.ArrayList<>(tail.getPatients());
                sorted.sort(Comparator
                    .comparing((Patient p) -> -p.getActivityLevel())   // ON_PROCEDURE, INVITED, ACTIVE
                    .thenComparing(p -> {
                        DispatcherService.Step s = next.get(p.getId());
                        return (s != null && s.procedureId == tail.getProcedureId()) ? 0 : 1;
                    })
                    .thenComparing(p -> p.getTalon() != null && p.getTalon().getWaitingFor() != null ? 1 : 0)
                    .thenComparing(p -> {
                        DispatcherService.Step s = next.get(p.getId());
                        return (s != null && s.procedureId == tail.getProcedureId())
                            ? s.start : java.time.LocalDateTime.MAX;
                    }));
                tail.setPatients(sorted);
            });
        }
        
        ///////////////////// extract ON_PROCEDURE patients from another tails
        List<Talon> talonsOnProcedure = talonsForToday.stream()
            .filter(talon -> (talon.getActivity().equals(Activity.ON_PROCEDURE)
            		|| talon.getActivity().equals(Activity.INVITED) ) )
            .collect(Collectors.toList());

        talonsOnProcedure.stream().forEach(talon -> {
            Patient patient = patientService.getPatient(talon.getPatientId());
            tails.stream().forEach(tail -> {
                if (tail.getProcedureId() != talon.getProcedure().getId()
            		&& tail.getPatients().contains(patient)) {
                    tail.getPatients().remove(patient);
                }
            });
        });
        return tails;
    }

    public Patient getFirstPatient(int procedureId) {
        Tail tail = this.getTail(procedureId);
        if (tail == null) return null;

        Patient patient = tail.getPatients().stream().findFirst().orElse(null);
        if (patient == null) return null;

        if (patient.getActivity().equals(Activity.ON_PROCEDURE)) {
            Talon talon = patient.getTalons().stream()
                .filter(t -> t.getActivity().equals(Activity.ON_PROCEDURE))
                .findFirst().orElse(null);
            if (talon == null) return null;
            if (talon.getDoctor().getId() == userService.getCurrentUserInfo().getId()) return patient;
        }
        if (tail.isVacant()) return patient;
        return null;
    }

    //--------------------------------------------------------------------------------------------
//--------------------------- 21 Dec
    private List<Talon> getPreprocessedTalons(List<Talon> list) {

        // these talons are the last ones for today of all the patients
        //это все талоны на последнюю у пациента процедуру в этот день
        List<Talon> lastOnes = list.stream()
                .filter(talon -> talon.getActivity().equals(Activity.ACTIVE))
                .filter(talon -> talon.getProcedure().getId() != 2)
                .collect(Collectors.groupingBy(Talon::getPatientId))
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().size() == 1)
                .map(entry -> entry.getValue())
                .flatMap(List::stream)
             //   .forEach(talon -> talon.setActivity(Activity.INVITED))
                .collect(Collectors.toList());
        list.forEach(talon
                        -> {
                            if (lastOnes.contains(talon)){
                           //   System.out.println("-------------  LUCKY GUY ---------------");
                              talon.setActivity(Activity.INVITED);
                           }
        });

        return  list;
    }

}
