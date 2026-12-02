-- Single-use family invites (RF31): only the SHA-256 of the token is stored, the link itself is shown once.
CREATE TABLE invite (
    id          BIGSERIAL PRIMARY KEY,
    token_hash  VARCHAR(64) NOT NULL,
    name        VARCHAR(80) NOT NULL,
    role        VARCHAR(20) NOT NULL CHECK (role IN ('GUARDIAN', 'PROTECTED')),
    invited_by  BIGINT      NOT NULL REFERENCES app_user (id),
    created_at  TIMESTAMPTZ NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    used_by     BIGINT REFERENCES app_user (id)
);
CREATE UNIQUE INDEX ux_invite_token_hash ON invite (token_hash);

-- Display preference next to large_text (RNF03)
ALTER TABLE app_user ADD COLUMN high_contrast BOOLEAN NOT NULL DEFAULT FALSE;
