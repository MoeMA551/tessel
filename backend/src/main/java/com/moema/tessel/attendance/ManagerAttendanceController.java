package com.moema.tessel.attendance;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.moema.tessel.attendance.dto.AttendanceDtos.GapResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.GapsToReviewResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.MemberStatusResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.ReviewInput;
import com.moema.tessel.attendance.dto.AttendanceDtos.TeamGapResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.TeamNowResponse;
import com.moema.tessel.security.TesselUserDetails;

import jakarta.validation.Valid;

/** Manager side of attendance. SecurityConfig only lets ROLE_MANAGER into /api/manager/**. Own team only. */
@RestController
@RequestMapping("/api/manager")
public class ManagerAttendanceController {

    private final AttendanceService attendance;
    private final ShiftRepository shifts;

    public ManagerAttendanceController(AttendanceService attendance, ShiftRepository shifts) {
        this.attendance = attendance;
        this.shifts = shifts;
    }

    /** Who is in, late or out right now. */
    @GetMapping("/attendance/now")
    public TeamNowResponse now(@AuthenticationPrincipal TesselUserDetails me) {
        return new TeamNowResponse(attendance.timeZoneFor(me),
                attendance.teamNow(me).stream().map(MemberStatusResponse::from).toList());
    }

    /** Explanations waiting for a decision. */
    @GetMapping("/gaps/to-review")
    public GapsToReviewResponse toReview(@AuthenticationPrincipal TesselUserDetails me) {
        return new GapsToReviewResponse(attendance.timeZoneFor(me),
                attendance.gapsToReview(me).stream().map(TeamGapResponse::from).toList());
    }

    @PostMapping("/gaps/{id}/accept")
    public GapResponse accept(@AuthenticationPrincipal TesselUserDetails me,
                              @PathVariable Long id,
                              @Valid @RequestBody(required = false) ReviewInput input) {
        return respond(attendance.review(me, id, true, input == null ? null : input.reason()));
    }

    @PostMapping("/gaps/{id}/reject")
    public GapResponse reject(@AuthenticationPrincipal TesselUserDetails me,
                              @PathVariable Long id,
                              @Valid @RequestBody(required = false) ReviewInput input) {
        return respond(attendance.review(me, id, false, input == null ? null : input.reason()));
    }

    @GetMapping("/gaps/{id}/file")
    public ResponseEntity<byte[]> file(@AuthenticationPrincipal TesselUserDetails me, @PathVariable Long id) {
        return EmployeeAttendanceController.download(attendance.fileForManager(me, id));
    }

    private GapResponse respond(Gap gap) {
        return GapResponse.from(gap, shifts.findById(gap.getShiftId()).orElse(null));
    }
}
