package mr.armp.certification.questionbank;

import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/question-imports")
class QuestionImportController {
    private final QuestionImports imports;

    QuestionImportController(QuestionImports imports) {
        this.imports = imports;
    }

    @GetMapping("/template")
    ResponseEntity<byte[]> template() throws IOException {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(QuestionWorkbook.MEDIA_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=modele_import_questions_ARMP.xlsx")
                .body(QuestionWorkbook.template());
    }

    @PostMapping(path = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    QuestionImports.ImportResult preview(@AuthenticationPrincipal(expression = "id") String expert,
                                        @RequestParam MultipartFile file, @RequestParam String level) {
        return imports.preview(expert, QuestionWorkbook.read(file, level));
    }

    @PostMapping(path = "/{id}/commit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    QuestionImports.ImportResult commit(@AuthenticationPrincipal(expression = "id") String expert,
                                       @PathVariable UUID id, @RequestParam MultipartFile file, @RequestParam String level) {
        return imports.commit(expert, id.toString(), QuestionWorkbook.read(file, level));
    }

    @GetMapping("/{id}/report")
    ResponseEntity<QuestionImports.ImportResult> report(@AuthenticationPrincipal(expression = "id") String expert,
                                                       @PathVariable UUID id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=rapport-import-" + id + ".json")
                .body(imports.report(expert, id.toString()));
    }
}
