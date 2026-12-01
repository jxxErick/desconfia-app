import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { BoletoXray, SegmentRole } from '../payment.models';

interface Piece {
  label: string;
  digits: string;
  role: SegmentRole;
  broken: boolean;
}

const LEGEND: { role: SegmentRole; label: string }[] = [
  { role: 'BANK', label: 'Banco' },
  { role: 'DUE_FACTOR', label: 'Vencimento' },
  { role: 'AMOUNT', label: 'Valor' },
  { role: 'CHECK_DIGIT', label: 'Dígitos verificadores' },
  { role: 'FREE_FIELD', label: 'Dados do banco' },
];

/** The boleto line in colored blocks plus what each part says (RF15, RF16). */
@Component({
  selector: 'app-boleto-xray',
  imports: [CurrencyPipe, DatePipe, MatIconModule],
  templateUrl: './boleto-xray.html',
  styleUrl: './boleto-xray.scss',
})
export class BoletoXrayComponent {
  readonly xray = input.required<BoletoXray>();

  protected readonly failing = computed(() => this.xray().checks.filter((check) => !check.ok));

  protected readonly pieces = computed<Piece[]>(() => {
    const xray = this.xray();
    const brokenDigits = new Set(this.failing().map((check) => check.end - 1));
    return xray.segments.map((segment) => ({
      label: segment.label,
      digits: xray.line.slice(segment.start, segment.end),
      role: segment.role,
      broken: isCheckDigit(segment.role) && brokenDigits.has(segment.start),
    }));
  });

  protected readonly legend = computed(() => {
    const roles = new Set(this.xray().segments.map((segment) => segment.role));
    return LEGEND.filter((item) => roles.has(item.role));
  });

  protected readonly isBankSlip = computed(() => this.xray().slipKind === 'BANK_SLIP');
}

function isCheckDigit(role: SegmentRole): boolean {
  return role === 'CHECK_DIGIT' || role === 'GENERAL_CHECK_DIGIT';
}
