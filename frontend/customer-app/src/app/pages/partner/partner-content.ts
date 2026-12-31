import { TitleCasePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { errorMessage } from '../../core/booking.api';
import { Content, ContentType } from '../../core/catalog.models';
import { PartnerApi } from '../../core/partner.api';
import { Poster } from '../../shared/poster';

/** Movies & events: the catalogue partners schedule shows from, plus a form to add a new title. */
@Component({
  selector: 'app-partner-content',
  imports: [TitleCasePipe, ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule, Poster],
  template: `
    <header class="ph-head">
      <div>
        <h1>Movies &amp; events</h1>
        <p>Titles available to schedule. Anything you add is visible to every venue.</p>
      </div>
    </header>

    @if (saved()) {
      <div class="ph-ok"><span class="material-icons">check_circle</span> "{{ saved() }}" added. You can schedule it now.</div>
    }
    @if (error()) {
      <div class="st-alert gap"><span class="material-icons">error_outline</span>{{ error() }}</div>
    }

    <div class="layout">
      <form class="st-card ph-panel" [formGroup]="form" (ngSubmit)="submit()">
        <h2>Add a title</h2>
        <div class="ph-grid">
          <mat-form-field appearance="outline">
            <mat-label>Type</mat-label>
            <mat-select formControlName="type">
              <mat-option value="MOVIE">Movie</mat-option>
              <mat-option value="CONCERT">Concert</mat-option>
              <mat-option value="EVENT">Event</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Certificate</mat-label>
            <mat-select formControlName="certificate">
              <mat-option value="U">U</mat-option>
              <mat-option value="UA">UA</mat-option>
              <mat-option value="A">A</mat-option>
            </mat-select>
          </mat-form-field>
          <mat-form-field appearance="outline" class="ph-full">
            <mat-label>Title</mat-label>
            <input matInput formControlName="title" maxlength="200" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Language</mat-label>
            <input matInput formControlName="language" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Genre</mat-label>
            <input matInput formControlName="genre" placeholder="Drama, Thriller" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Duration (minutes)</mat-label>
            <input matInput type="number" min="1" max="600" formControlName="durationMinutes" />
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Poster image URL (optional)</mat-label>
            <input matInput formControlName="posterUrl" placeholder="https://..." />
          </mat-form-field>
          <mat-form-field appearance="outline" class="ph-full">
            <mat-label>Short description</mat-label>
            <textarea matInput rows="3" formControlName="description" maxlength="2000"></textarea>
          </mat-form-field>
        </div>
        <div class="ph-actions">
          <button class="st-btn primary" type="submit" [disabled]="form.invalid || saving()">
            <span class="material-icons">add</span> {{ saving() ? 'Adding…' : 'Add title' }}
          </button>
        </div>
      </form>

      <section>
        <div class="list">
          @for (c of contents(); track c.id) {
            <article class="item">
              <app-poster size="sm" [id]="c.id" [title]="c.title" [type]="c.type" [posterUrl]="c.posterUrl" />
              <div>
                <strong>{{ c.title }}</strong>
                <span>{{ c.type | titlecase }} · {{ c.language }} · {{ c.durationMinutes }} min</span>
                @if (c.genre) { <span>{{ c.genre }}</span> }
              </div>
            </article>
          }
        </div>
      </section>
    </div>
  `,
  styles: `
    .gap { margin-bottom: 16px; }
    .layout { display: grid; grid-template-columns: 1.3fr 1fr; gap: 20px; align-items: start; }
    .list { display: flex; flex-direction: column; gap: 10px; }
    .item { display: grid; grid-template-columns: 52px 1fr; gap: 12px; align-items: center; padding: 10px;
            border-radius: 12px; background: var(--st-surface); border: 1px solid var(--st-border); }
    .item div { display: flex; flex-direction: column; gap: 2px; }
    .item span { color: var(--st-muted); font-size: 12px; }
    @media (max-width: 1000px) { .layout { grid-template-columns: 1fr; } }
  `,
})
export class PartnerContent implements OnInit {
  private readonly api = inject(PartnerApi);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly contents = signal<Content[]>([]);
  protected readonly saving = signal(false);
  protected readonly saved = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly form = this.fb.group({
    type: this.fb.control<ContentType>('MOVIE', Validators.required),
    title: ['', [Validators.required, Validators.maxLength(200)]],
    language: ['Hindi', Validators.required],
    genre: [''],
    durationMinutes: [120, [Validators.required, Validators.min(1), Validators.max(600)]],
    certificate: ['UA'],
    description: [''],
    posterUrl: [''],
  });

  async ngOnInit(): Promise<void> {
    await this.load();
  }

  protected async submit(): Promise<void> {
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    this.saved.set(null);
    try {
      await this.api.createContent({
        type: v.type,
        title: v.title.trim(),
        language: v.language.trim(),
        genre: v.genre.trim() || null,
        durationMinutes: Number(v.durationMinutes),
        certificate: v.certificate || null,
        description: v.description.trim() || null,
        posterUrl: v.posterUrl.trim() || null,
      });
      this.saved.set(v.title.trim());
      this.form.reset();
      await this.load();
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not add this title.'));
    } finally {
      this.saving.set(false);
    }
  }

  private async load(): Promise<void> {
    try {
      this.contents.set(await this.api.contents());
    } catch (e) {
      this.error.set(errorMessage(e, 'Could not load titles.'));
    }
  }
}
