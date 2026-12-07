package org.commonprovenanceframework.orgsim.domain;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class OrganizationRegistry {

    private final ConcurrentMap<String, SimulatedOrganization> organizations = new ConcurrentHashMap<>();

    public void save(SimulatedOrganization organization) {
        organizations.put(organization.organizationId(), organization);
    }

    public Optional<SimulatedOrganization> find(String organizationId) {
        return Optional.ofNullable(organizations.get(organizationId));
    }

    public SimulatedOrganization require(String organizationId) {
        return find(organizationId).orElseThrow(() -> new OrganizationNotFoundException(organizationId));
    }

    public boolean contains(String organizationId) {
        return organizations.containsKey(organizationId);
    }
}
