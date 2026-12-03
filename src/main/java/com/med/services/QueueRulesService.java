package com.med.services;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.med.model.Activity;
import com.med.model.Card;
import com.med.model.Procedure;
import com.med.model.Talon;
import com.med.repository.TalonRepository;

/**
 * Procedure ordering rules, configured in the procedure card:
 *  - mustBeDoneBefore: if the patient has one of these procedures today and it is not finished yet,
 *    this procedure has to wait (e.g. shock-wave waits for cryo; vibro-platform waits for shock-wave).
 *  - notSameDay: these procedures can not be done on the same day as this one
 *    (e.g. electrotherapy and high-induction magnet).
 *  - days: minimal interval in days between two executions of the procedure
 *    (e.g. cryo + shock-wave not more often than once in 3 days).
 * Rules are always read from the current procedure, not from the copy stored in a talon.
 */
@Service
public class QueueRulesService {

    private static final List<Activity> FINISHED =
        Arrays.asList(Activity.EXECUTED, Activity.CANCELED, Activity.EXPIRED);

    @Autowired
    ProcedureService procedureService;

    @Autowired
    TalonRepository talonRepository;

    @Autowired
    QueueModeService queueModeService;

    /** Rules work only in the new queue logic; in the original logic everything below is switched off. */
    public boolean on() {
        return queueModeService.isNew();
    }

    private Card card(int procedureId) {
        Procedure procedure = procedureService.getProcedure(procedureId);
        return procedure == null ? null : procedure.getCard();
    }

    private static List<Integer> list(List<Integer> ids) {
        return ids == null ? Collections.emptyList() : ids;
    }

    private static int procId(Talon talon) {
        return talon.getProcedure() == null ? -1 : talon.getProcedure().getId();
    }

    private static boolean pending(Talon talon) {
        return !FINISHED.contains(talon.getActivity());
    }

    /**
     * A procedure that will really be done today: switched on by reception (green), invited or running.
     * Switched-off (red) procedures are not done today, so the rules do not wait for them.
     */
    private static boolean greenPending(Talon talon) {
        return talon.getActivity() == Activity.ACTIVE || talon.getActivity() == Activity.INVITED
            || talon.getActivity() == Activity.ON_PROCEDURE;
    }

    private static boolean doneOrRunning(Talon talon) {
        return talon.getActivity() == Activity.EXECUTED || talon.getActivity() == Activity.ON_PROCEDURE;
    }

    // ------------------------------------------------------------------ "one of the group"

    /** True if both procedures are in the same "one of" group (and are different procedures). */
    public boolean sameOneOfGroup(int a, int b) {
        if (a == b) return false;
        Card ca = card(a), cb = card(b);
        return ca != null && cb != null && ca.group() != null && ca.group().equals(cb.group());
    }

    /** Another procedure of the talon's group is already running or done today. */
    public boolean groupAlreadyChosen(Talon talon, List<Talon> dayTalons) {
        if (!on()) return false;
        return dayTalons.stream().anyMatch(o -> o != talon && (o.getId() == null || !o.getId().equals(talon.getId()))
            && sameOneOfGroup(procId(talon), procId(o)) && doneOrRunning(o));
    }

    /** Talons of the same group to switch off when "started" begins. */
    public List<Talon> siblingsToDeactivate(Talon started, List<Talon> dayTalons) {
        if (!on()) return new ArrayList<>();
        return dayTalons.stream()
            .filter(o -> o.getId() != null && !o.getId().equals(started.getId()))
            .filter(o -> sameOneOfGroup(procId(started), procId(o)))
            .filter(o -> o.getActivity() == Activity.ACTIVE || o.getActivity() == Activity.INVITED
                || o.getActivity() == Activity.TEMPORARY_NA)
            .collect(Collectors.toList());
    }

    /**
     * Advice only (the rules never forbid anything, reception and doctors decide):
     * returns the name of the procedure that is better done before this one, or null.
     * Only procedures switched on today (green) are taken into account.
     * dayTalons - all talons of the same patient for the same day.
     */
    public String getBlocker(Talon talon, List<Talon> dayTalons) {
        if (!on()) return null;
        Card card = card(procId(talon));
        if (card == null) return null;
        // "always last": waits while any other (not "last") procedure of the day is pending
        if (card.isLast()) {
            for (Talon other : dayTalons) {
                if (other.getId() != null && other.getId().equals(talon.getId())) continue;
                Card oc = card(procId(other));
                if (greenPending(other) && (oc == null || !oc.isLast())) return "усі інші процедури";
            }
        }
        for (Talon other : dayTalons) {
            if (other.getId() != null && other.getId().equals(talon.getId())) continue;
            int otherId = procId(other);
            if (list(card.getMustBeDoneBefore()).contains(otherId) && greenPending(other)) {
                return other.getProcedure().getName();
            }
            if (list(card.getNotSameDay()).contains(otherId) && doneOrRunning(other)) {
                return other.getProcedure().getName();
            }
        }
        return null;
    }

    public boolean isBlocked(Talon talon) {
        List<Talon> day = talonRepository.findByDateAndPatientId(talon.getDate(), talon.getPatientId());
        return getBlocker(talon, day) != null;
    }

    // ------------------------------------------------------------------ timing

    /** Estimated end of a started procedure, using the current procedure settings. */
    public java.time.LocalDateTime plannedEnd(Talon talon) {
        if (!on() || talon.getStart() == null) return null;   // original logic: no estimate
        Procedure procedure = procedureService.getProcedure(procId(talon));
        if (procedure == null) return null;
        int minutes = procedure.estimateMinutes(talon.getZones());
        // time of the procedure not filled in the procedure card: no estimate rather than a wrong one
        if (minutes <= 0) return null;
        return talon.getStart().plusMinutes(minutes);
    }

    // ------------------------------------------------------------------ capacity

    private boolean sameEquipment(Procedure a, int otherProcedureId) {
        if (a.getId() == otherProcedureId) return true;
        if (a.getEquipmentGroup() == null || a.getEquipmentGroup().trim().isEmpty()) return false;
        Procedure b = procedureService.getProcedure(otherProcedureId);
        return b != null && a.getEquipmentGroup().trim().equalsIgnoreCase(
            b.getEquipmentGroup() == null ? "" : b.getEquipmentGroup().trim());
    }

    /** Patients on procedure now on the machines of this procedure (incl. shared equipment group). */
    public long busy(Procedure procedure, List<Talon> talonsForToday) {
        return talonsForToday.stream()
            .filter(t -> t.getActivity() == Activity.ON_PROCEDURE)
            .filter(t -> sameEquipment(procedure, procId(t)))
            .count();
    }

    /** How many patients can be on this procedure at the same time right now. */
    public int capacity(Procedure procedure, List<Talon> talonsForToday) {
        int capacity = procedure.getNumber();
        if (procedure.getEquipmentGroup() != null && !procedure.getEquipmentGroup().trim().isEmpty()) {
            for (Procedure p : procedureService.getAll()) {
                if (sameEquipment(procedure, p.getId())) capacity = Math.max(capacity, p.getNumber());
            }
        }
        if (procedure.getCapacityLinkProcedureId() > 0 && procedure.getCapacityLinkThreshold() > 0) {
            long linked = talonsForToday.stream()
                .filter(t -> t.getActivity() == Activity.ON_PROCEDURE)
                .filter(t -> procId(t) == procedure.getCapacityLinkProcedureId())
                .count();
            if (linked >= procedure.getCapacityLinkThreshold()) capacity--;
        }
        return Math.max(capacity, 0);
    }

    public boolean isVacant(Procedure procedure, List<Talon> talonsForToday) {
        if (!on()) {   // original: patients on this procedure < number of places
            return talonsForToday.stream().filter(t -> procId(t) == procedure.getId())
                .filter(t -> t.getActivity() == Activity.ON_PROCEDURE).count() < procedure.getNumber();
        }
        return busy(procedure, talonsForToday) < capacity(procedure, talonsForToday);
    }

    /**
     * Some machines are limited in zones (e.g. a 2-channel electrotherapy unit: max 2 zones).
     * Patients with more zones can only use the other machines.
     * Returns false if setting "zones" for this talon would need a machine that is not free.
     */
    public boolean canHaveZones(Talon talon, int zones, List<Talon> talonsForToday) {
        if (!on()) return true;
        Procedure procedure = procedureService.getProcedure(procId(talon));
        if (procedure == null || procedure.getSmallUnits() <= 0
            || zones <= procedure.getSmallUnitMaxZones()) return true;
        long bigOthers = talonsForToday.stream()
            .filter(t -> t.getActivity() == Activity.ON_PROCEDURE)
            .filter(t -> procId(t) == procedure.getId())
            .filter(t -> t.getId() != null && !t.getId().equals(talon.getId()))
            .filter(t -> t.getZones() > procedure.getSmallUnitMaxZones())
            .count();
        return bigOthers < procedure.getNumber() - procedure.getSmallUnits();
    }

    /** Date of the last execution of the procedure by the patient before the given date, or null. */
    private LocalDate lastExecuted(String patientId, int procedureId, LocalDate before, int lookBackDays) {
        return talonRepository.findByPatientIdAndDateGreaterThan(patientId, before.minusDays(lookBackDays + 1))
            .stream()
            .filter(t -> procId(t) == procedureId)
            .filter(t -> t.getActivity() == Activity.EXECUTED)
            .filter(t -> t.getDate().isBefore(before))
            .map(Talon::getDate)
            .max(Comparator.naturalOrder()).orElse(null);
    }

    /**
     * Filters talons generated for one patient and one date by the "interval" and "not same day" rules.
     */
    public List<Talon> applyGenerationRules(List<Talon> talons, String patientId, LocalDate date) {
        if (!on()) return talons;
        List<Talon> result = new ArrayList<>();
        // 1. minimal interval in days
        for (Talon talon : talons) {
            Card card = card(procId(talon));
            int days = card == null ? 0 : card.getDays();
            if (days > 1) {
                LocalDate last = lastExecuted(patientId, procId(talon), date, days);
                if (last != null && ChronoUnit.DAYS.between(last, date) < days) continue;
            }
            result.add(talon);
        }
        // 2. not on the same day: keep the procedure that was done longer ago (alternation)
        List<Talon> removed = new ArrayList<>();
        for (Talon talon : result) {
            if (removed.contains(talon)) continue;
            Card card = card(procId(talon));
            if (card == null) continue;
            for (Talon other : result) {
                if (other == talon || removed.contains(other)) continue;
                if (!list(card.getNotSameDay()).contains(procId(other))) continue;
                LocalDate a = lastExecuted(patientId, procId(talon), date, 60);
                LocalDate b = lastExecuted(patientId, procId(other), date, 60);
                // never done is "older" than anything; on tie keep the first one
                boolean keepTalon = (a == null) || (b != null && !a.isAfter(b));
                removed.add(keepTalon ? other : talon);
                if (!keepTalon) break;
            }
        }
        return result.stream().filter(t -> !removed.contains(t)).collect(Collectors.toList());
    }
}
