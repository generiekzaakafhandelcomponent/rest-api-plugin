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
import org.springframework.http.MediaType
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
    ): Any? {
        if (authentication !is OAuth2Authentication) return sendPost(url, body, null)

        val accessToken = accessTokenProvider.getAccessToken(authentication)
        return try {
            sendPost(url, body, accessToken)
        } catch (e: HttpClientErrorException.Unauthorized) {
            // The token may have been revoked or rotated before it expired: retry exactly once with a new token.
            logger.debug { "REST API returned 401, retrying once with a new access token" }
            accessTokenProvider.invalidate(authentication, accessToken)
            sendPost(url, body, accessTokenProvider.getAccessToken(authentication))
        }
    }

    private fun sendPost(
        url: String,
        body: Any?,
        accessToken: String?,
    ): Any? =
        restClient
            .post()
            .uri(url)
            .headers { headers -> accessToken?.let { headers.setBearerAuth(it) } }
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.APPLICATION_JSON)
            .body(body ?: emptyMap<String, Any>())
            .retrieve()
            .body(Any::class.java)
}
