import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';

interface Overview {
  exams: { code: string; title: string; passed: number; failed: number }[];
  activityFrom: string;
  activity: { date: string; total: number }[];
  questions: { code: string; prompt: string; selections: number }[];
}

const COLORS = ['#70b97c', '#4c9fbe', '#61b7a7', '#6667aa', '#7997a6', '#a5b9b2'];

@Component({
  templateUrl: './dashboard.html',
  styleUrls: ['../management.css', './dashboard.css'],
})
export class Dashboard {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly data = signal<Overview | null>(null);
  protected readonly pending = signal(true);
  protected readonly error = signal('');
  protected readonly examMax = computed(() =>
    Math.max(1, ...(this.data()?.exams ?? []).flatMap((row) => [row.passed, row.failed])));
  protected readonly activity = computed(() => {
    const data = this.data();
    if (!data) return [];
    const days = new Map(data.activity.map((entry) => [entry.date, entry.total]));
    const first = Date.parse(data.activityFrom);
    return Array.from({ length: 30 }, (_, index) => {
      const date = new Date(first + index * 86_400_000).toISOString().slice(0, 10);
      return { date, total: days.get(date) ?? 0 };
    });
  });
  protected readonly activityMax = computed(() => Math.max(1, ...this.activity().map((day) => day.total)));
  protected readonly line = computed(() => this.activity().map((day, index) =>
    `${30 + index * 10},${100 - day.total / this.activityMax() * 80}`).join(' '));
  protected readonly questions = computed(() => (this.data()?.questions ?? []).map((row, index) => ({
    ...row, color: COLORS[index],
  })));
  protected readonly donut = computed(() => {
    const total = this.questions().reduce((sum, row) => sum + row.selections, 0);
    let start = 0;
    const segments = this.questions().map((row) => {
      const end = start + row.selections * 100 / total;
      const segment = `${row.color} ${start}% ${end}%`;
      start = end;
      return segment;
    });
    return `conic-gradient(${segments.join(', ')})`;
  });

  constructor() {
    this.http.get<Overview>('/api/v1/reports/dashboard').pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.pending.set(false)),
    ).subscribe({
      next: (data) => this.data.set(data),
      error: (failure: HttpErrorResponse) => {
        if (failure.status !== 401 && failure.status !== 403) this.error.set('Le dashboard est indisponible.');
      },
    });
  }
}
