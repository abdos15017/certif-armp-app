import { ACTIONS, actionLabel, targetLabel, detailLabel } from './audit-labels';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { finalize } from 'rxjs';

interface AuditEvent {
  id: number;
  occurredAt: string;
  actorId: string | null;
  actorName?: string | null;
  action: string;
  targetType: string;
  targetId: string;
  detailCode: string | null;
  requestId: string;
}

const PAGE_SIZE = 50;

@Component({
  selector: 'app-audit-panel',
  imports: [DatePipe, ReactiveFormsModule],
  templateUrl: './audit-panel.html',
  styleUrl: './audit-panel.css',
})
export class AuditPanel {
  protected readonly actionLabel=actionLabel;
  protected readonly targetLabel=targetLabel;
  protected readonly detailLabel=detailLabel;
  protected readonly actionOptions=Object.entries(ACTIONS).sort((a,b)=>a[1].localeCompare(b[1],'fr'));
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  private appliedAction = '';
  private cursors: (number | null)[] = [null];

  protected readonly filters = new FormGroup({ action: new FormControl('', { nonNullable: true }) });
  protected readonly events = signal<AuditEvent[]>([]);
  protected readonly pending = signal(false);
  protected readonly error = signal('');
  protected readonly ready = signal(false);
  protected readonly page = signal(0);
  protected readonly hasNext = signal(false);

  constructor() {
    this.apply();
  }

  protected apply(): void {
    this.load(this.filters.controls.action.value.trim().toUpperCase(), [null], 0);
  }

  protected previous(): void {
    if (this.page() > 0) this.load(this.appliedAction, this.cursors, this.page() - 1);
  }

  protected next(): void {
    const last = this.events().at(-1);
    if (!this.hasNext() || !last) return;
    this.load(this.appliedAction, [...this.cursors.slice(0, this.page() + 1), last.id], this.page() + 1);
  }

  protected exportUrl(): string {
    const ids = this.events().map((event) => event.id).join(',');
    return `/api/v1/audit-events/export?${new HttpParams().set('ids', ids)}`;
  }

  private load(action: string, cursors: (number | null)[], page: number): void {
    if (this.pending()) return;
    this.pending.set(true);
    this.error.set('');
    let params = new HttpParams().set('limit', PAGE_SIZE + 1);
    if (action) params = params.set('action', action);
    const before = cursors[page];
    if (before !== null) params = params.set('before', before);

    this.http.get<AuditEvent[]>('/api/v1/audit-events', { params })
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: (events) => {
          this.appliedAction = action;
          this.cursors = cursors;
          this.page.set(page);
          this.events.set(events.slice(0, PAGE_SIZE));
          this.hasNext.set(events.length > PAGE_SIZE);
          this.ready.set(true);
        },
        error: (failure: HttpErrorResponse) => {
          if (failure.status === 401 || failure.status === 403) {
            this.events.set([]);
            this.ready.set(false);
            this.error.set('Reconnectez-vous avec un compte Administrateur pour consulter le journal.');
          } else {
            this.error.set(failure.status === 400 ? 'Vérifiez l’action sélectionnée.' : 'Le journal est indisponible.');
          }
        },
      });
  }
}
