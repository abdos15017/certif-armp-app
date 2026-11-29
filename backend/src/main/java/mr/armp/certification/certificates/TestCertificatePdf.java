package mr.armp.certification.certificates;

import java.awt.Color;

import java.awt.Font;

import java.awt.RenderingHints;

import java.awt.font.TextLayout;

import java.awt.font.LineBreakMeasurer;

import java.awt.font.TextAttribute;

import java.awt.image.BufferedImage;

import java.io.ByteArrayOutputStream;

import java.io.IOException;

import java.time.LocalDate;

import java.time.format.DateTimeFormatter;







import org.apache.pdfbox.pdmodel.PDDocument;

import org.apache.pdfbox.pdmodel.PDPage;

import org.apache.pdfbox.pdmodel.PDPageContentStream;

import org.apache.pdfbox.pdmodel.common.PDRectangle;

import org.apache.pdfbox.pdmodel.font.PDType1Font;

import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;

final class TestCertificatePdf {

    private static final Color INK = new Color(28, 40, 52);



    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    static byte[] render(String number, int version, String holder, String level, LocalDate issueDate, String qrUrl) {

        return render(number,version,holder,level,issueDate,qrUrl,null);

    }

    static byte[] render(String number,int version,String holder,String level,LocalDate issueDate,String qrUrl,CertificateSignatory.Snapshot signer) {
        return render(number,version,holder,level,issueDate,qrUrl,signer,new CertificateIdentity(null,null,null));
    }
    static byte[] render(String number,int version,String holder,String level,LocalDate issueDate,String qrUrl,CertificateSignatory.Snapshot signer,CertificateIdentity identity) {

        try (var document = new PDDocument(); var buffer = new ByteArrayOutputStream()) {

            var page = new PDPage(new PDRectangle(842,595));
            document.addPage(page);
            document.getDocumentInformation().setTitle("Certificat ARMP");
            var regular=new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            var bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            org.apache.pdfbox.pdmodel.font.PDType0Font labels;
            try(var source=TestCertificatePdf.class.getResourceAsStream("/fonts/Montserrat-Regular.ttf")) {
                labels=org.apache.pdfbox.pdmodel.font.PDType0Font.load(document,source);
            }
            try(var canvas=new PDPageContentStream(document,page)) {
                canvas.setNonStrokingColor(new Color(249,218,35));canvas.addRect(0,0,842,595);canvas.fill();
                canvas.setNonStrokingColor(new Color(0,143,65));
                canvas.moveTo(0,595);canvas.lineTo(260,595);canvas.curveTo(210,490,90,465,0,440);canvas.closePath();canvas.fill();
                canvas.moveTo(550,0);canvas.lineTo(842,0);canvas.lineTo(842,140);canvas.closePath();canvas.fill();
                canvas.setNonStrokingColor(new Color(250,251,246));canvas.addRect(42,40,758,510);canvas.fill();
                canvas.saveGraphicsState();
                var transparency=new org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState();transparency.setNonStrokingAlphaConstant(.09f);canvas.setGraphicsStateParameters(transparency);
                try(var asset=TestCertificatePdf.class.getResourceAsStream("/branding/mauritania-emblem.png")) {
                    var source=javax.imageio.ImageIO.read(asset);
                    var optimized=new BufferedImage(900,900,BufferedImage.TYPE_INT_RGB);
                    var graphics=optimized.createGraphics();graphics.setColor(Color.WHITE);graphics.fillRect(0,0,900,900);
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    graphics.drawImage(source,0,0,900,900,null);graphics.dispose();
                    var emblem=org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory.createFromImage(document,optimized,.85f);
                    canvas.drawImage(emblem,197,68,448,448);
                }
                canvas.restoreGraphicsState();
                try(var asset=TestCertificatePdf.class.getResourceAsStream("/branding/armp-logo.png")) {
                    var logo=org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(document,asset.readAllBytes(),"ARMP");canvas.drawImage(logo,389,465,64,64);
                }
                headerLine(document,canvas,"Montserrat-Regular.ttf","République Islamique de Mauritanie",505,11);
                headerLine(document,canvas,"Montserrat-SemiBold.ttf","Autorité de Régulation de la Commande Publique",487,12);
                arabic(document,canvas,"الجمهورية الاسلامية الموريتانية",478,505,280,14);
                arabic(document,canvas,"سلطة تنظيم الطلبية العمومية",478,473,280,22);
                line(canvas,labels,22,76,427,"CERTIFICAT N°",new Color(0,115,54));
                float referenceWidth=regular.getStringWidth(number)/1000f*22;
                float referenceX=(842-referenceWidth)/2;
                line(canvas,regular,22,referenceX,427,number,Color.BLACK);
                dotted(canvas,referenceX,referenceX+referenceWidth,422);
                arabic(document,canvas,"إجازة رقم",478,425,280,25);
                line(canvas,labels,12,76,380,"PASSATION DE MARCHÉS PUBLICS",INK);
                arabic(document,canvas,"الصفقات العمومية",478,380,280,17);
                line(canvas,labels,12,76,356,"Je soussigné,",INK);
                arabic(document,canvas,"أنا الموقع أسفله،",478,356,280,15);
                fitted(document,canvas,signer==null?"Président non renseigné":"Mr. "+signer.name(),76,329,680,22);
                dotted(canvas,76,766,324);
                line(canvas,labels,12,76,307,"Président de l’Autorité de Régulation de la",INK);
                line(canvas,labels,12,76,290,"Commande Publique, atteste que :",INK);
                arabic(document,canvas,"رئيس سلطة تنظيم الطلبية العمومية",478,307,280,15);
                arabic(document,canvas,"(س.ت.ص.ع.)، أفيد أن",478,285,280,15);
                fitted(document,canvas,"Mr. "+holder,76,254,680,25);
                dotted(canvas,76,766,249);
                labelled(canvas,labels,bold,13,275,229,"NNI : ",identity.nni()==null?"Non renseigné":identity.nni());
                dotted(canvas,308,482,225);
                labelled(canvas,labels,regular,12,76,203,"Né le : ",identity.birthDate()==null?"Non renseignée":identity.birthDate().format(DATE));
                line(canvas,labels,12,290,203,"à :",INK);
                fitted(document,canvas,identity.birthPlace()==null?"Non renseigné":identity.birthPlace(),312,200,238,17);
                arabic(document,canvas,"المولود",690,203,68,15);
                arabic(document,canvas,"في",613,203,28,15);
                dotted(canvas,114,242,198);dotted(canvas,312,545,198);
                dotted(canvas,645,684,198);dotted(canvas,560,607,198);
                line(canvas,labels,12,76,174,"est certifié expert en marchés publics",INK);
                arabic(document,canvas,"أجيز كخبير في الصفقات العمومية.",478,174,280,15);
                labelled(canvas,labels,regular,12,76,121,"Date : ",issueDate.format(DATE));
                arabic(document,canvas,"التاريخ",280,121,68,14);
                line(canvas,labels,11,510,121,"Signature",INK);
                arabic(document,canvas,"التوقيع",680,121,78,14);
                dotted(canvas,112,245,116);dotted(canvas,525,735,51);
                if(signer!=null){
                    var signature=org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(document,signer.signature(),"signature");
                    float ss=Math.min(210f/signature.getWidth(),58f/signature.getHeight());canvas.drawImage(signature,525,54,signature.getWidth()*ss,signature.getHeight()*ss);
                }

            }
            document.save(buffer);

            return buffer.toByteArray();

        } catch (IOException failure) {

            throw new IllegalStateException("Impossible de produire le certificat de test", failure);

        }

    }

    private static void arabic(PDDocument document,PDPageContentStream canvas,String value,float x,float y,float width,float height) throws IOException {
        var rendered=renderText(value,CertificateFonts.arabic(value.equals("إجازة رقم")||value.startsWith("سلطة")));
        int left=rendered.getWidth(),top=rendered.getHeight(),right=-1,bottom=-1;
        for(int row=0;row<rendered.getHeight();row++)for(int col=0;col<rendered.getWidth();col++) {
            if((rendered.getRGB(col,row)>>>24)!=0){left=Math.min(left,col);right=Math.max(right,col);top=Math.min(top,row);bottom=Math.max(bottom,row);}
        }
        if(right>=left && bottom>=top)rendered=rendered.getSubimage(left,top,right-left+1,bottom-top+1);
        var img=LosslessFactory.createFromImage(document,rendered);
        float scale=Math.min(width/img.getWidth(),height/img.getHeight());
        canvas.drawImage(img,x+width-img.getWidth()*scale,y,img.getWidth()*scale,img.getHeight()*scale);
    }

    private static void fitted(PDDocument document,PDPageContentStream canvas,String text,float x,float y,float width,float height) throws IOException {
        var image=LosslessFactory.createFromImage(document,renderText(text,new Font(Font.SANS_SERIF,Font.PLAIN,66)));
        float scale=Math.min(width/image.getWidth(),height/image.getHeight());
        canvas.drawImage(image,x,y,image.getWidth()*scale,image.getHeight()*scale);
    }

    private static void labelled(PDPageContentStream canvas,org.apache.pdfbox.pdmodel.font.PDFont labelFont,org.apache.pdfbox.pdmodel.font.PDFont valueFont,float size,float x,float y,String label,String value) throws IOException {
        line(canvas,labelFont,size,x,y,label,INK);
        line(canvas,valueFont,size,x+labelFont.getStringWidth(label)/1000f*size,y,value,INK);
    }

    private static void headerLine(PDDocument document,PDPageContentStream canvas,String file,String text,float y,float preferredSize) throws IOException {
        try(var source=TestCertificatePdf.class.getResourceAsStream("/fonts/"+file)) {
            var font=org.apache.pdfbox.pdmodel.font.PDType0Font.load(document,source);
            float size=Math.min(preferredSize,300*1000f/font.getStringWidth(text));
            line(canvas,font,size,76,y,text,INK);
        }
    }

    private static void dotted(PDPageContentStream canvas,float x1,float x2,float y) throws IOException {
        canvas.saveGraphicsState();canvas.setStrokingColor(INK);canvas.setLineWidth(1.5f);
        canvas.setLineCapStyle(1);canvas.setLineDashPattern(new float[]{.1f,4},0);
        canvas.moveTo(x1,y);canvas.lineTo(x2,y);canvas.stroke();canvas.restoreGraphicsState();
    }

    static BufferedImage renderName(String name) {
        return renderText(name,new Font(Font.SANS_SERIF,Font.BOLD,66));
    }
    private static BufferedImage renderText(String name,Font font) {

        String singleLine = name.replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}]", " ").strip();

        if (singleLine.isEmpty()) singleLine = "—";



        var context = new java.awt.font.FontRenderContext(null, true, true);

        var attributed = new java.text.AttributedString(singleLine);

        attributed.addAttribute(TextAttribute.FONT, font);

        var iterator = attributed.getIterator();

        var measurer = new LineBreakMeasurer(iterator, context);

        var layouts = new java.util.ArrayList<TextLayout>();

        float width = 0;

        float height = 0;

        while (measurer.getPosition() < iterator.getEndIndex()) {

            var layout = measurer.nextLayout(1320);

            layouts.add(layout);

            width = Math.max(width, layout.getAdvance());

            height += layout.getAscent() + layout.getDescent() + layout.getLeading();

        }

        var image = new BufferedImage((int) Math.ceil(width) + 12, (int) Math.ceil(height) + 12,

                BufferedImage.TYPE_INT_ARGB);

        var graphics = image.createGraphics();

        try {

            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            graphics.setColor(INK);

            float baseline = 6;

            for (var layout : layouts) {

                baseline += layout.getAscent();

                layout.draw(graphics, 6, baseline);

                baseline += layout.getDescent() + layout.getLeading();

            }

        } finally {

            graphics.dispose();

        }

        return image;

    }

    private static String levelName(String level) {

        return switch (level) {

            case "BEGINNER" -> "Débutant";

            case "INTERMEDIATE" -> "Intermédiaire";

            case "ADVANCED" -> "Avancé";

            default -> throw new IllegalArgumentException("Niveau de certificat inconnu");

        };

    }

    private static void line(PDPageContentStream canvas, org.apache.pdfbox.pdmodel.font.PDFont font, float size, float x, float y,

                             String text, Color color) throws IOException {

        canvas.beginText();

        canvas.setFont(font, size);

        canvas.setNonStrokingColor(color);

        canvas.newLineAtOffset(x, y);

        canvas.showText(text);

        canvas.endText();

    }

}

