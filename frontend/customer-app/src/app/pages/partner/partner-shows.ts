import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../../core/booking.api';
import { SeatCategory } from '../../core/catalog.models';
import { PartnerApi } from '../../core/partner.api';
import { PartnerVenue, VenueShow } from '../../core/partner.models';

interface ShowRow extends VenueShow {
  booked: number;
  held: number;
}

/** Shows & sales: a venue's schedule with live occupancy and estimated revenue; cancel a show from here. */
@Component({
  selector: 'app-partner-shows',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, MatFormFieldModule, MatSelectModule],
  template: `
    <header class="ph-head">
      <div>
        <h1>Shows &amp; sales</h1>
        <p>Upcoming schedule, seats sold and cancellations</p>
      </div>
      <a class="st-btn primary" routerLink="/partner/schedule"><span class="material-icons">add</span> Schedule a show</a>
    </header>

    @if (error()) {
      <div class="st-alert ph-gap"><span class="material-icons">error_outline</span>{{ error() }}</div>
    }

    @if (venues().length === 0 && loaded()) {
      <div class="st-card st-empty">
        <span class="material-icons">theaters</span>
        <h3>No venues yet</h3>
        <p>Add your venue and its screens first, then schedule shows.</p>
        <a class="st-btn primary" routerLink="/partner/venues">Add a venue</a>
      </div>
    } @else if (venues().length > 0) {
      <mat-form-field appearance="outline" class="venue-pick">
        <mat-label>Venue</mat-label>
        <mat-select [ngModel]="venueId()" (ngModelChange)="selectVenue($event)">
          @for (v of venues(); track v.id) {
            <mat-option [value]="v.id">{{ v.name }} · {{ v.cityName }}</mat-option>
          }
        </mat-select>
      </mat-form-field>

      <div class="ph-kpis">
        <div class="st-card ph-kpi"><span>Upcoming shows</span><strong>{{ upcoming().length }}</strong></div>
        <div class="st-card ph-kpi"><span>Tickets sold</span><strong>{{ sold() }}</strong></div>
        <div class="st-card ph-kpi"><span>Occupancy</span><strong>{{ occupancy() }}%</strong></div>
        <div class="st-card ph-kpi"><span>Est. revenue</span><strong>₹{{ revenue() | number: '1.0-0' }}</strong></div>
      </div>

      <section class="st-card ph-panel">
        @if (loading()) {
          <div class="st-skeleton" style="height: 160px"></div>
        } @else if (rows().length === 0) {
          <div class="st-empty">
            <span class="material-icons">event_busy</span>
            <h3>Nothing scheduled</h3>
            <a class="st-btn ghost" routerLink="/partner/schedule">Schedule the first show</a>
          </div>
        } @else {
          <table class="ph-table">
            <thead>
              <tr><th>When</th><th>Show</th><th>Screen</th><th>Seats sold</th><th>Status</th><th></th></tr>
            </thead>
            <tbody>
              @for (r of rows(); track r.id) {
                <tr [class.past]="isPast(r)">
                  <td>
                    <strong>{{ r.startsAt | date: 'EEE d MMM' }}</strong>
                    <div class="muted">{{ r.startsAt | date: 'h:mm a' }}</div>
                  </td>
                  <td>{{ r.title }}</td>
                  <td class="muted">{{ r.screenName }}</td>
                  <td class="occ">
                    <div class="occ-bar"><div [style.width.%]="pct(r)"></div></div>
                    <span>{{ r.booked }} / {{ r.totalSeats }}</span>
                    @if (r.held > 0) { <span class="held">+{{ r.held }} on hold</span> }
                  </td>
                  <td>
                    @if (r.status === 'CANCELLED') {
                      <span class="st-badge danger">Cancelled</span>
                    } @else if (isPast(r)) {
                      <span class="st-badge muted">Finished</span>
                    } @else {
                      <span class="st-badge confirmed">On sale</span>
                    }
                  </td>
                  <td class="right">
                    @if (r.status === 'SCHEDULED' && !isPast(r)) {
                      <a class="st-btn text" [routerLink]="['/shows', r.id]">View</a>
                      <button class="st-btn text danger" [disabled]="busy() === r.id" (click)="cancel(r)">
                        {{ busy() === r.id ? 'Cancelling…' : 'Cancel' }}
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        }
      </section>
    }
  `,
  styles: `
    .venue-pick { max-width: 420px; }
    .ph-gap { margin-bottom: 16px; }
    .muted { color: var(--st-muted); font-size: 13px; }
    tr.past { opacity: 0.55; }
    .occ { min-width: 170px; }
    .occ-bar { height: 6px; border-radius: 999px; background: var(--st-surface-3); overflow: hidden; margin-bottom: 6px; }
    .occ-bar div { height: 100%; background: linear-gradient(90deg, var(--st-gold), var(--st-success)); }
    .occ span { font-size: 13px; }
    .held { margin-left: 8px; color: var(--st-gold); }
    .right { text-align: right; white-space: nowrap; }
    .danger { color: var(--st-danger) !important; }
  `,
})
export class PartnerShows implements OnInit {
  private readonly api = inject(PartnerApi);

  protected readonly venues = signal<PartnerVenue[]>([]);
  protected readonly venueId = signal<number | null>(null);
  protected readonly rows = signal<ShowRow[]>([]);
  protected readonly loaded = signal(false);
  protected readonly loading = signal(false);
  protected readonly busy = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly upcoming = computed(() =>
    this.rows().filter((r) => r.status === 'SCHEDULED' && !this.isPast(r)),
  );
  protected readonly sold = computed(() => this.upcoming().reduce((n, r) => n + r.booked, 0));
  protected readonly occupancy = computed(() => {
    const seats = this.upcoming().reduce((n, r) => n + r.totalSeats, 0);
    return seats ? Math.round((this.sold() / seats) * 100) : 0;
  });
  /** Booked seats x cheapest price: a conservative estimate (exact revenue lives in booking-service). */
  protected readonly revenue = computed(() =>
    this.upcoming().reduce((sum, r) => sum + r.booked * this.cheapest(r), 0),
  );

  async ngOnInit(): Promise<void> {
    try {
      const venues = await this.api.myVenues();
      this.venues.set(venues);
      if (venues.length > 0) {
        await this.selectVenue(venues[0].id);
      }
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not load your venues.'));
    } finally {
      this.loaded.set(true);
    }
  }

  protected async selectVenue(id: number): Promise<void> {
    this.venueId.set(id);
    this.loading.set(true);
    this.error.set(null);
    try {
      const shows = await this.api.venueShows(id);
      const rows = await Promise.all(
        shows.map(async (s) => {
          try {
            const a = await this.api.availability(s.id);
            return { ...s, booked: a.booked.length, held: a.held.length };
          } catch {
            return { ...s, booked: 0, held: 0 };
          }
        }),
      );
      this.rows.set(rows);
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not load the schedule.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected async cancel(r: ShowRow): Promise<void> {
    const note = r.booked > 0 ? `\n\n${r.booked} booked seats will be cancelled and refunded automatically.` : '';
    if (!confirm(`Cancel "${r.title}" on ${new Date(r.startsAt).toLocaleString()}?${note}`)) {
      return;
    }
    this.busy.set(r.id);
    try {
      await this.api.cancelShow(r.id);
      await this.selectVenue(this.venueId()!);
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not cancel this show.'));
    } finally {
      this.busy.set(null);
    }
  }

  protected isPast(r: VenueShow): boolean {
    return Date.parse(r.startsAt) < Date.now();
  }

  protected pct(r: ShowRow): number {
    return r.totalSeats ? (r.booked / r.totalSeats) * 100 : 0;
  }

  private cheapest(r: VenueShow): number {
    const values = (Object.keys(r.prices) as SeatCategory[]).map((k) => r.prices[k] ?? 0);
    return values.length ? Math.min(...values) : 0;
  }
}
