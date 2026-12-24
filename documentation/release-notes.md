# Release notes

Overzicht van wijzigingen per versie van de REST API plugin.

## 0.0.1

Eerste opzet

- Actie `rest-post` (REST POST): stuurt een JSON body naar `{apiUrl}/{path}` en slaat het antwoord op in een
  procesvariabele. Met `handledStatusCodes` kan het proces zelf op HTTP-foutcodes reageren; met `bpmnErrors` wordt een
  HTTP-foutcode vertaald naar een BPMN-fout, die met een error boundary event is af te vangen.
- Actie `rest-get` (REST GET): haalt `{apiUrl}/{path}` op, met optionele `queryParameters`, en slaat het antwoord op in
  een procesvariabele. Authenticatie en foutafhandeling zijn gelijk aan `rest-post`.
- Value resolvers tussen accolades in het pad van beide acties, bijv. `/cases/{pv:caseId}`.
- Authenticatie: geen, client secret (OAuth2 client credentials, ook Microsoft Entra ID) of certificaat
  (Microsoft Entra ID, `private_key_jwt`).
