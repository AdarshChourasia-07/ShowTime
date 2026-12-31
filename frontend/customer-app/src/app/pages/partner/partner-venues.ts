import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { errorMessage } from '../../core/booking.api';
import { City, SeatCategory } from '../../core/catalog.models';
import { PartnerApi } from '../../core/partner.api';
import { PartnerVenue, Screen } from '../../core/partner.models';

const STANDARD_LAYOUT: { label: string; seats: number; category: SeatCategory }[] = [
  { label: 'A', seats: 12, category: 'REGULAR' },
  { label: 'B', seats: 12, category: 'REGULAR' },
  { label: 'C', seats: 12, category: 'REGULAR' },
  { label: 'D', seats: 12, category: 'REGULAR' },
  { label: 'E', seats: 12, category: 'PREMIUM' },
  { label: 'F', seats: 12, category: 'PREMIUM' },
  { label: 'G', seats: 8, category: 'RECLINER' },
];

/** Venues & screens: add a venue, then add screens to it with a row-by-row seat layout. */
@Component({
  selector: 'app-partner-venues',
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <header class="ph-head">
      <div>
        <h1>Venues &amp; screens</h1>
        <p>Each screen has a fixed seat layout; shows are scheduled on screens</p>
      </div>
    </header>

    @if (ok()) {
      <div class="ph-ok"><span class="material-icons">check_circle</span>{{ ok() }}</div>
    }
    @if (error()) {
      <div class="st-alert gap"><span class="material-icons">error_outline</span>{{ error() }}</div>
    }

    <section class="venues">
      @for (v of venues(); track v.id) {
        <article class="st-card venue">
          <div class="venue-head">
            <span class="material-icons">theaters</span>
            <div>
              <strong>{{ v.name }}</strong>
              <span>{{ v.address }} · {{ v.cityName }}</span>
            </div>
          </div>
          <div class="screens">
            @for (s of screensOf(v.id); track s.id) {
              <span class="st-chip">{{ s.name }} · {{ s.totalSeats }} seats</span>
            } @empty {
              <span class="muted">No screens yet</span>
            }
          </div>
        </article>
      } @empty {
        <p class="muted">You don't have a venue yet. Add one below.</p>
      }
    </section>

    <div class="forms">
      <form class="st-card ph-panel" [formGroup]="venueForm" (ngSubmit)="addVenue()">
        <h2>Add a venue</h2>
        <mat-form-field appearance="outline">
          <mat-label>Venue name</mat-label>
          <input matInput formControlName="name" placeholder="Galaxy Cinemas Andheri" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Address</mat-label>
          <input matInput formControlName="address" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>City</mat-label>
          <mat-select formControlName="cityCode">
            @for (c of cities(); track c.code) {
              <mat-option [value]="c.code">{{ c.name }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <button class="st-btn primary" type="submit" [disabled]="venueForm.invalid || saving()">
          <span class="material-icons">add_business</span> Add venue
        </button>
      </form>

      <form class="st-card ph-panel" [formGroup]="screenForm" (ngSubmit)="addScreen()">
        <h2>Add a screen</h2>
        <div class="ph-grid">
          <mat-form-field appearance="outline">
            <mat-label>Venue</mat-label>
            <mat-select formControlName="venueId">
              @for (v of venues(); track v.id) {
                <mat-option [value]="v.id">{{ v.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Screen name</mat-label>
            <input matInput formControlName="name" placeholder="Audi 2" />
          </mat-form-field>
        </div>

        <div class="rows-head">
          <strong>Seat rows</strong>
          <span>{{ totalSeats() }} seats</span>
          <button type="button" class="st-btn text" (click)="useStandard()">Use standard layout</button>
        </div>
        <div formArrayName="rows" class="rows">
          @for (row of rows.controls; track row; let i = $index) {
            <div class="row" [formGroupName]="i">
              <mat-form-field appearance="outline" class="lbl">
                <mat-label>Row</mat-label>
                <input matInput formControlName="label" maxlength="2" />
              </mat-form-field>
              <mat-form-field appearance="outline" class="num">
                <mat-label>Seats</mat-label>
                <input matInput type="number" min="1" max="60" formControlName="seats" />
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Type</mat-label>
                <mat-select formControlName="category">
                  <mat-option value="REGULAR">Regular</mat-option>
                  <mat-option value="PREMIUM">Premium</mat-option>
                  <mat-option value="RECLINER">Recliner</mat-option>
                </mat-select>
              </mat-form-field>
              <button type="button" class="icon-btn" (click)="rows.removeAt(i)" [disabled]="rows.length === 1"
                      aria-label="Remove row"><span class="material-icons">close</span></button>
            </div>
          }
        </div>
        <div class="ph-actions">
          <button type="button" class="st-btn ghost" (click)="addRow()"><span class="material-icons">add</span> Add row</button>
          <button class="st-btn primary" type="submit" [disabled]="screenForm.invalid || saving()">
            <span class="material-icons">event_seat</span> Create screen
          </button>
        </div>
      </form>
    </div>
  `,
  styles: `
    .gap { margin-bottom: 16px; }
    .muted { color: var(--st-muted); font-size: 14px; }
    .venues { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 14px; margin-bottom: 20px; }
    .venue { padding: 16px; }
    .venue-head { display: flex; gap: 10px; align-items: center; margin-bottom: 12px; }
    .venue-head .material-icons { color: var(--st-accent); }
    .venue-head div { display: flex; flex-direction: column; }
    .venue-head span { color: var(--st-muted); font-size: 12px; }
    .screens { display: flex; flex-wrap: wrap; gap: 6px; }
    .forms { display: grid; grid-template-columns: 1fr 1.5fr; gap: 20px; align-items: start; }
    .rows-head { display: flex; align-items: center; gap: 12px; margin: 4px 0 10px; }
    .rows-head span { color: var(--st-muted); font-size: 13px; }
    .rows-head button { margin-left: auto; }
    .row { display: grid; grid-template-columns: 90px 110px 1fr 40px; gap: 10px; align-items: start; }
    .icon-btn { margin-top: 10px; width: 36px; height: 36px; border: 1px solid var(--st-border); border-radius: 10px;
                background: transparent; color: var(--st-muted); cursor: pointer; }
    .icon-btn:disabled { opacity: .3; cursor: default; }
    @media (max-width: 1000px) { .forms { grid-template-columns: 1fr; } }
  `,
})
export class PartnerVenues implements OnInit {
  private readonly api = inject(PartnerApi);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly venues = signal<PartnerVenue[]>([]);
  protected readonly screens = signal<Record<number, Screen[]>>({});
  protected readonly cities = signal<City[]>([]);
  protected readonly saving = signal(false);
  protected readonly ok = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  private readonly rowsVersion = signal(0);

  protected readonly venueForm = this.fb.group({
    name: ['', Validators.required],
    address: ['', Validators.required],
    cityCode: ['', Validators.required],
  });

  protected readonly screenForm = this.fb.group({
    venueId: this.fb.control<number | null>(null, Validators.required),
    name: ['', Validators.required],
    rows: this.fb.array([this.rowGroup('A', 12, 'REGULAR')]),
  });

  protected get rows(): FormArray {
    return this.screenForm.controls.rows;
  }

  protected readonly totalSeats = computed(() => {
    this.rowsVersion();
    return this.rows.controls.reduce((n, r) => n + Number(r.value.seats || 0), 0);
  });

  constructor() {
    this.screenForm.controls.rows.valueChanges.subscribe(() => this.rowsVersion.update((v) => v + 1));
  }

  async ngOnInit(): Promise<void> {
    try {
      this.cities.set(await this.api.cities());
      await this.loadVenues();
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not load your venues.'));
    }
  }

  protected screensOf(venueId: number): Screen[] {
    return this.screens()[venueId] ?? [];
  }

  protected addRow(): void {
    const next = String.fromCharCode(65 + Math.min(this.rows.length, 25));
    this.rows.push(this.rowGroup(next, 12, 'REGULAR'));
  }

  protected useStandard(): void {
    this.rows.clear();
    STANDARD_LAYOUT.forEach((r) => this.rows.push(this.rowGroup(r.label, r.seats, r.category)));
  }

  protected async addVenue(): Promise<void> {
    await this.save(async () => {
      const v = await this.api.createVenue(this.venueForm.getRawValue());
      this.venueForm.reset();
      this.screenForm.controls.venueId.setValue(v.id);
      return `Venue "${v.name}" added. Now add its screens.`;
    });
  }

  protected async addScreen(): Promise<void> {
    await this.save(async () => {
      const v = this.screenForm.getRawValue();
      const rows = v.rows.map((r: { label: string; seats: number; category: SeatCategory }) => ({
        label: r.label.trim().toUpperCase(),
        seats: Number(r.seats),
        category: r.category,
      }));
      const s = await this.api.createScreen(v.venueId!, { name: v.name.trim(), rows });
      this.screenForm.controls.name.reset();
      return `Screen "${s.name}" created with ${s.totalSeats} seats.`;
    });
  }

  private async save(action: () => Promise<string>): Promise<void> {
    this.saving.set(true);
    this.ok.set(null);
    this.error.set(null);
    try {
      this.ok.set(await action());
      await this.loadVenues();
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not save.'));
    } finally {
      this.saving.set(false);
    }
  }

  private async loadVenues(): Promise<void> {
    const venues = await this.api.myVenues();
    this.venues.set(venues);
    const entries = await Promise.all(venues.map(async (v) => [v.id, await this.api.screens(v.id)] as const));
    this.screens.set(Object.fromEntries(entries));
    if (!this.screenForm.controls.venueId.value && venues.length > 0) {
      this.screenForm.controls.venueId.setValue(venues[0].id);
    }
  }

  private rowGroup(label: string, seats: number, category: SeatCategory) {
    return this.fb.group({
      label: [label, [Validators.required, Validators.pattern(/^[A-Za-z]{1,2}$/)]],
      seats: [seats, [Validators.required, Validators.min(1), Validators.max(60)]],
      category: this.fb.control<SeatCategory>(category, Validators.required),
    });
  }
}
