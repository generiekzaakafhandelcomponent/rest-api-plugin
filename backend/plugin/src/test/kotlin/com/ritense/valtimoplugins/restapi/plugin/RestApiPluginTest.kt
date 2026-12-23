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

import com.ritense.valtimoplugins.restapi.auth.AuthType
import com.ritense.valtimoplugins.restapi.auth.ClientSecretAuthentication
import com.ritense.valtimoplugins.restapi.auth.InvalidPluginPropertyException
import com.ritense.valtimoplugins.restapi.auth.NoAuthentication
import com.ritense.valtimoplugins.restapi.client.RestApiClient
import com.ritense.valueresolver.ValueResolverService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.operaton.bpm.engine.delegate.BpmnError
import org.operaton.bpm.engine.delegate.DelegateExecution
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException

internal class RestApiPluginTest {
    private lateinit var restApiClient: RestApiClient
    private lateinit var valueResolver: ValueResolverService
    private lateinit var execution: DelegateExecution
    private lateinit var plugin: RestApiPlugin

    @BeforeEach
    fun setUp() {
        restApiClient = mock()
        valueResolver = mock()
        execution = mock()
        whenever(execution.processInstanceId).thenReturn(PROCESS_INSTANCE_ID)

        plugin = RestApiPlugin(restApiClient, valueResolver)
        plugin.apiUrl = "https://api.example.com"
        plugin.authType = AuthType.NONE
    }

    @Test
    fun `should validate authentication properties on save`() {
        plugin.authType = AuthType.PRIVATE_KEY_JWT
        plugin.tenantId = "not-a-guid"

        val e = assertThrows<InvalidPluginPropertyException> { plugin.validateAuthentication() }

        assertEquals("privateKey", e.property)
    }

    @Test
    fun `rest-post should resolve nested placeholders and post to the path under the base url`() {
        configureOAuth2()
        plugin.apiUrl = "https://api.example.com/"
        whenever(valueResolver.supportsValue(any())).thenAnswer { (it.arguments[0] as String).startsWith("pv:") }
        whenever(valueResolver.resolveValues(PROCESS_INSTANCE_ID, execution, listOf("pv:caseId", "pv:tag")))
            .thenReturn(mapOf("pv:caseId" to "123", "pv:tag" to "urgent"))
        whenever(restApiClient.post(any(), any(), any())).thenReturn(mapOf("ok" to true))

        plugin.restPost(
            execution,
            "/cases",
            """{"case": {"id": "pv:caseId", "tags": ["pv:tag", "fixed"], "count": 2}, "ref": "pv:caseId"}""",
            "result",
        )

        verify(restApiClient).post(
            "https://api.example.com/cases",
            mapOf("case" to mapOf("id" to "123", "tags" to listOf("urgent", "fixed"), "count" to 2), "ref" to "123"),
            OAUTH2,
        )
        verify(execution).setVariable("result", mapOf("ok" to true))
    }

    @Test
    fun `rest-post should store status and parsed body of a handled error status`() {
        configureOAuth2()
        whenever(restApiClient.post(any(), anyOrNull(), any())).thenThrow(
            HttpClientErrorException.create(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "",
                HttpHeaders.EMPTY,
                """{"error": "invalid"}""".toByteArray(),
                null,
            ),
        )

        plugin.restPost(execution, "/cases", null, "result", " 409, 422 ")

        verify(execution).setVariable("result", mapOf("status" to 422, "body" to mapOf("error" to "invalid")))
    }

    @Test
    fun `rest-post should store a non-json error body as text`() {
        configureOAuth2()
        whenever(restApiClient.post(any(), anyOrNull(), any())).thenThrow(
            HttpServerErrorException.create(
                HttpStatus.SERVICE_UNAVAILABLE,
                "",
                HttpHeaders.EMPTY,
                "down".toByteArray(),
                null,
            ),
        )

        plugin.restPost(execution, "/cases", null, "result", "503")

        verify(execution).setVariable("result", mapOf("status" to 503, "body" to "down"))
    }

    @Test
    fun `rest-post should rethrow an error status that is not handled`() {
        configureOAuth2()
        whenever(
            restApiClient.post(any(), anyOrNull(), any()),
        ).thenThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST))

        val e = assertThrows<HttpClientErrorException> { plugin.restPost(execution, "/cases", null, "result", "422") }

        assertEquals(HttpStatus.BAD_REQUEST, e.statusCode)
        verify(execution, never()).setVariable(any(), any())
    }

    @Test
    fun `rest-post should refuse invalid handled status codes before posting`() {
        configureOAuth2()

        val e =
            assertThrows<IllegalArgumentException> { plugin.restPost(execution, "/cases", null, "result", "422,abc") }

        assertEquals("handledStatusCodes must be comma-separated HTTP error codes (400-599), got 'abc'", e.message)
        verify(restApiClient, never()).post(any(), any(), any())
    }

    @Test
    fun `rest-post should post null body when body is blank`() {
        configureOAuth2()

        plugin.restPost(execution, "cases", " ", "result")

        verify(restApiClient).post("https://api.example.com/cases", null, OAUTH2)
    }

    @Test
    fun `rest-post should refuse an absolute url as path so the token stays on the base url host`() {
        configureOAuth2()

        assertThrows<IllegalArgumentException> {
            plugin.restPost(
                execution,
                "https://evil.example.com/x",
                null,
                "result",
            )
        }
        verify(restApiClient, never()).post(any(), any(), any())
    }

    @Test
    fun `rest-post should post without authentication when authType is NONE`() {
        plugin.restPost(execution, "/cases", null, "result")

        verify(restApiClient).post("https://api.example.com/cases", null, NoAuthentication)
    }

    @Test
    fun `rest-post should throw the mapped bpmn error after storing the response`() {
        whenever(restApiClient.post(any(), anyOrNull(), any()))
            .thenThrow(HttpClientErrorException(HttpStatus.CONFLICT))

        val e = assertThrows<BpmnError> { restPostWithErrors("4xx=CLIENT_ERROR, 409 = DUPLICATE") }

        assertEquals("DUPLICATE", e.errorCode)
        verify(execution).setVariable("result", mapOf("status" to 409, "body" to null))
    }

    @Test
    fun `rest-post should use the status range when the exact status is not mapped`() {
        whenever(restApiClient.post(any(), anyOrNull(), any()))
            .thenThrow(HttpClientErrorException(HttpStatus.NOT_FOUND))

        val e = assertThrows<BpmnError> { restPostWithErrors("409=DUPLICATE,4xx=CLIENT_ERROR") }

        assertEquals("CLIENT_ERROR", e.errorCode)
    }

    @Test
    fun `rest-post should rethrow an error status without bpmn error mapping`() {
        whenever(restApiClient.post(any(), anyOrNull(), any()))
            .thenThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY))

        assertThrows<HttpServerErrorException> { restPostWithErrors("4xx=CLIENT_ERROR") }
        verify(execution, never()).setVariable(any(), any())
    }

    @Test
    fun `rest-post should refuse an invalid bpmn error mapping before posting`() {
        listOf("422", "200=OK", "422=", "422=A B", "422=A=B").forEach {
            assertThrows<IllegalArgumentException> { restPostWithErrors(it) }
        }
        verify(restApiClient, never()).post(any(), anyOrNull(), any())
    }

    private fun restPostWithErrors(bpmnErrors: String) =
        plugin.restPost(execution, "/cases", null, "result", bpmnErrors = bpmnErrors)

    private fun configureOAuth2() {
        plugin.authType = AuthType.CLIENT_SECRET
        plugin.tokenUrl = OAUTH2.tokenUrl
        plugin.clientId = OAUTH2.clientId
        plugin.clientSecret = OAUTH2.clientSecret
    }

    companion object {
        private const val PROCESS_INSTANCE_ID = "process-instance-id"
        private val OAUTH2 = ClientSecretAuthentication("http://auth.example.com/token", "client-id", "client-secret")
    }
}
