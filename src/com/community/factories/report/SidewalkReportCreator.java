package com.community.factories.report;

import com.community.model.report.Report;
import com.community.model.report.SidewalkReport;
import java.util.Map;

public class SidewalkReportCreator implements ReportCreator {
    public Map<String, Class<?>> fields() {
        return Map.of("affected_length_m", Number.class, "obstruction_type", String.class);
    }

    public Report create(Report.Data data, Map<String, Object> fields) {
        Number length = (Number) fields.get("affected_length_m");
        return new SidewalkReport(data, length == null ? 0 : length.doubleValue());
    }
}
