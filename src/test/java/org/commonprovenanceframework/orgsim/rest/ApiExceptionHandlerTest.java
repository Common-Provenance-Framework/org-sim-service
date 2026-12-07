package org.commonprovenanceframework.orgsim.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.commonprovenanceframework.orgsim.fixture.GeneratorFailures.generatorFailure;
import static org.commonprovenanceframework.orgsim.fixture.GeneratorFailures.generatorTimeout;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_A;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.organization;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.acceptedUpload;

import org.commonprovenanceframework.orgsim.domain.OrganizationNotFoundException;
import org.commonprovenanceframework.orgsim.generator.GeneratorExecutionException;
import org.commonprovenanceframework.orgsim.recording.Submission;
import org.commonprovenanceframework.orgsim.rest.dto.ApiError;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void handleNotFound_unregisteredOrganization_returnsNotFoundWithMessage() {
        OrganizationNotFoundException notFound = new OrganizationNotFoundException(ORG_A);

        ResponseEntity<ApiError> response = handler.handleNotFound(notFound);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().message()).isEqualTo(notFound.getMessage());
    }

    @Test
    void handleBadRequest_invalidRequest_returnsBadRequestWithMessage() {
        IllegalArgumentException invalid = new IllegalArgumentException("Field 'bundleName' is required.");

        ResponseEntity<ApiError> response = handler.handleBadRequest(invalid);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).isEqualTo(invalid.getMessage());
    }

    @Test
    void handleGeneratorFailure_failureWithinRecording_returnsBadGatewayWithSubmissions() {
        GeneratorExecutionException failure = generatorFailure();
        List<Submission> recorded = List.of(acceptedUpload(1, organization(ORG_A)));
        failure.attachRecording("recording", recorded);

        ResponseEntity<ApiError> response = handler.handleGeneratorFailure(failure);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody().message()).isEqualTo(failure.getMessage());
        assertThat(response.getBody().submissions()).isEqualTo(recorded);
    }

    @Test
    void handleGeneratorFailure_timeout_returnsGatewayTimeout() {
        ResponseEntity<ApiError> response = handler.handleGeneratorFailure(generatorTimeout());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
    }

    @Test
    void handleGeneratorFailure_failureOutsideRecording_returnsNoSubmissions() {
        ResponseEntity<ApiError> response = handler.handleGeneratorFailure(generatorFailure());

        assertThat(response.getBody().submissions()).isNull();
    }
}
