package mr.armp.certification.certificates;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class TestCertificateQr {
    private final String origin;

    TestCertificateQr(@Value("${armp.certificates.test-qr-origin:http://127.0.0.1:18080}") String configuredOrigin) {
        URI uri = URI.create(configuredOrigin);
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                || uri.getHost() == null || !List.of("127.0.0.1", "localhost", "[::1]").contains(uri.getHost())
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || !(uri.getPath().isEmpty() || uri.getPath().equals("/"))
                || uri.getPort() == 0 || uri.getPort() > 65535) {
            throw new IllegalArgumentException("L’origine QR de test doit utiliser la boucle locale");
        }
        origin = uri.getScheme() + "://" + uri.getAuthority();
    }

    String url(UUID token) {
        return origin + "/api/v1/certificates/verify?token=" + token;
    }
}
