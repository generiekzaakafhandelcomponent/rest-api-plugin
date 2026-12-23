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

package com.ritense.valtimoplugins.restapi.plugin

import com.ritense.plugin.annotation.Plugin
import com.ritense.plugin.annotation.PluginAction
import com.ritense.plugin.annotation.PluginActionProperty
import com.ritense.plugin.annotation.PluginEvent
import com.ritense.plugin.annotation.PluginProperty
import com.ritense.plugin.domain.EventType
import com.ritense.processlink.domain.ActivityTypeWithEventName.SERVICE_TASK_START
import com.ritense.valtimoplugins.restapi.auth.AuthType
import com.ritense.valtimoplugins.restapi.auth.RestApiAuthentication
import com.ritense.valtimoplugins.restapi.client.RestApiClient
import com.ritense.valueresolver.ValueResolverService
import io.github.oshai.kotlinlogging.KotlinLogging
import org.operaton.bpm.engine.delegate.BpmnError
import org.operaton.bpm.engine.delegate.DelegateExecution
import org.springframework.web.client.HttpStatusCodeException
import tools.jackson.module.kotlin.jacksonObjectMapper

private val logger = KotlinLogging.logger {}

@Plugin(
    key = "rest-api",
    title = "REST API plugin",
    description = "Plugin for calling REST APIs.",
)
open class RestApiPlugin(
    private val restApiClient: RestApiClient,
    private val valueResolver: ValueResolverService,
) {
    private val objectMapper = jacksonObjectMapper()

    /** Base URL of the REST API; actions only add a path, so the access token never leaves this host. */
    @PluginProperty(key = "apiUrl", secret = false)
    lateinit var apiUrl: String

    @PluginProperty(key = "authType", secret = false)
    lateinit var authType: AuthType

    @PluginProperty(key = "tokenUrl", required = false, secret = false)
    var tokenUrl: String? = null

    @PluginProperty(key = "clientId", required = false, secret = false)
    var clientId: String? = null

    @PluginProperty(key = "clientSecret", required = false, secret = true)
    var clientSecret: String? = null

    @PluginProperty(key = "tenantId", required = false, secret = false)
    var tenantId: String? = null

    @PluginProperty(key = "resourceUri", required = false, secret = false)
    var resourceUri: String? = null

    @PluginProperty(key = "privateKey", required = false, secret = true)
    var privateKey: String? = null

    @PluginProperty(key = "certificate", required = false, secret = false)
    var certificate: String? = null

    @PluginEvent(invokedOn = [EventType.CREATE, EventType.UPDATE])
    open fun validateAuthentication() {
        authentication()
    }

    @PluginAction(
        key = "rest-post",
        title = "REST POST",
        description = "POSTs a JSON body to a path of the API URL and stores the response in a process variable",
        activityTypes = [SERVICE_TASK_START],
    )
    open fun restPost(
        execution: DelegateExecution,
        @PluginActionProperty path: String,
        @PluginActionProperty body: String?,
        @PluginActionProperty resultProcessVariableName: String,
        @PluginActionProperty handledStatusCodes: String? = null,
        @PluginActionProperty bpmnErrors: String? = null,
    ) {
        val handled = parseStatusCodes(handledStatusCodes)
        val errorCodes = parseBpmnErrors(bpmnErrors)
        require(!path.contains("://")) { "path must be relative to apiUrl, got $path" }
        val url = "${apiUrl.trimEnd('/')}/${path.trimStart('/')}"
        logger.info { "Executing REST POST at $url" }
        val result =
            try {
                restApiClient.post(url, resolveBody(execution, body), authentication())
            } catch (e: HttpStatusCodeException) {
                val status = e.statusCode.value()
                val errorCode = errorCodes["$status"] ?: errorCodes["${status / 100}xx"]
                if (errorCode == null && status !in handled) throw e
                logger.info { "REST POST at $url returned handled status $status" }
                val response = mapOf("status" to status, "body" to parseErrorBody(e.responseBodyAsString))
                if (errorCode != null) {
                    execution.setVariable(resultProcessVariableName, response)
                    throw BpmnError(errorCode, "HTTP $status from $url")
                }
                response
            }
        execution.setVariable(resultProcessVariableName, result)
    }

    private fun parseStatusCodes(value: String?): Set<Int> =
        value
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map {
                it.toIntOrNull()?.takeIf { code -> code in 400..599 }
                    ?: throw IllegalArgumentException(
                        "handledStatusCodes must be comma-separated HTTP error codes (400-599), got '$it'",
                    )
            }.toSet()

    /** Parses e.g. "422=INVALID, 4xx=CLIENT_ERROR" to BPMN error codes per HTTP status or status range. */
    private fun parseBpmnErrors(value: String?): Map<String, String> =
        value
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .associate {
                val match =
                    BPMN_ERROR.matchEntire(it)
                        ?: throw IllegalArgumentException(
                            "bpmnErrors must be comma-separated <HTTP error code or 4xx/5xx>=<BPMN error code>, got '$it'",
                        )
                match.groupValues[1] to match.groupValues[2]
            }

    private fun parseErrorBody(body: String): Any? =
        if (body.isBlank()) null else runCatching { objectMapper.readValue(body, Any::class.java) }.getOrDefault(body)

    /** Properties of other auth types are ignored, because Valtimo keeps stored secrets when the UI clears them. */
    private fun authentication() =
        RestApiAuthentication.of(
            authType,
            tokenUrl,
            tenantId,
            clientId,
            clientSecret,
            privateKey,
            certificate,
            resourceUri,
        )

    /** Resolves value resolver placeholders (e.g. pv:caseId) at any depth of the JSON [body]. */
    private fun resolveBody(
        execution: DelegateExecution,
        body: String?,
    ): Any? {
        if (body.isNullOrBlank()) return null
        val tree: Any = objectMapper.readValue(body, Any::class.java)
        val placeholders = mutableListOf<String>()

        fun collect(value: Any?): Unit =
            when (value) {
                is Map<*, *> -> value.values.forEach(::collect)
                is List<*> -> value.forEach(::collect)
                is String -> if (valueResolver.supportsValue(value)) placeholders += value else Unit
                else -> Unit
            }
        collect(tree)
        if (placeholders.isEmpty()) return tree
        val resolved = valueResolver.resolveValues(execution.processInstanceId, execution, placeholders.distinct())

        fun replace(value: Any?): Any? =
            when (value) {
                is Map<*, *> -> value.mapValues { replace(it.value) }
                is List<*> -> value.map(::replace)
                else -> if (value in resolved) resolved[value] else value
            }
        return replace(tree)
    }

    private companion object {
        val BPMN_ERROR = Regex("""([45](?:\d\d|xx))\s*=\s*([^\s=]+)""")
    }
}
