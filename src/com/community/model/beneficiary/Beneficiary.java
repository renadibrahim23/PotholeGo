package com.community.model.beneficiary;

import java.time.LocalDate;

public class Beneficiary {
    private int id;
    private String name;
    private BeneficiaryType type = BeneficiaryType.COMMUNITY;
    private Integer residentUserId;
    private Integer districtId;
    private String serviceArea;
    private boolean active = true;
    private LocalDate createdAt = LocalDate.now();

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

    public BeneficiaryType getType() {
        return type;
    }

    public void setType(BeneficiaryType type) {
        this.type = type;
    }

    public Integer getResidentUserId() {
        return residentUserId;
    }

    public void setResidentUserId(Integer residentUserId) {
        this.residentUserId = residentUserId;
    }

    public Integer getDistrictId() {
        return districtId;
    }

    public void setDistrictId(Integer districtId) {
        this.districtId = districtId;
    }

    public String getServiceArea() {
        return serviceArea;
    }

    public void setServiceArea(String serviceArea) {
        this.serviceArea = serviceArea;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDate createdAt) {
        this.createdAt = createdAt;
    }
}
