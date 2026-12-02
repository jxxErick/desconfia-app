-- Help requests from a protected member to the guardians (RF32, RF33): one per analysis.
CREATE TABLE help_request (
    id            BIGSERIAL PRIMARY KEY,
    analysis_id   UUID         NOT NULL REFERENCES analysis (id) ON DELETE CASCADE,
    requester_id  BIGINT       NOT NULL REFERENCES app_user (id),
    automatic     BOOLEAN      NOT NULL,
    note          VARCHAR(500),
    status        VARCHAR(20)  NOT NULL CHECK (status IN ('OPEN', 'ANSWERED')),
    answer        VARCHAR(20)  CHECK (answer IN ('SCAM', 'SAFE', 'CALL_ME')),
    answer_note   VARCHAR(500),
    answered_by   BIGINT REFERENCES app_user (id),
    created_at    TIMESTAMPTZ  NOT NULL,
    answered_at   TIMESTAMPTZ
);
CREATE UNIQUE INDEX ux_help_request_analysis ON help_request (analysis_id);
CREATE INDEX ix_help_request_status ON help_request (status, created_at DESC);
CREATE INDEX ix_help_request_requester ON help_request (requester_id, created_at DESC);
