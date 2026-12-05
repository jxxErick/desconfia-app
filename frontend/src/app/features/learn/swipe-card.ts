import { Component, ElementRef, computed, inject, input, output, signal } from '@angular/core';

/** Which way the card went. */
export type SwipeSide = 'left' | 'right';

/** Drags shorter than this snap back; the stamp of the side fills up on the way. */
const MIN_THRESHOLD = 80;
const MAX_THRESHOLD = 140;

/**
 * A card to drag to one side (pointer events: finger, pen or mouse); vertical moves stay with the page. With focus,
 * the arrow keys do the same. The page also shows buttons, the main way for whoever does not drag (RF38).
 */
@Component({
  selector: 'app-swipe-card',
  template: `
    <span class="stamp stamp-left" [style.opacity]="leftHint()" aria-hidden="true">{{
      leftLabel()
    }}</span>
    <span class="stamp stamp-right" [style.opacity]="rightHint()" aria-hidden="true">{{
      rightLabel()
    }}</span>
    <ng-content />
  `,
  styleUrl: './swipe-card.scss',
  host: {
    class: 'card',
    tabindex: '0',
    role: 'group',
    'aria-keyshortcuts': 'ArrowLeft ArrowRight',
    '[attr.aria-label]': 'label()',
    '[attr.aria-disabled]': 'disabled()',
    '[class.dragging]': 'dragging()',
    '[style.transform]': 'transform()',
    '(pointerdown)': 'start($event)',
    '(pointermove)': 'move($event)',
    '(pointerup)': 'end($event)',
    '(pointercancel)': 'reset()',
    '(keydown.arrowleft)': 'key($event, "left")',
    '(keydown.arrowright)': 'key($event, "right")',
  },
})
export class SwipeCardComponent {
  readonly leftLabel = input.required<string>();
  readonly rightLabel = input.required<string>();
  readonly disabled = input(false);
  readonly swiped = output<SwipeSide>();

  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef);
  private drag: { x: number; pointerId: number } | null = null;

  protected readonly offset = signal(0);
  protected readonly dragging = signal(false);
  private readonly threshold = signal(MIN_THRESHOLD);

  protected readonly label = computed(
    () =>
      `Mensagem. Seta para a esquerda: ${this.leftLabel()}. Seta para a direita: ${this.rightLabel()}.`,
  );
  protected readonly transform = computed(() => {
    const offset = this.offset();
    return offset === 0 ? '' : `translateX(${offset}px) rotate(${offset / 25}deg)`;
  });
  protected readonly leftHint = computed(() => this.hint(-this.offset()));
  protected readonly rightHint = computed(() => this.hint(this.offset()));

  /** For the page: the next card takes the focus (keyboard users go on with the arrows) and comes into view. */
  reveal(): void {
    const element = this.element.nativeElement;
    element.focus({ preventScroll: true });
    element.scrollIntoView?.({ block: 'nearest', behavior: 'smooth' });
  }

  protected start(event: PointerEvent): void {
    if (this.disabled() || event.button !== 0) {
      return;
    }
    const element = this.element.nativeElement;
    const width = element.getBoundingClientRect().width;
    this.threshold.set(Math.min(MAX_THRESHOLD, Math.max(MIN_THRESHOLD, width * 0.25)));
    this.drag = { x: event.clientX, pointerId: event.pointerId };
    this.dragging.set(true);
    element.setPointerCapture?.(event.pointerId);
  }

  protected move(event: PointerEvent): void {
    if (this.drag && event.pointerId === this.drag.pointerId) {
      this.offset.set(event.clientX - this.drag.x);
    }
  }

  protected end(event: PointerEvent): void {
    if (!this.drag || event.pointerId !== this.drag.pointerId) {
      return;
    }
    const offset = event.clientX - this.drag.x;
    this.reset();
    if (Math.abs(offset) >= this.threshold()) {
      this.swiped.emit(offset < 0 ? 'left' : 'right');
    }
  }

  protected reset(): void {
    this.drag = null;
    this.dragging.set(false);
    this.offset.set(0);
  }

  protected key(event: Event, side: SwipeSide): void {
    if (this.disabled()) {
      return;
    }
    event.preventDefault();
    this.swiped.emit(side);
  }

  private hint(towards: number): number {
    return Math.min(1, Math.max(0, towards / this.threshold()));
  }
}
