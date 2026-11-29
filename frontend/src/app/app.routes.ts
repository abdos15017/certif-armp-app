import { Routes } from '@angular/router';
import { menuRoles, reportMenus, workspaceGuard } from './features/workspace/workspace-access';

const reporting = () => import('./features/reporting/reporting-page').then((feature) => feature.ReportingPage);

export const routes: Routes = [
  { path: '', loadComponent: () => import('./features/home/home').then((feature) => feature.Home) },
  { path: 'examen', loadComponent: () => import('./features/candidate/candidate').then(m => m.Candidate) },
  { path: 'connexion', loadComponent: () => import('./features/auth/login').then((feature) => feature.Login) },
  { path: 'mon-compte', canActivate: [workspaceGuard], data: { profile: true }, loadComponent: () => import('./features/auth/login').then((feature) => feature.Login) },
  { path: 'reporting', redirectTo: 'indicateurs', pathMatch: 'full' },
  {
    path: '',
    loadComponent: () => import('./features/workspace/workspace').then((feature) => feature.Workspace),
    canActivateChild: [workspaceGuard],
    children: [
      { path: 'acces-refuse', loadComponent: () => import('./features/workspace/workspace').then((feature) => feature.WorkspaceDenied) },
      { path: 'dashboard', data: { roles: menuRoles('dashboard') }, runGuardsAndResolvers: 'paramsOrQueryParamsChange', loadComponent: () => import('./features/dashboard/dashboard').then((feature) => feature.Dashboard) },
      ...reportMenus.map((menu) => ({
        path: menu.path, data: { roles: menu.roles, reportView: menu.view, title: menu.label }, loadComponent: reporting,
      })),
      { path: 'utilisateurs', data: { roles: menuRoles('utilisateurs') }, loadComponent: () => import('./features/accounts/create-account').then((feature) => feature.CreateAccount) },
      { path: 'utilisateurs/ajouter', data: { roles: menuRoles('utilisateurs'), mode: 'create' }, loadComponent: () => import('./features/accounts/create-account').then((feature) => feature.CreateAccount) },
      { path: 'utilisateurs/:id/modifier', data: { roles: menuRoles('utilisateurs'), mode: 'edit' }, loadComponent: () => import('./features/accounts/create-account').then((feature) => feature.CreateAccount) },
      { path: 'modeles', data: { roles: menuRoles('modeles') }, loadComponent: () => import('./features/exam-templates/exam-templates').then((feature) => feature.ExamTemplates) },
      { path: 'sessions', data: { roles: menuRoles('sessions') }, loadComponent: () => import('./features/sessions/sessions').then((feature) => feature.Sessions) },
      { path: 'questions', data: { roles: menuRoles('questions') }, loadComponent: () => import('./features/question-bank/question-bank').then((feature) => feature.QuestionBank) },
      { path: 'questions-a-approuver', data: { roles: menuRoles('questions-a-approuver'), approvals: true }, loadComponent: () => import('./features/question-bank/question-bank').then((feature) => feature.QuestionBank) },
      { path: 'signature', data: { roles: ['ADMIN'] }, loadComponent: () => import('./features/candidate/signatory').then(m => m.Signatory) },
      { path: 'categories', data: { roles: menuRoles('categories'), categories: true }, loadComponent: () => import('./features/question-bank/question-bank').then((feature) => feature.QuestionBank) },
    ],
  },
];
