package com.med.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "procedure")
public class Procedure {
	
    @Id
    private int id;
    private String name;
    private int cabinet;
    private Boolean freeChoice = false;
    @JsonProperty("FOREIGN")
    private int FOREIGN;
    @JsonProperty("VIP")
    private int VIP;
    @JsonProperty("BUSINESS")
    private int BUSINESS;
    @JsonProperty("ALL_INCLUSIVE")
    private int ALL_INCLUSIVE;
    @JsonProperty("SOCIAL")
    private int SOCIAL;
    @JsonProperty("MILITARY")
    private int MILITARY;
    private int percent;
    private boolean zoned;
    private int number;
    private Card card;
    private ProcedureType procedureType;
    // Timing data for queue planning (minutes)
    private int minutesPerZone;  // for zoned procedures: time of one zone
    private int duration;        // for non-zoned procedures: whole procedure time
    private int prepTime;        // preparation / cleaning between patients
    private Boolean fixedDuration; // zoned, but the time does not depend on the zones (e.g. electro: all zones at once)
    // Equipment / capacity data for queue planning
    private String equipmentGroup;       // procedures with the same group share the same machines:
                                         // occupancy is summed, capacity = max "number" in the group
    private int capacityLinkProcedureId; // capacity is reduced by 1 while that procedure ...
    private int capacityLinkThreshold;   // ... has at least this many patients on procedure
    private int smallUnits;              // how many of the machines are limited in zones ...
    private int smallUnitMaxZones;       // ... to this number of zones per patient
    // status: inactive procedures are kept for history/statistics but can not be assigned anymore
    private Boolean active;
    @Transient
    private int today;

    public boolean isActive() { return !Boolean.FALSE.equals(active); }
    public void setActive(Boolean active) { this.active = active; }

    public String getEquipmentGroup() { return equipmentGroup; }
    public void setEquipmentGroup(String equipmentGroup) { this.equipmentGroup = equipmentGroup; }
    public int getCapacityLinkProcedureId() { return capacityLinkProcedureId; }
    public void setCapacityLinkProcedureId(int id) { this.capacityLinkProcedureId = id; }
    public int getCapacityLinkThreshold() { return capacityLinkThreshold; }
    public void setCapacityLinkThreshold(int threshold) { this.capacityLinkThreshold = threshold; }
    public int getSmallUnits() { return smallUnits; }
    public void setSmallUnits(int smallUnits) { this.smallUnits = smallUnits; }
    public int getSmallUnitMaxZones() { return smallUnitMaxZones; }
    public void setSmallUnitMaxZones(int smallUnitMaxZones) { this.smallUnitMaxZones = smallUnitMaxZones; }

    public int getMinutesPerZone() {
        return minutesPerZone;
    }

    public void setMinutesPerZone(int minutesPerZone) {
        this.minutesPerZone = minutesPerZone;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public int getPrepTime() {
        return prepTime;
    }

    public void setPrepTime(int prepTime) {
        this.prepTime = prepTime;
    }

    /** Estimated busy time of the cabinet for one patient, minutes. */
    public Boolean getFixedDuration() {
        return fixedDuration;
    }

    public void setFixedDuration(Boolean fixedDuration) {
        this.fixedDuration = fixedDuration;
    }

    public int estimateMinutes(int zones) {
        boolean perZone = zoned && !Boolean.TRUE.equals(fixedDuration);
        int work = perZone ? minutesPerZone * Math.max(zones, 1) : duration;
        return work + prepTime;
    }

    public Procedure() {}

    public Procedure(int id, String name, int cabinet, int FOREIGN, int VIP,
    		int BUSINESS, int ALL_INCLUSIVE, int SOCIAL, boolean zoned, Card card) {
        this.id = id;
        this.name = name;
        this.cabinet = cabinet;
        this.FOREIGN = FOREIGN;
        this.VIP = VIP;
        this.BUSINESS = BUSINESS;
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
        this.SOCIAL = SOCIAL;
        this.zoned = zoned;
        this.card = card;
    }

    public Procedure(String name, int cabinet, int FOREIGN, int VIP,
    		int BUSINESS, int ALL_INCLUSIVE, int SOCIAL, boolean zoned, int number, Card card) {
        this.name = name;
        this.cabinet = cabinet;
        this.FOREIGN = FOREIGN;
        this.VIP = VIP;
        this.BUSINESS = BUSINESS;
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
        this.SOCIAL = SOCIAL;
        this.zoned = zoned;
        this.number = number;
        this.card = card;
    }

    public Procedure(String name, int cabinet, int FOREIGN, int VIP,
    		int BUSINESS, int ALL_INCLUSIVE, int SOCIAL, boolean zoned, Card card) {
        this.name = name;
        this.cabinet = cabinet;
        this.FOREIGN = FOREIGN;
        this.VIP = VIP;
        this.BUSINESS = BUSINESS;
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
        this.SOCIAL = SOCIAL;
        this.zoned = zoned;
        this.card = card;
    }

    public Procedure(String name, int cabinet, int FOREIGN, int VIP,
    		int BUSINESS, int ALL_INCLUSIVE, int SOCIAL, boolean zoned) {
        this.name = name;
        this.cabinet = cabinet;
        this.FOREIGN = FOREIGN;
        this.VIP = VIP;
        this.BUSINESS = BUSINESS;
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
        this.SOCIAL = SOCIAL;
        this.zoned = zoned;
    }

    public Procedure(String name, int cabinet, int FOREIGN, int VIP,
    		int BUSINESS, int ALL_INCLUSIVE, int SOCIAL, boolean zoned,
    		int number, Card card, ProcedureType procedureType) {
        this.name = name;
        this.cabinet = cabinet;
        this.FOREIGN = FOREIGN;
        this.VIP = VIP;
        this.BUSINESS = BUSINESS;
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
        this.SOCIAL = SOCIAL;
        this.zoned = zoned;
        this.number = number;
        this.card = card;
        this.procedureType = procedureType;
    }

    public Procedure(String name, int cabinet, Boolean freeChoice, int FOREIGN, int VIP,
    		int BUSINESS, int ALL_INCLUSIVE, int SOCIAL, int percent, boolean zoned,
    		int number, Card card, ProcedureType procedureType, int today) {
        this.name = name;
        this.cabinet = cabinet;
        this.freeChoice = freeChoice;
        this.FOREIGN = FOREIGN;
        this.VIP = VIP;
        this.BUSINESS = BUSINESS;
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
        this.SOCIAL = SOCIAL;
        this.percent = percent;
        this.zoned = zoned;
        this.number = number;
        this.card = card;
        this.procedureType = procedureType;
        this.today = today;
    }

    public ProcedureType getProcedureType() {
        return procedureType;
    }

    public void setProcedureType(ProcedureType procedureType) {
        this.procedureType = procedureType;
    }

    public int getToday() {
        return today;
    }

    public void setToday(int today) {
        this.today = today;
    }

    public Procedure(String name) {
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getCabinet() {
        return cabinet;
    }

    public void setCabinet(int cabinet) {
        this.cabinet = cabinet;
    }

    @JsonProperty("FOREIGN")
    public int getFOREIGN() {
        return FOREIGN;
    }

    @JsonProperty("FOREIGN")
    public void setFOREIGN(int FOREIGN) {
        this.FOREIGN = FOREIGN;
    }

    @JsonProperty("VIP")
    public int getVIP() {
        return VIP;
    }

    @JsonProperty("VIP")
    public void setVIP(int VIP) {
        this.VIP = VIP;
    }

    @JsonProperty("BUSINESS")
    public int getBUSINESS() {
        return BUSINESS;
    }

    @JsonProperty("BUSINESS")
    public void setBUSINESS(int BUSINESS) {
        this.BUSINESS = BUSINESS;
    }

    @JsonProperty("ALL_INCLUSIVE")
    public int getALL_INCLUSIVE() {
        return ALL_INCLUSIVE;
    }

    @JsonProperty("ALL_INCLUSIVE")
    public void setALL_INCLUSIVE(int ALL_INCLUSIVE) {
        this.ALL_INCLUSIVE = ALL_INCLUSIVE;
    }

    @JsonProperty("SOCIAL")
    public int getSOCIAL() {
        return SOCIAL;
    }

    @JsonProperty("SOCIAL")
    public void setSOCIAL(int SOCIAL) {
        this.SOCIAL = SOCIAL;
    }

    public int getPercent() {
        return percent;
    }

    public void setPercent(int percent) {
        this.percent = percent;
    }

    public boolean isZoned() {
        return zoned;
    }

    public void setZoned(boolean zoned) {
        this.zoned = zoned;
    }

    public Card getCard() {
        return card;
    }

    public void setCard(Card card) {
        this.card = card;
    }

    public int getNumber() {
        return number;
    }

    public void setNumber(int number) {
        this.number = number;
    }

    public Boolean getFreeChoice() {
        return freeChoice;
    }

    public void setFreeChoice(Boolean freeChoice) {
        this.freeChoice = freeChoice;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Procedure procedure = (Procedure) o;
        return getId() == procedure.getId();
    }

    @Override
    public int hashCode() {
        return getId();
    }

    @Override
    public String toString() {
        return "Procedure{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", cabinet=" + cabinet +
                ", FOREIGN=" + FOREIGN +
                ", VIP=" + VIP +
                ", BUSINESS=" + BUSINESS +
                ", ALL_INCLUSIVE=" + ALL_INCLUSIVE +
                ", SOCIAL=" + SOCIAL +
                ", zoned=" + zoned +
                ", number=" + number +
                ", card=" + card +
                ", procedureType=" + procedureType +
                ", today=" + today +
                "}";
    }
}
