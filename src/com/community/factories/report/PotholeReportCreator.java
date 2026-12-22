package com.community.factories.report;

import com.community.model.report.PotholeReport;
import com.community.model.report.Report;
import java.util.Map;

public class PotholeReportCreator implements ReportCreator {
    public Map<String, Class<?>> fields() {
        return Map.of("estimated_depth_cm", Number.class, "estimated_diameter_cm", Number.class,
                "road_name", String.class);
    }

    public Report create(Report.Data data, Map<String, Object> fields) {
        Number depth = (Number) fields.get("estimated_depth_cm");
        return new PotholeReport(data, depth == null ? 0 : depth.doubleValue());
    }
}
