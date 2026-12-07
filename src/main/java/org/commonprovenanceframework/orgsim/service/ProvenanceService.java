package org.commonprovenanceframework.orgsim.service;

import org.commonprovenanceframework.componentsgenerator.core.GeneratedBundle;
import org.commonprovenanceframework.componentsgenerator.core.LinkSource;
import org.commonprovenanceframework.componentsgenerator.core.Redundancy;
import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.OrganizationRegistry;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.generator.GeneratorClient;
import org.commonprovenanceframework.orgsim.generator.GeneratorExecutionException;
import org.commonprovenanceframework.orgsim.recording.Recorded;
import org.commonprovenanceframework.orgsim.recording.RecordingSession;
import org.commonprovenanceframework.orgsim.recording.Submission;
import org.commonprovenanceframework.orgsim.recording.SubmissionRecorder;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainRequest;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainResponse;
import org.commonprovenanceframework.orgsim.rest.dto.GeneratedBundleView;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleResponse;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

@Service
public class ProvenanceService {

    private static final Logger log = LoggerFactory.getLogger(ProvenanceService.class);

    private final GeneratorClient generatorClient;
    private final OrganizationRegistry registry;
    private final OrgSimProperties properties;
    private final SubmissionRecorder recorder;

    public ProvenanceService(GeneratorClient generatorClient, OrganizationRegistry registry,
            OrgSimProperties properties, SubmissionRecorder recorder) {
        this.generatorClient = generatorClient;
        this.registry = registry;
        this.properties = properties;
        this.recorder = recorder;
    }

    public GenerateChainResponse generateChain(String organizationId, GenerateChainRequest request) {
        SimulatedOrganization signer = registry.require(organizationId);
        requireField(request.bundleName(), "bundleName");

        Recorded<List<GeneratedBundle>> chain = recorded(List.of(signer), session -> generatorClient.generateChain(
                session.storage(signer),
                organizationId,
                request.bundleName(),
                request.lengthOrDefault(),
                request.branchingOrDefault(),
                signer.keyPath()));
        return new GenerateChainResponse(toViews(chain.value()), chain.submissions());
    }

    public LinkBundleResponse linkBundle(String organizationId, LinkBundleRequest request) {
        SimulatedOrganization signer = registry.require(organizationId);
        requireField(request.bundleName(), "bundleName");
        if (request.sources() == null || request.sources().isEmpty()) {
            throw new IllegalArgumentException("Field 'sources' must contain at least one entry.");
        }
        List<ResolvedSource> sources = request.sources().stream()
                .map(this::resolveSource)
                .toList();
        List<SimulatedOrganization> organizations = Stream.concat(
                Stream.of(signer), sources.stream().map(ResolvedSource::organization)).toList();

        Recorded<GeneratedBundle> linked = recorded(organizations, session -> generatorClient.linkBundle(
                session.storage(signer),
                organizationId,
                request.bundleName(),
                request.branchingOrDefault(),
                signer.keyPath(),
                sources.stream().map(source -> source.toLinkSource(session)).toList()));

        GeneratedBundle bundle = linked.value();
        log.info("Linked bundle '{}' of organization '{}' to {} source(s)",
                bundle.bundleId(), organizationId, sources.size());
        return new LinkBundleResponse(bundle.bundleId(), bundle.connectorIds(), bundle.sourceVersions(),
                linked.submissions());
    }

    public PopulateBundleResponse populateBundle(String organizationId, PopulateBundleRequest request) {
        SimulatedOrganization signer = registry.require(organizationId);
        requireField(request.bundleId(), "bundleId");
        requireField(request.connectorId(), "connectorId");
        requireField(request.type(), "type");
        requireField(request.externalId(), "externalId");
        if (request.entityCount() == null || request.entityCount() <= 0) {
            throw new IllegalArgumentException("Field 'entityCount' must be greater than 0.");
        }

        Recorded<String> populated = recorded(List.of(signer), session -> generatorClient.populateBundle(
                session.baseUrl(organizationId),
                organizationId,
                request.bundleId(),
                request.connectorId(),
                request.type(),
                request.externalId(),
                request.entityCount(),
                signer.keyPath()));
        return new PopulateBundleResponse(populated.value(), populated.submissions());
    }

    private <T> Recorded<T> recorded(List<SimulatedOrganization> organizations,
            Function<RecordingSession, T> operation) {
        Map<String, String> storeBaseUrls = new HashMap<>();
        organizations.forEach(organization ->
                storeBaseUrls.putIfAbsent(organization.organizationId(), organization.storage().baseUrl()));
        String recordingId = recorder.open(storeBaseUrls);
        T value;
        try {
            value = operation.apply(new RecordingSession(recordingId, properties.proxy().baseUrl()));
        } catch (RuntimeException | Error failure) {
            List<Submission> submissions = recorder.close(recordingId);
            if (failure instanceof GeneratorExecutionException generatorFailure) {
                generatorFailure.attachRecording(recordingId, submissions);
            }
            throw failure;
        }
        return new Recorded<>(value, recorder.close(recordingId));
    }

    private ResolvedSource resolveSource(LinkBundleRequest.Source source) {
        requireField(source.organizationId(), "sources[].organizationId");
        requireField(source.bundleId(), "sources[].bundleId");
        return new ResolvedSource(source, registry.require(source.organizationId()));
    }

    private static void requireField(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(String.format("Field '%s' is required.", name));
        }
    }

    private static List<GeneratedBundleView> toViews(List<GeneratedBundle> generated) {
        return generated.stream()
                .map(bundle -> new GeneratedBundleView(bundle.bundleId(), bundle.connectorIds()))
                .toList();
    }

    private record ResolvedSource(LinkBundleRequest.Source request, SimulatedOrganization organization) {

        LinkSource toLinkSource(RecordingSession session) {
            return new LinkSource(
                    request.organizationId(),
                    request.bundleId(),
                    request.connectorId(),
                    organization.keyPath(),
                    request.versionBundleIdOrDefault(),
                    session.storage(organization),
                    Redundancy.NONE);
        }
    }
}
