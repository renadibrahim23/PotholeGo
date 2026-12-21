package com.community.model.report.decorator;

import com.community.model.report.Report;

public class AccessibilityHazardDecorator extends ReportDecorator {


    public AccessibilityHazardDecorator(Report report) {
        super(report);
    }
    public int getUrgencyScore(){
        return super.getUrgencyScore()+10;


    }

    public String getDescription(){
        return super.getDescription() + "[Accessibility Hazard]";
    }


}
