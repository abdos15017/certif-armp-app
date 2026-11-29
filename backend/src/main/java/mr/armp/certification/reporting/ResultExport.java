package mr.armp.certification.reporting;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
class ResultExport {
    private static final List<String> HEADERS = List.of(
            "Nom", "Prénom", "Date de naissance", "Lieu de naissance", "NNI", "Genre", "Score (%)", "Décision");
    private static final int SCORE = 6;
    private final IndividualResults results;

    ResultExport(IndividualResults results) {
        this.results = results;
    }

    byte[] generate(Format format, String role, Reporting.SessionFilter filter,
                    IndividualResults.AttemptStatus status, int page) throws IOException {
        var rows = results.list(filter, status, page);
        var context = new ArrayList<String>();
        context.add("Généré en UTC : " + Instant.now().truncatedTo(ChronoUnit.SECONDS));
        context.add("Rôle : " + french(role) + "   |   Page source : " + (1L + page) + "   |   Lignes : " + rows.size());
        addFilter(context, "Du (inclus)", filter.from());
        addFilter(context, "Au (exclu)", filter.to());
        if (filter.sessionId() != null) context.add("Filtre sur une session appliqué");
        if (filter.templateId() != null) context.add("Filtre sur un modèle appliqué");
        addFilter(context, "Niveau", filter.level());
        addFilter(context, "État de session", filter.status());
        if (filter.managerId() != null) context.add("Filtre sur un manager appliqué");
        addFilter(context, "État de tentative", status);
        if (context.size() == 2) context.add("Filtres : aucun");
        return switch (format) {
            case xlsx -> excel(rows, context);
            case pdf -> ResultPdf.list(rows);
        };
    }

    private static byte[] excel(List<IndividualResults.Summary> rows, List<String> context) throws IOException {
        try (var book = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var data = book.createSheet("Résultats");
            var header = data.createRow(0);
            var style = book.createCellStyle();
            var font = book.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            style.setFont(font);
            style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            for (int index = 0; index < HEADERS.size(); index++) {
                var cell = header.createCell(index);
                cell.setCellValue(HEADERS.get(index));
                cell.setCellStyle(style);
                data.setColumnWidth(index, (index < 3 ? 39 : 16) * 256);
            }
            var scoreStyle = book.createCellStyle();
            scoreStyle.setDataFormat(book.createDataFormat().getFormat("0.00"));
            for (int index = 0; index < rows.size(); index++) {
                var result = rows.get(index);
                var row = data.createRow(index + 1);
                var values = values(result);
                for (int column = 0; column < values.size(); column++) {
                    var cell = row.createCell(column);
                    if (column == SCORE) {
                        if (result.scorePercent() != null) {
                            cell.setCellValue(result.scorePercent().doubleValue());
                            cell.setCellStyle(scoreStyle);
                        }
                    } else {
                        cell.setCellValue(values.get(column));
                    }
                }
            }
            data.createFreezePane(0, 1);
            data.setAutoFilter(new CellRangeAddress(0, rows.size(), 0, HEADERS.size() - 1));
            var filters = book.createSheet("Contexte");
            filters.setColumnWidth(0, 86 * 256);
            for (int index = 0; index < context.size(); index++) {
                filters.createRow(index).createCell(0).setCellValue(context.get(index));
            }
            book.write(output);
            return output.toByteArray();
        }
    }

    static List<String> values(IndividualResults.Summary result) {
        return List.of(safe(result.lastName()),safe(result.firstName()),
                result.birthDate()==null ? "" : result.birthDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                safe(result.birthPlace()),safe(result.nni()),french(result.gender()),
                result.scorePercent()==null ? "" : result.scorePercent().toPlainString(),french(result.decision()));
    }
    private static String safe(String value) { return value==null ? "" : value; }
    static String french(Object value) {
        if(value==null) return "";
        return switch(value.toString()) {
            case "ADMIN" -> "Administrateur"; case "MANAGER" -> "Manager";
            case "BEGINNER" -> "Débutant"; case "INTERMEDIATE" -> "Intermédiaire"; case "ADVANCED" -> "Avancé";
            case "MALE" -> "Homme"; case "FEMALE" -> "Femme"; case "OTHER" -> "Autre";
            case "SCHEDULED" -> "Programmée"; case "RUNNING" -> "En cours"; case "COMPLETED" -> "Clôturée";
            case "CANCELLED" -> "Annulée"; case "FINALIZED" -> "Finalisée";
            case "ADMITTED" -> "Admis"; case "FAILED" -> "Ajourné";
            default -> value.toString();
        };
    }

    private static void addFilter(List<String> context, String label, Object value) {
        if (value != null) context.add(label + " : " + french(value));
    }

    enum Format { xlsx, pdf }
}
