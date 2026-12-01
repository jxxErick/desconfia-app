import { HttpErrorResponse } from '@angular/common/http';

/** RFC 9457 body sent by the API (title and detail already in pt-BR). */
export interface Problem {
  type?: string;
  title?: string;
  detail?: string;
  status?: number;
  fields?: Record<string, string>;
}

const OFFLINE =
  'Sem conexão com o Desconfia. Confira a internet ou se o computador de casa está ligado.';

/** The message to show for a failed request. */
export function messageOf(error: unknown, fallback = 'Não deu certo. Tente de novo.'): string {
  if (!(error instanceof HttpErrorResponse)) {
    return fallback;
  }
  if (error.status === 0) {
    return OFFLINE;
  }
  const problem = error.error as Problem | null;
  return problem?.detail ?? fallback;
}

/** Field messages from a 400 validation problem. */
export function fieldErrorsOf(error: unknown): Record<string, string> {
  if (error instanceof HttpErrorResponse && error.status === 400) {
    return (error.error as Problem | null)?.fields ?? {};
  }
  return {};
}
