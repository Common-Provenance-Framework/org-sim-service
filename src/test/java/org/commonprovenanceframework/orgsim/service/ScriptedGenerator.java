package org.commonprovenanceframework.orgsim.service;

import static org.commonprovenanceframework.orgsim.fixture.Uploads.acceptedUpload;

import org.commonprovenanceframework.componentsgenerator.core.GeneratedBundle;
import org.commonprovenanceframework.componentsgenerator.core.LinkSource;
import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.ClientCredentials;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.fixture.Recordings;
import org.commonprovenanceframework.orgsim.generator.GeneratorClient;
import org.commonprovenanceframework.orgsim.recording.Submission;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

class ScriptedGenerator extends GeneratorClient {

    record IssuedRegistrationCall(String storageBaseUrl, List<String> issuerCertificates, String issuerKey,
            String organizationId) {
    }

    record SuppliedRegistrationCall(String storageBaseUrl, List<String> intermediateCertificates,
            String clientCertificate, String organizationId) {
    }

    record ChainCall(StorageEndpoint storage, String organizationId, String bundleName, int length, int branching,
            String keyPath) {
    }

    record LinkCall(StorageEndpoint storage, String organizationId, String bundleName, int branching, String keyPath,
            List<LinkSource> sources) {
    }

    record PopulateCall(String storageBaseUrl, String organizationId, String bundleId, String connectorId, String type,
            String externalId, int entityCount, String keyPath) {
    }

    private final Path workDirectory;
    private final ObservedRecorder recorder;
    private final List<Record> calls = new ArrayList<>();
    private List<SimulatedOrganization> uploaders = List.of();
    private RuntimeException failure;
    private Map<String, String> storesDuringCall = Map.of();

    ScriptedGenerator(OrgSimProperties properties) {
        this(properties, new ObservedRecorder());
    }

    ScriptedGenerator(OrgSimProperties properties, ObservedRecorder recorder) {
        super(properties);
        this.workDirectory = properties.workDirectory();
        this.recorder = recorder;
    }

    void uploadsFor(SimulatedOrganization... organizations) {
        this.uploaders = List.of(organizations);
    }

    void failsWith(RuntimeException failure) {
        this.failure = failure;
    }

    List<Record> calls() {
        return calls;
    }

    <T extends Record> T onlyCall(Class<T> type) {
        return type.cast(calls.getFirst());
    }

    Map<String, String> storesDuringCall() {
        return storesDuringCall;
    }

    ClientCredentials issuedCredentialsOf(String organizationId) {
        return new ClientCredentials(
                workDirectory.resolve("certificates").resolve(String.format("%s.pem", organizationId)).toString(),
                workDirectory.resolve("keys").resolve(String.format("%s.key", organizationId)).toString());
    }

    static GeneratedBundle generated(String bundleName) {
        return new GeneratedBundle(bundleName, idOf(bundleName), List.of(connectorOf(bundleName)), Map.of());
    }

    static String versionOf(String bundleId) {
        return String.format("%s-v2", bundleId);
    }

    @Override
    public ClientCredentials registerWithGeneratedCertificate(String storageBaseUrl, List<String> issuerCertificates,
            String issuerKey, String organizationId) {
        calls.add(new IssuedRegistrationCall(storageBaseUrl, issuerCertificates, issuerKey, organizationId));
        failIfAsked();
        return issuedCredentialsOf(organizationId);
    }

    @Override
    public void registerWithCertificate(String storageBaseUrl, List<String> intermediateCertificates,
            String clientCertificate, String organizationId) {
        calls.add(new SuppliedRegistrationCall(storageBaseUrl, intermediateCertificates, clientCertificate,
                organizationId));
        failIfAsked();
    }

    @Override
    public List<GeneratedBundle> generateChain(StorageEndpoint storage, String organizationId, String bundleName,
            int length, int branching, String keyPath) {
        run(new ChainCall(storage, organizationId, bundleName, length, branching, keyPath));
        return IntStream.range(0, length).mapToObj(index -> generated(String.format("%s%d", bundleName, index)))
                .toList();
    }

    @Override
    public GeneratedBundle linkBundle(StorageEndpoint storage, String organizationId, String bundleName,
            int branching, String keyPath, List<LinkSource> sources) {
        run(new LinkCall(storage, organizationId, bundleName, branching, keyPath, sources));
        Map<String, String> sourceVersions = new LinkedHashMap<>();
        sources.forEach(source -> sourceVersions.put(source.bundleId(), versionOf(source.bundleId())));
        return new GeneratedBundle(bundleName, idOf(bundleName), List.of(connectorOf(bundleName)), sourceVersions);
    }

    @Override
    public String populateBundle(String storageBaseUrl, String organizationId, String bundleId, String connectorId,
            String type, String externalId, int entityCount, String keyPath) {
        run(new PopulateCall(storageBaseUrl, organizationId, bundleId, connectorId, type, externalId, entityCount,
                keyPath));
        return versionOf(bundleId);
    }

    private void run(Record call) {
        calls.add(call);
        String recordingId = recorder.lastRecording();
        storesDuringCall = recorder.storesHeldBy(recordingId);
        for (int index = 0; index < uploaders.size(); index++) {
            Submission upload = acceptedUpload(index + 1, uploaders.get(index));
            Submission begun = Recordings.begin(recorder, recordingId, upload);
            recorder.answered(recordingId, begun.sequence(), upload.status(), upload.responseBody());
        }
        failIfAsked();
    }

    private void failIfAsked() {
        if (failure != null) {
            throw failure;
        }
    }

    private static String idOf(String bundleName) {
        return String.format("%s-id", bundleName);
    }

    private static String connectorOf(String bundleName) {
        return String.format("%s-connector", bundleName);
    }
}
