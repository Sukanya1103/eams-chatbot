package com.eams.eams_chatbot.enums;

public enum LeaveStatus {
    PENDING_MANAGER,
    PENDING_HR,
    APPROVED,
    REJECTED_BY_MANAGER,
    REJECTED_BY_HR,
    /** Legacy single-stage statuses retained for backward compatibility with existing MongoDB documents. */
    @Deprecated PENDING,
    @Deprecated REJECTED;

    public boolean isAwaitingManager() {
        return this == PENDING_MANAGER || this == PENDING;
    }

    public boolean isAwaitingHr() {
        return this == PENDING_HR;
    }

    public boolean isPendingAny() {
        return this == PENDING_MANAGER || this == PENDING_HR || this == PENDING;
    }

    public boolean isRejectedAny() {
        return this == REJECTED_BY_MANAGER || this == REJECTED_BY_HR || this == REJECTED;
    }
}
