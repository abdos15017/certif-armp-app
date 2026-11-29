# Modèle de données MySQL — conception de référence

**Rappel :** ce document est une conception. Codex doit créer de vraies migrations Flyway, puis les vérifier sur MySQL via Testcontainers. Les noms de tables et champs peuvent évoluer sans compromettre les invariants approuvés.

En P1.1, V2 stocke le NNI du candidat dans `users.nni VARCHAR(10)`. La colonne virtuelle et unique `users.username` fournit l’identifiant de connexion. La table de profil candidat reste une conception de référence. Voir [ADR 005](ADR-005-identite-stockage.md).

En P2.1, V5 place la catégorie, le niveau et les quatre options FR/AR sur chaque version. Voir [ADR 007](ADR-007-stockage-banque.md).

## Tables et relations

- `users(id UUID BINARY(16), role, username UNIQUE, password_hash, first_name, last_name, phone VARCHAR(8) NULL, language, status, failed_attempts, locked_at, created_at, updated_at)` ; constraint logique/BD pour **un seul `ADMIN`**. Normaliser `username` et éviter colis entre NNI candidat et utilisateurs internes.
- `candidates(user_id PK/FK users, nni VARCHAR(10) UNIQUE NOT NULL, birth_date NULL, birthplace NULL)` ; NNI n'est **pas** un entier. Index unique et validation regex en Java ; MySQL CHECK si support garanti.
- `categories(id, code UNIQUE, status)` + `category_translations(category_id, language FR/AR, name, description)` ; une traduction par langue.
- `questions(id, external_code UNIQUE, level, category_id, created_by, archived_at)` ; `question_versions(id, question_id, version_no, prompt_fr, prompt_ar, correct_code, status, approved_by, approved_at, regulatory_reference, created_at)`, unique `(question_id,version_no)`.
- `question_options(id, question_version_id, code A/B/C/D, text_fr, text_ar)`, unique `(question_version_id,code)` ; exactement 4 options et code correct parmi ces 4. Ne pas mettre `is_correct` dans le DTO candidat.
- `exam_templates(id, code UNIQUE, created_by, current_version_id)` ; `exam_template_versions(id, template_id, version, level, question_count, duration_seconds, threshold_percent DECIMAL(5,2), state, approved_by, approved_at)`. Snapshot après validation.
- `exam_sessions(id, template_version_id, scheduled_at, actual_started_at, deadline_at, status, cancellation_reason, cancelled_by, cancelled_at, created_by, created_at)`. `session_questions(session_id, question_version_id, draw_order)`, unique `(session_id,question_version_id)`.
- `enrollments(id, session_id, candidate_id, status, late_admitted_by, late_admitted_at, absence_recorded_at)`, unique `(session_id,candidate_id)` ; chevauchements validés côté service et sous transaction.
- `attempts(id, enrollment_id UNIQUE, language, started_at, submitted_at, status, correct_count, question_count, score_percent DECIMAL(7,4), passed, cancellation_reason)`. Pratique : une tentative par enrollment ; une nouvelle session/enrollment après annulation/réactivation.
- `attempt_questions(attempt_id, question_version_id, display_position, answer_option_permutation JSON)` ; unique `(attempt_id,question_version_id)`, `(attempt_id,display_position)` ; **ne jamais** reconstituer la permutation à la volée.
- `answers(id, attempt_id, question_version_id, selected_code, answer_revision, updated_at)` ; unique `(attempt_id,question_version_id)` ; contrôle optimiste pour sauvegardes concurrentes.
- `certificates(id, attempt_id UNIQUE, number VARCHAR UNIQUE, certificate_status, current_version_id, issued_at, revoked_at)` ; `certificate_versions(id, certificate_id, version_no, pdf_storage_key, checksum_sha256, rendition_status CURRENT/SUPERSEDED, generated_at, reason)` ; unique `(certificate_id,version_no)`.
- `certificate_requests(id, certificate_id, request_type REVOKE/REINSTATE, status, reason, requested_by, approved_by, decision_reason, timestamps)`. Un Manager ne s'auto-approuve pas.
- `certificate_sequences(year PK, next_sequence)` ; transaction avec verrou ligne ; séquence test OVH isolée.
- `imports(id, filename, file_hash, created_by, status, counts)` + `import_row_errors(import_id, row_number, error_code, field, description)` ; pas de persistance durable d'un Excel réel dans un répertoire exposé.
- `audit_events(id, actor_id nullable, action, target_type, target_id, occurred_at UTC, success, reason, request_id, details_json_masked)` ; append-only, ADMIN seul pour consultation ; intégrité du journal et sauvegardes.

## Contraintes et protection

1. Toutes FK explicites, moteur InnoDB, `utf8mb4` FR/AR ; `timestamp` stocké en UTC.
2. Tests d'unicité NNI, certificat, questions session, options, versions ; conserver `id` stable et séparer business ID de technique ID.
3. Versionnement immuable des contenus pédagogiques et des PDF ; utiliser transactions et optimistic locking pour les autres agrégats.
4. Contrôle anti-race pour lancement, sauvegarde/soumission, annulation, approbation, émission du numéro annuel et double import.
5. `SELECT FOR UPDATE` lors du tirage/activation/annulation si nécessaire ; pas de tirage fragile en multi-requêtes côté frontend.
6. Soft deletion uniquement pour objets sans historique critique ; pour données métier d'examen, archivage logique et conservation permanente.
7. Interdire la cascade `ON DELETE CASCADE` sur historique, question_version, réponse, certificat, audit.
8. `nni` et données identifiantes masqués dans les journaux techniques ; jamais de mot de passe / bonne réponse en logs.
9. Indexer `users(username)`, `candidates(nni)`, `enrollments(session_id,status)`, `attempts(status)`, `exam_sessions(status,scheduled_at)`, `certificates(number,status)`, `audit_events(occurred_at,actor_id)`.

## Diagramme

Voir `docs/diagrams/er.mmd` ; compléter par un diagramme JPA testé, sans confondre schéma cible et migrations effectivement appliquées.

## Révision du 14 novembre 2026 (prioritaire)

Voir A-92 à A-99 et ADR-014-evolutions-examens-novembre.md. Activation des modèles réservée Manager après approbation Admin. Sessions ouvertes par défaut ; durée personnelle portée par exam_attempts.expires_at, tirage figé par inscrit dans enrollment_questions ; sessions historiques inchangées. Clôture normale Manager sans tentative active. Notifications internes Admin seules. Codes automatiques, seuil par défaut 50 %, imports dédoublonnés au sein d’un niveau. Résultats/export Excel en français avec identité ; PDF individuel Admin seul. Séquences annuelles limitées à 10000 sans renuméroter l’existant.

Recette : valider durée individuelle complète et reprise, expiration sans clôture de session ouverte, ancien mode commun, approbation/activation RBAC, refus de fermeture pendant examen, export PDF Admin et refus Manager/Expert, notification de réactivation, dédoublonnage intra/inter-niveaux et plafond annuel sans perte de résultat.
