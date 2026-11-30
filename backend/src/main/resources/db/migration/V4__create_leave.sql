-- Sprint 2: time off.

-- Public holidays are not counted as days off (Berlin, 2026-2028)
CREATE TABLE holidays (
    holiday_date  DATE         PRIMARY KEY,
    name          VARCHAR(100) NOT NULL
);

-- Yearly vacation allowance per person. Days used are not stored here:
-- they are added up from approved and pending requests, so they can never drift.
CREATE TABLE leave_balances (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT    NOT NULL REFERENCES users (id),
    leave_year  INT       NOT NULL,
    days_total  INT       NOT NULL CHECK (days_total >= 0),
    UNIQUE (user_id, leave_year)
);

CREATE TABLE leave_requests (
    id               BIGSERIAL    PRIMARY KEY,
    user_id          BIGINT       NOT NULL REFERENCES users (id),
    type             VARCHAR(20)  NOT NULL CHECK (type IN ('VACATION', 'UNPAID')),
    start_date       DATE         NOT NULL,
    end_date         DATE         NOT NULL,
    days             INT          NOT NULL CHECK (days > 0),
    note             VARCHAR(500),
    status           VARCHAR(20)  NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'DENIED', 'CANCELLED')),
    decided_by       BIGINT       REFERENCES users (id),
    decided_at       TIMESTAMPTZ,
    decision_reason  VARCHAR(500),
    version          INT          NOT NULL DEFAULT 0,  -- stops two people deciding at once
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (end_date >= start_date)
);

CREATE INDEX idx_leave_requests_user ON leave_requests (user_id, start_date);
CREATE INDEX idx_leave_requests_status ON leave_requests (status);

INSERT INTO holidays (holiday_date, name) VALUES
    ('2026-01-01', 'New Year''s Day'),
    ('2026-03-08', 'International Women''s Day'),
    ('2026-04-03', 'Good Friday'),
    ('2026-04-06', 'Easter Monday'),
    ('2026-05-01', 'Labour Day'),
    ('2026-05-14', 'Ascension Day'),
    ('2026-05-25', 'Whit Monday'),
    ('2026-10-03', 'German Unity Day'),
    ('2026-12-25', 'Christmas Day'),
    ('2026-12-26', 'Second Day of Christmas'),
    ('2027-01-01', 'New Year''s Day'),
    ('2027-03-08', 'International Women''s Day'),
    ('2027-03-26', 'Good Friday'),
    ('2027-03-29', 'Easter Monday'),
    ('2027-05-01', 'Labour Day'),
    ('2027-05-06', 'Ascension Day'),
    ('2027-05-17', 'Whit Monday'),
    ('2027-10-03', 'German Unity Day'),
    ('2027-12-25', 'Christmas Day'),
    ('2027-12-26', 'Second Day of Christmas'),
    ('2028-01-01', 'New Year''s Day'),
    ('2028-03-08', 'International Women''s Day'),
    ('2028-04-14', 'Good Friday'),
    ('2028-04-17', 'Easter Monday'),
    ('2028-05-01', 'Labour Day'),
    ('2028-05-25', 'Ascension Day'),
    ('2028-06-05', 'Whit Monday'),
    ('2028-10-03', 'German Unity Day'),
    ('2028-12-25', 'Christmas Day'),
    ('2028-12-26', 'Second Day of Christmas');
