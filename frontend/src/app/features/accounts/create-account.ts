import { NgTemplateOutlet } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { AuthApi } from '../auth/auth-api';
import { readPages } from '../read-pages';

const ROLES = {
  MANAGER: 'Manager',
  EXPERT: 'Expert',
  CANDIDATE: 'Candidat',
};
type Role = keyof typeof ROLES;
type Action = 'disable' | 'unlock' | 'reset-password' | 'reactivate';
interface Demographics { birthDate: string | null; birthPlace: string | null; gender: string | null }
interface Account {
  id: string;
  username: string;
  firstName: string;
  lastName: string;
  phone: string | null;
  role: Role;
  status: 'ACTIVE' | 'LOCKED' | 'DISABLED' | 'DISABLED_AFTER_EXAM';
  nni: string | null;
  demographics: Demographics;
}

@Component({
  imports: [NgTemplateOutlet, ReactiveFormsModule, RouterLink],
  templateUrl: './create-account.html',
  styleUrls: ['../management.css', './accounts.css'],
})
export class CreateAccount {
  private readonly api = inject(AuthApi);
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  protected readonly mode = this.route.snapshot.data['mode'] ?? 'list';
  protected readonly roleLabels = ROLES;
  protected readonly roles = signal<Role[]>([]);
  protected readonly checking = signal(true);
  protected readonly saving = signal(false);
  protected readonly message = signal('');
  protected readonly error = signal('');
  protected readonly accounts = signal<Account[]>([]);
  protected readonly listing = signal(false);
  protected readonly page = signal(0);
  protected readonly query = signal('');
  protected readonly roleFilter = signal('');
  protected readonly pageSize = signal(10);
  protected readonly filtered = computed(() => this.accounts().filter((account) =>
    (!this.roleFilter() || account.role === this.roleFilter()) &&
    `${account.username} ${account.firstName} ${account.lastName}`.toLowerCase().includes(this.query().trim().toLowerCase())));
  protected readonly visible = computed(() => this.filtered().slice(
    this.page() * this.pageSize(), (this.page() + 1) * this.pageSize()));
  protected readonly selected = signal<Account | null>(null);
  protected readonly operation = signal<Action | null>(null);
  protected readonly showPassword = signal(false);
  protected readonly passwordGenerated = signal(false);
  protected readonly today = new Date().toISOString().slice(0, 10);
  private readonly statusLabels: Record<Account['status'], string> = {
    ACTIVE: 'Actif', LOCKED: 'Verrouillé', DISABLED: 'Désactivé', DISABLED_AFTER_EXAM: 'Désactivé après examen',
  };
  protected readonly actionLabels: Record<Action, string> = {
    disable: 'Désactiver', unlock: 'Déverrouiller',
    'reset-password': 'Réinitialiser le mot de passe', reactivate: 'Réactiver',
  };
  protected readonly edit = inject(FormBuilder).nonNullable.group({
    firstName: '', lastName: '', phone: '', password: '', birthDate: '', birthPlace: '', gender: '',
  });
  protected readonly form = inject(FormBuilder).nonNullable.group({
    role: 'MANAGER' as Role, firstName: '', lastName: '', username: '', phone: '', password: '',
    birthDate: '', birthPlace: '', gender: '', nni: '',
  });

  constructor() {
    this.api.me().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.checking.set(false))).subscribe({
      next: ({ role }) => {
        const roles: Role[] = role === 'ADMIN' ? ['MANAGER'] : role === 'MANAGER' ? ['EXPERT', 'CANDIDATE'] : [];
        this.roles.set(roles);
        if (roles.length) {
          this.form.controls.role.setValue(roles[0], { emitEvent: false });
          if (this.mode === 'list') this.load();
          if (this.mode === 'edit') {
            const id = this.route.snapshot.paramMap.get('id')!;
            this.listing.set(true);
            this.http.get<Account>(`/api/v1/users/${encodeURIComponent(id)}`)
              .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.listing.set(false)))
              .subscribe({
                next: (account) => {
                  this.select(account);
                  if (this.route.snapshot.queryParamMap.get('etat') === 'modifier') this.toggleStatus(account);
                },
                error: (failure) => this.handleError(failure),
              });
          }
        }
      },
      error: (failure: HttpErrorResponse) => {
        if (failure.status !== 401) this.error.set('Impossible de vérifier la session.');
      },
    });
  }

  protected load(): void {
    if (!this.roles().length || this.listing()) return;
    this.listing.set(true);
    forkJoin(this.roles().map((role) => readPages((page) =>
      this.http.get<Account[]>('/api/v1/users', { params: { role, page } }))))
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.listing.set(false)))
      .subscribe({
        next: (accounts) => {
          this.accounts.set(accounts.flat().sort((a, b) => a.username.localeCompare(b.username, 'fr')));
          this.page.set(0);
        },
        error: (failure: HttpErrorResponse) => this.handleError(failure),
      });
  }

  protected select(account: Account): void {
    this.selected.set(account);
    this.operation.set(null);
    this.message.set('');
    this.error.set('');
    this.edit.reset({
      firstName: account.firstName, lastName: account.lastName, phone: account.phone ?? '',
      birthDate: account.demographics?.birthDate ?? '', birthPlace: account.demographics?.birthPlace ?? '',
      gender: account.demographics?.gender ?? '',
    });
  }

  protected begin(action: Action): void {
    this.showPassword.set(false);
    this.edit.controls.password.reset();
    this.error.set('');
    this.operation.set(action);
  }

  protected beginCancel(): void {
    this.edit.controls.password.reset();
    this.operation.set(null);
    this.error.set('');
  }

  protected needsPassword(action: Action): boolean {
    return action === 'reactivate' || action === 'reset-password';
  }

  protected togglePasswordGenerator(): void {
    if (this.passwordGenerated()) {
      this.passwordGenerated.set(false);
      this.showPassword.set(false);
      this.form.controls.password.reset();
      return;
    }
    const bytes = crypto.getRandomValues(new Uint8Array(18));
    this.form.controls.password.setValue(Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join(''));
    this.passwordGenerated.set(true);
    this.showPassword.set(true);
  }

  protected canToggle(account: Account): boolean {
    return account.status === 'ACTIVE' || ((account.role === 'CANDIDATE' || account.role === 'MANAGER')
      && (account.status === 'DISABLED' || account.status === 'DISABLED_AFTER_EXAM'));
  }

  protected statusLabel(account: Account): string {
    return this.statusLabels[account.status];
  }

  protected toggleStatus(account: Account): void {
    if (!this.canToggle(account) || this.saving()) return;
    if (this.mode === 'list') {
      void this.router.navigate(['/utilisateurs', account.id, 'modifier'], { queryParams: { etat: 'modifier' } });
    } else {
      this.begin(account.status === 'ACTIVE' ? 'disable' : 'reactivate');
    }
  }

  protected update(account: Account): void {
    const { firstName, lastName, phone, birthDate, birthPlace, gender } = this.edit.getRawValue();
    if (!firstName.trim() || !lastName.trim() || (phone.trim() && !/^[2347][0-9]{7}$/.test(phone.trim()))) {
      this.error.set('Vérifiez le nom, le prénom et le téléphone.');
      return;
    }
    this.mutate('PATCH', this.accountUrl(account), {
      firstName: firstName.trim(), lastName: lastName.trim(), phone: phone.trim() || null,
      demographics: { birthDate: birthDate || null, birthPlace: birthPlace.trim() || null, gender: gender || null },
    });
  }

  protected confirm(account: Account, action: Action): void {
    const password = this.edit.controls.password.value;
    if (this.needsPassword(action) && !this.validPassword(password)) {
      this.error.set('Saisissez un nouveau mot de passe d’au moins 12 caractères et d’au plus 72 octets.');
      return;
    }
    this.edit.controls.password.reset();
    this.mutate('POST', `${this.accountUrl(account)}/${action}`, this.needsPassword(action) ? { password } : null);
  }

  private mutate(method: 'POST' | 'PATCH', url: string, body: object | null): void {
    if (this.saving()) return;
    this.message.set('');
    this.error.set('');
    this.saving.set(true);
    this.api.writeWithCsrf<Account>(method, url, body)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.saving.set(false)))
      .subscribe({
        next: (account) => {
          if (method === 'PATCH') {
            void this.router.navigate(['/utilisateurs']);
            return;
          }
          this.select(account);
          this.message.set(url.endsWith('/reactivate')&&account.role==='CANDIDATE'&&account.status!=='ACTIVE'?'Demande envoyée à l’Admin. Le compte reste désactivé jusqu’à son approbation.':'Compte mis à jour.');
        },
        error: (failure: HttpErrorResponse) => this.handleError(failure),
      });
  }

  private accountUrl(account: Account): string {
    return `/api/v1/users/${encodeURIComponent(account.id)}`;
  }

  private validPassword(password: string): boolean {
    return [...password].length >= 12 && new TextEncoder().encode(password).length <= 72;
  }

  private handleError(failure: HttpErrorResponse): void {
    if (failure.status === 401 || failure.status === 403) {
      this.roles.set([]);
      this.accounts.set([]);
      this.selected.set(null);
      this.error.set('Reconnectez-vous avec un compte habilité.');
    } else {
      this.error.set(failure.status === 409 ? 'Le compte a changé d’état. Actualisez la liste.'
        : failure.status === 400 ? 'Vérifiez les informations. Le nouveau mot de passe doit être différent.'
        : 'Impossible de terminer l’opération.');
    }
  }

  protected save(): void {
    const { role, username, firstName, lastName, phone, password, birthDate, birthPlace, gender, nni } = this.form.getRawValue();
    if (this.saving() || !this.roles().includes(role)) return;
    this.message.set('');
    this.error.set('');
    const id = username.trim();
    if (!firstName.trim() || !lastName.trim() || !id || /^[0-9]{10}$/.test(id) !== (role === 'CANDIDATE')) {
      this.error.set(role === 'CANDIDATE' ? 'Renseignez le prénom, le nom et un NNI de dix chiffres.'
        : 'Renseignez le prénom, le nom et un identifiant différent d’un NNI de dix chiffres.');
      return;
    }
    if (phone.trim() && !/^[2347][0-9]{7}$/.test(phone.trim())) {
      this.error.set('Le téléphone doit compter huit chiffres et commencer par 2, 3, 4 ou 7.');
      return;
    }
    if (!this.validPassword(password)) {
      this.error.set('Le mot de passe doit compter au moins 12 caractères et au plus 72 octets.');
      return;
    }
    if (role !== 'MANAGER' && (!birthDate || birthDate >= '2007-01-01' || !birthPlace.trim() || !gender
        || (role === 'EXPERT' && !/^[0-9]{10}$/.test(nni.trim())))) {
      this.error.set('Renseignez le NNI, le genre, le lieu et une date de naissance antérieure à 2007.');
      return;
    }
    this.saving.set(true);
    this.form.controls.password.reset();
    this.showPassword.set(false);
    this.passwordGenerated.set(false);
    this.api.postWithCsrf('/api/v1/users', {
      role, username: id, firstName: firstName.trim(), lastName: lastName.trim(), phone: phone.trim() || null, password,
      demographics: { birthDate: birthDate || null, birthPlace: birthPlace.trim() || null, gender: gender || null },
      nni: role === 'EXPERT' ? nni.trim() : null,
    }).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.saving.set(false))).subscribe({
      next: () => {
        void this.router.navigate(['/utilisateurs']);
      },
      error: (failure: HttpErrorResponse) => {
        if (failure.status === 401 || failure.status === 403) this.roles.set([]);
        this.error.set(failure.status === 409 ? 'Cet identifiant est déjà attribué.'
          : failure.status === 401 || failure.status === 403 ? 'Reconnectez-vous avec un compte habilité.'
          : failure.status === 400 ? 'Vérifiez les informations saisies.' : 'La création du compte a échoué.');
      },
    });
  }
}
