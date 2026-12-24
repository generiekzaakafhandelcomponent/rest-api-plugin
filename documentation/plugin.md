# REST API plugin

## Overview

The REST API plugin calls a REST API from a BPMN service task.

## Dependencies

### Backend

```kotlin
dependencies {
    implementation("com.ritense.valtimoplugins:rest-api:1.0.0")
}
```

### Frontend

```json
{
  "dependencies": {
    "@valtimo-plugins/rest-api": "1.0.0"
  }
}
```

In your `app.module.ts`:

```typescript
import {
    RestApiPluginModule, restApiPluginSpecification,
} from '@valtimo-plugins/rest-api';

@NgModule({
    imports: [
        RestApiPluginModule,
    ],
    providers: [
        {
            provide: PLUGIN_TOKEN,
            useValue: [
                restApiPluginSpecification,
            ]
        }
    ]
})
```

## Configuration

| Property      | Type   | Required                                       | Description                                                                                                      |
|---------------|--------|------------------------------------------------|------------------------------------------------------------------------------------------------------------------|
| apiUrl        | string | Yes                                            | Base URL of the REST API, e.g. `https://api.example.com`. Actions only add a path, so the access token is only sent to this host |
| authType      | enum   | Yes                                            | `NONE`, `CLIENT_SECRET` or `PRIVATE_KEY_JWT`                                                                     |
| tokenUrl      | string | `CLIENT_SECRET` with another identity provider | OAuth2 token endpoint of an identity provider other than Microsoft Entra ID. Leave empty for Entra ID            |
| tenantId      | GUID   | `PRIVATE_KEY_JWT`, Entra `CLIENT_SECRET`       | Directory (tenant) ID of the Entra ID app registration                                                           |
| clientId      | string | `CLIENT_SECRET`, `PRIVATE_KEY_JWT`             | Client (application) ID                                                                                          |
| clientSecret  | string | `CLIENT_SECRET`                                | Client secret (stored as a secret)                                                                               |
| privateKey    | PEM    | `PRIVATE_KEY_JWT`                              | RSA private key (at least 2048 bits) as PKCS#8 (`BEGIN PRIVATE KEY`, preferred) or PKCS#1 (`BEGIN RSA PRIVATE KEY`). Not encrypted. Stored as a secret |
| certificate   | PEM    | `PRIVATE_KEY_JWT`                              | Public certificate (`BEGIN CERTIFICATE`) of `privateKey`, as uploaded to the app registration                     |
| resourceUri   | string | `PRIVATE_KEY_JWT`, Entra `CLIENT_SECRET`       | The API to call, e.g. `https://graph.microsoft.com` or `api://<app-id>`. The scope is always `{resourceUri}/.default` |

Properties of other auth types are ignored. The configuration is validated when it is saved; an invalid property fails
the save with an error that starts with the property name, e.g. `tenantId: must be a GUID (directory/tenant ID)`.

### Auth types

**`NONE`**: the REST API is called without an `Authorization` header.

**`CLIENT_SECRET`**: OAuth2 client credentials flow with a client secret. The access token is sent as
`Authorization: Bearer <token>`.

- With `tokenUrl` (any OAuth2 identity provider, e.g. Keycloak): the token is requested from `tokenUrl` with the client
  credentials as HTTP Basic authentication and no scope.
- Without `tokenUrl` (Microsoft Entra ID): the token is requested from
  `https://login.microsoftonline.com/{tenantId}/oauth2/v2.0/token` with `client_id`, `client_secret` and
  `scope={resourceUri}/.default` in the form body.

**`PRIVATE_KEY_JWT`**: OAuth2 client credentials flow against Microsoft Entra ID, authenticated with a signed client
assertion ([RFC 7523](https://www.rfc-editor.org/rfc/rfc7523)) instead of a secret. For every token request the plugin
signs a new JWT with `privateKey` (RS256) with:

- header: `alg=RS256`, `typ=JWT`, `x5t` (SHA-1) and `x5t#S256` (SHA-256) thumbprints of `certificate`
- claims: `iss` and `sub` = `clientId`, `aud` = the token endpoint, `iat`, `nbf`, `exp` = `iat` + 2 minutes, a random `jti`

Only application permissions are supported (no delegated permissions or user context). For both Entra ID variants
the plugin rejects an access token whose `tid` claim differs from `tenantId`, whose `idtyp` claim is present and not `app` (custom APIs
usually omit `idtyp`, which is accepted), or that has an `scp` claim (only user tokens have one).

### Token handling

- Access tokens are cached per configuration and refreshed when less than 30 seconds of their lifetime remain.
  Concurrent service tasks share one token request.
- When the REST API responds with HTTP 401, the cached token is discarded and the request is retried exactly
  once with a new token.
- Token endpoint errors (e.g. `invalid_client`, `unauthorized_client`) fail the service task with the OAuth2 error code
  and the `AADSTS` code, e.g. `Token request to login.microsoftonline.com failed with HTTP 401: invalid_client (AADSTS700027)`.
  Camunda's retry policy then applies and an incident is created. The message never contains the private key, client
  secret, client assertion or access token.
- HTTP 5xx responses and network errors from the token endpoint are retried up to 3 attempts with exponential backoff
  before the service task fails.
- Debug logging (`com.ritense.valtimoplugins.restapi`) shows the auth type, the token endpoint host, the token
  expiry time and the actual URL of every REST call, e.g. `Calling GET https://api.example.com/cases/123?status=open`.
  These URLs can contain personal data, so do not leave debug logging on in production. At info level the plugin logs
  the path as configured, e.g. `/cases/{pv:caseId}`.

### Microsoft Entra ID setup for `PRIVATE_KEY_JWT`

1. Create a key pair and a self-signed certificate, for example:
   ```shell
   openssl req -x509 -newkey rsa:2048 -nodes -keyout private-key.pem -out certificate.pem -days 365 -subj "/CN=valtimo-rest-api"
   ```
2. In the Azure portal, open the app registration (single tenant) and upload `certificate.pem` under
   **Certificates & secrets > Certificates**.
3. Under **API permissions**, add the **application permissions** the REST API requires and click
   **Grant admin consent**.
4. Copy the **Directory (tenant) ID** and **Application (client) ID** from the **Overview** page to `tenantId` and
   `clientId`.
5. In the plugin configuration, select `PRIVATE_KEY_JWT`, paste the contents of `private-key.pem` into `privateKey`
   and of `certificate.pem` into `certificate`, and set `resourceUri` to the API (e.g. `https://graph.microsoft.com`).
6. Check that the SHA-1 thumbprint shown below the certificate field equals the thumbprint shown in Azure.

### Key rotation

1. Create a new key pair and certificate, and upload the new certificate to the app registration next to the old one.
2. Update the plugin configuration with the new `privateKey` and `certificate`. Check the shown thumbprint against Azure.
3. Run a process that uses the configuration and verify that it succeeds.
4. Delete the old certificate from the app registration.

## Actions

### REST POST

Key: `rest-post`. POSTs a JSON body to `{apiUrl}/{path}`, with the access token of the configured authentication as
bearer token (none for `authType` `NONE`), and stores the parsed JSON response in a process variable (`null` when
the response is empty). On HTTP 401 the token is renewed and the request retried once; any other error status fails the
service task, unless it is listed in `handledStatusCodes` or mapped in `bpmnErrors`.

| Parameter                 | Type   | Required | Description                                                                                                  |
|---------------------------|--------|----------|--------------------------------------------------------------------------------------------------------------|
| path                      | string | Yes      | Path relative to `apiUrl`, e.g. `/api/v1/cases`. An absolute URL is refused. May contain [value resolvers](#value-resolvers-in-the-path)                             |
| body                      | string | No       | JSON body. String values with a value resolver prefix (e.g. `pv:caseId`) are resolved at any depth, also in arrays |
| resultProcessVariableName | string | Yes      | Name of the process variable where the response is stored                                                    |
| handledStatusCodes        | string | No       | Comma-separated HTTP error codes (400-599), e.g. `422,409`, that do not fail the task. See below            |
| bpmnErrors                | string | No       | Comma-separated BPMN error code per HTTP error code or range, e.g. `422=VALIDATION_FAILED, 4xx=CLIENT_ERROR`. See below |

### REST PUT

Key: `rest-put`. PUTs a JSON body to `{apiUrl}/{path}`. Parameters, authentication, the retry on HTTP 401 and error
handling are the same as for [REST POST](#rest-post).

### REST GET

Key: `rest-get`. GETs `{apiUrl}/{path}` and stores the parsed JSON response in a process variable (`null` when the
response is empty). Authentication, the retry on HTTP 401 and error handling are the same as for [REST POST](#rest-post).

| Parameter                 | Type   | Required | Description                                                                                                  |
|---------------------------|--------|----------|--------------------------------------------------------------------------------------------------------------|
| path                      | string | Yes      | Path relative to `apiUrl`, e.g. `/api/v1/cases`. An absolute URL is refused. May contain [value resolvers](#value-resolvers-in-the-path)                                  |
| queryParameters           | string | No       | JSON object, e.g. `{"caseId": "pv:caseId", "tag": ["a", "b"]}`. Values with a value resolver prefix are resolved. Values are URL-encoded, a list becomes a repeated parameter and `null` is left out |
| resultProcessVariableName | string | Yes      | Name of the process variable where the response is stored                                                    |
| handledStatusCodes        | string | No       | Same as for REST POST, e.g. `404`                                                                            |
| bpmnErrors                | string | No       | Same as for REST POST, e.g. `404=NOT_FOUND`                                                                  |

### Value resolvers in the path

All actions accept value resolvers in braces in `path`:

| path                                 | Example of the called URL                  |
|--------------------------------------|--------------------------------------------|
| `/cases/{pv:caseId}/notes`           | `{apiUrl}/cases/123/notes`                 |
| `/customers/{doc:/customer/id}`      | `{apiUrl}/customers/42`                    |
| `/cases?reference={pv:reference}`    | `{apiUrl}/cases?reference=A%26B`           |

- Values are URL-encoded, so a `/` or `?` in a value cannot change the path.
- The task fails before the request is sent when a value is empty, `.` or `..`, or when the text in braces is not a value
  resolver.
- Without braces a value resolver only works as the complete path, e.g. `pv:casePath`. That value is used as a path, so
  a `/` in it is kept.

### HTTP errors

These options work the same for all actions.

#### Handling HTTP error codes in the process

For a status listed in `handledStatusCodes` the task completes and the result variable holds
`{"status": <code>, "body": <response body>}`. The body is parsed as JSON when possible, otherwise kept as text
(`null` when empty). Route on it with an exclusive gateway after the task, e.g. `${result.status == 422}`; this
assumes the success response is a JSON object, which then simply has no `status` (unless the API itself returns one).

#### Mapping HTTP error codes to BPMN errors

For a status mapped in `bpmnErrors` the result variable is stored in the same way, and the action then throws a BPMN
error with the mapped error code, which an error boundary event on the task or on a surrounding subprocess can catch.
An exact code (`422`) wins over a range (`4xx` or `5xx`), and `bpmnErrors` wins over `handledStatusCodes`. An invalid
mapping fails the task before the request is sent.

```mermaid
flowchart LR
    A[REST POST<br/>bpmnErrors = 422=VALIDATION_FAILED] --> B[Next task]
    A -. error boundary VALIDATION_FAILED .-> C[Handle validation error]
```

- **Catch every mapped error code.** When no boundary event catches a BPMN error, Operaton ends the process path
  without creating an incident.
- Map `5xx` only on purpose: these errors are often temporary, and a BPMN error skips the engine's retries.
- Timeouts, network errors and failed token requests have no HTTP status of the API and always fail the task.
- Tested with Valtimo 13.58. Versions in which `OperatonEventListener` is `@Transactional` (e.g. 13.1.3) roll back the
  transaction instead of following the boundary event.

## Usage

Link a service task to the `rest-post`, `rest-put` or `rest-get` action, either in the process link screen or as auto-deployed configuration:

```json
{
    "activityId": "create-case",
    "activityType": "bpmn:ServiceTask:start",
    "processLinkType": "plugin",
    "pluginDefinitionKey": "rest-api",
    "pluginActionDefinitionKey": "rest-post",
    "pluginConfigurationId": "<plugin configuration id>",
    "actionProperties": {
        "path": "/api/v1/cases",
        "body": "{\"id\": \"pv:caseId\"}",
        "resultProcessVariableName": "result",
        "handledStatusCodes": "422"
    }
}
```

For `rest-get`, the `actionProperties` are for example:

```json
{
    "path": "/api/v1/cases",
    "queryParameters": "{\"caseId\": \"pv:caseId\"}",
    "resultProcessVariableName": "result",
    "bpmnErrors": "404=NOT_FOUND"
}
```
