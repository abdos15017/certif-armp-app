# Exploitation : sauvegardes MySQL, documents et restauration

**Décisions opposables :** A-67/A-69 = sauvegarde automatique quotidienne et sept dernières copies uniquement ; A-68 = sur le même serveur Ubuntu ; A-78 = inclure BDD, certificats PDF, signatures, documents, configuration ; A-79 = non chiffrées, seulement administrateurs systèmes ; A-81 = restauration testée lors d'incident ou de migration.

## Spécification de la tâche quotidienne

1. Exécution planifiée une fois par jour hors sessions actives si possible, sous compte de service système distinct et contrôlé.
2. Dump MySQL cohérent : approche transactionnelle `mysqldump --single-transaction` pour InnoDB ou méthode physique documentée ; version de l'outil compatible, secrets via fichier protégé **non affichés sur ligne de commande et non committés**.
3. Inclure volumes sécurisés : PDFs, registre de certificats, signatures et logos officiels, configuration restaurable (`compose.yaml` versionné, exemples env + secrets sauvegardés sous contrôle administrateur, sans fuite dans Git).
4. Produire un lot horodaté atomique et checksum SHA-256 ; tester que tous composants sont présents ; marquer lot `SUCCESS` seulement si complet et cohérent.
5. Appliquer rotation après succès : **sept derniers lots quotidiens réussis** ; supprimer les plus anciens et journaliser la rotation. Une sauvegarde échouée ne doit pas entraîner la suppression du dernier lot bon.
6. Droits POSIX `0700` sur répertoire de sauvegarde, `0600` sur fichiers ; aucune exposition Nginx/API/public ; accès serveur réservé aux administrateurs systèmes.
7. Journaliser date, durée, statut, taille, checksum, échec et espace disque ; alerter localement si tâche échoue ou espace insuffisant. Ne jamais afficher questions, données personnelles ni mots de passe dans logs.

## Procédure de restauration (exécution réservée personnel autorisé)

1. Geler les sessions, consigner l'incident et informer le responsable ARMP ; préserver traces.
2. Vérifier date/empreinte du dernier lot sain ; ne pas restaurer une sauvegarde endommagée ou inconnue.
3. Déployer même version de schéma/image compatible et recréer les volumes ; restaurer MySQL, documents, signatures et configuration.
4. Exécuter vérifications : FK, nombres questions, versions, sessions, certificats et empreintes ; test de login, examen fictif, émission et QR.
5. Contrôler unicité du seul compte ADMIN et permissions ; traiter les sessions rompues selon règles A-30, A-41, A-84 si nécessaire.
6. Consigner l'opération et la fenêtre de perte éventuelle (RPO <= 24h seulement sous hypothèse de sauvegarde quotidienne réussie ; aucune garantie sans test périodique), date de reprise et PV.

## Alerte de risque

Une copie sur le **même** serveur, même séparée dans un dossier, peut disparaître avec le serveur. Le choix ARMP est maintenu, mais il est déconseillé pour des données métiers permanentes. L'absence de test périodique de restauration est également une exposition explicitement choisie et documentée.


Les tables certificate_signatories et certificate_signatory_current contiennent les signatures PNG privées et leur version courante. Elles sont incluses dans la sauvegarde MySQL, avec la référence signatory_id des certificats. Ne pas exporter ces tables vers Git.
