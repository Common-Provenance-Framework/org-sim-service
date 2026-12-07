package org.commonprovenanceframework.orgsim.support.store;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import org.commonprovenanceframework.orgsim.fixture.StoreAnswers;
import org.commonprovenanceframework.orgsim.store.DocumentForm;
import org.commonprovenanceframework.orgsim.support.fixture.DocumentData;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class StoreStub {

    private static final String REGISTRATIONS = "/stores/[^/]+/api/v1/organizations";
    private static final String UPLOADS = REGISTRATIONS + "/[^/]+/documents";
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final WireMockServer wireMock;

    public StoreStub(WireMockServer wireMock) {
        this.wireMock = wireMock;
    }

    public void acceptsRegistrations() {
        wireMock.stubFor(post(urlPathMatching(REGISTRATIONS)).willReturn(aResponse().withStatus(201)));
    }

    public void rejectsRegistrations() {
        wireMock.stubFor(post(urlPathMatching(REGISTRATIONS)).willReturn(json(400, StoreAnswers.REJECTED)));
    }

    public void acceptsUploads() {
        wireMock.stubFor(post(urlPathMatching(UPLOADS)).willReturn(json(201, StoreAnswers.ACCEPTED)));
    }

    public void rejectsUploads() {
        wireMock.stubFor(post(urlPathMatching(UPLOADS)).willReturn(json(400, StoreAnswers.REJECTED)));
    }

    public void dropsConnections() {
        wireMock.stubFor(any(urlPathMatching("/stores/.*"))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    public void holds(OrganizationData organization, DocumentData document) {
        wireMock.stubFor(get(urlPathEqualTo(String.format("%s/%s", pathOf(organization), document.bundleId())))
                .willReturn(okJson(MAPPER.writeValueAsString(Map.of("graph", document.form().graph())))));
    }

    public void servesTheDocumentsItReceived() {
        receivedUploads().forEach(upload -> wireMock.stubFor(
                get(urlPathEqualTo(String.format("%s/%s", upload.getUrl(), bundleIdOf(documentOf(upload)))))
                        .willReturn(okJson(MAPPER.writeValueAsString(Map.of("graph", documentOf(upload).graph()))))));
    }

    public List<StoreRegistration> registrationsOf(OrganizationData organization) {
        return wireMock.findAll(postRequestedFor(urlPathEqualTo(
                        String.format("%s/api/v1/organizations", URI.create(organization.storeUrl()).getPath())))
                        .withRequestBody(matchingJsonPath("$.id", equalTo(organization.id()))))
                .stream()
                .map(registration -> MAPPER.readValue(registration.getBody(), StoreRegistration.class))
                .toList();
    }

    public List<DocumentForm> uploadsOf(OrganizationData organization) {
        return receivedUploads().stream()
                .filter(upload -> upload.getUrl().equals(pathOf(organization)))
                .map(StoreStub::documentOf)
                .toList();
    }

    private List<LoggedRequest> receivedUploads() {
        return wireMock.findAll(postRequestedFor(urlPathMatching(UPLOADS))).stream()
                .sorted(Comparator.comparing(LoggedRequest::getLoggedDate))
                .toList();
    }

    private static String pathOf(OrganizationData organization) {
        return URI.create(organization.documentsUrl()).getPath();
    }

    private static DocumentForm documentOf(LoggedRequest upload) {
        return MAPPER.readValue(upload.getBody(), DocumentForm.class);
    }

    private static String bundleIdOf(DocumentForm document) {
        JsonNode bundles = MAPPER.readTree(Base64.getDecoder().decode(document.graph())).path("bundle");
        String qualifiedName = bundles.propertyNames().iterator().next();
        return qualifiedName.substring(qualifiedName.lastIndexOf(':') + 1);
    }

    private static ResponseDefinitionBuilder json(int status, String body) {
        return okJson(body).withStatus(status);
    }
}
