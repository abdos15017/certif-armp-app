package mr.armp.certification.certificates;

import java.nio.file.*;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import static org.assertj.core.api.Assertions.assertThat;

class PdfPresentationTest {
    @Test void producesBrandedReceiptAndCertificate() throws Exception {
        var receipt=FailureReceiptPdf.render("FIXTURE CANDIDAT",LocalDate.of(2026,11,14),"42.50");
        var certificate=TestCertificatePdf.render("ARMP-2026-0001",1,"FIXTURE CANDIDAT","BEGINNER",LocalDate.of(2026,11,14),"http://localhost/test-fixture",fixtureSigner(),new CertificateIdentity("0000000000",LocalDate.of(2000,1,2),"LIEU FICTIF"));
        verify("justificatif",receipt,"AJOURNÉ");
        verify("certificat",certificate,"CERTIFICAT");
    }
    private CertificateSignatory.Snapshot fixtureSigner() throws Exception {
        var image=new java.awt.image.BufferedImage(180,35,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();g.setColor(java.awt.Color.GRAY);g.drawString("SIGNATURE FICTIVE",5,23);g.dispose();
        var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",out);
        return new CertificateSignatory.Snapshot("fixture","PRÉSIDENT FICTIF",out.toByteArray());
    }
    private void verify(String name,byte[] data,String expected) throws Exception {
        try(var doc=Loader.loadPDF(data)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            String text=new PDFTextStripper().getText(doc);
            assertThat(text).contains(expected);
            if(name.equals("certificat"))assertThat(text).contains("Autorité de Régulation de la Commande Publique");
            else assertThat(text).contains("AUTORITÉ DE RÉGULATION","DE LA COMMANDE PUBLIQUE");
            if(name.equals("certificat"))assertThat(text).contains("CERTIFICAT N°","ARMP-2026-0001","NNI : 0000000000","02/01/2000").doesNotContain("Niveau :","TEST","UTC","Version :","Vérification locale");
            else assertThat(text).contains("TEST");
            String folder=System.getProperty("armp.export-visual-dir");
            if(folder!=null) {
                Files.createDirectories(Path.of(folder));
                Files.write(Path.of(folder,name+".pdf"),data);
                javax.imageio.ImageIO.write(new PDFRenderer(doc).renderImageWithDPI(0,120),"png",Path.of(folder,name+".png").toFile());
            }
        }
    }
}
