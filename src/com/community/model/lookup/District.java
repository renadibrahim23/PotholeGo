package com.community.model.lookup;

public class District {
    private final int id;
    private final String name;

    public District(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
