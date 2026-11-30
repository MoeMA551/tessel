package com.moema.tessel.leave;

/**
 * Vacation days for one year.
 * taken = approved and already over; booked = approved and still ahead;
 * pending = waiting for the manager; available = what can still be requested.
 */
public record BalanceSummary(int year, int total, int taken, int booked, int pending, int available) {
}
