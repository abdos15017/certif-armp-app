# ADR 007 — Stockage de la banque bilingue

V5 sépare l’identité stable de la question et ses versions. Le niveau et la catégorie figurent sur la version pour préserver l’historique. Chaque version stocke quatre paires de champs FR/AR, une paire pour chaque code A à D. Cette représentation impose la présence des quatre options dans MySQL. Le code correct reste une donnée interne.

Le schéma vérifie la présence de contenu dans les deux champs de langue. L’équivalence des traductions relève du contrôle humain. Les rôles Expert et Manager et les transitions d’approbation seront appliqués par le service dans le lot suivant. Le schéma conserve l’identité de l’approbateur et la date. Les déclencheurs protègent une version publiée contre la modification de son contenu et la suppression, y compris après archivage.

Compose local autorise la création de déclencheurs avec la journalisation binaire active via `log-bin-trust-function-creators`. Avant déploiement, provisionner les déclencheurs avec un compte de migration habilité et séparer les droits de migration des droits d’exécution. V5 ne contient aucune donnée et n’expose aucune route.
