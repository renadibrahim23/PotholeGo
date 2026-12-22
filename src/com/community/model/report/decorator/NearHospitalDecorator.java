package com.community.model.report.decorator;

import com.community.model.report.Report;

public class NearHospitalDecorator extends ReportDecorator {


    public NearHospitalDecorator(Report report) {
        super(report);
    }
    public int getUrgencyScore(){
        return super.getUrgencyScore()+15;


    }

    public String getDescription(){
        return super.getDescription() + "[Near Hospital]";
    }


}
