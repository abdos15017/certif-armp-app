package mr.armp.certification.reporting;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
class ReportingController {
    private final Reporting reports;
    private final IndividualResults results;
    private final ResultExport exports;
    private final WorkflowReporting workflow;
    private final DashboardReporting dashboard;

    ReportingController(Reporting reports, IndividualResults results, ResultExport exports, WorkflowReporting workflow,
                        DashboardReporting dashboard) {
        this.reports = reports;
        this.results = results;
        this.exports = exports;
        this.workflow = workflow;
        this.dashboard = dashboard;
    }

    @GetMapping("/dashboard")
    DashboardReporting.Dashboard dashboard() {
        return dashboard.overview();
    }

    @GetMapping("/activity")
    List<WorkflowReporting.ActivityCount> activity(@RequestParam(required = false) LocalDate from,
                                                    @RequestParam(required = false) LocalDate to) {
        return workflow.activity(from, to);
    }

    @GetMapping("/approval-queues/questions")
    WorkflowReporting.QuestionQueue questionQueue() {
        return workflow.questions();
    }

    @GetMapping("/pedagogical-activity")
    WorkflowReporting.PedagogicalActivity pedagogy(@RequestParam(required = false) LocalDate from,
                                                   @RequestParam(required = false) LocalDate to) {
        return workflow.pedagogy(from, to);
    }

    @GetMapping("/approval-queues/admin")
    WorkflowReporting.AdminQueue adminQueue() {
        return workflow.admin();
    }

    @GetMapping("/exams")
    List<Reporting.LevelReport> exams(@ModelAttribute Reporting.SessionFilter filter) {
        return reports.overview(filter);
    }

    @GetMapping("/sessions")
    List<Reporting.SessionReport> sessions(@ModelAttribute Reporting.SessionFilter filter,
                                           @RequestParam(defaultValue = "0") int page) {
        return reports.sessions(filter, page);
    }

    @GetMapping("/question-bank")
    List<Reporting.BankReport> bank(@RequestParam(required = false) UUID categoryId,
                                    @RequestParam(required = false) Reporting.Level level,
                                    @RequestParam(defaultValue = "0") int page) {
        return reports.bank(categoryId, level, page);
    }

    @GetMapping("/results")
    List<IndividualResults.Summary> results(@ModelAttribute Reporting.SessionFilter filter,
                                            @RequestParam(required = false) IndividualResults.AttemptStatus attemptStatus,
                                            @RequestParam(defaultValue = "0") int page) {
        return results.list(filter, attemptStatus, page);
    }

    @GetMapping("/results/{attemptId}")
    IndividualResults.Detail result(@PathVariable UUID attemptId) {
        return results.detail(attemptId.toString());
    }

    @GetMapping("/results/{attemptId}/export")
    ResponseEntity<byte[]> individualExport(@PathVariable UUID attemptId) throws IOException {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=resultat-individuel.pdf")
            .body(ResultPdf.detail(results.detail(attemptId.toString())));
    }

    @GetMapping("/export")
    ResponseEntity<byte[]> export(@AuthenticationPrincipal(expression = "role") String role,
                                  @ModelAttribute Reporting.SessionFilter filter,
                                  @RequestParam ResultExport.Format format,
                                  @RequestParam(required = false) IndividualResults.AttemptStatus attemptStatus,
                                  @RequestParam(defaultValue = "0") int page) throws IOException {
        byte[] contents = exports.generate(format, role, filter, attemptStatus, page);
        MediaType contentType = format == ResultExport.Format.pdf ? MediaType.APPLICATION_PDF
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        return ResponseEntity.ok().contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=resultats-armp." + format.name())
                .body(contents);
    }
}
