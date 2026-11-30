package com.moema.tessel.leave;

public enum LeaveType {
    VACATION,
    UNPAID;

    /** Only vacation days come out of the yearly allowance. */
    public boolean usesBalance() {
        return this == VACATION;
    }
}
