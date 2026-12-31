import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { errorMessage } from '../../core/booking.api';
import { PartnerApi } from '../../core/partner.api';
import { TicketCheck } from '../../core/partner.models';

/** Gate check: paste (or scan into) the ticket code; the server verifies its signature and status. */
@Component({
  selector: 'app-verify-ticket',
  imports: [DatePipe, FormsModule, MatFormFieldModule, MatInputModule],
  template: `
    <header class="ph-head">
      <div>
        <h1>Verify tickets</h1>
        <p>Scan the QR code with a barcode scanner (it types the code) or paste it from the booking email</p>
      </div>
    </header>

    <form class="st-card ph-panel" (ngSubmit)="verify()">
      <mat-form-field appearance="outline">
        <mat-label>Ticket code</mat-label>
        <input matInput name="code" [(ngModel)]="code" placeholder="ST1.xxxxxxxx-....-....." autocomplete="off" />
      </mat-form-field>
      <button class="st-btn primary" type="submit" [disabled]="!code.trim() || busy()">
        <span class="material-icons">qr_code_scanner</span> {{ busy() ? 'Checking…' : 'Verify' }}
      </button>
    </form>

    @if (error()) {
      <div class="st-alert"><span class="material-icons">error_outline</span>{{ error() }}</div>
    }

    @if (result(); as r) {
      <section class="result st-card" [class.valid]="r.valid">
        <span class="material-icons big">{{ r.valid ? 'verified' : 'gpp_bad' }}</span>
        <div>
          <h2>{{ r.valid ? 'Valid ticket - let them in' : 'Do not admit' }}</h2>
          <p>{{ r.message }}</p>
          @if (r.showTitle) {
            <p class="details">
              <strong>{{ r.showTitle }}</strong> · {{ r.startsAt | date: 'EEE d MMM, h:mm a' }}
              @if (r.seats.length) { · Seats {{ r.seats.join(', ') }} }
            </p>
          }
        </div>
      </section>
    }
  `,
  styles: `
    form { display: flex; gap: 12px; align-items: flex-start; }
    form .st-btn { margin-top: 6px; }
    .result { display: flex; gap: 16px; align-items: center; padding: 22px; border-color: rgba(255,107,107,.4); }
    .result.valid { border-color: rgba(47,214,123,.5); }
    .big { font-size: 48px; color: var(--st-danger); }
    .valid .big { color: var(--st-success); }
    h2 { margin: 0 0 4px; }
    p { margin: 0; color: var(--st-muted); }
    .details { margin-top: 8px; color: var(--st-text); }
  `,
})
export class VerifyTicket {
  private readonly api = inject(PartnerApi);

  protected code = '';
  protected readonly busy = signal(false);
  protected readonly result = signal<TicketCheck | null>(null);
  protected readonly error = signal<string | null>(null);

  protected async verify(): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    this.result.set(null);
    try {
      this.result.set(await this.api.verifyTicket(this.code.trim()));
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not verify this code.'));
    } finally {
      this.busy.set(false);
    }
  }
}
