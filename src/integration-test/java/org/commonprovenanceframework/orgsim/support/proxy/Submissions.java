package org.commonprovenanceframework.orgsim.support.proxy;

import org.commonprovenanceframework.orgsim.fixture.StoreAnswers;
import org.commonprovenanceframework.orgsim.recording.Submission;
import org.commonprovenanceframework.orgsim.support.fixture.DocumentData;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;

public final class Submissions {

    private Submissions() {
    }

    public static Submission accepted(int sequence, OrganizationData organization, DocumentData document) {
        return answered(sequence, organization, document, 201, StoreAnswers.ACCEPTED);
    }

    public static Submission rejected(int sequence, OrganizationData organization, DocumentData document) {
        return answered(sequence, organization, document, 400, StoreAnswers.REJECTED);
    }

    private static Submission answered(int sequence, OrganizationData organization, DocumentData document,
                                       int status, String answer) {
        return new Submission(sequence, organization.id(), organization.documentsUrl(), document.bundleId(),
                document.form().graph(), document.form().graphFormat(), document.form().signature(), status, answer,
                null);
    }
}
