package com.community.factories.report;

import com.community.model.report.AccessibilityReport;
import com.community.model.report.Report;
import java.util.Map;

public class AccessibilityReportCreator implements ReportCreator {
    public Map<String, Class<?>> fields() {
        return Map.of("accessibility_issue", String.class, "wheelchair_accessible", Boolean.class);
    }

    public Report create(Report.Data data, Map<String, Object> fields) {
        return new AccessibilityReport(data, (String) fields.get("accessibility_issue"));
    }
}
