package com.community.model.user;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.community.model.lookup.Skill;

public class Volunteer extends User {
    private String phone;
    private String availability;
    private LocalDate registeredAt;
    private List<Skill> skills = new ArrayList<>();
    private double totalHours;

    public boolean hasSkill(int skillId) {
        for (Skill s : skills) {
            if (s.getId() == skillId) {
                return true;
            }
        }
        return false;
    }

    public void addSkill(Skill skill) {
        if (!hasSkill(skill.getId())) {
            skills.add(skill);
        }
    }

    public void removeSkill(int skillId) {
        skills.removeIf(s -> s.getId() == skillId);
    }

    public String getPhone() {
        return phone;
    }

    public String getAvailability() {
        return availability;
    }

    public LocalDate getRegisteredAt() {
        return registeredAt;
    }

    public List<Skill> getSkills() {
        return skills;
    }

    public double getTotalHours() {
        return totalHours;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setAvailability(String availability) {
        this.availability = availability;
    }

    public void setRegisteredAt(LocalDate registeredAt) {
        this.registeredAt = registeredAt;
    }

    public void setSkills(List<Skill> skills) {
        this.skills = skills;
    }

    public void setTotalHours(double totalHours) {
        this.totalHours = totalHours;
    }
}
