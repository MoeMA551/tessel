package com.moema.tessel.attendance;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.moema.tessel.attendance.AttendanceService.ClockResult;
import com.moema.tessel.attendance.AttendanceService.EmployeeAttendance;
import com.moema.tessel.attendance.AttendanceService.FileDownload;
import com.moema.tessel.attendance.dto.AttendanceDtos.ClockInput;
import com.moema.tessel.attendance.dto.AttendanceDtos.ClockResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.EmployeeAttendanceResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.GapResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.PunchResponse;
import com.moema.tessel.attendance.dto.AttendanceDtos.ShiftResponse;
import com.moema.tessel.security.TesselUserDetails;

/** Employee side of attendance. SecurityConfig only lets ROLE_EMPLOYEE into /api/employee/**. */
@RestController
@RequestMapping("/api/employee")
public class EmployeeAttendanceController {

    private final AttendanceService attendance;
    private final ShiftRepository shifts;

    public EmployeeAttendanceController(AttendanceService attendance, ShiftRepository shifts) {
        this.attendance = attendance;
        this.shifts = shifts;
    }

    @GetMapping("/attendance")
    public EmployeeAttendanceResponse attendance(@AuthenticationPrincipal TesselUserDetails me) {
        EmployeeAttendance a = attendance.employeeView(me);
        return new EmployeeAttendanceResponse(
                a.site().getName(),
                a.site().getTimeZone(),
                a.clockedIn(),
                a.clockedInSince() == null ? null : a.clockedInSince().getPunchedAt(),
                ShiftResponse.from(a.currentShift()),
                ShiftResponse.from(a.nextShift()),
                a.recentPunches().stream().map(PunchResponse::from).toList(),
                GapResponse.list(a.gaps(), a.gapShifts()));
    }

    @PostMapping("/clock-in")
    public ClockResponse clockIn(@AuthenticationPrincipal TesselUserDetails me,
                                 @RequestBody(required = false) ClockInput input) {
        ClockResult result = attendance.clockIn(me, lat(input), lng(input));
        return toResponse(true, result);
    }

    @PostMapping("/clock-out")
    public ClockResponse clockOut(@AuthenticationPrincipal TesselUserDetails me,
                                  @RequestBody(required = false) ClockInput input) {
        ClockResult result = attendance.clockOut(me, lat(input), lng(input));
        return toResponse(false, result);
    }

    /** Multipart form: "reason" (text) and an optional "file" (PDF, JPG or PNG, max 2 MB). */
    @PostMapping(value = "/gaps/{id}/justify", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public GapResponse justify(@AuthenticationPrincipal TesselUserDetails me,
                               @PathVariable Long id,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestPart(value = "file", required = false) MultipartFile file) {
        Gap gap = attendance.justify(me, id, reason, file);
        return GapResponse.from(gap, shifts.findById(gap.getShiftId()).orElse(null));
    }

    @GetMapping("/gaps/{id}/file")
    public ResponseEntity<byte[]> file(@AuthenticationPrincipal TesselUserDetails me, @PathVariable Long id) {
        return download(attendance.fileForEmployee(me, id));
    }

    /** Sent as a download (never shown inside our page), so an uploaded file can't run in the app. */
    static ResponseEntity<byte[]> download(FileDownload file) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.name(), StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.data());
    }

    private static ClockResponse toResponse(boolean clockedIn, ClockResult result) {
        return new ClockResponse(clockedIn, PunchResponse.from(result.punch()), ShiftResponse.from(result.shift()),
                GapResponse.from(result.gap(), result.shift()));
    }

    private static Double lat(ClockInput input) {
        return input == null ? null : input.latitude();
    }

    private static Double lng(ClockInput input) {
        return input == null ? null : input.longitude();
    }
}
