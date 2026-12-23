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

package com.ritense.valtimoplugins.restapi.autoconfiguration

import com.ritense.plugin.service.PluginService
import com.ritense.valtimoplugins.restapi.client.RestApiClient
import com.ritense.valtimoplugins.restapi.plugin.RestApiPluginFactory
import com.ritense.valueresolver.ValueResolverService
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean
import org.springframework.web.client.RestClient

@AutoConfiguration
class RestApiAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(RestApiClient::class)
    fun restApiClient(): RestApiClient = RestApiClient(RestClient.create())

    @Bean
    @ConditionalOnMissingBean(RestApiPluginFactory::class)
    fun restApiPluginFactory(
        pluginService: PluginService,
        restApiClient: RestApiClient,
        valueResolver: ValueResolverService,
    ): RestApiPluginFactory = RestApiPluginFactory(pluginService, restApiClient, valueResolver)
}
