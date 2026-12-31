import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { Availability } from './booking.models';
import { City, Content, SeatCategory, SeatLayout } from './catalog.models';
import { NewContent, PartnerVenue, RowSpec, Screen, TicketCheck, VenueShow } from './partner.models';

/** Everything the Partner hub calls. The server checks roles and venue ownership on every request. */
@Injectable({ providedIn: 'root' })
export class PartnerApi {
  private readonly http = inject(HttpClient);
  private readonly catalog = `${environment.apiUrl}/catalog`;

  myVenues(): Promise<PartnerVenue[]> {
    return firstValueFrom(this.http.get<PartnerVenue[]>(`${this.catalog}/venues/mine`));
  }

  createVenue(body: { name: string; address: string; cityCode: string }): Promise<PartnerVenue> {
    return firstValueFrom(this.http.post<PartnerVenue>(`${this.catalog}/venues`, body));
  }

  screens(venueId: number): Promise<Screen[]> {
    return firstValueFrom(this.http.get<Screen[]>(`${this.catalog}/venues/${venueId}/screens`));
  }

  createScreen(venueId: number, body: { name: string; rows: RowSpec[] }): Promise<Screen> {
    return firstValueFrom(this.http.post<Screen>(`${this.catalog}/venues/${venueId}/screens`, body));
  }

  layout(screenId: number): Promise<SeatLayout> {
    return firstValueFrom(this.http.get<SeatLayout>(`${this.catalog}/screens/${screenId}/layout`));
  }

  contents(): Promise<Content[]> {
    return firstValueFrom(this.http.get<Content[]>(`${this.catalog}/contents`));
  }

  createContent(body: NewContent): Promise<Content> {
    return firstValueFrom(this.http.post<Content>(`${this.catalog}/contents`, body));
  }

  venueShows(venueId: number): Promise<VenueShow[]> {
    return firstValueFrom(this.http.get<VenueShow[]>(`${this.catalog}/venues/${venueId}/shows`));
  }

  createShow(body: {
    contentId: number;
    screenId: number;
    startsAt: string;
    prices: Partial<Record<SeatCategory, number>>;
  }): Promise<unknown> {
    return firstValueFrom(this.http.post(`${this.catalog}/shows`, body));
  }

  cancelShow(showId: number): Promise<unknown> {
    return firstValueFrom(this.http.post(`${this.catalog}/shows/${showId}/cancel`, {}));
  }

  availability(showId: number): Promise<Availability> {
    return firstValueFrom(this.http.get<Availability>(`${environment.apiUrl}/inventory/shows/${showId}/seats`));
  }

  verifyTicket(code: string): Promise<TicketCheck> {
    return firstValueFrom(
      this.http.get<TicketCheck>(`${environment.apiUrl}/bookings/tickets/verify`, { params: { code } }),
    );
  }

  cities(): Promise<City[]> {
    return firstValueFrom(this.http.get<City[]>(`${this.catalog}/cities`));
  }

  createCity(body: { code: string; name: string }): Promise<City> {
    return firstValueFrom(this.http.post<City>(`${this.catalog}/cities`, body));
  }
}
