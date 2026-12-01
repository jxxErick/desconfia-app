-- Key/value settings and the family members (docs/02-design.md §11).

CREATE TABLE setting (
    setting_key    VARCHAR(80) PRIMARY KEY,
    setting_value  TEXT        NOT NULL,
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE app_user (
    id               BIGSERIAL PRIMARY KEY,
    username         VARCHAR(60)  NOT NULL,
    name             VARCHAR(80)  NOT NULL,
    email            VARCHAR(254),
    role             VARCHAR(20)  NOT NULL CHECK (role IN ('GUARDIAN', 'PROTECTED')),
    guardian_id      BIGINT REFERENCES app_user (id),
    password_hash    VARCHAR(100) NOT NULL,
    auto_help        BOOLEAN      NOT NULL DEFAULT TRUE,
    large_text       BOOLEAN      NOT NULL DEFAULT FALSE,
    notify_by_email  BOOLEAN      NOT NULL DEFAULT FALSE,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_app_user_username ON app_user (lower(username));
