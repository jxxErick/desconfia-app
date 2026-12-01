import { NgComponentOutlet } from '@angular/common';
import { Component, Type, computed, input } from '@angular/core';

import { FindingView } from '../analysis.models';
import { BoletoXrayComponent } from './boleto-xray';
import { LinkXrayComponent } from './link-xray';
import { PixXrayComponent } from './pix-xray';

/** kind -> component. A new kind of x-ray = a new component + one line here (open/closed on the front too). */
export const FINDING_COMPONENTS: Record<string, Type<unknown>> = {
  BOLETO: BoletoXrayComponent,
  PIX: PixXrayComponent,
  LINK: LinkXrayComponent,
};

@Component({
  selector: 'app-finding-host',
  imports: [NgComponentOutlet],
  template: `
    @if (component(); as found) {
      <ng-container *ngComponentOutlet="found; inputs: { xray: finding().payload }" />
    }
  `,
})
export class FindingHostComponent {
  readonly finding = input.required<FindingView>();

  protected readonly component = computed(() => FINDING_COMPONENTS[this.finding().kind] ?? null);
}
