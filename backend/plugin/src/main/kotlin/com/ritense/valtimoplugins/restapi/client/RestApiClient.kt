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

package com.ritense.valtimoplugins.restapi.client

import com.ritense.valtimo.contract.annotation.SkipComponentScan
import com.ritense.valtimoplugins.restapi.auth.AccessTokenProvider
import com.ritense.valtimoplugins.restapi.auth.OAuth2Authentication
import com.ritense.valtimoplugins.restapi.auth.RestApiAuthentication
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.client.ClientHttpRequest
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient

private val logger = KotlinLogging.logger {}

@SkipComponentScan
@Component
class RestApiClient(
    private val restClient: RestClient,
    private val accessTokenProvider: AccessTokenProvider = AccessTokenProvider(restClient),
) {
    /** POSTs [body] as JSON and returns the parsed JSON response (Map, List or scalar), or null when empty. */
    fun post(
        url: String,
        body: Any?,
        authentication: RestApiAuthentication,
        uriVariables: Map<String, Any> = emptyMap(),
    ): Any? = withAccessToken(authentication) { sendBody(HttpMethod.POST, url, uriVariables, body, it) }

    /** PUTs [body] as JSON and returns the parsed JSON response (Map, List or scalar), or null when empty. */
    fun put(
        url: String,
        body: Any?,
        authentication: RestApiAuthentication,
        uriVariables: Map<String, Any> = emptyMap(),
    ): Any? = withAccessToken(authentication) { sendBody(HttpMethod.PUT, url, uriVariables, body, it) }

    /** GETs [url] with URL-encoded [queryParameters] and returns the parsed JSON response, or null when empty. */
    fun get(
        url: String,
        queryParameters: Map<String, List<Any>>,
        authentication: RestApiAuthentication,
        uriVariables: Map<String, Any> = emptyMap(),
    ): Any? = withAccessToken(authentication) { sendGet(url, uriVariables, queryParameters, it) }

    private fun withAccessToken(
        authentication: RestApiAuthentication,
        send: (accessToken: String?) -> Any?,
    ): Any? {
        if (authentication !is OAuth2Authentication) return send(null)

        val accessToken = accessTokenProvider.getAccessToken(authentication)
        return try {
            send(accessToken)
        } catch (e: HttpClientErrorException.Unauthorized) {
            // The token may have been revoked or rotated before it expired: retry exactly once with a new token.
            logger.debug { "REST API returned 401, retrying once with a new access token" }
            accessTokenProvider.invalidate(authentication, accessToken)
            send(accessTokenProvider.getAccessToken(authentication))
        }
    }

    /** Debug only: the URL can contain personal data from resolved values. */
    private fun logRequest(request: ClientHttpRequest) = logger.debug { "Calling ${request.method} ${request.uri}" }

    private fun sendGet(
        url: String,
        uriVariables: Map<String, Any>,
        queryParameters: Map<String, List<Any>>,
        accessToken: String?,
    ): Any? =
        restClient
            .get()
            .uri(url) { builder ->
                // Values go in as URI variables, because only those get reserved characters such as & and + encoded.
                val variables = uriVariables.toMutableMap()
                queryParameters.forEach { (name, values) ->
                    values.forEach {
                        val variable = "q${variables.size}"
                        variables[variable] = it
                        builder.queryParam(name, "{$variable}")
                    }
                }
                builder.build(variables)
            }.headers { headers -> accessToken?.let { headers.setBearerAuth(it) } }
            .httpRequest(::logRequest)
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .body(Any::class.java)

    private fun sendBody(
        method: HttpMethod,
        url: String,
        uriVariables: Map<String, Any>,
        body: Any?,
        accessToken: String?,
    ): Any? =
        restClient
            .method(method)
            .uri(url, uriVariables)
            .headers { headers -> accessToken?.let { headers.setBearerAuth(it) } }
            .httpRequest(::logRequest)
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.APPLICATION_JSON)
            .body(body ?: emptyMap<String, Any>())
            .retrieve()
            .body(Any::class.java)
}
