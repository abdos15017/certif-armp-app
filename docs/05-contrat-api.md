# Contrat API REST — directives de réalisation

**Base :** `/api/v1` ; JSON UTF-8 ; dates ISO 8601, pagination, OpenAPI versionnée, codes d'erreur techniques stables. Le fichier `../api/openapi.yaml` est un **squelette de départ**, volontairement limité ; Codex doit compléter schemas, exemples, validation et descriptions synchronisés avec les implémentations.

## Conventions

La santé P0 est décrite dans [openapi-p0.yaml](../api/openapi-p0.yaml). Les opérations d’authentification P1.2 et de gestion des comptes P1.3 sont disponibles et décrites dans [openapi.yaml](../api/openapi.yaml). Les autres opérations métier restent des spécifications de réalisation.

- Cookies de session serveur HttpOnly ; CSRF si nécessaire ; sécurisation conditionnelle `Secure` en HTTPS OVH, absence de protection de transport en LAN HTTP explicitement signalée.
- Erreur : `application/problem+json` avec `status`, `code`, `detail`, `traceId`, sans fuite de SQL, mot de passe, bonne réponse, signature.
- Sauvegarde d’une réponse par `PUT /attempts/{attemptId}/answers/{questionVersionId}`. `selectedCode` est le code du choix affiché et `clientRevision` la dernière révision connue, zéro avant la première sauvegarde. Le serveur renvoie `savedAt` et `serverRevision`. Envoyer explicitement `selectedCode: null` pour effacer une réponse. La reprise passe par `GET /attempts/me/current`.
- Endpoints candidats ne rendent jamais de `correctCode` ni d'indicateur de justesse avant clôture.
- Les appels critiques `POST /sessions/{id}/start`, `POST /attempts/{id}/submit`, `POST /certificates/{id}/reissue` ont un mécanisme d'idempotence/contrôle d'état.
- Les `GET /certificates/verify` exposent seulement authenticité, nom, niveau, date, statut ; sur LAN/protection accès.

## Matrice d'API attendue

P3.1 expose le circuit des modèles et P3.2 la programmation des sessions. P4.1 expose le lancement, l’admission tardive, l’annulation motivée et les métadonnées de sa tentative dans `/sessions`. Les mutations exigent le jeton CSRF. Les routes de sauvegarde des réponses et de clôture restent à livrer.

P2.2 expose les catégories et le parcours de version via `/questions` et `/question-versions`. Les routes exactes et les rôles figurent dans OpenAPI. La matrice ci-dessous conserve également les opérations prévues pour les lots ultérieurs.

| Groupe | Routes et responsabilité |
|---|---|
| Auth | `POST /auth/login`, `POST /auth/logout`, `GET /auth/me` ; unlock strict rôles |
| Utilisateurs | `/users` CRUD borné ; `/users/{id}/reactivate` ; `/users/{id}/reset-password` |
| Questions | `/categories`, `/questions`, `/questions/{id}/versions`, `/questions/{id}/submit-approval`, `/questions/{id}/approve` |
| Import | `/question-imports/preview`, `/question-imports/{id}/commit`, `/question-imports/{id}/report` |
| Modèles | `/exam-templates`, `/exam-templates/{id}/submit`, `/exam-templates/{id}/approve`, `/exam-templates/{id}/edit` |
| Sessions | `/sessions`, `/sessions/{id}/enrollments`, `/sessions/{id}/start`, `/sessions/{id}/late-admissions`, `/sessions/{id}/cancel` |
| Tentatives | `/attempts/me/current`, `/attempts/{id}/answers/{qid}`, `/attempts/{id}/submit`, `/attempts/{id}/result` |
| Certificats | `/certificates/{id}/pdf`, `/certificates/{id}/reissue`, `/certificates/{id}/corrections`, `/certificates/{id}/requests`, `/certificates/verify` |
| Reporting | `/reports/dashboard`, `/reports/results`, `/reports/export` |
| Audit | `/audit-events` réservé ADMIN |

## Exemples d'erreurs métier

- `CANDIDATE_NNI_ALREADY_EXISTS` → 409 ; réutiliser compte existant.
- `QUESTION_NOT_APPROVED` → 422 ; exclusion du tirage.
- `EXAM_BANK_CAPACITY_INSUFFICIENT` → 409 ; bloquer programmation.
- `SESSION_ALREADY_STARTED` → 409, idempotence sur même request-id.
- `SESSION_EXPIRED` → 409 ; aucune écriture tardive.
- `LATE_ADMISSION_REQUIRED` → 403 ; autorisation Manager.
- `MODEL_REVALIDATION_REQUIRED` → 409 ; modèle devenu inactif.
- `CERTIFICATE_VERSION_SUPERSEDED` → information et lien courant, jamais validation d'une ancienne version.
- `ACCOUNT_LOCKED` → message générique externe, détail interne sans divulguer secret.

## Révision du 14 novembre 2026 (prioritaire)

Voir A-92 à A-99 et ADR-014-evolutions-examens-novembre.md. Activation des modèles réservée Manager après approbation Admin. Sessions ouvertes par défaut ; durée personnelle portée par exam_attempts.expires_at, tirage figé par inscrit dans enrollment_questions ; sessions historiques inchangées. Clôture normale Manager sans tentative active. Notifications internes Admin seules. Codes automatiques, seuil par défaut 50 %, imports dédoublonnés au sein d’un niveau. Résultats/export Excel en français avec identité ; PDF individuel Admin seul. Séquences annuelles limitées à 10000 sans renuméroter l’existant.

Recette : valider durée individuelle complète et reprise, expiration sans clôture de session ouverte, ancien mode commun, approbation/activation RBAC, refus de fermeture pendant examen, export PDF Admin et refus Manager/Expert, notification de réactivation, dédoublonnage intra/inter-niveaux et plafond annuel sans perte de résultat.
