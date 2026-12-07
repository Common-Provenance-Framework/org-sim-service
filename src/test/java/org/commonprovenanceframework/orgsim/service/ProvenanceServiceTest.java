package org.commonprovenanceframework.orgsim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.commonprovenanceframework.orgsim.fixture.Cases.invalid;
import static org.commonprovenanceframework.orgsim.fixture.GeneratorFailures.generatorFailure;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_A;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_B;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.organization;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainNamed;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainOf;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainWithDefaults;
import static org.commonprovenanceframework.orgsim.fixture.Requests.link;
import static org.commonprovenanceframework.orgsim.fixture.Requests.populate;
import static org.commonprovenanceframework.orgsim.fixture.Requests.sourceOf;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.acceptedUpload;
import static org.commonprovenanceframework.orgsim.service.ScriptedGenerator.generated;
import static org.commonprovenanceframework.orgsim.service.ScriptedGenerator.versionOf;

import org.commonprovenanceframework.componentsgenerator.core.GeneratedBundle;
import org.commonprovenanceframework.componentsgenerator.core.LinkSource;
import org.commonprovenanceframework.componentsgenerator.core.Redundancy;
import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.OrganizationNotFoundException;
import org.commonprovenanceframework.orgsim.domain.OrganizationRegistry;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.fixture.TestProperties;
import org.commonprovenanceframework.orgsim.generator.GeneratorExecutionException;
import org.commonprovenanceframework.orgsim.recording.StoreRecordingProxy;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainRequest;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainResponse;
import org.commonprovenanceframework.orgsim.rest.dto.GeneratedBundleView;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleResponse;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleResponse;
import org.commonprovenanceframework.orgsim.service.ScriptedGenerator.ChainCall;
import org.commonprovenanceframework.orgsim.service.ScriptedGenerator.LinkCall;
import org.commonprovenanceframework.orgsim.service.ScriptedGenerator.PopulateCall;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class ProvenanceServiceTest {

    private static final String UNREGISTERED = "org-unregistered";

    private final ObservedRecorder recorder = new ObservedRecorder();
    private final OrgSimProperties properties = TestProperties.properties();
    private final ScriptedGenerator generator = new ScriptedGenerator(properties, recorder);
    private final OrganizationRegistry registry = new OrganizationRegistry();
    private final ProvenanceService service =
            new ProvenanceService(generator, registry, properties, recorder);

    private final SimulatedOrganization orgA = registered(organization(ORG_A));
    private final SimulatedOrganization orgB = registered(organization(ORG_B));

    @Test
    void generateChain_validRequest_generatesThroughProxyUnderOrganizationsNamespace() {
        GenerateChainRequest request = chainOf(2);

        service.generateChain(ORG_A, request);

        assertThat(generator.onlyCall(ChainCall.class)).isEqualTo(
                new ChainCall(proxied(orgA), ORG_A, request.bundleName(), 2, 1, orgA.keyPath()));
    }

    @Test
    void generateChain_lengthAndBranchingOmitted_defaultsToOne() {
        service.generateChain(ORG_A, chainWithDefaults());

        assertThat(generator.onlyCall(ChainCall.class)).satisfies(call -> {
            assertThat(call.length()).isEqualTo(1);
            assertThat(call.branching()).isEqualTo(1);
        });
    }

    @Test
    void generateChain_generatorUploads_returnsBundlesAndSubmissions() {
        generator.uploadsFor(orgA, orgA);

        GenerateChainResponse response = service.generateChain(ORG_A, chainOf(2));

        assertThat(response.bundles()).containsExactly(viewOf(generated("chain0")), viewOf(generated("chain1")));
        assertThat(response.submissions()).containsExactly(acceptedUpload(1, orgA), acceptedUpload(2, orgA));
    }

    @Test
    void linkBundle_versionedAndUnversionedSources_passesEachThroughProxyWithKeyAndVersion() {
        LinkBundleRequest.Source unversioned = sourceOf(ORG_B).build();
        LinkBundleRequest.Source versioned = sourceOf(ORG_A).atVersion("a-v2").build();

        service.linkBundle(ORG_A, link().from(unversioned).from(versioned).branching(2).build());

        assertThat(generator.onlyCall(LinkCall.class)).satisfies(call -> {
            assertThat(call.storage()).isEqualTo(proxied(orgA));
            assertThat(call.keyPath()).isEqualTo(orgA.keyPath());
            assertThat(call.branching()).isEqualTo(2);
            assertThat(call.sources()).containsExactly(
                    linkSource(unversioned, orgB, unversioned.bundleId()),
                    linkSource(versioned, orgA, versioned.versionBundleId()));
        });
    }

    @Test
    void linkBundle_branchingBelowOne_raisesBranchingToOne() {
        service.linkBundle(ORG_A, link().from(sourceOf(ORG_B)).branching(0).build());

        assertThat(generator.onlyCall(LinkCall.class).branching()).isEqualTo(1);
    }

    @Test
    void linkBundle_uploadsToSeveralStores_returnsSourceVersionsAndEverySubmission() {
        LinkBundleRequest request = link().from(sourceOf(ORG_B)).build();
        generator.uploadsFor(orgA, orgB);

        LinkBundleResponse response = service.linkBundle(ORG_A, request);

        assertThat(response.bundleId()).isEqualTo(generated(request.bundleName()).bundleId());
        assertThat(response.connectorIds()).isEqualTo(generated(request.bundleName()).connectorIds());
        assertThat(response.sourceVersions()).containsExactly(entry(
                request.sources().getFirst().bundleId(), versionOf(request.sources().getFirst().bundleId())));
        assertThat(response.submissions()).containsExactly(acceptedUpload(1, orgA), acceptedUpload(2, orgB));
    }

    @Test
    void linkBundle_sourceFromOtherOrganization_recordsStoresOfReceiverAndSources() {
        service.linkBundle(ORG_A, link().from(sourceOf(ORG_B)).build());

        assertThat(generator.storesDuringCall()).containsOnly(
                entry(ORG_A, orgA.storage().baseUrl()), entry(ORG_B, orgB.storage().baseUrl()));
    }

    @Test
    void populateBundle_validRequest_generatesThroughProxyWithRequestedEntities() {
        PopulateBundleRequest request = populate().build();

        service.populateBundle(ORG_A, request);

        assertThat(generator.onlyCall(PopulateCall.class)).isEqualTo(new PopulateCall(proxied(orgA).baseUrl(),
                ORG_A, request.bundleId(), request.connectorId(), request.type(), request.externalId(),
                request.entityCount(), orgA.keyPath()));
    }

    @Test
    void populateBundle_generatorUploads_returnsNewVersionAndSubmissions() {
        PopulateBundleRequest request = populate().build();
        generator.uploadsFor(orgA);

        PopulateBundleResponse response = service.populateBundle(ORG_A, request);

        assertThat(response.versionId()).isEqualTo(versionOf(request.bundleId()));
        assertThat(response.submissions()).containsExactly(acceptedUpload(1, orgA));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void operation_generatorSucceeds_holdsSignersStoreUntilRecordingCloses(Operation operation) {
        operation.runFor(service, ORG_A);

        assertThat(generator.storesDuringCall()).containsEntry(ORG_A, orgA.storage().baseUrl());
        assertThat(recorder.closed()).containsExactly(recorder.onlyRecording());
        assertThat(recorder.storesHeldBy(recorder.onlyRecording())).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void operation_generatorThrows_closesRecording(Operation operation) {
        IllegalStateException failure = new IllegalStateException("generator failed");
        generator.failsWith(failure);

        assertThatThrownBy(() -> operation.runFor(service, ORG_A)).isSameAs(failure);

        assertThat(recorder.closed()).containsExactly(recorder.onlyRecording());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void operation_generatorFailsAfterUploading_attachesRecordingAndSubmissions(Operation operation) {
        GeneratorExecutionException failure = generatorFailure();
        generator.uploadsFor(orgA);
        generator.failsWith(failure);

        assertThatThrownBy(() -> operation.runFor(service, ORG_A)).isSameAs(failure);

        assertThat(failure.recordingId()).isEqualTo(recorder.onlyRecording());
        assertThat(failure.submissions()).containsExactly(acceptedUpload(1, orgA));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void operation_unregisteredOrganization_throwsNotFoundBeforeRecording(Operation operation) {
        assertThatThrownBy(() -> operation.runFor(service, UNREGISTERED))
                .isInstanceOf(OrganizationNotFoundException.class);

        assertNothingRecordedOrGenerated();
    }

    @Test
    void linkBundle_unregisteredSource_throwsNotFoundBeforeRecording() {
        assertThatThrownBy(() -> service.linkBundle(ORG_A, link().from(sourceOf(ORG_B)).from(sourceOf(UNREGISTERED))
                .build()))
                .isInstanceOf(OrganizationNotFoundException.class)
                .hasMessageContaining(UNREGISTERED);

        assertNothingRecordedOrGenerated();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    void operation_invalidRequest_throwsBeforeRecording(Operation invalid, String message) {
        assertThatThrownBy(() -> invalid.runFor(service, ORG_A))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);

        assertNothingRecordedOrGenerated();
    }

    static Stream<Named<Operation>> operations() {
        return Stream.of(
                Named.of("generateChain", generatingChain(chainOf(1))),
                Named.of("linkBundle", linking(link().from(sourceOf(ORG_B)).build())),
                Named.of("populateBundle", populating(populate().build())));
    }

    static Stream<Arguments> invalidRequests() {
        return Stream.of(
                invalid("generateChain without bundleName", generatingChain(chainNamed(" ")),
                        "Field 'bundleName' is required."),
                invalid("linkBundle without bundleName", linking(link().named(null).from(sourceOf(ORG_B)).build()),
                        "Field 'bundleName' is required."),
                invalid("linkBundle without sources", linking(link().build()),
                        "Field 'sources' must contain at least one entry."),
                invalid("linkBundle without source list", linking(link().withoutSourceList().build()),
                        "Field 'sources' must contain at least one entry."),
                invalid("linkBundle source without organizationId", linking(link().from(sourceOf(" ")).build()),
                        "Field 'sources[].organizationId' is required."),
                invalid("linkBundle source without bundleId",
                        linking(link().from(sourceOf(ORG_B).bundleId(null)).build()),
                        "Field 'sources[].bundleId' is required."),
                invalid("populateBundle without bundleId", populating(populate().bundleId(null).build()),
                        "Field 'bundleId' is required."),
                invalid("populateBundle without connectorId", populating(populate().connectorId(" ").build()),
                        "Field 'connectorId' is required."),
                invalid("populateBundle without type", populating(populate().type(null).build()),
                        "Field 'type' is required."),
                invalid("populateBundle without externalId", populating(populate().externalId(null).build()),
                        "Field 'externalId' is required."),
                invalid("populateBundle without entityCount", populating(populate().entityCount(null).build()),
                        "Field 'entityCount' must be greater than 0."),
                invalid("populateBundle of zero entities", populating(populate().entityCount(0).build()),
                        "Field 'entityCount' must be greater than 0."));
    }

    @FunctionalInterface
    interface Operation {

        void runFor(ProvenanceService service, String organizationId);
    }

    private static Operation generatingChain(GenerateChainRequest request) {
        return (service, organizationId) -> service.generateChain(organizationId, request);
    }

    private static Operation linking(LinkBundleRequest request) {
        return (service, organizationId) -> service.linkBundle(organizationId, request);
    }

    private static Operation populating(PopulateBundleRequest request) {
        return (service, organizationId) -> service.populateBundle(organizationId, request);
    }

    private SimulatedOrganization registered(SimulatedOrganization organization) {
        registry.save(organization);
        return organization;
    }

    private StorageEndpoint proxied(SimulatedOrganization organization) {
        return new StorageEndpoint(String.format("%s%s/%s/%s", TestProperties.SIMULATOR_URL, StoreRecordingProxy.PATH,
                recorder.onlyRecording(), organization.organizationId()), organization.storage().namespaceUrl());
    }

    private LinkSource linkSource(LinkBundleRequest.Source source, SimulatedOrganization organization,
            String versionBundleId) {
        return new LinkSource(source.organizationId(), source.bundleId(), source.connectorId(),
                organization.keyPath(), versionBundleId, proxied(organization), Redundancy.NONE);
    }

    private static GeneratedBundleView viewOf(GeneratedBundle bundle) {
        return new GeneratedBundleView(bundle.bundleId(), bundle.connectorIds());
    }

    private void assertNothingRecordedOrGenerated() {
        assertThat(recorder.opened()).isEmpty();
        assertThat(generator.calls()).isEmpty();
    }
}
