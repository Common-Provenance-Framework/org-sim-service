package org.commonprovenanceframework.orgsim.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainOf;
import static org.commonprovenanceframework.orgsim.support.fixture.OrganizationData.newOrganization;

import org.commonprovenanceframework.orgsim.fixture.StoreAnswers;
import org.commonprovenanceframework.orgsim.support.IntegrationTest;
import org.commonprovenanceframework.orgsim.support.fixture.Issuer;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import org.commonprovenanceframework.orgsim.support.orgsim.OrgSimClient;
import org.commonprovenanceframework.orgsim.support.store.StoreStub;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

@IntegrationTest
class OrganizationIT {

    @Autowired
    private OrgSimClient orgSim;

    @Autowired
    private StoreStub store;

    @Test
    void organizationRegistration_storeAccepts_registersCertificateSignedByIssuer() {
        OrganizationData organization = newOrganization();
        store.acceptsRegistrations();

        var registered = orgSim.register(organization);

        assertThat(registered).hasStatus(HttpStatus.CREATED);
        assertThat(store.registrationsOf(organization)).singleElement().satisfies(registration -> {
            assertThat(Issuer.hasSigned(registration.clientCertificate())).isTrue();
            assertThat(registration.intermediateCertificates()).isEqualTo(Issuer.certificates());
        });
    }

    @Test
    void organizationRegistration_storeRejects_returnsBadGatewayAndRegistersNothing() {
        OrganizationData organization = newOrganization();
        store.rejectsRegistrations();

        var rejected = orgSim.register(organization);

        assertThat(rejected).hasStatus(HttpStatus.BAD_GATEWAY)
                .bodyJson().extractingPath("$.message")
                .isEqualTo(String.format("Generator 'register-org' failed: %s", StoreAnswers.REJECTED));
        assertThat(orgSim.generateChain(organization, chainOf(1))).hasStatus(HttpStatus.NOT_FOUND);
    }
}
