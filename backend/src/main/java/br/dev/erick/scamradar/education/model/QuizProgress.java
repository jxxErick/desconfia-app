package br.dev.erick.scamradar.education.model;

import java.util.List;

/** How a member is doing in the quiz: answers, right answers, the current run of right answers and the best run. */
public record QuizProgress(int answered, int correct, int streak, int bestStreak) {

    public static QuizProgress of(List<QuizAnswer> answersOldestFirst) {
        int correct = 0;
        int streak = 0;
        int bestStreak = 0;
        for (QuizAnswer answer : answersOldestFirst) {
            if (answer.correct()) {
                correct++;
                streak++;
                bestStreak = Math.max(bestStreak, streak);
            } else {
                streak = 0;
            }
        }
        return new QuizProgress(answersOldestFirst.size(), correct, streak, bestStreak);
    }
}
