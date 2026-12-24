/*
 * Copyright 2026 Ritense BV, the Netherlands.
 *
 * Licensed under EUPL, Version 1.2 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import {PluginSpecification} from "@valtimo/plugin";
import {RestApiPluginConfigurationComponent} from "./components/rest-api-plugin-configuration/rest-api-plugin-configuration.component";
import {REST_API_PLUGIN_LOGO_BASE64} from "./assets";
import {RestGetActionConfigurationComponent} from "./components/rest-get-action-configuration/rest-get-action-configuration.component";
import {RestPostActionConfigurationComponent} from "./components/rest-post-action-configuration/rest-post-action-configuration.component";

const restApiPluginSpecification: PluginSpecification = {
  pluginId: "rest-api",
  pluginConfigurationComponent: RestApiPluginConfigurationComponent,
  pluginLogoBase64: REST_API_PLUGIN_LOGO_BASE64,
  functionConfigurationComponents: {
    "rest-get": RestGetActionConfigurationComponent,
    "rest-post": RestPostActionConfigurationComponent,
    // PUT has the same properties as POST.
    "rest-put": RestPostActionConfigurationComponent,
  },
  pluginTranslations: {
    nl: {
      title: "REST API plugin",
      description: "Plugin voor het aanroepen van REST API's.",
      configurationTitle: "Configuratienaam",
      configurationTitleTooltip: "Herkenbare naam voor deze API, bijv. Zaken API (test).",
      apiUrl: "API URL",
      apiUrlTooltip: "Basis-URL, bijv. https://api.example.com. Acties voegen er een pad aan toe; het access token wordt alleen naar deze host gestuurd.",
      authType: "Authenticatie",
      authTypeTooltip: "Bijv. Geen voor een open API, Client secret voor Keycloak of Entra ID, Certificaat voor Entra ID zonder secret.",
      authTypeNone: "Geen",
      authTypeClientSecret: "Client secret (OAuth2 client credentials)",
      authTypePrivateKeyJwt: "Certificaat (Microsoft Entra ID, private_key_jwt)",
      tokenUrl: "OAuth2 token URL",
      tokenUrlTooltip: "Alleen voor andere identity providers dan Microsoft Entra ID, bijv. https://keycloak.example.com/realms/valtimo/protocol/openid-connect/token. Laat leeg voor Entra ID.",
      tenantId: "Tenant ID (directory ID)",
      tenantIdTooltip: "GUID van de Entra ID-tenant, bijv. 11111111-2222-3333-4444-555555555555.",
      clientId: "Client ID (application ID)",
      clientIdTooltip: "Bijv. valtimo-client (Keycloak) of een GUID (Entra ID).",
      clientSecret: "Client secret",
      clientSecretTooltip: "De waarde van het secret, niet het secret ID. Wordt versleuteld opgeslagen.",
      resourceUri: "Resource URI",
      resourceUriTooltip: "De API waarvoor een token wordt aangevraagd, bijv. https://graph.microsoft.com of api://<app-id>. De scope wordt {resourceUri}/.default.",
      privateKey: "Private key (PEM)",
      privateKeyTooltip: "RSA private key (minimaal 2048 bits) die bij het certificaat hoort. De private key blijft in Valtimo en wordt nooit naar Azure geüpload; alleen het certificaat wordt geüpload. PKCS#8 (BEGIN PRIVATE KEY) of PKCS#1 (BEGIN RSA PRIVATE KEY), zonder wachtwoord. Wordt versleuteld opgeslagen.",
      certificate: "Publiek certificaat (PEM)",
      certificateTooltip: "Het publieke certificaat dat bij de private key hoort en is geüpload onder Certificates & secrets van de Azure app registratie. Controleer de getoonde SHA-1 thumbprint met Azure.",
      certificateThumbprint: "SHA-1 thumbprint (vergelijk met Azure)",
      certificateExpiry: "Certificaat verloopt op",
      invalidTenantId: "Tenant ID moet een GUID zijn",
      invalidResourceUri: "Geef de resource URI op zonder /.default",
      invalidPrivateKey: "Verwacht een PEM private key (BEGIN PRIVATE KEY of BEGIN RSA PRIVATE KEY)",
      invalidCertificate: "Verwacht een PEM certificaat (BEGIN CERTIFICATE)",
      resultProcessVariableName: "Resultaat procesvariabele",
      resultProcessVariableNameTooltip: "Bijv. apiResult. Daarna te gebruiken als pv:apiResult of in een gateway, bijv. ${apiResult.status == 422}.",
      "rest-get": "REST GET",
      "rest-post": "REST POST",
      "rest-put": "REST PUT",
      path: "Pad (relatief aan de API URL)",
      pathTooltip: "Zet value resolvers tussen accolades, bijv. /cases/{pv:caseId} of /customers/{doc:/customer/id}. doc: leest een veld uit het document, niet het ID van het dossier. De waarde wordt URL-gecodeerd; de taak faalt als de waarde leeg is.",
      queryParameters: "Queryparameters (JSON-object, waarden mogen value resolvers zijn zoals pv:naam of doc:/pad)",
      queryParametersTooltip: "Optioneel, bijv. {\"status\": \"open\", \"caseId\": \"pv:caseId\", \"tag\": [\"a\", \"b\"]} wordt ?status=open&caseId=123&tag=a&tag=b. Lege (null) waarden worden weggelaten.",
      body: "Body (JSON, waarden mogen value resolvers zijn zoals pv:naam of doc:/pad)",
      bodyTooltip: "Optioneel, bijv. {\"id\": \"pv:caseId\", \"customer\": {\"name\": \"doc:/name\"}}. Zonder body wordt {} verstuurd.",
      handledStatusCodes: "Afgehandelde HTTP-foutcodes",
      handledStatusCodesTooltip: "Optioneel, kommagescheiden, bijv. 422,409. Bij deze statussen faalt de taak niet, maar krijgt de resultaat procesvariabele {status, body}, zodat een gateway erop kan routeren. Andere foutcodes laten de taak falen.",
      bpmnErrors: "BPMN-fout per HTTP-foutcode",
      bpmnErrorsTooltip: "Optioneel, kommagescheiden, bijv. 422=VALIDATION_FAILED, 4xx=CLIENT_ERROR. Een exacte code gaat voor een reeks. De resultaat procesvariabele krijgt {status, body}. Let op: vang elke BPMN-fout af met een error boundary event, anders stopt het proces zonder incident.",
    },
    en: {
      title: "REST API plugin",
      description: "Plugin for calling REST APIs.",
      configurationTitle: "Configuration Name",
      configurationTitleTooltip: "Recognisable name for this API, e.g. Cases API (test).",
      apiUrl: "API URL",
      apiUrlTooltip: "Base URL, e.g. https://api.example.com. Actions append a path; the access token is only sent to this host.",
      authType: "Authentication",
      authTypeTooltip: "E.g. None for an open API, Client secret for Keycloak or Entra ID, Certificate for Entra ID without a secret.",
      authTypeNone: "None",
      authTypeClientSecret: "Client secret (OAuth2 client credentials)",
      authTypePrivateKeyJwt: "Certificate (Microsoft Entra ID, private_key_jwt)",
      tokenUrl: "OAuth2 token URL",
      tokenUrlTooltip: "Only for identity providers other than Microsoft Entra ID, e.g. https://keycloak.example.com/realms/valtimo/protocol/openid-connect/token. Leave empty for Entra ID.",
      tenantId: "Tenant ID (directory ID)",
      tenantIdTooltip: "GUID of the Entra ID tenant, e.g. 11111111-2222-3333-4444-555555555555.",
      clientId: "Client ID (application ID)",
      clientIdTooltip: "E.g. valtimo-client (Keycloak) or a GUID (Entra ID).",
      clientSecret: "Client secret",
      clientSecretTooltip: "The value of the secret, not the secret ID. Stored encrypted.",
      resourceUri: "Resource URI",
      resourceUriTooltip: "The API to request a token for, e.g. https://graph.microsoft.com or api://<app-id>. The scope becomes {resourceUri}/.default.",
      privateKey: "Private key (PEM)",
      privateKeyTooltip: "RSA private key (at least 2048 bits) that belongs to the certificate. The private key stays in Valtimo and is never uploaded to Azure; only the certificate is uploaded. PKCS#8 (BEGIN PRIVATE KEY) or PKCS#1 (BEGIN RSA PRIVATE KEY), without passphrase. Stored encrypted.",
      certificate: "Public certificate (PEM)",
      certificateTooltip: "The public certificate that belongs to the private key, as uploaded under Certificates & secrets of the Azure app registration. Check the SHA-1 thumbprint shown below against Azure.",
      certificateThumbprint: "SHA-1 thumbprint (compare with Azure)",
      certificateExpiry: "Certificate expires on",
      invalidTenantId: "Tenant ID must be a GUID",
      invalidResourceUri: "Enter the resource URI without /.default",
      invalidPrivateKey: "Expected a PEM private key (BEGIN PRIVATE KEY or BEGIN RSA PRIVATE KEY)",
      invalidCertificate: "Expected a PEM certificate (BEGIN CERTIFICATE)",
      resultProcessVariableName: "Result process variable",
      resultProcessVariableNameTooltip: "E.g. apiResult. Use it afterwards as pv:apiResult or in a gateway, e.g. ${apiResult.status == 422}.",
      "rest-get": "REST GET",
      "rest-post": "REST POST",
      "rest-put": "REST PUT",
      path: "Path (relative to the API URL)",
      pathTooltip: "Put value resolvers in braces, e.g. /cases/{pv:caseId} or /customers/{doc:/customer/id}. doc: reads a field of the document, not the ID of the case. The value is URL-encoded; the task fails when it is empty.",
      queryParameters: "Query parameters (JSON object, values may be value resolvers such as pv:name or doc:/path)",
      queryParametersTooltip: "Optional, e.g. {\"status\": \"open\", \"caseId\": \"pv:caseId\", \"tag\": [\"a\", \"b\"]} becomes ?status=open&caseId=123&tag=a&tag=b. Empty (null) values are left out.",
      body: "Body (JSON, values may be value resolvers such as pv:name or doc:/path)",
      bodyTooltip: "Optional, e.g. {\"id\": \"pv:caseId\", \"customer\": {\"name\": \"doc:/name\"}}. Without a body, {} is sent.",
      handledStatusCodes: "Handled HTTP error codes",
      handledStatusCodesTooltip: "Optional, comma-separated, e.g. 422,409. For these statuses the task does not fail; the result process variable gets {status, body} so a gateway can route on it. Other error codes fail the task.",
      bpmnErrors: "BPMN error per HTTP error code",
      bpmnErrorsTooltip: "Optional, comma-separated, e.g. 422=VALIDATION_FAILED, 4xx=CLIENT_ERROR. An exact code wins over a range. The result process variable gets {status, body}. Note: catch every BPMN error with an error boundary event, otherwise the process ends without an incident.",
    },
  },
};

export {restApiPluginSpecification};
