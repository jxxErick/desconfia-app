-- Registration date of domains seen in links (RDAP), kept for a week (docs/02-design.md §8, RF22).

CREATE TABLE domain_info (
    domain         VARCHAR(253)  PRIMARY KEY,
    status         VARCHAR(12)   NOT NULL,
    registered_at  TIMESTAMPTZ,
    rdap_server    VARCHAR(200),
    fetched_at     TIMESTAMPTZ   NOT NULL
);
