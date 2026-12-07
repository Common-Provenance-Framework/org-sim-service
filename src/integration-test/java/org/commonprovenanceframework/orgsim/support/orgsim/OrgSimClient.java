package org.commonprovenanceframework.orgsim.support.orgsim;

import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainRequest;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.RegisterOrganizationRequest;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.assertj.RestTestClientResponse;
import tools.jackson.databind.json.JsonMapper;

public class OrgSimClient {

    private static final String ORGANIZATIONS = "/api/v1/organizations";
    private static final String ORGANIZATION = ORGANIZATIONS + "/{organizationId}";
    private static final String CHAINS = ORGANIZATION + "/chains";
    private static final String LINKED_BUNDLES = ORGANIZATION + "/bundles/link";
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final RestTestClient client;

    public OrgSimClient(RestTestClient client) {
        this.client = client;
    }

    public RestTestClientResponse register(OrganizationData organization) {
        return RestTestClientResponse.from(client.post().uri(ORGANIZATIONS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RegisterOrganizationRequest(organization.id(), organization.storeUrl(), null, null, null))
                .exchange());
    }

    public RestTestClientResponse generateChain(OrganizationData organization, GenerateChainRequest request) {
        return RestTestClientResponse.from(client.post().uri(CHAINS, organization.id())
                .contentType(MediaType.APPLICATION_JSON).body(request).exchange());
    }

    public RestTestClientResponse generateChainFromUnreadableRequest(OrganizationData organization) {
        return RestTestClientResponse.from(client.post().uri(CHAINS, organization.id())
                .contentType(MediaType.APPLICATION_JSON).body("not json").exchange());
    }

    public RestTestClientResponse linkBundle(OrganizationData receiver, LinkBundleRequest request) {
        return RestTestClientResponse.from(client.post().uri(LINKED_BUNDLES, receiver.id())
                .contentType(MediaType.APPLICATION_JSON).body(request).exchange());
    }

    public static <T> T bodyOf(RestTestClientResponse response, Class<T> type) {
        return MAPPER.readValue(response.getExchangeResult().getResponseBodyContent(), type);
    }
}
