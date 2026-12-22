package com.community.factories.report;

import com.community.model.report.Report;
import com.community.model.report.StreetlightReport;
import java.util.Map;

public class StreetlightReportCreator implements ReportCreator {
    public Map<String, Class<?>> fields() {
        return Map.of("light_identifier", String.class, "is_completely_out", Boolean.class);
    }

    public Report create(Report.Data data, Map<String, Object> fields) {
        return new StreetlightReport(data, (String) fields.get("light_identifier"));
    }
}
