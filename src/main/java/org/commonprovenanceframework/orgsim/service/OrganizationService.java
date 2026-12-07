package org.commonprovenanceframework.orgsim.service;

import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.ClientCredentials;
import org.commonprovenanceframework.orgsim.domain.OrganizationRegistry;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.generator.GeneratorClient;
import org.commonprovenanceframework.orgsim.rest.dto.RegisterOrganizationRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OrganizationService {

    private static final Logger log = LoggerFactory.getLogger(OrganizationService.class);

    private final GeneratorClient generatorClient;
    private final OrganizationRegistry registry;
    private final OrgSimProperties properties;
    private final PkiMaterialStore pki;

    public OrganizationService(GeneratorClient generatorClient, OrganizationRegistry registry,
            OrgSimProperties properties, PkiMaterialStore pki) {
        this.generatorClient = generatorClient;
        this.registry = registry;
        this.properties = properties;
        this.pki = pki;
    }

    public void registerOrganization(RegisterOrganizationRequest request) {
        validateRegistration(request);
        String organizationId = request.organizationId();
        StorageEndpoint storage = StorageEndpoint.of(request.storageBaseUrl());

        ClientCredentials credentials;
        if (suppliesCertificate(request)) {
            List<String> chain = pki.writeIntermediateCertificates(organizationId, request.intermediateCertificates());
            credentials = pki.writeClientCredentials(organizationId, request.clientCertificate(), request.clientKey());
            generatorClient.registerWithCertificate(
                    storage.baseUrl(), chain, credentials.certificatePath(), organizationId);
        } else {
            OrgSimProperties.Issuer issuer = properties.issuer();
            credentials = generatorClient.registerWithGeneratedCertificate(
                    storage.baseUrl(), issuer.certificates(), issuer.key(), organizationId);
        }

        registry.save(new SimulatedOrganization(organizationId, storage, credentials.keyPath()));
        log.info("Registered simulated organization '{}' against '{}'", organizationId, storage.baseUrl());
    }

    private static void validateRegistration(RegisterOrganizationRequest request) {
        requireField(request.organizationId(), "organizationId");
        requireField(request.storageBaseUrl(), "storageBaseUrl");
        if (suppliesCertificate(request)) {
            if (isBlank(request.clientKey())) {
                throw new IllegalArgumentException(
                        "Field 'clientKey' is required with a supplied 'clientCertificate'.");
            }
            if (!hasEntries(request.intermediateCertificates())) {
                throw new IllegalArgumentException("""
                        Field 'intermediateCertificates' must contain at least one entry \
                        with a supplied 'clientCertificate'.""");
            }
        } else {
            if (!isBlank(request.clientKey())) {
                throw new IllegalArgumentException(
                        "Field 'clientKey' is only accepted with a supplied 'clientCertificate'.");
            }
            if (hasEntries(request.intermediateCertificates())) {
                throw new IllegalArgumentException("""
                        Field 'intermediateCertificates' is only accepted with a supplied 'clientCertificate'; \
                        an issued certificate is presented with the chain of the simulator's issuer.""");
            }
        }
    }

    private static void requireField(String value, String name) {
        if (isBlank(value)) {
            throw new IllegalArgumentException(String.format("Field '%s' is required.", name));
        }
    }

    private static boolean suppliesCertificate(RegisterOrganizationRequest request) {
        return !isBlank(request.clientCertificate());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean hasEntries(List<String> values) {
        return values != null && !values.isEmpty();
    }
}
