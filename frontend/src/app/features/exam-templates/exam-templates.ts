import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
import { ManagementDialog } from '../management-dialog';
import { readPages } from '../read-pages';

type Status = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'REJECTED' | 'ACTIVE' | 'SUPERSEDED';
interface Summary { id: string; templateId: string; code: string; versionNo: number; title: string; status: Status }
interface Version extends Summary {
  level: string; questionCount: number; durationMinutes: number; passThreshold: number; categoryIds: string[];
}
interface Category { id: string; code: string; nameFr: string; archived: boolean }
type Decision = 'submit' | 'approve' | 'reject' | 'activate';

@Component({
  imports: [ReactiveFormsModule, ManagementDialog],
  templateUrl: './exam-templates.html',
  styleUrl: '../management.css',
})
export class ExamTemplates {
  private readonly http = inject(HttpClient);
  private readonly api = inject(AuthApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly base = '/api/v1/exam-templates';
  protected readonly role = signal<'ADMIN' | 'MANAGER' | 'EXPERT' | null>(null);
  protected readonly checking = signal(true);
  protected readonly pending = signal(false);
  protected readonly categoriesPending = signal(false);
  protected readonly categoriesReady = signal(false);
  protected readonly rows = signal<Summary[]>([]);
  protected readonly categories = signal<Category[]>([]);
  protected readonly chosen = signal<string[]>([]);
  protected readonly current = signal<Version | null>(null);
  protected readonly editor = signal<'create' | 'revise' | null>(null);
  protected readonly decision = signal<Decision | null>(null);
  protected readonly page = signal(0);
  protected readonly error = signal('');
  protected readonly message = signal('');
  protected readonly statusLabels: Record<Status, string> = {
    DRAFT: 'Brouillon', SUBMITTED: 'Soumis', APPROVED: 'Approuvé', REJECTED: 'Rejeté',
    ACTIVE: 'Actif', SUPERSEDED: 'Remplacé',
  };
  protected readonly levelLabels: Record<string, string> = {
    BEGINNER: 'Débutant', INTERMEDIATE: 'Intermédiaire', ADVANCED: 'Avancé',
  };
  protected readonly actions: Record<Decision, string> = {
    submit: 'Soumettre', approve: 'Approuver', reject: 'Rejeter', activate: 'Activer',
  };
  protected readonly form = inject(FormBuilder).nonNullable.group({
    code: '', title: '', level: 'BEGINNER', questionCount: 80, durationMinutes: 60, passThreshold: 50, confirmed: false,
  });

  constructor() {
    this.api.me().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.checking.set(false))).subscribe({
      next: ({ role }) => {
        if (role === 'CANDIDATE') return;
        this.role.set(role);
        this.load(0);
      },
      error: (error: HttpErrorResponse) => {
        if (error.status !== 401) this.failure(error);
      },
    });
  }

  protected load(page: number, keepSelection = false): void {
    if (page < 0 || this.pending()) return;
    if (!keepSelection) this.close();
    this.error.set('');
    this.pending.set(true);
    this.http.get<Summary[]>(this.base, { params: { page } })
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: (rows) => { this.rows.set(rows); this.page.set(page); },
        error: (error: HttpErrorResponse) => this.failure(error),
      });
  }

  protected open(id: string): void {
    this.close();
    this.error.set('');
    this.message.set('');
    this.pending.set(true);
    this.http.get<Version>(`${this.base}/versions/${encodeURIComponent(id)}`)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: (version) => this.current.set(version),
        error: (error: HttpErrorResponse) => this.failure(error),
      });
  }

  protected edit(mode: 'create' | 'revise'): void {
    if (this.role() !== 'MANAGER') return;
    const version = mode === 'revise' ? this.current() : null;
    if (mode === 'create') this.current.set(null);
    this.decision.set(null);
    this.message.set('');
    this.error.set('');
    this.form.reset(version ? { ...version, confirmed: false } : undefined);
    this.chosen.set(version?.categoryIds ?? []);
    this.editor.set(mode);
    if (!this.categoriesReady() && !this.categoriesPending()) this.loadCategories();
  }

  protected selectCategories(all: boolean): void {
    this.chosen.set(all ? this.categories().filter(category => !category.archived).map(category => category.id) : []);
  }

  protected toggle(id: string, checked: boolean): void {
    this.chosen.update((ids) => checked ? [...ids, id] : ids.filter((value) => value !== id));
  }

  protected save(): void {
    const current = this.current();
    const mode = this.editor();
    const { code, title, level, questionCount, durationMinutes, passThreshold, confirmed } = this.form.getRawValue();
    if (!mode || this.role() !== 'MANAGER' || !this.categoriesReady()) return;
    if (!title.trim() || !Number.isInteger(questionCount)
        || questionCount < 1 || !Number.isInteger(durationMinutes) || durationMinutes < 1
        || !Number.isFinite(passThreshold) || passThreshold < 0 || passThreshold > 100
        || (current?.status === 'ACTIVE' && !confirmed)) {
      this.error.set('Vérifiez les paramètres et la confirmation éventuelle.');
      return;
    }
    const parameters = { title: title.trim(), level, questionCount, durationMinutes, passThreshold, categoryIds: this.chosen() };
    if (mode === 'create') this.write(this.base, { code: code.trim(), parameters });
    else if (current) this.write(this.versionUrl(current, 'revise'), parameters);
  }

  protected confirm(version: Summary, action: Decision): void {
    this.write(this.versionUrl(version, action), null);
  }

  private loadCategories(): void {
    this.categoriesPending.set(true);
    readPages((page) => this.http.get<Category[]>('/api/v1/exam-templates/categories', { params: { page } })).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.categoriesPending.set(false)),
    ).subscribe({
      next: (categories) => { this.categories.set(categories); this.categoriesReady.set(true); },
      error: (error: HttpErrorResponse) => this.failure(error),
    });
  }

  private write(url: string, body: object | null): void {
    if (this.pending()) return;
    this.pending.set(true);
    this.error.set('');
    this.message.set('');
    let refresh = false;
    this.api.postWithCsrf<Version>(url, body)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
        this.pending.set(false);
        if (refresh) this.load(0, true);
      }))
      .subscribe({
        next: (version) => {
          this.editor.set(null);
          this.decision.set(null);
          this.current.set(version);
          this.message.set('Modèle enregistré.');
          if (this.rows().some((row) => row.templateId === version.templateId)) {
            this.rows.update((rows) => rows.map((row) => row.templateId === version.templateId ? version : row));
          } else refresh = true;
        },
        error: (error: HttpErrorResponse) => this.failure(error),
      });
  }

  protected close(): void {
    this.current.set(null);
    this.editor.set(null);
    this.decision.set(null);
  }

  private versionUrl(version: Summary, action: string): string {
    return `${this.base}/${version.templateId}/versions/${version.id}/${action}`;
  }

  private failure(error: HttpErrorResponse): void {
    if (error.status === 401 || error.status === 403) {
      this.role.set(null);
      this.rows.set([]);
      this.close();
    }
    this.error.set(error.status === 409 ? 'Le modèle ou une catégorie a changé d’état. Actualisez la liste.'
      : error.status === 400 ? 'Les paramètres du modèle sont invalides.'
      : error.status === 401 || error.status === 403 ? 'Reconnectez-vous avec un compte habilité.'
      : 'Impossible de terminer l’opération.');
  }
}
