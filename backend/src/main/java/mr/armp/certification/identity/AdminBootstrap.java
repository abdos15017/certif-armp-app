package mr.armp.certification.identity;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class AdminBootstrap implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final String passwordFile;

    AdminBootstrap(JdbcTemplate jdbc, PasswordEncoder passwords,
                   @Value("${armp.admin.password-file:}") String passwordFile) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.passwordFile = passwordFile;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (passwordFile.isBlank() || adminExists()) {
            return;
        }

        String password = Files.readString(Path.of(passwordFile)).replaceFirst("\\R\\z", "");
        if (!AccountAuthentication.validPasswordInput(password) || password.isBlank()
                || password.codePointCount(0, password.length()) < 12) {
            throw new IllegalStateException("Admin bootstrap requires at least 12 characters and at most 72 UTF-8 bytes.");
        }

        try {
            jdbc.update("""
                    INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                    VALUES (UUID_TO_BIN(UUID()), 'ADMIN', 'admin', ?, 'Administration', 'ARMP')
                    """, passwords.encode(password));
        } catch (DuplicateKeyException failure) {
            if (!adminExists()) {
                throw failure;
            }
        }
    }

    private boolean adminExists() {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users WHERE admin_slot = 1)", Boolean.class));
    }
}
