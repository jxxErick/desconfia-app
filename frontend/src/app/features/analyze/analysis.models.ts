/** Mirrors of br.dev.erick.scamradar.analysis.dto. */

export type Severity = 'INFO' | 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type Verdict = 'NO_SIGNS' | 'SUSPICIOUS' | 'LIKELY_SCAM' | 'INCONCLUSIVE';
export type AnalysisStatus = 'RUNNING' | 'DONE' | 'FAILED';
export type VerdictTone = 'scam' | 'suspicious' | 'clear' | 'unknown';

/** The color family of a verdict: the global tone-* classes. */
export function verdictTone(verdict: Verdict | null): VerdictTone {
  switch (verdict) {
    case 'LIKELY_SCAM':
      return 'scam';
    case 'SUSPICIOUS':
      return 'suspicious';
    case 'NO_SIGNS':
      return 'clear';
    default:
      return 'unknown';
  }
}

export interface SignalView {
  code: string;
  severity: Severity;
  confidence: number;
  title: string;
  why: string;
  start: number | null;
  end: number | null;
  scamType: string;
}

export interface FindingView {
  kind: string;
  payload: unknown;
}

/** A print, photo or PDF sent with the analysis; the bytes come from /api/analyses/{id}/files/{fileId}. */
export interface FileView {
  id: number;
  name: string;
  mediaType: string;
  size: number;
}

export interface AnalysisView {
  id: string;
  status: AnalysisStatus;
  source: string;
  ownerName: string;
  text: string | null;
  files: FileView[];
  score: number | null;
  verdict: Verdict | null;
  verdictLabel: string | null;
  scamType: string | null;
  scamTitle: string | null;
  summary: string | null;
  whatToDo: string[];
  aiUsed: boolean;
  signals: SignalView[];
  findings: FindingView[];
  notChecked: number;
  createdAt: string;
  completedAt: string | null;
  /** When retention erased the text, the files and the x-rays (RF44). */
  purgedAt: string | null;
}

export interface AnalysisSummary {
  id: string;
  ownerName: string;
  status: AnalysisStatus;
  score: number | null;
  verdict: Verdict | null;
  verdictLabel: string | null;
  scamTitle: string | null;
  preview: string;
  createdAt: string;
}

export interface HistoryPage {
  items: AnalysisSummary[];
  nextBefore: string | null;
}

export const SEVERITY_ORDER: Record<Severity, number> = {
  INFO: 0,
  LOW: 1,
  MEDIUM: 2,
  HIGH: 3,
  CRITICAL: 4,
};

export const SEVERITY_LABELS: Record<Severity, string> = {
  INFO: 'Contexto',
  LOW: 'Baixo',
  MEDIUM: 'Médio',
  HIGH: 'Alto',
  CRITICAL: 'Crítico',
};
