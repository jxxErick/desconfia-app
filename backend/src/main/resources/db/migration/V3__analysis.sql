-- Analyses, their signals, x-rays and detector runs (docs/02-design.md §11, RF14).

CREATE TABLE analysis (
    id              UUID         PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES app_user (id),
    owner_name      VARCHAR(80)  NOT NULL,
    source          VARCHAR(10)  NOT NULL,
    status          VARCHAR(10)  NOT NULL,
    content_text    TEXT,
    content_sha256  VARCHAR(64)  NOT NULL,
    score           INTEGER,
    verdict         VARCHAR(20),
    scam_type       VARCHAR(30),
    summary         TEXT,
    what_to_do      TEXT[]       NOT NULL DEFAULT '{}',
    ai_used         BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL,
    completed_at    TIMESTAMPTZ,
    purge_at        TIMESTAMPTZ  NOT NULL
);
CREATE INDEX ix_analysis_user_created ON analysis (user_id, created_at DESC);
CREATE INDEX ix_analysis_created ON analysis (created_at DESC);
CREATE INDEX ix_analysis_purge ON analysis (purge_at) WHERE content_text IS NOT NULL;

CREATE TABLE analysis_signal (
    id           BIGSERIAL     PRIMARY KEY,
    analysis_id  UUID          NOT NULL REFERENCES analysis (id) ON DELETE CASCADE,
    detector_id  VARCHAR(60)   NOT NULL,
    code         VARCHAR(60)   NOT NULL,
    severity     VARCHAR(10)   NOT NULL,
    confidence   DOUBLE PRECISION NOT NULL,
    title        VARCHAR(200)  NOT NULL,
    why          TEXT          NOT NULL,
    span_start   INTEGER,
    span_end     INTEGER,
    scam_type    VARCHAR(30)   NOT NULL,
    subject      VARCHAR(200)
);
CREATE INDEX ix_analysis_signal_analysis ON analysis_signal (analysis_id);

CREATE TABLE analysis_finding (
    id           BIGSERIAL    PRIMARY KEY,
    analysis_id  UUID         NOT NULL REFERENCES analysis (id) ON DELETE CASCADE,
    kind         VARCHAR(30)  NOT NULL,
    payload      JSONB        NOT NULL
);
CREATE INDEX ix_analysis_finding_analysis ON analysis_finding (analysis_id);

CREATE TABLE detector_run (
    id           BIGSERIAL    PRIMARY KEY,
    analysis_id  UUID         NOT NULL REFERENCES analysis (id) ON DELETE CASCADE,
    detector_id  VARCHAR(60)  NOT NULL,
    status       VARCHAR(10)  NOT NULL,
    millis       BIGINT       NOT NULL
);
CREATE INDEX ix_detector_run_analysis ON detector_run (analysis_id);
