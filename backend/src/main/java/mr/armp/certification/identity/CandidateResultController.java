package mr.armp.certification.identity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CandidateResultController {
    private static final String FROM_ATTEMPT = """
            FROM exam_attempts a JOIN users u ON u.id = a.candidate_id
            JOIN exam_sessions s ON s.id = a.session_id
            """;
    private static final String RESULT_SCOPE = """
            WHERE a.id = UUID_TO_BIN(?) AND a.candidate_id = UUID_TO_BIN(?)
                AND u.role = 'CANDIDATE' AND u.status = 'DISABLED_AFTER_EXAM'
                AND u.candidate_login_generation = ? AND u.session_epoch = BIN_TO_UUID(a.id)
                AND a.status = 'FINALIZED' AND s.status IN ('RUNNING', 'COMPLETED')
                AND a.finalized_at > UTC_TIMESTAMP(6) - INTERVAL 15 MINUTE
            """;
    private final JdbcTemplate jdbc;
    private final boolean certificatesEnabled;

    CandidateResultController(JdbcTemplate jdbc,
                              @Value("${armp.certificates.test-enabled:false}") boolean certificatesEnabled) {
        this.jdbc = jdbc;
        this.certificatesEnabled = certificatesEnabled;
    }

    @GetMapping("/api/v1/attempts/{attemptId}/result")
    Result result(@PathVariable UUID attemptId, HttpServletRequest request) {
        var login = candidateLogin(request);

        return jdbc.query("SELECT a.correct_count, a.question_count, a.passed\n" + FROM_ATTEMPT + RESULT_SCOPE,
                (row, index) -> new Result(
                BigDecimal.valueOf(row.getInt(1)).movePointRight(2)
                        .divide(BigDecimal.valueOf(row.getInt(2)), 2, RoundingMode.HALF_UP),
                row.getBoolean(3) ? "ADMITTED" : "FAILED"), attemptId.toString(),
                login.accountId(), login.generation()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/api/v1/attempts/{attemptId}/certificate")
    ResponseEntity<byte[]> certificate(@PathVariable UUID attemptId, HttpServletRequest request) {
        var login = candidateLogin(request);
        if (!certificatesEnabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var certificate = jdbc.query("SELECT c.certificate_number, c.pdf\n" + FROM_ATTEMPT
                        + "JOIN test_certificates c ON c.attempt_id = a.id\n" + RESULT_SCOPE
                        + "AND a.passed = TRUE AND c.certificate_state = 'ISSUED'",
                (row, index) -> new Certificate(row.getString(1), row.getBytes(2)), attemptId.toString(),
                login.accountId(), login.generation()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + certificate.number() + ".pdf")
                .body(certificate.pdf());
    }

    @GetMapping("/api/v1/attempts/{attemptId}/justification")
    ResponseEntity<byte[]> justification(@PathVariable UUID attemptId, HttpServletRequest request) {
        var login=candidateLogin(request);
        var data=jdbc.query("SELECT CONCAT(u.first_name,' ',u.last_name), a.finalized_at, a.correct_count, a.question_count " + FROM_ATTEMPT + RESULT_SCOPE + "AND a.passed=FALSE",
            (r,i)->new FailureReceipt(r.getString(1),r.getObject(2,java.time.LocalDateTime.class),r.getInt(3),r.getInt(4)),attemptId.toString(),login.accountId(),login.generation()).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        byte[] pdf=mr.armp.certification.certificates.FailureReceiptPdf.render(data.name(),data.date().toLocalDate(),BigDecimal.valueOf(data.correct()).movePointRight(2).divide(BigDecimal.valueOf(data.total()),2,RoundingMode.HALF_UP).toPlainString());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=justificatif-examen.pdf").header(HttpHeaders.CACHE_CONTROL,"no-store").body(pdf);
    }
    private record FailureReceipt(String name,java.time.LocalDateTime date,int correct,int total) {}

    private static AccountAuthentication.LoginSession candidateLogin(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null
                || !(session.getAttribute(IdentitySecurity.LOGIN_SESSION) instanceof AccountAuthentication.LoginSession login)
                || login.generation() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return login;
    }

    record Result(@com.fasterxml.jackson.annotation.JsonProperty("score_percent") BigDecimal scorePercent, String status) {}
    private record Certificate(String number, byte[] pdf) {}
}
