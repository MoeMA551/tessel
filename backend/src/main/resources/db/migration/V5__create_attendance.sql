-- Sprint 3: clocking in and out, and the gaps between the rota and what really happened.

-- Where people work. Clock-ins are checked against this circle.
CREATE TABLE sites (
    id         BIGSERIAL        PRIMARY KEY,
    name       VARCHAR(100)     NOT NULL,
    latitude   DOUBLE PRECISION NOT NULL,
    longitude  DOUBLE PRECISION NOT NULL,
    radius_m   INT              NOT NULL CHECK (radius_m > 0),
    time_zone  VARCHAR(50)      NOT NULL
);

INSERT INTO sites (id, name, latitude, longitude, radius_m, time_zone) VALUES
    (1, 'Harbor Hostel Berlin', 52.50650, 13.44160, 150, 'Europe/Berlin');
SELECT setval(pg_get_serial_sequence('sites', 'id'), (SELECT max(id) FROM sites));

ALTER TABLE teams ADD COLUMN site_id BIGINT REFERENCES sites (id);
UPDATE teams SET site_id = 1;
ALTER TABLE teams ALTER COLUMN site_id SET NOT NULL;

-- Planned shifts (the rota). Times are stored as exact moments (UTC); the site's time zone is for display.
CREATE TABLE shifts (
    id        BIGSERIAL   PRIMARY KEY,
    user_id   BIGINT      NOT NULL REFERENCES users (id),
    site_id   BIGINT      NOT NULL REFERENCES sites (id),
    start_at  TIMESTAMPTZ NOT NULL,
    end_at    TIMESTAMPTZ NOT NULL,
    CHECK (end_at > start_at),
    UNIQUE (user_id, start_at)
);
CREATE INDEX idx_shifts_user_time ON shifts (user_id, start_at);
CREATE INDEX idx_shifts_end ON shifts (end_at);

-- What really happened: every clock-in and clock-out.
CREATE TABLE punches (
    id           BIGSERIAL        PRIMARY KEY,
    user_id      BIGINT           NOT NULL REFERENCES users (id),
    shift_id     BIGINT           REFERENCES shifts (id),
    type         VARCHAR(3)       NOT NULL CHECK (type IN ('IN', 'OUT')),
    punched_at   TIMESTAMPTZ      NOT NULL,
    latitude     DOUBLE PRECISION,
    longitude    DOUBLE PRECISION,
    location_ok  BOOLEAN
);
CREATE INDEX idx_punches_user_time ON punches (user_id, punched_at DESC);
CREATE INDEX idx_punches_shift ON punches (shift_id);

-- A difference between the rota and the punches that someone has to explain.
CREATE TABLE gaps (
    id             BIGSERIAL    PRIMARY KEY,
    user_id        BIGINT       NOT NULL REFERENCES users (id),
    shift_id       BIGINT       NOT NULL REFERENCES shifts (id),
    type           VARCHAR(20)  NOT NULL CHECK (type IN ('LATE', 'EARLY_LEAVE', 'MISSED')),
    minutes        INT          NOT NULL CHECK (minutes >= 0),
    status         VARCHAR(20)  NOT NULL CHECK (status IN ('OPEN', 'JUSTIFIED', 'ACCEPTED', 'REJECTED')),
    reason         VARCHAR(500),
    file_name      VARCHAR(255),
    file_type      VARCHAR(100),
    justified_at   TIMESTAMPTZ,
    reviewed_by    BIGINT       REFERENCES users (id),
    reviewed_at    TIMESTAMPTZ,
    review_reason  VARCHAR(500),
    version        INT          NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ  NOT NULL,
    UNIQUE (shift_id, type)
);
CREATE INDEX idx_gaps_user ON gaps (user_id, created_at DESC);
CREATE INDEX idx_gaps_status ON gaps (status);

-- Attachments live in their own table, so listing gaps never loads file bytes.
CREATE TABLE gap_files (
    gap_id  BIGINT PRIMARY KEY REFERENCES gaps (id) ON DELETE CASCADE,
    data    BYTEA  NOT NULL
);
