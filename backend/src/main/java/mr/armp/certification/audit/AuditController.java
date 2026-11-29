package mr.armp.certification.audit;

import java.io.IOException;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuditController {
    private final AuditLog audit;

    AuditController(AuditLog audit) {
        this.audit = audit;
    }

    @GetMapping("/api/v1/audit-events")
    List<AuditLog.Event> events(@RequestParam(required = false) AuditLog.Action action,
                                @RequestParam(required = false) Long before,
                                @RequestParam(defaultValue = "50") int limit) {
        return audit.read(action, before, limit);
    }

    @GetMapping("/api/v1/audit-events/export")
    ResponseEntity<byte[]> export(@RequestParam List<Long> ids) throws IOException {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=journal-audit-armp.xlsx")
                .body(AuditExport.excel(audit.readPage(ids)));
    }
}
