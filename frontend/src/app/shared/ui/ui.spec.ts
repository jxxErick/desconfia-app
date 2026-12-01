import { TestBed } from '@angular/core/testing';

import { GolpometerComponent } from './golpometer';
import { Highlight, HighlightedTextComponent, segmentsOf } from './highlighted-text';

const HIGH: Highlight = {
  start: 8,
  end: 25,
  rank: 3,
  tone: 'high',
  title: 'Número novo',
  why: 'porque',
};

describe('segmentsOf', () => {
  it('splits the text at the highlight edges', () => {
    const segments = segmentsOf('Oi mãe, troquei de número 🙏', [HIGH]);

    expect(segments.map((segment) => segment.text)).toEqual([
      'Oi mãe, ',
      'troquei de número',
      ' 🙏',
    ]);
    expect(segments[1].highlight).toBe(HIGH);
  });

  it('lets the strongest highlight win where two overlap', () => {
    const low: Highlight = { ...HIGH, start: 0, end: 15, rank: 1, tone: 'low', title: 'Baixo' };

    const segments = segmentsOf('Oi mãe, troquei de número', [low, HIGH]);

    expect(segments.find((segment) => segment.text === 'troquei')?.highlight?.title).toBe(
      'Número novo',
    );
  });

  it('ignores highlights outside the text', () => {
    expect(segmentsOf('curto', [{ ...HIGH, start: 2, end: 99 }])).toEqual([
      { text: 'curto', highlight: null },
    ]);
  });
});

describe('HighlightedTextComponent', () => {
  it('marks the suspicious part and explains it on tap', async () => {
    const fixture = TestBed.createComponent(HighlightedTextComponent);
    fixture.componentRef.setInput('text', 'Oi mãe, troquei de número 🙏');
    fixture.componentRef.setInput('highlights', [HIGH]);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    const mark = element.querySelector('mark')!;
    expect(mark.textContent).toBe('troquei de número');

    mark.click();
    await fixture.whenStable();

    expect(element.querySelector('[role="note"]')?.textContent).toContain('porque');
  });
});

describe('GolpometerComponent', () => {
  it('points the needle at the score and reads it aloud', async () => {
    const fixture = TestBed.createComponent(GolpometerComponent);
    fixture.componentRef.setInput('score', 96);
    fixture.componentRef.setInput('label', 'Golpe provável');
    fixture.componentRef.setInput('verdict', 'LIKELY_SCAM');
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('svg')?.getAttribute('aria-label')).toBe(
      'Golpômetro: 96 de 100, Golpe provável',
    );
    expect((element.querySelector('.needle') as SVGElement).style.transform).toBe(
      'rotate(82.8deg)',
    );
    expect(element.querySelector('figure')?.classList).toContain('verdict-scam');
  });

  it('waits while there is no score', async () => {
    const fixture = TestBed.createComponent(GolpometerComponent);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Analisando…');
  });
});
