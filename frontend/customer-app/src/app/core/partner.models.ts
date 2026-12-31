import { ContentType, SeatCategory } from './catalog.models';

export interface PartnerVenue {
  id: number;
  name: string;
  address: string;
  cityCode: string;
  cityName: string;
  partnerId: string;
}

export interface Screen {
  id: number;
  venueId: number;
  name: string;
  totalSeats: number;
}

export interface RowSpec {
  label: string;
  seats: number;
  category: SeatCategory;
}

export interface VenueShow {
  id: number;
  status: 'SCHEDULED' | 'CANCELLED';
  startsAt: string;
  endsAt: string;
  contentId: number;
  title: string;
  screenId: number;
  screenName: string;
  totalSeats: number;
  prices: Partial<Record<SeatCategory, number>>;
}

export interface NewContent {
  type: ContentType;
  title: string;
  language: string;
  genre: string | null;
  durationMinutes: number;
  certificate: string | null;
  description: string | null;
  posterUrl: string | null;
}

export interface TicketCheck {
  valid: boolean;
  message: string;
  bookingId: string | null;
  showTitle: string | null;
  startsAt: string | null;
  seats: string[];
}
