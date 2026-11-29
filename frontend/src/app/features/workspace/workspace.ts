import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AdminNotifications } from './admin-notifications';
import { ProfileLink } from '../auth/profile-link';
import { WorkspaceAccess, workspaceMenus } from './workspace-access';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet, ProfileLink, AdminNotifications],
  host: { '(keydown.escape)': 'drawer.set(false)' },
  template: `
    <header>
      <div><button class="menu-toggle" type="button" aria-controls="workspace-menu"
        [attr.aria-expanded]="drawer()" (click)="drawer.set(!drawer())">Menu</button>
        <img src="armp-logo.webp" alt="ARMP" width="44" height="44" /> Plateforme de certification</div>
      @if (access.profile()?.role === 'ADMIN') {<app-admin-notifications />}
      <app-profile-link (click)="drawer.set(false)" />
    </header>
    <div class="split">
      @if (drawer()) {
        <button type="button" class="backdrop" aria-label="Fermer le menu" (click)="drawer.set(false)"></button>
      }
      <nav id="workspace-menu" aria-label="Menu principal" [class.open]="drawer()">
        @for (menu of menus(); track menu.path) {
          <a [routerLink]="['/', menu.path]" routerLinkActive="selected" ariaCurrentWhenActive="page"
            (click)="drawer.set(false)">{{ menu.label }}</a>
        }
      </nav>
      <main id="workspace-content"><router-outlet /></main>
    </div>
  `,
  styleUrl: './workspace.css',
})
export class Workspace {
  protected readonly access = inject(WorkspaceAccess);
  protected readonly drawer = signal(false);
  protected readonly menus = computed(() => {
    const profile = this.access.profile();
    return profile ? workspaceMenus.filter((menu) => menu.roles.includes(profile.role)) : [];
  });
}

@Component({
  template: '<section><h1>Accès refusé</h1><p>Votre rôle ne permet pas d’ouvrir cet écran.</p></section>',
  styles: 'section { padding: clamp(1rem, 3vw, 2rem); }',
})
export class WorkspaceDenied {}
