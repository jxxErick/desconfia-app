import { CurrencyPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { PixXray } from '../payment.models';

/** A "receipt" of what the Pix code really does: who gets how much, and whether it was tampered with (RF19). */
@Component({
  selector: 'app-pix-xray',
  imports: [CurrencyPipe, MatIconModule],
  templateUrl: './pix-xray.html',
  styleUrl: './pix-xray.scss',
})
export class PixXrayComponent {
  readonly xray = input.required<PixXray>();

  protected readonly receiver = computed(() => this.xray().receiverName || 'alguém sem nome');
  protected readonly trouble = computed(
    () => !this.xray().crcValid || this.xray().problems.length > 0,
  );
}
