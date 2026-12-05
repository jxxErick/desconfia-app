import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { SwipeCardComponent, SwipeSide } from './swipe-card';

@Component({
  imports: [SwipeCardComponent],
  template: `
    <app-swipe-card
      leftLabel="É golpe"
      rightLabel="Não é golpe"
      [disabled]="disabled()"
      (swiped)="sides.push($event)"
    >
      <p>Oi mãe, troquei de número</p>
    </app-swipe-card>
  `,
})
class HostComponent {
  readonly disabled = signal(false);
  readonly sides: SwipeSide[] = [];
}

/** jsdom has PointerEvent in recent versions; MouseEvent carries clientX just the same for the handlers. */
function pointer(type: string, clientX: number): Event {
  const init = { clientX, button: 0, bubbles: true, pointerId: 1 };
  return typeof PointerEvent === 'function'
    ? new PointerEvent(type, init)
    : new MouseEvent(type, init);
}

async function render() {
  const fixture = TestBed.createComponent(HostComponent);
  await fixture.whenStable();
  const card = (fixture.nativeElement as HTMLElement).querySelector<HTMLElement>('app-swipe-card')!;
  return { fixture, host: fixture.componentInstance, card };
}

async function drag(card: HTMLElement, from: number, to: number) {
  card.dispatchEvent(pointer('pointerdown', from));
  card.dispatchEvent(pointer('pointermove', (from + to) / 2));
  card.dispatchEvent(pointer('pointermove', to));
  card.dispatchEvent(pointer('pointerup', to));
}

describe('SwipeCardComponent', () => {
  it('a long drag to the left or right decides that side', async () => {
    const { host, card } = await render();

    await drag(card, 300, 100);
    await drag(card, 100, 300);

    expect(host.sides).toEqual(['left', 'right']);
  });

  it('a short drag snaps back without deciding', async () => {
    const { fixture, host, card } = await render();

    card.dispatchEvent(pointer('pointerdown', 300));
    card.dispatchEvent(pointer('pointermove', 260));
    await fixture.whenStable();
    expect(card.style.transform).toContain('translateX(-40px)');

    card.dispatchEvent(pointer('pointerup', 260));
    await fixture.whenStable();

    expect(host.sides).toEqual([]);
    expect(card.style.transform).toBe('');
  });

  it('the arrow keys do the same as the drag', async () => {
    const { host, card } = await render();

    card.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowLeft', bubbles: true }));
    card.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));

    expect(host.sides).toEqual(['left', 'right']);
  });

  it('a disabled card does not move nor decide', async () => {
    const { fixture, host, card } = await render();
    host.disabled.set(true);
    await fixture.whenStable();

    await drag(card, 300, 50);
    card.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowLeft', bubbles: true }));

    expect(host.sides).toEqual([]);
    expect(card.getAttribute('aria-disabled')).toBe('true');
  });

  it('is reachable by keyboard and says which arrow is which', async () => {
    const { card } = await render();

    expect(card.getAttribute('tabindex')).toBe('0');
    expect(card.getAttribute('aria-label')).toContain('Seta para a esquerda: É golpe');
    expect(card.textContent).toContain('Oi mãe, troquei de número');
  });
});
