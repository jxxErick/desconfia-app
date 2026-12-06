-- The guardian's switch and weight for each detector (RF43). A detector without a row is on, with weight 1.
CREATE TABLE detector_setting (
    detector_id  VARCHAR(60)      PRIMARY KEY,
    enabled      BOOLEAN          NOT NULL,
    weight       DOUBLE PRECISION NOT NULL CHECK (weight >= 0.25 AND weight <= 2),
    updated_at   TIMESTAMPTZ      NOT NULL
);
