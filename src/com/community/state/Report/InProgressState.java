package com.community.state.Report;

import com.community.model.report.Report;

public class InProgressState implements ReportState {

    @Override
    public void resolve(Report report) {
        report.setState(new ResolvedState());
    }
}