package mr.armp.certification.certificates;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
class TestCertificateController {
    private final TestCertificateWorkflow workflow;

    TestCertificateController(TestCertificateWorkflow workflow) {
        this.workflow = workflow;
    }

    @GetMapping("/certificates/verify")
    TestCertificateWorkflow.Verification verify(@RequestParam(required = false) String number,
                                                @RequestParam(required = false) Integer version,
                                                @RequestParam(required = false) UUID token) {
        if (token != null) {
            if (number != null || version != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            return workflow.verifyToken(token);
        }
        if (number == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return workflow.verify(number, version);
    }

    @GetMapping("/certificates/{number}/reprint")
    ResponseEntity<byte[]> reprint(@PathVariable String number) {
        var current = workflow.reprint(number);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + number + ".pdf")
                .header("X-Certificate-Version", Integer.toString(current.version()))
                .body(current.pdf());
    }

    @PostMapping("/certificates/{number}/corrections")
    TestCertificateWorkflow.Revision correct(@AuthenticationPrincipal(expression = "id") String manager,
                                             @PathVariable String number, @RequestBody Correction input) {
        return workflow.correct(manager, number, input.expectedVersion(), input.holderName(), input.reason());
    }

    @PostMapping("/certificate-requests")
    @ResponseStatus(HttpStatus.CREATED)
    TestCertificateWorkflow.Request propose(@AuthenticationPrincipal(expression = "id") String manager,
                                             @RequestBody Proposal input) {
        return workflow.propose(manager, input.number(), input.action(), input.reason());
    }

    @GetMapping("/certificate-requests")
    List<TestCertificateWorkflow.Request> pending(@RequestParam(defaultValue = "0") int page) {
        return workflow.pending(page);
    }

    @GetMapping("/certificate-requests/{id}")
    TestCertificateWorkflow.Request read(@PathVariable UUID id) {
        return workflow.read(id.toString());
    }

    @PostMapping("/certificate-requests/{id}/decision")
    TestCertificateWorkflow.Request decide(@AuthenticationPrincipal(expression = "id") String admin,
                                            @PathVariable UUID id, @RequestBody Decision input) {
        if (input.approved() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return workflow.decide(admin, id.toString(), input.approved(), input.reason());
    }

    record Proposal(String number, TestCertificateWorkflow.Action action, String reason) {}
    record Decision(Boolean approved, String reason) {}
    record Correction(Integer expectedVersion, String holderName, String reason) {}
}
