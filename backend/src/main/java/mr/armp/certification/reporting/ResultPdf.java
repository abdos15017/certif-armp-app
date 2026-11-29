package mr.armp.certification.reporting;

import java.awt.*;
import java.awt.font.*;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.io.*;
import java.util.List;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;

/** Paginated bilingual report. TextLayout preserves Arabic shaping and Unicode names. */
final class ResultPdf implements AutoCloseable {
    private final PDDocument document = new PDDocument();
    private PDPageContentStream canvas;
    private float y;
    private int page;
    private static final Color GREEN = new Color(18,108,58);
    private static final List<String> LABELS=List.of("Nom","Prénom","Date de naissance","Lieu de naissance","NNI","Genre","Score (%)","Décision");

    static byte[] list(List<IndividualResults.Summary> rows) throws IOException {
        try(var pdf=new ResultPdf()) {
            pdf.newPage();
            if(rows.isEmpty()) pdf.paragraph("Aucun résultat pour ces filtres.",false);
            for(var row:rows) {pdf.identity(row);pdf.y-=18;}
            return pdf.bytes();
        }
    }
    static byte[] detail(IndividualResults.Detail detail) throws IOException {
        try(var pdf=new ResultPdf()) {
            pdf.newPage();pdf.paragraph("Détail du résultat individuel",true);pdf.identity(detail.result());
            pdf.paragraph("Durée prévue : "+detail.durationMinutes()+" min - Durée de passage : "+String.format(java.util.Locale.FRANCE,"%.1f",detail.elapsedSeconds()/60.0)+" min",false);
            pdf.paragraph("Réponses du candidat",true);
            for(var answer:detail.answers()) {
                pdf.paragraph("Question "+answer.position()+" : "+answer.prompt(),true);
                for(var option:answer.options()) {
                    String tags=(answer.selected()!=null && answer.selected().code().equals(option.code()) ? " [Réponse choisie]" : "")
                        +(answer.correct().code().equals(option.code()) ? " [Bonne réponse]" : "");
                    pdf.paragraph(option.code()+". "+option.text(),false,tags);
                }
                if(answer.selected()==null)pdf.paragraph("Aucune réponse enregistrée.",false);
                pdf.y-=10;
            }
            return pdf.bytes();
        }
    }
    private void identity(IndividualResults.Summary row) throws IOException {
        var values=ResultExport.values(row);
        for(int i=0;i<values.size();i++)paragraph(LABELS.get(i)+" : "+(values.get(i).isEmpty()?"Non renseigné":values.get(i)),false);
    }
    private void newPage() throws IOException {
        if(canvas!=null)canvas.close();
        var sheet=new PDPage(PDRectangle.A4);document.addPage(sheet);page++;
        canvas=new PDPageContentStream(document,sheet);
        mr.armp.certification.documents.PdfBranding.header(document,canvas,595,806);
        simple("RÉSULTATS D’EXAMEN",44,690,16,GREEN);
        simple("Document interne confidentiel - Page "+page,44,28,9,Color.DARK_GRAY);
        y=660;
    }
    private void simple(String text,float x,float at,float size,Color color) throws IOException {
        canvas.beginText();canvas.setNonStrokingColor(color);canvas.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),size);canvas.newLineAtOffset(x,at);canvas.showText(text);canvas.endText();
    }
    private void paragraph(String text,boolean bold) throws IOException {
        paragraph(text,bold,"");
    }
    private void paragraph(String text,boolean bold,String tags) throws IOException {
        if(text==null || text.isBlank())return;
        String[] parts=text.split("\\R",-1);
        for(int index=0;index<parts.length;index++) {
            String part=parts[index];
            int tagStart=part.length();
            if(index==parts.length-1)part+=tags;
            if(part.isEmpty()){y-=12;continue;}
            var attributed=new AttributedString(part);
            attributed.addAttribute(TextAttribute.FONT,new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,24));
            if(part.length()>tagStart) {
                attributed.addAttribute(TextAttribute.FONT,new Font(Font.SANS_SERIF,Font.BOLD,24),tagStart,part.length());
                int correct=part.indexOf("[Bonne réponse]",tagStart);
                if(correct>=0)attributed.addAttribute(TextAttribute.FOREGROUND,GREEN,correct,correct+"[Bonne réponse]".length());
            }
            var iterator=attributed.getIterator();
            var measurer=new LineBreakMeasurer(iterator,new FontRenderContext(null,true,true));
            while(measurer.getPosition()<iterator.getEndIndex()) {
                TextLayout layout=measurer.nextLayout(1000);
                int height=(int)Math.ceil(layout.getAscent()+layout.getDescent()+layout.getLeading())+6;
                if(y-height/2f<55)newPage();
                var image=new BufferedImage(1010,height,BufferedImage.TYPE_INT_RGB);
                var g=image.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,1010,height);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(bold?GREEN:new Color(32,44,38));
                layout.draw(g,layout.isLeftToRight()?0:1000-layout.getAdvance(),layout.getAscent()+2);g.dispose();
                canvas.drawImage(LosslessFactory.createFromImage(document,image),44,y-height/2f,505,height/2f);
                y-=height/2f;
            }
        }
        y-=7;
    }
    private byte[] bytes() throws IOException {
        canvas.close();canvas=null;
        var output=new ByteArrayOutputStream();document.save(output);return output.toByteArray();
    }
    public void close() throws IOException {if(canvas!=null)canvas.close();document.close();}
}
