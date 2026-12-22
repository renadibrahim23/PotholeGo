package com.community.model.report;

import com.community.model.lookup.ReportStatus;
import com.community.model.lookup.IssueCategory;
import com.community.model.lookup.District;
import com.community.model.user.Resident;
import com.community.state.Report.PendingState;

public class AccessibilityReport extends Report {
    private String facilityName;

    public AccessibilityReport(Data data, String facilityName) {
        super(data);
        this.facilityName = facilityName;
    }

    public AccessibilityReport(int id, String title, String description, double lat, double lng,
                               String photoUrl, ReportStatus status, IssueCategory category,
                               District district, Resident reporter, String facilityName) {
        super(id, title, description, lat, lng, photoUrl, status, category, district, reporter);
        this.facilityName = facilityName;
        this.reportState=new PendingState();
    }

    @Override
    public int getUrgencyScore() {
        return category.getBaseSeverity() + 10;
    }

    @Override
    public String getDescription() {
        return description + " (facility: " + facilityName + ")";
    }
}
