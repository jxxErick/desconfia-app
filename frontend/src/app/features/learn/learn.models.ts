/** Mirrors of br.dev.erick.scamradar.education.dto. */

/** A scam explained in plain words (RF37). */
export interface ScamTypeEntry {
  code: string;
  title: string;
  howItWorks: string;
  signs: string[];
  whatToDo: string[];
}

/** "5 acertos seguidos · recorde 8": the streak is the run of right answers since the last mistake (RF38). */
export interface QuizProgress {
  answered: number;
  correct: number;
  streak: number;
  bestStreak: number;
}

/** The card to judge now, without its answer. */
export interface QuizTurn {
  cardId: number;
  text: string;
  progress: QuizProgress;
}

/** Right or not, the right answer and why; scamType and scamTitle name the scam of the scam cards. */
export interface QuizResult {
  correct: boolean;
  scam: boolean;
  scamType: string | null;
  scamTitle: string | null;
  explanation: string;
  progress: QuizProgress;
}
