import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { catchError, concatMap, finalize, forkJoin, from, map, Observable, of, toArray } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
import { ManagementDialog } from '../management-dialog';
import { readPages } from '../read-pages';

interface Category {
  id: string; code: string; nameFr: string; nameAr: string; archived: boolean;
  descriptionFr: string | null; descriptionAr: string | null; createdAt: string | null; questionCount: number;
}
interface Summary {
  id: string; questionId: string; externalCode: string; versionNo: number;
  status: string; promptFr: string; level: string; categoryName: string;
}
interface Content {
  categoryId: string; level: string; promptFr: string; promptAr: string;
  options: { fr: string; ar: string }[]; correctCode: string; regulatoryReference: string | null;
}
interface Version extends Pick<Summary, 'id' | 'questionId' | 'externalCode' | 'versionNo' | 'status'> { content: Content }
interface ImportReport {
  id: string; phase: 'PREVIEW' | 'COMMITTED'; accepted: number; ignored: number; rejected: number;
  lines: { line: number; status: string; reason: string | null }[];
}
type Dialog = 'choose' | 'question' | 'import' | 'category' | 'detail' | 'batch';

@Component({
  imports: [FormsModule, DatePipe, ManagementDialog],
  templateUrl: './question-bank.html',
  styleUrls: ['../management.css', './question-bank.css'],
})
export class QuestionBank {
  private readonly auth = inject(AuthApi);
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly categoryPage = inject(ActivatedRoute).snapshot.data['categories'] === true;
  protected readonly approvalsPage = inject(ActivatedRoute).snapshot.data['approvals'] === true;
  private readonly questionPath = this.approvalsPage ? '/api/v1/question-approvals' : '/api/v1/question-versions';
  protected readonly role = signal<'EXPERT' | 'MANAGER' | 'ADMIN' | null>(null);
  protected readonly pending = signal(false);
  protected readonly error = signal('');
  protected readonly notice = signal('');
  protected readonly categories = signal<Category[]>([]);
  protected readonly questions = signal<Summary[]>([]);
  protected readonly dialog = signal<Dialog | null>(null);
  protected readonly current = signal<Version | null>(null);
  protected readonly revising = signal(false);
  protected readonly file = signal<File | null>(null);
  protected readonly report = signal<ImportReport | null>(null);
  protected readonly filter = signal('');
  protected readonly page = signal(0);
  protected readonly pageSize = signal(5);
  protected readonly selected = signal<Set<string>>(new Set());
  protected readonly batchErrors = signal<string[]>([]);
  protected readonly levels = [
    { id: 'BEGINNER', label: 'Débutant' }, { id: 'INTERMEDIATE', label: 'Intermédiaire' },
    { id: 'ADVANCED', label: 'Avancé' },
  ];
  protected readonly letters = ['A', 'B', 'C', 'D'];
  protected readonly statuses: Record<string, string> = {
    DRAFT: 'Brouillon', PENDING_MANAGER_APPROVAL: 'En attente', APPROVED: 'Approuvée',
    REJECTED: 'Rejetée', ARCHIVED: 'Archivée',
  };
  protected level = '';
  protected code = '';
  protected category = { code: '', nameFr: '', nameAr: '', descriptionFr: '', descriptionAr: '' };
  protected content = this.emptyContent();
  protected readonly matchingCategories = computed(() => this.categories().filter((row) =>
    this.matches(row.nameFr, row.nameAr, row.code, row.descriptionFr ?? '', row.descriptionAr ?? '')));
  protected readonly matchingQuestions = computed(() => this.questions().filter((row) =>
    this.matches(row.externalCode, row.promptFr, row.categoryName, this.levelLabel(row.level))));
  protected readonly count = computed(() => this.categoryPage ? this.matchingCategories().length : this.matchingQuestions().length);

  protected readonly visibleQuestions = computed(() => this.pageRows(this.matchingQuestions()));
  protected readonly visibleCategories = computed(() => this.pageRows(this.matchingCategories()));
  protected readonly canBatch = computed(() => !this.categoryPage &&
    (this.role() === 'EXPERT' || (this.role() === 'MANAGER' && this.approvalsPage)));
  protected readonly eligibleQuestions = computed(() => {
    const latest = new Map<string, number>();
    for (const row of this.questions()) latest.set(row.questionId, Math.max(latest.get(row.questionId) ?? 0, row.versionNo));
    return this.matchingQuestions().filter((row) => this.canBatch() &&
      row.status === (this.role() === 'EXPERT' ? 'DRAFT' : 'PENDING_MANAGER_APPROVAL') &&
      row.versionNo === latest.get(row.questionId));
  });
  protected readonly selectedQuestions = computed(() => this.eligibleQuestions().filter((row) => this.selected().has(row.id)));
  protected readonly eligiblePage = computed(() => this.visibleQuestions().filter((row) => this.eligible(row.id)));
  protected readonly pageSelected = computed(() => this.eligiblePage().length > 0 &&
    this.eligiblePage().every((row) => this.selected().has(row.id)));
  protected readonly pagePartial = computed(() => !this.pageSelected() &&
    this.eligiblePage().some((row) => this.selected().has(row.id)));
  protected readonly pageCount = computed(() => Math.max(1, Math.ceil(this.count() / this.pageSize())));

  protected eligible(id: string): boolean { return this.eligibleQuestions().some((row) => row.id === id); }

  protected resize(value: string): void {
    const size = Number(value);
    if (![5, 10, 25, 50, 100].includes(size)) return;
    this.pageSize.set(size);
    this.page.set(0);
  }

  protected search(value: string): void {
    this.filter.set(value);
    this.page.set(0);
    this.selected.set(new Set());
  }

  protected toggle(id: string): void {
    if (this.pending() || !this.eligible(id)) return;
    this.selected.update((ids) => {
      const next = new Set(ids);
      if (next.has(id)) next.delete(id); else next.add(id);
      return next;
    });
  }

  protected selectPage(): void {
    if (this.pending()) return;
    const remove = this.pageSelected();
    this.selected.update((ids) => {
      const next = new Set(ids);
      for (const row of this.eligiblePage()) { if (remove) next.delete(row.id); else next.add(row.id); }
      return next;
    });
  }

  protected clearSelection(): void { if (!this.pending()) this.selected.set(new Set()); }

  protected selectAll(): void {
    if (!this.pending()) this.selected.set(new Set(this.eligibleQuestions().map((row) => row.id)));
  }

  protected batch(): void {
    const rows = this.selectedQuestions();
    if (!this.canBatch() || !rows.length || this.pending()) return;
    const action = this.role() === 'EXPERT' ? 'submit' : 'approve';
    this.batchErrors.set([]);
    this.run(from(rows).pipe(concatMap((row) =>
      this.auth.postWithCsrf(`/api/v1/question-versions/${encodeURIComponent(row.id)}/${action}`, null).pipe(
        map(() => ({ row, ok: true, status: 0 })),
        catchError((failure: HttpErrorResponse) => of({ row, ok: false, status: failure.status })),
      )), toArray()), (results) => {
      const failed = results.filter((result) => !result.ok);
      this.batchErrors.set(failed.map(({ row, status }) => `${row.promptFr} — ${
        status === 409 ? 'État modifié ou catégorie archivée.' : status === 401 || status === 403
          ? 'Accès refusé ou session expirée.' : 'Opération non confirmée. Vérifiez son état avant de réessayer.'}`));
      this.notice.set(`${results.length - failed.length} question(s) ${action === 'submit' ? 'soumise(s)' : 'approuvée(s)'} · ${failed.length} échec(s).`);
      this.selected.set(new Set());
      this.dialog.set(null);
    }, () => this.reload());
  }

  constructor() {
    this.run(this.auth.me(), ({ role }) => {
      if (role === 'CANDIDATE') return;
      if (this.approvalsPage ? role === 'MANAGER' : role === 'EXPERT' || (role === 'ADMIN' && !this.categoryPage)) {
        this.role.set(role);
      }
    }, () => { if (this.role()) this.reload(); });
  }

  protected levelLabel(value: string): string { return this.levels.find((level) => level.id === value)?.label ?? value; }

  protected pageRows<T>(rows: T[]): T[] {
    return rows.slice(this.page() * this.pageSize(), (this.page() + 1) * this.pageSize());
  }

  protected start(): void {
    this.error.set('');
    this.notice.set('');
    this.level = '';
    this.dialog.set('choose');
  }

  protected addCategory(): void {
    this.error.set('');
    this.category = { code: '', nameFr: '', nameAr: '', descriptionFr: '', descriptionAr: '' };
    this.dialog.set('category');
  }

  protected saveCategory(): void {
    const { code, nameFr, nameAr, descriptionFr, descriptionAr } = this.category;
    if (!nameFr.trim() || !nameAr.trim()) {
      this.error.set('Renseignez les deux noms.');
      return;
    }
    this.write('/api/v1/categories', {
      code: code.trim(), nameFr: nameFr.trim(), nameAr: nameAr.trim(),
      descriptionFr: descriptionFr.trim() || null, descriptionAr: descriptionAr.trim() || null,
    }, 'Catégorie créée.');
  }

  protected choose(mode: 'question' | 'import'): void {
    if (!this.level) return;
    this.error.set('');
    this.code = '';
    this.content = this.emptyContent();
    this.content.level = this.level;
    this.revising.set(false);
    this.file.set(null);
    this.report.set(null);
    this.dialog.set(mode);
  }

  protected open(id: string, edit = false): void {
    this.run(this.http.get<Version>(`${this.questionPath}/${encodeURIComponent(id)}`), (version) => {
      this.current.set(version);
      this.code = version.externalCode;
      this.content = { ...version.content, options: version.content.options.map((option) => ({ ...option })) };
      this.revising.set(edit);
      this.dialog.set(edit ? 'question' : 'detail');
    });
  }

  protected saveQuestion(): void {
    const { categoryId, level, promptFr, promptAr, options, correctCode, regulatoryReference } = this.content;
    if (!categoryId || !level || !promptFr.trim() || !promptAr.trim() || !correctCode ||
        options.some((option) => !option.fr.trim() || !option.ar.trim())) {
      this.error.set('Renseignez les deux énoncés, les quatre choix bilingues et la bonne réponse.');
      return;
    }
    const content = {
      categoryId, level, promptFr: promptFr.trim(), promptAr: promptAr.trim(), correctCode,
      options: options.map(({ fr, ar }) => ({ fr: fr.trim(), ar: ar.trim() })),
      regulatoryReference: regulatoryReference?.trim() || null,
    };
    const version = this.current();
    if (this.revising() && version) {
      this.write(`/api/v1/questions/${version.questionId}/versions`, content, 'Révision enregistrée en brouillon.');
    } else {
      this.write('/api/v1/questions', { externalCode: this.code.trim(), content }, 'Question enregistrée en brouillon.');
    }
  }

  protected decide(version: Pick<Version, 'id'>, action: 'submit' | 'approve' | 'reject'): void {
    this.write(`/api/v1/question-versions/${version.id}/${action}`, null, 'État de la version mis à jour.');
  }

  protected selectFile(files: FileList | null): void {
    this.file.set(files?.item(0) ?? null);
    this.report.set(null);
    this.error.set('');
  }

  protected upload(commit: boolean): void {
    const file = this.file();
    const report = this.report();
    if (!file || (commit && report?.phase !== 'PREVIEW')) return;
    const form = new FormData();
    form.set('file', file);
    form.set('level', this.level);
    const path = commit ? `/${report!.id}/commit` : '/preview';
    this.run(this.auth.postWithCsrf<ImportReport>(`/api/v1/question-imports${path}`, form), (result) => {
      this.report.set(result);
    }, () => { if (this.report()?.phase === 'COMMITTED') this.reload(); });
  }

  private reload(): void {
    this.run(forkJoin({
      categories: this.role() === 'EXPERT'
        ? readPages((page) => this.http.get<Category[]>('/api/v1/categories', { params: { page } }))
        : of([] as Category[]),
      questions: this.categoryPage ? of([] as Summary[]) : readPages((page) =>
        this.http.get<Summary[]>(this.questionPath, { params: { page } })),
    }), ({ categories, questions }) => {
      this.categories.set(categories);
      this.questions.set(questions);
      this.page.set(0);
    });
  }

  private write(path: string, body: object | null, notice: string): void {
    this.run(this.auth.postWithCsrf(path, body), () => {
      this.dialog.set(null);
      this.notice.set(notice);
    }, () => this.reload());
  }

  private run<T>(request: Observable<T>, success: (value: T) => void, complete?: () => void): void {
    if (this.pending()) return;
    this.pending.set(true);
    this.error.set('');
    let succeeded = false;
    request.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      this.pending.set(false);
      if (succeeded) complete?.();
    })).subscribe({
      next: (value) => { success(value); succeeded = true; },
      error: (failure: HttpErrorResponse) => this.error.set(
        failure.status === 400 ? 'Vérifiez les champs ou le fichier Excel.'
          : failure.status === 409 ? 'Code déjà utilisé ou état incompatible avec cette opération.'
          : failure.status === 401 || failure.status === 403 ? 'Cette action est réservée au rôle habilité.'
          : 'Impossible de terminer l’opération.'),
    });
  }

  private matches(...values: string[]): boolean {
    return values.join(' ').toLocaleLowerCase('fr').includes(this.filter().trim().toLocaleLowerCase('fr'));
  }

  private emptyContent(): Content {
    return { categoryId: '', level: '', promptFr: '', promptAr: '', correctCode: '', regulatoryReference: null,
      options: Array.from({ length: 4 }, () => ({ fr: '', ar: '' })) };
  }
}
