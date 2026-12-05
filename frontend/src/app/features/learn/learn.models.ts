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

/** The card to judge now, without its answer; realCase when it came from a message of the family (RF39). */
export interface QuizTurn {
  cardId: number;
  text: string;
  realCase: boolean;
  progress: QuizProgress;
}

export type CaseCardStatus = 'DRAFT' | 'APPROVED';

/**
 * A real case of the family as a quiz card (RF39), already masked: a draft until a guardian puts it into the quiz.
 * leftovers names what still looks personal ("um telefone"); while there is any, the card stays out of the quiz.
 */
export interface CaseCard {
  id: number;
  status: CaseCardStatus;
  text: string;
  scam: boolean;
  scamType: string | null;
  scamTitle: string | null;
  explanation: string;
  createdAt: string;
  approvedAt: string | null;
  leftovers: string[];
}

/** What the guardian may change in a case card. */
export interface CaseCardEdit {
  text: string;
  scam: boolean;
  explanation: string;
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
