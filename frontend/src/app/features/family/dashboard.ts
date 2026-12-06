import { DashboardMonth } from './family.models';

/** The periods the guardian can pick; the API keeps up to a year. */
export const PERIODS = [3, 6, 12] as const;
export const DEFAULT_PERIOD = 6;

export type VerdictKey = 'likelyScam' | 'suspicious' | 'inconclusive' | 'noSigns';

export interface VerdictSeries {
  key: VerdictKey;
  label: string;
  icon: string;
}

/**
 * Bottom to top of each column: the scams sit on the baseline, where months compare best. Status colors, so
 * every series also has an icon and a label; "no signs" never gets a check mark, it is not "safe" (RF10).
 */
export const VERDICT_SERIES: readonly VerdictSeries[] = [
  { key: 'likelyScam', label: 'Golpe provável', icon: 'dangerous' },
  { key: 'suspicious', label: 'Suspeito', icon: 'warning' },
  { key: 'inconclusive', label: 'Não deu para analisar', icon: 'help' },
  { key: 'noSigns', label: 'Nenhum sinal de golpe', icon: 'search_check' },
];

export function totalOf(month: DashboardMonth): number {
  return month.likelyScam + month.suspicious + month.inconclusive + month.noSigns;
}

/** Suspicious or likely scam: what the scam types and brands are counted on. */
export function flaggedOf(month: DashboardMonth): number {
  return month.likelyScam + month.suspicious;
}

const LONG = new Intl.DateTimeFormat('pt-BR', { month: 'long' });
const SHORT = new Intl.DateTimeFormat('pt-BR', { month: 'short' });

function firstDay(month: string): Date {
  const [year, number] = month.split('-').map(Number);
  return new Date(year, number - 1, 1);
}

/** "2026-12" → "dezembro". */
export function monthName(month: string): string {
  return LONG.format(firstDay(month));
}

/** "2026-12" → "dez". */
export function monthShort(month: string): string {
  return SHORT.format(firstDay(month)).replace('.', '');
}

/** "2026-12" → "dezembro de 2026". */
export function monthAndYear(month: string): string {
  return `${monthName(month)} de ${month.slice(0, 4)}`;
}

function plural(count: number, one: string, many: string): string {
  return `${count} ${count === 1 ? one : many}`;
}

/** The whole month in words: what a screen reader says on a column, and what its tooltip shows. */
export function readout(month: DashboardMonth): string {
  const verdicts = VERDICT_SERIES.map((series) => `${series.label}: ${month[series.key]}`).join(
    ', ',
  );
  const total = plural(totalOf(month), 'mensagem conferida', 'mensagens conferidas');
  const avoided = plural(month.avoided, 'golpe evitado', 'golpes evitados');
  return `${monthAndYear(month.month)}: ${total} (${verdicts}); ${avoided}`;
}

/** Round ticks from zero to a top that holds the tallest column: steps of 1, 2 or 5 × 10ⁿ, about four. */
export function axisTicks(max: number): number[] {
  if (max <= 0) {
    return [0, 1];
  }
  const rough = max / 4;
  const power = 10 ** Math.floor(Math.log10(rough));
  const step = Math.max(
    1,
    Math.round([1, 2, 5, 10].map((f) => f * power).find((s) => s >= rough)!),
  );
  const ticks = [];
  for (let tick = 0; tick < max + step; tick += step) {
    ticks.push(tick);
  }
  return ticks;
}
