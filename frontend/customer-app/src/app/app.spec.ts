import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth.service';

class FakeAuth {
  authenticated = () => false;
  username = () => null;
  isStaff = () => false;
  isAdmin = () => false;
  login() {}
  register() {}
  logout() {}
}

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), { provide: AuthService, useClass: FakeAuth }],
    }).compileComponents();
  });

  it('shows the brand and a login button when logged out', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('.brand')?.textContent).toContain('ShowTime');
    expect(el.textContent).toContain('Log in');
  });
});
