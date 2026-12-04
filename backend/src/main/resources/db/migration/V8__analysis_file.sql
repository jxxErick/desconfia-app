-- Prints, photos and PDFs sent with an analysis (RF02). The bytes live on the /data volume, never in the database.
CREATE TABLE analysis_file (
    id           BIGSERIAL     PRIMARY KEY,
    analysis_id  UUID          NOT NULL REFERENCES analysis (id) ON DELETE CASCADE,
    position     INTEGER       NOT NULL,
    name         VARCHAR(120)  NOT NULL,
    media_type   VARCHAR(40)   NOT NULL CHECK (media_type IN ('image/jpeg', 'image/png', 'image/webp', 'application/pdf')),
    size_bytes   BIGINT        NOT NULL CHECK (size_bytes > 0),
    sha256       VARCHAR(64)   NOT NULL,
    path         VARCHAR(200)  NOT NULL
);
CREATE UNIQUE INDEX ux_analysis_file_position ON analysis_file (analysis_id, position);
