package org.commonprovenanceframework.orgsim.rest;

import org.commonprovenanceframework.orgsim.service.OrganizationService;
import org.commonprovenanceframework.orgsim.service.ProvenanceService;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainRequest;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainResponse;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleResponse;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleResponse;
import org.commonprovenanceframework.orgsim.rest.dto.RegisterOrganizationRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrgSimController {

    private final OrganizationService organizations;
    private final ProvenanceService provenance;

    public OrgSimController(OrganizationService organizations, ProvenanceService provenance) {
        this.organizations = organizations;
        this.provenance = provenance;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void register(@RequestBody RegisterOrganizationRequest request) {
        organizations.registerOrganization(request);
    }

    @PostMapping("/{organizationId}/chains")
    public GenerateChainResponse generateChain(
            @PathVariable String organizationId,
            @RequestBody GenerateChainRequest request) {
        return provenance.generateChain(organizationId, request);
    }

    @PostMapping("/{organizationId}/bundles/populate")
    public PopulateBundleResponse populateBundle(
            @PathVariable String organizationId,
            @RequestBody PopulateBundleRequest request) {
        return provenance.populateBundle(organizationId, request);
    }

    @PostMapping("/{organizationId}/bundles/link")
    public LinkBundleResponse linkBundle(
            @PathVariable String organizationId,
            @RequestBody LinkBundleRequest request) {
        return provenance.linkBundle(organizationId, request);
    }
}
