import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  imports: [RouterLink],
  template: `
    <main class="armp-entry">
      <h1>ARMP Certification</h1>
      <section class="armp-entry-card" aria-label="Accès à la plateforme">
        <div class="armp-entry-mark">
          <img src="armp-logo.webp" alt="ARMP" width="75" height="75" />
        </div>
        <p>Plateforme de certification</p>
        <a routerLink="/connexion" class="armp-button">Connexion</a>
      </section>
    </main>
  `,
})
export class Home {}
