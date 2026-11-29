package mr.armp.certification;

import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"armp.sessions.expiry-enabled=false", "armp.certificates.test-enabled=true"})
class StartupTest {

    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.13")
            .withCommand("--log-bin-trust-function-creators=ON");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", mysql::getJdbcUrl);
        properties.add("spring.datasource.username", mysql::getUsername);
        properties.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    TestRestTemplate http;

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwords;

    @Autowired
    mr.armp.certification.attempts.AttemptFinalization finalization;

    @Autowired mr.armp.certification.certificates.CertificateSignatory signatories;

    @Test @Transactional
    void versionsPrivateSignaturesAndRejectsStaleUpdates() throws Exception {
        insertAccount("EXPERT","signatory-fixture",null);
        String actor=jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE username='signatory-fixture'",String.class);
        var image=new java.awt.image.BufferedImage(100,30,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",out);
        var old=signatories.current();
        var first=signatories.save(actor,"FIXTURE PRESIDENT",out.toByteArray(),old==null?null:old.id());
        var second=signatories.save(actor,"FIXTURE SUCCESSOR",out.toByteArray(),first.id());
        assertThat(second.id()).isNotEqualTo(first.id());
        assertThat(signatories.current().name()).isEqualTo("FIXTURE SUCCESSOR");
        assertThat(signatories.history(0,10).items()).anySatisfy(v->{assertThat(v.id()).isEqualTo(first.id());assertThat(v.name()).isEqualTo("FIXTURE PRESIDENT");assertThat(v.current()).isFalse();});
        assertThat(signatories.history(0,1).items()).hasSize(1);
        assertThat(signatories.history(0,10).items()).anySatisfy(v->{assertThat(v.id()).isEqualTo(second.id());assertThat(v.current()).isTrue();});
        assertThat(signatories.signature(first.id())).isEqualTo(first.signature());
        assertThatThrownBy(()->signatories.signature(UUID.randomUUID().toString())).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(()->signatories.history(-1,10)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThat(jdbc.queryForObject("SELECT president_name FROM certificate_signatories WHERE id=UUID_TO_BIN(?)",String.class,first.id())).isEqualTo("FIXTURE PRESIDENT");
        assertThatThrownBy(()->signatories.save(actor,"FIXTURE",out.toByteArray(),first.id())).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(()->signatories.save(actor,"FIXTURE",new byte[]{1,2},second.id())).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }

    @Test
    void reportsHealthyAfterApplyingMigrationExactlyOnce() {
        var response = http.getForEntity("/api/v1/health", String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
        assertThat(flyway.info().applied()).hasSize(24);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("24");
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test
    void restrictsSignatoryHistoryToAdmin() {
        String password=UUID.randomUUID().toString();
        try {
            for(String role:java.util.List.of("ADMIN","MANAGER","EXPERT")) {
                jdbc.update("INSERT INTO users(id,role,staff_username,password_hash,first_name,last_name) VALUES(UUID_TO_BIN(UUID()),?,?,?,'Fixture','History')",role,"history-"+role,passwords.encode(password));
                var client=csrf(sessionCookie(login(csrf(null),"history-"+role,password)));
                assertThat(reportGet(client,"/certificate-signatory/history?page=0&size=10").getStatusCode().value()).isEqualTo(role.equals("ADMIN")?200:403);
                var image=http.exchange("/api/v1/certificate-signatory/history/"+UUID.randomUUID()+"/signature",HttpMethod.GET,new HttpEntity<>(client.headers()),byte[].class);
                assertThat(image.getStatusCode().value()).isEqualTo(role.equals("ADMIN")?404:403);
            }
        } finally {jdbc.update("DELETE FROM users WHERE staff_username IN ('history-ADMIN','history-MANAGER','history-EXPERT')");}
    }

    @Test
    @Transactional
    void enforcesUniqueAdminEvenWithDifferentUsernames() {
        insertAccount("ADMIN", "admin-fixture", null);
        insertAccount("MANAGER", "manager-fixture", null);
        insertAccount("EXPERT", "expert-fixture", null);
        assertThatThrownBy(() -> insertAccount("ADMIN", "second-admin-fixture", null))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uq_users_admin");
    }

    @Test
    @Transactional
    void preservesLeadingZerosAndRejectsDuplicateNni() {
        String fixtureNni = "0000000001";
        insertAccount("CANDIDATE", fixtureNni, "20000000");
        assertThat(jdbc.queryForObject("SELECT username FROM users WHERE username = ?", String.class, fixtureNni))
                .isEqualTo(fixtureNni);
        assertThatThrownBy(() -> insertAccount("CANDIDATE", fixtureNni, null))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uq_users_username");
    }

    @Test
    @Transactional
    void rejectsInvalidIdentityFieldsAndReservesNniNamespace() {
        assertInvalidAccount("CANDIDATE", "000000001", null, "ck_users_username");
        assertThatThrownBy(() -> insertAccount("CANDIDATE", "00000000001", null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("nni");
        assertInvalidAccount("CANDIDATE", "000000000A", null, "ck_users_username");
        assertInvalidAccount("MANAGER", "0000000002", null, "ck_users_username");
        assertInvalidAccount("CANDIDATE", "0000000002", "60000000", "ck_users_phone");
        assertInvalidAccount("CANDIDATE", "0000000002", "2000000", "ck_users_phone");
        insertAccount("CANDIDATE", "0000000002", null);
    }

    @Test
    void candidateLoginRotatesSessionAndRejectsPreviousDevice() {
        String nni = "0000000010";
        String password = UUID.randomUUID().toString();
        insertLoginCandidate(nni, password);
        try {
            var first = csrf(null);
            var firstLogin = login(first, nni, password);
            assertThat(firstLogin.getStatusCode().value()).isEqualTo(200);
            String firstCookie = sessionCookie(firstLogin);
            assertThat(me(firstCookie).getStatusCode().value()).isEqualTo(200);
            var second = csrf(null);
            var secondLogin = login(second, nni, password);
            assertThat(secondLogin.getStatusCode().value()).isEqualTo(200);
            String secondCookie = sessionCookie(secondLogin);
            assertThat(secondCookie).isNotEqualTo(second.cookie());
            assertThat(me(second.cookie()).getStatusCode().value()).isEqualTo(401);
            assertThat(me(firstCookie).getStatusCode().value()).isEqualTo(401);

            var profile = me(secondCookie);
            assertThat(profile.getStatusCode().value()).isEqualTo(200);
            assertThat(profile.getBody().path("role").asText()).isEqualTo("CANDIDATE");
            assertThat(profile.getBody().path("username").asText()).isEqualTo(nni);
            assertThat(profile.getBody().path("status").asText()).isEqualTo("ACTIVE");
            assertThat(profile.getBody().has("generation")).isFalse();
            assertThat(profile.getBody().has("passwordHash")).isFalse();

            var logoutCsrf = csrf(secondCookie);
            assertThat(http.exchange("/api/v1/auth/logout", HttpMethod.POST,
                    new HttpEntity<>(logoutCsrf.headers()), Void.class).getStatusCode().value()).isEqualTo(204);
            assertThat(me(secondCookie).getStatusCode().value()).isEqualTo(401);
        } finally {
            jdbc.update("DELETE FROM users WHERE nni = ?", nni);
        }
    }

    @Test
    void rejectsMissingCsrfAndLocksOnFifthConsecutiveFailure() {
        String nni = "0000000011";
        String password = UUID.randomUUID().toString();
        insertLoginCandidate(nni, password);
        try {
            assertThat(http.postForEntity("/api/v1/auth/login",
                    Map.of("username", nni, "password", password), Void.class).getStatusCode().value())
                    .isEqualTo(403);
            var client = csrf(null);
            for (int failure = 1; failure <= 5; failure++) {
                assertThat(login(client, nni, "wrong-test-password").getStatusCode().value()).isEqualTo(401);
                assertThat(jdbc.queryForObject("SELECT failed_attempts FROM users WHERE nni = ?", Integer.class, nni))
                        .isEqualTo(failure);
                assertThat(jdbc.queryForObject("SELECT status FROM users WHERE nni = ?", String.class, nni))
                        .isEqualTo(failure < 5 ? "ACTIVE" : "LOCKED");
            }
            assertThat(login(client, nni, password).getStatusCode().value()).isEqualTo(401);
            assertThat(jdbc.queryForList("""
                    SELECT e.detail_code FROM audit_events e JOIN users u ON u.id = e.target_id
                    WHERE u.nni = ? AND e.action = 'LOGIN_FAILED' AND e.actor_id IS NULL ORDER BY e.id
                    """, String.class, nni)).containsExactly("INVALID_CREDENTIALS", "INVALID_CREDENTIALS",
                    "INVALID_CREDENTIALS", "INVALID_CREDENTIALS", "ACCOUNT_LOCKED", "ACCOUNT_UNAVAILABLE");
        } finally {
            jdbc.update("DELETE FROM users WHERE nni = ?", nni);
        }
    }

    @Test
    void managerCanManageCandidateButCannotManageManagers() {
        String manager = "management-fixture";
        String nni = "0000000012";
        String initial = UUID.randomUUID().toString();
        String replacement = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'MANAGER', ?, ?, 'Fixture', 'P1')
                """, manager, passwords.encode(initial));
        try {
            var managerLogin = login(csrf(null), manager, initial);
            var client = csrf(sessionCookie(managerLogin));
            var denied = http.exchange("/api/v1/users?role=MANAGER", HttpMethod.GET,
                    new HttpEntity<>(client.headers()), JsonNode.class);
            assertThat(denied.getStatusCode().value()).isEqualTo(403);

            assertThat(manage(client, "", Map.of("role", "EXPERT", "username", "incomplete-expert",
                    "firstName", "Fixture", "lastName", "Local", "password", initial))
                    .getStatusCode().value()).isEqualTo(400);
            var expert = manage(client, "", Map.of("role", "EXPERT", "username", "identity-expert-fixture",
                    "firstName", "Fixture", "lastName", "Local", "password", initial, "nni", "0000000098",
                    "demographics", Map.of("birthDate", "2006-12-31", "birthPlace", "FIXTURE", "gender", "OTHER")));
            assertThat(expert.getStatusCode().value()).isEqualTo(201);
            assertThat(expert.getBody().path("nni").asText()).isEqualTo("0000000098");
            assertThat(login(csrf(null), "identity-expert-fixture", initial).getStatusCode().value()).isEqualTo(200);
            assertThat(login(csrf(null), "0000000098", initial).getStatusCode().value()).isEqualTo(401);

            var request = Map.of("role", "CANDIDATE", "username", nni, "firstName", "Fixture",
                    "lastName", "Local", "password", initial, "demographics",
                    Map.of("birthDate", "2000-01-02", "birthPlace", "FIXTURE", "gender", "OTHER"));
            var created = manage(client, "", request);
            assertThat(created.getStatusCode().value()).isEqualTo(201);
            assertThat(created.getBody().has("password")).isFalse();
            assertThat(created.getBody().has("passwordHash")).isFalse();
            assertThat(manage(client, "", request).getStatusCode().value()).isEqualTo(409);
            String path = "/" + created.getBody().path("id").asText();
            var edited = http.exchange("/api/v1/users" + path, HttpMethod.PATCH,
                    new HttpEntity<>(Map.of("firstName", "Fixture", "lastName", "Edited"), client.headers()),
                    JsonNode.class);
            assertThat(edited.getStatusCode().value()).isEqualTo(200);
            assertThat(edited.getBody().path("demographics").path("birthDate").asText()).isEqualTo("2000-01-02");
            assertThat(edited.getBody().path("demographics").path("birthPlace").asText()).isEqualTo("FIXTURE");
            assertThat(edited.getBody().path("demographics").path("gender").asText()).isEqualTo("OTHER");

            String oldCookie = sessionCookie(login(csrf(null), nni, initial));
            assertThat(manage(client, path + "/disable", null).getStatusCode().value()).isEqualTo(200);
            assertThat(manage(client, path + "/reactivate", Map.of("password", initial))
                    .getStatusCode().value()).isEqualTo(400);
            assertThat(manage(client, path + "/reactivate", Map.of("password", replacement))
                    .getStatusCode().value()).isEqualTo(200);
            assertThat(me(oldCookie).getStatusCode().value()).isEqualTo(401);
            var reactivated = login(csrf(null), nni, replacement);
            assertThat(reactivated.getStatusCode().value()).isEqualTo(200);
            assertThat(http.exchange("/api/v1/users?role=CANDIDATE", HttpMethod.GET,
                    new HttpEntity<>(cookieHeaders(sessionCookie(reactivated))), JsonNode.class)
                    .getStatusCode().value()).isEqualTo(403);

            String reset = UUID.randomUUID().toString();
            assertThat(manage(client, path + "/reset-password", Map.of("password", reset))
                    .getStatusCode().value()).isEqualTo(200);
            assertThat(me(sessionCookie(reactivated)).getStatusCode().value()).isEqualTo(401);
            var anonymous = csrf(null);
            for (int i = 0; i < 5; i++) {
                assertThat(login(anonymous, nni, replacement).getStatusCode().value()).isEqualTo(401);
            }
            assertThat(manage(client, path + "/unlock", null).getStatusCode().value()).isEqualTo(200);
            assertThat(login(anonymous, nni, reset).getStatusCode().value()).isEqualTo(200);
            assertThat(jdbc.queryForList("""
                    SELECT e.action FROM audit_events e JOIN users u ON u.id = e.target_id
                    WHERE u.nni = ? AND e.action LIKE 'ACCOUNT_%' ORDER BY e.id
                    """, String.class, nni)).containsExactly("ACCOUNT_CREATED", "ACCOUNT_PROFILE_UPDATED", "ACCOUNT_DISABLED",
                    "ACCOUNT_REACTIVATED", "ACCOUNT_PASSWORD_RESET", "ACCOUNT_UNLOCKED");
        } finally {
            jdbc.update("DELETE FROM users WHERE nni = ? OR staff_username IN (?, 'identity-expert-fixture')", nni, manager);
        }
    }

    @Test
    void adminReactivatesManagerOnlyWithNewPassword() {
        String initial = UUID.randomUUID().toString();
        String replacement = UUID.randomUUID().toString();
        for (String role : java.util.List.of("ADMIN", "MANAGER")) {
            jdbc.update("""
                    INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                    VALUES (UUID_TO_BIN(UUID()), ?, ?, ?, 'Fixture', 'Activation')
                    """, role, "activation-" + role, passwords.encode(initial));
        }
        try {
            var admin = csrf(sessionCookie(login(csrf(null), "activation-ADMIN", initial)));
            var manager = csrf(sessionCookie(login(csrf(null), "activation-MANAGER", initial)));
            String id = jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE username = 'activation-MANAGER'",
                    String.class);
            String path = "/" + id;
            assertThat(manage(manager, path + "/reactivate", Map.of("password", replacement))
                    .getStatusCode().value()).isEqualTo(403);
            assertThat(manage(admin, path + "/disable", null).getStatusCode().value()).isEqualTo(200);
            assertThat(manage(admin, path + "/reactivate", Map.of("password", initial))
                    .getStatusCode().value()).isEqualTo(400);
            assertThat(manage(admin, path + "/reactivate", Map.of("password", replacement))
                    .getBody().path("status").asText()).isEqualTo("ACTIVE");
            assertThat(login(csrf(null), "activation-MANAGER", replacement).getStatusCode().value()).isEqualTo(200);
        } finally {
            jdbc.update("DELETE FROM users WHERE username IN ('activation-ADMIN', 'activation-MANAGER')");
        }
    }

    @Test
    void questionWorkflowSeparatesExpertAndManagerAndPreservesRevisions() {
        String secret = UUID.randomUUID().toString();
        for (String role : java.util.List.of("EXPERT", "MANAGER", "ADMIN")) {
            jdbc.update("""
                    INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                    VALUES (UUID_TO_BIN(UUID()), ?, ?, ?, 'Fixture', 'Bank')
                    """, role, "bank-" + role, passwords.encode(secret));
        }
        var expert = csrf(sessionCookie(login(csrf(null), "bank-EXPERT", secret)));
        var manager = csrf(sessionCookie(login(csrf(null), "bank-MANAGER", secret)));
        var admin = csrf(sessionCookie(login(csrf(null), "bank-ADMIN", secret)));
        try {
            var categoryBody = Map.of("code", "bank-fixture", "nameFr", "FR_FIXTURE", "nameAr", "AR_FIXTURE");
            assertThat(bankPost(manager, "/categories", categoryBody).getStatusCode().value()).isEqualTo(403);
            var category = bankPost(expert, "/categories", categoryBody);
            assertThat(category.getStatusCode().value()).isEqualTo(201);
            var option = Map.of("fr", "FR_FIXTURE", "ar", "AR_FIXTURE");
            var content = Map.of("categoryId", category.getBody().path("id").asText(), "level", "BEGINNER",
                    "promptFr", "FR_FIXTURE", "promptAr", "AR_FIXTURE", "correctCode", "A",
                    "options", java.util.List.of(option, option, option, option));
            var input = Map.of("externalCode", "bank-fixture", "content", content);
            assertThat(bankPost(manager, "/questions", input).getStatusCode().value()).isEqualTo(403);
            var draft = bankPost(expert, "/questions", input);
            assertThat(draft.getStatusCode().value()).isEqualTo(201);
            String version = "/question-versions/" + draft.getBody().path("id").asText();
            String revise = "/questions/" + draft.getBody().path("questionId").asText() + "/versions";
            assertThat(http.exchange("/api/v1" + version, HttpMethod.GET,
                    new HttpEntity<>(admin.headers()), JsonNode.class).getStatusCode().value()).isEqualTo(200);
            assertThat(reportGet(manager, "/question-versions").getStatusCode().value()).isEqualTo(403);
            assertThat(reportGet(manager, version).getStatusCode().value()).isEqualTo(403);
            assertThat(reportGet(manager, "/categories").getStatusCode().value()).isEqualTo(403);
            assertThat(reportGet(manager, "/reports/question-bank").getStatusCode().value()).isEqualTo(403);
            assertThat(reportGet(manager, "/exam-templates/categories").getStatusCode().value()).isEqualTo(200);
            String approval = "/question-approvals/" + draft.getBody().path("id").asText();
            assertThat(reportGet(manager, approval).getStatusCode().value()).isEqualTo(404);
            assertThat(bankPost(manager, version + "/approve", null).getStatusCode().value()).isEqualTo(409);
            String queue = "/reports/approval-queues/questions";
            String activity = "/reports/pedagogical-activity";
            var beforeActivity = reportGet(manager, activity).getBody();
            long pending = reportGet(manager, queue).getBody().path("pendingQuestions").asLong();
            assertThat(bankPost(expert, version + "/submit", null).getStatusCode().value()).isEqualTo(200);
            assertThat(reportGet(manager, approval).getStatusCode().value()).isEqualTo(200);
            assertThat(reportGet(manager, "/question-approvals").getBody()).anySatisfy(row ->
                    assertThat(row.path("id")).isEqualTo(draft.getBody().path("id")));
            assertThat(reportGet(manager, queue).getBody().path("pendingQuestions").asLong()).isEqualTo(pending + 1);
            assertThat(reportGet(admin, queue).getStatusCode().value()).isEqualTo(403);
            assertThat(reportGet(expert, queue).getStatusCode().value()).isEqualTo(403);
            assertThat(bankPost(expert, revise, content).getStatusCode().value()).isEqualTo(409);
            assertThat(bankPost(expert, version + "/approve", null).getStatusCode().value()).isEqualTo(403);
            assertThat(bankPost(manager, version + "/approve", null).getBody().path("status").asText())
                    .isEqualTo("APPROVED");
            assertThat(reportGet(manager, approval).getStatusCode().value()).isEqualTo(404);
            assertThat(reportGet(manager, queue).getBody().path("pendingQuestions").asLong()).isEqualTo(pending);
            var next = bankPost(expert, revise, content);
            assertThat(next.getStatusCode().value()).isEqualTo(201);
            assertThat(next.getBody().path("versionNo").asInt()).isEqualTo(2);
            String replacement = "/question-versions/" + next.getBody().path("id").asText();
            assertThat(bankPost(expert, replacement + "/submit", null).getStatusCode().value()).isEqualTo(200);
            assertThat(bankPost(manager, replacement + "/approve", null).getStatusCode().value()).isEqualTo(200);
            var archived = http.exchange("/api/v1" + version, HttpMethod.GET,
                    new HttpEntity<>(expert.headers()), JsonNode.class);
            assertThat(archived.getBody().path("status").asText()).isEqualTo("ARCHIVED");
            var catalog = reportGet(expert, "/categories");
            assertThat(catalog.getBody()).anySatisfy(row -> {
                assertThat(row.path("code").asText()).isEqualTo("bank-fixture");
                assertThat(row.path("questionCount").asLong()).isEqualTo(1);
                assertThat(row.path("createdAt").asText()).isNotBlank();
            });
            assertThat(reportGet(expert, "/exam-templates").getStatusCode().value()).isEqualTo(200);
            var afterActivity = reportGet(manager, activity).getBody();
            assertThat(afterActivity.path("questionsRevised").asLong())
                    .isEqualTo(beforeActivity.path("questionsRevised").asLong() + 1);
            assertThat(afterActivity.path("questionsSubmitted").asLong())
                    .isEqualTo(beforeActivity.path("questionsSubmitted").asLong() + 2);
            assertThat(afterActivity.path("questionsApproved").asLong())
                    .isEqualTo(beforeActivity.path("questionsApproved").asLong() + 2);
            assertThat(reportGet(expert, activity).getStatusCode().value()).isEqualTo(403);
        } finally {
            jdbc.update("DELETE FROM users WHERE username = 'bank-ADMIN'");
        }
    }

    private ResponseEntity<JsonNode> bankPost(CsrfFixture client, String path, Object body) {
        return http.postForEntity("/api/v1" + path, new HttpEntity<>(body, client.headers()), JsonNode.class);
    }

    @Test
    void schedulesIndividualDrawsAndCancelsSessionsWhenTheModelChanges() throws Exception {
        String password = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'MANAGER', 'schedule-fixture', ?, 'Fixture', 'Schedule')
                """, passwords.encode(password));
        insertAccount("CANDIDATE", "0000000020", null);
        insertAccount("CANDIDATE", "0000000021", null);
        jdbc.update("UPDATE users SET password_hash = ? WHERE nni IN ('0000000020', '0000000021')",
                passwords.encode(password));
        var candidates = jdbc.queryForList("""
                SELECT BIN_TO_UUID(id) FROM users WHERE nni IN ('0000000020', '0000000021')
                """, String.class);
        String managerId = jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE username = 'schedule-fixture'",
                String.class);
        String modelId = UUID.randomUUID().toString();
        String versionId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO exam_templates (id, code, created_by) VALUES (UUID_TO_BIN(?), 'schedule-fixture', UUID_TO_BIN(?))",
                modelId, managerId);
        jdbc.update("""
                INSERT INTO exam_template_versions (id, template_id, version_no, title, level, question_count,
                    pass_threshold, status, created_by)
                VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 1, 'FIXTURE', 'BEGINNER', 3, 33.34, 'ACTIVE', UUID_TO_BIN(?))
                """, versionId, modelId, managerId);
        var categories = java.util.List.of(UUID.randomUUID().toString(), UUID.randomUUID().toString());
        for (int category = 0; category < categories.size(); category++) {
            String categoryId = categories.get(category);
            jdbc.update("""
                    INSERT INTO question_categories (id, code, name_fr, name_ar)
                    VALUES (UUID_TO_BIN(?), ?, 'FR_FIXTURE', 'AR_FIXTURE')
                    """, categoryId, "schedule-category-" + category);
            jdbc.update("INSERT INTO exam_template_categories VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?))",
                    versionId, categoryId);
            for (int index = 0; index < (category == 0 ? 4 : 1); index++) {
                String question = UUID.randomUUID().toString();
                jdbc.update("INSERT INTO questions (id, external_code, created_by) VALUES (UUID_TO_BIN(?), ?, UUID_TO_BIN(?))",
                        question, "schedule-question-" + category + "-" + index, managerId);
                jdbc.update("""
                        INSERT INTO question_versions (id, question_id, version_no, category_id, level, prompt_fr,
                            prompt_ar, option_a_fr, option_a_ar, option_b_fr, option_b_ar, option_c_fr, option_c_ar,
                            option_d_fr, option_d_ar, correct_code, status, created_by, approved_by, approved_at)
                        VALUES (UUID_TO_BIN(UUID()), UUID_TO_BIN(?), 1, UUID_TO_BIN(?), 'BEGINNER', 'FR_FIXTURE',
                            'AR_FIXTURE', 'A_FR', 'A_AR', 'B_FR', 'B_AR', 'C_FR', 'C_AR', 'D_FR', 'D_AR', 'A',
                            'APPROVED', UUID_TO_BIN(?), UUID_TO_BIN(?), UTC_TIMESTAMP(6))
                        """, question, categoryId, managerId, managerId);
            }
        }
        var manager = csrf(sessionCookie(login(csrf(null), "schedule-fixture", password)));
        var start = java.time.Instant.now().plusSeconds(3600).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        var request = Map.of("templateId", modelId, "scheduledAt", start.toString(), "candidateIds", candidates, "openEnded", false);
        jdbc.update("UPDATE exam_template_versions SET question_count = 6 WHERE id = UUID_TO_BIN(?)", versionId);
        var insufficient = bankPost(manager, "/sessions", request);
        assertThat(insufficient.getStatusCode().value()).isEqualTo(409);
        assertThat(insufficient.getBody().path("code").asText()).isEqualTo("EXAM_BANK_CAPACITY_INSUFFICIENT");
        jdbc.update("UPDATE exam_template_versions SET question_count = 3 WHERE id = UUID_TO_BIN(?)", versionId);
        var first = bankPost(manager, "/sessions", request);
        assertThat(first.getStatusCode().value()).isEqualTo(201);
        assertThat(first.getBody().path("candidateCount").asInt()).isEqualTo(2);
        String firstId = first.getBody().path("id").asText();
        assertThat(jdbc.queryForList("SELECT COUNT(*) FROM enrollment_questions WHERE session_id=UUID_TO_BIN(?) GROUP BY candidate_id",Integer.class,firstId)).containsExactlyInAnyOrder(3,3);
        assertThat(bankPost(manager, "/sessions", request).getBody().path("code").asText())
                .isEqualTo("CANDIDATE_SCHEDULE_OVERLAP");
        var second = bankPost(manager, "/sessions", Map.of("templateId", modelId, "scheduledAt",
                start.plusSeconds(3600).toString(), "candidateIds", candidates, "openEnded", false));
        assertThat(second.getStatusCode().value()).isEqualTo(201);
        String firstPath = "/sessions/" + firstId;
        var french = csrf(sessionCookie(login(csrf(null), "0000000020", password)));
        var arabic = csrf(sessionCookie(login(csrf(null), "0000000021", password)));
        String arabicId = jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE nni = '0000000021'",
                String.class);
        assertThat(bankPost(french, firstPath + "/ready", Map.of("language", "FR")).getStatusCode().value())
                .isEqualTo(204);
        assertThat(bankPost(french, firstPath + "/start", null).getStatusCode().value()).isEqualTo(403);
        assertThat(bankPost(manager,firstPath+"/start",null).getStatusCode().value()).isEqualTo(409);
        assertThat(bankPost(manager,firstPath+"/approve",null).getStatusCode().value()).isEqualTo(403);
        approveSession(firstPath);
        var launch = bankPost(manager,firstPath+"/start",null);
        assertThat(launch.getStatusCode().value()).isEqualTo(200);
        assertThat(bankPost(manager,firstPath+"/start",null).getBody()).isEqualTo(launch.getBody());
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM audit_events WHERE target_id = UUID_TO_BIN(?) AND action = 'SESSION_STARTED'
                    AND detail_code = 'EARLY_START'
                """, Integer.class, firstId)).isEqualTo(1);
        assertThat(bankPost(french, firstPath + "/enter", Map.of("language", "AR")).getStatusCode().value())
                .isEqualTo(409);
        var firstAttempt = bankPost(french, firstPath + "/enter", Map.of("language", "FR"));
        assertThat(firstAttempt.getStatusCode().value()).isEqualTo(200);
        assertThat(bankPost(arabic, firstPath + "/enter", Map.of("language", "AR")).getStatusCode().value())
                .isEqualTo(409);
        assertThat(bankPost(manager, firstPath + "/late-admissions",
                Map.of("candidateId", arabicId, "admitted", true)).getStatusCode().value()).isEqualTo(204);
        var late = bankPost(arabic, firstPath + "/enter", Map.of("language", "AR"));
        assertThat(late.getStatusCode().value()).isEqualTo(200);
        assertThat(late.getBody().path("expiresAt")).isEqualTo(firstAttempt.getBody().path("expiresAt"));
        assertThat(late.getBody().path("language").asText()).isEqualTo("AR");
        String frenchAttempt = firstAttempt.getBody().path("id").asText();
        String arabicAttempt = late.getBody().path("id").asText();
        for (String attemptId : java.util.List.of(frenchAttempt, arabicAttempt)) {
            assertThat(jdbc.queryForList("""
                SELECT BIN_TO_UUID(q.question_version_id) FROM attempt_questions q JOIN exam_attempts a ON a.id=q.attempt_id
                JOIN enrollment_questions e ON e.session_id=a.session_id AND e.candidate_id=a.candidate_id AND e.question_version_id=q.question_version_id
                WHERE a.id=UUID_TO_BIN(?)
                """,String.class,attemptId)).hasSize(3);
        }
        assertThat(bankPost(arabic, firstPath + "/enter", Map.of("language", "AR")).getBody())
                .isEqualTo(late.getBody());
        String frenchCookie = french.cookie();
        var view = http.exchange("/api/v1/attempts/me/current", HttpMethod.GET,
                new HttpEntity<>(french.headers()), JsonNode.class);
        assertThat(view.getStatusCode().value()).isEqualTo(200);
        var firstQuestion = view.getBody().path("questions").get(0);
        assertThat(firstQuestion.path("prompt").asText()).isEqualTo("FR_FIXTURE");
        assertThat(firstQuestion.size()).isEqualTo(6);
        assertThat(firstQuestion.path("options").get(0).size()).isEqualTo(2);
        String questionId = firstQuestion.path("id").asText();
        String answerPath = "/api/v1/attempts/" + frenchAttempt + "/answers/" + questionId;
        var answer = Map.of("selectedCode", "A", "clientRevision", 0);
        assertThat(putAnswer(arabic, answerPath, answer).getStatusCode().value()).isEqualTo(404);
        var saved = putAnswer(french, answerPath, answer);
        assertThat(saved.getStatusCode().value()).isEqualTo(200);
        assertThat(saved.getBody().path("serverRevision").asLong()).isEqualTo(1);
        assertThat(putAnswer(french, answerPath, answer).getBody()).isEqualTo(saved.getBody());
        assertThat(putAnswer(french, answerPath, Map.of("selectedCode", "B", "clientRevision", 0))
                .getBody().path("code").asText()).isEqualTo("ANSWER_REVISION_CONFLICT");
        assertThat(jdbc.queryForObject("""
                SELECT a.selected_option_code = LEFT(p.option_order, 1)
                FROM attempt_answers a JOIN attempt_questions p ON p.attempt_id = a.attempt_id
                    AND p.question_version_id = a.question_version_id
                WHERE a.attempt_id = UUID_TO_BIN(?) AND a.question_version_id = UUID_TO_BIN(?)
                """, Boolean.class, frenchAttempt, questionId)).isTrue();
        french = csrf(sessionCookie(login(csrf(null), "0000000020", password)));
        assertThat(me(frenchCookie).getStatusCode().value()).isEqualTo(401);
        var resumed = http.exchange("/api/v1/attempts/me/current", HttpMethod.GET,
                new HttpEntity<>(french.headers()), JsonNode.class).getBody();
        assertThat(resumed.path("expiresAt")).isEqualTo(view.getBody().path("expiresAt"));
        assertThat(resumed.path("questions").get(0).path("options")).isEqualTo(firstQuestion.path("options"));
        assertThat(resumed.path("questions").get(0).path("selectedCode").asText()).isEqualTo("A");
        var clear = new java.util.HashMap<String, Object>();
        clear.put("selectedCode", null);
        clear.put("clientRevision", 1);
        assertThat(putAnswer(french, answerPath, clear).getBody().path("serverRevision").asLong()).isEqualTo(2);
        var originalDeadline = java.time.LocalDateTime.ofInstant(
                java.time.Instant.parse(firstAttempt.getBody().path("expiresAt").asText()), java.time.ZoneOffset.UTC);
        jdbc.update("UPDATE exam_attempts SET expires_at = UTC_TIMESTAMP(6) WHERE session_id = UUID_TO_BIN(?)", firstId);
        assertThat(putAnswer(french, answerPath, Map.of("selectedCode", "B", "clientRevision", 2))
                .getBody().path("code").asText()).isEqualTo("ATTEMPT_CLOSED");
        jdbc.update("UPDATE exam_attempts SET expires_at = ? WHERE session_id = UUID_TO_BIN(?)", originalDeadline, firstId);
        String secondPath = "/sessions/" + second.getBody().path("id").asText();
        approveSession(secondPath);
        assertThat(bankPost(manager,secondPath+"/start",null).getStatusCode().value()).isEqualTo(200);
        assertThat(jdbc.queryForList("""
                SELECT admission FROM session_enrollments WHERE session_id = UUID_TO_BIN(?)
                """, String.class, second.getBody().path("id").asText()))
                .containsExactly("RESCHEDULE_REQUIRED", "RESCHEDULE_REQUIRED");
        assertThat(bankPost(manager, secondPath + "/late-admissions",
                Map.of("candidateId", arabicId, "admitted", true)).getStatusCode().value()).isEqualTo(409);
        assertThat(bankPost(manager, "/sessions", Map.of("templateId", modelId, "scheduledAt",
                start.plusSeconds(7200).toString(), "candidateIds", candidates, "openEnded", false)).getStatusCode().value())
                .isEqualTo(201);

        String submission = "/attempts/" + frenchAttempt + "/submit";
        String permutation = jdbc.queryForObject("""
                SELECT option_order FROM attempt_questions WHERE attempt_id = UUID_TO_BIN(?)
                    AND question_version_id = UUID_TO_BIN(?)
                """, String.class, frenchAttempt, questionId);
        String correctDisplayCode = String.valueOf((char) ('A' + permutation.indexOf('A')));
        assertThat(putAnswer(french, answerPath, Map.of("selectedCode", correctDisplayCode, "clientRevision", 2))
                .getStatusCode().value()).isEqualTo(200);
        assertThat(bankPost(french, submission, Map.of("confirmed", false)).getStatusCode().value())
                .isEqualTo(400);
        assertThat(bankPost(arabic, submission, Map.of("confirmed", true)).getStatusCode().value())
                .isEqualTo(404);
        var receipt = bankPost(french, submission, Map.of("confirmed", true));
        assertThat(receipt.getStatusCode().value()).isEqualTo(200);
        assertThat(receipt.getBody().path("status").asText()).isEqualTo("FINALIZED");
        assertThat(receipt.getBody().size()).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT correct_count FROM exam_attempts WHERE id = UUID_TO_BIN(?)",
                Integer.class, frenchAttempt)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT passed FROM exam_attempts WHERE id = UUID_TO_BIN(?)",
                Boolean.class, frenchAttempt)).isFalse();
        assertThat(me(french.cookie()).getStatusCode().value()).isEqualTo(401);
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE nni = '0000000020'", String.class))
                .isEqualTo("DISABLED_AFTER_EXAM");
        assertThat(http.getForEntity("/api/v1/attempts/" + frenchAttempt + "/result", JsonNode.class)
                .getStatusCode().value()).isEqualTo(401);
        assertThat(result(arabic.cookie(), frenchAttempt).getStatusCode().value()).isEqualTo(404);
        assertThat(result(frenchCookie, frenchAttempt).getStatusCode().value()).isEqualTo(404);
        var result = result(french.cookie(), frenchAttempt);
        assertThat(result.getStatusCode().value()).isEqualTo(200);
        assertThat(result.getBody().size()).isEqualTo(2);
        assertThat(result.getBody().path("score_percent").decimalValue()).isEqualByComparingTo("33.33");
        assertThat(result.getBody().path("status").asText()).isEqualTo("FAILED");
        String detailedPath = "/api/v1/reports/results/" + frenchAttempt;
        assertThat(http.exchange(detailedPath, HttpMethod.GET, new HttpEntity<>(arabic.headers()), JsonNode.class)
                .getStatusCode().value()).isEqualTo(403);
        var detailed = http.exchange(detailedPath, HttpMethod.GET,
                new HttpEntity<>(manager.headers()), JsonNode.class);
        assertThat(detailed.getStatusCode().value()).isEqualTo(200);
        var detailedResult = detailed.getBody().path("result");
        assertThat(detailedResult.path("scorePercent").decimalValue()).isEqualByComparingTo("33.33");
        assertThat(detailedResult.path("decision").asText()).isEqualTo("FAILED");
        assertThat(detailedResult.path("nni").asText()).isEqualTo("0000000020");
        var detailedAnswer = detailed.getBody().path("answers").get(0);
        assertThat(detailedAnswer.path("selected").path("code").asText()).isEqualTo(correctDisplayCode);
        assertThat(detailedAnswer.path("correct").path("text").asText()).isEqualTo("A_FR");
        assertThat(detailedAnswer.path("selectionCorrect").asBoolean()).isTrue();
        var finalizedAt = jdbc.queryForObject("""
                SELECT finalized_at FROM exam_attempts WHERE id = UUID_TO_BIN(?)
                """, java.time.LocalDateTime.class, frenchAttempt);
        jdbc.update("""
                UPDATE exam_attempts SET finalized_at = UTC_TIMESTAMP(6) - INTERVAL 15 MINUTE
                WHERE id = UUID_TO_BIN(?)
                """, frenchAttempt);
        assertThat(result(french.cookie(), frenchAttempt).getStatusCode().value()).isEqualTo(404);
        jdbc.update("UPDATE exam_attempts SET finalized_at = ? WHERE id = UUID_TO_BIN(?)", finalizedAt, frenchAttempt);
        assertThat(certificate(french.cookie(), frenchAttempt).getStatusCode().value()).isEqualTo(404);
        for (var item : jdbc.queryForList("""
                SELECT BIN_TO_UUID(question_version_id) AS question_id, option_order
                FROM attempt_questions WHERE attempt_id = UUID_TO_BIN(?)
                """, arabicAttempt)) {
            String displayed = String.valueOf((char) ('A' + item.get("option_order").toString().indexOf('A')));
            String path = "/api/v1/attempts/" + arabicAttempt + "/answers/" + item.get("question_id");
            assertThat(putAnswer(arabic, path, Map.of("selectedCode", displayed, "clientRevision", 0))
                    .getStatusCode().value()).isEqualTo(200);
        }
        jdbc.update("UPDATE users SET birth_date='2000-01-02',birth_place='LIEU FIXTURE' WHERE nni='0000000021'");
        assertThat(bankPost(arabic, "/attempts/" + arabicAttempt + "/submit", Map.of("confirmed", true))
                .getStatusCode().value()).isEqualTo(200);
        assertThat(result(arabic.cookie(), arabicAttempt).getBody().path("status").asText()).isEqualTo("ADMITTED");
        var pdf = certificate(arabic.cookie(), arabicAttempt);
        assertThat(pdf.getStatusCode().value()).isEqualTo(200);
        assertThat(pdf.getHeaders().getContentType()).isEqualTo(org.springframework.http.MediaType.APPLICATION_PDF);
        assertThat(pdf.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("ARMP-");
        assertThat(certificate(french.cookie(), arabicAttempt).getStatusCode().value()).isEqualTo(404);
        assertThat(certificate(arabic.cookie(), arabicAttempt).getBody()).isEqualTo(pdf.getBody());
        try (var document = org.apache.pdfbox.Loader.loadPDF(pdf.getBody())) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
            String text = new org.apache.pdfbox.text.PDFTextStripper().getText(document);
            assertThat(text).contains("ARMP-").doesNotContain("Niveau :", "Débutant", "TEST", "UTC", "Version :")
                    .contains("NNI : 0000000021", "02/01/2000").doesNotContain("FR_FIXTURE", "AR_FIXTURE");
        }
        String certificateNumber = jdbc.queryForObject("""
                SELECT certificate_number FROM test_certificates WHERE attempt_id = UUID_TO_BIN(?)
                """, String.class, arabicAttempt);
        verifyCertificateWorkflow(manager, arabic, arabicAttempt, certificateNumber, password);

        insertAccount("CANDIDATE", "0000000022", null);
        jdbc.update("UPDATE users SET password_hash = ? WHERE nni = '0000000022'", passwords.encode(password));
        String expiryCandidateId = jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE nni = '0000000022'",
                String.class);
        String frenchId = jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE nni = '0000000020'",
                String.class);
        var expirySession = bankPost(manager, "/sessions", Map.of("templateId", modelId, "scheduledAt",
                start.plusSeconds(10800).toString(), "candidateIds", java.util.List.of(expiryCandidateId, frenchId), "openEnded", false));
        assertThat(expirySession.getStatusCode().value()).isEqualTo(201);
        String expiryId = expirySession.getBody().path("id").asText();
        String expiryPath = "/sessions/" + expiryId;
        var expiryCandidate = csrf(sessionCookie(login(csrf(null), "0000000022", password)));
        assertThat(bankPost(expiryCandidate, expiryPath + "/ready", Map.of("language", "FR")).getStatusCode().value())
                .isEqualTo(204);
        approveSession(expiryPath);
        assertThat(bankPost(manager,expiryPath+"/start",null).getStatusCode().value()).isEqualTo(200);
        jdbc.update("UPDATE exam_sessions SET expires_at = UTC_TIMESTAMP(6) WHERE id = UUID_TO_BIN(?)", expiryId);
        jdbc.update("UPDATE exam_attempts SET expires_at = UTC_TIMESTAMP(6) WHERE session_id = UUID_TO_BIN(?)", expiryId);
        finalization.expire(expiryId);
        finalization.expire(expiryId);
        assertThat(jdbc.queryForObject("SELECT status FROM exam_sessions WHERE id = UUID_TO_BIN(?)",
                String.class, expiryId)).isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject("SELECT finish_reason FROM exam_attempts WHERE session_id = UUID_TO_BIN(?)",
                String.class, expiryId)).isEqualTo("EXPIRED");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM session_enrollments WHERE session_id = UUID_TO_BIN(?) AND absent_at IS NOT NULL
                """, Integer.class, expiryId)).isEqualTo(1);
        String expiredAttemptId = jdbc.queryForObject("""
                SELECT BIN_TO_UUID(id) FROM exam_attempts WHERE session_id = UUID_TO_BIN(?)
                """, String.class, expiryId);
        assertThat(result(expiryCandidate.cookie(), expiredAttemptId).getBody().path("score_percent").asInt())
                .isZero();
        assertThat(manage(manager, "/" + expiryCandidateId + "/reactivate",
                Map.of("password", UUID.randomUUID().toString())).getStatusCode().value()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id=UUID_TO_BIN(?)",String.class,expiryCandidateId)).isEqualTo("DISABLED_AFTER_EXAM");
        verifyReactivationAlert(manager, expiryCandidateId);
        assertThat(result(expiryCandidate.cookie(), expiredAttemptId).getStatusCode().value()).isEqualTo(404);

        assertThat(bankPost(manager, "/exam-templates/" + modelId + "/versions/" + versionId + "/revise",
                Map.of("title", "FIXTURE_REVISION", "level", "BEGINNER")).getStatusCode().value()).isEqualTo(201);
        assertThat(jdbc.queryForList("""
                SELECT cancellation_reason FROM exam_sessions WHERE template_version_id = UUID_TO_BIN(?)
                    AND status = 'CANCELLED'
                """, String.class, versionId)).containsExactly("MODEL_REVISED", "MODEL_REVISED", "MODEL_REVISED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_questions WHERE session_id = UUID_TO_BIN(?)",
                Integer.class, firstId)).isBetween(3, 5);
        assertThat(jdbc.queryForList("""
                SELECT status FROM exam_attempts WHERE session_id = UUID_TO_BIN(?)
                """, String.class, firstId)).containsExactly("CANCELLED", "CANCELLED");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM audit_events WHERE target_id = UUID_TO_BIN(?)
                    AND action = 'SESSION_CANCELLED' AND detail_code = 'MODEL_REVISED'
                """, Integer.class, firstId)).isEqualTo(1);
        assertThat(result(french.cookie(), frenchAttempt).getStatusCode().value()).isEqualTo(404);
        assertThat(certificate(arabic.cookie(), arabicAttempt).getStatusCode().value()).isEqualTo(404);
        var cancelledCertificate = verifyCertificate(manager, certificateNumber).getBody();
        assertThat(cancelledCertificate.path("authentic").asBoolean()).isFalse();
        assertThat(cancelledCertificate.path("status").asText()).isEqualTo("TEST_CANCELLED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM test_certificates WHERE attempt_id = UUID_TO_BIN(?)",
                Integer.class, arabicAttempt)).isEqualTo(1);
        assertThat(putAnswer(french, answerPath, Map.of("selectedCode", "B", "clientRevision", 2))
                .getStatusCode().value()).isEqualTo(401);
        assertThat(jdbc.queryForObject("SELECT revision FROM attempt_answers WHERE attempt_id = UUID_TO_BIN(?)",
                Long.class, frenchAttempt)).isEqualTo(3L);
        var cancelledDetail = http.exchange(detailedPath, HttpMethod.GET,
                new HttpEntity<>(manager.headers()), JsonNode.class).getBody();
        assertThat(cancelledDetail.path("result").path("status").asText()).isEqualTo("CANCELLED");
        assertThat(cancelledDetail.path("result").path("scorePercent").isNull()).isTrue();
        assertThat(cancelledDetail.path("result").path("decision").isNull()).isTrue();
        assertThat(cancelledDetail.path("answers").get(0).path("selected")).isEqualTo(detailedAnswer.path("selected"));
        assertThat(cancelledDetail.path("answers").get(0).path("selectionCorrect").isNull()).isTrue();
        verifyReporting(manager, modelId, expiryId, categories.getFirst(), password, frenchAttempt);
        assertThat(bankPost(manager, "/sessions", request).getBody().path("code").asText())
                .isEqualTo("TEMPLATE_NOT_ACTIVE");
    }

    @Test
    void openSessionsUseIndividualDeadlinesAndPersistIndependentDraws() throws Exception {
        String password = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'MANAGER', 'open-fixture', ?, 'Fixture', 'Schedule')
                """, passwords.encode(password));
        insertAccount("CANDIDATE", "0000000070", null);
        insertAccount("CANDIDATE", "0000000071", null);
        jdbc.update("UPDATE users SET password_hash = ? WHERE nni IN ('0000000070', '0000000071')",
                passwords.encode(password));
        var candidates = jdbc.queryForList("""
                SELECT BIN_TO_UUID(id) FROM users WHERE nni IN ('0000000070', '0000000071')
                """, String.class);
        String managerId = jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE username = 'open-fixture'",
                String.class);
        String modelId = UUID.randomUUID().toString();
        String versionId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO exam_templates (id, code, created_by) VALUES (UUID_TO_BIN(?), 'open-fixture', UUID_TO_BIN(?))",
                modelId, managerId);
        jdbc.update("""
                INSERT INTO exam_template_versions (id, template_id, version_no, title, level, question_count,
                    pass_threshold, status, created_by)
                VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 1, 'FIXTURE', 'BEGINNER', 3, 0, 'ACTIVE', UUID_TO_BIN(?))
                """, versionId, modelId, managerId);
        var categories = java.util.List.of(UUID.randomUUID().toString(), UUID.randomUUID().toString());
        for (int category = 0; category < categories.size(); category++) {
            String categoryId = categories.get(category);
            jdbc.update("""
                    INSERT INTO question_categories (id, code, name_fr, name_ar)
                    VALUES (UUID_TO_BIN(?), ?, 'FR_FIXTURE', 'AR_FIXTURE')
                    """, categoryId, "open-category-" + category);
            jdbc.update("INSERT INTO exam_template_categories VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?))",
                    versionId, categoryId);
            for (int index = 0; index < (category == 0 ? 4 : 1); index++) {
                String question = UUID.randomUUID().toString();
                jdbc.update("INSERT INTO questions (id, external_code, created_by) VALUES (UUID_TO_BIN(?), ?, UUID_TO_BIN(?))",
                        question, "open-question-" + category + "-" + index, managerId);
                jdbc.update("""
                        INSERT INTO question_versions (id, question_id, version_no, category_id, level, prompt_fr,
                            prompt_ar, option_a_fr, option_a_ar, option_b_fr, option_b_ar, option_c_fr, option_c_ar,
                            option_d_fr, option_d_ar, correct_code, status, created_by, approved_by, approved_at)
                        VALUES (UUID_TO_BIN(UUID()), UUID_TO_BIN(?), 1, UUID_TO_BIN(?), 'BEGINNER', 'FR_FIXTURE',
                            'AR_FIXTURE', 'A_FR', 'A_AR', 'B_FR', 'B_AR', 'C_FR', 'C_AR', 'D_FR', 'D_AR', 'A',
                            'APPROVED', UUID_TO_BIN(?), UUID_TO_BIN(?), UTC_TIMESTAMP(6))
                        """, question, categoryId, managerId, managerId);
            }
        }

        var manager=csrf(sessionCookie(login(csrf(null),"open-fixture",password)));
        var created=bankPost(manager,"/sessions",Map.of("templateId",modelId,"scheduledAt",java.time.Instant.now().plusSeconds(3600).toString(),"candidateIds",candidates));
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        assertThat(created.getBody().path("openEnded").asBoolean()).isTrue();
        assertThat(created.getBody().path("scheduledEndAt").isNull()).isTrue();
        String id=created.getBody().path("id").asText();String path="/sessions/"+id;
        assertThat(bankPost(manager,path+"/start",null).getStatusCode().value()).isEqualTo(409);
        approveSession(path);
        assertThat(bankPost(manager,path+"/start",null).getBody().path("expiresAt").isNull()).isTrue();
        insertAccount("CANDIDATE","0000000072",null);
        jdbc.update("UPDATE users SET password_hash=? WHERE nni='0000000072'",passwords.encode(password));
        String extra=jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM users WHERE nni='0000000072'",String.class);
        assertThat(bankPost(manager,path+"/candidates",Map.of("candidateIds",java.util.List.of(extra))).getBody().path("candidateCount").asInt()).isEqualTo(3);
        assertThat(bankPost(manager,path+"/candidates",Map.of("candidateIds",java.util.List.of(extra))).getBody().path("candidateCount").asInt()).isEqualTo(3);
        var extraClient=csrf(sessionCookie(login(csrf(null),"0000000072",password)));
        String networkId=bankPost(extraClient,path+"/enter",Map.of("language","FR")).getBody().path("id").asText();
        assertThat(bankPost(extraClient,"/attempts/"+networkId+"/heartbeat",null).getBody().path("status").asText()).isEqualTo("IN_PROGRESS");
        jdbc.update("UPDATE exam_attempts SET last_seen_at=TIMESTAMPADD(SECOND,-31,UTC_TIMESTAMP(6)) WHERE id=UUID_TO_BIN(?)",networkId);
        assertThat(bankPost(extraClient,"/attempts/"+networkId+"/heartbeat",null).getBody().path("status").asText()).isEqualTo("CANCELLED");
        assertThat(bankPost(extraClient,"/attempts/"+networkId+"/submit",Map.of("confirmed",true)).getStatusCode().value()).isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT status FROM exam_sessions WHERE id=UUID_TO_BIN(?)",String.class,id)).isEqualTo("RUNNING");
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id=UUID_TO_BIN(?)",String.class,extra)).isEqualTo("ACTIVE");
        var first=csrf(sessionCookie(login(csrf(null),"0000000070",password)));
        var second=csrf(sessionCookie(login(csrf(null),"0000000071",password)));
        var firstAttempt=bankPost(first,path+"/enter",Map.of("language","FR"));
        var secondAttempt=bankPost(second,path+"/enter",Map.of("language","AR"));
        assertThat(firstAttempt.getStatusCode().value()).isEqualTo(200);
        assertThat(secondAttempt.getStatusCode().value()).isEqualTo(200);
        for(var response:java.util.List.of(firstAttempt,secondAttempt)) {
            var r=response.getBody();
            assertThat(java.time.Duration.between(java.time.Instant.parse(r.path("startedAt").asText()),java.time.Instant.parse(r.path("expiresAt").asText())).toMinutes()).isEqualTo(60);
        }
        assertThat(bankPost(first,path+"/enter",Map.of("language","FR")).getBody()).isEqualTo(firstAttempt.getBody());
        assertThat(bankPost(manager,path+"/close",null).getStatusCode().value()).isEqualTo(409);
        String firstId=firstAttempt.getBody().path("id").asText();String secondId=secondAttempt.getBody().path("id").asText();
        int year=java.time.LocalDate.now(java.time.ZoneOffset.UTC).getYear();
        jdbc.update("INSERT INTO test_certificate_sequences(issue_year,next_value) VALUES(?,10000) ON DUPLICATE KEY UPDATE next_value=10000",year);
        assertThat(bankPost(first,"/attempts/"+firstId+"/submit",Map.of("confirmed",true)).getStatusCode().value()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT certificate_number FROM test_certificates WHERE attempt_id=UUID_TO_BIN(?)",String.class,firstId)).isEqualTo("ARMP-"+year+"-10000");
        jdbc.update("UPDATE exam_attempts SET expires_at=UTC_TIMESTAMP(6) WHERE id=UUID_TO_BIN(?)",secondId);
        var other=bankPost(manager,"/sessions",Map.of("templateId",modelId,"scheduledAt",java.time.Instant.now().plusSeconds(7200).toString(),"candidateIds",candidates));
        String otherPath="/sessions/"+other.getBody().path("id").asText();
        approveSession(otherPath);bankPost(manager,otherPath+"/start",null);
        assertThat(bankPost(second,otherPath+"/enter",Map.of("language","AR")).getStatusCode().value()).isEqualTo(409);
        finalization.expire(id);
        assertThat(jdbc.queryForObject("SELECT status FROM exam_attempts WHERE id=UUID_TO_BIN(?)",String.class,secondId)).isEqualTo("FINALIZED");
        assertThat(jdbc.queryForObject("SELECT status FROM exam_sessions WHERE id=UUID_TO_BIN(?)",String.class,id)).isEqualTo("RUNNING");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM admin_notifications WHERE target_id=UUID_TO_BIN(?) AND kind='CERTIFICATE_LIMIT'",Integer.class,secondId)).isEqualTo(1);
        jdbc.update("UPDATE test_certificate_sequences SET next_value=100 WHERE issue_year=?",year);
        assertThat(bankPost(manager,path+"/close",null).getBody().path("status").asText()).isEqualTo("COMPLETED");
        assertThat(reportGet(manager,"/admin/notifications").getStatusCode().value()).isEqualTo(403);
    }

    private void verifyReporting(CsrfFixture manager, String modelId, String completedSession, String categoryId,
                                 String password, String attemptId) throws Exception {
        var overview = http.exchange("/api/v1/reports/exams?templateId={id}&level=BEGINNER", HttpMethod.GET,
                new HttpEntity<>(manager.headers()), JsonNode.class, modelId);
        assertThat(overview.getStatusCode().value()).isEqualTo(200);
        assertThat(overview.getBody().size()).isEqualTo(2);
        var total = overview.getBody().get(1);
        assertThat(total.path("level").isNull()).isTrue();
        var counts = total.path("counts");
        assertThat(counts.path("sessions").asInt()).isEqualTo(4);
        assertThat(counts.path("cancelled").asInt()).isEqualTo(3);
        assertThat(counts.path("completed").asInt()).isEqualTo(1);
        assertThat(counts.path("registered").asInt()).isEqualTo(8);
        assertThat(counts.path("absent").asInt()).isEqualTo(1);
        assertThat(counts.path("finalized").asInt()).isEqualTo(1);
        assertThat(counts.path("testCertificates").asInt()).isZero();
        var dashboard = reportGet(manager, "/reports/dashboard");
        assertThat(dashboard.getStatusCode().value()).isEqualTo(200);
        String modelCode = jdbc.queryForObject(
                "SELECT code FROM exam_templates WHERE id = UUID_TO_BIN(?)", String.class, modelId);
        assertThat(dashboard.getBody().path("exams")).anySatisfy(exam -> {
            assertThat(exam.path("code").asText()).isEqualTo(modelCode);
            assertThat(exam.path("passed").asInt() + exam.path("failed").asInt()).isEqualTo(1);
        });
        assertThat(dashboard.getBody().path("questions")).isNotEmpty();
        assertThat(dashboard.getBody().path("questions").size()).isLessThanOrEqualTo(6);
        assertThat(dashboard.getBody().path("activity")).isNotEmpty();
        var sessions = http.exchange("/api/v1/reports/sessions?templateId={id}&status=COMPLETED",
                HttpMethod.GET, new HttpEntity<>(manager.headers()), JsonNode.class, modelId).getBody();
        assertThat(sessions.size()).isEqualTo(1);
        assertThat(sessions.get(0).path("sessionId").asText()).isEqualTo(completedSession);
        var cancelled = http.exchange("/api/v1/reports/results?templateId={id}&attemptStatus=CANCELLED",
                HttpMethod.GET, new HttpEntity<>(manager.headers()), JsonNode.class, modelId);
        assertThat(cancelled.getStatusCode().value()).isEqualTo(200);
        assertThat(cancelled.getBody().size()).isEqualTo(2);
        assertThat(cancelled.getBody().get(0).path("status").asText()).isEqualTo("CANCELLED");
        assertThat(http.exchange("/api/v1/reports/exams?from=2026-11-09&to=2026-11-08", HttpMethod.GET,
                new HttpEntity<>(manager.headers()), JsonNode.class).getStatusCode().value()).isEqualTo(400);

        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'EXPERT', 'reporting-fixture', ?, 'Fixture', 'Local')
                """, passwords.encode(password));
        var expert = csrf(sessionCookie(login(csrf(null), "reporting-fixture", password)));
        assertThat(reportGet(expert, "/reports/dashboard").getStatusCode().value()).isEqualTo(403);
        verifyExports(manager, expert, modelId);
        assertThat(http.exchange("/api/v1/reports/exams", HttpMethod.GET, new HttpEntity<>(expert.headers()),
                JsonNode.class).getStatusCode().value()).isEqualTo(403);
        assertThat(http.exchange("/api/v1/reports/results/" + attemptId, HttpMethod.GET,
                new HttpEntity<>(expert.headers()), JsonNode.class).getStatusCode().value()).isEqualTo(403);
        var bank = http.exchange("/api/v1/reports/question-bank?categoryId={id}", HttpMethod.GET,
                new HttpEntity<>(expert.headers()), JsonNode.class, categoryId);
        assertThat(bank.getStatusCode().value()).isEqualTo(200);
        assertThat(bank.getBody().size()).isEqualTo(1);
        assertThat(bank.getBody().get(0).path("approved").asInt()).isEqualTo(4);
        assertThat(bank.getBody().get(0).path("selections").asInt()).isGreaterThanOrEqualTo(8);
        assertThat(bank.getBody().get(0).size()).isEqualTo(10);
    }

    private void verifyExports(CsrfFixture manager, CsrfFixture expert, String modelId) throws Exception {
        String path = "/api/v1/reports/export?templateId={id}&attemptStatus=CANCELLED&format={format}";
        assertThat(http.exchange(path, HttpMethod.GET, new HttpEntity<>(expert.headers()),
                byte[].class, modelId, "xlsx").getStatusCode().value()).isEqualTo(403);
        var xlsx = http.exchange(path, HttpMethod.GET, new HttpEntity<>(manager.headers()),
                byte[].class, modelId, "xlsx");
        assertThat(xlsx.getStatusCode().value()).isEqualTo(200);
        assertThat(xlsx.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("resultats-armp.xlsx");
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx.getBody()))) {
            var data = book.getSheet("Résultats");
            assertThat(data.getLastRowNum()).isEqualTo(2);
            assertThat(data.getRow(0).getCell(4).getStringCellValue()).isEqualTo("NNI");
            assertThat(data.getRow(1).getCell(6).getCellType()).isEqualTo(org.apache.poi.ss.usermodel.CellType.BLANK);
            assertThat(book.getSheet("Contexte").getRow(1).getCell(0).getStringCellValue()).contains("Manager");
            for(var row:book.getSheet("Contexte")) assertThat(row.getCell(0).getStringCellValue()).doesNotContain(modelId,"CANCELLED","BEGINNER");
        }
        var pdf = http.exchange(path, HttpMethod.GET, new HttpEntity<>(manager.headers()),
                byte[].class, modelId, "pdf");
        assertThat(pdf.getStatusCode().value()).isEqualTo(200);
        assertThat(pdf.getHeaders().getContentType()).isEqualTo(org.springframework.http.MediaType.APPLICATION_PDF);
        try (var document = org.apache.pdfbox.Loader.loadPDF(pdf.getBody())) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
            assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(document))
                    .contains("DE LA COMMANDE PUBLIQUE").doesNotContain("CANCELLED");
        }
        String previewDirectory = System.getProperty("armp.export-visual-dir");
        if (previewDirectory != null) {
            var folder = java.nio.file.Path.of(previewDirectory);
            java.nio.file.Files.write(folder.resolve("p65-results.xlsx"), xlsx.getBody());
            java.nio.file.Files.write(folder.resolve("p65-results.pdf"), pdf.getBody());
        }
    }

    private ResponseEntity<JsonNode> putAnswer(CsrfFixture client, String path, Object body) {
        return http.exchange(path, HttpMethod.PUT, new HttpEntity<>(body, client.headers()), JsonNode.class);
    }

    private ResponseEntity<JsonNode> result(String cookie, String attemptId) {
        return http.exchange("/api/v1/attempts/" + attemptId + "/result", HttpMethod.GET,
                new HttpEntity<>(cookieHeaders(cookie)), JsonNode.class);
    }

    private ResponseEntity<byte[]> certificate(String cookie, String attemptId) {
        return http.exchange("/api/v1/attempts/" + attemptId + "/certificate", HttpMethod.GET,
                new HttpEntity<>(cookieHeaders(cookie)), byte[].class);
    }

    private void verifyCertificateWorkflow(CsrfFixture manager, CsrfFixture candidate, String attemptId,
                                           String number, String password) throws Exception {
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'ADMIN', 'certificate-admin-fixture', ?, 'Fixture', 'Local')
                """, passwords.encode(password));
        try {
            var admin = csrf(sessionCookie(login(csrf(null), "certificate-admin-fixture", password)));
            String exportPath="/api/v1/reports/results/"+attemptId+"/export";
            assertThat(http.exchange(exportPath,HttpMethod.GET,new HttpEntity<>(manager.headers()),byte[].class).getStatusCode().value()).isEqualTo(403);
            var detailPdf=http.exchange(exportPath,HttpMethod.GET,new HttpEntity<>(admin.headers()),byte[].class);
            assertThat(detailPdf.getStatusCode().value()).isEqualTo(200);
            try(var doc=org.apache.pdfbox.Loader.loadPDF(detailPdf.getBody())) {
                assertThat(doc.getNumberOfPages()).isGreaterThanOrEqualTo(1);
                String folder=System.getProperty("armp.export-visual-dir");
                if(folder!=null) {
                    java.nio.file.Files.write(java.nio.file.Path.of(folder,"individual-result.pdf"),detailPdf.getBody());
                    javax.imageio.ImageIO.write(new org.apache.pdfbox.rendering.PDFRenderer(doc).renderImageWithDPI(0,110),"png",java.nio.file.Path.of(folder,"individual-result.png").toFile());
                }
            }

            assertThat(verifyCertificate(candidate, number).getStatusCode().value()).isEqualTo(401);
            var found = verifyCertificate(manager, number);
            assertThat(found.getStatusCode().value()).isEqualTo(200);
            assertThat(found.getBody().size()).isEqualTo(5);
            assertThat(found.getBody().path("authentic").asBoolean()).isTrue();
            assertThat(found.getBody().path("status").asText()).isEqualTo("TEST_ISSUED");
            var revoke = Map.of("number", number, "action", "REVOKE", "reason", "Fixture de révocation");
            assertThat(bankPost(admin, "/certificate-requests", revoke).getStatusCode().value()).isEqualTo(403);
            var proposed = bankPost(manager, "/certificate-requests", revoke);
            assertThat(reportGet(admin, "/reports/approval-queues/admin").getBody()
                    .path("pendingRevocations").asLong()).isEqualTo(1);
            assertThat(proposed.getStatusCode().value()).isEqualTo(201);
            assertThat(bankPost(manager, "/certificate-requests", revoke).getStatusCode().value()).isEqualTo(409);
            String revokePath = "/certificate-requests/" + proposed.getBody().path("id").asText() + "/decision";
            var approve = Map.of("approved", true, "reason", "Décision fictive");
            assertThat(bankPost(manager, revokePath, approve).getStatusCode().value()).isEqualTo(403);
            var decision = bankPost(admin, revokePath, approve);
            assertThat(decision.getStatusCode().value()).isEqualTo(200);
            verifyAuditAccess(admin, manager, decision);
            assertThat(reportGet(admin, "/reports/approval-queues/admin").getBody()
                    .path("pendingRevocations").asLong()).isZero();
            assertThat(bankPost(admin, revokePath, approve).getStatusCode().value()).isEqualTo(409);
            assertThat(verifyCertificate(manager, number).getBody().path("status").asText()).isEqualTo("TEST_REVOKED");
            assertThat(certificate(candidate.cookie(), attemptId).getStatusCode().value()).isEqualTo(404);
            var reinstatement = bankPost(manager, "/certificate-requests",
                    Map.of("number", number, "action", "REINSTATE", "reason", "Fixture de rétablissement"));
            assertThat(reinstatement.getStatusCode().value()).isEqualTo(201);
            String restorePath = "/certificate-requests/" + reinstatement.getBody().path("id").asText() + "/decision";
            assertThat(reportGet(admin, "/reports/approval-queues/admin").getBody()
                    .path("pendingReinstatements").asLong()).isEqualTo(1);
            assertThat(bankPost(admin, restorePath, approve).getStatusCode().value()).isEqualTo(200);
            byte[] original = certificate(candidate.cookie(), attemptId).getBody();
            String originalQr = certificateVerificationPath(number);
            assertThat(http.getForEntity(originalQr, JsonNode.class).getStatusCode().value()).isEqualTo(401);
            assertThat(http.exchange(originalQr, HttpMethod.GET, new HttpEntity<>(manager.headers()), JsonNode.class)
                    .getBody().path("status").asText()).isEqualTo("TEST_ISSUED");
            String editPath = "/certificates/" + number + "/corrections";
            var correction = Map.of("expectedVersion", 1, "holderName", "Fixture corrigée",
                    "reason", "Correction fictive");
            assertThat(bankPost(admin, editPath, correction).getStatusCode().value()).isEqualTo(403);
            jdbc.update("UPDATE users SET birth_place='AUTRE LIEU FIXTURE' WHERE id=(SELECT candidate_id FROM exam_attempts WHERE id=UUID_TO_BIN(?))",attemptId);
            var corrected = bankPost(manager, editPath, correction);
            assertThat(corrected.getStatusCode().value()).isEqualTo(200);
            assertThat(jdbc.queryForObject("SELECT holder_birth_place FROM test_certificates WHERE attempt_id=UUID_TO_BIN(?)",String.class,attemptId)).isEqualTo("LIEU FIXTURE");
            assertThat(corrected.getBody().path("number").asText()).isEqualTo(number);
            assertThat(corrected.getBody().path("version").asInt()).isEqualTo(2);
            assertThat(bankPost(manager, editPath, correction).getStatusCode().value()).isEqualTo(409);
            assertThat(jdbc.queryForObject("""
                    SELECT pdf FROM test_certificate_replaced_versions
                    WHERE attempt_id = UUID_TO_BIN(?) AND version_no = 1
                    """, byte[].class, attemptId)).isEqualTo(original);
            var old = http.exchange("/api/v1/certificates/verify?number={number}&version=1", HttpMethod.GET,
                    new HttpEntity<>(manager.headers()), JsonNode.class, number).getBody();
            assertThat(old.path("status").asText()).isEqualTo("TEST_REPLACED");
            assertThat(old.path("authentic").asBoolean()).isFalse();
            assertThat(http.exchange(originalQr, HttpMethod.GET, new HttpEntity<>(manager.headers()), JsonNode.class)
                    .getBody()).isEqualTo(old);
            assertThat(verifyCertificate(manager, number).getBody().path("holderName").asText())
                    .isEqualTo("Fixture corrigée");
            assertThat(http.exchange("/api/v1/certificates/{number}/reprint", HttpMethod.GET,
                    new HttpEntity<>(admin.headers()), byte[].class, number).getStatusCode().value()).isEqualTo(403);
            var reprint = http.exchange("/api/v1/certificates/{number}/reprint", HttpMethod.GET,
                    new HttpEntity<>(manager.headers()), byte[].class, number);
            assertThat(reprint.getStatusCode().value()).isEqualTo(200);
            assertThat(reprint.getHeaders().getFirst("X-Certificate-Version")).isEqualTo("2");
            assertThat(certificate(candidate.cookie(), attemptId).getBody()).isEqualTo(reprint.getBody());
            String newQr = certificateVerificationPath(number);
            assertThat(newQr).isNotEqualTo(originalQr);
            assertThat(http.exchange(newQr, HttpMethod.GET, new HttpEntity<>(manager.headers()), JsonNode.class)
                    .getBody()).isEqualTo(verifyCertificate(manager, number).getBody());
            try (var document = org.apache.pdfbox.Loader.loadPDF(reprint.getBody())) {
                assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(document))
                        .contains(number).doesNotContain("TEST", "UTC", "Version :");
            }
            String visualFixture = System.getProperty("armp.pdf-visual-fixture");
            if (visualFixture != null) {
                java.nio.file.Files.write(java.nio.file.Path.of(visualFixture), reprint.getBody());
            }
        } finally {
            // Release the unique Admin slot while preserving the decision references in the test database.
            jdbc.update("UPDATE users SET role = 'MANAGER' WHERE staff_username = 'certificate-admin-fixture'");
        }
    }

    private String certificateVerificationPath(String number) {
        return "/api/v1/certificates/verify?token="+jdbc.queryForObject("SELECT BIN_TO_UUID(qr_token) FROM test_certificates WHERE certificate_number=?",String.class,number);
    }

    private void verifyAuditAccess(CsrfFixture admin, CsrfFixture manager, ResponseEntity<JsonNode> decision)
            throws java.io.IOException {
        String activity = "/reports/activity";
        assertThat(reportGet(manager, activity).getStatusCode().value()).isEqualTo(403);
        assertThat(reportGet(admin, activity + "?from=2026-01-01&to=2026-01-01").getStatusCode().value()).isEqualTo(400);
        assertThat(reportGet(admin, activity + "?to=2000-01-01").getBody().isEmpty()).isTrue();
        var totals = reportGet(admin, activity + "?from=2000-01-01");
        assertThat(totals.getStatusCode().value()).isEqualTo(200);
        assertThat(totals.getBody()).anySatisfy(count -> {
            assertThat(count.path("action").asText()).isEqualTo("CERTIFICATE_REQUEST_APPROVED");
            assertThat(count.path("total").asLong()).isEqualTo(1);
            assertThat(count.size()).isEqualTo(2);
        });
        String path = "/api/v1/audit-events?action=CERTIFICATE_REQUEST_APPROVED&limit=1";
        assertThat(http.exchange(path, HttpMethod.GET, new HttpEntity<>(manager.headers()), JsonNode.class)
                .getStatusCode().value()).isEqualTo(403);
        var response = http.exchange(path, HttpMethod.GET, new HttpEntity<>(admin.headers()), JsonNode.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        var event = response.getBody().get(0);
        assertThat(event.path("targetId")).isEqualTo(decision.getBody().path("id"));
        assertThat(event.path("actorId")).isEqualTo(decision.getBody().path("decidedBy"));
        assertThat(event.path("requestId").asText()).isEqualTo(decision.getHeaders().getFirst("X-Request-Id"));
        assertThat(event.path("detailCode").asText()).isEqualTo("REVOKE");
        long eventId = event.path("id").asLong();
        assertThatThrownBy(() -> jdbc.update("UPDATE audit_events SET detail_code = NULL WHERE id = ?", eventId))
                .hasStackTraceContaining("Audit events are append-only");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_events WHERE id = ?", eventId))
                .hasStackTraceContaining("Audit events are append-only");
        var previous = http.exchange(path + "&before=" + eventId, HttpMethod.GET,
                new HttpEntity<>(admin.headers()), JsonNode.class).getBody();
        assertThat(previous.isEmpty()).isTrue();
        verifyAuditExport(admin, manager, event);
    }

    private void verifyAuditExport(CsrfFixture admin, CsrfFixture manager, JsonNode event) throws java.io.IOException {
        String base = "/api/v1/audit-events/export?ids=";
        long id = event.path("id").asLong();
        assertThat(http.getForEntity(base + id, byte[].class).getStatusCode().value()).isEqualTo(401);
        assertThat(reportGet(manager, "/audit-events/export?ids=" + id).getStatusCode().value()).isEqualTo(403);
        assertThat(reportGet(admin, "/audit-events/export?ids=" + id + "," + id).getStatusCode().value()).isEqualTo(400);
        assertThat(reportGet(admin, "/audit-events/export?ids=" + Long.MAX_VALUE).getStatusCode().value()).isEqualTo(404);
        var earlier = reportGet(admin, "/audit-events?before=" + id + "&limit=1").getBody().get(0);
        var response = http.exchange(base + earlier.path("id").asLong() + "," + id, HttpMethod.GET,
                new HttpEntity<>(admin.headers()), byte[].class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getCacheControl()).contains("no-store");
        assertThat(response.getHeaders().getContentDisposition().getFilename()).isEqualTo("journal-audit-armp.xlsx");
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                new java.io.ByteArrayInputStream(response.getBody()))) {
            var sheet = book.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(2);
            var row = sheet.getRow(1);
            assertThat(row.getCell(0).getStringCellValue()).isEqualTo(Long.toString(id));
            assertThat(row.getCell(2).getStringCellValue()).isEqualTo("Demande relative à un certificat approuvée");
            assertThat(row.getCell(7).getStringCellValue()).isEqualTo(event.path("requestId").asText());
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo(earlier.path("id").asText());
        }
    }

    private ResponseEntity<JsonNode> reportGet(CsrfFixture client, String path) {
        return http.exchange("/api/v1" + path, HttpMethod.GET, new HttpEntity<>(client.headers()), JsonNode.class);
    }

    private ResponseEntity<JsonNode> verifyCertificate(CsrfFixture client, String number) {
        return http.exchange("/api/v1/certificates/verify?number={number}", HttpMethod.GET,
                new HttpEntity<>(client.headers()), JsonNode.class, number);
    }

    @Test
    void templateWorkflowRequiresAdminAndInvalidatesAnActiveRevision() {
        String password = UUID.randomUUID().toString();
        for (String role : java.util.List.of("ADMIN", "MANAGER")) {
            jdbc.update("""
                    INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                    VALUES (UUID_TO_BIN(UUID()), ?, ?, ?, 'Fixture', 'Template')
                    """, role, "template-" + role, passwords.encode(password));
        }
        try {
            var manager = csrf(sessionCookie(login(csrf(null), "template-MANAGER", password)));
            var admin = csrf(sessionCookie(login(csrf(null), "template-ADMIN", password)));
            var parameters = Map.of("title", "TEMPLATE_FIXTURE", "level", "BEGINNER");
            var request = Map.of("code", "template-fixture", "parameters", parameters);
            assertThat(bankPost(admin, "/exam-templates", request).getStatusCode().value()).isEqualTo(403);
            var draft = bankPost(manager, "/exam-templates", request);
            assertThat(draft.getStatusCode().value()).isEqualTo(201);
            assertThat(draft.getBody().path("questionCount").asInt()).isEqualTo(80);
            assertThat(draft.getBody().path("durationMinutes").asInt()).isEqualTo(60);
            assertThat(draft.getBody().path("passThreshold").decimalValue()).isEqualByComparingTo("50.00");
            String path = "/exam-templates/" + draft.getBody().path("templateId").asText()
                    + "/versions/" + draft.getBody().path("id").asText();
            assertThat(bankPost(admin, path + "/activate", null).getStatusCode().value()).isEqualTo(403);
            String queue = "/reports/approval-queues/admin";
            long submitted = reportGet(admin, queue).getBody().path("submittedTemplates").asLong();
            assertThat(bankPost(manager, path + "/submit", null).getStatusCode().value()).isEqualTo(200);
            assertThat(reportGet(admin, queue).getBody().path("submittedTemplates").asLong()).isEqualTo(submitted + 1);
            assertThat(reportGet(manager, queue).getStatusCode().value()).isEqualTo(403);
            assertThat(bankPost(manager, path + "/approve", null).getStatusCode().value()).isEqualTo(403);
            assertThat(bankPost(admin, path + "/approve", null).getStatusCode().value()).isEqualTo(200);
            assertThat(reportGet(admin, queue).getBody().path("submittedTemplates").asLong()).isEqualTo(submitted);
            assertThat(bankPost(manager, path + "/activate", null).getBody().path("status").asText()).isEqualTo("ACTIVE");
            String automatic=jdbc.queryForObject("SELECT BIN_TO_UUID(id) FROM exam_sessions WHERE template_version_id=UUID_TO_BIN(?)",String.class,draft.getBody().path("id").asText());
            assertThat(jdbc.queryForObject("SELECT title FROM exam_sessions WHERE id=UUID_TO_BIN(?)",String.class,automatic)).isEqualTo("Session TEMPLATE_FIXTURE");
            assertThat(bankPost(manager,path+"/activate",null).getStatusCode().value()).isEqualTo(409);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM exam_sessions WHERE template_version_id=UUID_TO_BIN(?)",Integer.class,draft.getBody().path("id").asText())).isEqualTo(1);
            var revised = bankPost(manager, path + "/revise", parameters);
            assertThat(revised.getStatusCode().value()).isEqualTo(201);
            assertThat(revised.getBody().path("versionNo").asInt()).isEqualTo(2);
            assertThat(revised.getBody().path("status").asText()).isEqualTo("DRAFT");
            assertThat(bankPost(manager, path + "/revise", parameters).getStatusCode().value()).isEqualTo(409);
            assertThat(jdbc.queryForList("""
                    SELECT v.status FROM exam_template_versions v JOIN exam_templates t ON t.id = v.template_id
                    WHERE t.created_by IN (SELECT id FROM users WHERE username='template-MANAGER') ORDER BY v.version_no
                    """, String.class)).containsExactly("SUPERSEDED", "DRAFT");
        } finally {
            jdbc.update("DELETE FROM exam_sessions WHERE created_by IN (SELECT id FROM users WHERE username='template-MANAGER')");
            jdbc.update("""
                    DELETE v FROM exam_template_versions v JOIN exam_templates t ON t.id = v.template_id
                    WHERE t.created_by IN (SELECT id FROM users WHERE username='template-MANAGER')
                    """);
            jdbc.update("DELETE FROM exam_templates WHERE created_by IN (SELECT id FROM users WHERE username='template-MANAGER')");
            jdbc.update("DELETE FROM users WHERE staff_username IN ('template-ADMIN', 'template-MANAGER')");
        }
    }

    @Test
    void previewsAndImportsOnlyValidRowsAndReplaysTheSameReport() throws Exception {
        String secret = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'EXPERT', 'import-fixture', ?, 'Fixture', 'Import')
                """, passwords.encode(secret));
        var expert = csrf(sessionCookie(login(csrf(null), "import-fixture", secret)));
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'MANAGER', 'import-report-fixture', ?, 'Fixture', 'Import')
                """, passwords.encode(secret));
        var manager = csrf(sessionCookie(login(csrf(null), "import-report-fixture", secret)));
        String activity = "/reports/pedagogical-activity";
        var before = reportGet(manager, activity).getBody();
        var category = bankPost(expert, "/categories",
                Map.of("code", "import-fixture", "nameFr", "FR_FIXTURE", "nameAr", "AR_FIXTURE"));
        assertThat(category.getStatusCode().value()).isEqualTo(201);
        var template = http.exchange("/api/v1/question-imports/template", HttpMethod.GET,
                new HttpEntity<>(expert.headers()), byte[].class);
        assertThat(template.getStatusCode().value()).isEqualTo(200);
        byte[] file;
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                new java.io.ByteArrayInputStream(template.getBody()));
                var output = new java.io.ByteArrayOutputStream()) {
            var sheet = book.getSheet("Questions_Bilingues");
            for (int line = 1; line <= 200; line++) {
                var row = sheet.createRow(line);
                var values = java.util.List.of("import-fixture-" + line, "import-fixture",
                        "FR_FIXTURE_" + line, "AR_FIXTURE_" + line,
                        "A_FR", "A_AR", "B_FR", "B_AR", "C_FR", "C_AR", "D_FR", "D_AR", "A", "");
                for (int column = 0; column < values.size(); column++) {
                    row.createCell(column).setCellValue(values.get(column));
                }
                if (line > 195) row.getCell(4).setCellFormula("1+1");
            }
            book.write(output);
            file = output.toByteArray();
        }

        var preview = upload(expert, "/preview", file);
        assertThat(preview.getStatusCode().value()).isEqualTo(200);
        assertThat(preview.getBody().path("accepted").asInt()).isEqualTo(195);
        assertThat(preview.getBody().path("rejected").asInt()).isEqualTo(5);
        assertThat(preview.getBody().path("lines").get(195).path("reason").asText()).isEqualTo("FORMULA");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM questions WHERE external_code LIKE 'import-fixture-%'",
                Integer.class)).isZero();
        String path = "/" + preview.getBody().path("id").asText();
        assertThat(upload(expert, path + "/commit", template.getBody()).getStatusCode().value()).isEqualTo(409);
        var imported = upload(expert, path + "/commit", file);
        assertThat(imported.getStatusCode().value()).isEqualTo(200);
        assertThat(imported.getBody().path("phase").asText()).isEqualTo("COMMITTED");
        assertThat(imported.getBody().path("accepted").asInt()).isEqualTo(195);
        assertThat(upload(expert, path + "/commit", file).getBody()).isEqualTo(imported.getBody());
        var response = reportGet(manager, activity);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        var after = response.getBody();
        assertThat(after.size()).isEqualTo(9);
        assertThat(after.path("questionsCreated").asLong()).isEqualTo(before.path("questionsCreated").asLong() + 195);
        assertThat(after.path("importsCommitted").asLong()).isEqualTo(before.path("importsCommitted").asLong() + 1);
        assertThat(after.path("rowsAccepted").asLong()).isEqualTo(before.path("rowsAccepted").asLong() + 195);
        assertThat(after.path("rowsIgnored")).isEqualTo(before.path("rowsIgnored"));
        assertThat(after.path("rowsRejected").asLong()).isEqualTo(before.path("rowsRejected").asLong() + 5);
        assertThat(reportGet(manager, activity + "?to=2000-01-01").getBody().path("importsCommitted").asLong())
                .isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM audit_events WHERE action = 'QUESTION_IMPORT_COMMITTED'
                    AND target_id = UUID_TO_BIN(?)
                """, Integer.class, preview.getBody().path("id").asText())).isEqualTo(1);
        var report = http.exchange("/api/v1/question-imports" + path + "/report", HttpMethod.GET,
                new HttpEntity<>(expert.headers()), JsonNode.class);
        assertThat(report.getBody()).isEqualTo(imported.getBody());
        assertThat(jdbc.queryForList("""
                SELECT v.status FROM question_versions v JOIN questions q ON q.id = v.question_id
                WHERE q.external_code LIKE 'import-fixture-%'
                """, String.class)).hasSize(195).containsOnly("DRAFT");
        var otherLevel=upload(expert,"/preview",file,"INTERMEDIATE");
        assertThat(otherLevel.getBody().path("accepted").asInt()).isEqualTo(195);
        var importedOther=upload(expert,"/"+otherLevel.getBody().path("id").asText()+"/commit",file,"INTERMEDIATE");
        assertThat(importedOther.getBody().path("accepted").asInt()).isEqualTo(195);
        assertThat(upload(expert,"/preview",file,"INTERMEDIATE").getBody().path("accepted").asInt()).isZero();

    }

    private void verifyReactivationAlert(CsrfFixture manager,String candidate) {
        String username="notice-"+UUID.randomUUID();String password=UUID.randomUUID().toString();
        jdbc.update("INSERT INTO users(id,role,staff_username,password_hash,first_name,last_name) VALUES(UUID_TO_BIN(UUID()),'ADMIN',?,?,'FIXTURE','ADMIN')",username,passwords.encode(password));
        try {
            var admin=csrf(sessionCookie(login(csrf(null),username,password)));
            var notices=reportGet(admin,"/admin/notifications");
            assertThat(notices.getStatusCode().value()).isEqualTo(200);
            long notice=jdbc.queryForObject("SELECT MAX(id) FROM admin_notifications WHERE kind='CANDIDATE_REACTIVATION_REQUEST' AND target_id=UUID_TO_BIN(?)",Long.class,candidate);
            assertThat(notices.getBody()).anySatisfy(n->assertThat(n.path("id").asLong()).isEqualTo(notice));
            assertThat(bankPost(manager,"/admin/notifications/"+notice+"/decision",Map.of("approved",true)).getStatusCode().value()).isEqualTo(403);
            assertThat(bankPost(admin,"/admin/notifications/"+notice+"/decision",Map.of("approved",true)).getStatusCode().value()).isEqualTo(200);
            assertThat(bankPost(admin,"/admin/notifications/"+notice+"/decision",Map.of("approved",true)).getStatusCode().value()).isEqualTo(409);
            assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id=UUID_TO_BIN(?)",String.class,candidate)).isEqualTo("ACTIVE");
            assertThat(jdbc.queryForObject("SELECT pending_password_hash FROM admin_notifications WHERE id=?",String.class,notice)).isNull();
            assertThat(bankPost(admin,"/admin/notifications/"+notice+"/read",null).getStatusCode().value()).isEqualTo(200);
            assertThat(jdbc.queryForObject("SELECT read_at IS NOT NULL FROM admin_notifications WHERE id=?",Boolean.class,notice)).isTrue();
            assertThat(reportGet(manager,"/admin/notifications").getStatusCode().value()).isEqualTo(403);
        } finally {jdbc.update("UPDATE users SET role='MANAGER' WHERE staff_username=?",username);}
    }

    private void approveSession(String path) {
        String username="approval-"+UUID.randomUUID();String password=UUID.randomUUID().toString();
        jdbc.update("INSERT INTO users(id,role,staff_username,password_hash,first_name,last_name) VALUES(UUID_TO_BIN(UUID()),'ADMIN',?,?, 'FIXTURE','ADMIN')",username,passwords.encode(password));
        try {
            var admin=csrf(sessionCookie(login(csrf(null),username,password)));
            assertThat(bankPost(admin,path+"/start",null).getStatusCode().value()).isEqualTo(403);
            assertThat(bankPost(admin,path+"/approve",null).getStatusCode().value()).isEqualTo(200);
            assertThat(bankPost(admin,path+"/approve",null).getBody().path("approved").asBoolean()).isTrue();
        } finally {jdbc.update("UPDATE users SET role='MANAGER' WHERE staff_username=?",username);}
    }

    private ResponseEntity<JsonNode> upload(CsrfFixture expert, String path, byte[] bytes) {return upload(expert,path,bytes,"BEGINNER");}
    private ResponseEntity<JsonNode> upload(CsrfFixture expert, String path, byte[] bytes, String level) {
        var body = new org.springframework.util.LinkedMultiValueMap<String, Object>();
        body.add("level", level);
        body.add("file", new org.springframework.core.io.ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return "fixture.xlsx";
            }
        });
        var headers = expert.headers();
        headers.setContentType(org.springframework.http.MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity("/api/v1/question-imports" + path, new HttpEntity<>(body, headers), JsonNode.class);
    }

    @Test
    @Transactional
    void requiresCompleteVersionsAndPreservesApprovedHistory() {
        insertAccount("EXPERT", "question-author-fixture", null);
        insertAccount("MANAGER", "question-reviewer-fixture", null);
        jdbc.update("""
                INSERT INTO question_categories (id, code, name_fr, name_ar)
                VALUES (UUID_TO_BIN(UUID()), 'fixture', 'FR_FIXTURE', 'AR_FIXTURE')
                """);
        jdbc.update("""
                INSERT INTO questions (id, external_code, created_by)
                SELECT UUID_TO_BIN(UUID()), 'fixture', id FROM users WHERE username = 'question-author-fixture'
                """);
        assertThatThrownBy(() -> insertVersion(1, "\t", "A")).hasStackTraceContaining("ck_version_text");
        assertThatThrownBy(() -> insertVersion(1, "AR_FIXTURE", "E")).hasStackTraceContaining("ck_version_correct_code");
        insertVersion(1, "AR_FIXTURE", "A");
        assertThatThrownBy(() -> insertVersion(1, "AR_FIXTURE", "B")).hasStackTraceContaining("uq_question_version");
        jdbc.update("""
                UPDATE question_versions SET status = 'APPROVED', approved_at = UTC_TIMESTAMP(6),
                    approved_by = (SELECT id FROM users WHERE username = 'question-reviewer-fixture')
                WHERE created_by = (SELECT id FROM users WHERE username = 'question-author-fixture')
                """);
        assertThatThrownBy(() -> jdbc.update("UPDATE question_versions SET prompt_fr = 'fr_fixture'"))
                .hasStackTraceContaining("Published question versions are immutable");
        jdbc.update("""
                UPDATE question_versions SET status = 'ARCHIVED'
                WHERE created_by = (SELECT id FROM users WHERE username = 'question-author-fixture')
                """);
        assertThatThrownBy(() -> jdbc.update("UPDATE question_versions SET status = 'DRAFT'"))
                .hasStackTraceContaining("Published question versions are immutable");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM question_versions"))
                .hasStackTraceContaining("Published question versions cannot be deleted");
        insertVersion(2, "AR_FIXTURE", "B");
        assertThat(jdbc.queryForList("""
                SELECT status FROM question_versions
                WHERE created_by = (SELECT id FROM users WHERE username = 'question-author-fixture')
                ORDER BY version_no
                """, String.class))
                .containsExactly("ARCHIVED", "DRAFT");
    }

    private void insertVersion(int number, String arabicFieldFixture, String correctCode) {
        jdbc.update("""
                INSERT INTO question_versions (
                    id, question_id, version_no, category_id, level, prompt_fr, prompt_ar,
                    option_a_fr, option_a_ar, option_b_fr, option_b_ar,
                    option_c_fr, option_c_ar, option_d_fr, option_d_ar, correct_code, created_by
                )
                SELECT UUID_TO_BIN(UUID()), q.id, ?, c.id, 'BEGINNER', 'FR_FIXTURE', ?,
                    'A_FR', 'A_AR', 'B_FR', 'B_AR', 'C_FR', 'C_AR', 'D_FR', 'D_AR', ?, q.created_by
                FROM questions q JOIN question_categories c ON c.code = 'fixture'
                WHERE q.external_code = 'fixture'
                """, number, arabicFieldFixture, correctCode);
    }

    private ResponseEntity<JsonNode> manage(CsrfFixture client, String path, Object body) {
        return http.postForEntity("/api/v1/users" + path, new HttpEntity<>(body, client.headers()), JsonNode.class);
    }

    private void insertLoginCandidate(String nni, String password) {
        jdbc.update("""
                INSERT INTO users (id, role, nni, password_hash, first_name, last_name)
                VALUES (UUID_TO_BIN(UUID()), 'CANDIDATE', ?, ?, 'Fixture', 'P1')
                """, nni, passwords.encode(password));
    }

    private ResponseEntity<Void> login(CsrfFixture client, String username, String password) {
        return http.postForEntity("/api/v1/auth/login",
                new HttpEntity<>(Map.of("username", username, "password", password), client.headers()), Void.class);
    }

    private ResponseEntity<JsonNode> me(String cookie) {
        return http.exchange("/api/v1/auth/me", HttpMethod.GET, new HttpEntity<>(cookieHeaders(cookie)), JsonNode.class);
    }

    private CsrfFixture csrf(String cookie) {
        var result = http.exchange("/api/v1/auth/csrf", HttpMethod.GET,
                new HttpEntity<>(cookieHeaders(cookie)), JsonNode.class);
        assertThat(result.getStatusCode().value()).isEqualTo(200);
        return new CsrfFixture(cookie == null ? sessionCookie(result) : cookie, result.getBody().path("token").asText());
    }

    private static String sessionCookie(ResponseEntity<?> response) {
        return response.getHeaders().getFirst(HttpHeaders.SET_COOKIE).split(";", 2)[0];
    }

    private static HttpHeaders cookieHeaders(String cookie) {
        var headers = new HttpHeaders();
        if (cookie != null) {
            headers.set(HttpHeaders.COOKIE, cookie);
        }
        return headers;
    }

    private record CsrfFixture(String cookie, String token) {
        HttpHeaders headers() {
            var headers = cookieHeaders(cookie);
            headers.set("X-CSRF-TOKEN", token);
            return headers;
        }
    }

    private void assertInvalidAccount(String role, String username, String phone, String constraint) {
        assertThatThrownBy(() -> insertAccount(role, username, phone))
                .hasRootCauseInstanceOf(java.sql.SQLException.class)
                .hasStackTraceContaining(constraint);
    }

    private void insertAccount(String role, String username, String phone) {
        jdbc.update("""
                INSERT INTO users (id, role, staff_username, nni, password_hash, first_name, last_name, phone)
                VALUES (UUID_TO_BIN(UUID()), ?, ?, ?, 'schema-test-placeholder', 'Fixture', 'P1', ?)
                """, role, role.equals("CANDIDATE") ? null : username,
                role.equals("CANDIDATE") ? username : null, phone);
    }
}
