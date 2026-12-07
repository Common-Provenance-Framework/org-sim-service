package org.commonprovenanceframework.orgsim.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.commonprovenanceframework.orgsim.fixture.Cases.invalid;

import org.commonprovenanceframework.orgsim.fixture.TestProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

class OrgSimPropertiesTest {

    private static final OrgSimProperties.Issuer ISSUER = TestProperties.properties().issuer();

    @Test
    void bind_issuerCertificateKeyAndChainSet_bindsIssuer() {
        Binder binder = binderOf(Map.of(
                "orgsim.issuer.certificate", ISSUER.certificate(),
                "orgsim.issuer.key", ISSUER.key(),
                "orgsim.issuer.chain[0]", ISSUER.chain().getFirst()));

        OrgSimProperties properties = binder.bind("orgsim", OrgSimProperties.class).get();

        assertThat(properties.issuer()).isEqualTo(ISSUER);
    }

    @Test
    void bind_issuerNotSet_throwsBindException() {
        Binder binder = binderOf(Map.of("orgsim.proxy.base-url", TestProperties.SIMULATOR_URL));

        assertThatThrownBy(() -> binder.bind("orgsim", OrgSimProperties.class))
                .isInstanceOf(BindException.class)
                .rootCause().hasMessage("orgsim.issuer.certificate must be set.");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("incompleteIssuers")
    void issuer_certificateOrKeyNotSet_throwsIllegalArgumentException(
            Supplier<OrgSimProperties.Issuer> incompleteIssuer, String message) {
        assertThatThrownBy(incompleteIssuer::get)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);
    }

    @Test
    void certificates_withChain_returnsOwnCertificateFirst() {
        assertThat(ISSUER.certificates()).containsExactly(ISSUER.certificate(), ISSUER.chain().getFirst());
    }

    @Test
    void certificates_withoutChain_returnsOnlyOwnCertificate() {
        OrgSimProperties.Issuer withoutChain = new OrgSimProperties.Issuer(ISSUER.certificate(), ISSUER.key(), null);

        assertThat(withoutChain.certificates()).containsExactly(ISSUER.certificate());
    }

    static Stream<Arguments> incompleteIssuers() {
        return Stream.of(
                invalid("without certificate", issuerWithCertificate(null), "orgsim.issuer.certificate must be set."),
                invalid("with blank certificate", issuerWithCertificate(" "), "orgsim.issuer.certificate must be set."),
                invalid("without key", issuerWithKey(null), "orgsim.issuer.key must be set."),
                invalid("with blank key", issuerWithKey(" "), "orgsim.issuer.key must be set."));
    }

    private static Supplier<OrgSimProperties.Issuer> issuerWithCertificate(String certificate) {
        return () -> new OrgSimProperties.Issuer(certificate, ISSUER.key(), ISSUER.chain());
    }

    private static Supplier<OrgSimProperties.Issuer> issuerWithKey(String key) {
        return () -> new OrgSimProperties.Issuer(ISSUER.certificate(), key, ISSUER.chain());
    }

    private static Binder binderOf(Map<String, String> properties) {
        return new Binder(new MapConfigurationPropertySource(properties));
    }
}
