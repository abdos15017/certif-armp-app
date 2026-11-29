import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe, DecimalPipe, registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize, forkJoin, map, Observable } from 'rxjs';
import { actionLabel } from '../audit/audit-labels';
import { AuditPanel } from '../audit/audit-panel';
import { WorkspaceAccess } from '../workspace/workspace-access';
import {
  ActivityCount, AdminQueue, BankReport, Filters, LevelReport, PedagogicalActivity, ReportingApi, ResultDetail, ResultSummary,
  SessionReport,
} from './reporting-api';

type View = 'exams' | 'results' | 'bank' | 'workflow';
registerLocaleData(localeFr);
type Report = { view: 'exams'; levels: LevelReport[]; rows: SessionReport[] }
  | { view: 'results'; rows: ResultSummary[] }
  | { view: 'bank'; rows: BankReport[] }
  | { view: 'workflow'; adminQueue: AdminQueue; activity: ActivityCount[] }
  | { view: 'workflow'; queue: { pendingQuestions: number }; pedagogy: PedagogicalActivity };

const LABELS: Record<string, string> = {
  MALE: 'Homme', FEMALE: 'Femme', OTHER: 'Autre',
  BEGINNER: 'Débutant', INTERMEDIATE: 'Intermédiaire', ADVANCED: 'Avancé',
  SCHEDULED: 'Programmée', RUNNING: 'En cours', COMPLETED: 'Clôturée', CANCELLED: 'Annulé',
  FINALIZED: 'Finalisée', ADMITTED: 'Admis', FAILED: 'Ajourné',
};

@Component({
  selector: 'app-reporting-page',
  imports: [ReactiveFormsModule, DatePipe, DecimalPipe, AuditPanel],
  templateUrl: './reporting-page.html',
  styleUrls: ['./reporting-page.css', './reporting-chart.css'],
})
export class ReportingPage {
  protected readonly actionLabel=actionLabel;
  private readonly api = inject(ReportingApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);
  protected readonly role = inject(WorkspaceAccess).profile()?.role;
  protected readonly heading = this.route.snapshot.data['title'] as string;
  protected readonly auditOpen = this.route.snapshot.data['reportView'] === 'audit';
  protected readonly view = signal<View>(this.auditOpen ? 'exams' : this.route.snapshot.data['reportView']);
  protected readonly report = signal<Report | null>(null);
  protected readonly pending = signal(false);
  protected readonly error = signal('');
  protected readonly page = signal(0);
  protected readonly applied = signal<Filters>({});
  protected readonly answerSearch = signal('');
  protected answeredCount(detail: ResultDetail): number { return detail.answers.filter(answer => answer.selected !== null).length; }
  protected minutes(seconds: number): string { return (seconds / 60).toFixed(1); }
  protected readonly detail = signal<ResultDetail | null>(null);
  protected readonly detailPending = signal(false);
  protected readonly detailError = signal('');
  protected readonly levels = ['BEGINNER', 'INTERMEDIATE', 'ADVANCED'];
  protected readonly statuses = ['SCHEDULED', 'RUNNING', 'COMPLETED', 'CANCELLED'];
  protected readonly questionMetrics: ReadonlyArray<[keyof PedagogicalActivity, string]> = [
    ['questionsCreated', 'Questions créées, imports compris'],
    ['questionsRevised', 'Révisions créées'],
    ['questionsSubmitted', 'Versions soumises'],
    ['questionsApproved', 'Approbations'],
    ['questionsRejected', 'Rejets'],
  ];
  protected readonly importMetrics: ReadonlyArray<[keyof PedagogicalActivity, string]> = [
    ['importsCommitted', 'Imports confirmés'],
    ['rowsAccepted', 'Lignes créées'],
    ['rowsIgnored', 'Doublons ignorés'],
    ['rowsRejected', 'Lignes rejetées'],
  ];
  private readonly builder = inject(FormBuilder).nonNullable;
  protected readonly filters = this.builder.group({
    from: '', to: '', sessionId: '', templateId: '', level: '', status: '', managerId: '', attemptStatus: '',
  });
  protected readonly bankFilters = this.builder.group({ categoryId: '', level: '' });
  protected readonly activityFilters = this.builder.group({ from: '', to: '' });

  protected readonly total = computed(() => {
    const report = this.report();
    return report?.view === 'exams' ? report.levels.find((row) => row.level === null)?.counts : undefined;
  });
  protected readonly chart = computed(() => {
    const report = this.report();
    return report?.view === 'exams' ? report.levels.filter((row) => row.level !== null) : [];
  });
  constructor() {
    if (!this.auditOpen) this.apply();
  }

  protected label(value: string | null): string {
    return value === null ? '—' : LABELS[value] ?? value;
  }

  protected apply(): void {
    const { attemptStatus, ...examFilters } = this.filters.getRawValue();
    const view = this.view();
    const filters = view === 'workflow' ? this.activityFilters.getRawValue()
      : view === 'bank' ? this.bankFilters.getRawValue()
      : view === 'results' ? { ...examFilters, attemptStatus } : examFilters;
    this.load(filters, 0);
  }

  protected changePage(delta: number): void {
    this.load(this.applied(), this.page() + delta);
  }

  protected exportUrl(format: 'xlsx' | 'pdf'): string {
    return this.api.exportUrl(format, this.applied(), this.page());
  }

  protected showDetail(attemptId: string): void {
    if (this.detailPending()) return;
    this.answerSearch.set('');
    this.detail.set(null);
    this.detailError.set('');
    this.detailPending.set(true);
    this.api.detail(attemptId)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.detailPending.set(false)))
      .subscribe({
        next: (detail) => this.detail.set(detail),
        error: (failure: HttpErrorResponse) => this.detailError.set(this.message(failure)),
      });
  }

  private load(filters: Filters, page: number): void {
    if (this.pending() || this.detailPending() || page < 0) return;
    this.pending.set(true);
    this.error.set('');
    this.answerSearch.set('');
    this.detail.set(null);
    this.detailError.set('');
    this.request(this.view(), filters, page)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: (report) => {
          this.report.set(report);
          this.applied.set(filters);
          this.page.set(page);
        },
        error: (failure: HttpErrorResponse) => {
          if (failure.status === 401 || failure.status === 403) this.report.set(null);
          this.error.set(this.message(failure));
        },
      });
  }

  private request(view: View, filters: Filters, page: number): Observable<Report> {
    switch (view) {
      case 'exams':
        return forkJoin({ levels: this.api.exams(filters), rows: this.api.sessions(filters, page) })
          .pipe(map((data) => ({ view, ...data })));
      case 'results':
        return this.api.results(filters, page).pipe(map((rows) => ({ view, rows })));
      case 'bank':
        return this.api.bank(filters, page).pipe(map((rows) => ({ view, rows })));
      case 'workflow':
        return this.role === 'ADMIN'
          ? forkJoin({ adminQueue: this.api.adminQueue(), activity: this.api.activity(filters) })
            .pipe(map((data) => ({ view, ...data })))
          : forkJoin({ queue: this.api.questionQueue(), pedagogy: this.api.pedagogicalActivity(filters) })
            .pipe(map((data) => ({ view, ...data })));
    }
  }

  private message(failure: HttpErrorResponse): string {
    switch (failure.status) {
      case 400: return 'Vérifiez les dates et les identifiants des filtres.';
      case 401: return 'Votre session a expiré. Reconnectez-vous.';
      case 403: return 'Votre rôle ne permet pas cette consultation.';
      case 404: return 'Ce résultat n’est plus disponible.';
      default: return 'Les données ne sont pas disponibles. Réessayez.';
    }
  }
}
