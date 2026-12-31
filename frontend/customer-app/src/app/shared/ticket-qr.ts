import { Component, effect, input, signal } from '@angular/core';
import { toDataURL } from 'qrcode';

/** Renders a ticket code as a QR image (generated in the browser, nothing sent anywhere). */
@Component({
  selector: 'app-ticket-qr',
  template: `@if (src()) { <img [src]="src()" [width]="size()" [height]="size()" alt="Ticket QR code" /> }`,
})
export class TicketQr {
  readonly code = input.required<string>();
  readonly size = input(160);
  protected readonly src = signal<string | null>(null);

  constructor() {
    effect(() => {
      const code = this.code();
      void toDataURL(code, { width: this.size(), margin: 1 }).then((url) => this.src.set(url));
    });
  }
}
