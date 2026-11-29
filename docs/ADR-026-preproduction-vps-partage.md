# ADR-026 — Préproduction sur le VPS EST QCM

Date : 29 novembre 2026. Déploiement autorisé par le propriétaire.

## Décision

ARMP utilise armp.est-qcm.site et un projet Compose indépendant dans /opt/armp. Le Caddy existant reste seul exposé sur 80/443. Seul le frontend ARMP rejoint son réseau ; MySQL et Java ne publient aucun port hôte. Accès testeurs protégé par authentification HTTP au niveau Caddy, puis authentification applicative et RBAC.

VPS : 2 vCPU, 4 Go RAM, 40 Go disque ; 2,3 Gio disponibles et 24 Go libres constatés avant installation. Plafonds ARMP : MySQL 768 Mio, Java 768 Mio, Nginx 96 Mio. Images compilées localement. La mesure au repos ne garantit pas la capacité en charge ; cinq candidats simultanés restent à recetter avec de vraies questions importées par le propriétaire.

Base initiale vide avec un seul Admin de test créé par bootstrap. Aucun compte local, contenu pédagogique, certificat ou signature n'est transféré. Polices privées transférées séparément, hors Git. Les arbitrages confirmés du registre, dont A-104 pour la présentation du certificat, restent prioritaires sur les anciennes dispositions contradictoires.

## Exécution et retour arrière

Sauvegarder EST QCM et sa configuration avant de modifier Caddy. Valider Compose, démarrer ARMP, vérifier migrations et santé, valider Caddy avant activation HTTPS. Vérifier accès anonyme refusé, connexion Admin, cookie Secure et santé EST QCM. Sauvegardes ARMP quotidiennes privées, sept copies sur le VPS, avec premier test de restauration isolé. En cas d'échec du routage, restaurer le Caddyfile et son montage précédents ; ne jamais supprimer les volumes EST QCM.
