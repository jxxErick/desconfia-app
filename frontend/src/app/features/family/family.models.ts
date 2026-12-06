import { Role } from '../../core/auth/auth.models';
import { Verdict } from '../analyze/analysis.models';

/** Mirrors of br.dev.erick.scamradar.family.dto and identity.dto (members and invites). */

export type HelpAnswer = 'SCAM' | 'SAFE' | 'CALL_ME';
export type HelpStatus = 'OPEN' | 'ANSWERED';

export interface HelpRequestView {
  id: number;
  analysisId: string;
  requesterName: string;
  automatic: boolean;
  note: string | null;
  status: HelpStatus;
  answer: HelpAnswer | null;
  answerLabel: string | null;
  answerNote: string | null;
  answeredByName: string | null;
  createdAt: string;
  answeredAt: string | null;
  verdict: Verdict | null;
  score: number | null;
  scamTitle: string | null;
  excerpt: string | null;
}

export interface HelpAnswerOption {
  answer: HelpAnswer;
  label: string;
  icon: string;
}

/** The one-tap answers, in the order the guardian sees them (RF33). */
export const HELP_ANSWERS: HelpAnswerOption[] = [
  { answer: 'SCAM', label: 'É golpe', icon: 'dangerous' },
  { answer: 'SAFE', label: 'Pode seguir', icon: 'check_circle' },
  { answer: 'CALL_ME', label: 'Me liga', icon: 'call' },
];

export interface CreatedInvite {
  id: number;
  name: string;
  role: Role;
  token: string;
  expiresAt: string;
}

export interface PendingInvite {
  id: number;
  name: string;
  role: Role;
  createdAt: string;
  expiresAt: string;
}

/** One month of the guardian's dashboard (RF41); month is "2026-12". */
export interface DashboardMonth {
  month: string;
  noSigns: number;
  suspicious: number;
  likelyScam: number;
  inconclusive: number;
  avoided: number;
}

export interface ScamTypeFigure {
  code: string;
  title: string;
  count: number;
}

export interface BrandFigure {
  name: string;
  count: number;
}

/** Counts only, never a message; the months come oldest first and end with the current one. */
export interface Dashboard {
  months: DashboardMonth[];
  scamTypes: ScamTypeFigure[];
  brands: BrandFigure[];
}
