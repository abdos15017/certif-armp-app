# RBAC, flux métier et transitions — ARMP

## Principes

Permissions côté backend avec Spring Security + contrôles objet/entité ; ne jamais confondre visibilité d'un bouton et droit serveur. `ADMIN` unique et `MANAGER` restent indépendants. L'Expert ne lit pas les résultats individuels. Le journal d'audit est accessible au seul `ADMIN`. Matrice de référence : chapitre 3 du cahier.

## Matrice des permissions par endpoint

| Endpoint/Action | ADMIN | MANAGER | EXPERT | CANDIDATE |
|---|---|---|---|---|
| `users/managers` CRUD, unlock, reactivate | R/W | — | — | — |
| `users/experts` CRUD, unlock | — | R/W | — | — |
| `users/candidates` CRUD, reactivate, reset, unlock | — | R/W | — | soi : GET `/me` |
| Banque de questions | Consultation | — | Gestion | — |
| File des questions soumises | — | Lecture et décision | — | — |
| `questions/{id}/approve` | — | Oui | — | — |
| `templates` créer/éditer | lecture/approuver | Oui | — | — |
| `templates/{id}/approve` | Oui | — | — | — |
| `sessions` planifier, inscrire, démarrer, annuler | lecture | Oui | — | lecture propre session seulement |
| `attempts/me/answers` / submit | — | — | — | Oui si candidat autorisé/session RUNNING |
| `results/{id}/details` | Oui | Oui | — | — |
| `results/me` | — | — | — | score et statut propre tentative seulement |
| `certificates/{id}/reprint` / correct | — | Oui | — | — |
| `certificate-requests` créer | approuver | créer | — | — |
| `audit-events` | Oui | — | — | — |

## Cycle comptes

`ACTIVE -> LOCKED` à cinq mots de passe erronés ; unlock par responsable A-64. `ACTIVE -> DISABLED_AFTER_EXAM` après passage, tandis que `RESULT_VIEW_TOKEN` limité persiste brièvement ; `DISABLED_AFTER_EXAM -> ACTIVE` sur action Manager, avec nouveau mot de passe obligatoire. Pour `ADMIN` unique, récupération exclusivement selon procédure prestataire ; pas de second compte caché. Session du candidat invalide la connexion précédente si une nouvelle réussit.

## Cycle questions

`DRAFT -> PENDING_MANAGER_APPROVAL -> APPROVED` ; `PENDING_MANAGER_APPROVAL -> REJECTED -> DRAFT` ; `APPROVED -> ARCHIVED` sans suppression physique. Modifier `APPROVED` crée `question_version N+1` en `DRAFT`, préserve l'ancienne et requiert approbation. Les sessions déjà programmées conservent exactement les IDs de versions figées ; toute règle ultérieure d'invalidation de banque en cas d'erreur grave doit être approuvée formellement.

## Cycle modèles

`DRAFT -> SUBMITTED -> APPROVED/ACTIVE` par ADMIN, ou `REJECTED`. Si le MANAGER modifie un modèle ACTIF : `ACTIVE -> INACTIVE_PENDING_APPROVAL` immédiatement, `SCHEDULED -> CANCELLED`, `RUNNING -> CANCELLED`, tentatives `CANCELLED`, sans consommation, réponses et audit conservés. Après approbation, programmation de nouvelles sessions, nouveau tirage.

## Cycle sessions

`SCHEDULED` : date et candidats définis, sélection commune figée à la création ; `RUNNING` : Manager déclenche et fixe `actual_started_at`, `expires_at` ; `COMPLETED` : toutes tentatives clôturées/absences enregistrées ; `CANCELLED` : incident ou modification, traces conservées ; reprogrammation = nouvelle session et nouveau tirage. À RUNNING, admission tardive par Manager possible si serveur.now < expires_at, sinon refus. Pas de double lancement.

## Cycle tentative

`IN_PROGRESS -> SUBMITTED -> GRADED` en soumission anticipée ; `IN_PROGRESS -> EXPIRED -> GRADED` par tâche d'expiration ; `IN_PROGRESS -> CANCELLED` par session annulée, non consommée. Verrouillage idempotent : la première clôture transactionnelle valide gagne, aucune double note/certificat. La fin anticipée n'interdit pas à un autre candidat de continuer tant que la session est RUNNING.

## Cycle certificat

Numéro distinct à chaque nouvelle réussite ; `VALID -> REVOKED` sur approbation ADMIN demandée par MANAGER ; `REVOKED -> VALID` selon même workflow. Correction : `certificate_version[1].SUPERSEDED`, `certificate_version[2].CURRENT`, numéro identique ; QR affiche statut du numéro + métadonnées courantes exclusivement. Cas de certificat émis pendant une session ultérieurement annulée : état d'exception à signaler lors des recettes, cf. `09-securite-risques.md`.

## Invariants testables

1. Jamais deux ADMIN.
2. Jamais deux Candidats avec le même NNI.
3. Jamais deux tentatives actives pour un même candidat.
4. Même set de questions pour tous les candidats d'une session, quel que soit FR/AR.
5. Aucun `correct_option` dans les DTO candidat.
6. Toute version `APPROVED` immuable.
7. Modèle modifié = annulation des sessions RUNNING et SCHEDULED liées.
8. Toutes les réponses *confirmées serveur* survivent à reconnexion.
9. Une tentative annulée n'est pas comptée comme consommée ni comme réussite.
10. Aucun certificat de test n'est reconnu en production.

## Révision du 14 novembre 2026 (prioritaire)

Voir A-92 à A-99 et ADR-014-evolutions-examens-novembre.md. Activation des modèles réservée Manager après approbation Admin. Sessions ouvertes par défaut ; durée personnelle portée par exam_attempts.expires_at, tirage figé par inscrit dans enrollment_questions ; sessions historiques inchangées. Clôture normale Manager sans tentative active. Notifications internes Admin seules. Codes automatiques, seuil par défaut 50 %, imports dédoublonnés au sein d’un niveau. Résultats/export Excel en français avec identité ; PDF individuel Admin seul. Séquences annuelles limitées à 10000 sans renuméroter l’existant.

Recette : valider durée individuelle complète et reprise, expiration sans clôture de session ouverte, ancien mode commun, approbation/activation RBAC, refus de fermeture pendant examen, export PDF Admin et refus Manager/Expert, notification de réactivation, dédoublonnage intra/inter-niveaux et plafond annuel sans perte de résultat.

## Révision prioritaire du 15 novembre 2026

A-100 à A-103 et ADR-016 remplacent les règles contradictoires : Manager active le modèle approuvé et sa session ouverte est créée automatiquement ; Admin seul la déclenche. Manager ajoute des candidats actifs avant ou pendant la session. Une inscription existante ne duplique ni candidat ni tirage ; une tentative terminée/annulée nécessite un nouveau passage dans une autre session.

Après examen, Manager demande la réactivation avec nouveau mot de passe ; Admin approuve/refuse dans les notifications. Aucun accès candidat avant approbation. Coupure réseau : seule la tentative est annulée, non consommée, réponses conservées ; aucune interruption des autres candidats. Signal de présence léger toutes les cinq secondes, annulation serveur après trente secondes sans signal.

## Révision prioritaire A-104/A-105 — 15 novembre 2026

Voir ADR-017. Admin approuve la session ; Manager seul la démarre. La création automatique à l’activation du modèle reste inchangée. Certificat : identité complète figée (NNI, date/lieu de naissance), Mr. devant président et titulaire ; QR et mentions version/UTC/TEST retirés sur demande explicite. Les documents déjà archivés ne sont pas réécrits ; réédition versionnée via le parcours existant.
