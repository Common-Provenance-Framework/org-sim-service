package org.commonprovenanceframework.orgsim.fixture;

import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainRequest;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.PopulateBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.RegisterOrganizationRequest;

import java.util.ArrayList;
import java.util.List;

public final class Requests {

    private Requests() {
    }

    public static GenerateChainRequest chainOf(int length) {
        return new GenerateChainRequest("chain", length, null);
    }

    public static GenerateChainRequest chainNamed(String bundleName) {
        return new GenerateChainRequest(bundleName, 1, null);
    }

    public static GenerateChainRequest chainWithDefaults() {
        return new GenerateChainRequest("chain", null, null);
    }

    public static LinkRequest link() {
        return new LinkRequest();
    }

    public static Source sourceOf(String organizationId) {
        return new Source(organizationId);
    }

    public static PopulateRequest populate() {
        return new PopulateRequest();
    }

    public static Registration issuedRegistration(String organizationId) {
        return new Registration(organizationId);
    }

    public static Registration suppliedRegistration(String organizationId) {
        return new Registration(organizationId).withSuppliedCertificate();
    }

    public static final class Registration {

        private String organizationId;
        private String storageBaseUrl;
        private List<String> intermediateCertificates;
        private String clientCertificate;
        private String clientKey;

        private Registration(String organizationId) {
            this.organizationId = organizationId;
            this.storageBaseUrl = Organizations.storeUrlOf(organizationId);
        }

        private Registration withSuppliedCertificate() {
            this.clientCertificate = String.format("client certificate of %s", organizationId);
            this.clientKey = String.format("client key of %s", organizationId);
            return withIntermediates();
        }

        public Registration withoutOrganizationId() {
            this.organizationId = null;
            return this;
        }

        public Registration withoutStore() {
            this.storageBaseUrl = null;
            return this;
        }

        public Registration withIntermediates() {
            this.intermediateCertificates = List.of(String.format("issuer of %s", organizationId),
                    String.format("issuer of the issuer of %s", organizationId));
            return this;
        }

        public Registration withEmptyIntermediateList() {
            this.intermediateCertificates = List.of();
            return this;
        }

        public Registration withoutIntermediateList() {
            this.intermediateCertificates = null;
            return this;
        }

        public Registration withClientKey() {
            this.clientKey = String.format("client key of %s", organizationId);
            return this;
        }

        public Registration withoutClientKey() {
            this.clientKey = null;
            return this;
        }

        public RegisterOrganizationRequest build() {
            return new RegisterOrganizationRequest(organizationId, storageBaseUrl, intermediateCertificates,
                    clientCertificate, clientKey);
        }
    }

    public static final class LinkRequest {

        private String bundleName = "linked";
        private Integer branching;
        private List<LinkBundleRequest.Source> sources = new ArrayList<>();

        public LinkRequest named(String bundleName) {
            this.bundleName = bundleName;
            return this;
        }

        public LinkRequest branching(Integer branching) {
            this.branching = branching;
            return this;
        }

        public LinkRequest from(Source source) {
            return from(source.build());
        }

        public LinkRequest from(LinkBundleRequest.Source source) {
            sources.add(source);
            return this;
        }

        public LinkRequest withoutSourceList() {
            this.sources = null;
            return this;
        }

        public LinkBundleRequest build() {
            return new LinkBundleRequest(bundleName, branching, sources);
        }
    }

    public static final class Source {

        private final String organizationId;
        private String bundleId;
        private String versionBundleId;

        private Source(String organizationId) {
            this.organizationId = organizationId;
            this.bundleId = String.format("%s-bundle", organizationId);
        }

        public Source bundleId(String bundleId) {
            this.bundleId = bundleId;
            return this;
        }

        public Source atVersion(String versionBundleId) {
            this.versionBundleId = versionBundleId;
            return this;
        }

        public LinkBundleRequest.Source build() {
            return new LinkBundleRequest.Source(organizationId, bundleId, String.format("%s-connector", bundleId),
                    versionBundleId);
        }
    }

    public static final class PopulateRequest {

        private String bundleId = "bundle";
        private String connectorId = "connector";
        private String type = "type";
        private String externalId = "external";
        private Integer entityCount = 3;

        public PopulateRequest bundleId(String bundleId) {
            this.bundleId = bundleId;
            return this;
        }

        public PopulateRequest connectorId(String connectorId) {
            this.connectorId = connectorId;
            return this;
        }

        public PopulateRequest type(String type) {
            this.type = type;
            return this;
        }

        public PopulateRequest externalId(String externalId) {
            this.externalId = externalId;
            return this;
        }

        public PopulateRequest entityCount(Integer entityCount) {
            this.entityCount = entityCount;
            return this;
        }

        public PopulateBundleRequest build() {
            return new PopulateBundleRequest(bundleId, connectorId, type, externalId, entityCount);
        }
    }
}
