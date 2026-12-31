import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { errorMessage } from '../../core/booking.api';
import { City } from '../../core/catalog.models';
import { PartnerApi } from '../../core/partner.api';

/** Admin only: the cities ShowTime operates in. */
@Component({
  selector: 'app-partner-cities',
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule],
  template: `
    <header class="ph-head">
      <div>
        <h1>Cities</h1>
        <p>Partners can add venues in these cities</p>
      </div>
    </header>
    @if (error()) {
      <div class="st-alert gap"><span class="material-icons">error_outline</span>{{ error() }}</div>
    }
    <div class="grid">
      <form class="st-card ph-panel" [formGroup]="form" (ngSubmit)="add()">
        <h2>Add a city</h2>
        <mat-form-field appearance="outline">
          <mat-label>Code</mat-label>
          <input matInput formControlName="code" placeholder="PUN" maxlength="10" />
          <mat-hint>2-10 letters, shown in URLs and filters</mat-hint>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Name</mat-label>
          <input matInput formControlName="name" placeholder="Pune" />
        </mat-form-field>
        <button class="st-btn primary" type="submit" [disabled]="form.invalid || saving()">
          <span class="material-icons">add_location_alt</span> Add city
        </button>
      </form>
      <section class="st-card ph-panel">
        <h2>{{ cities().length }} cities</h2>
        <div class="chips">
          @for (c of cities(); track c.code) {
            <span class="st-chip"><strong>{{ c.code }}</strong>&nbsp;{{ c.name }}</span>
          }
        </div>
      </section>
    </div>
  `,
  styles: `
    .gap { margin-bottom: 16px; }
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; align-items: start; }
    .chips { display: flex; flex-wrap: wrap; gap: 8px; }
    @media (max-width: 900px) { .grid { grid-template-columns: 1fr; } }
  `,
})
export class PartnerCities implements OnInit {
  private readonly api = inject(PartnerApi);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly cities = signal<City[]>([]);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = this.fb.group({
    code: ['', [Validators.required, Validators.pattern(/^[A-Za-z]{2,10}$/)]],
    name: ['', Validators.required],
  });

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  protected async add(): Promise<void> {
    this.saving.set(true);
    this.error.set(null);
    try {
      await this.api.createCity(this.form.getRawValue());
      this.form.reset();
      await this.load();
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not add this city.'));
    } finally {
      this.saving.set(false);
    }
  }

  private async load(): Promise<void> {
    this.cities.set(await this.api.cities());
  }
}
