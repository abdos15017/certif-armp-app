import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

export interface ExamCounts {
  sessions: number;
  scheduled: number;
  running: number;
  completed: number;
  cancelled: number;
  registered: number;
  absent: number;
  finalized: number;
  passed: number;
  successPercent: number | null;
  averageDurationSeconds: number | null;
  testCertificates: number;
  testRevoked: number;
}

export interface LevelReport {
  level: string | null;
  counts: ExamCounts;
}

export interface SessionReport {
  title?: string;
  approved: boolean;
  sessionId: string;
  level: string;
  status: string;
  scheduledAt: string;
  counts: ExamCounts;
}

export interface BankReport {
  categoryName?: string;
  categoryId: string;
  categoryCode: string;
  level: string;
  versions: number;
  questions: number;
  approved: number;
  pending: number;
  archived: number;
  selections: number;
}

export interface ResultSummary {
  birthDate?: string | null; birthPlace?: string | null; nni?: string | null; gender?: string | null;
  attemptId: string;
  sessionId: string;
  candidateId: string;
  firstName: string;
  lastName: string;
  level: string;
  language: string;
  status: string;
  scorePercent: number | null;
  decision: string | null;
  finalizedAt: string | null;
  cancelledAt: string | null;
}

interface Choice {
  code: string;
  text: string;
}

export interface ResultDetail {
  durationMinutes: number;
  elapsedSeconds: number;
  result: ResultSummary;
  answers: {
    options: Choice[];
    questionVersionId: string;
    position: number;
    prompt: string;
    selected: Choice | null;
    correct: Choice;
    selectionCorrect: boolean | null;
    savedAt: string | null;
  }[];
}

export type Filters = Record<string, string>;

export interface ActivityCount {
  action: string;
  total: number;
}

export interface AdminQueue {
  submittedTemplates: number;
  pendingRevocations: number;
  pendingReinstatements: number;
}

export interface PedagogicalActivity {
  questionsCreated: number;
  questionsRevised: number;
  questionsSubmitted: number;
  questionsApproved: number;
  questionsRejected: number;
  importsCommitted: number;
  rowsAccepted: number;
  rowsIgnored: number;
  rowsRejected: number;
}

@Injectable({ providedIn: 'root' })
export class ReportingApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/reports';

  activity(filters: Filters) {
    return this.http.get<ActivityCount[]>(`${this.base}/activity`, { params: this.params(filters) });
  }

  adminQueue() {
    return this.http.get<AdminQueue>(`${this.base}/approval-queues/admin`);
  }

  questionQueue() {
    return this.http.get<{ pendingQuestions: number }>(`${this.base}/approval-queues/questions`);
  }

  pedagogicalActivity(filters: Filters) {
    return this.http.get<PedagogicalActivity>(`${this.base}/pedagogical-activity`, { params: this.params(filters) });
  }

  exams(filters: Filters) {
    return this.http.get<LevelReport[]>(`${this.base}/exams`, { params: this.params(filters) });
  }

  sessions(filters: Filters, page: number) {
    return this.http.get<SessionReport[]>(`${this.base}/sessions`, {
      params: this.params({ ...filters, page: String(page) }),
    });
  }

  bank(filters: Filters, page: number) {
    return this.http.get<BankReport[]>(`${this.base}/question-bank`, {
      params: this.params({ ...filters, page: String(page) }),
    });
  }

  results(filters: Filters, page: number) {
    return this.http.get<ResultSummary[]>(`${this.base}/results`, {
      params: this.params({ ...filters, page: String(page) }),
    });
  }

  detail(id: string) {
    return this.http.get<ResultDetail>(`${this.base}/results/${encodeURIComponent(id)}`);
  }

  exportUrl(format: 'xlsx' | 'pdf', filters: Filters, page: number) {
    return `${this.base}/export?${this.params({ ...filters, page: String(page), format })}`;
  }

  private params(filters: Filters): HttpParams {
    const values = Object.entries(filters).map(([key, value]) => [key, value.trim()]);
    return new HttpParams({ fromObject: Object.fromEntries(values.filter(([, value]) => value !== '')) });
  }
}
