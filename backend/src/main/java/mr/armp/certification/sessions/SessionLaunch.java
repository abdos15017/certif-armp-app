package mr.armp.certification.sessions;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SessionLaunch {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final SessionCancellation cancellations;
    private final AuditLog audit;

    SessionLaunch(JdbcTemplate jdbc, SessionCancellation cancellations, AuditLog audit) {
        this.jdbc = jdbc;
        this.cancellations = cancellations;
        this.audit = audit;
    }

    @Transactional
    public Timing start(String id, String manager) {
        State state = lockSession(id);
        if (state.status().equals("RUNNING")) return timing(state);
        requireState(state.status().equals("SCHEDULED"));
        var candidates = jdbc.queryForList("""
                SELECT BIN_TO_UUID(candidate_id) FROM session_enrollments WHERE session_id = UUID_TO_BIN(?)
                ORDER BY candidate_id FOR UPDATE
                """, String.class, id);
        for (String candidate : candidates) lockCandidate(candidate);
        if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT approved_at IS NOT NULL FROM exam_sessions WHERE id=UUID_TO_BIN(?)",Boolean.class,id)))throw failure(HttpStatus.CONFLICT,"SESSION_APPROVAL_REQUIRED");
        LocalDateTime now = now();
        LocalDateTime deadline = state.openEnded() ? null : now.plusMinutes(state.duration());
        jdbc.update("""
                UPDATE exam_sessions SET status = 'RUNNING', started_at = ?, expires_at = ?, started_by = UUID_TO_BIN(?)
                WHERE id = UUID_TO_BIN(?)
                """, now, deadline, manager, id);
        for (String candidate : candidates) {
            if (state.openEnded()) continue;
            if (hasOverlappingAttempt(id, candidate, now)) {
                decision(id, candidate, manager, "RESCHEDULE_REQUIRED");
                continue;
            }
            var languages = jdbc.queryForList("""
                    SELECT e.ready_language FROM session_enrollments e JOIN users u ON u.id = e.candidate_id
                    WHERE e.session_id = UUID_TO_BIN(?) AND e.candidate_id = UUID_TO_BIN(?) AND u.status = 'ACTIVE'
                        AND e.ready_generation = u.candidate_login_generation AND e.ready_at >= ?
                    """, String.class, id, candidate, now.minusSeconds(30));
            if (!languages.isEmpty()) {
                open(id, candidate, languages.getFirst(), now);
            }
        }
        AuditLog.Detail timing = now.isBefore(state.scheduled()) ? AuditLog.Detail.EARLY_START
                : now.isAfter(state.scheduled()) ? AuditLog.Detail.LATE_START : AuditLog.Detail.ON_TIME;
        audit.append(manager, AuditLog.Action.SESSION_STARTED, id, timing);
        return new Timing(id, "RUNNING", utc(now), utc(deadline));
    }

    @Transactional
    public void approve(String id,String admin) {
        State state=lockSession(id);
        requireState(state.status().equals("SCHEDULED"));
        if(jdbc.update("UPDATE exam_sessions SET approved_by=UUID_TO_BIN(?),approved_at=UTC_TIMESTAMP(6) WHERE id=UUID_TO_BIN(?) AND approved_at IS NULL",admin,id)==1)
            audit.append(admin,AuditLog.Action.SESSION_APPROVED,id,null);
    }

    @Transactional
    public void ready(String id, String candidate, String generation, String language) {
        validateLanguage(language);
        State state = lockSession(id);
        requireState(state.status().equals("SCHEDULED"));
        verifyConnection(candidate, generation);
        if (jdbc.update("""
                UPDATE session_enrollments SET ready_language = ?, ready_generation = ?, ready_at = UTC_TIMESTAMP(6)
                WHERE session_id = UUID_TO_BIN(?) AND candidate_id = UUID_TO_BIN(?)
                """, language, generation, id, candidate) != 1) {
            throw failure(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND");
        }
    }

    @Transactional
    public void admit(String id, String candidate, String manager, boolean admitted) {
        State state = lockSession(id);
        requireRunning(state);
        lockCandidate(candidate);
        String previous = requireEnrollment(id, candidate);
        requireState(!"RESCHEDULE_REQUIRED".equals(previous));
        requireState(findAttempt(id, candidate).isEmpty());
        requireState(!hasOverlappingAttempt(id, candidate, now()));
        decision(id, candidate, manager, admitted ? "ADMITTED" : "REFUSED");
    }

    @Transactional
    public Attempt enter(String id, String candidate, String generation, String language) {
        validateLanguage(language);
        State state = lockSession(id);
        requireRunning(state);
        verifyConnection(candidate, generation);
        var existing = findAttempt(id, candidate);
        if (!existing.isEmpty()) {
            var attempt = existing.getFirst();
            requireState(attempt.language().equals(language));
            return attempt;
        }
        var admission = requireEnrollment(id, candidate);
        requireState(state.openEnded() ? !"REFUSED".equals(admission) && !"RESCHEDULE_REQUIRED".equals(admission) : "ADMITTED".equals(admission));
        requireState(!hasOverlappingAttempt(id, candidate, now()));
        return open(id, candidate, language, now());
    }

    Attempt attempt(String id, String candidate) {
        return findAttempt(id, candidate).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND"));
    }

    @Transactional
    public void cancel(String id, String manager, String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw failure(HttpStatus.BAD_REQUEST, "INCIDENT_REASON_REQUIRED");
        }
        State state = lockSession(id);
        requireState(state.status().equals("SCHEDULED") || state.status().equals("RUNNING"));
        cancellations.incident(id, manager, reason.strip());
    }

    @Transactional
    public void close(String id, String manager) {
        State state = lockSession(id);
        requireState(state.openEnded() && state.status().equals("RUNNING"));
        requireState(jdbc.queryForObject("SELECT COUNT(*) FROM exam_attempts WHERE session_id=UUID_TO_BIN(?) AND status='IN_PROGRESS'", Integer.class, id) == 0);
        jdbc.update("UPDATE exam_sessions SET status='COMPLETED',expires_at=UTC_TIMESTAMP(6) WHERE id=UUID_TO_BIN(?)",id);
        jdbc.update("""
            UPDATE session_enrollments e LEFT JOIN exam_attempts a ON a.session_id=e.session_id AND a.candidate_id=e.candidate_id
            SET e.absent_at=UTC_TIMESTAMP(6) WHERE e.session_id=UUID_TO_BIN(?) AND a.id IS NULL
            """,id);
        audit.append(manager, AuditLog.Action.SESSION_COMPLETED,id,null);
    }

    private Attempt open(String session, String candidate, String language, LocalDateTime now) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO exam_attempts (id, session_id, candidate_id, language, opened_at, expires_at, last_seen_at)
                SELECT UUID_TO_BIN(?), s.id, UUID_TO_BIN(?), ?, ?,
                    IF(s.open_ended, TIMESTAMPADD(MINUTE,v.duration_minutes,?),s.expires_at), UTC_TIMESTAMP(6)
                FROM exam_sessions s JOIN exam_template_versions v ON v.id=s.template_version_id WHERE s.id=UUID_TO_BIN(?)
                """, id, candidate, language, now, now, session);
        var questions = new ArrayList<>(jdbc.queryForList("""
                SELECT BIN_TO_UUID(q.question_version_id) FROM session_questions q JOIN exam_sessions s ON s.id=q.session_id
                WHERE q.session_id = UUID_TO_BIN(?) AND (NOT s.individual_draw OR EXISTS
                    (SELECT 1 FROM enrollment_questions e WHERE e.session_id=q.session_id AND e.question_version_id=q.question_version_id AND e.candidate_id=UUID_TO_BIN(?)))
                """, String.class, session, candidate));
        Collections.shuffle(questions, RANDOM);
        var rows = new ArrayList<Object[]>();
        for (int position = 0; position < questions.size(); position++) {
            var options = new ArrayList<>(List.of("A", "B", "C", "D"));
            Collections.shuffle(options, RANDOM);
            rows.add(new Object[]{id, session, questions.get(position), position + 1, String.join("", options)});
        }
        jdbc.batchUpdate("""
                INSERT INTO attempt_questions (attempt_id, session_id, question_version_id, position_no, option_order)
                VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?)
                """, rows);
        return attempt(session, candidate);
    }

    private List<Attempt> findAttempt(String session, String candidate) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(a.id), a.language, a.status, a.opened_at, a.expires_at
                FROM exam_attempts a JOIN exam_sessions s ON s.id = a.session_id
                WHERE a.session_id = UUID_TO_BIN(?) AND a.candidate_id = UUID_TO_BIN(?)
                """, (row, index) -> new Attempt(row.getString(1), session, row.getString(2),
                row.getString(3), utc(row.getObject(4, LocalDateTime.class)),
                utc(row.getObject(5, LocalDateTime.class))), session, candidate);
    }

    private boolean hasOverlappingAttempt(String session, String candidate, LocalDateTime now) {
        return !jdbc.queryForList("""
                SELECT a.id FROM exam_attempts a JOIN exam_sessions s ON s.id = a.session_id
                WHERE a.session_id <> UUID_TO_BIN(?) AND a.candidate_id = UUID_TO_BIN(?)
                    AND a.status = 'IN_PROGRESS' AND s.status = 'RUNNING'
                LIMIT 1
                """, session, candidate).isEmpty();
    }

    private String requireEnrollment(String session, String candidate) {
        return jdbc.query("""
                SELECT COALESCE(admission, '') FROM session_enrollments
                WHERE session_id = UUID_TO_BIN(?) AND candidate_id = UUID_TO_BIN(?)
                """, (row, index) -> row.getString(1), session, candidate).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "ENROLLMENT_NOT_FOUND"));
    }

    private void decision(String session, String candidate, String manager, String admission) {
        jdbc.update("""
                UPDATE session_enrollments SET admission = ?, decided_by = UUID_TO_BIN(?), decided_at = UTC_TIMESTAMP(6)
                WHERE session_id = UUID_TO_BIN(?) AND candidate_id = UUID_TO_BIN(?)
                """, admission, manager, session, candidate);
    }

    private void lockCandidate(String id) {
        if (jdbc.queryForList("SELECT id FROM users WHERE id = UUID_TO_BIN(?) AND role = 'CANDIDATE' FOR UPDATE", id)
                .isEmpty()) throw failure(HttpStatus.NOT_FOUND, "CANDIDATE_NOT_FOUND");
    }

    private void verifyConnection(String candidate, String generation) {
        lockCandidate(candidate);
        if (generation == null || jdbc.queryForList("""
                SELECT id FROM users WHERE id = UUID_TO_BIN(?) AND status = 'ACTIVE' AND candidate_login_generation = ?
                """, candidate, generation).isEmpty()) throw failure(HttpStatus.UNAUTHORIZED, "SESSION_REPLACED");
    }

    private State lockSession(String id) {
        return jdbc.query("""
                SELECT s.status, s.started_at, s.expires_at, v.duration_minutes, s.scheduled_at, s.open_ended
                FROM exam_sessions s JOIN exam_template_versions v ON v.id = s.template_version_id
                WHERE s.id = UUID_TO_BIN(?) FOR UPDATE OF s
                """, (row, index) -> new State(id, row.getString(1), row.getObject(2, LocalDateTime.class),
                row.getObject(3, LocalDateTime.class), row.getInt(4), row.getObject(5, LocalDateTime.class), row.getBoolean(6)),
                id).stream().findFirst()
                .orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND"));
    }

    private static Timing timing(State state) {
        return new Timing(state.id(), state.status(), utc(state.started()), utc(state.expires()));
    }

    private static void requireRunning(State state) {
        requireState(state.status().equals("RUNNING") && (state.openEnded() || state.expires() != null && state.expires().isAfter(now())));
    }

    private static void validateLanguage(String language) {
        if (!"FR".equals(language) && !"AR".equals(language)) {
            throw failure(HttpStatus.BAD_REQUEST, "LANGUAGE_INVALID");
        }
    }

    private static void requireState(boolean valid) {
        if (!valid) throw failure(HttpStatus.CONFLICT, "SESSION_TRANSITION_INVALID");
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }

    private static java.time.Instant utc(LocalDateTime time) {
        return time == null ? null : time.toInstant(ZoneOffset.UTC);
    }

    private static ResponseStatusException failure(HttpStatus status, String code) {
        var failure = new ResponseStatusException(status, code);
        failure.getBody().setProperty("code", code);
        return failure;
    }

    record Timing(String id, String status, java.time.Instant startedAt, java.time.Instant expiresAt) {}
    record Attempt(String id, String sessionId, String language, String status,
                   java.time.Instant startedAt, java.time.Instant expiresAt) {}
    private record State(String id, String status, LocalDateTime started, LocalDateTime expires, int duration,
                         LocalDateTime scheduled, boolean openEnded) {}
}
