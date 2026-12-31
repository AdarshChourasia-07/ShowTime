import { DatePipe, DecimalPipe, LowerCasePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, input, numberAttribute, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { BookingApi, errorMessage } from '../../core/booking.api';
import { SeatUpdate } from '../../core/booking.models';
import { layoutResource, showResource, valueOr } from '../../core/catalog.api';
import { Seat, SeatCategory } from '../../core/catalog.models';
import { seatUpdates } from '../../core/seat-socket';
import { Poster } from '../../shared/poster';

interface SeatRow {
  label: string;
  category: SeatCategory;
  seats: Seat[];
}

const MAX_SEATS = 10;
const REFRESH_MS = 20_000; // safety net: also catches holds that expired silently in Redis

const CATEGORY_NAMES: Record<SeatCategory, string> = {
  REGULAR: 'Regular',
  PREMIUM: 'Premium',
  RECLINER: 'Recliner',
};

@Component({
  selector: 'app-show-detail',
  imports: [DatePipe, DecimalPipe, LowerCasePipe, RouterLink, MatButtonModule, MatIconModule, MatProgressBarModule, Poster],
  templateUrl: './show-detail.html',
  styleUrl: './show-detail.scss',
})
export class ShowDetailPage implements OnInit {
  /** Bound from the route /shows/:id (withComponentInputBinding). */
  readonly id = input.required({ transform: numberAttribute });

  private readonly api = inject(BookingApi);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly auth = inject(AuthService);

  protected readonly show = showResource(this.id);
  /** The show, or undefined while loading / if it failed to load. */
  protected readonly showValue = computed(() => valueOr(this.show, undefined));
  protected readonly layout = layoutResource(computed(() => this.showValue()?.screenId));
  private readonly seats = computed(() => valueOr(this.layout, undefined)?.seats ?? []);
  protected readonly selected = signal<ReadonlySet<number>>(new Set());
  protected readonly held = signal<ReadonlySet<number>>(new Set());
  protected readonly booked = signal<ReadonlySet<number>>(new Set());
  protected readonly busy = signal(false);
  protected readonly message = signal<string | null>(null);
  protected readonly maxSeats = MAX_SEATS;

  protected readonly legend = computed(() => {
    const prices = this.showValue()?.prices ?? {};
    return (Object.keys(CATEGORY_NAMES) as SeatCategory[])
      .filter((category) => prices[category] !== undefined)
      .map((category) => ({ category, name: CATEGORY_NAMES[category], price: prices[category]! }));
  });

  /** Seats grouped by row, back rows (premium/recliner) last, like the real hall. */
  protected readonly rows = computed<SeatRow[]>(() => {
    const byRow = new Map<string, SeatRow>();
    for (const seat of this.seats()) {
      let row = byRow.get(seat.row);
      if (!row) {
        row = { label: seat.row, category: seat.category, seats: [] };
        byRow.set(seat.row, row);
      }
      row.seats.push(seat);
    }
    return [...byRow.values()];
  });

  /**
   * Price sections laid out like a real hall: the most expensive (back) rows at the top,
   * the screen at the bottom, rows inside each section from back to front.
   */
  protected readonly sections = computed(() => {
    const prices = this.showValue()?.prices ?? {};
    const order: SeatCategory[] = ['RECLINER', 'PREMIUM', 'REGULAR'];
    return order
      .map((category) => ({
        category,
        name: CATEGORY_NAMES[category],
        price: prices[category] ?? 0,
        rows: this.rows().filter((r) => r.category === category).reverse(),
      }))
      .filter((section) => section.rows.length > 0);
  });

  protected readonly selectedSeats = computed(() =>
    this.seats().filter((s) => this.selected().has(s.id)),
  );

  protected readonly total = computed(() => {
    const prices = this.showValue()?.prices ?? {};
    return this.selectedSeats().reduce((sum, s) => sum + (prices[s.category] ?? 0), 0);
  });

  ngOnInit(): void {
    void this.refreshAvailability();
    const timer = setInterval(() => void this.refreshAvailability(), REFRESH_MS);
    const live = seatUpdates(this.id()).subscribe((update) => this.apply(update));
    this.destroyRef.onDestroy(() => {
      clearInterval(timer);
      live.unsubscribe();
    });
  }

  protected unavailable(seat: Seat): boolean {
    return this.held().has(seat.id) || this.booked().has(seat.id);
  }

  protected toggle(seat: Seat): void {
    if (this.unavailable(seat)) {
      return;
    }
    this.message.set(null);
    this.selected.update((current) => {
      const next = new Set(current);
      if (next.has(seat.id)) {
        next.delete(seat.id);
      } else if (next.size < MAX_SEATS) {
        next.add(seat.id);
      }
      return next;
    });
  }

  protected seatLabels(): string {
    return this.selectedSeats().map((s) => s.label).join(', ');
  }

  /** Holds the seats (10 minutes) and opens checkout. Asks the user to log in first if needed. */
  protected async proceed(): Promise<void> {
    if (!this.auth.authenticated()) {
      await this.auth.login();
      return;
    }
    this.busy.set(true);
    this.message.set(null);
    try {
      const booking = await this.api.create(this.id(), [...this.selected()]);
      await this.router.navigate(['/checkout', booking.id]);
    } catch (error) {
      this.message.set(errorMessage(error, 'Could not hold these seats. Please try again.'));
      await this.refreshAvailability();
    } finally {
      this.busy.set(false);
    }
  }

  private async refreshAvailability(): Promise<void> {
    try {
      const availability = await this.api.availability(this.id());
      this.held.set(new Set(availability.held));
      this.booked.set(new Set(availability.booked));
      this.dropUnavailableSelections();
    } catch {
      // inventory-service down: the map still shows, booking will report the problem
    }
  }

  private apply(update: SeatUpdate): void {
    const held = new Set(this.held());
    const booked = new Set(this.booked());
    for (const id of update.seatIds) {
      if (update.state === 'HELD') {
        held.add(id);
      } else if (update.state === 'BOOKED') {
        held.delete(id);
        booked.add(id);
      } else {
        held.delete(id);
        booked.delete(id);
      }
    }
    this.held.set(held);
    this.booked.set(booked);
    this.dropUnavailableSelections();
  }

  /** If someone else grabbed a seat this user had selected, deselect it and say so. */
  private dropUnavailableSelections(): void {
    const lost = [...this.selected()].filter((id) => this.held().has(id) || this.booked().has(id));
    if (lost.length > 0) {
      this.selected.update((current) => new Set([...current].filter((id) => !lost.includes(id))));
      this.message.set('Some seats you picked were just taken by someone else.');
    }
  }
}
