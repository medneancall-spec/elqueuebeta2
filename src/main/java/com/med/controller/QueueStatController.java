package com.med.controller;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.med.model.QueueDayStat;
import com.med.services.QueueStatService;

/** Comparison of the original and the new queue logic day by day. */
@RestController
@RequestMapping("/api/statistic/queue-modes")
@CrossOrigin("*")
public class QueueStatController {

    @Autowired
    QueueStatService service;

    @GetMapping("/{from}/{to}")
    public Map<String, Object> report(@PathVariable String from, @PathVariable String to) {
        return service.report(LocalDate.parse(from), LocalDate.parse(to));
    }

    @GetMapping("/recalculate/{date}")
    public QueueDayStat recalculate(@PathVariable String date) {
        return service.calculate(LocalDate.parse(date));
    }
}
