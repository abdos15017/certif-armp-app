package mr.armp.certification.audit;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuditLog {
    static final String CORRELATION = "armpRequestId";
    private static final String EVENT_COLUMNS = """
            SELECT id, occurred_at, BIN_TO_UUID(actor_id), action, target_type, BIN_TO_UUID(target_id),
                detail_code, BIN_TO_UUID(request_id), (SELECT CONCAT(first_name,' ',last_name) FROM users WHERE users.id=audit_events.actor_id)
            FROM audit_events
            """;
    private static final RowMapper<Event> EVENT_ROW = (row, index) -> new Event(row.getLong(1),
            row.getObject(2, LocalDateTime.class).toInstant(ZoneOffset.UTC), row.getString(3),
            row.getString(4), row.getString(5), row.getString(6), row.getString(7), row.getString(8), row.getString(9));

    private final JdbcTemplate jdbc;

    public AuditLog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String actor, Action action, String target, Detail detail) {
        String request = MDC.get(CORRELATION);
        jdbc.update("""
                INSERT INTO audit_events (actor_id, action, target_type, target_id, detail_code, request_id)
                VALUES (UUID_TO_BIN(?), ?, ?, UUID_TO_BIN(?), ?, UUID_TO_BIN(?))
                """, actor, action.name(), action.target, target, detail == null ? null : detail.name(),
                request == null ? UUID.randomUUID().toString() : request);
    }

    List<Event> read(Action action, Long before, int limit) {
        if (limit < 1 || limit > 100 || (before != null && before < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        String name = action == null ? null : action.name();
        return jdbc.query(EVENT_COLUMNS + """
                WHERE (? IS NULL OR id < ?) AND (? IS NULL OR action = ?)
                ORDER BY id DESC LIMIT ?
                """, EVENT_ROW, before, before, name, name, limit);
    }

    List<Event> readPage(List<Long> ids) {
        if (ids.isEmpty() || ids.size() > 50 || ids.stream().anyMatch(id -> id == null || id < 1)
                || ids.stream().distinct().count() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var rows = new NamedParameterJdbcTemplate(jdbc).query(
                EVENT_COLUMNS + "WHERE id IN (:ids) ORDER BY id DESC", java.util.Map.of("ids", ids), EVENT_ROW);
        if (rows.size() != ids.size()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return rows;
    }

    public enum Action {
        ACCOUNT_REACTIVATION_REQUESTED("ACCOUNT"),
        ACCOUNT_REACTIVATION_REJECTED("ACCOUNT"),
        SESSION_ENROLLED("SESSION"),
        ATTEMPT_NETWORK_CANCELLED("ATTEMPT"),
        SIGNATORY_UPDATED("SIGNATORY"),
        ACCOUNT_CREATED("ACCOUNT"),
        ACCOUNT_PROFILE_UPDATED("ACCOUNT"),
        ACCOUNT_DISABLED("ACCOUNT"),
        ACCOUNT_UNLOCKED("ACCOUNT"),
        ACCOUNT_PASSWORD_RESET("ACCOUNT"),
        ACCOUNT_REACTIVATED("ACCOUNT"),
        LOGIN_SUCCEEDED("ACCOUNT"),
        LOGIN_FAILED("ACCOUNT"),
        LOGOUT("ACCOUNT"),
        CATEGORY_CREATED("CATEGORY"),
        CATEGORY_ARCHIVED("CATEGORY"),
        QUESTION_CREATED("QUESTION_VERSION"),
        QUESTION_REVISED("QUESTION_VERSION"),
        QUESTION_SUBMITTED("QUESTION_VERSION"),
        QUESTION_APPROVED("QUESTION_VERSION"),
        QUESTION_REJECTED("QUESTION_VERSION"),
        QUESTION_IMPORT_COMMITTED("QUESTION_IMPORT"),
        MODEL_CREATED("MODEL_VERSION"),
        MODEL_SUBMITTED("MODEL_VERSION"),
        MODEL_APPROVED("MODEL_VERSION"),
        MODEL_REJECTED("MODEL_VERSION"),
        MODEL_ACTIVATED("MODEL_VERSION"),
        SESSION_SCHEDULED("SESSION"),
        SESSION_APPROVED("SESSION"),
        SESSION_STARTED("SESSION"),
        SESSION_CANCELLED("SESSION"),
        SESSION_COMPLETED("SESSION"),
        ATTEMPT_FINALIZED("ATTEMPT"),
        MODEL_REVISED("MODEL_VERSION"),
        TEST_CERTIFICATE_ISSUED("ATTEMPT"),
        TEST_CERTIFICATE_CORRECTED("ATTEMPT"),
        CERTIFICATE_REQUESTED("CERTIFICATE_REQUEST"),
        CERTIFICATE_REQUEST_APPROVED("CERTIFICATE_REQUEST"),
        CERTIFICATE_REQUEST_REJECTED("CERTIFICATE_REQUEST");

        private final String target;

        Action(String target) {
            this.target = target;
        }
    }

    public enum Detail {
        EARLY_START, LATE_START, ON_TIME, COLLECTIVE_INCIDENT, MODEL_REVISED, DEADLINE, REVOKE, REINSTATE,
        INVALID_CREDENTIALS, ACCOUNT_LOCKED, ACCOUNT_UNAVAILABLE, SUBMITTED
    }

    record Event(long id, Instant occurredAt, String actorId, String action, String targetType, String targetId,
                 String detailCode, String requestId, String actorName) {}
}
