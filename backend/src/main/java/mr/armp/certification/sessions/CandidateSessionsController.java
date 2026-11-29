package mr.armp.certification.sessions;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController
class CandidateSessionsController {
 private final JdbcTemplate jdbc;
 CandidateSessionsController(JdbcTemplate jdbc) { this.jdbc=jdbc; }
 @GetMapping("/api/v1/candidate/sessions")
 List<Session> list(@AuthenticationPrincipal(expression="id") String candidate) {
  return jdbc.query("""
   SELECT BIN_TO_UUID(s.id), s.title, s.status, s.scheduled_at, v.duration_minutes,
    e.admission, BIN_TO_UUID(a.id), a.status, a.language, e.ready_language, UTC_TIMESTAMP(6), s.open_ended
   FROM session_enrollments e JOIN exam_sessions s ON s.id=e.session_id
   JOIN exam_template_versions v ON v.id=s.template_version_id
   LEFT JOIN exam_attempts a ON a.session_id=s.id AND a.candidate_id=e.candidate_id
   WHERE e.candidate_id=UUID_TO_BIN(?) ORDER BY s.scheduled_at DESC LIMIT 100
   """, (r,i)->new Session(r.getString(1),r.getString(2),r.getString(3),r.getObject(4,LocalDateTime.class).toInstant(ZoneOffset.UTC),r.getInt(5),r.getString(6),r.getString(7),r.getString(8),r.getString(9),r.getString(10),r.getObject(11,LocalDateTime.class).toInstant(ZoneOffset.UTC),r.getBoolean(12)),candidate);
 }
 record Session(String id,String title,String status,Instant scheduledAt,int durationMinutes,String admission,String attemptId,String attemptStatus,String language,String readyLanguage,Instant serverNow,boolean openEnded) {}
}
