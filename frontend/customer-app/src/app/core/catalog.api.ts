import { httpResource } from '@angular/common/http';
import { Signal } from '@angular/core';
import { environment } from '../../environments/environment';
import { City, Content, SeatLayout, ShowDetail, ShowSummary } from './catalog.models';

const base = `${environment.apiUrl}/catalog`;

/**
 * Signal-based data loading: each resource re-fetches automatically
 * when the signals it reads (city, date, id) change.
 */
export function citiesResource() {
  return httpResource<City[]>(() => `${base}/cities`, { defaultValue: [] });
}

export function showsResource(city: Signal<string>, date: Signal<string>) {
  return httpResource<ShowSummary[]>(
    () => ({ url: `${base}/shows`, params: { city: city(), date: date() } }),
    { defaultValue: [] },
  );
}

export function showResource(id: Signal<number>) {
  return httpResource<ShowDetail>(() => `${base}/shows/${id()}`);
}

export function layoutResource(screenId: Signal<number | undefined>) {
  return httpResource<SeatLayout>(() => {
    const id = screenId();
    return id ? `${base}/screens/${id}/layout` : undefined;
  });
}

export function contentsResource() {
  return httpResource<Content[]>(() => `${base}/contents`, { defaultValue: [] });
}

/**
 * A resource's value, or the fallback while it is loading or has failed.
 * (Reading .value() of a failed resource throws, which would break the whole page.)
 */
export function valueOr<T, F>(resource: { hasValue(): boolean; value(): T }, fallback: F): T | F {
  return resource.hasValue() ? resource.value() : fallback;
}
