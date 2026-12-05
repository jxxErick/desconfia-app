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

    expect(segments.map((segment) => [segment.text, segment.highlight?.title])).toEqual([
      ['Oi mãe, ', 'Baixo'],
      ['troquei de número', 'Número novo'],
    ]);
  });

  it('ignores highlights outside the text', () => {
    expect(segmentsOf('curto', [{ ...HIGH, start: 2, end: 99 }])).toEqual([
      { text: 'curto', highlight: null, joinsBefore: false, joinsAfter: false },
    ]);
  });

  it('keeps one part where a weaker highlight sits inside a stronger one', () => {
    const text = 'Oi! Faz um Pix de R$ 1.850,00 pra mim?';
    const money = {
      ...HIGH,
      ...span(text, 'Faz um Pix de R$ 1.850,00 pra mim?'),
      title: 'Dinheiro',
    };
    const pix = { ...HIGH, ...span(text, 'Faz um Pix'), rank: 2, tone: 'medium' as const };

    const segments = segmentsOf(text, [pix, money]);

    expect(segments.map((segment) => segment.text)).toEqual([
      'Oi! ',
      'Faz um Pix de R$ 1.850,00 pra mim?',
    ]);
    expect(segments[1].highlight).toBe(money);
    expect(segments[1].joinsBefore).toBe(false);
  });

  it('joins marked parts that touch, so no false space shows between them', () => {
    const text = 'Oi mãe, troquei de número, salva esse aqui. Beijos';
    const whole = { ...HIGH, ...span(text, 'Oi mãe, troquei de número, salva esse aqui.') };
    const number = { ...HIGH, ...span(text, 'troquei de número'), rank: 4 };

    const segments = segmentsOf(text, [whole, number]);

    expect(
      segments.map((segment) => [segment.text, segment.joinsBefore, segment.joinsAfter]),
    ).toEqual([
      ['Oi mãe, ', false, true],
      ['troquei de número', true, true],
      [', salva esse aqui.', true, false],
      [' Beijos', false, false],
    ]);
  });
});

function span(text: string, part: string): { start: number; end: number } {
  const start = text.indexOf(part);
  return { start, end: start + part.length };
}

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

  it('draws touching parts without the gap on the shared side', async () => {
    const fixture = TestBed.createComponent(HighlightedTextComponent);
    fixture.componentRef.setInput('text', 'Oi mãe, troquei de número');
    fixture.componentRef.setInput('highlights', [
      { ...HIGH, start: 0, end: 8, rank: 2, tone: 'medium' },
      HIGH,
    ]);
    await fixture.whenStable();

    const marks = [...(fixture.nativeElement as HTMLElement).querySelectorAll('mark')];
    expect(marks.map((mark) => [...mark.classList].sort())).toEqual([
      ['joins-after', 'tone-medium'],
      ['joins-before', 'tone-high'],
    ]);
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
