# Prompt de démarrage Codex — Refonte ARMP

Tu interviens comme architecte senior et développeur full-stack Angular / Spring Boot / MySQL.

**Mission :** construire intégralement *from scratch* la plateforme de certification des spécialistes de marchés publics ARMP, en respectant le fonctionnement historique et les 89 arbitrages métier A-01…A-89 ainsi que C-01…C-03.

Avant de coder, lis intégralement `AGENTS.md`, `docs/02-registre-arbitrages.md`, `docs/01-cahier-des-charges.md`, `docs/10-plan-implementation.md`, `docs/03-rbac-et-workflows.md`, `docs/04-modele-de-donnees.md`, `docs/05-contrat-api.md`, `docs/06-cas-recette.md`, `docs/07-deploiement-et-migration.md`, `docs/08-ux-charte.md`, `docs/09-securite-risques.md` et `docs/11-backup-restore.md`.

**Ne commence PAS par générer tous les écrans.** Réalise :

1. Un diagnostic des dépendances, une **ADR des versions compatibles** et un plan de 8 phases avec jalons et tests, sans prétendre que le code existe déjà.
2. La structure Git du frontend Angular et du backend Spring Boot, Docker Compose de développement, Flyway, conventions d'architecture, CI de base, OpenAPI initiale.
3. L'implémentation progressive des phases P1 à P7 en commençant par les comptes, le RBAC et les règles métier fondamentales. Exécute les tests à chaque étape et arrête-toi sur erreurs.
4. Une attention particulière à l'équité : sélection commune d'un examen à la programmation ; même ensemble de questions pour tous ; ordre et options aléatoires propres à chacun ; langue FR/AR verrouillée au départ ; score et délai calculés côté serveur.
5. Reproduction visuelle au plus près de la plateforme historique (logo, dégradé vert/jaune, menu, écrans d'examen), responsive, sans inventer de branding officiel.
6. Deux déploiements distincts : OVHcloud Internet **HTTPS**, banque de questions réelle mais **tous les intervenants fictifs**, et certificats test non valables ; puis production ARMP Ubuntu **LAN uniquement**, selon les risques explicitement acceptés dans le cahier.

**Livrable de ta première réponse :** résume les règles métier les plus critiques, précise les risques/écarts éventuels (ne les cache pas), détaille le plan d'implémentation et propose les commandes pour exécuter la phase P0. Ensuite, effectue uniquement la phase P0 dans ce même dépôt, avec fichiers réels, tests et bilan des résultats. Ne crée aucun contenu réel de banque de questions, aucun secret de production ni compte nominatif réel.

La règle d'autorité est : arbitrages validés > cahier des charges final > sources historiques > hypothèses techniques. Préviens explicitement en cas de contradiction non résolue.
