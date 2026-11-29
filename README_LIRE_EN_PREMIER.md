# ARMP — Pack complet de spécifications pour Codex

> Ce document décrit le pack de conception initial. L'application est désormais développée : consulter `README.md` et les dernières décisions de `docs/02-registre-arbitrages.md`. Les fichiers Office/PDF et documents historiques mentionnés ci-dessous restent locaux et ne sont pas distribués sur GitHub.

**Objet :** reconstruire la plateforme de certification ARMP en Angular + Spring Boot + MySQL, en gardant la charte historique et toutes les décisions A-01 à A-89 / C-01 à C-03.

**À faire en premier :** placer le contenu de ce ZIP à la racine d'un NOUVEAU dépôt Git. Commencer Codex en lui demandant de lire `AGENTS.md`, `PROMPT_CODEX_DEMARRAGE.md`, `docs/02-registre-arbitrages.md` puis `docs/01-cahier-des-charges.md`.

## Table des fichiers

| Fichier | Usage |
|---|---|
| `CAHIER_DES_CHARGES_ARMP_FINAL.docx` / `.pdf` | Cahier des charges définitif, avec registre complet en annexe |
| `docs/01-cahier-des-charges.md` | Spécification principale lisible par Codex |
| `docs/02-registre-arbitrages.md` / `.json` | Les 89 arbitrages approuvés et les clarifications finales, autorité métier |
| `AGENTS.md` | Règles obligatoires pour Codex |
| `PROMPT_CODEX_DEMARRAGE.md` | Commande à copier dans Codex |
| `docs/03-rbac-et-workflows.md` | Matrice de droits et transitions d'état |
| `docs/04-modele-de-donnees.md` | DDL conceptuel, contraintes et index |
| `docs/05-contrat-api.md` et `api/openapi.yaml` | Contrat HTTP initial à compléter dans le code |
| `docs/06-cas-recette.md`, `tests/acceptance.feature` | Critères d'acceptation et scénarios de régression |
| `docs/07-deploiement-et-migration.md` | OVHcloud HTTPS → serveur ARMP Ubuntu LAN |
| `docs/08-ux-charte.md` | Références des captures historiques / design tokens |
| `docs/09-securite-risques.md` | Politique des secrets, questions réelles et risques acceptés |
| `docs/10-plan-implementation.md` | Découpage par phases et jalons testables |
| `docs/11-backup-restore.md` | Sauvegarde automatique quotidienne et rotation sept copies |
| `docs/diagrams/*` | Diagrammes Mermaid sources |
| Modèle Excel téléchargeable depuis l'application | Structure d'import bilingue ; le classeur local prérempli est exclu de Git |
| `branding/*` | Références visuelles extraites des sources, non assets officiels HD |
| `reference/historique/*` | Guide Word et présentation PowerPoint historiques, pour reproduire tous les écrans |
| `deploy/*` | Exemples de configuration, **non déploiement final opérationnel** |

## Deux environnements non interchangeables

**Tests OVHcloud :** accessible Internet **HTTPS** ; vraie banque de questions bilingue, faux comptes ADMIN/MANAGER/EXPERT/CANDIDATE et faux NNI ; tous certificats portent `TEST — NON VALABLE`. La banque de questions réelles ne doit pas être distribuée dans Git, dans le pack ni exposée aux candidats.

**Production ARMP :** serveur **Ubuntu local**, Docker Compose, accès uniquement **LAN**. Décision explicite HTTP sans chiffrement sur LAN ; son risque doit être connu et accepté. Sauvegardes complètes quotidiennes, sept dernières conservées sur le **même serveur**, non chiffrées avec droits système restreints, selon choix ARMP.

## Important

- Le code de l'application est fourni dans `backend/` et `frontend/` ; les instructions courantes sont dans `README.md`.
- Aucune banque de questions ni aucun classeur Excel prérempli n'est distribué dans Git. Les données métier sont importées séparément.
- Le certificat nominatif fourni en pièce jointe n'est volontairement **pas** recopié dans le pack pour éviter de redistribuer ses données personnelles et sa signature.
- Le logo fourni est une **référence de basse résolution** extraite des pièces jointes : obtenir l'actif officiel HD et la signature autorisée pour la production.
