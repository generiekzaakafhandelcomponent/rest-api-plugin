# REST API Plugin

A Valtimo plugin for calling REST APIs from a BPMN service task.

## Plugin action: REST POST

The `rest-post` action POSTs a JSON body to `{apiUrl}/{path}` and stores the JSON response in a process variable. Link it
to the start of a service task.

| Property                    | Required | Description                                                                                       |
|-----------------------------|----------|---------------------------------------------------------------------------------------------------|
| `path`                      | Yes      | Path relative to the `apiUrl` of the plugin configuration, e.g. `/api/v1/cases`                   |
| `body`                      | No       | JSON body. Values such as `pv:caseId` or `doc:/path` are resolved at any depth                    |
| `resultProcessVariableName` | Yes      | Process variable that receives the response                                                       |
| `handledStatusCodes`        | No       | HTTP error codes that do not fail the task, e.g. `422,409`                                        |
| `bpmnErrors`                | No       | BPMN error code per HTTP error code or range, e.g. `422=VALIDATION_FAILED, 4xx=CLIENT_ERROR`      |

The plugin configuration sets `apiUrl` and the authentication: `NONE`, `CLIENT_SECRET` (OAuth2 client credentials) or
`PRIVATE_KEY_JWT` (Microsoft Entra ID with a certificate). See [Configuration](documentation/plugin.md#configuration).

### HTTP errors and BPMN errors

| HTTP error status              | What happens                                                                                      |
|--------------------------------|---------------------------------------------------------------------------------------------------|
| Mapped in `bpmnErrors`         | The result variable gets `{status, body}` and the action throws the BPMN error                    |
| Listed in `handledStatusCodes` | The result variable gets `{status, body}` and the process continues, so a gateway can route on it |
| Anything else                  | The task fails                                                                                    |

`bpmnErrors` wins over `handledStatusCodes`, and an exact code (`422`) wins over a range (`4xx`, `5xx`).

```mermaid
flowchart LR
    A[REST POST<br/>bpmnErrors = 422=VALIDATION_FAILED] --> B[Next task]
    A -. error boundary VALIDATION_FAILED .-> C[Handle validation error]
```

> **Catch every mapped error** with an error boundary event on the task or on a surrounding subprocess. When nothing
> catches a BPMN error, the process path ends without an incident.

- Map `5xx` only on purpose: these errors are often temporary, and a BPMN error skips the engine's retries.
- Timeouts, network errors and failed token requests are never mapped; they always fail the task.
- Tested with Valtimo 13.58. Some older versions (e.g. 13.1.3) roll back the transaction instead of following the
  boundary event.

See the [plugin reference](documentation/plugin.md#mapping-http-error-codes-to-bpmn-errors) for details and an example
process link.

## Getting started

Follow the [Getting Started](documentation/getting-started.md) guide for setup and development instructions.

## Documentation

- [Getting Started](documentation/getting-started.md) — setup and development instructions
- [Example Application](documentation/example-application.md) — running the example app locally
- [REST API plugin](documentation/plugin.md) — plugin reference
- [Release notes](documentation/release-notes.md) — versiegeschiedenis en wijzigingen

## Contact

-- naam contactpersoon (bedrijfsnaam)
