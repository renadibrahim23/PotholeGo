package com.community.model.beneficiary;

import java.time.LocalDate;

public class ImpactAssessment {
    private int id;
    private int enrollmentId;
    private String metricName;
    private Double baselineValue;
    private Double followUpValue;
    private String unit;
    private LocalDate assessedAt = LocalDate.now();
    private int assessedByUserId;
    private String notes;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getEnrollmentId() {
        return enrollmentId;
    }

    public void setEnrollmentId(int enrollmentId) {
        this.enrollmentId = enrollmentId;
    }

    public String getMetricName() {
        return metricName;
    }

    public void setMetricName(String metricName) {
        this.metricName = metricName;
    }

    public Double getBaselineValue() {
        return baselineValue;
    }

    public void setBaselineValue(Double baselineValue) {
        this.baselineValue = baselineValue;
    }

    public Double getFollowUpValue() {
        return followUpValue;
    }

    public void setFollowUpValue(Double followUpValue) {
        this.followUpValue = followUpValue;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public LocalDate getAssessedAt() {
        return assessedAt;
    }

    public void setAssessedAt(LocalDate assessedAt) {
        this.assessedAt = assessedAt;
    }

    public int getAssessedByUserId() {
        return assessedByUserId;
    }

    public void setAssessedByUserId(int assessedByUserId) {
        this.assessedByUserId = assessedByUserId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
