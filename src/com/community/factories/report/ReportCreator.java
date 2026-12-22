package com.community.factories.report;

import com.community.model.report.Report;
import com.community.repository.ReportRepository.Subtype;

import java.util.Map;

public interface ReportCreator {
    Report create(Report.Data data, Map<String, Object> fields);

    // Only these fields may be supplied by the report form.
    Map<String, Class<?>> fields();

    static ReportCreator forType(Subtype type) {
        return switch (type) {
            case POTHOLE -> new PotholeReportCreator();
            case SIDEWALK -> new SidewalkReportCreator();
            case STREETLIGHT -> new StreetlightReportCreator();
            case ACCESSIBILITY -> new AccessibilityReportCreator();
        };
    }
}
