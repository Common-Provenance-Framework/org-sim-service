package org.commonprovenanceframework.orgsim.store;

import feign.Response;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.net.URI;

@FeignClient(name = "store", url = "http://store.invalid")
public interface StoreClient {

    @PostMapping(path = "/api/v1/organizations/{organizationId}/documents",
            consumes = MediaType.APPLICATION_JSON_VALUE)
    Response uploadDocument(URI store, @PathVariable String organizationId, @RequestBody DocumentForm document);

    @GetMapping("/api/v1/organizations/{organizationId}/documents/{bundleId}")
    Response getDocument(URI store, @PathVariable String organizationId, @PathVariable String bundleId);
}
