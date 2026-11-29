package mr.armp.certification.audit;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class AuditLabelsTest {
    @Test void translatesEveryActionTargetAndDetail() {
        for(var action:AuditLog.Action.values())assertThat(AuditLabels.action(action.name())).isNotBlank().isNotEqualTo("Autre action").isNotEqualTo(action.name());
        for(var detail:AuditLog.Detail.values())assertThat(AuditLabels.detail(detail.name())).isNotBlank().isNotEqualTo("Autre détail").isNotEqualTo(detail.name());
        for(String target:java.util.List.of("ACCOUNT","SESSION","ATTEMPT","SIGNATORY","CATEGORY","QUESTION_VERSION","QUESTION_IMPORT","MODEL_VERSION","CERTIFICATE_REQUEST"))assertThat(AuditLabels.target(target)).isNotEqualTo("Autre cible").isNotEqualTo(target);
        assertThat(AuditLabels.detail(null)).isEqualTo("—");
    }
}
