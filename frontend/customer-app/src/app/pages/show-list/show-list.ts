import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { citiesResource, contentsResource, showsResource, valueOr } from '../../core/catalog.api';
import { Content, ShowSummary } from '../../core/catalog.models';
import { CityService } from '../../core/city.service';
import { Poster } from '../../shared/poster';

interface ContentGroup {
  contentId: number;
  title: string;
  language: string;
  content: Content | undefined;
  venues: { venueName: string; screenName: string; shows: ShowSummary[] }[];
  priceFrom: number;
}

/** Local date as YYYY-MM-DD (not toISOString, which converts to UTC and can shift the day). */
function isoDay(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

@Component({
  selector: 'app-show-list',
  imports: [DatePipe, DecimalPipe, RouterLink, Poster],
  templateUrl: './show-list.html',
  styleUrl: './show-list.scss',
})
export class ShowList {
  private readonly cityService = inject(CityService);
  protected readonly city = this.cityService.city;

  protected readonly days = Array.from({ length: 7 }, (_, i) => {
    const d = new Date();
    d.setDate(d.getDate() + i);
    return { iso: isoDay(d), date: d, label: i === 0 ? 'Today' : i === 1 ? 'Tomorrow' : null };
  });
  protected readonly date = signal(this.days[0].iso);

  protected readonly cities = citiesResource();
  protected readonly contents = contentsResource();
  protected readonly shows = showsResource(this.city, this.date);

  protected readonly cityName = computed(
    () => valueOr(this.cities, []).find((c) => c.code === this.city())?.name ?? this.city(),
  );

  /** Shows grouped as: movie -> venue -> showtimes, the way ticketing apps list them. */
  protected readonly groups = computed<ContentGroup[]>(() => {
    const byContent = new Map<number, ContentGroup>();
    const contents = valueOr(this.contents, []);
    for (const s of valueOr(this.shows, [])) {
      let group = byContent.get(s.contentId);
      if (!group) {
        group = {
          contentId: s.contentId,
          title: s.title,
          language: s.language,
          content: contents.find((c) => c.id === s.contentId),
          venues: [],
          priceFrom: s.priceFrom,
        };
        byContent.set(s.contentId, group);
      }
      group.priceFrom = Math.min(group.priceFrom, s.priceFrom);
      let venue = group.venues.find((v) => v.venueName === s.venueName);
      if (!venue) {
        venue = { venueName: s.venueName, screenName: s.screenName, shows: [] };
        group.venues.push(venue);
      }
      venue.shows.push(s);
    }
    return [...byContent.values()];
  });

  /** Hero banner: the first title playing on the chosen day, or simply the first title we have. */
  protected readonly featured = computed<Content | undefined>(() => {
    const first = this.groups()[0];
    return first?.content ?? valueOr(this.contents, [])[0];
  });

  protected scrollTo(contentId: number): void {
    document.getElementById(`content-${contentId}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  protected duration(minutes: number | undefined): string {
    if (!minutes) {
      return '';
    }
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return h ? `${h}h ${m}m` : `${m}m`;
  }
}
