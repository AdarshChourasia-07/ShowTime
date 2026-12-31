import { DatePipe, DecimalPipe, LowerCasePipe, TitleCasePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BookingApi, errorMessage } from '../../core/booking.api';
import { Booking } from '../../core/booking.models';
import { Poster } from '../../shared/poster';
import { Ticket } from '../../shared/ticket';

/**
 * Checkout with MockPay, a stand-in for Razorpay/Stripe. "Pay" or "Simulate failure" tells
 * payment-service the outcome; the booking is then confirmed (or failed) asynchronously through
 * Kafka, so this page polls the booking until its status changes.
 */
@Component({
  selector: 'app-checkout',
  imports: [DatePipe, DecimalPipe, LowerCasePipe, TitleCasePipe, RouterLink, Poster, Ticket],
  templateUrl: './checkout.html',
  styleUrl: './checkout.scss',
})
export class CheckoutPage implements OnInit {
  /** Route /checkout/:id */
  readonly id = input.required<string>();

  private readonly api = inject(BookingApi);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly booking = signal<Booking | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly paying = signal(false);
  protected readonly waiting = signal(false);
  private readonly now = signal(Date.now());

  protected readonly secondsLeft = computed(() => {
    const b = this.booking();
    return b ? Math.max(0, Math.floor((Date.parse(b.expiresAt) - this.now()) / 1000)) : 0;
  });
  /** 0..100: how much of the 10-minute payment window is left (for the progress bar). */
  protected readonly windowLeft = computed(() => Math.min(100, (this.secondsLeft() / 600) * 100));
  protected readonly countdown = computed(() => {
    const s = this.secondsLeft();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });

  ngOnInit(): void {
    void this.load();
    const tick = setInterval(() => this.now.set(Date.now()), 1000);
    this.destroyRef.onDestroy(() => clearInterval(tick));
  }

  protected async pay(outcome: 'SUCCESS' | 'FAILURE'): Promise<void> {
    const b = this.booking();
    if (!b) {
      return;
    }
    this.paying.set(true);
    this.error.set(null);
    try {
      await this.api.mockPay(b.paymentId, outcome);
      await this.waitForOutcome();
    } catch (error) {
      this.error.set(errorMessage(error, 'Payment could not be processed.'));
      await this.load();
    } finally {
      this.paying.set(false);
    }
  }

  private async load(): Promise<void> {
    try {
      this.booking.set(await this.api.get(this.id()));
    } catch (error) {
      this.error.set(errorMessage(error, 'Could not load this booking.'));
    }
  }

  /** The payment result travels payment -> Kafka -> booking; usually under a second. */
  private async waitForOutcome(): Promise<void> {
    this.waiting.set(true);
    try {
      for (let attempt = 0; attempt < 30; attempt++) {
        await new Promise((resolve) => setTimeout(resolve, 1000));
        const latest = await this.api.get(this.id());
        this.booking.set(latest);
        if (latest.status !== 'PENDING_PAYMENT') {
          return;
        }
      }
      this.error.set('Payment received; confirmation is taking longer than usual. Check My bookings in a minute.');
    } finally {
      this.waiting.set(false);
    }
  }
}
