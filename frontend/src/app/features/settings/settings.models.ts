/** The AI switch and how much of today's limit was used (GET/PUT /api/admin/ai). */
export interface AiStatus {
  /** False when the server has no Claude Code token: the switch can't turn it on. */
  configured: boolean;
  enabled: boolean;
  usedToday: number;
  dailyLimit: number;
  model: string;
}
