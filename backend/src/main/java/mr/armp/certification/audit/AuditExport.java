package mr.armp.certification.audit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

final class AuditExport {
    private static final List<String> HEADERS = List.of(
            "N°", "Date (UTC)", "Action", "Acteur", "Type de cible", "Cible", "Détail", "Requête");

    private AuditExport() {}

    static byte[] excel(List<AuditLog.Event> events) throws IOException {
        try (var book = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = book.createSheet("Journal d’audit");
            var header = sheet.createRow(0);
            CellStyle style = book.createCellStyle();
            var font = book.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            style.setFont(font);
            style.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            for (int column = 0; column < HEADERS.size(); column++) {
                var cell = header.createCell(column);
                cell.setCellValue(HEADERS.get(column));
                cell.setCellStyle(style);
                sheet.setColumnWidth(column, (column == 0 ? 22 : 39) * 256);
            }
            for (int index = 0; index < events.size(); index++) {
                var event = events.get(index);
                var row = sheet.createRow(index + 1);
                String[] values = {Long.toString(event.id()), event.occurredAt().toString(), AuditLabels.action(event.action()),
                    event.actorName()==null?"Système":event.actorName(), AuditLabels.target(event.targetType()), event.targetId(), AuditLabels.detail(event.detailCode()), event.requestId()};
                for (int column = 0; column < values.length; column++) {
                    row.createCell(column).setCellValue(values[column]);
                }
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new CellRangeAddress(0, events.size(), 0, HEADERS.size() - 1));
            book.write(output);
            return output.toByteArray();
        }
    }
}
