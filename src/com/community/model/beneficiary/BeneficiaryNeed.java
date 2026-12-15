package com.community.model.beneficiary;

import java.time.LocalDate;

public class BeneficiaryNeed {
    public enum Priority {
        LOW,
        MEDIUM,
        HIGH,
        URGENT
    }

    public enum Status {
        OPEN,
        MET
    }

    private int id;
    private int beneficiaryId;
    private Integer reportId;
    private String category;
    private String description;
    private Priority priority = Priority.MEDIUM;
    private Status status = Status.OPEN;
    private LocalDate identifiedAt = LocalDate.now();
    private LocalDate resolvedAt;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getBeneficiaryId() {
        return beneficiaryId;
    }

    public void setBeneficiaryId(int beneficiaryId) {
        this.beneficiaryId = beneficiaryId;
    }

    public Integer getReportId() {
        return reportId;
    }

    public void setReportId(Integer reportId) {
        this.reportId = reportId;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public LocalDate getIdentifiedAt() {
        return identifiedAt;
    }

    public void setIdentifiedAt(LocalDate identifiedAt) {
        this.identifiedAt = identifiedAt;
    }

    public LocalDate getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDate resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
