# Plan d'exécution progressif pour Codex

## Règle de livraison

Ne jamais déclarer « terminé » sans code réel, migrations MySQL, tests exécutés et documentation correspondante. Toute demande de changement métier non arbitrée est inscrite en ADR avant mise en œuvre. Ne pas créer de comptes ni questions réels dans le dépôt.

| Phase | Modules | Definition of Done |
|---|---|---|
| P0 | Versions (ADR), mono-repo, Angular strict + Spring Boot + Flyway, Docker Compose dev, CI lint/test, OpenAPI initiale | `compose up --build` local, API healthcheck, migration Flyway reproductible, tests de démarrage |
| P1 | Identity, RBAC, 4 rôles, unique Admin, NNI/téléphone, lock/unlock, session auth | Contrôle backend complet, 5 tentatives, deux appareils, NNI unique, password reset/reactivation |
| P2 | Questions/catégories bilingues, version immuable, approbation Manager, import Excel partiel | 4 choix, 1 correcte, 2 langues, 195/200 import ; Expert sans résultat |
| P3 | Modèles Manager→ADMIN, catégories proportionnelles, tirage figé à la programmation, annulation modèle | Stock insuffisant bloquant, A-26/A-27, tirages renouvelés par session, modèle modifié cancelle RUNNING |
| P4 | Session collective, retardataire, examen, réponse persistante, langue verrouillée, permutation | FR/AR équité, délais serveur, perte réseau, changement appareil, absence, annulation |
| P5 | Scoring, score/statut, PDF signé, versions, QR local, révocation/reinstatement | 60/80 admis, 59/80 non, TEST watermark, version remplacée, API verification minimale |
| P6 | Dashboard et exports Excel/PDF, audit append-only ADMIN seul | Tests RBAC, filtrage, absence de fuite des réponses correctes |
| P7 | OVHcloud HTTPS (questions réelles, faux acteurs), sauvegardes, procédure transfert Ubuntu, recette complète | E2E, backup/restore documentés, paquet de mise en prod avec PV et risques tracés |

## À exécuter à chaque phase

- Test statique et formatage ; tests unitaires ; intégration MySQL via Testcontainers ; E2E ciblés ; docs et OpenAPI cohérentes.
- Vérifier version des dépendances et sécurité des bibliothèques (sans inventer un audit non effectué).
- Bilan `réalisé / testé / restant / risques / migration ajoutée` et instructions d'exécution.
- Ne pas introduire de `TODO` muet pour une fonction métier considérée livrée.

## Premières tâches Codex

1. Écrire `docs/ADR-001-versions.md` justifiant Java LTS/Spring Boot, Angular/TS/Node, MySQL et images Docker retenues **avec sources de compatibilité à jour**.
2. Écrire `docs/ADR-002-sessions-auth.md` et `docs/ADR-003-draw-algorithm.md` après lecture du registre.
3. Initialiser repo et `compose.yaml` dev, Makefile/scripts, qualité et CI.
4. Présenter l'architecture des modules et le plan de migration Flyway avant codage métier.
5. Commencer P1 puis poursuivre selon gates.
