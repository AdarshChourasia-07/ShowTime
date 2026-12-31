import { Component, computed, input } from '@angular/core';

const GRADIENTS = [
  ['#ff4d5e', '#6a1b9a'],
  ['#ff9a3c', '#c2185b'],
  ['#00b4d8', '#3a0ca3'],
  ['#2ec4b6', '#1b4332'],
  ['#f72585', '#3f37c9'],
  ['#ffb547', '#9d0208'],
];

/**
 * Generated poster art: the demo catalogue has no images, so each title gets a stable gradient
 * (picked from its id) with the title set in large type. A real posterUrl is used when present.
 */
@Component({
  selector: 'app-poster',
  template: `
    <div class="poster" [class.small]="size() === 'sm'" [style.background]="background()">
      @if (posterUrl()) {
        <img [src]="posterUrl()" [alt]="title()" />
      } @else {
        <span class="type">{{ typeLabel() }}</span>
        <span class="title">{{ title() }}</span>
        <span class="glow"></span>
      }
    </div>
  `,
  styles: `
    :host { display: block; }
    .poster {
      position: relative;
      aspect-ratio: 2 / 3;
      border-radius: 14px;
      overflow: hidden;
      display: flex;
      flex-direction: column;
      justify-content: flex-end;
      padding: 14px;
      box-sizing: border-box;
      box-shadow: 0 14px 34px rgba(0, 0, 0, 0.45), inset 0 0 0 1px rgba(255, 255, 255, 0.08);
      isolation: isolate;
    }
    .poster::before {
      content: '';
      position: absolute;
      inset: 0;
      background:
        radial-gradient(circle at 30% 20%, rgba(255,255,255,0.35), transparent 40%),
        repeating-linear-gradient(135deg, rgba(255,255,255,0.05) 0 2px, transparent 2px 12px);
      z-index: -1;
    }
    .poster::after {
      content: '';
      position: absolute;
      inset: 40% 0 0;
      background: linear-gradient(180deg, transparent, rgba(0, 0, 0, 0.75));
      z-index: -1;
    }
    img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; }
    .type {
      position: absolute;
      top: 12px;
      left: 12px;
      padding: 3px 8px;
      border-radius: 999px;
      font-size: 10px;
      font-weight: 700;
      letter-spacing: 0.12em;
      background: rgba(0, 0, 0, 0.35);
      backdrop-filter: blur(6px);
    }
    .title {
      font-size: 20px;
      font-weight: 800;
      line-height: 1.1;
      letter-spacing: -0.02em;
      text-shadow: 0 2px 12px rgba(0, 0, 0, 0.5);
    }
    .small { padding: 8px; border-radius: 10px; }
    .small .title { font-size: 12px; }
    .small .type { display: none; }
  `,
})
export class Poster {
  readonly id = input.required<number>();
  readonly title = input.required<string>();
  readonly type = input<string>('MOVIE');
  readonly posterUrl = input<string | null>(null);
  readonly size = input<'md' | 'sm'>('md');

  protected readonly background = computed(() => {
    const [a, b] = GRADIENTS[Math.abs(this.id()) % GRADIENTS.length];
    return `linear-gradient(160deg, ${a}, ${b})`;
  });

  protected readonly typeLabel = computed(() => this.type().toUpperCase());
}
