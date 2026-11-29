package mr.armp.certification.sessions;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/sessions")
class SessionController {
    private final SessionScheduling sessions;
    private final SessionLaunch launch;

    SessionController(SessionScheduling sessions, SessionLaunch launch) {
        this.sessions = sessions;
        this.launch = launch;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SessionScheduling.Session schedule(@AuthenticationPrincipal(expression = "id") String manager,
                                       @RequestBody SessionScheduling.Schedule input) {
        return sessions.schedule(manager, input);
    }

    @PostMapping("/{id}/candidates")
    SessionScheduling.Session enroll(@PathVariable UUID id,@AuthenticationPrincipal(expression="id") String manager,@RequestBody Enrollment input) {
        return sessions.enroll(id.toString(),manager,input.candidateIds());
    }
    record Enrollment(java.util.List<UUID> candidateIds) {}

    @GetMapping("/{id}")
    SessionScheduling.Session read(@PathVariable UUID id) {
        return sessions.read(id.toString());
    }

    @PostMapping("/{id}/approve")
    SessionScheduling.Session approve(@PathVariable UUID id,@AuthenticationPrincipal(expression="id") String admin) {
        launch.approve(id.toString(),admin);return sessions.read(id.toString());
    }

    @PostMapping("/{id}/start")
    SessionLaunch.Timing start(@PathVariable UUID id, @AuthenticationPrincipal(expression = "id") String manager) {
        return launch.start(id.toString(), manager);
    }

    @PostMapping("/{id}/close")
    SessionScheduling.Session close(@PathVariable UUID id, @AuthenticationPrincipal(expression="id") String manager) {
        launch.close(id.toString(),manager); return sessions.read(id.toString());
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, @AuthenticationPrincipal(expression = "id") String manager,
                @RequestBody Incident input) {
        launch.cancel(id.toString(), manager, input.reason());
    }

    @PostMapping("/{id}/late-admissions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void admit(@PathVariable UUID id, @AuthenticationPrincipal(expression = "id") String manager,
               @RequestBody Admission input) {
        if (input.candidateId() == null || input.admitted() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        launch.admit(id.toString(), input.candidateId().toString(), manager, input.admitted());
    }

    @PostMapping("/{id}/ready")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void ready(@PathVariable UUID id, @AuthenticationPrincipal(expression = "id") String candidate,
               @AuthenticationPrincipal(expression = "generation") String generation, @RequestBody Language input) {
        launch.ready(id.toString(), candidate, generation, input.language());
    }

    @PostMapping("/{id}/enter")
    SessionLaunch.Attempt enter(@PathVariable UUID id, @AuthenticationPrincipal(expression = "id") String candidate,
                                @AuthenticationPrincipal(expression = "generation") String generation,
                                @RequestBody Language input) {
        return launch.enter(id.toString(), candidate, generation, input.language());
    }

    @GetMapping("/{id}/my-attempt")
    SessionLaunch.Attempt attempt(@PathVariable UUID id, @AuthenticationPrincipal(expression = "id") String candidate) {
        return launch.attempt(id.toString(), candidate);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail sessionError(ResponseStatusException failure) {
        return failure.getBody();
    }

    record Admission(UUID candidateId, Boolean admitted) {}
    record Incident(String reason) {}
    record Language(String language) {}
}
