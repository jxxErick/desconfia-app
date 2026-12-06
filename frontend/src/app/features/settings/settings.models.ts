/** One detector, switched and weighed by the guardian (GET /api/admin/detectors, RF43). */
export interface DetectorSetting {
  id: string;
  title: string;
  /** MESSAGE, LINK or PAYMENT; OTHER for one the catalog forgot. */
  group: string;
  enabled: boolean;
  /** From 0.25 to 2; 1 is normal. */
  weight: number;
  /** Analyses of the last 90 days where it found something. */
  fired: number;
}

/** A period the guardian can choose, and what choosing it would erase now. */
export interface RetentionOption {
  days: number;
  /** Analyses older than this that still keep their text: the next cleanup erases them if this is chosen. */
  erasesNow: number;
}

/** How long messages keep their text, prints and x-rays (GET/PUT /api/admin/retention, RF44). */
export interface Retention {
  days: number;
  /** Shortest first. */
  options: RetentionOption[];
}

/** The AI switch and how much of today's limit was used (GET/PUT /api/admin/ai). */
export interface AiStatus {
  /** False when the server has no Claude Code token: the switch can't turn it on. */
  configured: boolean;
  enabled: boolean;
  usedToday: number;
  dailyLimit: number;
  model: string;
}
