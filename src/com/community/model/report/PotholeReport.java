package com.community.model.report;

import com.community.state.Report.PendingState;

//incomplete
public class PotholeReport extends Report{
    private double depthCm;

    public PotholeReport(double depthCm) {
        this.depthCm = depthCm;
        this.reportState=new PendingState();
    }
    @Override
    public int getUrgencyScore() {
        return category.getBaseSeverity()+20;
    }

    @Override
    public String getDescription() {
        return description + " (Depth in cm: " + depthCm + ")";
    }
}
