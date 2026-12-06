package br.dev.erick.scamradar.family.repository;

import br.dev.erick.scamradar.family.model.HelpAnswer;
import br.dev.erick.scamradar.family.model.HelpRequest;
import br.dev.erick.scamradar.family.model.HelpStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HelpRequestRepository extends JpaRepository<HelpRequest, Long> {

    /** When each request got this answer since a moment: the dashboard counts the scams avoided per month. */
    @Query("select h.answeredAt from HelpRequest h where h.answer = :answer and h.answeredAt >= :from")
    List<Instant> answeredSince(HelpAnswer answer, Instant from);

    Optional<HelpRequest> findByAnalysisId(UUID analysisId);

    List<HelpRequest> findAllByOrderByCreatedAtDesc(Limit limit);

    List<HelpRequest> findByStatusOrderByCreatedAtDesc(HelpStatus status, Limit limit);

    List<HelpRequest> findByRequesterIdOrderByCreatedAtDesc(long requesterId, Limit limit);

    long countByStatus(HelpStatus status);
}
