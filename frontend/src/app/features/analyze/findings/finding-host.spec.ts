import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { FindingHostComponent } from './finding-host';

registerLocaleData(localePt);

describe('FindingHostComponent', () => {
  function render(kind: string, payload: unknown): HTMLElement {
    TestBed.configureTestingModule({ providers: [{ provide: LOCALE_ID, useValue: 'pt-BR' }] });
    const fixture = TestBed.createComponent(FindingHostComponent);
    fixture.componentRef.setInput('finding', { kind, payload });
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('picks the component by kind', () => {
    const element = render('PIX', {
      crcValid: true,
      crc: '1D3D',
      expectedCrc: '1D3D',
      receiverName: 'LOJA',
      receiverCity: 'SAO PAULO',
      amount: null,
      key: null,
      keyType: null,
      keyLabel: null,
      personalKey: false,
      txid: null,
      description: null,
      dynamic: false,
      dynamicHost: null,
      singleUse: false,
      problems: [],
    });

    expect(element.querySelector('app-pix-xray')).not.toBeNull();
  });

  it('shows nothing for a kind it does not know yet', () => {
    const element = render('SOMETHING_NEW', {});

    expect(element.children.length).toBe(0);
  });
});
