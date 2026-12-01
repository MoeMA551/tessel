package com.moema.tessel.attendance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The bytes of a gap's attachment, kept apart from the gap so lists stay light.
 * Stored in PostgreSQL (bytea): files are small (max 2 MB) and Render's disk is wiped on every deploy.
 */
@Entity
@Table(name = "gap_files")
public class GapFile {

    @Id
    @Column(name = "gap_id")
    private Long gapId;

    @Column(nullable = false)
    private byte[] data;

    protected GapFile() {
        // for JPA
    }

    public GapFile(Long gapId, byte[] data) {
        this.gapId = gapId;
        this.data = data;
    }

    public Long getGapId() {
        return gapId;
    }

    public byte[] getData() {
        return data;
    }
}
