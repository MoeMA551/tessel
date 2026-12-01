package com.moema.tessel.attendance;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every 10 minutes, turns shifts that ended without a clock-in into "missed" gaps. */
@Component
public class MissedShiftJob {

    private final AttendanceService attendance;

    public MissedShiftJob(AttendanceService attendance) {
        this.attendance = attendance;
    }

    @Scheduled(fixedDelay = 10 * 60 * 1000, initialDelay = 60 * 1000)
    public void run() {
        attendance.detectMissedShifts();
    }
}
