import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { BoletoXray, PixXray } from '../payment.models';
import { BoletoXrayComponent } from './boleto-xray';
import { PixXrayComponent } from './pix-xray';

registerLocaleData(localePt);

const BOLETO: BoletoXray = {
  slipKind: 'BANK_SLIP',
  source: 'LINE',
  line: '34191790010104351004779102015009116500000018990',
  barcode: '3419116500000189901790001043510047910201500',
  segments: [
    { label: 'Banco', start: 0, end: 3, role: 'BANK' },
    { label: 'Moeda', start: 3, end: 4, role: 'CURRENCY' },
    { label: 'Campo livre', start: 4, end: 9, role: 'FREE_FIELD' },
    { label: 'DV do campo 1', start: 9, end: 10, role: 'CHECK_DIGIT' },
    { label: 'Valor', start: 37, end: 47, role: 'AMOUNT' },
  ],
  bankCode: '341',
  bankName: 'ITAÚ UNIBANCO S.A.',
  utilitySegment: null,
  valueKind: null,
  amount: 189.9,
  dueDate: '2026-12-04',
  overdue: false,
  checks: [{ label: 'Campo 1', start: 0, end: 10, expected: 1, found: 1, ok: true }],
  valid: true,
};

const PIX: PixXray = {
  crcValid: true,
  crc: '1D3D',
  expectedCrc: '1D3D',
  receiverName: 'JOAO DA SILVA',
  receiverCity: 'RECIFE',
  amount: 150,
  key: '52998224725',
  keyType: 'CPF',
  keyLabel: 'CPF (pessoa física)',
  personalKey: true,
  txid: null,
  description: null,
  dynamic: false,
  dynamicHost: null,
  singleUse: false,
  problems: [],
};

function render<T>(component: new () => T, xray: unknown): HTMLElement {
  TestBed.configureTestingModule({ providers: [{ provide: LOCALE_ID, useValue: 'pt-BR' }] });
  const fixture = TestBed.createComponent(component);
  fixture.componentRef.setInput('xray', xray);
  fixture.detectChanges();
  return fixture.nativeElement as HTMLElement;
}

describe('BoletoXrayComponent', () => {
  it('shows the bank, the amount and the due date of a valid slip', () => {
    const element = render(BoletoXrayComponent, BOLETO);

    expect(text(element)).toContain('Os dígitos verificadores batem');
    expect(text(element)).toContain('341 · ITAÚ UNIBANCO S.A.');
    expect(text(element)).toContain('R$ 189,90');
    expect(text(element)).toContain('04/12/2026');
    expect(element.querySelectorAll('.piece')).toHaveLength(5);
  });

  it('marks the check digit that does not add up', () => {
    const broken: BoletoXray = {
      ...BOLETO,
      valid: false,
      checks: [{ label: 'Campo 1', start: 0, end: 10, expected: 1, found: 7, ok: false }],
    };

    const element = render(BoletoXrayComponent, broken);

    expect(text(element)).toContain('Este boleto tem números que não batem');
    expect(text(element)).toContain('Campo 1: deveria ser 1, está 7');
    expect(element.querySelector('.piece.broken')?.getAttribute('title')).toBe('DV do campo 1');
  });
});

describe('PixXrayComponent', () => {
  it('says who really gets the money', () => {
    const element = render(PixXrayComponent, PIX);

    expect(element.querySelector('h2')?.textContent?.replace(/\s+/g, ' ').trim()).toBe(
      'Você pagaria R$ 150,00 para JOAO DA SILVA em RECIFE',
    );
    expect(text(element)).toContain('chave de pessoa física');
    expect(text(element)).toContain('Código íntegro');
  });

  it('warns about a tampered code', () => {
    const element = render(PixXrayComponent, {
      ...PIX,
      crcValid: false,
      problems: ['O código de verificação (CRC) não confere.'],
    });

    expect(text(element)).toContain('Código alterado');
    expect(text(element)).toContain('Não pague este Pix');
  });
});

/** Text as read aloud: currency and dates use non-breaking spaces. */
function text(element: HTMLElement): string {
  return (element.textContent ?? '').replace(/\s+/g, ' ');
}
