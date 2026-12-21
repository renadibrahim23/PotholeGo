package com.community.state.Report;

import com.community.model.report.Report;

public class AssignedState implements ReportState {

    @Override
    public void startWork(Report report) {
        report.setState(new InProgressState());
    }
}