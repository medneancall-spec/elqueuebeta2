package com.med.model;

import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document
public class Card {
	
    @Id
    private int id;
    private int procedureId;
    private String name;
    private int days;
    private boolean anytime;
    private List<Integer> closeAfter;      // these procedures must be cancelled AFTER this procedure
                                                // i.e. ultrasound after laser must be removed
    private List<Integer> activateAfter;  // these procedures must be activated AFTER this procedure
                                          // i.e massage after water-pulling. Because of gell.
    private List<Integer> mustBeDoneBefore; //  // these procedures must be done BEFORE this procedure

    private List<Integer> notSameDay;       // these procedures can not be done on the same day
                                            // i.e. electrotherapy and high-induction magnet

    private Boolean alwaysLast;             // done after all other procedures of the day
                                            // i.e. manual therapy at the end of each treatment day

    private String oneOfGroup;              // only one procedure of the group per day: when the doctor
                                            // starts one, the others become NON_ACTIVE (i.e. Hilt / MLS / ultrasound)

    public Card() {}

    public String getOneOfGroup() {
        return oneOfGroup;
    }

    public void setOneOfGroup(String oneOfGroup) {
        this.oneOfGroup = oneOfGroup;
    }

    /** Normalized group name or null. */
    public String group() {
        return (oneOfGroup == null || oneOfGroup.trim().isEmpty()) ? null : oneOfGroup.trim().toLowerCase();
    }

    public Boolean getAlwaysLast() {
        return alwaysLast;
    }

    public void setAlwaysLast(Boolean alwaysLast) {
        this.alwaysLast = alwaysLast;
    }

    public boolean isLast() {
        return Boolean.TRUE.equals(alwaysLast);
    }

    public List<Integer> getNotSameDay() {
        return notSameDay;
    }

    public void setNotSameDay(List<Integer> notSameDay) {
        this.notSameDay = notSameDay;
    }

    public List<Integer> getMustBeDoneBefore() {
        return mustBeDoneBefore;
    }

    public void setMustBeDoneBefore(List<Integer> mustBeDoneBefore) {
        this.mustBeDoneBefore = mustBeDoneBefore;
    }

    public Card(int id, int procedureId, String name, int days, boolean anytime,
    		List<Integer> closeAfter, List<Integer> activateAfter, List<Integer> mustBeDoneBefore) {
        this.id = id;
        this.procedureId = procedureId;
        this.name = name;
        this.days = days;
        this.anytime = anytime;
        this.closeAfter = closeAfter;
        this.activateAfter = activateAfter;
        this.mustBeDoneBefore = mustBeDoneBefore;
    }

    public List<Integer> getCloseAfter() {
        return closeAfter;
    }

    public void setCloseAfter(List<Integer> closeAfter) {
        this.closeAfter = closeAfter;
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

    public int getDays() {
        return days;
    }

    public void setDays(int days) {
        this.days = days;
    }

    public int getProcedureId() {
        return procedureId;
    }

    public void setProcedureId(int procedureId) {
        this.procedureId = procedureId;
    }

    public boolean isAnytime() {
        return anytime;
    }

    public void setAnytime(boolean anytime) {
        this.anytime = anytime;
    }

    public List<Integer> getActivateAfter() {
        return activateAfter;
    }

    public void setActivateAfter(List<Integer> openAfter) {
        this.activateAfter = openAfter;
    }

    @Override
    public String toString() {
        return "Card{" +
                "id=" + id +
                ", procedureId=" + procedureId +
                ", name='" + name + '\'' +
                ", days=" + days +
                ", anytime=" + anytime +
                ", closeAfter=" + closeAfter +
                ", activateAfter=" + activateAfter +
                ", mustBeDoneBefore=" + mustBeDoneBefore +
                "}";
    }
}