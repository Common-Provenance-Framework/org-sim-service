package org.commonprovenanceframework.orgsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.commonprovenanceframework.orgsim.fixture.Cases.invalid;
import static org.commonprovenanceframework.orgsim.fixture.GeneratorFailures.generatorFailure;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_A;
import static org.commonprovenanceframework.orgsim.fixture.Requests.issuedRegistration;
import static org.commonprovenanceframework.orgsim.fixture.Requests.suppliedRegistration;

import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.OrganizationRegistry;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.fixture.Requests.Registration;
import org.commonprovenanceframework.orgsim.fixture.TestProperties;
import org.commonprovenanceframework.orgsim.generator.GeneratorExecutionException;
import org.commonprovenanceframework.orgsim.rest.dto.RegisterOrganizationRequest;
import org.commonprovenanceframework.orgsim.service.ScriptedGenerator.IssuedRegistrationCall;
import org.commonprovenanceframework.orgsim.service.ScriptedGenerator.SuppliedRegistrationCall;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

class OrganizationServiceTest {

    @TempDir
    private Path workDirectory;

    private final OrganizationRegistry registry = new OrganizationRegistry();
    private OrgSimProperties properties;
    private ScriptedGenerator generator;
    private OrganizationService service;

    @BeforeEach
    void createService() {
        properties = TestProperties.propertiesWithWorkDirectory(workDirectory);
        generator = new ScriptedGenerator(properties);
        service = new OrganizationService(generator, registry, properties, new PkiMaterialStore(properties));
    }

    @Test
    void registerOrganization_issuedRegistration_issuesCertificateFromConfiguredIssuer() {
        RegisterOrganizationRequest request = issuedRegistration(ORG_A).build();

        service.registerOrganization(request);

        assertThat(generator.onlyCall(IssuedRegistrationCall.class)).isEqualTo(new IssuedRegistrationCall(
                request.storageBaseUrl(), properties.issuer().certificates(), properties.issuer().key(), ORG_A));
    }

    @Test
    void registerOrganization_issuedRegistration_registersOrganizationWithStoreAndGeneratedKey() {
        RegisterOrganizationRequest request = issuedRegistration(ORG_A).build();

        service.registerOrganization(request);

        assertThat(registry.find(ORG_A)).contains(new SimulatedOrganization(
                ORG_A, StorageEndpoint.of(request.storageBaseUrl()), generator.issuedCredentialsOf(ORG_A).keyPath()));
    }

    @Test
    void registerOrganization_suppliedCertificate_writesCertificateAndChainForGenerator() {
        RegisterOrganizationRequest request = suppliedRegistration(ORG_A).build();

        service.registerOrganization(request);

        assertThat(generator.onlyCall(SuppliedRegistrationCall.class)).satisfies(call -> {
            assertThat(call.storageBaseUrl()).isEqualTo(request.storageBaseUrl());
            assertThat(call.organizationId()).isEqualTo(ORG_A);
            assertThat(contentOf(call.clientCertificate())).isEqualTo(request.clientCertificate());
            assertThat(call.intermediateCertificates()).map(OrganizationServiceTest::contentOf)
                    .containsExactlyElementsOf(request.intermediateCertificates());
        });
    }

    @Test
    void registerOrganization_suppliedCertificate_keepsKeyOnDisk() {
        RegisterOrganizationRequest request = suppliedRegistration(ORG_A).build();

        service.registerOrganization(request);

        assertThat(registry.find(ORG_A)).hasValueSatisfying(organization ->
                assertThat(contentOf(organization.keyPath())).isEqualTo(request.clientKey()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRegistrations")
    void registerOrganization_invalidRegistration_throwsBeforeWritingAnything(Registration invalid, String message) {
        assertThatThrownBy(() -> service.registerOrganization(invalid.build()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);

        assertThat(generator.calls()).isEmpty();
        assertThat(registry.find(ORG_A)).isEmpty();
        assertThat(workDirectory).isEmptyDirectory();
    }

    @Test
    void registerOrganization_generatorFails_registersNothing() {
        GeneratorExecutionException failure = generatorFailure();
        generator.failsWith(failure);

        assertThatThrownBy(() -> service.registerOrganization(issuedRegistration(ORG_A).build())).isSameAs(failure);

        assertThat(registry.find(ORG_A)).isEmpty();
    }

    static Stream<Arguments> invalidRegistrations() {
        return Stream.of(
                invalid("without organizationId", issuedRegistration(ORG_A).withoutOrganizationId(),
                        "Field 'organizationId' is required."),
                invalid("without store", issuedRegistration(ORG_A).withoutStore(),
                        "Field 'storageBaseUrl' is required."),
                invalid("issued with intermediates", issuedRegistration(ORG_A).withIntermediates(), """
                        Field 'intermediateCertificates' is only accepted with a supplied 'clientCertificate'; \
                        an issued certificate is presented with the chain of the simulator's issuer."""),
                invalid("issued with a client key", issuedRegistration(ORG_A).withClientKey(),
                        "Field 'clientKey' is only accepted with a supplied 'clientCertificate'."),
                invalid("supplied without a client key", suppliedRegistration(ORG_A).withoutClientKey(),
                        "Field 'clientKey' is required with a supplied 'clientCertificate'."),
                invalid("supplied without intermediates", suppliedRegistration(ORG_A).withoutIntermediateList(), """
                        Field 'intermediateCertificates' must contain at least one entry \
                        with a supplied 'clientCertificate'."""),
                invalid("supplied with no intermediates", suppliedRegistration(ORG_A).withEmptyIntermediateList(), """
                        Field 'intermediateCertificates' must contain at least one entry \
                        with a supplied 'clientCertificate'."""));
    }

    private static String contentOf(String path) {
        try {
            return Files.readString(Path.of(path));
        } catch (IOException e) {
            throw new UncheckedIOException(String.format("Failed to read %s", path), e);
        }
    }
}
