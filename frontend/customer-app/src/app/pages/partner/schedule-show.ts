import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../../core/booking.api';
import { Content, SeatCategory } from '../../core/catalog.models';
import { PartnerApi } from '../../core/partner.api';
import { PartnerVenue, Screen } from '../../core/partner.models';

const DEFAULT_PRICES: Record<SeatCategory, number> = { REGULAR: 250, PREMIUM: 400, RECLINER: 750 };
const CATEGORY_NAMES: Record<SeatCategory, string> = { REGULAR: 'Regular', PREMIUM: 'Premium', RECLINER: 'Recliner' };

function tomorrow(): string {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** Schedule a show: pick what, where (venue -> screen), when, and the price for each seat category. */
@Component({
  selector: 'app-schedule-show',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <header class="ph-head">
      <div>
        <h1>Schedule a show</h1>
        <p>Shows can't overlap on the same screen (a 30-minute turnaround is kept free after each one)</p>
      </div>
    </header>

    @if (created()) {
      <div class="ph-ok">
        <span class="material-icons">check_circle</span>
        Scheduled for {{ created()!.when | date: 'EEE d MMM, h:mm a' }}. It's on sale now.
        <a [routerLink]="['/shows', created()!.id]">View seat map</a> ·
        <a routerLink="/partner">Back to shows</a>
      </div>
    }
    @if (error()) {
      <div class="st-alert gap"><span class="material-icons">error_outline</span>{{ error() }}</div>
    }

    <form class="st-card ph-panel" [formGroup]="form" (ngSubmit)="submit()">
      <h2>What and where</h2>
      <div class="ph-grid">
        <mat-form-field appearance="outline" class="ph-full">
          <mat-label>Movie or event</mat-label>
          <mat-select formControlName="contentId">
            @for (c of contents(); track c.id) {
              <mat-option [value]="c.id">{{ c.title }} · {{ c.language }} · {{ c.durationMinutes }} min</mat-option>
            }
          </mat-select>
          <mat-hint><a routerLink="/partner/content">Add a new movie or event</a></mat-hint>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Venue</mat-label>
          <mat-select formControlName="venueId" (selectionChange)="loadScreens($event.value)">
            @for (v of venues(); track v.id) {
              <mat-option [value]="v.id">{{ v.name }} · {{ v.cityName }}</mat-option>
            }
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Screen</mat-label>
          <mat-select formControlName="screenId" (selectionChange)="loadCategories($event.value)">
            @for (s of screens(); track s.id) {
              <mat-option [value]="s.id">{{ s.name }} · {{ s.totalSeats }} seats</mat-option>
            }
          </mat-select>
          @if (form.controls.venueId.value && screens().length === 0) {
            <mat-hint><a routerLink="/partner/venues">This venue has no screens yet</a></mat-hint>
          }
        </mat-form-field>
      </div>

      <h2>When</h2>
      <div class="ph-grid">
        <mat-form-field appearance="outline">
          <mat-label>Date</mat-label>
          <input matInput type="date" formControlName="date" [min]="minDate" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Start time</mat-label>
          <input matInput type="time" formControlName="time" />
        </mat-form-field>
      </div>

      <h2>Ticket prices (₹)</h2>
      @if (categories().length === 0) {
        <p class="muted">Choose a screen to set prices for its seat types.</p>
      }
      <div class="ph-grid" [formGroup]="form.controls.prices">
        @for (c of categories(); track c) {
          <mat-form-field appearance="outline">
            <mat-label>{{ names[c] }}</mat-label>
            <input matInput type="number" min="0" [formControlName]="c" />
          </mat-form-field>
        }
      </div>

      <div class="ph-actions">
        <button class="st-btn primary" type="submit" [disabled]="form.invalid || categories().length === 0 || saving()">
          <span class="material-icons">event_available</span> {{ saving() ? 'Scheduling…' : 'Schedule show' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .gap { margin-bottom: 16px; }
    .muted { color: var(--st-muted); font-size: 14px; margin: 0 0 12px; }
    h2 { margin-top: 8px !important; }
    mat-hint a { color: var(--st-gold); }
  `,
})
export class ScheduleShow implements OnInit {
  private readonly api = inject(PartnerApi);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly contents = signal<Content[]>([]);
  protected readonly venues = signal<PartnerVenue[]>([]);
  protected readonly screens = signal<Screen[]>([]);
  protected readonly categories = signal<SeatCategory[]>([]);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly created = signal<{ id: number; when: string } | null>(null);
  protected readonly names = CATEGORY_NAMES;
  protected readonly minDate = new Date().toISOString().slice(0, 10);

  protected readonly form = this.fb.group({
    contentId: this.fb.control<number | null>(null, Validators.required),
    venueId: this.fb.control<number | null>(null, Validators.required),
    screenId: this.fb.control<number | null>(null, Validators.required),
    date: [tomorrow(), Validators.required],
    time: ['18:30', Validators.required],
    prices: this.fb.group({
      REGULAR: [DEFAULT_PRICES.REGULAR, [Validators.required, Validators.min(0)]],
      PREMIUM: [DEFAULT_PRICES.PREMIUM, [Validators.required, Validators.min(0)]],
      RECLINER: [DEFAULT_PRICES.RECLINER, [Validators.required, Validators.min(0)]],
    }),
  });

  async ngOnInit(): Promise<void> {
    try {
      const [contents, venues] = await Promise.all([this.api.contents(), this.api.myVenues()]);
      this.contents.set(contents);
      this.venues.set(venues);
      if (venues.length === 1) {
        this.form.controls.venueId.setValue(venues[0].id);
        await this.loadScreens(venues[0].id);
      }
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not load your venues and titles.'));
    }
  }

  protected async loadScreens(venueId: number): Promise<void> {
    this.form.controls.screenId.reset(null);
    this.categories.set([]);
    this.screens.set(await this.api.screens(venueId));
    if (this.screens().length === 1) {
      this.form.controls.screenId.setValue(this.screens()[0].id);
      await this.loadCategories(this.screens()[0].id);
    }
  }

  /** Only ask for prices of seat types this screen actually has. */
  protected async loadCategories(screenId: number): Promise<void> {
    const layout = await this.api.layout(screenId);
    const present = new Set(layout.seats.map((s) => s.category));
    this.categories.set((['RECLINER', 'PREMIUM', 'REGULAR'] as SeatCategory[]).filter((c) => present.has(c)));
  }

  protected async submit(): Promise<void> {
    if (this.form.invalid) {
      return;
    }
    const v = this.form.getRawValue();
    const startsAt = new Date(`${v.date}T${v.time}`); // the partner's local time
    const prices: Partial<Record<SeatCategory, number>> = {};
    for (const c of this.categories()) {
      prices[c] = Number(v.prices[c]);
    }
    this.saving.set(true);
    this.error.set(null);
    this.created.set(null);
    try {
      const show = (await this.api.createShow({
        contentId: v.contentId!,
        screenId: v.screenId!,
        startsAt: startsAt.toISOString(),
        prices,
      })) as { id: number };
      this.created.set({ id: show.id, when: startsAt.toISOString() });
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not schedule this show.'));
    } finally {
      this.saving.set(false);
    }
  }
}
