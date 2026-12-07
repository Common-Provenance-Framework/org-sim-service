package org.commonprovenanceframework.orgsim.recording;

import feign.Response;
import feign.RetryableException;
import org.commonprovenanceframework.orgsim.store.DocumentForm;
import org.commonprovenanceframework.orgsim.store.StoreClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping(StoreRecordingProxy.PATH + "/{recordingId}/{organizationId}")
public class StoreRecordingProxy {

    public static final String PATH = "/internal/store-proxy";

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final SubmissionRecorder recorder;
    private final StoreClient store;

    public StoreRecordingProxy(SubmissionRecorder recorder, StoreClient store) {
        this.recorder = recorder;
        this.store = store;
    }

    @PostMapping("/api/v1/organizations/{ownerId}/documents")
    public ResponseEntity<byte[]> uploadDocument(@PathVariable String recordingId, @PathVariable String organizationId,
            @PathVariable String ownerId, @RequestBody DocumentForm document) {
        Optional<String> storeBaseUrl = recorder.storeBaseUrl(recordingId, organizationId);
        if (storeBaseUrl.isEmpty()) {
            return notInRecording(recordingId, organizationId);
        }
        String target = String.format("%s/api/v1/organizations/%s/documents", storeBaseUrl.get(), ownerId);
        int sequence;
        try {
            sequence = recorder.begin(recordingId, organizationId, target, bundleId(document.graph()),
                    document.graph(), document.graphFormat(), document.signature()).sequence();
        } catch (IllegalStateException closedMeanwhile) {
            return notInRecording(recordingId, organizationId);
        }
        try (Response answer = store.uploadDocument(URI.create(storeBaseUrl.get()), ownerId, document)) {
            byte[] body = bodyOf(answer);
            recorder.answered(recordingId, sequence, answer.status(), new String(body, StandardCharsets.UTF_8));
            return passedOn(answer, body);
        } catch (RetryableException | IOException unreachable) {
            recorder.failed(recordingId, sequence, describe(unreachable));
            return text(HttpStatus.BAD_GATEWAY, describe(unreachable));
        }
    }

    @GetMapping("/api/v1/organizations/{ownerId}/documents/{bundleId}")
    public ResponseEntity<byte[]> getDocument(@PathVariable String recordingId, @PathVariable String organizationId,
            @PathVariable String ownerId, @PathVariable String bundleId) {
        Optional<String> storeBaseUrl = recorder.storeBaseUrl(recordingId, organizationId);
        if (storeBaseUrl.isEmpty()) {
            return notInRecording(recordingId, organizationId);
        }
        try (Response answer = store.getDocument(URI.create(storeBaseUrl.get()), ownerId, bundleId)) {
            return passedOn(answer, bodyOf(answer));
        } catch (RetryableException | IOException unreachable) {
            return text(HttpStatus.BAD_GATEWAY, describe(unreachable));
        }
    }

    private static String bundleId(String graph) {
        if (graph == null) {
            return null;
        }
        try {
            JsonNode bundles = MAPPER.readTree(Base64.getDecoder().decode(graph)).path("bundle");
            return bundles.isObject() && bundles.size() == 1 ? bundles.propertyNames().iterator().next() : null;
        } catch (IllegalArgumentException | JacksonException unreadable) {
            return null;
        }
    }

    private static byte[] bodyOf(Response answer) throws IOException {
        return answer.body() == null ? new byte[0] : answer.body().asInputStream().readAllBytes();
    }

    private static ResponseEntity<byte[]> passedOn(Response answer, byte[] body) {
        ResponseEntity.BodyBuilder passed = ResponseEntity.status(answer.status());
        answer.headers().getOrDefault(HttpHeaders.CONTENT_TYPE, List.of()).stream().findFirst()
                .ifPresent(contentType -> passed.header(HttpHeaders.CONTENT_TYPE, contentType));
        return passed.body(body);
    }

    private static ResponseEntity<byte[]> notInRecording(String recordingId, String organizationId) {
        return text(HttpStatus.NOT_FOUND, String.format(
                "Recording '%s' has no Store address for organization '%s'.", recordingId, organizationId));
    }

    private static String describe(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private static ResponseEntity<byte[]> text(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.TEXT_PLAIN)
                .body(message.getBytes(StandardCharsets.UTF_8));
    }
}
