package com.med.services;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.med.model.Activity;
import com.med.model.QueueDayStat;
import com.med.model.QueueVisit;
import com.med.model.Talon;
import com.med.repository.QueueDayStatRepository;
import com.med.repository.QueueVisitRepository;
import com.med.repository.TalonRepository;

/**
 * Day-by-day comparison of the old and the new queue logic.
 * This version records the arrival of every patient (collection queueVisit) with the logic switched on
 * at that moment ("Загальні налаштування -> Логіка черги"). The original program records nothing,
 * so a day without records is a day of the original program (old logic).
 * The main comparable number is the stay from the first procedure to the end of the last one
 * (the original has no arrival time); the stay from activation is shown for the new days only.
 * It only records and reads data and never changes the work of the queue.
 */
@Service
public class QueueStatService {

    @Autowired
    QueueVisitRepository visitRepository;

    @Autowired
    QueueDayStatRepository statRepository;

    @Autowired
    TalonRepository talonRepository;

    public static final String NEW = "NEW";
    public static final String OLD = "OLD";
    public static final String MIXED = "MIXED";

    @Autowired
    QueueModeService queueModeService;

    /** Called when reception activates a patient: the first activation of the day is the arrival time. */
    public void recordArrival(String patientId) {
        if (patientId == null) return;
        try {
            LocalDate today = LocalDate.now();
            String id = today + "_" + patientId;
            if (!visitRepository.existsById(id)) {
                visitRepository.save(new QueueVisit(today, patientId, LocalDateTime.now(), queueModeService.modeName()));
            }
        } catch (Exception e) {
            // statistics must never break the work of reception
        }
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    /** Calculates (and stores) the statistics of a day. */
    public QueueDayStat calculate(LocalDate date) {
        List<Talon> talons = talonRepository.findByDate(date);
        Map<String, QueueVisit> visits = visitRepository.findByDate(date).stream()
            .collect(Collectors.toMap(QueueVisit::getPatientId, v -> v, (a, b) -> a));

        Map<String, List<Talon>> byPatient = talons.stream()
            .filter(t -> t.getActivity() == Activity.EXECUTED && t.getStart() != null && t.getExecutionTime() != null)
            .filter(t -> t.getPatientId() != null && !t.getExecutionTime().isBefore(t.getStart()))
            .collect(Collectors.groupingBy(Talon::getPatientId));

        double sumArrival = 0, sumFirst = 0, sumWait = 0;
        int withArrival = 0, n = 0;
        List<QueueVisit> counted = new ArrayList<>();
        LocalDateTime lastEnd = null;
        for (Map.Entry<String, List<Talon>> e : byPatient.entrySet()) {
            List<Talon> list = new ArrayList<>(e.getValue());
            list.sort(Comparator.comparing(Talon::getStart));
            LocalDateTime first = list.get(0).getStart();
            LocalDateTime end = list.stream().map(Talon::getExecutionTime).max(Comparator.naturalOrder()).get();
            long fromFirst = Duration.between(first, end).toMinutes();
            if (fromFirst > 12 * 60) continue;   // broken data (procedure left open overnight)
            n++;
            sumFirst += fromFirst;
            QueueVisit v = visits.get(e.getKey());
            boolean arrivalKnown = v != null && v.getArrivedAt() != null && !v.getArrivedAt().isAfter(first)
                && Duration.between(v.getArrivedAt(), first).toMinutes() <= 6 * 60;
            LocalDateTime arrival = arrivalKnown ? v.getArrivedAt() : first;
            if (arrivalKnown) withArrival++;
            if (v != null) counted.add(v);
            sumArrival += Duration.between(arrival, end).toMinutes();
            long wait = 0;
            LocalDateTime prevEnd = list.get(0).getExecutionTime();
            for (int i = 1; i < list.size(); i++) {
                long w = Duration.between(prevEnd, list.get(i).getStart()).toMinutes();
                if (w > 0) wait += w;
                if (list.get(i).getExecutionTime().isAfter(prevEnd)) prevEnd = list.get(i).getExecutionTime();
            }
            sumWait += wait;
            if (lastEnd == null || end.isAfter(lastEnd)) lastEnd = end;
        }

        // logic of the day: what was switched on when the counted patients arrived;
        // no records at all - the original program worked that day (old logic)
        Map<String, Long> modes = (counted.isEmpty() ? new ArrayList<>(visits.values()) : counted).stream()
            .filter(v -> v.getMode() != null)
            .collect(Collectors.groupingBy(QueueVisit::getMode, Collectors.counting()));
        String mode;
        if (modes.isEmpty()) mode = OLD;
        else if (modes.size() == 1) mode = modes.keySet().iterator().next();
        else {
            long total = modes.values().stream().mapToLong(Long::longValue).sum();
            Map.Entry<String, Long> top = modes.entrySet().stream().max(Map.Entry.comparingByValue()).get();
            mode = top.getValue() * 10 >= total * 9 ? top.getKey() : MIXED;   // switched during the day
        }

        QueueDayStat s = new QueueDayStat();
        s.setId(date.toString());
        s.setDate(date);
        s.setMode(mode);
        s.setPatients(n);
        s.setPatientsWithArrival(withArrival);
        s.setAvgStayFromArrival(n == 0 ? 0 : round1(sumArrival / n));
        s.setAvgStayFromFirstProcedure(n == 0 ? 0 : round1(sumFirst / n));
        s.setAvgWaitBetween(n == 0 ? 0 : round1(sumWait / n));
        s.setLastEnd(lastEnd == null ? "" : lastEnd.format(DateTimeFormatter.ofPattern("HH:mm")));
        s.setCalculatedAt(LocalDateTime.now());
        return statRepository.save(s);
    }

    /** Every evening the day is calculated and stored. */
    @Scheduled(cron = "0 30 20 * * *")
    public void calculateToday() {
        try {
            calculate(LocalDate.now());
        } catch (Exception e) {
            // will be recalculated when the report is opened
        }
    }

    /** Days of the period (today recalculated live) and the average of the daily averages per logic. */
    public Map<String, Object> report(LocalDate from, LocalDate to) {
        List<QueueDayStat> days = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (LocalDate d = from; !d.isAfter(to) && !d.isAfter(today); d = d.plusDays(1)) {
            QueueDayStat s = d.equals(today) ? null : statRepository.findById(d.toString()).orElse(null);
            // a day stored before its end (e.g. the report was opened during the day) is recalculated
            if (s != null && (s.getCalculatedAt() == null || s.getCalculatedAt().isBefore(d.atTime(20, 0)))) s = null;
            if (s == null) s = calculate(d);
            if (s.getPatients() > 0) days.add(s);
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        for (String m : new String[] {"OLD", "NEW"}) {
            List<QueueDayStat> list = days.stream().filter(s -> m.equals(s.getMode())).collect(Collectors.toList());
            Map<String, Object> r = new HashMap<>();
            r.put("days", list.size());
            // from activation: only days with recorded arrival times (the new logic)
            r.put("avgStayFromArrival", round1(list.stream().filter(s -> s.getPatientsWithArrival() > 0)
                .mapToDouble(QueueDayStat::getAvgStayFromArrival).average().orElse(0)));
            r.put("avgStayFromFirstProcedure", round1(list.stream().mapToDouble(QueueDayStat::getAvgStayFromFirstProcedure).average().orElse(0)));
            r.put("avgWaitBetween", round1(list.stream().mapToDouble(QueueDayStat::getAvgWaitBetween).average().orElse(0)));
            r.put("avgPatients", round1(list.stream().mapToInt(QueueDayStat::getPatients).average().orElse(0)));
            summary.put(m, r);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", days);
        out.put("summary", summary);
        out.put("currentMode", queueModeService.modeName());
        return out;
    }
}
