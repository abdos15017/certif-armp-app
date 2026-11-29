package mr.armp.certification.identity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/notifications")
class AdminNotificationsController {
    private final JdbcTemplate jdbc;
    private final AuditLog audit;
    AdminNotificationsController(JdbcTemplate jdbc,AuditLog audit) { this.jdbc=jdbc;this.audit=audit; }
    @GetMapping
    List<Notification> list() {
        return jdbc.query("""
            SELECT n.id,n.kind,n.created_at,n.read_at,u.first_name,u.last_name,m.first_name,m.last_name,n.decision
            FROM admin_notifications n LEFT JOIN users u ON u.id=n.target_id
            LEFT JOIN users m ON m.id=n.actor_id ORDER BY (n.read_at IS NULL) DESC,n.id DESC LIMIT 100
            """,(r,i)->new Notification(r.getLong(1),r.getString(2),r.getObject(3,LocalDateTime.class),r.getObject(4,LocalDateTime.class),
                switch(r.getString(2)) {
                    case "CANDIDATE_REACTIVATION_REQUEST" -> "Demande de réactivation : "+r.getString(5)+" "+r.getString(6)+". Demandée par : "+r.getString(7)+" "+r.getString(8)+".";
                    case "CANDIDATE_REACTIVATED" -> "Compte candidat réactivé : "+r.getString(5)+" "+r.getString(6)+".";
                    default -> "Plafond annuel de 10 000 certificats atteint. Un résultat admis reste sans certificat.";
                },r.getString(9)));
    }
    @PostMapping("/{id}/read")
    void read(@PathVariable long id) { jdbc.update("UPDATE admin_notifications SET read_at=COALESCE(read_at,UTC_TIMESTAMP(6)) WHERE id=?",id); }
    @PostMapping("/{id}/decision")
    @Transactional
    void decide(@PathVariable long id,@AuthenticationPrincipal(expression="id") String admin,@RequestBody Decision input) {
        if(input.approved()==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var target=jdbc.queryForList("SELECT BIN_TO_UUID(target_id) FROM admin_notifications WHERE id=? AND kind='CANDIDATE_REACTIVATION_REQUEST'",String.class,id);
        if(target.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        String user=target.getFirst();
        var status=jdbc.queryForList("SELECT status FROM users WHERE id=UUID_TO_BIN(?) AND role='CANDIDATE' FOR UPDATE",String.class,user);
        var requests=jdbc.queryForList("SELECT decision,pending_password_hash FROM admin_notifications WHERE id=? FOR UPDATE",id);
        var request=requests.getFirst();
        if(request.get("decision")!=null)throw new ResponseStatusException(HttpStatus.CONFLICT);
        if(input.approved()) {
            if(status.isEmpty() || !List.of("DISABLED","DISABLED_AFTER_EXAM").contains(status.getFirst()))throw new ResponseStatusException(HttpStatus.CONFLICT);
            jdbc.update("UPDATE users SET status='ACTIVE',password_hash=?,session_epoch=?,candidate_login_generation=NULL,failed_attempts=0,locked_at=NULL WHERE id=UUID_TO_BIN(?)",request.get("pending_password_hash"),UUID.randomUUID().toString(),user);
        }
        jdbc.update("UPDATE admin_notifications SET decision=?,decided_by=UUID_TO_BIN(?),decided_at=UTC_TIMESTAMP(6),read_at=UTC_TIMESTAMP(6),pending_password_hash=NULL WHERE id=?",input.approved()?"APPROVED":"REJECTED",admin,id);
        audit.append(admin,input.approved()?AuditLog.Action.ACCOUNT_REACTIVATED:AuditLog.Action.ACCOUNT_REACTIVATION_REJECTED,user,null);
    }
    record Decision(Boolean approved) {}
    record Notification(long id,String kind,LocalDateTime createdAt,LocalDateTime readAt,String message,String decision) {}
}
