-- Official brands and agencies (RF42); seeded from brand/brands.yml on start.

CREATE TABLE brand (
    id                BIGSERIAL PRIMARY KEY,
    name              VARCHAR(80)  NOT NULL UNIQUE,
    category          VARCHAR(20)  NOT NULL,
    aliases           TEXT[]       NOT NULL DEFAULT '{}',
    patterns          TEXT[]       NOT NULL DEFAULT '{}',
    official_domains  TEXT[]       NOT NULL DEFAULT '{}',
    official_phones   TEXT[]       NOT NULL DEFAULT '{}',
    bank_codes        TEXT[]       NOT NULL DEFAULT '{}',
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);
