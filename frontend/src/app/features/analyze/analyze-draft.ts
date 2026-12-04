import { Injectable } from '@angular/core';

export interface Draft {
  text: string;
  files: File[];
}

/**
 * What should open the analyze page already filled in: a share with a file that cannot go as it is, so the person
 * sees which one and sends the rest.
 */
@Injectable({ providedIn: 'root' })
export class AnalyzeDraft {
  private draft: Draft | null = null;

  keep(draft: Draft): void {
    this.draft = draft;
  }

  take(): Draft | null {
    const draft = this.draft;
    this.draft = null;
    return draft;
  }
}
