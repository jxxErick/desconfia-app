-- A real case of the family becomes a quiz card only after masking and a guardian's approval (RF39). The draft keeps
-- the analysis it came from and goes away with it; once approved, the card stands on its own, with no link back.
ALTER TABLE quiz_card
    ADD COLUMN analysis_id  UUID    UNIQUE REFERENCES analysis (id) ON DELETE CASCADE,
    ADD COLUMN approved_by  BIGINT  REFERENCES app_user (id) ON DELETE SET NULL;
CREATE INDEX ix_quiz_card_origin ON quiz_card (origin, status);
