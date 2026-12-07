package org.commonprovenanceframework.orgsim.support.fixture;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.List;

public final class Issuer {

    private static final Path CERTIFICATE = Path.of("pki/int2.pem");
    private static final Path CHAIN_CERTIFICATE = Path.of("pki/int1.pem");

    private Issuer() {
    }

    public static List<String> certificates() {
        return List.of(read(CERTIFICATE), read(CHAIN_CERTIFICATE));
    }

    public static boolean hasSigned(String certificatePem) {
        try {
            parse(certificatePem).verify(parse(read(CERTIFICATE)).getPublicKey());
            return true;
        } catch (GeneralSecurityException notSignedByTheIssuer) {
            return false;
        }
    }

    private static X509Certificate parse(String pem) throws GeneralSecurityException {
        return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8)));
    }

    private static String read(Path certificate) {
        try {
            return Files.readString(certificate);
        } catch (IOException e) {
            throw new UncheckedIOException(String.format("Failed to read %s", certificate), e);
        }
    }
}
