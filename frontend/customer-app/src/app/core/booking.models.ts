export type BookingStatus = 'PENDING_PAYMENT' | 'CONFIRMED' | 'CANCELLED' | 'EXPIRED' | 'FAILED';
export type RefundStatus = 'NONE' | 'REQUESTED' | 'REFUNDED';

export interface SeatLine {
  seatId: number;
  label: string;
  category: string;
  price: number;
}

export interface Booking {
  id: string;
  status: BookingStatus;
  refundStatus: RefundStatus;
  showId: number;
  showTitle: string;
  venueName: string;
  screenName: string;
  startsAt: string;
  seats: SeatLine[];
  total: number;
  paymentId: string;
  expiresAt: string;
  ticketCode: string | null;
  createdAt: string;
}

export type PaymentStatus = 'PENDING' | 'SUCCEEDED' | 'FAILED' | 'CANCELLED' | 'REFUNDED';

export interface Payment {
  id: string;
  bookingId: string;
  amount: number;
  status: PaymentStatus;
  provider: string;
  providerRef: string | null;
  failureReason: string | null;
  expiresAt: string;
}

export interface Availability {
  showId: number;
  held: number[];
  booked: number[];
}

export interface SeatUpdate {
  showId: number;
  state: 'HELD' | 'FREE' | 'BOOKED';
  seatIds: number[];
}
