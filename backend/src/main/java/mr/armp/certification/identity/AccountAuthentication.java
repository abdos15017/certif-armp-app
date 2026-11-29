package mr.armp.certification.identity;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountAuthentication {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final String dummyHash;
    private final AuditLog audit;

    AccountAuthentication(JdbcTemplate jdbc, PasswordEncoder passwords, AuditLog audit) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.audit = audit;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public LoginSession login(String username, String password) {
        if (username == null || username.isBlank() || username.length() > 100 || !validPasswordInput(password)) {
            return null;
        }

        var accounts = jdbc.query("""
                SELECT BIN_TO_UUID(id) AS id, role, status, password_hash, failed_attempts, session_epoch
                FROM users WHERE username = ? FOR UPDATE
                """, (row, index) -> new LoginAccount(row.getString("id"), row.getString("role"),
                row.getString("status"), row.getString("password_hash"), row.getInt("failed_attempts"),
                row.getString("session_epoch")), username);

        if (accounts.isEmpty() || !accounts.getFirst().status().equals("ACTIVE")) {
            passwords.matches(password, dummyHash);
            if (!accounts.isEmpty()) {
                audit.append(null, AuditLog.Action.LOGIN_FAILED, accounts.getFirst().id(),
                        AuditLog.Detail.ACCOUNT_UNAVAILABLE);
            }
            return null;
        }

        var account = accounts.getFirst();
        if (!passwords.matches(password, account.hash())) {
            int failures = account.failures() + 1;
            boolean locked = failures >= 5;
            jdbc.update("""
                    UPDATE users
                    SET failed_attempts = ?, status = ?, locked_at = IF(?, UTC_TIMESTAMP(6), NULL)
                    WHERE id = UUID_TO_BIN(?)
                    """, Math.min(failures, 5), locked ? "LOCKED" : "ACTIVE", locked, account.id());
            audit.append(null, AuditLog.Action.LOGIN_FAILED, account.id(),
                    locked ? AuditLog.Detail.ACCOUNT_LOCKED : AuditLog.Detail.INVALID_CREDENTIALS);
            return null;
        }

        String generation = account.role().equals("CANDIDATE") ? UUID.randomUUID().toString() : null;
        jdbc.update("""
                UPDATE users SET failed_attempts = 0, candidate_login_generation = ?
                WHERE id = UUID_TO_BIN(?)
                """, generation, account.id());
        audit.append(account.id(), AuditLog.Action.LOGIN_SUCCEEDED, account.id(), null);
        return new LoginSession(account.id(), generation, account.epoch());
    }

    Profile currentProfile(LoginSession session) {
        return jdbc.query("""
                SELECT BIN_TO_UUID(id) AS id, role, candidate_login_generation FROM users
                WHERE id = UUID_TO_BIN(?) AND status = 'ACTIVE'
                  AND session_epoch <=> ?
                  AND (role <> 'CANDIDATE' OR candidate_login_generation = ?)
                """, (row, index) -> new Profile(row.getString("id"), row.getString("role"), row.getString(3)),
                session.accountId(), session.epoch(), session.generation()).stream().findFirst().orElse(null);
    }

    static boolean validPasswordInput(String password) {
        return password != null && !password.isEmpty()
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Transactional
    public void logout(Profile profile) {
        if (profile.generation() != null) {
            jdbc.update("""
                    UPDATE users SET candidate_login_generation = NULL
                    WHERE id = UUID_TO_BIN(?) AND candidate_login_generation = ?
                    """, profile.id(), profile.generation());
        }
        audit.append(profile.id(), AuditLog.Action.LOGOUT, profile.id(), null);
    }

    record LoginSession(String accountId, String generation, String epoch) {}
    record Profile(String id, String role, @com.fasterxml.jackson.annotation.JsonIgnore String generation) {}
    private record LoginAccount(String id, String role, String status, String hash, int failures, String epoch) {}
}
