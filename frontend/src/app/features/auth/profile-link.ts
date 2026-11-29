import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-profile-link',
  imports: [RouterLink],
  template: `
    <a routerLink="/mon-compte">
      <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="8" r="3.5"/><path d="M5 21v-2a7 7 0 0 1 14 0v2"/></svg>
      Mon compte
    </a>
  `,
  styles: `
    a { display: inline-flex; align-items: center; gap: .45rem; color: inherit; font-weight: 600; }
    svg { width: 1.2rem; height: 1.2rem; fill: none; stroke: currentColor; stroke-width: 1.8; }
  `,
})
export class ProfileLink {}
