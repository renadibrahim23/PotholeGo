package com.community.model.lookup;

public class IssueCategory {

    private int id;
    private String name;
    private int baseSeverity;

    public IssueCategory(int id, String name, int baseSeverity) {
        this.id = id;
        this.name = name;
        this.baseSeverity = baseSeverity;

    }

    public int getId(){
        return id;
    }

    public String getName(){
        return name;
    }

    public int getBaseSeverity(){
        return baseSeverity;
    }

    public void setBaseSeverity(int baseSeverity){
        this.baseSeverity = baseSeverity;
    }

    public void setName(String name){
        this.name = name;
    }

}
