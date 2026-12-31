import { Injectable, effect, signal } from '@angular/core';
import { environment } from '../../environments/environment';

/** The city the user is browsing, shared by the header and the home page; remembered in the browser. */
@Injectable({ providedIn: 'root' })
export class CityService {
  private static readonly KEY = 'showtime.city';

  readonly city = signal<string>(CityService.load());

  constructor() {
    effect(() => {
      try {
        localStorage.setItem(CityService.KEY, this.city());
      } catch {
        // storage unavailable (private mode): the choice just isn't remembered
      }
    });
  }

  private static load(): string {
    try {
      return localStorage.getItem(CityService.KEY) ?? environment.defaultCity;
    } catch {
      return environment.defaultCity;
    }
  }
}
