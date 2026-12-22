package com.community.model.report;

import com.community.state.Report.PendingState;

public class SidewalkReport extends Report{

    private double lengthMeters;

    public SidewalkReport(Data data, double lengthMeters) {
        super(data);
        this.lengthMeters = lengthMeters;
    }

    public SidewalkReport(double lengthMeters) {
        this.lengthMeters = lengthMeters;
        this.reportState=new PendingState();
    }
    @Override
    public int getUrgencyScore() {
        return category.getBaseSeverity()+8;
    }

    public String getDescription() {
        return description + " (length in m: " + lengthMeters + ")";
    }

}
