package br.dev.erick.scamradar.analysis.repository;

import br.dev.erick.scamradar.analysis.model.Analysis;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AnalysisRepository extends JpaRepository<Analysis, UUID> {

    /** "2026-12" in the given zone, with the count of each verdict. */
    @Query(value = """
            SELECT to_char(created_at AT TIME ZONE :zone, 'YYYY-MM') AS month, verdict, count(*) AS total
            FROM analysis
            WHERE created_at >= :from AND verdict IS NOT NULL
            GROUP BY 1, 2""", nativeQuery = true)
    List<MonthVerdictRow> verdictsByMonth(Instant from, String zone);

    @Query(value = """
            SELECT scam_type AS type, count(*) AS total
            FROM analysis
            WHERE created_at >= :from AND verdict IN ('SUSPICIOUS', 'LIKELY_SCAM') AND scam_type IS NOT NULL
            GROUP BY scam_type
            ORDER BY total DESC, scam_type""", nativeQuery = true)
    List<TypeRow> flaggedByScamType(Instant from);

    /** The subjects of the given signal codes in flagged analyses, each analysis counted once per subject. */
    @Query(value = """
            SELECT s.subject AS subject, count(DISTINCT s.analysis_id) AS total
            FROM analysis_signal s
            JOIN analysis a ON a.id = s.analysis_id
            WHERE a.created_at >= :from AND a.verdict IN ('SUSPICIOUS', 'LIKELY_SCAM')
              AND s.code IN (:codes) AND s.subject IS NOT NULL
            GROUP BY s.subject
            ORDER BY total DESC, s.subject
            LIMIT :top""", nativeQuery = true)
    List<SubjectRow> flaggedSubjects(Instant from, Collection<String> codes, int top);

    /** In how many analyses since then each detector found something (the settings page, RF43). */
    @Query(value = """
                    SELECT s.detector_id AS detector, count(DISTINCT s.analysis_id) AS total
                    FROM analysis_signal s JOIN analysis a ON a.id = s.analysis_id
                    WHERE a.created_at >= :from
                    GROUP BY s.detector_id
                    """, nativeQuery = true)
    List<FiredRow> firedSince(Instant from);

    interface FiredRow {
        String getDetector();

        long getTotal();
    }

    interface MonthVerdictRow {
        String getMonth();

        String getVerdict();

        long getTotal();
    }

    interface TypeRow {
        String getType();

        long getTotal();
    }

    interface SubjectRow {
        String getSubject();

        long getTotal();
    }

    /** History of one member, newest first, keyset pagination by creation time. */
    @Query("select a from Analysis a where a.userId = :userId and a.createdAt < :before order by a.createdAt desc")
    List<Analysis> historyOf(long userId, Instant before, Limit limit);

    /** History of the whole family (guardian view). */
    @Query("select a from Analysis a where a.createdAt < :before order by a.createdAt desc")
    List<Analysis> history(Instant before, Limit limit);

    /** Retention (RF44): the analyses whose raw content is due to go, the most overdue first. */
    @Query("select a.id from Analysis a where a.purgedAt is null and a.purgeAt <= :now order by a.purgeAt, a.id")
    List<UUID> duePurge(Instant now, Limit limit);

    /** How many still keep their content although created before this moment. */
    @Query("select count(a) from Analysis a where a.purgedAt is null and a.createdAt < :before")
    long countKeptCreatedBefore(Instant before);

    /** A new retention period counts from each analysis' creation; what was erased stays erased. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
                    UPDATE analysis SET purge_at = created_at + :days * INTERVAL '24 hours'
                    WHERE purged_at IS NULL
                    """, nativeQuery = true)
    int reschedulePurge(int days);
}
