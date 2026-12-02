package br.dev.erick.scamradar.family.repository;

import br.dev.erick.scamradar.family.model.HelpRequest;
import br.dev.erick.scamradar.family.model.HelpStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HelpRequestRepository extends JpaRepository<HelpRequest, Long> {

    Optional<HelpRequest> findByAnalysisId(UUID analysisId);

    List<HelpRequest> findAllByOrderByCreatedAtDesc(Limit limit);

    List<HelpRequest> findByStatusOrderByCreatedAtDesc(HelpStatus status, Limit limit);

    List<HelpRequest> findByRequesterIdOrderByCreatedAtDesc(long requesterId, Limit limit);

    long countByStatus(HelpStatus status);
}
