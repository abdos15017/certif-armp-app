# Remise à zéro de la base locale de préparation — 29 novembre 2026

Le propriétaire confirme explicitement la suppression des utilisateurs hors Admin, catégories, questions et versions, modèles, sessions, tentatives, réponses, résultats, certificats et leurs compteurs, signatures et historique des présidents, imports enregistrés, notifications et audit. L’unique compte Admin actuel et son mot de passe sont conservés. Exception ponctuelle d’exploitation aux règles de conservation A-10/A-63/A-107, sans modifier ces règles pour l’utilisation future.

Cible exclusive : base armp du conteneur armp-preview-local-mysql-1, projet armp-preview-local. Aucun serveur distant. Frontend et backend arrêtés avant la sauvegarde finale pour figer les écritures et invalider les sessions de connexion au redémarrage.

Sauvegarde finale privée : backups/pre-nettoyage-confirme-20261129/armp.sql avec empreinte SHA-256, permissions locales limitées, hors Git et hors répertoires web. Restauration exécutée dans un conteneur MySQL isolé sans port publié. Remise à zéro d’abord exécutée et contrôlée sur cette copie, puis appliquée sur la base locale après vérification du nom de projet et de l’arrêt du backend.

Les TRUNCATE de maintenance ont vidé les tables métier sans retirer leurs déclencheurs. Les références techniques du signataire courant sont remises à NULL. Suppression ciblée des comptes hors ADMIN. Les migrations Flyway (24), le verrou d’import et la ligne technique du signataire courant sont conservés. Vérification des 25 tables : seul l’Admin et ces trois ensembles techniques subsistent. Comparaison avant/après de toutes les colonnes du compte Admin : identiques ; noms des déclencheurs : identiques. Schéma et contraintes conservés. Aucun changement de code applicatif, OpenAPI ou migration nécessaire.

Les polices, logos, sources et fichiers d’import externes ne sont pas supprimés : la demande concerne la base. Le nom/signature du président devra être reconfiguré ; la banque de questions et les comptes métier devront être recréés avant utilisation.
