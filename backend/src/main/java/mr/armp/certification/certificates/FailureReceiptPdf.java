package mr.armp.certification.certificates;

import java.awt.Color;
import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import mr.armp.certification.documents.PdfBranding;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;

public final class FailureReceiptPdf {
    public static byte[] render(String name,LocalDate date,String score) {
        try(var doc=new PDDocument();var out=new ByteArrayOutputStream()) {
            doc.getDocumentInformation().setTitle("Justificatif de participation - ARMP");
            var page=new PDPage(PDRectangle.A4);doc.addPage(page);
            try(var c=new PDPageContentStream(doc,page)) {
                PdfBranding.header(doc,c,page.getMediaBox().getWidth(),806);
                line(c,22,44,680,"JUSTIFICATIF DE PARTICIPATION",true,PdfBranding.GREEN);
                line(c,11,44,656,"Examen de certification en passation de marchés publics",false,PdfBranding.INK);
                line(c,11,44,610,"Le présent document atteste la participation de :",false,PdfBranding.INK);
                var label=LosslessFactory.createFromImage(doc,TestCertificatePdf.renderName(name));
                float scale=Math.min(.3f,490f/label.getWidth());
                c.drawImage(label,44,555,label.getWidth()*scale,Math.min(40,label.getHeight()*scale));
                line(c,11,44,526,"Date de l’examen : "+date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" (UTC)",false,PdfBranding.INK);
                c.setNonStrokingColor(new Color(242,247,243));c.addRect(44,365,507,124);c.fill();
                line(c,11,64,461,"SCORE OBTENU",true,PdfBranding.GREEN);
                line(c,30,64,416,score.replace('.',',')+" %",true,PdfBranding.INK);
                line(c,11,330,461,"DÉCISION",true,PdfBranding.GREEN);
                line(c,24,330,419,"AJOURNÉ",true,new Color(158,66,33));
                line(c,12,44,326,"Le seuil de réussite requis n’a pas été atteint.",false,PdfBranding.INK);
                line(c,11,44,300,"Ce justificatif confirme la participation à l’examen.",false,PdfBranding.INK);
                line(c,11,44,281,"Il ne constitue pas un certificat de réussite.",true,PdfBranding.INK);
                c.setStrokingColor(new Color(210,222,214));c.moveTo(44,100);c.lineTo(551,100);c.stroke();
                line(c,11,44,76,"TEST - NON VALABLE",true,new Color(158,40,35));
                line(c,9,44,55,"ARMP - Plateforme de certification",false,PdfBranding.INK);
                line(c,9,515,55,"1 / 1",false,PdfBranding.INK);
            }
            doc.save(out);return out.toByteArray();
        }catch(IOException e){throw new IllegalStateException("Impossible de produire le justificatif",e);}
    }
    private static void line(PDPageContentStream c,float size,float x,float y,String text,boolean bold,Color color) throws IOException {
        PdfBranding.text(c,size,x,y,text,bold,color);
    }
}
