import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { QuestionBank } from './question-bank';

describe('Question bank pagination and batch actions', () => {
  beforeEach(() => {
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.open = true; } });
  });
  function setup(role = 'EXPERT', approvals = false) {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(),
      { provide: ActivatedRoute, useValue: { snapshot: { data: { approvals } } } }], imports: [QuestionBank] });
    const fixture = TestBed.createComponent(QuestionBank);
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/v1/auth/me').flush({ role });
    if (role === 'EXPERT') http.expectOne('/api/v1/categories?page=0').flush([]);
    const path = approvals ? '/api/v1/question-approvals' : '/api/v1/question-versions';
    const rows = Array.from({ length: 26 }, (_, i) => ({ id: `v${i}`, questionId: `q${i}`,
      externalCode: `FIXTURE_${i}`, versionNo: 1, status: approvals ? 'PENDING_MANAGER_APPROVAL' : 'DRAFT',
      promptFr: `FR_FIXTURE_${i}`, level: 'BEGINNER', categoryName: 'FR_FIXTURE' }));
    http.expectOne(`${path}?page=0`).flush(rows);
    fixture.detectChanges();
    const screen = fixture.nativeElement as HTMLElement;
    const click = (text: string) => {
      [...screen.querySelectorAll('button')].find((button) => button.textContent?.includes(text))!.click();
      fixture.detectChanges();
    };
    return { fixture, http, screen, rows, path, click };
  }

  it('updates displayed rows, next page and resets page when size or search changes', () => {
    const { fixture, http, screen } = setup();
    const size = screen.querySelector<HTMLSelectElement>('.bank-pagination select')!;
    const count = () => screen.querySelectorAll('tbody tr').length;
    expect(count()).toBe(5);
    size.value = '10'; size.dispatchEvent(new Event('change')); fixture.detectChanges();
    expect(count()).toBe(10);
    screen.querySelector<HTMLButtonElement>('[aria-label="Page suivante"]')!.click(); fixture.detectChanges();
    expect(screen.querySelector('tbody th')?.textContent).toContain('FIXTURE_10');
    size.value = '25'; size.dispatchEvent(new Event('change')); fixture.detectChanges();
    expect(count()).toBe(25);
    expect(screen.querySelector('tbody th')?.textContent).toContain('FIXTURE_0');
    screen.querySelector<HTMLButtonElement>('[aria-label="Page suivante"]')!.click(); fixture.detectChanges();
    expect(count()).toBe(1);
    const search = screen.querySelector<HTMLInputElement>('input[type=search]')!;
    search.value = 'FIXTURE_25'; search.dispatchEvent(new Event('input')); fixture.detectChanges();
    expect(count()).toBe(1);
    expect(screen.querySelector('.bank-pagination')?.textContent).toContain('Page 1 / 1');
    http.verify();
  });

  for (const role of ['EXPERT', 'MANAGER']) {
    it(`processes selection across pages for ${role} and reports a conflict without losing successes`, () => {
      const { fixture, http, screen, rows, path, click } = setup(role, role === 'MANAGER');
      screen.querySelector<HTMLInputElement>('thead input')!.click(); fixture.detectChanges();
      screen.querySelector<HTMLButtonElement>('[aria-label="Page suivante"]')!.click(); fixture.detectChanges();
      screen.querySelector<HTMLInputElement>('tbody input')!.click(); fixture.detectChanges();
      click(role === 'EXPERT' ? 'Soumettre la sélection' : 'Approuver la sélection');
      click('Confirmer');
      expect(screen.querySelector<HTMLButtonElement>('.batch-toolbar button')!.disabled).toBe(true);
      for (let i = 0; i < 6; i++) {
        http.expectOne('/api/v1/auth/csrf').flush({ headerName: 'X-CSRF-TOKEN', token: 'fixture' });
        const req = http.expectOne(`/api/v1/question-versions/v${i}/${role === 'EXPERT' ? 'submit' : 'approve'}`);
        expect(req.request.headers.get('X-CSRF-TOKEN')).toBe('fixture');
        if (i === 2) req.flush(null, { status: 409, statusText: 'Conflict' }); else req.flush({});
      }
      if (role === 'EXPERT') http.expectOne('/api/v1/categories?page=0').flush([]);
      http.expectOne(`${path}?page=0`).flush(rows);
      fixture.detectChanges();
      expect(screen.textContent).toContain('5 question(s)');
      expect(screen.textContent).toContain('1 échec(s)');
      expect(screen.textContent).toContain('FR_FIXTURE_2');
      http.verify();
    });
  }

  it('selects all eligible results and clears selection on search', () => {
    const { fixture, http, screen, click } = setup();
    click('Sélectionner tous');
    expect(screen.textContent).toContain('26 question(s) sélectionnée(s)');
    const search = screen.querySelector<HTMLInputElement>('input[type=search]')!;
    search.value = 'FIXTURE_1'; search.dispatchEvent(new Event('input')); fixture.detectChanges();
    expect(screen.textContent).toContain('0 question(s) sélectionnée(s)');
    http.verify();
  });

  it('keeps admin consultation read only', () => {
    const { screen, http } = setup('ADMIN');
    expect(screen.querySelector('.batch-toolbar')).toBeNull();
    expect(screen.querySelector('input[type=checkbox]')).toBeNull();
    http.verify();
  });
});
