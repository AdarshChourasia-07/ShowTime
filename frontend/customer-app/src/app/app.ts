import { Component, computed, inject } from '@angular/core';
import { MatMenuModule } from '@angular/material/menu';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { citiesResource, valueOr } from './core/catalog.api';
import { CityService } from './core/city.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatMenuModule],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly cityService = inject(CityService);
  protected readonly cities = citiesResource();
  protected readonly cityList = computed(() => valueOr(this.cities, []));
  protected readonly cityName = computed(
    () => this.cityList().find((c) => c.code === this.cityService.city())?.name ?? this.cityService.city(),
  );
  protected readonly initial = computed(() => (this.auth.username() ?? '?').charAt(0).toUpperCase());
  protected readonly year = new Date().getFullYear();
}
