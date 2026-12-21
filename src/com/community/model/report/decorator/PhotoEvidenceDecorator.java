package com.community.model.report.decorator;

import com.community.model.report.Report;

public class PhotoEvidenceDecorator extends ReportDecorator {

    public PhotoEvidenceDecorator(Report report) {
        super(report);
        if (report.getPhotoUrl() == null || report.getPhotoUrl().isBlank()) {
            throw new IllegalArgumentException("Report must have a photo");
        }
    }

    @Override
    public String getDescription() {
        return report.getDescription()+ " [ Photo Evidence ]";

    }

    public int getUrgencyScore(){
        return report.getUrgencyScore()+0;
    }


}
