import { Component, DestroyRef, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

/** Reads the explanation aloud in Portuguese (RF40); hidden where the browser has no speech. */
@Component({
  selector: 'app-speak-button',
  imports: [MatButtonModule, MatIconModule],
  template: `
    @if (supported) {
      <button mat-stroked-button type="button" (click)="toggle()">
        <mat-icon>{{ speaking() ? 'stop_circle' : 'volume_up' }}</mat-icon>
        {{ speaking() ? 'Parar' : 'Ouvir' }}
      </button>
    }
  `,
})
export class SpeakButtonComponent {
  readonly text = input.required<string>();

  protected readonly supported = typeof window !== 'undefined' && 'speechSynthesis' in window;
  protected readonly speaking = signal(false);

  constructor() {
    inject(DestroyRef).onDestroy(() => this.stop());
  }

  protected toggle(): void {
    if (this.speaking()) {
      this.stop();
      return;
    }
    const utterance = new SpeechSynthesisUtterance(this.text());
    utterance.lang = 'pt-BR';
    utterance.rate = 0.95;
    utterance.onend = () => this.speaking.set(false);
    window.speechSynthesis.cancel();
    window.speechSynthesis.speak(utterance);
    this.speaking.set(true);
  }

  private stop(): void {
    if (this.supported) {
      window.speechSynthesis.cancel();
    }
    this.speaking.set(false);
  }
}
