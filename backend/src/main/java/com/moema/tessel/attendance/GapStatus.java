package com.moema.tessel.attendance;

public enum GapStatus {
    /** Waiting for the employee to explain. */
    OPEN,
    /** Explained, waiting for the manager. */
    JUSTIFIED,
    ACCEPTED,
    REJECTED
}
