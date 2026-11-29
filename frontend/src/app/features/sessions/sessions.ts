import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, FormControl, ReactiveFormsModule } from '@angular/forms';
import { finalize, forkJoin, Observable } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
import { ManagementDialog } from '../management-dialog';
import { readPages } from '../read-pages';
import { ReportingApi, SessionReport } from '../reporting/reporting-api';

interface Session {
  id: string; title: string; scheduledAt: string; scheduledEndAt: string | null; status: string;
  openEnded: boolean; approved: boolean; candidateCount: number; questionCount: number; cancellationReason: string | null;
}
interface Model { templateId: string; title: string; code: string; status: string }
interface Candidate { id: string; firstName: string; lastName: string; username: string; status: string }
interface Timing { startedAt: string; expiresAt: string }

@Component({
  imports: [DatePipe, ReactiveFormsModule, ManagementDialog],
  templateUrl: './sessions.html',
  styleUrl: '../management.css',
})
export class Sessions {
  private readonly auth = inject(AuthApi);
  private readonly http = inject(HttpClient);
  private readonly reports = inject(ReportingApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly base = '/api/v1/sessions';
  protected readonly role = signal<'ADMIN' | 'MANAGER' | null>(null);
  protected readonly checking = signal(true);
  protected readonly pending = signal(false);
  protected readonly rows = signal<SessionReport[]>([]);
  protected readonly current = signal<Session | null>(null);
  protected readonly timing = signal<Timing | null>(null);
  protected readonly page = signal(0);
  protected readonly error = signal('');
  protected readonly message = signal('');
  protected readonly editor = signal(false);
  protected readonly adding=signal(false);
  protected readonly additions=new FormControl<string[]>([],{nonNullable:true});
  protected readonly confirmation = signal<'start' | 'cancel' | 'close' | null>(null);
  protected readonly models = signal<Model[]>([]);
  protected readonly candidates = signal<Candidate[]>([]);
  protected readonly statusLabels: Record<string, string> = {
    SCHEDULED: 'Programmée', RUNNING: 'En cours', COMPLETED: 'Clôturée', CANCELLED: 'Annulée',
  };
  protected readonly form = inject(FormBuilder).nonNullable.group({
    templateId: '', scheduledAt: '', candidateIds: [] as string[], openEnded: true,
  });
  protected readonly reason = new FormControl('', { nonNullable: true });

  constructor() {
    this.auth.me().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.checking.set(false))).subscribe({
      next: ({ role }) => {
        if (role !== 'ADMIN' && role !== 'MANAGER') return;
        this.role.set(role);
        this.load(0);
      },
      error: (error: HttpErrorResponse) => { if (error.status !== 401) this.failure(error); },
    });
  }

  protected load(page: number): void {
    if (this.pending() || page < 0) return;
    this.resetDetail();
    this.run(this.reports.sessions({}, page), (rows) => { this.rows.set(rows); this.page.set(page); });
  }

  protected open(id: string): void {
    this.resetDetail();
    this.run(this.http.get<Session>(this.url(id)), (session) => this.current.set(session));
  }

  protected prepareCandidates():void {
    this.run(readPages(page=>this.http.get<Candidate[]>('/api/v1/users',{params:{role:'CANDIDATE',page}})),rows=>{this.candidates.set(rows.filter(c=>c.status==='ACTIVE'));this.additions.reset();this.adding.set(true);});
  }
  protected enroll():void {
    const s=this.current();if(!s||!this.additions.value.length)return;
    this.run(this.auth.postWithCsrf<Session>(`${this.url(s.id)}/candidates`,{candidateIds:this.additions.value}),updated=>{this.current.set(updated);this.adding.set(false);this.rows.update(rows=>rows.map(row=>row.sessionId===s.id?{...row,counts:{...row.counts,registered:updated.candidateCount}}:row));this.message.set('Candidats ajoutés à la session.');});
  }
  protected prepare(): void {
    if (this.role() !== 'MANAGER') return;
    this.resetDetail();
    this.run(forkJoin({
      models: readPages((page) => this.http.get<Model[]>('/api/v1/exam-templates', { params: { page } })),
      candidates: readPages((page) => this.http.get<Candidate[]>('/api/v1/users', { params: { role: 'CANDIDATE', page } })),
    }), ({ models, candidates }) => {
      this.form.reset();
      this.models.set(models.filter((model) => model.status === 'ACTIVE'));
      this.candidates.set(candidates.filter((candidate) => candidate.status === 'ACTIVE'));
      this.editor.set(true);
    });
  }

  protected schedule(): void {
    const { templateId, scheduledAt, candidateIds, openEnded } = this.form.getRawValue();
    const date = new Date(scheduledAt);
    if (!templateId || !candidateIds.length || !Number.isFinite(date.getTime()) || date.getTime() <= Date.now()) {
      this.error.set('Choisissez un modèle, une date future et au moins un candidat.');
      return;
    }
    this.run(this.auth.postWithCsrf<Session>(this.base, { templateId, scheduledAt: date.toISOString(), candidateIds, openEnded }),
      (session) => {
        this.editor.set(false);
        this.current.set(session);
        this.message.set('Session programmée. Approbation Admin requise avant démarrage.');
      });
  }

  protected approve(id: string): void {
    this.run(this.auth.postWithCsrf<Session>(`${this.url(id)}/approve`,null),updated=>{if(this.current()?.id === id) this.current.set(updated);this.rows.update(rows=>rows.map(row=>row.sessionId === id ? {...row,approved:true}:row));this.message.set('Session approuvée. Le Manager peut la démarrer.');});
  }

  protected begin(action: 'start' | 'cancel' | 'close'): void {
    this.reason.reset();
    this.confirmation.set(action);
  }

  protected confirm(session: Session, action: 'start' | 'cancel' | 'close'): void {
    const reason = this.reason.value.trim();
    if (action === 'cancel' && !reason) {
      this.error.set('Renseignez le motif d’annulation.');
      return;
    }
    const url = this.url(session.id);
    this.run(this.auth.postWithCsrf<Timing | null>(`${url}/${action}`, action === 'cancel' ? { reason } : null), (timing) => {
      const updated = action === 'start' ? { ...session, status: 'RUNNING', approved: true }
        : action === 'close' ? { ...session, status: 'COMPLETED' } : { ...session, status: 'CANCELLED', cancellationReason: reason };
      this.timing.set(action === 'start' ? timing : null);
      this.current.set(updated);
      this.rows.update((rows) => rows.map((row) => row.sessionId === updated.id ? { ...row, status: updated.status, approved: updated.approved } : row));
      this.confirmation.set(null);
      this.message.set(action === 'start' ? 'Session démarrée.' : action === 'close' ? 'Session clôturée.' : 'Session annulée.');
    });
  }

  private run<T>(request: Observable<T>, next: (result: T) => void): void {
    if (this.pending()) return;
    this.error.set('');
    this.message.set('');
    this.pending.set(true);
    request.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({ next, error: (error: HttpErrorResponse) => this.failure(error) });
  }

  protected resetDetail(): void {
    this.current.set(null);
    this.adding.set(false);
    this.timing.set(null);
    this.editor.set(false);
    this.confirmation.set(null);
  }

  private url(id: string): string { return `${this.base}/${encodeURIComponent(id)}`; }

  private failure(error: HttpErrorResponse): void {
    if (error.status === 401 || error.status === 403) {
      this.role.set(null);
      this.rows.set([]);
      this.resetDetail();
    }
    const messages: Record<string, string> = {
      SESSION_APPROVAL_REQUIRED: 'L’Admin doit approuver cette session avant son démarrage.',
      TEMPLATE_NOT_ACTIVE: 'Le modèle n’est plus actif.',
      CANDIDATE_SCHEDULE_OVERLAP: 'Un candidat est déjà inscrit sur un créneau qui se chevauche.',
      EXAM_BANK_CAPACITY_INSUFFICIENT: 'La banque de questions approuvées est insuffisante pour ce modèle.',
    };
    const code = error.error?.code;
    this.error.set((typeof code === 'string' ? messages[code] : undefined)
      ?? (error.status === 409 ? 'L’état de la session ne permet plus cette opération.'
        : error.status === 401 || error.status === 403 ? 'Reconnectez-vous avec un compte habilité.'
        : 'Impossible de terminer l’opération. Vérifiez les paramètres et actualisez la liste.'));
  }
}
