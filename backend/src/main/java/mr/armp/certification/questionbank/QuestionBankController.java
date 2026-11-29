package mr.armp.certification.questionbank;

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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class QuestionBankController {
    private final QuestionBank bank;

    QuestionBankController(QuestionBank bank) {
        this.bank = bank;
    }

    @GetMapping("/categories")
    List<QuestionBank.Category> categories(@RequestParam(defaultValue = "0") int page) {
        return bank.categories(page);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    QuestionBank.Category createCategory(@AuthenticationPrincipal(expression = "id") String actor,
                                         @RequestBody QuestionBank.CategoryInput input) {
        return bank.createCategory(actor, input);
    }

    @PostMapping("/categories/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archiveCategory(@AuthenticationPrincipal(expression = "id") String actor, @PathVariable UUID id) {
        bank.archiveCategory(actor, id.toString());
    }

    @GetMapping("/question-versions")
    List<QuestionBank.VersionSummary> versions(@RequestParam(required = false) String status,
                                               @RequestParam(defaultValue = "0") int page) {
        return bank.versions(status, page);
    }

    @GetMapping("/question-versions/{id}")
    QuestionBank.Version version(@PathVariable UUID id) {
        return bank.readVersion(id.toString());
    }

    @GetMapping("/question-approvals")
    List<QuestionBank.VersionSummary> approvals(@RequestParam(defaultValue = "0") int page) {
        return bank.versions("PENDING_MANAGER_APPROVAL", page);
    }

    @GetMapping("/question-approvals/{id}")
    QuestionBank.Version approval(@PathVariable UUID id) {
        var version = bank.readVersion(id.toString());
        if (!version.status().equals("PENDING_MANAGER_APPROVAL")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return version;
    }

    @GetMapping("/exam-templates/categories")
    List<CategoryChoice> templateCategories(@RequestParam(defaultValue = "0") int page) {
        return bank.categories(page).stream()
                .map(category -> new CategoryChoice(category.id(), category.code(), category.nameFr(), category.archived()))
                .toList();
    }

    @PostMapping("/questions")
    @ResponseStatus(HttpStatus.CREATED)
    QuestionBank.Version create(@AuthenticationPrincipal(expression = "id") String actor,
                                @RequestBody NewQuestion input) {
        return bank.createQuestion(actor, input.externalCode(), input.content());
    }

    @PostMapping("/questions/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    QuestionBank.Version revise(@AuthenticationPrincipal(expression = "id") String actor,
                                @PathVariable UUID id, @RequestBody QuestionBank.Content content) {
        return bank.revise(actor, id.toString(), content);
    }

    @PostMapping("/question-versions/{id}/submit")
    QuestionBank.Version submit(@AuthenticationPrincipal(expression = "id") String actor, @PathVariable UUID id) {
        return bank.changeState(actor, id.toString(), QuestionBank.Decision.SUBMIT);
    }

    @PostMapping("/question-versions/{id}/approve")
    QuestionBank.Version approve(@AuthenticationPrincipal(expression = "id") String actor, @PathVariable UUID id) {
        return bank.changeState(actor, id.toString(), QuestionBank.Decision.APPROVE);
    }

    @PostMapping("/question-versions/{id}/reject")
    QuestionBank.Version reject(@AuthenticationPrincipal(expression = "id") String actor, @PathVariable UUID id) {
        return bank.changeState(actor, id.toString(), QuestionBank.Decision.REJECT);
    }

    record NewQuestion(String externalCode, QuestionBank.Content content) {}
    record CategoryChoice(String id, String code, String nameFr, boolean archived) {}
}
