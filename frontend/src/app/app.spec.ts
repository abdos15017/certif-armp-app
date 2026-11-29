import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';

describe('Accueil P0', () => {
  it('affiche la page du socle à la racine', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter(routes)] });
    const harness = await RouterTestingHarness.create('/');
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toBe('ARMP Certification');
  });
});

describe('Connexion P1.2', () => {
  it('ouvre et ferme la session via le jeton CSRF', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/connexion');
    const http = TestBed.inject(HttpTestingController);
    const screen = harness.routeNativeElement!;
    http.expectOne('/api/v1/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });

    for (const [id, value] of [['username', 'admin-fixture'], ['password', 'fixture-password']]) {
      const input = screen.querySelector<HTMLInputElement>(`#${id}`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
    harness.detectChanges();
    screen.querySelector<HTMLButtonElement>('button[type=submit]')!.click();

    http.expectOne('/api/v1/auth/csrf').flush({ headerName: 'X-CSRF-TOKEN', token: 'login-token' });
    const login = http.expectOne('/api/v1/auth/login');
    expect(login.request.headers.get('X-CSRF-TOKEN')).toBe('login-token');
    login.flush(null);
    const profile = { id: 'fixture-id', role: 'CANDIDATE', username: 'fixture', firstName: 'Fixture', lastName: 'Locale' };
    http.expectOne('/api/v1/auth/me').flush(profile);
    await vi.waitFor(() => http.expectOne('/api/v1/candidate/sessions').flush([]));
    const profileNavigation = harness.navigateByUrl('/mon-compte');
    await vi.waitFor(() => http.expectOne('/api/v1/auth/me').flush(profile));
    await profileNavigation;
    await vi.waitFor(() => {
      harness.detectChanges();
      expect(harness.routeNativeElement?.textContent).toContain('Fixture Locale');
    });

    expect(harness.routeNativeElement?.querySelector('#workspace-menu')).toBeNull();
    harness.routeNativeElement?.querySelector<HTMLButtonElement>('section button[type=button]')!.click();
    http.expectOne('/api/v1/auth/csrf').flush({ headerName: 'X-CSRF-TOKEN', token: 'logout-token' });
    const logout = http.expectOne('/api/v1/auth/logout');
    expect(logout.request.headers.get('X-CSRF-TOKEN')).toBe('logout-token');
    logout.flush(null, { status: 204, statusText: 'No Content' });
    await vi.waitFor(() => http.expectOne('/api/v1/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' }));
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('form')).toBeTruthy();
    http.verify();
  });
});
