import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';

describe('Reporting', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  async function navigate(harness: RouterTestingHarness, url: string, role: string) {
    const http = TestBed.inject(HttpTestingController);
    const navigation = harness.navigateByUrl(url);
    await vi.waitFor(() => http.expectOne('/api/v1/auth/me').flush({ id: 'fixture', role }));
    await navigation;
    return harness.routeNativeElement!;
  }

  it('affiche les indicateurs et exporte la page de résultats filtrée', async () => {
    const harness = await RouterTestingHarness.create();
    const http = TestBed.inject(HttpTestingController);
    const screen = await navigate(harness, '/indicateurs', 'MANAGER');
    const counts = {
      sessions: 3, scheduled: 1, running: 0, completed: 1, cancelled: 1, registered: 4,
      absent: 1, finalized: 2, passed: 1, successPercent: 50, averageDurationSeconds: 60,
      testCertificates: 1, testRevoked: 0,
    };
    http.expectOne('/api/v1/reports/exams').flush([{ level: 'BEGINNER', counts }, { level: null, counts }]);
    http.expectOne('/api/v1/reports/sessions?page=0').flush([]);
    harness.detectChanges();
    expect(screen.textContent).not.toContain('Journal d’audit');
    expect(screen.textContent).toContain('Réussite par niveau');
    expect(screen.querySelector<HTMLElement>('.bar')?.style.height).toBe('50%');
    await navigate(harness, '/resultats', 'MANAGER');
    http.expectOne('/api/v1/reports/results?page=0').flush([]);
    harness.detectChanges();
    const state = screen.querySelector<HTMLSelectElement>('select[formControlName=attemptStatus]')!;
    state.value = 'CANCELLED';
    state.dispatchEvent(new Event('change'));
    screen.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    http.expectOne('/api/v1/reports/results?attemptStatus=CANCELLED&page=0').flush([]);
    harness.detectChanges();
    expect(screen.querySelector('a[href*="format=xlsx"]')?.getAttribute('href'))
      .toBe('/api/v1/reports/export?attemptStatus=CANCELLED&page=0&format=xlsx');
    await navigate(harness, '/activite', 'MANAGER');
    http.expectOne('/api/v1/reports/approval-queues/questions').flush({ pendingQuestions: 4 });
    const activity = {
      questionsCreated: 195, questionsRevised: 2, questionsSubmitted: 3, questionsApproved: 2,
      questionsRejected: 1, importsCommitted: 1, rowsAccepted: 195, rowsIgnored: 0, rowsRejected: 5,
    };
    http.expectOne('/api/v1/reports/pedagogical-activity').flush(activity);
    harness.detectChanges();
    expect(screen.querySelector('.metrics strong')?.textContent).toBe('4');
    expect(screen.textContent).not.toContain('Activité par action');
    expect(screen.textContent).toContain('Activité de la banque de questions');
    expect(screen.textContent).toContain('Lignes rejetées5');
    expect(screen.querySelector('.pagination')).toBeNull();
    const from = screen.querySelector<HTMLInputElement>('input[formControlName=from]')!;
    from.value = '2026-11-08';
    from.dispatchEvent(new Event('input'));
    screen.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    http.expectOne('/api/v1/reports/approval-queues/questions').flush({ pendingQuestions: 0 });
    http.expectOne('/api/v1/reports/pedagogical-activity?from=2026-11-08').flush(activity);
    harness.detectChanges();
    expect(screen.querySelector('.metrics strong')?.textContent).toBe('0');
    http.verify();
  });

  it('filtre l’activité Admin indépendamment des compteurs en attente', async () => {
    const harness = await RouterTestingHarness.create();
    const http = TestBed.inject(HttpTestingController);
    const screen = await navigate(harness, '/activite', 'ADMIN');
    const queue = { submittedTemplates: 2, pendingRevocations: 0, pendingReinstatements: 1 };
    http.expectOne('/api/v1/reports/approval-queues/admin').flush(queue);
    http.expectOne('/api/v1/reports/activity').flush([{ action: 'MODEL_SUBMITTED', total: 3 }]);
    harness.detectChanges();
    expect(screen.textContent).toContain('Modèle d’examen soumis à approbation');
    expect(screen.textContent).not.toContain('MODEL_SUBMITTED');
    const from = screen.querySelector<HTMLInputElement>('input[formControlName=from]')!;
    from.value = '2026-11-08';
    from.dispatchEvent(new Event('input'));
    screen.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    http.expectOne('/api/v1/reports/approval-queues/admin').flush(queue);
    http.expectOne('/api/v1/reports/activity?from=2026-11-08').flush([]);
    harness.detectChanges();
    expect(screen.textContent).toContain('Aucun événement pour cette période.');
    expect([...screen.querySelectorAll('.metrics strong')].map((counter) => counter.textContent))
      .toEqual(['2', '0', '1']);
    http.verify();
  });

  it('filtre et pagine le journal d’audit réservé à l’Admin', async () => {
    const harness = await RouterTestingHarness.create();
    const http = TestBed.inject(HttpTestingController);
    const screen = await navigate(harness, '/audit', 'ADMIN');
    const button = (label: string) => [...screen.querySelectorAll('button')]
      .find((item) => item.textContent?.trim() === label)!;
    const event = {
      id: 51, action: 'LOGIN_SUCCEEDED', occurredAt: '2026-11-08T15:00:00Z',
      actorId: null, targetType: 'ACCOUNT', targetId: 'target-fixture',
      requestId: 'request-fixture', detailCode: null,
    };
    http.expectOne('/api/v1/audit-events?limit=51').flush(
      Array.from({ length: 51 }, (_, index) => ({ ...event, id: 51 - index })),
    );
    harness.detectChanges();
    expect(screen.querySelectorAll('tbody tr')).toHaveLength(50);
    expect(screen.querySelector('tbody')!.textContent).toContain('Connexion réussie');
    expect(screen.querySelector('tbody')!.textContent).toContain('Compte');
    expect(screen.textContent).not.toContain('LOGIN_SUCCEEDED');
    const exportLink = () => screen.querySelector('a[href*="/audit-events/export"]');
    expect(exportLink()?.getAttribute('href')).toBe('/api/v1/audit-events/export?ids='
      + Array.from({ length: 50 }, (_, index) => 51 - index).join(','));
    button('Suivante').click();
    http.expectOne('/api/v1/audit-events?limit=51&before=2').flush([{ ...event, id: 1 }]);
    harness.detectChanges();
    expect(screen.textContent).toContain('Page 2');
    expect(exportLink()?.getAttribute('href')).toBe('/api/v1/audit-events/export?ids=1');
    expect(button('Suivante').disabled).toBe(true);
    const filter = screen.querySelector<HTMLSelectElement>('#audit-action')!;
    filter.value = 'LOGIN_SUCCEEDED';
    filter.dispatchEvent(new Event('change'));
    button('Appliquer').click();
    http.expectOne('/api/v1/audit-events?limit=51&action=LOGIN_SUCCEEDED')
      .flush(null, { status: 403, statusText: 'Forbidden' });
    harness.detectChanges();
    expect(screen.querySelector('table')).toBeNull();
    expect(exportLink()).toBeNull();
    expect(screen.querySelector('[role=alert]')?.textContent).toContain('Administrateur');
    http.verify();
  });

  it('masque les menus interdits et refuse leur URL directe', async () => {
    const harness = await RouterTestingHarness.create();
    const http = TestBed.inject(HttpTestingController);
    const navigation = harness.navigateByUrl('/audit');
    await vi.waitFor(() => http.expectOne('/api/v1/auth/me').flush({ id: 'fixture', role: 'EXPERT' }));
    await vi.waitFor(() => http.expectOne('/api/v1/auth/me').flush({ id: 'fixture', role: 'EXPERT' }));
    await navigation;
    harness.detectChanges();
    const screen = harness.routeNativeElement!;
    expect(screen.querySelector('main h1')?.textContent).toBe('Accès refusé');
    expect([...screen.querySelectorAll('nav a')].map((link) => link.textContent?.trim()))
      .toEqual(['Modèles d’examen', 'Banque de questions', 'Catégories']);
    http.expectNone('/api/v1/audit-events?limit=51');
    http.verify();
  });
});
