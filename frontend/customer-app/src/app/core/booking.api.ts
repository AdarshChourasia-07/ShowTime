import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { Availability, Booking, Payment } from './booking.models';

@Injectable({ providedIn: 'root' })
export class BookingApi {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  availability(showId: number): Promise<Availability> {
    return firstValueFrom(this.http.get<Availability>(`${this.api}/inventory/shows/${showId}/seats`));
  }

  create(showId: number, seatIds: number[]): Promise<Booking> {
    return firstValueFrom(this.http.post<Booking>(`${this.api}/bookings`, { showId, seatIds }));
  }

  get(id: string): Promise<Booking> {
    return firstValueFrom(this.http.get<Booking>(`${this.api}/bookings/${id}`));
  }

  mine(): Promise<Booking[]> {
    return firstValueFrom(this.http.get<Booking[]>(`${this.api}/bookings/mine`));
  }

  cancel(id: string): Promise<Booking> {
    return firstValueFrom(this.http.post<Booking>(`${this.api}/bookings/${id}/cancel`, {}));
  }

  payment(id: string): Promise<Payment> {
    return firstValueFrom(this.http.get<Payment>(`${this.api}/payments/${id}`));
  }

  mockPay(paymentId: string, outcome: 'SUCCESS' | 'FAILURE'): Promise<Payment> {
    return firstValueFrom(this.http.post<Payment>(`${this.api}/payments/${paymentId}/mockpay`, { outcome }));
  }
}

/** The human-readable message from our ProblemDetail error responses. */
export function errorMessage(error: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Cannot reach the server. Is everything running?';
    }
    const detail = (error.error as { detail?: string } | null)?.detail;
    return detail ?? fallback;
  }
  return fallback;
}
