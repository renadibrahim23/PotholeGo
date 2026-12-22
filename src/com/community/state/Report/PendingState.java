package com.community.state.Report;

import com.community.model.report.Report;

public class PendingState implements ReportState {

    public void assign(Report report){
        report.setState(new AssignedState());
    }

    public void resolve(Report report){
        throw new IllegalStateException(
                "Cannot resolve a pending report"
        );
    }

    public void reject(Report report){
        report.setState(new RejectedState());

    }

    public void reopen(Report report){
        throw new IllegalStateException(
                "Cannot reopen a pending report"
        );
    }
}
