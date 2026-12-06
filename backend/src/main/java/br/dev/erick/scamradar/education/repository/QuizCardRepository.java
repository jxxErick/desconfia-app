package br.dev.erick.scamradar.education.repository;

import br.dev.erick.scamradar.education.model.CardOrigin;
import br.dev.erick.scamradar.education.model.CardStatus;
import br.dev.erick.scamradar.education.model.QuizCard;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizCardRepository extends JpaRepository<QuizCard, Long> {

    List<QuizCard> findByStatus(CardStatus status);

    List<QuizCard> findByOrigin(CardOrigin origin);

    List<QuizCard> findByOriginOrderByCreatedAtDescIdDesc(CardOrigin origin);

    long countByOriginAndStatus(CardOrigin origin, CardStatus status);

    boolean existsByAnalysisId(UUID analysisId);

    long deleteByAnalysisIdAndStatus(UUID analysisId, CardStatus status);

    boolean existsByText(String text);
}
