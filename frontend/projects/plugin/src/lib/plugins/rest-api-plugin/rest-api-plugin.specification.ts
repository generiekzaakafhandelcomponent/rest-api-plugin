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

const restApiPluginSpecification: PluginSpecification = {
  pluginId: "rest-api",
  pluginConfigurationComponent: RestApiPluginConfigurationComponent,
  pluginLogoBase64: REST_API_PLUGIN_LOGO_BASE64,
  functionConfigurationComponents: {},
  pluginTranslations: {
    nl: {
      title: "REST API plugin",
      description: "Plugin voor het aanroepen van REST API's.",
      configurationTitle: "Configuratienaam",
      apiUrl: "API URL",
    },
    en: {
      title: "REST API plugin",
      description: "Plugin for calling REST APIs.",
      configurationTitle: "Configuration Name",
      apiUrl: "API URL",
    },
  },
};

export {restApiPluginSpecification};
