# org-sim-service
Organization simulator of the Common Provenance Framework.

org-sim-service plays the organizations (provenance controllers) that submit provenance to CPF Store. For each call it generates CPM bundles with the [CPF Components Generator](https://github.com/Common-Provenance-Framework/CPF-Components-Generator), signs them with the organization's key and submits them to the organization's CPF Store. It records every document the Store receives during the call and returns those submissions, with the Store's answers, in the response.

Its client is the [cpf-e2e-orchestrator](https://github.com/Common-Provenance-Framework/cpf-e2e-orchestrator), which runs end-to-end scenarios through it. Registered organizations are kept in memory only. After a restart, register them again.

## Run with Docker

This repository contains a `Dockerfile` that builds the service and runs it on port `8090`.

### Prerequisites

1. Docker Engine installed on the machine where you run the service. Follow [these](https://docs.docker.com/get-started/get-docker/) instructions.
2. NRO-Service up and running. Follow [these](https://github.com/Common-Provenance-Framework/NRO-Service/blob/main/README.md) instructions.
3. CPF-Store up and running. Follow [these](https://github.com/Common-Provenance-Framework/CPF-Storage/blob/main/README.md) instructions, but start it with `STORE_URL=http://cpf-store:8080/api/v1/`.

The Store accepts a bundle only if the bundle's namespace is the Store's own `STORE_URL`. org-sim-service writes the Store URL it is given into every bundle it generates, and it calls the Store under that same URL. So org-sim-service must reach the Store at exactly its `STORE_URL`. The commands below attach org-sim-service to the `cpf-net` network created by the CPF-Store compose file. On that network the Store is `http://cpf-store:8080`.

### Clone this repository

```bash
git clone git@github.com:Common-Provenance-Framework/org-sim-service.git
```

### Choose the issuer

An organization registered without its own certificate gets a client certificate issued by the simulator. The issuer is an intermediate CA: its certificate, its private key and the chain above it. The Store registers an organization only if its NRO Service trusts the root of that chain.

The image contains a demo issuer in `pki/`: `int2.pem` and `int2.key`, signed by `int1.pem`, which is signed by the *DPD Certificate Authority*. An NRO Service set up with the instructions above trusts its own `cpf-root-ca` instead, so give the simulator an issuer under that root:

1. Generate `int1` and `int2` as described in [Generate intermediate certificates (EC)](https://github.com/Common-Provenance-Framework/CPF-Storage/blob/main/README.md#generate-intermediate-certificates-ec) of CPF-Store.
2. Mount the directory that holds `int1.pem`, `int2.pem` and `int2.key` as `/pki` (see below).

Organizations registered with their own certificate do not use the issuer.

### Build and start

Run commands from the `org-sim-service` root directory.

`ISSUER_DIR` is the directory with your issuer files. With the CPF-Store instructions, it is `sandbox/certs` of CPF-Storage.

```bash
cd org-sim-service
export ISSUER_DIR="$(pwd)/../CPF-Storage/sandbox/certs"
docker build --tag org-sim-service .
docker run --detach --name cpf-org-sim \
  --network cpf-net \
  --publish 8090:8090 \
  --volume "$ISSUER_DIR:/pki:ro" \
  org-sim-service
```

To use the demo issuer, leave out the `--volume` line.

### Verify service

```bash
docker ps --filter name=cpf-org-sim
curl http://localhost:8090/actuator/health
docker logs -f cpf-org-sim
```

The health endpoint answers `{"status":"UP"}`.

### Stop service

```bash
docker rm --force cpf-org-sim
```

Keys and certificates generated for organizations live in `/work` inside the container and are removed with it.

## API Usage Manual

This section builds a provenance chain across two organizations:

1. Register a producer and a consumer organization.
2. Start a chain at the producer.
3. Add described objects to the producer's bundle.
4. Continue the chain at the consumer, linked to the producer's bundle.

The examples use `curl` and `jq` and keep each response in a file, so later steps can read the identifiers from it.

### Prepare your environment

`STORE_BASE_URL` is the Store's `STORE_URL` without `/api/v1/`. The `RUN_ID` suffix gives every walk-through new organization identifiers.

```bash
export ORG_SIM_URL=http://localhost:8090
export STORE_BASE_URL=http://cpf-store:8080
export RUN_ID=$(date +%s)
export PRODUCER_ID="producer-$RUN_ID"
export CONSUMER_ID="consumer-$RUN_ID"
```

### 1) Register Organizations

Each organization is registered with the Store at `storageBaseUrl`. Without a certificate in the request, the simulator issues one with its issuer:

```bash
for ORG_ID in "$PRODUCER_ID" "$CONSUMER_ID"; do
  curl --location "$ORG_SIM_URL/api/v1/organizations" \
    --header "Content-Type: application/json" \
    --write-out "%{http_code}\n" \
    --data "$(jq -n \
      --arg organizationId "$ORG_ID" \
      --arg storageBaseUrl "$STORE_BASE_URL" \
      '{
        organizationId: $organizationId,
        storageBaseUrl: $storageBaseUrl
      }' \
    )"
done
```

Each registration answers `201`.

#### Register with your own certificate

An organization can bring its own certificate instead, for example one generated as in [Generate organization certificate (EC)](https://github.com/Common-Provenance-Framework/CPF-Storage/blob/main/README.md#generate-organization-certificate-ec) of CPF-Store. Send the certificate, its private key and its intermediate certificates, issuer first:

```bash
curl --location "$ORG_SIM_URL/api/v1/organizations" \
  --header "Content-Type: application/json" \
  --write-out "%{http_code}\n" \
  --data "$(jq -n \
    --arg organizationId "$ORG_ID" \
    --arg storageBaseUrl "$STORE_BASE_URL" \
    --arg clientCertificate "$(tr -d '\r' < "./certs/$ORG_ID.pem")" \
    --arg clientKey "$(tr -d '\r' < "./certs/$ORG_ID.key")" \
    --arg int1 "$(tr -d '\r' < ./certs/int1.pem)" \
    --arg int2 "$(tr -d '\r' < ./certs/int2.pem)" \
    '{
      organizationId: $organizationId,
      storageBaseUrl: $storageBaseUrl,
      clientCertificate: $clientCertificate,
      clientKey: $clientKey,
      intermediateCertificates: [$int2, $int1]
    }' \
  )"
```

### 2) Start a Chain

The producer finalizes a bundle that starts a chain. `length` is the number of bundles in the chain, each derived from the one before it. With `length` 1, the bundle id is `bundleName`. With more, the ids are `bundleName0`, `bundleName1` and so on. `branching` is the number of forward connectors on the first bundle; later bundles get one each. Both default to 1.

```bash
curl --location "$ORG_SIM_URL/api/v1/organizations/$PRODUCER_ID/chains" \
  --header "Content-Type: application/json" \
  --data "$(jq -n '{bundleName: "harvest", length: 1, branching: 1}')" \
  > chain.json
jq '.bundles' chain.json

export PRODUCER_BUNDLE_ID=$(jq -r '.bundles[0].bundleId' chain.json)
export PRODUCER_CONNECTOR_ID=$(jq -r '.bundles[0].connectorIds[0]' chain.json)
```

### 3) Add Described Objects

The producer adds `entityCount` entities to the domain-specific part of its bundle, along the forward connector `connectorId`. One of them is the described object, with `type` and `externalId`. The simulator reads `bundleId` from the Store, signs the changed bundle again and stores it as a new version.

```bash
curl --location "$ORG_SIM_URL/api/v1/organizations/$PRODUCER_ID/bundles/populate" \
  --header "Content-Type: application/json" \
  --data "$(jq -n \
    --arg bundleId "$PRODUCER_BUNDLE_ID" \
    --arg connectorId "$PRODUCER_CONNECTOR_ID" \
    '{
      bundleId: $bundleId,
      connectorId: $connectorId,
      type: "sample",
      externalId: "sample-001",
      entityCount: 3
    }' \
  )" \
  > populate.json
jq '.versionId' populate.json

export PRODUCER_VERSION_ID=$(jq -r '.versionId' populate.json)
```

To add more objects later, send the latest version id as `bundleId`.

### 4) Continue the Chain

The consumer finalizes a bundle that continues the chain from one or more precursors. Each source names the precursor bundle, the forward connector the consumer uses, and the precursor's latest version in `versionBundleId`, which defaults to `bundleId`. The simulator also adds the forward link to every precursor and stores it as a new version, signed with the precursor organization's key. Every precursor organization must therefore be registered with this simulator.

```bash
curl --location "$ORG_SIM_URL/api/v1/organizations/$CONSUMER_ID/bundles/link" \
  --header "Content-Type: application/json" \
  --data "$(jq -n \
    --arg organizationId "$PRODUCER_ID" \
    --arg bundleId "$PRODUCER_BUNDLE_ID" \
    --arg connectorId "$PRODUCER_CONNECTOR_ID" \
    --arg versionBundleId "$PRODUCER_VERSION_ID" \
    '{
      bundleName: "processing",
      branching: 1,
      sources: [{
        organizationId: $organizationId,
        bundleId: $bundleId,
        connectorId: $connectorId,
        versionBundleId: $versionBundleId
      }]
    }' \
  )" \
  > link.json
jq '{bundleId, connectorIds, sourceVersions}' link.json
```

`sourceVersions` maps each precursor bundle to the version stored when the forward link was added to it.

### 5) Inspect Submissions

Every response lists the documents the Stores received during the call, in the order they arrived:

```bash
jq '.submissions[] | {sequence, organizationId, bundleId, status, transportError}' link.json
```

## API Reference

| Method | Path | Request | Response |
|---|---|---|---|
| `POST` | `/api/v1/organizations` | `organizationId`, `storageBaseUrl`, optional `clientCertificate`, `clientKey`, `intermediateCertificates` | `201`, no body |
| `POST` | `/api/v1/organizations/{organizationId}/chains` | `bundleName`, optional `length`, `branching` | `bundles[]` with `bundleId` and `connectorIds`, `submissions[]` |
| `POST` | `/api/v1/organizations/{organizationId}/bundles/populate` | `bundleId`, `connectorId`, `type`, `externalId`, `entityCount` | `versionId`, `submissions[]` |
| `POST` | `/api/v1/organizations/{organizationId}/bundles/link` | `bundleName`, optional `branching`, `sources[]` with `organizationId`, `bundleId`, `connectorId`, optional `versionBundleId` | `bundleId`, `connectorIds`, `sourceVersions`, `submissions[]` |
| `GET` | `/actuator/health` | | Service health |

Calls for one organization run one at a time. The generator reaches the Stores through `/internal/store-proxy/**`, which records the submissions. That path is internal to the service and not meant for clients.

### Registration

| Field | Description |
|---|---|
| `organizationId` | Required. Identifier of the organization, used with the Store and as the subject of an issued certificate |
| `storageBaseUrl` | Required. The organization's CPF Store: its `STORE_URL` without `/api/v1/`, reachable from org-sim-service |
| `clientCertificate` | Optional PEM client certificate. Without it, the simulator issues one with its issuer |
| `clientKey` | PEM private key of `clientCertificate`. Required with `clientCertificate`, rejected without it |
| `intermediateCertificates` | PEM intermediate certificates of `clientCertificate`, issuer first. At least one is required with `clientCertificate`; rejected without it |

### Submissions

| Field | Description |
|---|---|
| `sequence` | Position in the order the Stores received the documents, starting at 1 |
| `organizationId` | The organization whose Store received the document |
| `target` | The Store URL the document was posted to |
| `bundleId` | The bundle id read from the submitted document |
| `graph`, `graphFormat`, `signature` | The document as submitted: base64 graph, its format and its signature |
| `status`, `responseBody` | The Store's answer. `null` if the Store was not reached |
| `transportError` | Why the Store could not be reached. `null` if it answered |

### Errors

Errors are returned as JSON with `timestamp`, `status`, `error` and `message`.

| Status | Cause |
|---|---|
| `400` | A field is missing or invalid |
| `404` | The organization is not registered with this simulator |
| `502` | The generator failed, for example because the Store rejected a document |
| `504` | The generator did not finish within `ORGSIM_GENERATOR_TIMEOUT` seconds |

For `chains`, `bundles/populate` and `bundles/link`, `502` and `504` responses also carry the `submissions` made before the failure.

## Deploy with Helm

Every push to `main` publishes the image and the chart to `cerit.io/commonprovenanceframework`. In the CPF environments, org-sim-service is deployed by [CPF-Gitops](https://github.com/Common-Provenance-Framework/CPF-Gitops).

The chart mounts the issuer from the Secret `org-pki`. Create it from the directory with your issuer files, then install the chart:

```bash
kubectl create secret generic org-pki \
  --namespace cpf \
  --from-file=int1.pem \
  --from-file=int2.pem \
  --from-file=int2.key

helm upgrade --install org-sim-service oci://cerit.io/commonprovenanceframework/org-sim-service \
  --namespace cpf
```

To use the demo issuer from the image, skip the Secret and add `--set pki.existingSecret.name=`. Other settings go under `config` in [`helm/values.yaml`](helm/values.yaml).

## Build and Test

The build needs JDK 25.

```bash
./mvnw verify
```

Unit tests (`*Test`) live in `src/test`. Integration tests (`*IT`) live in `src/integration-test` and run the service against a WireMock Store.

To run the service without Docker:

```bash
./mvnw spring-boot:run
```

It runs on port `8090` with the demo issuer. Running on your machine, it can use a Store started with `STORE_URL=http://localhost:8081/api/v1/`, as in the CPF-Store instructions, with `storageBaseUrl` `http://localhost:8081`.
