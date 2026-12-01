package br.dev.erick.scamradar.analysis.repository;

import br.dev.erick.scamradar.analysis.model.Analysis;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AnalysisRepository extends JpaRepository<Analysis, UUID> {

    /** History of one member, newest first, keyset pagination by creation time. */
    @Query("select a from Analysis a where a.userId = :userId and a.createdAt < :before order by a.createdAt desc")
    List<Analysis> historyOf(long userId, Instant before, Limit limit);

    /** History of the whole family (guardian view). */
    @Query("select a from Analysis a where a.createdAt < :before order by a.createdAt desc")
    List<Analysis> history(Instant before, Limit limit);
}
