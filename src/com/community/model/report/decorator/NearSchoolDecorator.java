package com.community.model.report.decorator;

import com.community.model.report.Report;

public class NearSchoolDecorator extends ReportDecorator {

    public NearSchoolDecorator(Report report) {
        super(report);
    }

    public int getUrgencyScore(){
        return report.getUrgencyScore()+20;
    }

    public String getDescription(){
        return report.getDescription()+ " [ Near School ]";
    }
}
