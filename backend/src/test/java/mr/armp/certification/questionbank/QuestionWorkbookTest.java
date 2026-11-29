package mr.armp.certification.questionbank;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import static org.assertj.core.api.Assertions.*;
class QuestionWorkbookTest {
 @Test void selectedLevelReplacesLegacyColumnAndChangesPreviewIdentity() throws Exception {
  byte[] file=QuestionWorkbook.template();
  try(var w=new XSSFWorkbook(new ByteArrayInputStream(file))){assertThat(w.getSheetAt(0).getRow(0).getCell(2).getStringCellValue()).isEqualTo("question_fr");}
  var upload=new MockMultipartFile("file","fixture.xlsx",QuestionWorkbook.MEDIA_TYPE,file);
  assertThat(QuestionWorkbook.read(upload,"BEGINNER").digest()).isNotEqualTo(QuestionWorkbook.read(upload,"ADVANCED").digest());
  try(var w=new XSSFWorkbook(new ByteArrayInputStream(file));var out=new ByteArrayOutputStream()){
   var sh=w.getSheetAt(0);var header=sh.getRow(0);
   for(int i=13;i>=2;i--)header.createCell(i+1).setCellValue(header.getCell(i).getStringCellValue());
   header.createCell(2).setCellValue("level");
   var row=sh.createRow(1);for(int i=0;i<15;i++)row.createCell(i).setCellValue("FIXTURE");row.getCell(2).setCellValue("BEGINNER");w.write(out);
   var legacy=new MockMultipartFile("file","fixture.xlsx",QuestionWorkbook.MEDIA_TYPE,out.toByteArray());
   assertThat(QuestionWorkbook.read(legacy,"ADVANCED").rows().getFirst().values().get(2)).isEqualTo("ADVANCED");
  }
 }
}
