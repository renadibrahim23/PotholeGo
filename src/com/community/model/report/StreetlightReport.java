package com.community.model.report;


import com.community.state.Report.PendingState;

public class StreetlightReport extends Report{

    private String poleNumber;

    public StreetlightReport(Data data, String poleNumber) {
        super(data);
        this.poleNumber = poleNumber;
    }

    public StreetlightReport(){
        this.poleNumber = "";
        this.reportState=new PendingState();
    }

    @Override
    public int getUrgencyScore() {
        return category.getBaseSeverity()+ 25;
    }

    @Override
    public String getDescription() {
        return description + " (pole number: " + poleNumber+ ")";
    }
}
