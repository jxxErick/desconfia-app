package br.dev.erick.scamradar.education.dto;

import br.dev.erick.scamradar.education.model.QuizProgress;

/** "5 acertos seguidos · recorde 8": the streak is the run of right answers since the last mistake. */
public record QuizProgressResponse(int answered, int correct, int streak, int bestStreak) {

    public static QuizProgressResponse of(QuizProgress progress) {
        return new QuizProgressResponse(
                progress.answered(), progress.correct(), progress.streak(), progress.bestStreak());
    }
}
