package com.med.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.med.services.DispatcherService;

/** Advisory day plan: recommended next procedure for every patient, for reception and doctors. */
@RestController
@RequestMapping("/api/dispatcher")
@CrossOrigin("*")
public class DispatcherController {

    @Autowired
    DispatcherService service;

    @GetMapping("/today")
    public DispatcherService.DayPlan today() {
        return service.planToday();
    }
}
