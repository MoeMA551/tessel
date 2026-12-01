package com.moema.tessel.attendance;

public enum GapType {
    /** Clocked in after the shift started (plus a few minutes of grace). */
    LATE,
    /** Clocked out before the shift ended. */
    EARLY_LEAVE,
    /** The shift ended and nobody clocked in for it. */
    MISSED
}
