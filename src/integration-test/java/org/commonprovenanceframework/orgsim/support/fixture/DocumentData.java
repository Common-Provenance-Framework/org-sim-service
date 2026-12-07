package org.commonprovenanceframework.orgsim.support.fixture;

import org.commonprovenanceframework.orgsim.store.DocumentForm;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

public record DocumentData(String bundleId, DocumentForm form) {

    private static final String SIGNATURE = base64("signature");

    public static DocumentData newDocument() {
        String bundleId = String.format("bundle-%s", UUID.randomUUID().toString().substring(0, 8));
        return new DocumentData(bundleId, form(base64(String.format("{\"bundle\":{\"%s\":{}}}", bundleId))));
    }

    public static DocumentData documentWithGraph(String graphJson) {
        return documentWithEncodedGraph(base64(graphJson));
    }

    public static DocumentData documentWithEncodedGraph(String graph) {
        return new DocumentData(null, form(graph));
    }

    private static DocumentForm form(String graph) {
        return new DocumentForm(graph, "JSON", SIGNATURE);
    }

    private static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
