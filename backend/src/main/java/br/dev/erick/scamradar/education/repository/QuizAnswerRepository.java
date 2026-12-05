package br.dev.erick.scamradar.education.repository;

import br.dev.erick.scamradar.education.model.QuizAnswer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAnswerRepository extends JpaRepository<QuizAnswer, Long> {

    List<QuizAnswer> findByUserIdOrderByAnsweredAtAscIdAsc(long userId);
}
