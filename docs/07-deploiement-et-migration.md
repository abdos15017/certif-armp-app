# Déploiement OVHcloud → Ubuntu local ARMP

## 1. Architecture commune

- Services Docker Compose : `nginx` (frontend Angular compilé, reverse proxy `/api`), `api` (Spring Boot), `mysql` (InnoDB), volumes persistants et tâche de sauvegarde planifiée. Les conteneurs API/DB restent dans un réseau Compose interne ; **ne jamais** exposer directement le port 3306.
- Migrations DB : Flyway exécute les versions SQL de façon contrôlée ; backups avant migrations ; healthchecks API/DB ; redémarrage `unless-stopped` ; limites mémoire/CPU à définir selon capacité du serveur.
- Secrets dans variables d'environnement injectées depuis des fichiers protégés hors Git/gestionnaire de secrets ; exemples `.env.example` seulement, sans valeur réelle.
- Journalisation structurée côté API ; application horloge UTC, serveur NTP synchronisé ; revue des permissions sur volumes MySQL, PDF, signature et backups.

## 2. Préproduction OVHcloud (Internet HTTPS)

Prérequis de passage. Les fonctionnalités sont vérifiées progressivement sur Compose local avec des données fictives. La recette locale cumulée doit être validée avant le premier déploiement OVHcloud.

1. Créer instance OVHcloud Linux supportée, mises à jour de sécurité, SSH par clé, accès d'administration restreint, firewall 22 depuis postes habilités et 443 selon politique de recette. Fermer 3306 et le port Java au réseau public.
2. DNS et certificat HTTPS valide via autorité fiable ; Nginx redirige HTTP/80 vers HTTPS/443 ; cookies `Secure`/`HttpOnly`/`SameSite` appropriés ; en-têtes de sécurité.
3. Démarrer MySQL + API + Nginx via Compose OVH ; créer un seul compte ADMIN **fictif** et des Managers/Experts/Candidats fictifs, NNI fictifs au format exact.
4. Importer la banque de questions **réelle** FR/AR par processus habilité, avec contrôle de confidentialité et journal d'opérations ; aucun mot de passe de production, fichier de signature réel ni autre identité réelle.
5. Marquer tous certificats « TEST — NON VALABLE », avec numéro de test distinct et page de vérification réservée aux testeurs ; aucun certificat de test ne doit sortir en tant que titre officiel.
6. Tests de charge/recette avec surveillance des volumes, de la qualité des traductions et de la confidentialité des options correctes ; journal de recette sans contenus de questions réelles si non nécessaire.

## 3. Production Ubuntu ARMP (LAN HTTP : risque accepté)

1. Installer Ubuntu supporté + Docker Engine/Compose selon politique ARMP ; utilisateurs `sudo` limités, OS mis à jour et pare-feu actif ; serveur non exposé sur Internet.
2. Réseau local : Nginx bind sur IP LAN définie ; pare-feu et VLAN/ACL limitent clients ; IP de MySQL et Java non publiées ; HTTP explicitement demandé malgré interception possible, à documenter/faire accepter.
3. Installer volumes et configuration propres à la production ; mot de passe MySQL, secret de session et signature **nouveaux** ; bootstrap unique ADMIN officiel via procédure administrée.
4. Reprendre **seulement** les vraies questions et catégories approuvées ; aucun utilisateur, NNI, résultat, tentative, certificat ou audit de test n'est importé de l'OVHcloud.
5. Fournir signature numérisée officielle et logo institutionnel haute définition autorisés ; désactiver filigrane TEST uniquement sur l'environnement local validé.
6. Activer sauvegarde auto quotidienne (base+PDF+signature+documents+configuration), sept dernières copies uniquement, serveur local et droits système stricts.
7. Tester la validation NNI/téléphone, login, approbation, modèle, session, candidat FR/AR, PDF, QR intranet, audit et sauvegarde ; signer PV de mise en production.

## 4. Déploiement exemple et maintenance

Depuis le 29 novembre 2026, la recette OVH partagée avec EST QCM utilise `deploy/compose.ovh.yaml` et la procédure `deploy/ovh/README.md`. Voir ADR-026 et le journal d'exécution pour les contrôles effectués. Les exemples historiques ci-dessous restent distincts de cette configuration exécutée.

Les fichiers `deploy/compose.reference.yml`, `deploy/env/*.example`, `deploy/nginx/*.example` sont **des exemples non opérationnels seuls** : Codex doit fournir les Dockerfiles, dépendances, scripts de gestion des secrets, migration, healthchecks et configuration HTTPS adéquate. Ne pas exécuter en production avant test.

Mises à jour hors session ; en urgence de sécurité, le responsable consigne l'impact et la procédure d'annulation (A-80). Documenter rollback : image antérieure, migration DB réversible lorsque raisonnable, sauvegarde juste avant bascule, tests smoke et contrôle des anciens certificats.

## 5. Limites et actions nécessitant validation institutionnelle

- Consentement/autorisation pour la banque de questions réelle hébergée sur OVHcloud, chiffrement de transport, limitation stricte des exports et protection des backups.
- HTTP production sur LAN : risque de capture de mot de passe/cookie ; segmentation réseau nécessaire mais ne rend pas HTTP chiffré.
- Sauvegardes uniquement sur serveur, sans chiffrement et testées seulement lors d'incident/migration : risque de perte irrécupérable. Réserver un espace distinct sur le même serveur ne résout pas le risque physique.
- Tester la continuité d'émission/invalidité des certificats si annulation en cours de session après soumission anticipée, sans affaiblir le workflow de révocation approuvé.
