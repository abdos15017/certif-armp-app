package mr.armp.certification.examtemplates;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exam-templates")
class ExamTemplateController {
    private final ExamTemplates templates;

    ExamTemplateController(ExamTemplates templates) {
        this.templates = templates;
    }

    @GetMapping
    List<ExamTemplates.Summary> list(@RequestParam(defaultValue = "0") int page) {
        return templates.list(page);
    }

    @GetMapping("/versions/{versionId}")
    ExamTemplates.Version read(@PathVariable UUID versionId) {
        return templates.read(versionId.toString());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ExamTemplates.Version create(@AuthenticationPrincipal(expression = "id") String actor,
                                 @RequestBody Creation input) {
        return templates.create(actor, input.code(), input.parameters());
    }

    @PostMapping("/{id}/versions/{versionId}/revise")
    @ResponseStatus(HttpStatus.CREATED)
    ExamTemplates.Version revise(@AuthenticationPrincipal(expression = "id") String actor,
                                 @PathVariable UUID id, @PathVariable UUID versionId,
                                 @RequestBody ExamTemplates.Parameters input) {
        return templates.revise(actor, id.toString(), versionId.toString(), input);
    }

    @PostMapping("/{id}/versions/{versionId}/submit")
    ExamTemplates.Version submit(@AuthenticationPrincipal(expression = "id") String actor,
                                 @PathVariable UUID id, @PathVariable UUID versionId) {
        return templates.transition(actor, id.toString(), versionId.toString(), ExamTemplates.Decision.SUBMIT);
    }

    @PostMapping("/{id}/versions/{versionId}/approve")
    ExamTemplates.Version approve(@AuthenticationPrincipal(expression = "id") String actor,
                                  @PathVariable UUID id, @PathVariable UUID versionId) {
        return templates.transition(actor, id.toString(), versionId.toString(), ExamTemplates.Decision.APPROVE);
    }

    @PostMapping("/{id}/versions/{versionId}/reject")
    ExamTemplates.Version reject(@AuthenticationPrincipal(expression = "id") String actor,
                                 @PathVariable UUID id, @PathVariable UUID versionId) {
        return templates.transition(actor, id.toString(), versionId.toString(), ExamTemplates.Decision.REJECT);
    }

    @PostMapping("/{id}/versions/{versionId}/activate")
    ExamTemplates.Version activate(@AuthenticationPrincipal(expression = "id") String actor,
                                   @PathVariable UUID id, @PathVariable UUID versionId) {
        return templates.transition(actor, id.toString(), versionId.toString(), ExamTemplates.Decision.ACTIVATE);
    }

    record Creation(String code, ExamTemplates.Parameters parameters) {}
}
