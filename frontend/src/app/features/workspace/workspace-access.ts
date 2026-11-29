import { inject, Injectable, signal } from '@angular/core';
import { CanActivateChildFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { AccountProfile, AuthApi } from '../auth/auth-api';

export type Role = AccountProfile['role'];
export const staff = ['ADMIN', 'MANAGER'] as const;
export const reportMenus = [
  { path: 'indicateurs', label: 'Indicateurs d’examen', roles: staff, view: 'exams' },
  { path: 'resultats', label: 'Résultats individuels', roles: staff, view: 'results' },
  { path: 'statistiques-banque', label: 'Statistiques de la banque', roles: ['ADMIN'], view: 'bank' },
  { path: 'activite', label: 'Approbations et activité', roles: staff, view: 'workflow' },
  { path: 'audit', label: 'Journal d’audit', roles: ['ADMIN'], view: 'audit' },
] as const;

export const workspaceMenus: ReadonlyArray<{path: string; label: string; roles: readonly Role[]}> = [
  { path: 'dashboard', label: 'Dashboard', roles: staff },
  { path: 'utilisateurs', label: 'Gestion des comptes', roles: staff },
  { path: 'modeles', label: 'Modèles d’examen', roles: ['ADMIN', 'MANAGER', 'EXPERT'] },
  { path: 'sessions', label: 'Sessions d’examen', roles: staff },
  { path: 'questions', label: 'Banque de questions', roles: ['ADMIN', 'EXPERT'] },
  { path: 'categories', label: 'Catégories', roles: ['EXPERT'] },
  { path: 'questions-a-approuver', label: 'Questions à approuver', roles: ['MANAGER'] },
  { path: 'signature', label: 'Président et signature', roles: ['ADMIN'] },
  ...reportMenus,
];

export function menuRoles(path: string): readonly Role[] {
  return workspaceMenus.find((menu) => menu.path === path)!.roles;
}

@Injectable({ providedIn: 'root' })
export class WorkspaceAccess {
  readonly profile = signal<AccountProfile | null>(null);
}

export const workspaceGuard: CanActivateChildFn = (route) => {
  const auth = inject(AuthApi);
  const access = inject(WorkspaceAccess);
  const router = inject(Router);
  return auth.me().pipe(
    map((profile) => {
      access.profile.set(profile);
      const roles = route.data['roles'] as readonly Role[] | undefined;
      if (roles && !roles.includes(profile.role)) return router.createUrlTree(['/acces-refuse']);
      if (route.routeConfig?.path === 'dashboard') {
        const oldView = reportMenus.find((menu) => menu.view === route.queryParamMap.get('vue'));
        if (oldView) return router.createUrlTree(['/' + oldView.path]);
      }
      return true;
    }),
    catchError(() => {
      access.profile.set(null);
      return of(router.createUrlTree(['/connexion']));
    }),
  );
};
