package org.commonprovenanceframework.orgsim.fixture;

import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.recording.Submission;

public final class Uploads {

    public static final String TRANSPORT_ERROR = "Connection refused";

    private Uploads() {
    }

    public static Submission pendingUpload(int sequence, SimulatedOrganization organization) {
        return upload(sequence, organization, String.format("bundle-%d", sequence), null, null, null);
    }

    public static Submission pendingUploadWithoutBundle(int sequence, SimulatedOrganization organization) {
        return upload(sequence, organization, null, null, null, null);
    }

    public static Submission acceptedUpload(int sequence, SimulatedOrganization organization) {
        return upload(sequence, organization, String.format("bundle-%d", sequence), 201, StoreAnswers.ACCEPTED, null);
    }

    public static Submission rejectedUpload(int sequence, SimulatedOrganization organization) {
        return upload(sequence, organization, String.format("bundle-%d", sequence), 400, StoreAnswers.REJECTED, null);
    }

    public static Submission unansweredUpload(int sequence, SimulatedOrganization organization) {
        return upload(sequence, organization, String.format("bundle-%d", sequence), null, null, TRANSPORT_ERROR);
    }

    private static Submission upload(int sequence, SimulatedOrganization organization, String bundleId,
            Integer status, String answer, String transportError) {
        return new Submission(sequence, organization.organizationId(),
                String.format("%s/api/v1/organizations/%s/documents", organization.storage().baseUrl(),
                        organization.organizationId()),
                bundleId, String.format("graph-%d", sequence), "JSON", String.format("signature-%d", sequence),
                status, answer, transportError);
    }
}
