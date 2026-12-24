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

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.ritense.valtimoplugins.restapi.auth.ClientSecretAuthentication
import com.ritense.valtimoplugins.restapi.auth.NoAuthentication
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.slf4j.LoggerFactory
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

    @Test
    fun `get should send encoded query parameters with bearer token and return parsed response`() {
        expectTokenRequest("token-1")
        server
            .expect(once(), requestTo("$REST_URL?page=1&q=a%26b%2Bc%20%7Bd%7D&tag=x&tag=y"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-1"))
            .andRespond(withSuccess("""[{"id": 7}]""", MediaType.APPLICATION_JSON))

        val result =
            restApiClient.get(
                "$REST_URL?page=1",
                mapOf("q" to listOf("a&b+c {d}"), "tag" to listOf("x", "y")),
                CREDENTIALS,
            )

        assertEquals(listOf(mapOf("id" to 7)), result)
        server.verify()
    }

    @Test
    fun `get should retry exactly once with a new access token when the endpoint returns 401`() {
        expectTokenRequest("token-1")
        server.expect(once(), requestTo(REST_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED))
        expectTokenRequest("token-2")
        server
            .expect(once(), requestTo(REST_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-2"))
            .andRespond(withStatus(HttpStatus.NO_CONTENT))

        assertEquals(null, restApiClient.get(REST_URL, emptyMap(), CREDENTIALS))
        server.verify()
    }

    @Test
    fun `put should send json body, encode uri variables and retry once with a new access token on 401`() {
        val url = "$REST_URL/a%2Fb"
        expectTokenRequest("token-1")
        server.expect(once(), requestTo(url)).andRespond(withStatus(HttpStatus.UNAUTHORIZED))
        expectTokenRequest("token-2")
        server
            .expect(once(), requestTo(url))
            .andExpect(method(HttpMethod.PUT))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-2"))
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(content().json("""{"id": "123"}""", JsonCompareMode.STRICT))
            .andRespond(withSuccess("""{"ok": true}""", MediaType.APPLICATION_JSON))

        val result = restApiClient.put("$REST_URL/{p0}", mapOf("id" to "123"), CREDENTIALS, mapOf("p0" to "a/b"))

        assertEquals(mapOf("ok" to true), result)
        server.verify()
    }

    @Test
    fun `should encode uri variables so they stay one path segment`() {
        val url = "$REST_URL/{p0}"
        val variables = mapOf("p0" to "a/b?c%")
        server
            .expect(once(), requestTo("$REST_URL/a%2Fb%3Fc%25?q=1"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withStatus(HttpStatus.NO_CONTENT))
        server
            .expect(once(), requestTo("$REST_URL/a%2Fb%3Fc%25"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.NO_CONTENT))

        restApiClient.get(url, mapOf("q" to listOf(1)), NoAuthentication, variables)
        restApiClient.post(url, null, NoAuthentication, variables)

        server.verify()
    }

    @Test
    fun `should log the actual url of every call at debug level`() {
        val logger = LoggerFactory.getLogger(RestApiClient::class.java.packageName) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.level = Level.DEBUG
        logger.addAppender(appender)
        repeat(2) {
            server.expect(once(), requestTo(startsWith(REST_URL))).andRespond(withStatus(HttpStatus.NO_CONTENT))
        }
        try {
            restApiClient.get("$REST_URL/{p0}", mapOf("q" to listOf("x y")), NoAuthentication, mapOf("p0" to "Jan"))
            restApiClient.post("$REST_URL/{p0}", null, NoAuthentication, mapOf("p0" to "Jan"))
        } finally {
            logger.detachAppender(appender)
            logger.level = null
        }

        assertEquals(
            listOf("Calling GET $REST_URL/Jan?q=x%20y", "Calling POST $REST_URL/Jan"),
            appender.list.map { it.formattedMessage },
        )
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
