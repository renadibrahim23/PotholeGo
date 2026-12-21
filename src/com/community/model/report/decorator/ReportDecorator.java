package com.community.model.report.decorator;

import com.community.model.lookup.District;
import com.community.model.lookup.IssueCategory;
import com.community.model.lookup.ReportStatus;
import com.community.model.report.Report;

import java.time.LocalDate;
import java.util.List;

public abstract class ReportDecorator extends Report{

    protected Report report;
    public ReportDecorator(Report report) {
        super();
        this.report = report;
    }
    @Override
    public int getUrgencyScore(){
        return report.getUrgencyScore();
    }

    @Override
    public String getDescription(){
        return report.getDescription();
    }

    @Override
    public void changeStatus(ReportStatus status){
        report.changeStatus(status);
    }

    public int getId(){
        return report.getId();
    }

    public String getTitle(){
        return report.getTitle();
    }

    public double getLat(){
        return report.getLat();

    }
    public double getLng(){
        return report.getLng();
    }

    public String getPhotoUrl(){
        return report.getPhotoUrl();
    }

    public LocalDate getCreatedAt(){
        return report.getCreatedAt();
    }

    public IssueCategory getCategory(){
        return report.getCategory();
    }

    public District getDistrict(){
        return report.getDistrict();

    }

    public List<Report> getDuplicates(){
        return report.getDuplicates();
    }

    public void addDuplicate(Report report){
        report.addDuplicate(report);
    }






}
