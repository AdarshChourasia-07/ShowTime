import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BookingApi, errorMessage } from '../../core/booking.api';
import { Booking, BookingStatus } from '../../core/booking.models';
import { Poster } from '../../shared/poster';
import { TicketQr } from '../../shared/ticket-qr';

const STATUS: Record<BookingStatus, { text: string; css: string }> = {
  PENDING_PAYMENT: { text: 'Awaiting payment', css: 'pending' },
  CONFIRMED: { text: 'Confirmed', css: 'confirmed' },
  CANCELLED: { text: 'Cancelled', css: 'muted' },
  EXPIRED: { text: 'Expired', css: 'muted' },
  FAILED: { text: 'Payment failed', css: 'danger' },
};

@Component({
  selector: 'app-bookings',
  imports: [DatePipe, DecimalPipe, RouterLink, Poster, TicketQr],
  templateUrl: './bookings.html',
  styleUrl: './bookings.scss',
})
export class BookingsPage implements OnInit {
  private readonly api = inject(BookingApi);

  protected readonly bookings = signal<Booking[] | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly cancelling = signal<string | null>(null);
  protected readonly tab = signal<'upcoming' | 'past'>('upcoming');
  protected readonly status = STATUS;

  /** Upcoming = confirmed or still payable, and the show hasn't started. Everything else is history. */
  protected readonly upcomingList = computed(() =>
    (this.bookings() ?? []).filter(
      (b) => this.upcoming(b) && (b.status === 'CONFIRMED' || b.status === 'PENDING_PAYMENT'),
    ),
  );
  protected readonly pastList = computed(() =>
    (this.bookings() ?? []).filter((b) => !this.upcomingList().includes(b)),
  );
  protected readonly visible = computed(() => (this.tab() === 'upcoming' ? this.upcomingList() : this.pastList()));

  ngOnInit(): void {
    void this.load();
  }

  protected async cancel(booking: Booking): Promise<void> {
    if (!confirm(`Cancel ${booking.showTitle} (${this.labels(booking)})? You'll get a full refund.`)) {
      return;
    }
    this.cancelling.set(booking.id);
    this.error.set(null);
    try {
      await this.api.cancel(booking.id);
      await this.load();
      // The refund is confirmed asynchronously by payment-service; refresh once more shortly after.
      setTimeout(() => void this.load(), 2000);
    } catch (error) {
      this.error.set(errorMessage(error, 'Could not cancel this booking.'));
    } finally {
      this.cancelling.set(null);
    }
  }

  protected upcoming(b: Booking): boolean {
    return Date.parse(b.startsAt) > Date.now();
  }

  protected labels(b: Booking): string {
    return b.seats.map((s) => s.label).join(', ');
  }

  private async load(): Promise<void> {
    try {
      this.bookings.set(await this.api.mine());
    } catch (error) {
      this.error.set(errorMessage(error, 'Could not load your bookings.'));
    }
  }
}
