package mr.armp.certification.certificates;

import java.awt.Font;
import java.nio.file.Files;
import java.nio.file.Path;

/** Private font files are mounted separately from the application image. */
final class CertificateFonts {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(CertificateFonts.class);
    private static final Font REGULAR=load("trado.ttf",Font.PLAIN);
    private static final Font BOLD=load("tradbdo.ttf",Font.BOLD);

    static Font arabic(boolean bold) {return (bold?BOLD:REGULAR).deriveFont(66f);}

    private static Font load(String filename,int style) {
        String directory=System.getenv().getOrDefault("ARMP_CERTIFICATE_FONT_DIR","/app/certificate-fonts");
        Path file=Path.of(directory,filename);
        if(!Files.exists(file)) {
            LOG.warn("Traditional Arabic absent ({}). Police serif de remplacement utilisée pour le certificat.",filename);
            return new Font(Font.SERIF,style,66);
        }
        try(var stream=Files.newInputStream(file)) {
            Font font=Font.createFont(Font.TRUETYPE_FONT,stream);
            if(!font.getFamily(java.util.Locale.ENGLISH).equalsIgnoreCase("Traditional Arabic") || font.canDisplayUpTo("سلطة تنظيم الطلبية العمومية")!=-1)
                throw new IllegalArgumentException("La fonte doit être Traditional Arabic avec les caractères arabes");
            return font;
        } catch(Exception e) {throw new IllegalStateException("Police de certificat invalide : "+filename,e);}
    }
    private CertificateFonts() {}
}
