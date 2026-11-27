package com.med.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.med.model.Activity;
import com.med.model.Card;
import com.med.model.Patient;
import com.med.model.Procedure;
import com.med.model.Status;
import com.med.model.Talon;
import com.med.repository.TalonRepository;

/**
 * Dispatcher: simulates the rest of the day and recommends to every patient
 * the next procedure where he can start the earliest, respecting ordering rules
 * (QueueRulesService) and machine capacity. Advisory only: it does not change queues.
 *
 * Model (greedy simulation):
 *  - every procedure (or equipment group) has N machines; a machine is free now
 *    or at the planned end of the patient on it;
 *  - a patient is free now, or at the planned end of his current procedure;
 *  - repeatedly the patient who is free first (Бізнес first, then the one waiting longer)
 *    takes the allowed procedure with the earliest possible start;
 *  - duration = zones x minutes per zone (zones from the last time the patient had it, else 1)
 *    or fixed duration, plus preparation time.
 */
@Service
public class DispatcherService {

    private static final List<Activity> FINISHED =
        Arrays.asList(Activity.EXECUTED, Activity.CANCELED, Activity.EXPIRED);

    @Autowired
    TalonRepository talonRepository;

    @Autowired
    ProcedureService procedureService;

    @Autowired
    PatientService patientService;

    @Autowired
    QueueRulesService queueRulesService;

    // ------------------------------------------------------------------ result DTOs

    public static class Step {
        public int procedureId;
        public String procedureName;
        public int cabinet;
        public LocalDateTime start;
        public LocalDateTime end;
        public int ahead;          // patients planned on the same machines before this one
        public boolean blockedNow; // has to wait for another procedure of the patient right now
    }

    public static class PatientPlan {
        public String patientId;
        public String shortName;     // "Прізвище І."
        public boolean business;
        public Step current;         // procedure the patient is on now (if any)
        public Step next;            // recommended next procedure
        public List<Step> plan = new ArrayList<>();
        public LocalDateTime finish; // estimated end of all procedures today
    }

    public static class DayPlan {
        public LocalDateTime calculatedAt;
        /** which queue logic is switched on (the front shows the new features only for the new one) */
        public boolean newQueue;
        public List<PatientPlan> patients = new ArrayList<>();
        /** procedureId -> planned patients in order (for doctors) */
        public Map<Integer, List<Map<String, Object>>> procedures = new LinkedHashMap<>();
    }

    // ------------------------------------------------------------------ helpers

    private static int procId(Talon t) {
        return t.getProcedure() == null ? -1 : t.getProcedure().getId();
    }

    public static String shortName(String fullName) {
        if (fullName == null) return "";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return "";
        return parts.length > 1 ? parts[0] + " " + parts[1].substring(0, 1) + "." : parts[0];
    }

    private String poolKey(Procedure p) {
        String g = p.getEquipmentGroup();
        return (g == null || g.trim().isEmpty()) ? "p" + p.getId() : "g" + g.trim().toLowerCase();
    }

    /** Zones the patient usually has on this procedure: from the last executed talon, else 1. */
    private int typicalZones(List<Talon> history, int procedureId) {
        return history.stream()
            .filter(t -> procId(t) == procedureId && t.getActivity() == Activity.EXECUTED)
            .max(Comparator.comparing(Talon::getDate))
            .map(t -> Math.max(t.getZones(), 1)).orElse(1);
    }

    private static LocalDateTime max(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    // ------------------------------------------------------------------ simulation

    private volatile DayPlan cached;
    private volatile long cachedAt;

    /** Same as planToday(), reused for 3 seconds (queues are requested many times per page). */
    public DayPlan planTodayCached() {
        long now = System.currentTimeMillis();
        DayPlan c = cached;
        if (c != null && now - cachedAt < 3000) return c;
        c = planToday();
        cached = c; cachedAt = now;
        return c;
    }

    /** Drop the cached plan (after start / finish / activation). */
    public void invalidate() {
        cached = null;
    }

    public DayPlan planToday() {
        if (!queueRulesService.on()) {   // original queue logic: no plan, no hints
            DayPlan empty = new DayPlan();
            empty.calculatedAt = LocalDateTime.now();
            empty.newQueue = false;
            return empty;
        }
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        List<Talon> today = talonRepository.findByDate(LocalDate.now());
        Map<Integer, Procedure> procedures = procedureService.getAll().stream()
            .collect(Collectors.toMap(Procedure::getId, p -> p, (a, b) -> a));

        // machine pools: key -> free times of every machine
        Map<String, List<LocalDateTime>> pools = new HashMap<>();
        Map<String, Integer> poolAhead = new HashMap<>();
        for (Procedure p : procedures.values()) {
            String key = poolKey(p);
            int capacity = queueRulesService.capacity(p, today);
            List<LocalDateTime> machines = pools.computeIfAbsent(key, k -> new ArrayList<>());
            while (machines.size() < capacity) machines.add(now);
        }

        Map<String, List<Talon>> byPatient = today.stream()
            .collect(Collectors.groupingBy(Talon::getPatientId));

        class Sim {
            Patient patient;
            PatientPlan plan = new PatientPlan();
            LocalDateTime freeAt;
            List<Talon> remaining = new ArrayList<>();
            Set<Integer> pendingIds = new HashSet<>();   // procedures not done yet (for rules)
            Set<Integer> doneIds = new HashSet<>();      // done/running/planned (for "not same day")
            List<Talon> history;
            Integer invitedProcedure;                    // blue arrow: must go there first
        }

        List<Sim> sims = new ArrayList<>();
        for (Map.Entry<String, List<Talon>> e : byPatient.entrySet()) {
            List<Talon> talons = e.getValue();
            boolean present = talons.stream().anyMatch(t -> t.getActivity() == Activity.ACTIVE
                || t.getActivity() == Activity.INVITED || t.getActivity() == Activity.ON_PROCEDURE);
            if (!present) continue;
            Patient patient = patientService.getPatient(e.getKey());
            if (patient == null) continue;

            Sim s = new Sim();
            s.patient = patient;
            s.plan.patientId = patient.getId();
            s.plan.shortName = shortName(patient.getPerson() == null ? null : patient.getPerson().getFullName());
            s.plan.business = patient.getStatus() == Status.BUSINESS;
            s.freeAt = now;
            s.history = talonRepository.findByPatientIdAndDateGreaterThan(patient.getId(), LocalDate.now().minusDays(60));

            for (Talon t : talons) {
                Procedure p = procedures.get(procId(t));
                if (p == null) continue;
                if (t.getActivity() == Activity.ON_PROCEDURE) {
                    LocalDateTime end = t.getPlannedEnd() != null ? t.getPlannedEnd()
                        : (t.getStart() != null ? t.getStart() : now).plusMinutes(p.estimateMinutes(Math.max(t.getZones(), 1)));
                    if (end.isBefore(now)) end = now.plusMinutes(1);
                    Step cur = new Step();
                    cur.procedureId = p.getId(); cur.procedureName = p.getName(); cur.cabinet = p.getCabinet();
                    cur.start = t.getStart(); cur.end = end;
                    s.plan.current = cur;
                    s.freeAt = max(s.freeAt, end);
                    s.doneIds.add(p.getId());
                    // the machine he occupies is busy until "end"
                    List<LocalDateTime> machines = pools.get(poolKey(p));
                    if (machines != null && !machines.isEmpty()) {
                        machines.sort(Comparator.naturalOrder());
                        int idx = 0;
                        while (idx < machines.size() - 1 && machines.get(idx).isAfter(now)) idx++;
                        machines.set(idx, max(machines.get(idx), end));
                    }
                } else if (t.getActivity() == Activity.EXECUTED) {
                    s.doneIds.add(p.getId());
                } else if (t.getActivity() == Activity.ACTIVE || t.getActivity() == Activity.INVITED) {
                    s.remaining.add(t);
                    s.pendingIds.add(p.getId());
                    if (t.getActivity() == Activity.INVITED) s.invitedProcedure = p.getId();
                } else if (t.getActivity() == Activity.NON_ACTIVE || t.getActivity() == Activity.TEMPORARY_NA) {
                    // not active yet, but still blocks procedures that must wait for it
                    // (except switched-off siblings of a chosen "one of" group)
                    if (!queueRulesService.groupAlreadyChosen(t, talons)) s.pendingIds.add(p.getId());
                }
            }
            sims.add(s);
        }

        // greedy: always serve the patient who is free first (Бізнес first on ties, then waiting longer)
        Comparator<Sim> order = Comparator
            .comparing((Sim s) -> s.freeAt)
            .thenComparing(s -> s.plan.business ? 0 : 1)
            .thenComparing(s -> s.patient.getLastActivity() == null ? now : s.patient.getLastActivity());

        List<Sim> active = new ArrayList<>(sims);
        int guard = 0;
        while (!active.isEmpty() && guard++ < 5000) {
            active.sort(order);
            Sim s = active.get(0);
            Talon best = null; LocalDateTime bestStart = null; int bestScore = Integer.MIN_VALUE;
            for (Talon t : s.remaining) {
                Procedure p = procedures.get(procId(t));
                Card card = p.getCard();
                // ordering rules in the simulated state
                boolean waits = card != null && card.getMustBeDoneBefore() != null
                    && card.getMustBeDoneBefore().stream().anyMatch(id -> id != p.getId() && s.pendingIds.contains(id));
                boolean sameDay = card != null && card.getNotSameDay() != null
                    && card.getNotSameDay().stream().anyMatch(s.doneIds::contains);
                // "always last": only when nothing else is pending
                boolean notLastYet = card != null && card.isLast() && s.pendingIds.stream().anyMatch(id -> {
                    Procedure op = procedures.get(id);
                    return id != p.getId() && (op == null || op.getCard() == null || !op.getCard().isLast());
                });
                if (waits || sameDay || notLastYet) continue;
                if (s.invitedProcedure != null && s.invitedProcedure != p.getId()) continue;
                List<LocalDateTime> machines = pools.get(poolKey(p));
                if (machines == null || machines.isEmpty()) continue;
                LocalDateTime machineFree = machines.stream().min(Comparator.naturalOrder()).get();
                LocalDateTime start = max(s.freeAt, machineFree);
                // tie-breakers: procedures that unlock others, then procedures with more machines
                int unlocks = (int) s.remaining.stream().filter(o -> {
                    Card c = procedures.get(procId(o)).getCard();
                    return c != null && c.getMustBeDoneBefore() != null && c.getMustBeDoneBefore().contains(p.getId());
                }).count();
                int score = unlocks * 10 + machines.size();
                // earliest start wins; within 2 minutes the higher score wins
                boolean better;
                if (best == null) better = true;
                else if (start.isBefore(bestStart.minusMinutes(2))) better = true;
                else if (start.isAfter(bestStart.plusMinutes(2))) better = false;
                else better = score > bestScore || (score == bestScore && start.isBefore(bestStart));
                if (better) { best = t; bestStart = start; bestScore = score; }
            }
            if (best == null) { active.remove(s); continue; }

            Procedure p = procedures.get(procId(best));
            List<LocalDateTime> machines = pools.get(poolKey(p));
            machines.sort(Comparator.naturalOrder());
            int zones = typicalZones(s.history, p.getId());
            LocalDateTime end = bestStart.plusMinutes(Math.max(p.estimateMinutes(zones), 1));
            machines.set(0, end);

            Step step = new Step();
            step.procedureId = p.getId(); step.procedureName = p.getName(); step.cabinet = p.getCabinet();
            step.start = bestStart; step.end = end;
            String key = poolKey(p);
            step.ahead = poolAhead.getOrDefault(key, 0);
            poolAhead.put(key, step.ahead + 1);
            step.blockedNow = queueRulesService.getBlocker(best, byPatient.get(s.patient.getId())) != null;
            s.plan.plan.add(step);
            if (s.plan.next == null) s.plan.next = step;

            s.freeAt = end;
            s.remaining.remove(best);
            s.pendingIds.remove(p.getId());
            // "one of the group": the other procedures of the group are not needed today
            final int chosen = p.getId();
            s.remaining.removeIf(o -> queueRulesService.sameOneOfGroup(chosen, procId(o)));
            s.pendingIds.removeIf(id -> queueRulesService.sameOneOfGroup(chosen, id));
            s.doneIds.add(p.getId());
            s.invitedProcedure = null;
            if (s.remaining.isEmpty()) active.remove(s);
        }

        DayPlan day = new DayPlan();
        day.newQueue = true;
        day.calculatedAt = now;
        for (Sim s : sims) {
            s.plan.finish = s.plan.plan.isEmpty()
                ? (s.plan.current != null ? s.plan.current.end : null)
                : s.plan.plan.get(s.plan.plan.size() - 1).end;
            day.patients.add(s.plan);
            for (Step st : s.plan.plan) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("patientId", s.plan.patientId);
                row.put("shortName", s.plan.shortName);
                row.put("start", st.start);
                row.put("business", s.plan.business);
                row.put("next", st == s.plan.next);
                day.procedures.computeIfAbsent(st.procedureId, k -> new ArrayList<>()).add(row);
            }
        }
        day.procedures.values().forEach(list ->
            list.sort(Comparator.comparing(r -> (LocalDateTime) r.get("start"))));
        return day;
    }
}
