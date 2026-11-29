package mr.armp.certification.questionbank;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class QuestionImports {
    private final JdbcTemplate jdbc;
    private final QuestionBank bank;
    private final ObjectMapper json;
    private final AuditLog audit;

    QuestionImports(JdbcTemplate jdbc, QuestionBank bank, ObjectMapper json, AuditLog audit) {
        this.jdbc = jdbc;
        this.bank = bank;
        this.json = json;
        this.audit = audit;
    }

    @Transactional
    public ImportResult preview(String expert, QuestionWorkbook.Parsed file) {
        jdbc.update("""
                INSERT INTO question_import_batches (id, expert_id, file_digest)
                VALUES (UUID_TO_BIN(UUID()), UUID_TO_BIN(?), ?)
                ON DUPLICATE KEY UPDATE file_digest = file_digest
                """, expert, file.digest());
        String id = jdbc.queryForObject("""
                SELECT BIN_TO_UUID(id) FROM question_import_batches WHERE expert_id = UUID_TO_BIN(?) AND file_digest = ?
                """, String.class, expert, file.digest());
        return evaluate(expert, id, file, false);
    }

    @Transactional
    public ImportResult commit(String expert, String id, QuestionWorkbook.Parsed file) {
        jdbc.queryForObject("SELECT id FROM question_import_gate WHERE id = 1 FOR UPDATE", Integer.class);
        Batch batch = batch(expert, id, true);
        if (!batch.digest().equals(file.digest())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le fichier diffère de la prévisualisation");
        }
        if (batch.report() != null) return deserialize(batch.report());

        ImportResult report = evaluate(expert, id, file, true);
        jdbc.update("UPDATE question_import_batches SET report = ? WHERE id = UUID_TO_BIN(?)", serialize(report), id);
        audit.append(expert, AuditLog.Action.QUESTION_IMPORT_COMMITTED, id, null);
        return report;
    }

    ImportResult report(String expert, String id) {
        String report = batch(expert, id, false).report();
        if (report == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return deserialize(report);
    }

    private Batch batch(String expert, String id, boolean lock) {
        return jdbc.query("""
                SELECT file_digest, report FROM question_import_batches
                WHERE id = UUID_TO_BIN(?) AND expert_id = UUID_TO_BIN(?)
                """ + (lock ? " FOR UPDATE" : ""), (row, index) -> new Batch(row.getString(1), row.getString(2)),
                id, expert).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private ImportResult evaluate(String expert, String id, QuestionWorkbook.Parsed file, boolean commit) {
        var decisions = new ArrayList<Line>();
        var codes = new HashSet<String>();
        var prompts = new HashSet<List<String>>();
        int accepted = 0;
        int rejected = 0;
        for (var row : file.rows()) {
            var values = row.values();
            String issue = row.error() == null ? validate(values) : row.error();
            if (issue != null) {
                decisions.add(new Line(row.line(), "REJECTED", issue));
                rejected++;
                continue;
            }

            var category = jdbc.query("""
                    SELECT BIN_TO_UUID(id) FROM question_categories WHERE code = ? AND archived_at IS NULL
                    """ + (commit ? " FOR UPDATE" : ""), (result, index) -> result.getString(1), values.get(1));
            if (category.isEmpty()) {
                decisions.add(new Line(row.line(), "REJECTED", "CATEGORY_NOT_ACTIVE"));
                rejected++;
                continue;
            }

            String code = values.getFirst();
            String codeKey = code.toLowerCase(Locale.ROOT);
            var promptPair = List.of(values.get(3), values.get(4), values.get(2));
            if ((!code.isBlank() && codes.contains(codeKey)) || prompts.contains(promptPair) || existing(code, promptPair, commit)) {
                decisions.add(new Line(row.line(), "IGNORED", "DUPLICATE"));
                continue;
            }
            if (!code.isBlank()) codes.add(codeKey);
            prompts.add(promptPair);
            if (commit) {
                var options = new ArrayList<QuestionBank.Option>(4);
                for (int column = 5; column < 13; column += 2) {
                    options.add(new QuestionBank.Option(values.get(column), values.get(column + 1)));
                }
                bank.createQuestion(expert, jdbc.queryForList("SELECT id FROM questions WHERE external_code=?",code).isEmpty() ? code : null, new QuestionBank.Content(UUID.fromString(category.getFirst()),
                        values.get(2), values.get(3), values.get(4), options, values.get(13),
                        values.get(14).isEmpty() ? null : values.get(14)));
            }
            decisions.add(new Line(row.line(), commit ? "CREATED" : "VALID", null));
            accepted++;
        }
        return new ImportResult(id, commit ? "COMMITTED" : "PREVIEW", accepted, decisions.size() - accepted - rejected,
                rejected, decisions);
    }

    private boolean existing(String code, List<String> prompts, boolean lock) {
        return !jdbc.queryForList("""
                SELECT id FROM question_versions
                WHERE CAST(prompt_fr AS BINARY) = CAST(? AS BINARY) AND CAST(prompt_ar AS BINARY) = CAST(? AS BINARY) AND level = ?
                LIMIT 1
                """, prompts.get(0), prompts.get(1), prompts.get(2)).isEmpty();
    }

    private static String validate(List<String> values) {
        if (values.subList(1, 14).stream().anyMatch(String::isBlank)) return "MISSING_FIELD";
        if (values.get(0).length() > 100 || values.get(1).length() > 100 || values.get(14).length() > 500
                || values.subList(3, 13).stream().anyMatch(value -> value.length() > 16000)) return "FIELD_TOO_LONG";
        if (!List.of("BEGINNER", "INTERMEDIATE", "ADVANCED").contains(values.get(2))) return "INVALID_LEVEL";
        if (!values.get(13).matches("[A-D]")) return "INVALID_CORRECT_OPTION";
        return null;
    }

    private String serialize(ImportResult result) {
        try {
            return json.writeValueAsString(result);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Impossible d’enregistrer le rapport d’import", exception);
        }
    }

    private ImportResult deserialize(String report) {
        try {
            return json.readValue(report, ImportResult.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Impossible de lire le rapport d’import", exception);
        }
    }

    record ImportResult(String id, String phase, int accepted, int ignored, int rejected, List<Line> lines) {}
    record Line(int line, String status, String reason) {}
    private record Batch(String digest, String report) {}
}
