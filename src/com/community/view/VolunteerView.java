package com.community.view;

import java.time.LocalDate;
import java.util.List;

import com.community.model.lookup.Skill;
import com.community.model.user.Volunteer;

// What the API sends for a volunteer: only the safe fields (no password hash).
// Spring turns the getters into JSON keys: getName() -> "name", ...
public class VolunteerView {
    private final int id;
    private final String name;
    private final String email;
    private final String phone;
    private final String availability;
    private final LocalDate registeredAt;
    private final List<Skill> skills;
    private final double totalHours;

    public VolunteerView(int id, String name, String email, String phone, String availability,
                         LocalDate registeredAt, List<Skill> skills, double totalHours) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.availability = availability;
        this.registeredAt = registeredAt;
        this.skills = skills;
        this.totalHours = totalHours;
    }

    public static VolunteerView from(Volunteer v) {
        return new VolunteerView(v.getId(), v.getName(), v.getEmail(), v.getPhone(),
                v.getAvailability(), v.getRegisteredAt(), v.getSkills(), v.getTotalHours());
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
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
}
