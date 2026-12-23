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

import com.ritense.valtimoplugins.restapi.auth.ClientSecretAuthentication
import com.ritense.valtimoplugins.restapi.auth.NoAuthentication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.client.ExpectedCount.once
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient

internal class RestApiClientTest {
    private lateinit var server: MockRestServiceServer
    private lateinit var restApiClient: RestApiClient

    @BeforeEach
    fun setUp() {
        val builder = RestClient.builder()
        server = MockRestServiceServer.bindTo(builder).build()
        restApiClient = RestApiClient(builder.build())
    }

    @Test
    fun `post should send json body with bearer token and return parsed response`() {
        expectTokenRequest("token-1")
        server
            .expect(once(), requestTo(REST_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-1"))
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(content().json("""{"case": {"id": "123"}}""", JsonCompareMode.STRICT))
            .andRespond(withSuccess("""{"id": 7}""", MediaType.APPLICATION_JSON))

        val result = restApiClient.post(REST_URL, mapOf("case" to mapOf("id" to "123")), CREDENTIALS)

        assertEquals(mapOf("id" to 7), result)
        server.verify()
    }

    @Test
    fun `post should retry exactly once with a new access token when the endpoint returns 401`() {
        expectTokenRequest("token-1")
        server
            .expect(once(), requestTo(REST_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-1"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED))
        expectTokenRequest("token-2")
        server
            .expect(once(), requestTo(REST_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-2"))
            .andRespond(withStatus(HttpStatus.CREATED))

        val result = restApiClient.post(REST_URL, null, CREDENTIALS)

        assertEquals(null, result)
        server.verify()
    }

    @Test
    fun `post should throw on other error responses`() {
        expectTokenRequest("token-1")
        server.expect(once(), requestTo(REST_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST))

        assertThrows<HttpClientErrorException.BadRequest> {
            restApiClient.post(
                REST_URL,
                emptyMap<String, Any>(),
                CREDENTIALS,
            )
        }
    }

    @Test
    fun `post should send no authorization header and not retry 401 without authentication`() {
        server
            .expect(once(), requestTo(REST_URL))
            .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED))

        assertThrows<HttpClientErrorException.Unauthorized> { restApiClient.post(REST_URL, null, NoAuthentication) }
        server.verify()
    }

    private fun expectTokenRequest(accessToken: String) =
        server
            .expect(once(), requestTo(TOKEN_URL))
            .andRespond(
                withSuccess("""{"access_token": "$accessToken", "expires_in": 300}""", MediaType.APPLICATION_JSON),
            )

    private companion object {
        const val REST_URL = "http://api.example.com/cases"
        const val TOKEN_URL = "http://auth.example.com/token"
        val CREDENTIALS = ClientSecretAuthentication(TOKEN_URL, "client-id", "client-secret")
    }
}
