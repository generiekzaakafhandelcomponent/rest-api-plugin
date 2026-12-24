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
    ) = call(execution, "POST", path, resultProcessVariableName, handledStatusCodes, bpmnErrors) { url, variables ->
        restApiClient.post(url, resolveJson(execution, body), authentication(), variables)
    }

    @PluginAction(
        key = "rest-put",
        title = "REST PUT",
        description = "PUTs a JSON body to a path of the API URL and stores the response in a process variable",
        activityTypes = [SERVICE_TASK_START],
    )
    open fun restPut(
        execution: DelegateExecution,
        @PluginActionProperty path: String,
        @PluginActionProperty body: String?,
        @PluginActionProperty resultProcessVariableName: String,
        @PluginActionProperty handledStatusCodes: String? = null,
        @PluginActionProperty bpmnErrors: String? = null,
    ) = call(execution, "PUT", path, resultProcessVariableName, handledStatusCodes, bpmnErrors) { url, variables ->
        restApiClient.put(url, resolveJson(execution, body), authentication(), variables)
    }

    @PluginAction(
        key = "rest-get",
        title = "REST GET",
        description = "GETs a path of the API URL and stores the response in a process variable",
        activityTypes = [SERVICE_TASK_START],
    )
    open fun restGet(
        execution: DelegateExecution,
        @PluginActionProperty path: String,
        @PluginActionProperty queryParameters: String?,
        @PluginActionProperty resultProcessVariableName: String,
        @PluginActionProperty handledStatusCodes: String? = null,
        @PluginActionProperty bpmnErrors: String? = null,
    ) = call(execution, "GET", path, resultProcessVariableName, handledStatusCodes, bpmnErrors) { url, variables ->
        restApiClient.get(url, resolveQueryParameters(execution, queryParameters), authentication(), variables)
    }

    /** Runs [request] and stores its response, or maps its HTTP error status as configured. */
    private fun call(
        execution: DelegateExecution,
        method: String,
        path: String,
        resultProcessVariableName: String,
        handledStatusCodes: String?,
        bpmnErrors: String?,
        request: (url: String, uriVariables: Map<String, Any>) -> Any?,
    ) {
        val handled = parseStatusCodes(handledStatusCodes)
        val errorCodes = parseBpmnErrors(bpmnErrors)
        require(!path.contains("://")) { "path must be relative to apiUrl, got $path" }
        val url = "${apiUrl.trimEnd('/')}/${path.trimStart('/')}"
        val (urlTemplate, uriVariables) = resolvePlaceholders(execution, url)
        logger.info { "Executing REST $method at $url" }
        val result =
            try {
                request(urlTemplate, uriVariables)
            } catch (e: HttpStatusCodeException) {
                val status = e.statusCode.value()
                val errorCode = errorCodes["$status"] ?: errorCodes["${status / 100}xx"]
                if (errorCode == null && status !in handled) throw e
                logger.info { "REST $method at $url returned handled status $status" }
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

    /**
     * Turns placeholders such as {pv:caseId} into URI variables, so their values are URL-encoded and cannot change the
     * path. They are renamed, because a colon or slash in the name of a URI variable has a special meaning.
     */
    private fun resolvePlaceholders(
        execution: DelegateExecution,
        url: String,
    ): Pair<String, Map<String, Any>> {
        val placeholders =
            PLACEHOLDER
                .findAll(url)
                .map { it.groupValues[1] }
                .distinct()
                .toList()
        if (placeholders.isEmpty()) return url to emptyMap()
        placeholders.forEach {
            require(':' in it && valueResolver.supportsValue(it)) { "path placeholder {$it} is not a value resolver" }
        }
        val resolved = valueResolver.resolveValues(execution.processInstanceId, execution, placeholders)
        val variables =
            placeholders.withIndex().associate { (index, placeholder) ->
                val value = resolved[placeholder]?.toString().orEmpty()
                require(value.isNotBlank()) { "path placeholder {$placeholder} has no value" }
                // Dots are not URL-encoded, so these would still lead to another path.
                require(value != "." && value != "..") { "path placeholder {$placeholder} must not be '$value'" }
                "p$index" to value
            }
        return PLACEHOLDER.replace(url) { "{p${placeholders.indexOf(it.groupValues[1])}}" } to variables
    }

    /** Lists become repeated parameters; null values (e.g. an unset process variable) are left out. */
    private fun resolveQueryParameters(
        execution: DelegateExecution,
        queryParameters: String?,
    ): Map<String, List<Any>> {
        val resolved = resolveJson(execution, queryParameters) ?: return emptyMap()
        require(resolved is Map<*, *>) { "queryParameters must be a JSON object" }
        return resolved.entries.associate { (name, value) ->
            val values = (value as? Collection<*> ?: listOf(value)).filterNotNull()
            require(values.none { it is Map<*, *> || it is Collection<*> }) {
                "queryParameters value of '$name' must be a scalar or a list of scalars"
            }
            name.toString() to values
        }
    }

    /** Resolves value resolver placeholders (e.g. pv:caseId) at any depth of the [json]. */
    private fun resolveJson(
        execution: DelegateExecution,
        json: String?,
    ): Any? {
        if (json.isNullOrBlank()) return null
        val tree: Any = objectMapper.readValue(json, Any::class.java)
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
        val PLACEHOLDER = Regex("""\{([^{}]+)}""")
        val BPMN_ERROR = Regex("""([45](?:\d\d|xx))\s*=\s*([^\s=]+)""")
    }
}
