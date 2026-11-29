# ADR-023 — Pagination et traitement en lot des questions

Décision du 9 novembre 2026, demandée par le propriétaire du projet.

L’Expert soumet les brouillons et le Manager approuve les versions en attente depuis sa file dédiée. L’Admin conserve la consultation. Les habilitations et transitions métier restent inchangées.

La sélection porte sur les versions éligibles de la page ou tous les résultats filtrés, avec confirmation du nombre avant traitement. Elle persiste lors du changement de page et est effacée à la recherche. Les anciennes versions connues ne sont pas sélectionnables.

Le client traite séquentiellement les endpoints REST individuels existants. Chaque transition conserve sa transaction, ses contrôles RBAC et son audit. Le lot n’est pas atomique. Les succès restent acquis et les échecs sont détaillés, puis la liste est rechargée. Aucun nouvel endpoint, aucune migration ni modification du contrat OpenAPI ne sont nécessaires.

La pagination utilise des listes calculées réactives dépendant explicitement de la page, de sa taille et des résultats filtrés. Tailles disponibles 5, 10, 25, 50 et 100.

Validation prévue avant actualisation locale — compilation Angular, tests de pagination et de sélection sur plusieurs pages, soumission Expert, approbation Manager, échec partiel et consultation Admin.
