import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AccountProfile, AuthApi } from './auth-api';
import { WorkspaceAccess } from '../workspace/workspace-access';

@Component({
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login {
  private readonly api = inject(AuthApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly router = inject(Router);
  private readonly isProfilePage = inject(ActivatedRoute).snapshot.data['profile'] === true;
  private readonly workspace = inject(WorkspaceAccess);
  protected readonly profile = signal<AccountProfile | null>(null);
  protected readonly pending = signal(true);
  protected readonly error = signal('');
  protected readonly credentials = inject(FormBuilder).nonNullable.group({
    username: ['', [Validators.required, Validators.maxLength(100)]],
    password: ['', Validators.required],
  });

  constructor() {
    if (this.isProfilePage) {
      this.profile.set(this.workspace.profile());
      this.pending.set(false);
      return;
    }
    this.api.me()
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: (profile) => {
          this.openWorkspace(profile);
        },
        error: (failure: HttpErrorResponse) => {
          if (failure.status !== 401) {
            this.error.set('Le service de connexion est indisponible.');
          }
        },
      });
  }

  protected login(): void {
    if (this.pending() || this.credentials.invalid) return;

    this.pending.set(true);
    this.error.set('');
    const credentials = this.credentials.getRawValue();
    this.credentials.controls.password.reset();
    this.api.login(credentials)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: (profile) => this.openWorkspace(profile),
        error: (failure: HttpErrorResponse) => this.error.set(
          failure.status === 401 ? 'Connexion refusée.' : 'Le service de connexion est indisponible.',
        ),
      });
  }

  protected logout(): void {
    this.pending.set(true);
    this.error.set('');
    this.api.logout()
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.pending.set(false)))
      .subscribe({
        next: () => { void this.router.navigateByUrl('/connexion', { replaceUrl: true }); },
        error: (failure: HttpErrorResponse) => {
          if (failure.status === 401) {
            void this.router.navigateByUrl('/connexion', { replaceUrl: true });
          } else {
            this.error.set('La déconnexion a échoué.');
          }
        },
      });
  }

  private openWorkspace(profile: AccountProfile): void {
    const destination = profile.role === 'CANDIDATE' ? '/examen' : profile.role === 'EXPERT' ? '/questions' : '/dashboard';
    void this.router.navigateByUrl(destination, { replaceUrl: true });
  }
}
