-- The "Golpe ou não?" quiz (RF38): cards from the catalog (SEED, education/quiz-cards.yml) and, once masked and
-- approved by the guardian, from real cases (CASE, T7.3). Answers count per member, for the streak.
CREATE TABLE quiz_card (
    id           BIGSERIAL PRIMARY KEY,
    seed_key     VARCHAR(60)   UNIQUE,
    origin       VARCHAR(10)   NOT NULL CHECK (origin IN ('SEED', 'CASE')),
    status       VARCHAR(10)   NOT NULL CHECK (status IN ('DRAFT', 'APPROVED')),
    text         VARCHAR(2000) NOT NULL,
    is_scam      BOOLEAN       NOT NULL,
    scam_type    VARCHAR(30),
    explanation  VARCHAR(1000) NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL,
    approved_at  TIMESTAMPTZ
);
CREATE INDEX ix_quiz_card_status ON quiz_card (status);

CREATE TABLE quiz_answer (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    card_id      BIGINT       NOT NULL REFERENCES quiz_card (id) ON DELETE CASCADE,
    said_scam    BOOLEAN      NOT NULL,
    correct      BOOLEAN      NOT NULL,
    answered_at  TIMESTAMPTZ  NOT NULL
);
CREATE INDEX ix_quiz_answer_user ON quiz_answer (user_id, answered_at);
