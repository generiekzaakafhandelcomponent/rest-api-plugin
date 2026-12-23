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
import {RestPostActionConfigurationComponent} from "./components/rest-post-action-configuration/rest-post-action-configuration.component";

const restApiPluginSpecification: PluginSpecification = {
  pluginId: "rest-api",
  pluginConfigurationComponent: RestApiPluginConfigurationComponent,
  pluginLogoBase64: REST_API_PLUGIN_LOGO_BASE64,
  functionConfigurationComponents: {
    "rest-post": RestPostActionConfigurationComponent,
  },
  pluginTranslations: {
    nl: {
      title: "REST API plugin",
      description: "Plugin voor het aanroepen van REST API's.",
      configurationTitle: "Configuratienaam",
      apiUrl: "API URL",
      apiUrlTooltip: "Basis-URL, bijv. https://api.example.com. Acties voegen er een pad aan toe; het access token wordt alleen naar deze host gestuurd.",
      authType: "Authenticatie",
      authTypeNone: "Geen",
      authTypeClientSecret: "Client secret (OAuth2 client credentials)",
      authTypePrivateKeyJwt: "Certificaat (Microsoft Entra ID, private_key_jwt)",
      tokenUrl: "OAuth2 token URL",
      tokenUrlTooltip: "Alleen voor andere identity providers dan Microsoft Entra ID. Laat leeg voor Entra ID.",
      tenantId: "Tenant ID (directory ID)",
      clientId: "Client ID (application ID)",
      clientSecret: "Client secret",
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
      "rest-post": "REST POST",
      path: "Pad (relatief aan de API URL)",
      body: "Body (JSON, waarden mogen value resolvers zijn zoals pv:naam of doc:/pad)",
      handledStatusCodes: "Afgehandelde HTTP-foutcodes",
      handledStatusCodesTooltip: "Optioneel, kommagescheiden, bijv. 422,409. Bij deze statussen faalt de taak niet, maar krijgt de resultaat procesvariabele {status, body}, zodat een gateway erop kan routeren. Andere foutcodes laten de taak falen.",
      bpmnErrors: "BPMN-fout per HTTP-foutcode",
      bpmnErrorsTooltip: "Optioneel, kommagescheiden, bijv. 422=VALIDATION_FAILED, 4xx=CLIENT_ERROR. Een exacte code gaat voor een reeks. De resultaat procesvariabele krijgt {status, body}. Let op: vang elke BPMN-fout af met een error boundary event, anders stopt het proces zonder incident.",
    },
    en: {
      title: "REST API plugin",
      description: "Plugin for calling REST APIs.",
      configurationTitle: "Configuration Name",
      apiUrl: "API URL",
      apiUrlTooltip: "Base URL, e.g. https://api.example.com. Actions append a path; the access token is only sent to this host.",
      authType: "Authentication",
      authTypeNone: "None",
      authTypeClientSecret: "Client secret (OAuth2 client credentials)",
      authTypePrivateKeyJwt: "Certificate (Microsoft Entra ID, private_key_jwt)",
      tokenUrl: "OAuth2 token URL",
      tokenUrlTooltip: "Only for identity providers other than Microsoft Entra ID. Leave empty for Entra ID.",
      tenantId: "Tenant ID (directory ID)",
      clientId: "Client ID (application ID)",
      clientSecret: "Client secret",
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
      "rest-post": "REST POST",
      path: "Path (relative to the API URL)",
      body: "Body (JSON, values may be value resolvers such as pv:name or doc:/path)",
      handledStatusCodes: "Handled HTTP error codes",
      handledStatusCodesTooltip: "Optional, comma-separated, e.g. 422,409. For these statuses the task does not fail; the result process variable gets {status, body} so a gateway can route on it. Other error codes fail the task.",
      bpmnErrors: "BPMN error per HTTP error code",
      bpmnErrorsTooltip: "Optional, comma-separated, e.g. 422=VALIDATION_FAILED, 4xx=CLIENT_ERROR. An exact code wins over a range. The result process variable gets {status, body}. Note: catch every BPMN error with an error boundary event, otherwise the process ends without an incident.",
    },
  },
};

export {restApiPluginSpecification};
