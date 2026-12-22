package com.community.strategy.urgency;

import com.community.model.report.Report;

public class ReportCountStrategy implements UrgencyStrategy {
    @Override
    public int calculate(Report r) {
        return calculate(r, r.getDuplicates().size());
    }

    public int calculate(Report r, int duplicateCount) {
        return r.getUrgencyScore() + 10 * duplicateCount;
    }
}
