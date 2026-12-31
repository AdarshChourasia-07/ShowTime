import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/auth.service';

/** Layout of the Partner hub: side navigation + the selected section. */
@Component({
  selector: 'app-partner-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="st-container hub">
      <aside class="side">
        <div class="side-head">
          <span class="material-icons">storefront</span>
          <div>
            <strong>Partner hub</strong>
            <span>{{ auth.isAdmin() ? 'Admin' : 'Venue partner' }} · {{ auth.username() }}</span>
          </div>
        </div>
        <nav>
          <a routerLink="/partner" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
            <span class="material-icons">dashboard</span> Shows &amp; sales
          </a>
          <a routerLink="/partner/schedule" routerLinkActive="active"><span class="material-icons">event</span> Schedule a show</a>
          <a routerLink="/partner/content" routerLinkActive="active"><span class="material-icons">movie</span> Movies &amp; events</a>
          <a routerLink="/partner/venues" routerLinkActive="active"><span class="material-icons">theaters</span> Venues &amp; screens</a>
          <a routerLink="/partner/verify" routerLinkActive="active"><span class="material-icons">qr_code_scanner</span> Verify tickets</a>
          @if (auth.isAdmin()) {
            <a routerLink="/partner/cities" routerLinkActive="active"><span class="material-icons">location_city</span> Cities</a>
          }
        </nav>
      </aside>
      <section class="content">
        <router-outlet />
      </section>
    </div>
  `,
  styles: `
    .hub { display: grid; grid-template-columns: 240px 1fr; gap: 28px; padding: 32px 0; align-items: start; }
    .side { position: sticky; top: 92px; padding: 16px; border-radius: var(--st-radius); background: var(--st-surface);
            border: 1px solid var(--st-border); }
    .side-head { display: flex; gap: 10px; align-items: center; padding: 4px 6px 16px; margin-bottom: 8px;
                 border-bottom: 1px solid var(--st-border); }
    .side-head .material-icons { color: var(--st-gold); }
    .side-head div { display: flex; flex-direction: column; }
    .side-head span:not(.material-icons) { color: var(--st-muted); font-size: 12px; }
    nav { display: flex; flex-direction: column; gap: 2px; }
    nav a { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 10px; color: var(--st-muted);
            text-decoration: none; font-size: 14px; font-weight: 500; }
    nav a .material-icons { font-size: 20px; }
    nav a:hover { color: var(--st-text); background: rgba(255,255,255,0.04); }
    nav a.active { color: var(--st-text); background: var(--st-accent-soft); }
    nav a.active .material-icons { color: var(--st-accent); }
    @media (max-width: 900px) {
      .hub { grid-template-columns: 1fr; }
      .side { position: static; }
      nav { flex-direction: row; flex-wrap: wrap; }
    }
  `,
})
export class PartnerShell {
  protected readonly auth = inject(AuthService);
}
