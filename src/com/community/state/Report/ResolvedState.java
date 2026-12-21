package com.community.state.Report;

import com.community.model.report.Report;

public class ResolvedState implements ReportState {

    @Override
    public void reopen(Report report) {
        report.setState(new InProgressState());
    }
}