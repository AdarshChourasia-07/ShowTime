import { Routes } from '@angular/router';
import { authGuard, staffGuard } from './core/auth.guard';

export const routes: Routes = [
  { path: '', loadComponent: () => import('./pages/show-list/show-list').then((m) => m.ShowList) },
  {
    path: 'shows/:id',
    loadComponent: () => import('./pages/show-detail/show-detail').then((m) => m.ShowDetailPage),
  },
  {
    path: 'checkout/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/checkout/checkout').then((m) => m.CheckoutPage),
  },
  {
    path: 'bookings',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/bookings/bookings').then((m) => m.BookingsPage),
  },
  {
    // Partner hub: venue partners and admins
    path: 'partner',
    canActivate: [staffGuard],
    loadComponent: () => import('./pages/partner/partner-shell').then((m) => m.PartnerShell),
    children: [
      { path: '', loadComponent: () => import('./pages/partner/partner-shows').then((m) => m.PartnerShows) },
      { path: 'schedule', loadComponent: () => import('./pages/partner/schedule-show').then((m) => m.ScheduleShow) },
      { path: 'content', loadComponent: () => import('./pages/partner/partner-content').then((m) => m.PartnerContent) },
      { path: 'venues', loadComponent: () => import('./pages/partner/partner-venues').then((m) => m.PartnerVenues) },
      { path: 'verify', loadComponent: () => import('./pages/partner/verify-ticket').then((m) => m.VerifyTicket) },
      { path: 'cities', loadComponent: () => import('./pages/partner/partner-cities').then((m) => m.PartnerCities) },
    ],
  },
  { path: '**', redirectTo: '' },
];
