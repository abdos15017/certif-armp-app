# ADR 001 — Socle P0

Angular 21.2.26 et CLI 21.2.29, TypeScript 5.9.3, RxJS 7.8.2 et Node 22.22.3 satisfont la [matrice Angular](https://angular.dev/reference/versions). Spring Boot 3.5.16 gère les versions Flyway, Connector/J et Testcontainers. Java 21 LTS et Maven 3.9.11 satisfont les [prérequis Spring Boot](https://docs.spring.io/spring-boot/3.5/system-requirements.html). MySQL 8.4.13 appartient à la [branche LTS](https://dev.mysql.com/doc/relnotes/mysql/8.4/en/). Flyway utilise son module MySQL dédié. Nginx 1.30.0 sert Angular et relaie l’API sur la même origine.

Les tags d’images sont explicites. La fixation des digests et la revue des correctifs sont des critères de livraison de P7. Compose encapsule les outils de build. Le poste fournit Java 8, aucun Node actif et aucun Maven sur le PATH.

npm 11.6.4 génère et installe le verrou npm. La résolution avec npm 10.9.8 échoue dans Arborist.

Les versions Angular et CLI retenues correspondent aux correctifs de la branche LTS 21. Le contrôle npm du verrou final relève 16 alertes modérées en incluant l’outillage de développement et zéro alerte avec `npm audit --omit=dev`. Réévaluer l’outillage avant la recette. [Versions LTS Angular](https://angular.dev/reference/releases) · [Avis de sécurité Angular](https://github.com/angular/angular/security/advisories)

Le test d’intégration valide V1 et son rejeu sur MySQL 8.4.13. Le module Flyway géré par Spring Boot émet un avertissement de compatibilité (MySQL 8.4 au-delà de sa dernière version testée). Maintenir le contrôle sur MySQL réel pour chaque migration et revoir la version du module avant la recette.

En développement, Nginx écoute sur la boucle locale, port 18080 par défaut (8080 était occupé sur le poste). Le point de santé Actuator est monté sur `/api/v1/health` pour le smoke test local et affiche seulement l’état global. En P7, l’accès au diagnostic devra être protégé conformément au §13.2 du cahier.
