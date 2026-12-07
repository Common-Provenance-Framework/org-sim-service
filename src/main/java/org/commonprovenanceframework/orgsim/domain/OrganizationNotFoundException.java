package org.commonprovenanceframework.orgsim.domain;

public class OrganizationNotFoundException extends RuntimeException {
    public OrganizationNotFoundException(String organizationId) {
        super(String.format("Organization '%s' is not registered with this simulator.", organizationId));
    }
}
