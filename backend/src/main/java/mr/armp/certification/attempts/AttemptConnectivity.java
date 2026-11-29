package mr.armp.certification.attempts;

import java.time.LocalDateTime;
import java.util.List;
import mr.armp.certification.audit.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
class AttemptConnectivity {
    private final JdbcTemplate jdbc; private final AuditLog audit;
    AttemptConnectivity(JdbcTemplate jdbc,AuditLog audit){this.jdbc=jdbc;this.audit=audit;}
    @Transactional
    public Pulse pulse(String id,String candidate,String generation,boolean incident) {
        lock(id,candidate);
        if(generation==null || jdbc.queryForList("SELECT id FROM users WHERE id=UUID_TO_BIN(?) AND status='ACTIVE' AND candidate_login_generation=? FOR UPDATE",candidate,generation).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var row=jdbc.queryForMap("SELECT status,last_seen_at,expires_at,UTC_TIMESTAMP(6) AS now FROM exam_attempts WHERE id=UUID_TO_BIN(?) FOR UPDATE",id);
        LocalDateTime now=(LocalDateTime)row.get("now"),last=(LocalDateTime)row.get("last_seen_at");
        if("IN_PROGRESS".equals(row.get("status")) && (incident || last!=null && last.plusSeconds(30).isBefore(now)))cancel(id,candidate);
        else if("IN_PROGRESS".equals(row.get("status"))) jdbc.update("UPDATE exam_attempts SET last_seen_at=UTC_TIMESTAMP(6) WHERE id=UUID_TO_BIN(?)",id);
        return new Pulse(jdbc.queryForObject("SELECT status FROM exam_attempts WHERE id=UUID_TO_BIN(?)",String.class,id),now.toInstant(java.time.ZoneOffset.UTC),((LocalDateTime)row.get("expires_at")).toInstant(java.time.ZoneOffset.UTC));
    }
    List<String> overdue(){return jdbc.queryForList("SELECT BIN_TO_UUID(id) FROM exam_attempts WHERE status='IN_PROGRESS' AND last_seen_at < TIMESTAMPADD(SECOND,-30,UTC_TIMESTAMP(6)) ORDER BY last_seen_at LIMIT 100",String.class);}
    @Transactional
    public void expire(String id){
        String candidate=jdbc.queryForObject("SELECT BIN_TO_UUID(candidate_id) FROM exam_attempts WHERE id=UUID_TO_BIN(?)",String.class,id);
        lock(id,candidate);
        jdbc.queryForList("SELECT id FROM users WHERE id=UUID_TO_BIN(?) FOR UPDATE",candidate);
        jdbc.queryForList("SELECT id FROM exam_attempts WHERE id=UUID_TO_BIN(?) FOR UPDATE",id);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM exam_attempts WHERE id=UUID_TO_BIN(?) AND status='IN_PROGRESS' AND last_seen_at<TIMESTAMPADD(SECOND,-30,UTC_TIMESTAMP(6))",Integer.class,id)>0)cancel(id,candidate);
    }
    private void lock(String id,String candidate){
        var session=jdbc.queryForList("SELECT BIN_TO_UUID(session_id) FROM exam_attempts WHERE id=UUID_TO_BIN(?) AND candidate_id=UUID_TO_BIN(?)",String.class,id,candidate);
        if(session.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        jdbc.queryForList("SELECT id FROM exam_sessions WHERE id=UUID_TO_BIN(?) FOR UPDATE",session.getFirst());
    }
    private void cancel(String id,String candidate){
        jdbc.update("UPDATE exam_attempts SET status='CANCELLED',cancelled_at=UTC_TIMESTAMP(6),network_cancelled=TRUE WHERE id=UUID_TO_BIN(?) AND status='IN_PROGRESS'",id);
        audit.append(candidate,AuditLog.Action.ATTEMPT_NETWORK_CANCELLED,id,null);
    }
    record Pulse(String status,java.time.Instant serverNow,java.time.Instant expiresAt){}
}
