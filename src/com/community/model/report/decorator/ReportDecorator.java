package com.community.model.report.decorator;

import com.community.model.lookup.District;
import com.community.model.lookup.IssueCategory;
import com.community.model.lookup.ReportStatus;
import com.community.model.report.Report;
import com.community.model.user.Resident;
import com.community.state.Report.ReportState;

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

    @Override
    public void addDuplicate(Report duplicate) { report.addDuplicate(duplicate); }
    @Override
    public Report unwrap() { return report.unwrap(); }
    @Override
    public ReportStatus getStatus() { return report.getStatus(); }
    @Override
    public Resident getReporter() { return report.getReporter(); }
    @Override
    public ReportState getState() { return report.getState(); }
    @Override
    public void setState(ReportState state) { report.setState(state); }
}
