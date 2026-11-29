package mr.armp.certification.identity;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import mr.armp.certification.audit.AuditLog;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AccountManagement {

    private static final String SELECT = """
            SELECT BIN_TO_UUID(id) AS id, role, username, first_name, last_name, phone, status,
                birth_date, birth_place, gender, COALESCE(nni, expert_nni) AS profile_nni FROM users
            """;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final AuditLog audit;

    AccountManagement(JdbcTemplate jdbc, PasswordEncoder passwords, AuditLog audit) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.audit = audit;
    }

    List<Account> list(String actorRole, String role, int page) {
        authorize(actorRole, role);
        if (page < 0) throw error(HttpStatus.BAD_REQUEST, "Page invalide");
        return jdbc.query(SELECT + " WHERE role = ? ORDER BY username LIMIT 100 OFFSET ?",
                this::map, role, 100L * page);
    }

    @Transactional
    public Account create(AccountAuthentication.Profile actor, Creation input) {
        authorize(actor.role(), input.role());
        validateProfile(input.firstName(), input.lastName(), input.phone());
        var demographics = input.demographics() == null ? new Demographics(null, null, null) : input.demographics();
        validateDemographics(demographics);
        boolean candidate = "CANDIDATE".equals(input.role());
        boolean expert = "EXPERT".equals(input.role());
        String username = input.username();
        if ((candidate || expert) && (demographics.birthDate() == null
                || demographics.birthDate().getYear() >= 2007 || demographics.birthPlace() == null
                || demographics.gender() == null || (expert && (input.nni() == null || !input.nni().matches("[0-9]{10}"))))) {
            throw error(HttpStatus.BAD_REQUEST, "NNI, genre, lieu et date de naissance avant 2007 requis");
        }
        if (!text(username, 100) || username.matches("[0-9]{10}") != candidate) {
            throw error(HttpStatus.BAD_REQUEST, "Identifiant invalide");
        }
        String id = UUID.randomUUID().toString();
        try {
            jdbc.update("""
                    INSERT INTO users (id, role, staff_username, nni, first_name, last_name, phone, password_hash,
                        birth_date, birth_place, gender, expert_nni)
                    VALUES (UUID_TO_BIN(?), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, input.role(), candidate ? null : username, candidate ? username : null,
                    input.firstName(), input.lastName(), input.phone(), hash(input.password()),
                    demographics.birthDate(), demographics.birthPlace(), demographics.gender(), expert ? input.nni() : null);
        } catch (DuplicateKeyException failure) {
            throw error(HttpStatus.CONFLICT, "Identifiant déjà attribué");
        }
        audit.append(actor.id(), AuditLog.Action.ACCOUNT_CREATED, id, null);
        return find(id, false);
    }

    Account read(String actorRole, String id) {
        Account account = find(id, false);
        authorize(actorRole, account.role());
        return account;
    }

    Account ownProfile(AccountAuthentication.Profile profile) {
        return find(profile.id(), false);
    }

    @Transactional
    public Account edit(AccountAuthentication.Profile actor, String id, Details input) {
        var current = find(id, true);
        authorize(actor.role(), current.role());
        validateProfile(input.firstName(), input.lastName(), input.phone());
        var demographics = input.demographics() == null ? current.demographics() : input.demographics();
        validateDemographics(demographics);
        jdbc.update("""
                UPDATE users SET first_name = ?, last_name = ?, phone = ?, birth_date = ?, birth_place = ?, gender = ?
                WHERE id = UUID_TO_BIN(?)
                """, input.firstName(), input.lastName(), input.phone(), demographics.birthDate(),
                demographics.birthPlace(), demographics.gender(), id);
        audit.append(actor.id(), AuditLog.Action.ACCOUNT_PROFILE_UPDATED, id, null);
        return find(id, false);
    }

    @Transactional
    public Account transition(AccountAuthentication.Profile actor, String id, Action action, String password) {
        var account = find(id, true);
        authorize(actor.role(), account.role());
        String status = account.status();
        switch (action) {
            case DISABLE -> {
                requireState(status.equals("ACTIVE") || status.equals("DISABLED"));
                status = "DISABLED";
            }
            case UNLOCK -> {
                requireState(status.equals("LOCKED"));
                status = "ACTIVE";
            }
            case RESET -> requireCandidate(account);
            case REACTIVATE -> {
                if (!"MANAGER".equals(account.role())) requireCandidate(account);
                requireState(status.equals("DISABLED") || status.equals("DISABLED_AFTER_EXAM"));
                status = "ACTIVE";
            }
        }
        String newHash = null;
        if (action == Action.RESET || action == Action.REACTIVATE) {
            newHash = hash(password);
            String current = jdbc.queryForObject("SELECT password_hash FROM users WHERE id = UUID_TO_BIN(?)",
                    String.class, id);
            if (passwords.matches(password, current)) {
                throw error(HttpStatus.BAD_REQUEST, "Un nouveau mot de passe est requis");
            }
        }
        if(action==Action.REACTIVATE && "CANDIDATE".equals(account.role()) && jdbc.queryForObject(
            "SELECT COUNT(*) FROM exam_attempts WHERE candidate_id=UUID_TO_BIN(?) AND status='FINALIZED'",Integer.class,id)>0) {
            if(jdbc.queryForObject("SELECT COUNT(*) FROM admin_notifications WHERE target_id=UUID_TO_BIN(?) AND kind='CANDIDATE_REACTIVATION_REQUEST' AND decision IS NULL",Integer.class,id)>0)
                throw error(HttpStatus.CONFLICT,"Une demande attend déjà la décision de l’Admin");
            jdbc.update("INSERT INTO admin_notifications(kind,target_id,actor_id,pending_password_hash) VALUES('CANDIDATE_REACTIVATION_REQUEST',UUID_TO_BIN(?),UUID_TO_BIN(?),?)",id,actor.id(),newHash);
            audit.append(actor.id(),AuditLog.Action.ACCOUNT_REACTIVATION_REQUESTED,id,null);
            return account;
        }
        jdbc.update("""
                UPDATE users SET status = ?, failed_attempts = IF(? = 'LOCKED', 5, 0),
                    locked_at = IF(? = 'LOCKED', locked_at, NULL),
                    password_hash = COALESCE(?, password_hash), session_epoch = ?,
                    candidate_login_generation = NULL WHERE id = UUID_TO_BIN(?)
                """, status, status, status, newHash, UUID.randomUUID().toString(), id);
        audit.append(actor.id(), action.auditAction, id, null);
        return find(id, false);
    }

    private Account find(String id, boolean lock) {
        return jdbc.query(SELECT + " WHERE id = UUID_TO_BIN(?)" + (lock ? " FOR UPDATE" : ""), this::map, id)
                .stream().findFirst().orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Compte introuvable"));
    }

    private Account map(java.sql.ResultSet row, int index) throws java.sql.SQLException {
        return new Account(row.getString("id"), row.getString("role"), row.getString("username"),
                row.getString("first_name"), row.getString("last_name"), row.getString("phone"),
                row.getString("status"), new Demographics(row.getObject("birth_date", LocalDate.class),
                    row.getString("birth_place"), row.getString("gender")), row.getString("profile_nni"));
    }

    private static void authorize(String actorRole, String targetRole) {
        if (("ADMIN".equals(actorRole) && "MANAGER".equals(targetRole))
                || ("MANAGER".equals(actorRole) && ("EXPERT".equals(targetRole) || "CANDIDATE".equals(targetRole)))) {
            return;
        }
        throw error(HttpStatus.FORBIDDEN, "Action interdite");
    }

    private static void requireCandidate(Account account) {
        if (!"CANDIDATE".equals(account.role())) {
            throw error(HttpStatus.FORBIDDEN, "Action réservée aux comptes candidats");
        }
    }

    private static void requireState(boolean valid) {
        if (!valid) throw error(HttpStatus.CONFLICT, "Transition incompatible avec l’état du compte");
    }

    private String hash(String password) {
        if (!AccountAuthentication.validPasswordInput(password) || password.isBlank()
                || password.codePointCount(0, password.length()) < 12) {
            throw error(HttpStatus.BAD_REQUEST, "Mot de passe invalide");
        }
        return passwords.encode(password);
    }

    private static void validateProfile(String firstName, String lastName, String phone) {
        if (!text(firstName, 100) || !text(lastName, 100)
                || (phone != null && !phone.matches("[2347][0-9]{7}"))) {
            throw error(HttpStatus.BAD_REQUEST, "Profil invalide");
        }
    }

    private static boolean text(String value, int max) {
        return value != null && !value.isBlank() && value.length() <= max && value.equals(value.strip());
    }

    private static void validateDemographics(Demographics input) {
        if ((input.birthDate() != null && (input.birthDate().getYear() < 1000
                || input.birthDate().isAfter(LocalDate.now(ZoneOffset.UTC))))
                || (input.birthPlace() != null && !text(input.birthPlace(), 200))
                || (input.gender() != null && !List.of("FEMALE", "MALE", "OTHER").contains(input.gender()))) {
            throw error(HttpStatus.BAD_REQUEST, "Informations de naissance ou genre invalides");
        }
    }

    private static ResponseStatusException error(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }

    enum Action {
        DISABLE(AuditLog.Action.ACCOUNT_DISABLED),
        UNLOCK(AuditLog.Action.ACCOUNT_UNLOCKED),
        RESET(AuditLog.Action.ACCOUNT_PASSWORD_RESET),
        REACTIVATE(AuditLog.Action.ACCOUNT_REACTIVATED);

        private final AuditLog.Action auditAction;

        Action(AuditLog.Action auditAction) {
            this.auditAction = auditAction;
        }
    }

    record Demographics(LocalDate birthDate, String birthPlace, String gender) {}
    record Creation(String role, String username, String firstName, String lastName, String phone, String password,
                    Demographics demographics, String nni) {}
    record Details(String firstName, String lastName, String phone, Demographics demographics) {}
    record Account(String id, String role, String username, String firstName, String lastName, String phone, String status,
                   Demographics demographics, String nni) {}
}
