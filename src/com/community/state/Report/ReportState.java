package com.community.state.Report;
import com.community.model.report.Report;

public interface ReportState {

    default void assign(Report report) {
        throw new IllegalStateException("Cannot assign report in current state");
    }

    default void unassign(Report report) {
        throw new IllegalStateException("Cannot unassign report in current state");
    }

    default void startWork(Report report) {
        throw new IllegalStateException("Cannot start work in current state");
    }

    default void resolve(Report report) {
        throw new IllegalStateException("Cannot resolve report in current state");
    }

    default void reject(Report report) {
        throw new IllegalStateException("Cannot reject report in current state");
    }

    default void reopen(Report report) {
        throw new IllegalStateException("Cannot reopen report in current state");
    }
}
