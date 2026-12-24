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

import {NgModule} from "@angular/core";
import {CommonModule} from "@angular/common";
import {PluginTranslatePipeModule} from "@valtimo/plugin";
import {FormModule, InputLabelModule, InputModule as ValtimoInputModule, EditorModule, SelectModule} from "@valtimo/components";
import {RestApiPluginConfigurationComponent} from "./components/rest-api-plugin-configuration/rest-api-plugin-configuration.component";
import {RestGetActionConfigurationComponent} from "./components/rest-get-action-configuration/rest-get-action-configuration.component";
import {RestPostActionConfigurationComponent} from "./components/rest-post-action-configuration/rest-post-action-configuration.component";

@NgModule({
  declarations: [RestApiPluginConfigurationComponent, RestGetActionConfigurationComponent, RestPostActionConfigurationComponent],
  imports: [CommonModule, PluginTranslatePipeModule, FormModule, InputLabelModule, ValtimoInputModule, EditorModule, SelectModule],
  exports: [RestApiPluginConfigurationComponent, RestGetActionConfigurationComponent, RestPostActionConfigurationComponent],
})
export class RestApiPluginModule {
}
