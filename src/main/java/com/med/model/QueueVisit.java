package com.med.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Arrival of a patient in the centre on a day (first activation by reception) and the queue logic of that moment. */
@Document(collection = "queueVisit")
public class QueueVisit {

    @Id
    private String id;               // date + "_" + patientId
    private LocalDate date;
    private String patientId;
    private LocalDateTime arrivedAt;
    private String mode;             // OLD / NEW

    public QueueVisit() {}

    public QueueVisit(LocalDate date, String patientId, LocalDateTime arrivedAt, String mode) {
        this.id = date + "_" + patientId;
        this.date = date;
        this.patientId = patientId;
        this.arrivedAt = arrivedAt;
        this.mode = mode;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getPatientId() { return patientId; }
    public void setPatientId(String patientId) { this.patientId = patientId; }
    public LocalDateTime getArrivedAt() { return arrivedAt; }
    public void setArrivedAt(LocalDateTime arrivedAt) { this.arrivedAt = arrivedAt; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
}
