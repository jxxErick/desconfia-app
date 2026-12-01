import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { LinkXray } from '../link.models';

/** The same limits as the backend DomainAgeDetector: under 30 days is a strong sign, under 180 a weak one. */
const VERY_YOUNG_DAYS = 30;
const YOUNG_DAYS = 180;

interface AgeView {
  text: string;
  tag: string | null;
  young: boolean;
}

let nextId = 0;

/** "criado há 3 dias": the age of a site in words read at a glance. */
export function describeAge(days: number): string {
  if (days <= 0) {
    return 'criado hoje';
  }
  if (days === 1) {
    return 'criado ontem';
  }
  if (days < 60) {
    return `criado há ${days} dias`;
  }
  if (days < 730) {
    return `criado há ${Math.floor(days / 30)} meses`;
  }
  return `criado há ${Math.floor(days / 365)} anos`;
}

function ageOf({ ageStatus, ageDays }: LinkXray): AgeView | null {
  switch (ageStatus) {
    case 'FOUND':
      if (ageDays === null) {
        return { text: 'o registro não diz quando foi criado', tag: null, young: false };
      }
      if (ageDays < VERY_YOUNG_DAYS) {
        return { text: describeAge(ageDays), tag: 'site novinho', young: true };
      }
      return {
        text: describeAge(ageDays),
        tag: ageDays < YOUNG_DAYS ? 'site recente' : null,
        young: false,
      };
    case 'NOT_FOUND':
      return { text: 'o registro de domínios não encontrou este site', tag: null, young: false };
    case 'UNKNOWN':
      return { text: 'não deu para consultar agora', tag: null, young: false };
    case 'OFF':
      return null;
  }
}

/** Where the link really goes: the site at the end of the address, how old it is and whom it imitates (RF21-RF24). */
@Component({
  selector: 'app-link-xray',
  imports: [DatePipe, MatIconModule],
  templateUrl: './link-xray.html',
  styleUrl: './link-xray.scss',
})
export class LinkXrayComponent {
  readonly xray = input.required<LinkXray>();

  protected readonly titleId = `link-xray-${nextId++}`;

  /** The site that answers: the registered domain, or the IP itself. */
  protected readonly site = computed(() => this.xray().domain ?? this.xray().host);

  /** "nubank." in "nubank.conta-segura.app": what people read first, written by whoever owns the end. */
  protected readonly prefix = computed(() => {
    const { host, domain } = this.xray();
    return domain && host.endsWith('.' + domain) ? host.slice(0, host.length - domain.length) : '';
  });

  protected readonly age = computed(() => ageOf(this.xray()));

  protected readonly trouble = computed(() => {
    const xray = this.xray();
    return xray.imitatedBrand !== null || xray.flags.length > 0 || this.age()?.young === true;
  });
}
