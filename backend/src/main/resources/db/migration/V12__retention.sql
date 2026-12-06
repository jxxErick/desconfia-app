-- Retention (RF44): when the raw content of an analysis was erased. The text, the files and the x-rays go; the
-- verdict, the signals and the detector runs stay. The guardian's choice of days is the setting retention.days.
ALTER TABLE analysis ADD COLUMN purged_at TIMESTAMPTZ;
UPDATE analysis SET purged_at = purge_at WHERE content_text IS NULL;

DROP INDEX ix_analysis_purge;
CREATE INDEX ix_analysis_purge ON analysis (purge_at) WHERE purged_at IS NULL;
