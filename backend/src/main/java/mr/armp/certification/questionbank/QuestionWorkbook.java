package mr.armp.certification.questionbank;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipInputStream;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

final class QuestionWorkbook {
    static final String MEDIA_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String SHEET = "Questions_Bilingues";
    private static final List<String> HEADERS = List.of("external_code", "category_code", "question_fr",
            "question_ar", "option_a_fr", "option_a_ar", "option_b_fr", "option_b_ar", "option_c_fr",
            "option_c_ar", "option_d_fr", "option_d_ar", "correct_option", "reference_reglementaire");

    static byte[] template() throws IOException {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            Row row = workbook.createSheet(SHEET).createRow(0);
            for (int index = 0; index < HEADERS.size(); index++) {
                row.createCell(index).setCellValue(HEADERS.get(index));
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    static Parsed read(MultipartFile file, String level) {
        if (!List.of("BEGINNER","INTERMEDIATE","ADVANCED").contains(level)) throw invalidFile();
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")
                || file.isEmpty() || file.getSize() > 2 * 1024 * 1024) {
            throw invalidFile();
        }
        try {
            byte[] bytes = file.getBytes();
            checkArchive(bytes);
            try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
                var sheet = workbook.getSheet(SHEET);
                if (sheet == null || sheet.getLastRowNum() > 1000 || !(matchesHeaders(sheet.getRow(0), false) || matchesHeaders(sheet.getRow(0), true))) {
                    throw invalidFile();
                }
                List<SheetRow> rows = new ArrayList<>();
                for (Row row : sheet) {
                    if (row.getRowNum() != 0 && !isEmpty(row)) {
                        rows.add(readRow(row, matchesHeaders(sheet.getRow(0), true), level));
                    }
                }
                return new Parsed(digest((digest(bytes) + ":" + level).getBytes(java.nio.charset.StandardCharsets.UTF_8)), rows);
            }
        } catch (ResponseStatusException invalid) {
            throw invalid;
        } catch (IOException | RuntimeException invalid) {
            throw invalidFile();
        }
    }

    private static boolean matchesHeaders(Row row, boolean legacy) {
        var headers=new ArrayList<>(HEADERS);if(legacy) headers.add(2,"level");
        if (row == null || row.getLastCellNum() != headers.size()) return false;
        for (int index = 0; index < headers.size(); index++) {
            var cell = row.getCell(index);
            if (cell == null || cell.getCellType() != CellType.STRING
                    || !headers.get(index).equals(cell.getStringCellValue())) return false;
        }
        return true;
    }

    private static boolean isEmpty(Row row) {
        for (var cell : row) {
            if (cell.getCellType() != CellType.BLANK
                    && (cell.getCellType() != CellType.STRING || !cell.getStringCellValue().isBlank())) return false;
        }
        return true;
    }

    private static SheetRow readRow(Row row, boolean legacy, String level) {
        int size=HEADERS.size()+(legacy?1:0);
        int line = row.getRowNum() + 1;
        List<String> values = new ArrayList<>(HEADERS.size());
        for (var cell : row) {
            if (cell.getCellType() == CellType.FORMULA) return new SheetRow(line, List.of(), "FORMULA");
            if (cell.getColumnIndex() >= size && cell.getCellType() != CellType.BLANK) {
                return new SheetRow(line, List.of(), "EXTRA_COLUMN");
            }
        }
        for (int index = 0; index < size; index++) {
            var cell = row.getCell(index);
            if (cell == null || cell.getCellType() == CellType.BLANK) {
                values.add("");
            } else if (cell.getCellType() == CellType.STRING) {
                values.add(cell.getStringCellValue().strip());
            } else {
                return new SheetRow(line, List.of(), "TEXT_REQUIRED");
            }
        }
        if(legacy) values.set(2,level); else values.add(2,level);
        return new SheetRow(line, values, null);
    }

    private static void checkArchive(byte[] bytes) throws IOException {
        int entries = 0;
        long expanded = 0;
        byte[] buffer = new byte[8192];
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            while (zip.getNextEntry() != null) {
                if (++entries > 100) throw invalidFile();
                int count;
                while ((count = zip.read(buffer)) != -1) {
                    expanded += count;
                    if (expanded > 16L * 1024 * 1024) throw invalidFile();
                }
            }
        }
        if (entries == 0) throw invalidFile();
    }

    private static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    private static ResponseStatusException invalidFile() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Classeur XLSX invalide ou hors limites");
    }

    record Parsed(String digest, List<SheetRow> rows) {}
    record SheetRow(int line, List<String> values, String error) {}
}
