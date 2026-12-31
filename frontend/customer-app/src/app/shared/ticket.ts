import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { Booking } from '../core/booking.models';
import { Poster } from './poster';
import { TicketQr } from './ticket-qr';

/** A confirmed booking drawn as a paper ticket: show details on top, tear line, QR stub below. */
@Component({
  selector: 'app-ticket',
  imports: [DatePipe, DecimalPipe, Poster, TicketQr],
  template: `
    <div class="ticket">
      <div class="top">
        <app-poster class="poster" size="sm" [id]="booking().showId" [title]="booking().showTitle" />
        <div class="info">
          <h3>{{ booking().showTitle }}</h3>
          <p>{{ booking().venueName }} · {{ booking().screenName }}</p>
          <div class="facts">
            <div><span>Date</span><strong>{{ booking().startsAt | date: 'EEE, d MMM' }}</strong></div>
            <div><span>Time</span><strong>{{ booking().startsAt | date: 'h:mm a' }}</strong></div>
            <div><span>Seats</span><strong>{{ seatLabels() }}</strong></div>
            <div><span>Paid</span><strong>₹{{ booking().total | number: '1.0-0' }}</strong></div>
          </div>
        </div>
      </div>
      <div class="tear"><i></i><span></span><i></i></div>
      <div class="bottom">
        @if (booking().ticketCode) {
          <app-ticket-qr [code]="booking().ticketCode!" [size]="132" />
        }
        <div class="code">
          <span>Show this QR code at the entrance</span>
          <strong>#{{ booking().id.slice(0, 8).toUpperCase() }}</strong>
        </div>
      </div>
    </div>
  `,
  styles: `
    :host { display: block; }
    .ticket {
      position: relative;
      border-radius: 18px;
      background: linear-gradient(160deg, #23232f, #191922);
      border: 1px solid var(--st-border-strong);
      box-shadow: var(--st-shadow);
      overflow: hidden;
    }
    .top { display: grid; grid-template-columns: 76px 1fr; gap: 16px; padding: 20px; }
    h3 { margin: 0 0 4px; font-size: 20px; }
    p { margin: 0; color: var(--st-muted); font-size: 13px; }
    .facts { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; margin-top: 14px; }
    .facts span { display: block; color: var(--st-faint); font-size: 11px; text-transform: uppercase; letter-spacing: .08em; }
    .facts strong { font-size: 14px; }
    .tear { position: relative; display: flex; align-items: center; height: 24px; }
    .tear span { flex: 1; border-top: 2px dashed var(--st-border-strong); margin: 0 16px; }
    .tear i { width: 24px; height: 24px; border-radius: 50%; background: var(--st-bg); flex: none; margin: 0 -12px;
              border: 1px solid var(--st-border-strong); }
    .bottom { display: flex; align-items: center; gap: 18px; padding: 16px 20px 20px; }
    .bottom app-ticket-qr { padding: 6px; background: #fff; border-radius: 10px; line-height: 0; }
    .code span { display: block; color: var(--st-muted); font-size: 13px; margin-bottom: 4px; }
    .code strong { font-size: 18px; letter-spacing: .12em; }
  `,
})
export class Ticket {
  readonly booking = input.required<Booking>();

  protected seatLabels(): string {
    return this.booking().seats.map((s) => s.label).join(', ');
  }
}
