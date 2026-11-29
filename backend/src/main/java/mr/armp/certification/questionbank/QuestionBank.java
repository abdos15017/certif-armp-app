package mr.armp.certification.questionbank;

import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class QuestionBank {
    private final JdbcTemplate jdbc;
    private final AuditLog audit;

    QuestionBank(JdbcTemplate jdbc, AuditLog audit) {
        this.jdbc = jdbc;
        this.audit = audit;
    }

    List<Category> categories(int page) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(c.id), c.code, c.name_fr, c.name_ar, c.archived_at IS NOT NULL,
                    c.description_fr, c.description_ar, c.created_at,
                    (SELECT COUNT(*) FROM question_versions v WHERE v.category_id = c.id
                        AND v.version_no = (SELECT MAX(x.version_no) FROM question_versions x WHERE x.question_id = v.question_id))
                FROM question_categories c ORDER BY c.code LIMIT 100 OFFSET ?
                """, (row, index) -> new Category(row.getString(1), row.getString(2),
                row.getString(3), row.getString(4), row.getBoolean(5), row.getString(6), row.getString(7),
                row.getObject(8, java.time.LocalDateTime.class), row.getLong(9)), offset(page));
    }

    @Transactional
    public Category createCategory(String actor, CategoryInput input) {
        String code = input.code() == null || input.code().isBlank() ? "CAT-" + UUID.randomUUID() : input.code();
        requireText(code, 100);
        requireText(input.nameFr(), 200);
        requireText(input.nameAr(), 200);
        if (input.descriptionFr() != null) requireText(input.descriptionFr(), 2000);
        if (input.descriptionAr() != null) requireText(input.descriptionAr(), 2000);
        String id = newId();
        var created = java.time.LocalDateTime.now(java.time.ZoneOffset.UTC);
        insertUnique("""
                INSERT INTO question_categories (id, code, name_fr, name_ar, description_fr, description_ar, created_at)
                VALUES (UUID_TO_BIN(?), ?, ?, ?, ?, ?, ?)
                """, id, code, input.nameFr(), input.nameAr(), input.descriptionFr(), input.descriptionAr(), created);
        audit.append(actor, AuditLog.Action.CATEGORY_CREATED, id, null);
        return new Category(id, code, input.nameFr(), input.nameAr(), false, input.descriptionFr(),
                input.descriptionAr(), created, 0);
    }

    @Transactional
    public void archiveCategory(String actor, String id) {
        if (jdbc.update("""
                UPDATE question_categories SET archived_at = UTC_TIMESTAMP(6)
                WHERE id = UUID_TO_BIN(?) AND archived_at IS NULL
                """, id) == 1) {
            audit.append(actor, AuditLog.Action.CATEGORY_ARCHIVED, id, null);
        } else if (jdbc.queryForList("SELECT id FROM question_categories WHERE id = UUID_TO_BIN(?)", id).isEmpty()) {
            throw failure(HttpStatus.NOT_FOUND);
        }
    }

    List<VersionSummary> versions(String status, int page) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(v.id), BIN_TO_UUID(v.question_id), q.external_code, v.version_no, v.status,
                    v.prompt_fr, v.level, c.name_fr
                FROM question_versions v JOIN questions q ON v.question_id = q.id
                JOIN question_categories c ON c.id = v.category_id
                WHERE (? IS NULL OR v.status = ?)
                ORDER BY q.external_code, v.version_no DESC LIMIT 100 OFFSET ?
                """, (row, index) -> new VersionSummary(row.getString(1), row.getString(2),
                row.getString(3), row.getInt(4), row.getString(5), row.getString(6), row.getString(7), row.getString(8)),
                status, status, offset(page));
    }

    Version readVersion(String id) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(v.question_id) AS question_id, v.version_no, v.status, q.external_code,
                    BIN_TO_UUID(v.category_id) AS category_id, v.level, v.prompt_fr, v.prompt_ar,
                    v.option_a_fr, v.option_a_ar, v.option_b_fr, v.option_b_ar,
                    v.option_c_fr, v.option_c_ar, v.option_d_fr, v.option_d_ar,
                    v.correct_code, v.regulatory_reference
                FROM question_versions v JOIN questions q ON v.question_id = q.id
                WHERE v.id = UUID_TO_BIN(?)
                """, (row, index) -> new Version(id, row.getString("question_id"), row.getString("external_code"),
                row.getInt("version_no"), row.getString("status"), new Content(
                UUID.fromString(row.getString("category_id")), row.getString("level"),
                row.getString("prompt_fr"), row.getString("prompt_ar"),
                List.of(new Option(row.getString("option_a_fr"), row.getString("option_a_ar")),
                        new Option(row.getString("option_b_fr"), row.getString("option_b_ar")),
                        new Option(row.getString("option_c_fr"), row.getString("option_c_ar")),
                        new Option(row.getString("option_d_fr"), row.getString("option_d_ar"))),
                row.getString("correct_code"), row.getString("regulatory_reference"))), id)
                .stream().findFirst().orElseThrow(() -> failure(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Version createQuestion(String actor, String externalCode, Content content) {
        if (externalCode == null || externalCode.isBlank()) externalCode = "Q-" + UUID.randomUUID();
        requireText(externalCode, 100);
        String questionId = newId();
        insertUnique("""
                INSERT INTO questions (id, external_code, created_by) VALUES (UUID_TO_BIN(?), ?, UUID_TO_BIN(?))
                """, questionId, externalCode, actor);
        var version = insertVersion(actor, questionId, 1, content);
        audit.append(actor, AuditLog.Action.QUESTION_CREATED, version.id(), null);
        return version;
    }

    @Transactional
    public Version revise(String actor, String questionId, Content content) {
        lockQuestion(questionId);
        var latest = latestVersion(questionId);
        if (latest.status().equals("PENDING_MANAGER_APPROVAL")) {
            throw failure(HttpStatus.CONFLICT);
        }
        var version = insertVersion(actor, questionId, latest.number() + 1, content);
        audit.append(actor, AuditLog.Action.QUESTION_REVISED, version.id(), null);
        return version;
    }

    @Transactional
    public Version changeState(String actor, String versionId, Decision decision) {
        var version = readVersion(versionId);
        lockQuestion(version.questionId());
        if (!latestVersion(version.questionId()).id().equals(versionId)) {
            throw failure(HttpStatus.CONFLICT);
        }
        int changed = switch (decision) {
            case SUBMIT -> jdbc.update("""
                    UPDATE question_versions v
                    JOIN question_categories c ON c.id = v.category_id AND c.archived_at IS NULL
                    SET v.status = 'PENDING_MANAGER_APPROVAL'
                    WHERE v.id = UUID_TO_BIN(?) AND v.status = 'DRAFT'
                    """, versionId);
            case APPROVE -> jdbc.update("""
                    UPDATE question_versions v
                    JOIN question_categories c ON c.id = v.category_id AND c.archived_at IS NULL
                    SET v.status = 'APPROVED', v.approved_by = UUID_TO_BIN(?), v.approved_at = UTC_TIMESTAMP(6)
                    WHERE v.id = UUID_TO_BIN(?) AND v.status = 'PENDING_MANAGER_APPROVAL'
                    """, actor, versionId);
            case REJECT -> jdbc.update("""
                    UPDATE question_versions SET status = 'REJECTED'
                    WHERE id = UUID_TO_BIN(?) AND status = 'PENDING_MANAGER_APPROVAL'
                    """, versionId);
        };
        if (changed != 1) {
            throw failure(HttpStatus.CONFLICT);
        }
        if (decision == Decision.APPROVE) {
            jdbc.update("""
                    UPDATE question_versions SET status = 'ARCHIVED'
                    WHERE question_id = UUID_TO_BIN(?) AND id <> UUID_TO_BIN(?) AND status = 'APPROVED'
                    """, version.questionId(), versionId);
        }
        audit.append(actor, decision.auditAction, versionId, null);
        return readVersion(versionId);
    }

    private Version insertVersion(String actor, String questionId, int number, Content content) {
        if (content == null || content.categoryId() == null || content.level() == null
                || !List.of("BEGINNER", "INTERMEDIATE", "ADVANCED").contains(content.level())
                || content.correctCode() == null || !content.correctCode().matches("[A-D]")
                || content.options() == null || content.options().size() != 4
                || (content.regulatoryReference() != null && content.regulatoryReference().length() > 500)) {
            throw failure(HttpStatus.BAD_REQUEST);
        }
        requireText(content.promptFr(), 16000);
        requireText(content.promptAr(), 16000);
        var options = new java.util.ArrayList<String>();
        for (Option option : content.options()) {
            if (option == null) throw failure(HttpStatus.BAD_REQUEST);
            requireText(option.fr(), 16000);
            requireText(option.ar(), 16000);
            options.add(option.fr());
            options.add(option.ar());
        }
        var category = jdbc.query("""
                SELECT archived_at IS NULL FROM question_categories WHERE id = UUID_TO_BIN(?) FOR UPDATE
                """, (row, index) -> row.getBoolean(1), content.categoryId().toString());
        if (category.isEmpty() || !category.getFirst()) {
            throw failure(HttpStatus.CONFLICT);
        }
        String id = newId();
        jdbc.update("""
                INSERT INTO question_versions (id, question_id, version_no, category_id, level, prompt_fr, prompt_ar,
                    option_a_fr, option_a_ar, option_b_fr, option_b_ar, option_c_fr, option_c_ar, option_d_fr,
                    option_d_ar, correct_code, regulatory_reference, created_by)
                VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, UUID_TO_BIN(?), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UUID_TO_BIN(?))
                """, id, questionId, number, content.categoryId().toString(), content.level(), content.promptFr(),
                content.promptAr(), options.get(0), options.get(1), options.get(2), options.get(3),
                options.get(4), options.get(5), options.get(6), options.get(7), content.correctCode(),
                content.regulatoryReference(), actor);
        return readVersion(id);
    }

    private void lockQuestion(String id) {
        if (jdbc.queryForList("SELECT id FROM questions WHERE id = UUID_TO_BIN(?) FOR UPDATE", id).isEmpty()) {
            throw failure(HttpStatus.NOT_FOUND);
        }
    }

    private VersionState latestVersion(String questionId) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(id), version_no, status FROM question_versions WHERE question_id = UUID_TO_BIN(?)
                ORDER BY version_no DESC LIMIT 1 FOR UPDATE
                """, (row, index) -> new VersionState(row.getString(1), row.getInt(2), row.getString(3)),
                questionId).getFirst();
    }

    private void insertUnique(String sql, Object... args) {
        try {
            jdbc.update(sql, args);
        } catch (DuplicateKeyException exception) {
            throw failure(HttpStatus.CONFLICT);
        }
    }

    private static void requireText(String text, int max) {
        if (text == null || text.isBlank() || text.length() > max) {
            throw failure(HttpStatus.BAD_REQUEST);
        }
    }

    private static long offset(int page) {
        if (page < 0) throw failure(HttpStatus.BAD_REQUEST);
        return 100L * page;
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private static ResponseStatusException failure(HttpStatus status) {
        return new ResponseStatusException(status);
    }

    enum Decision {
        SUBMIT(AuditLog.Action.QUESTION_SUBMITTED),
        APPROVE(AuditLog.Action.QUESTION_APPROVED),
        REJECT(AuditLog.Action.QUESTION_REJECTED);

        private final AuditLog.Action auditAction;

        Decision(AuditLog.Action auditAction) {
            this.auditAction = auditAction;
        }
    }
    record CategoryInput(String code, String nameFr, String nameAr, String descriptionFr, String descriptionAr) {}
    record Category(String id, String code, String nameFr, String nameAr, boolean archived,
                    String descriptionFr, String descriptionAr, java.time.LocalDateTime createdAt, long questionCount) {}
    record Option(String fr, String ar) {}
    record Content(UUID categoryId, String level, String promptFr, String promptAr, List<Option> options,
                   String correctCode, String regulatoryReference) {}
    record Version(String id, String questionId, String externalCode, int versionNo, String status, Content content) {}
    record VersionSummary(String id, String questionId, String externalCode, int versionNo, String status,
                          String promptFr, String level, String categoryName) {}
    private record VersionState(String id, int number, String status) {}
}
