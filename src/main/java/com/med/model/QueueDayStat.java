package com.med.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Daily result for comparing the original and the new queue logic. */
@Document(collection = "queueDayStat")
public class QueueDayStat {

    @Id
    private String id;                    // date (yyyy-MM-dd)
    private LocalDate date;
    private String mode;                  // OLD / NEW / MIXED / UNKNOWN
    private int patients;                 // patients with at least one finished procedure
    private int patientsWithArrival;      // of them: with a recorded arrival (activation) time
    private double avgStayFromArrival;    // minutes: arrival (activation) -> end of the last procedure (main)
    private double avgStayFromFirstProcedure; // minutes: start of the first -> end of the last procedure
    private double avgWaitBetween;        // minutes waited between procedures, per patient
    private String lastEnd;               // HH:mm, end of the last procedure of the day
    private LocalDateTime calculatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public int getPatients() { return patients; }
    public void setPatients(int patients) { this.patients = patients; }
    public int getPatientsWithArrival() { return patientsWithArrival; }
    public void setPatientsWithArrival(int n) { this.patientsWithArrival = n; }
    public double getAvgStayFromArrival() { return avgStayFromArrival; }
    public void setAvgStayFromArrival(double v) { this.avgStayFromArrival = v; }
    public double getAvgStayFromFirstProcedure() { return avgStayFromFirstProcedure; }
    public void setAvgStayFromFirstProcedure(double v) { this.avgStayFromFirstProcedure = v; }
    public double getAvgWaitBetween() { return avgWaitBetween; }
    public void setAvgWaitBetween(double v) { this.avgWaitBetween = v; }
    public String getLastEnd() { return lastEnd; }
    public void setLastEnd(String lastEnd) { this.lastEnd = lastEnd; }
    public LocalDateTime getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(LocalDateTime calculatedAt) { this.calculatedAt = calculatedAt; }
}
