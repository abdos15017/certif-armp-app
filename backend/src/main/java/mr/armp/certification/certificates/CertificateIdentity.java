package mr.armp.certification.certificates;

import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;

record CertificateIdentity(String nni, LocalDate birthDate, String birthPlace) {
    static CertificateIdentity forCandidate(JdbcTemplate jdbc,String attempt) {
        return jdbc.queryForObject("""
            SELECT u.nni,u.birth_date,u.birth_place FROM exam_attempts a JOIN users u ON u.id=a.candidate_id
            WHERE a.id=UUID_TO_BIN(?)
            """,(r,i)->new CertificateIdentity(r.getString(1),r.getObject(2,LocalDate.class),r.getString(3)),attempt);
    }
    static CertificateIdentity forCertificate(JdbcTemplate jdbc,String attempt) {
        var saved=jdbc.queryForObject("SELECT holder_nni,holder_birth_date,holder_birth_place FROM test_certificates WHERE attempt_id=UUID_TO_BIN(?)",
            (r,i)->new CertificateIdentity(r.getString(1),r.getObject(2,LocalDate.class),r.getString(3)),attempt);
        return saved.nni()==null ? forCandidate(jdbc,attempt) : saved;
    }
}
