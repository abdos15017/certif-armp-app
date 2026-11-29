package mr.armp.certification.documents;

import java.awt.Color;
import java.io.IOException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/** Shared ARMP identity for every generated PDF, portrait or landscape. */
public final class PdfBranding {
    public static final Color GREEN = new Color(18,108,58);
    public static final Color INK = new Color(33,51,43);
    private PdfBranding() {}
    public static void header(PDDocument document, PDPageContentStream canvas,float width,float top) throws IOException {
        try(var resource=PdfBranding.class.getResourceAsStream("/branding/armp-logo.png")) {
            if(resource==null)throw new IOException("Logo ARMP absent");
            var logo=PDImageXObject.createFromByteArray(document,resource.readAllBytes(),"Logo ARMP");
            canvas.drawImage(logo,52,top-70,66,66);
        }
        text(canvas,11,135,top-16,"République Islamique de Mauritanie",false,INK);
        text(canvas,16,135,top-41,"AUTORITÉ DE RÉGULATION",true,GREEN);
        text(canvas,16,135,top-61,"DE LA COMMANDE PUBLIQUE",true,GREEN);
        canvas.setNonStrokingColor(GREEN);canvas.addRect(44,top-85,width-88,2);canvas.fill();
        canvas.setNonStrokingColor(new Color(233,197,40));canvas.addRect(44,top-85,82,3);canvas.fill();
    }
    public static void text(PDPageContentStream canvas,float size,float x,float y,String value,boolean bold,Color color) throws IOException {
        canvas.beginText();canvas.setFont(new PDType1Font(bold?Standard14Fonts.FontName.HELVETICA_BOLD:Standard14Fonts.FontName.HELVETICA),size);
        canvas.setNonStrokingColor(color);canvas.newLineAtOffset(x,y);canvas.showText(value);canvas.endText();
    }
}
