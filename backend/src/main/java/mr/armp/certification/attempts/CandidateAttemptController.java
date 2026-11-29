package mr.armp.certification.attempts;

import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/attempts")
class CandidateAttemptController {
    private final AttemptConnectivity connectivity;
    private final CandidateAttempt attempts;
    private final AttemptFinalization finalization;

    CandidateAttemptController(CandidateAttempt attempts, AttemptFinalization finalization,AttemptConnectivity connectivity) {
        this.attempts = attempts;
        this.connectivity=connectivity;
        this.finalization = finalization;
    }

    @PostMapping("/{attemptId}/heartbeat")
    AttemptConnectivity.Pulse pulse(@PathVariable UUID attemptId,@AuthenticationPrincipal(expression="id") String candidate,@AuthenticationPrincipal(expression="generation") String generation){return connectivity.pulse(attemptId.toString(),candidate,generation,false);}
    @PostMapping("/{attemptId}/network-incident")
    AttemptConnectivity.Pulse incident(@PathVariable UUID attemptId,@AuthenticationPrincipal(expression="id") String candidate,@AuthenticationPrincipal(expression="generation") String generation){return connectivity.pulse(attemptId.toString(),candidate,generation,true);}

    @GetMapping("/me/current")
    CandidateAttempt.View current(@AuthenticationPrincipal(expression = "id") String candidate,
                                  @AuthenticationPrincipal(expression = "generation") String generation) {
        return attempts.current(candidate, generation);
    }

    @PutMapping("/{attemptId}/answers/{questionVersionId}")
    CandidateAttempt.Saved save(@PathVariable UUID attemptId, @PathVariable UUID questionVersionId,
                                @AuthenticationPrincipal(expression = "id") String candidate,
                                @AuthenticationPrincipal(expression = "generation") String generation,
                                @RequestBody Answer answer) {
        return attempts.save(attemptId.toString(), questionVersionId.toString(), candidate, generation,
                answer.selectedCode(), answer.clientRevision());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail failure(ResponseStatusException failure) {
        return failure.getBody();
    }

    @PostMapping("/{attemptId}/submit")
    AttemptFinalization.Receipt submit(@PathVariable UUID attemptId,
                                       @AuthenticationPrincipal(expression = "id") String candidate,
                                       @AuthenticationPrincipal(expression = "generation") String generation,
                                       @RequestBody Confirmation confirmation) {
        if (!Boolean.TRUE.equals(confirmation.confirmed())) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        }
        return finalization.submit(attemptId.toString(), candidate, generation);
    }

    record Answer(@JsonProperty(required = true) String selectedCode, Long clientRevision) {}
    record Confirmation(Boolean confirmed) {}
}
