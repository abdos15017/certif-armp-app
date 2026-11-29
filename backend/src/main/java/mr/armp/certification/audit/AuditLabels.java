package mr.armp.certification.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

final class AuditLabels {
    private static final JsonNode LABELS=load();
    private static JsonNode load() {
        try(var source=AuditLabels.class.getResourceAsStream("/audit-fr.json")) {
            return new ObjectMapper().readTree(source);
        } catch(java.io.IOException e) {throw new IllegalStateException("Libellés d’audit indisponibles",e);}
    }
    static String action(String code){return label("actions",code,"Autre action");}
    static String target(String code){return label("targets",code,"Autre cible");}
    static String detail(String code){return label("details",code,"Autre détail");}
    private static String label(String group,String code,String fallback){return code==null?"—":LABELS.path(group).path(code).asText(fallback);}
    private AuditLabels() {}
}
