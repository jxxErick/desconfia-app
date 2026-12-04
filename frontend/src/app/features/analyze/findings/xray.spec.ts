import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { LinkXray } from '../link.models';
import { BoletoXray, PixXray } from '../payment.models';
import { BoletoXrayComponent } from './boleto-xray';
import { LinkXrayComponent, describeAge } from './link-xray';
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

  it('says where the number came from when there were bars', () => {
    const typed = render(BoletoXrayComponent, BOLETO);
    TestBed.resetTestingModule();
    const confirmed = render(BoletoXrayComponent, { ...BOLETO, barsConfirmed: true });
    TestBed.resetTestingModule();
    const fromBars = render(BoletoXrayComponent, { ...BOLETO, source: 'BARCODE' });

    expect(typed.querySelector('.origin')).toBeNull();
    expect(confirmed.querySelector('.origin.ok')?.textContent).toContain(
      'As barras do boleto conferem com este número',
    );
    expect(fromBars.querySelector('.origin')?.textContent).toContain('a partir das barras');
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

const LOOKALIKE: LinkXray = {
  url: 'nubank.conta-segura.app/login',
  host: 'nubank.conta-segura.app',
  domain: 'conta-segura.app',
  officialBrand: null,
  imitatedBrand: 'Nubank',
  imitatedDomain: 'nubank.com.br',
  registeredOn: '2026-11-28',
  ageDays: 3,
  ageStatus: 'FOUND',
  flags: [],
};

describe('LinkXrayComponent', () => {
  it('shows that the end of the address is what counts', () => {
    const element = render(LinkXrayComponent, LOOKALIKE);

    expect(element.querySelector('.address-bar .prefix')?.textContent).toBe('nubank.');
    expect(element.querySelector('.address-bar .site')?.textContent).toBe('conta-segura.app');
    expect(text(element)).toContain('O que vale é o final do endereço: conta-segura.app');
  });

  it('tells when the address came from a QR code', () => {
    const written = render(LinkXrayComponent, LOOKALIKE);
    TestBed.resetTestingModule();
    const scanned = render(LinkXrayComponent, { ...LOOKALIKE, fromQrCode: true });

    expect(written.querySelector('h2')?.textContent?.trim()).toBe('Este link leva para');
    expect(scanned.querySelector('h2')?.textContent?.trim()).toBe('O QR code leva para');
  });

  it('names the imitated brand, its real site and the age of the copy', () => {
    const element = render(LinkXrayComponent, LOOKALIKE);

    expect(element.querySelector('.seal.bad')?.textContent).toContain('Parece Nubank, mas não é');
    expect(element.querySelector('.facts dt')?.textContent).toBe('Site oficial de Nubank');
    expect(element.querySelector('.facts dd')?.textContent).toBe('nubank.com.br');
    expect(text(element)).toContain('criado há 3 dias (registrado em 28/11/2026)');
    expect(element.querySelector('.tag.bad')?.textContent).toBe('site novinho');
    expect(text(element)).toContain('Não clique');
  });

  it('trusts an official site without asking its age', () => {
    const element = render(LinkXrayComponent, {
      ...LOOKALIKE,
      url: 'https://www.itau.com.br',
      host: 'www.itau.com.br',
      domain: 'itau.com.br',
      officialBrand: 'Itaú',
      imitatedBrand: null,
      imitatedDomain: null,
      registeredOn: null,
      ageDays: null,
      ageStatus: 'OFF',
    });

    expect(element.querySelector('.seal.ok')?.textContent).toContain('Site oficial de Itaú');
    expect(text(element)).not.toContain('Idade do site');
    expect(text(element)).toContain('O endereço é oficial');
  });

  it('lists the warning signs of an address made of numbers', () => {
    const element = render(LinkXrayComponent, {
      ...LOOKALIKE,
      url: 'http://189.10.20.30/pix',
      host: '189.10.20.30',
      domain: null,
      imitatedBrand: null,
      imitatedDomain: null,
      ageStatus: 'OFF',
      flags: ['Endereço com números (IP) no lugar do nome', 'Sem cadeado (http)'],
    });

    expect(element.querySelector('.address-bar .site')?.textContent).toBe('189.10.20.30');
    expect(element.querySelector('.hint')).toBeNull();
    expect(element.querySelectorAll('.problems li')).toHaveLength(2);
    expect(text(element)).toContain('Não clique');
  });

  it('stays calm about an old site with nothing wrong', () => {
    const element = render(LinkXrayComponent, {
      ...LOOKALIKE,
      url: 'lojadaana.com.br',
      host: 'lojadaana.com.br',
      domain: 'lojadaana.com.br',
      imitatedBrand: null,
      imitatedDomain: null,
      registeredOn: '2024-05-20',
      ageDays: 925,
    });

    expect(text(element)).toContain('criado há 2 anos');
    expect(element.querySelector('.tag')).toBeNull();
    expect(element.querySelector('.seal')).toBeNull();
    expect(text(element)).toContain('Não vimos nada de errado no endereço');
  });

  it('says when the registry could not be asked', () => {
    const element = render(LinkXrayComponent, {
      ...LOOKALIKE,
      registeredOn: null,
      ageDays: null,
      ageStatus: 'UNKNOWN',
    });

    expect(text(element)).toContain('não deu para consultar agora');
  });
});

describe('describeAge', () => {
  it.each([
    [0, 'criado hoje'],
    [1, 'criado ontem'],
    [3, 'criado há 3 dias'],
    [59, 'criado há 59 dias'],
    [90, 'criado há 3 meses'],
    [729, 'criado há 24 meses'],
    [800, 'criado há 2 anos'],
  ])('%i days is "%s"', (days, words) => {
    expect(describeAge(days)).toBe(words);
  });
});

/** Text as read aloud: currency and dates use non-breaking spaces. */
function text(element: HTMLElement): string {
  return (element.textContent ?? '').replace(/\s+/g, ' ');
}
