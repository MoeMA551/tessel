package com.moema.tessel.attendance;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One clock-in or clock-out. Never edited: corrections are explained in a Gap instead. */
@Entity
@Table(name = "punches")
public class Punch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "shift_id")
    private Long shiftId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PunchType type;

    @Column(name = "punched_at", nullable = false)
    private Instant punchedAt;

    private Double latitude;

    private Double longitude;

    /** true = inside the site circle, false = outside, null = no location sent. */
    @Column(name = "location_ok")
    private Boolean locationOk;

    protected Punch() {
        // for JPA
    }

    public Punch(Long userId, Long shiftId, PunchType type, Instant punchedAt,
                 Double latitude, Double longitude, Boolean locationOk) {
        this.userId = userId;
        this.shiftId = shiftId;
        this.type = type;
        this.punchedAt = punchedAt;
        this.latitude = latitude;
        this.longitude = longitude;
        this.locationOk = locationOk;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getShiftId() {
        return shiftId;
    }

    public PunchType getType() {
        return type;
    }

    public Instant getPunchedAt() {
        return punchedAt;
    }

    public Boolean getLocationOk() {
        return locationOk;
    }
}
