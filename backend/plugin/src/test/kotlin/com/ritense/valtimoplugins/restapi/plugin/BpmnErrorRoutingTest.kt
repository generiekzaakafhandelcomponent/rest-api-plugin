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

import com.ritense.plugin.domain.PluginProcessLink
import com.ritense.plugin.repository.PluginProcessLinkRepository
import com.ritense.plugin.service.PluginService
import com.ritense.valtimo.operaton.listener.OperatonEventListener
import com.ritense.valtimo.processlink.ProcessLinkServiceTaskStartListener
import com.ritense.valtimoplugins.restapi.auth.AuthType
import com.ritense.valtimoplugins.restapi.client.RestApiClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.operaton.bpm.engine.ProcessEngine
import org.operaton.bpm.engine.delegate.DelegateExecution
import org.operaton.bpm.engine.spring.ProcessEngineFactoryBean
import org.operaton.bpm.engine.spring.SpringProcessEngineConfiguration
import org.operaton.bpm.spring.boot.starter.event.PublishDelegateParseListener
import org.operaton.bpm.spring.boot.starter.property.EventingProperty
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.http.HttpStatus
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.web.client.HttpClientErrorException
import javax.sql.DataSource
import kotlin.reflect.jvm.javaMethod

/**
 * Runs the action through Valtimo's own listeners on a real engine. Guards the assumption that they do not mark the
 * transaction as rollback-only: Valtimo versions with a transactional OperatonEventListener (e.g. 13.1.3) do.
 */
internal class BpmnErrorRoutingTest {
    @Test
    fun `boundary event should catch the mapped bpmn error and see the response`() {
        AnnotationConfigApplicationContext(EngineConfiguration::class.java).use { context ->
            val engine = context.getBean(ProcessEngine::class.java)
            engine.repositoryService
                .createDeployment()
                .addString("test.bpmn", BPMN)
                .deploy()

            val id = engine.runtimeService.startProcessInstanceByKey("test").id

            val task =
                engine.taskService
                    .createTaskQuery()
                    .processInstanceId(id)
                    .singleResult()
            assertEquals("caught", task?.taskDefinitionKey)
            assertEquals(mapOf("status" to 422, "body" to null), engine.runtimeService.getVariable(id, "result"))
        }
    }

    // Not annotated with @Configuration, so the component scan of TestApplication does not pick it up.
    @EnableTransactionManagement(proxyTargetClass = true)
    internal class EngineConfiguration {
        @Bean
        fun dataSource(): DataSource = DriverManagerDataSource("jdbc:h2:mem:bpmn-error;DB_CLOSE_DELAY=-1", "sa", "")

        @Bean
        fun transactionManager(dataSource: DataSource): PlatformTransactionManager =
            DataSourceTransactionManager(dataSource)

        @Bean
        fun engine(
            dataSource: DataSource,
            transactionManager: PlatformTransactionManager,
            context: ApplicationContext,
        ) = ProcessEngineFactoryBean().apply {
            processEngineConfiguration =
                SpringProcessEngineConfiguration().also {
                    it.setApplicationContext(context)
                    it.dataSource = dataSource
                    it.transactionManager = transactionManager
                    it.databaseSchemaUpdate = "true"
                    it.isJobExecutorActivate = false
                    it.customPostBPMNParseListeners =
                        mutableListOf(PublishDelegateParseListener(context, EventingProperty()))
                }
        }

        @Bean
        fun operatonEventListener(context: ApplicationContext) = OperatonEventListener(context)

        @Bean
        fun serviceTaskStartListener(): ProcessLinkServiceTaskStartListener {
            val client =
                mock<RestApiClient> {
                    on { post(any(), anyOrNull(), any(), any()) } doThrow
                        HttpClientErrorException(HttpStatus.UNPROCESSABLE_CONTENT)
                }
            val plugin =
                RestApiPlugin(client, mock()).apply {
                    apiUrl = "https://api.example.com"
                    authType = AuthType.NONE
                }
            val repository =
                mock<PluginProcessLinkRepository> {
                    on { findByProcessDefinitionIdAndActivityIdAndActivityType(any(), any(), any()) } doReturn
                        listOf(mock<PluginProcessLink>())
                }
            val pluginService =
                mock<PluginService> {
                    // By reflection like the real PluginService, so the error arrives wrapped in the same way.
                    on { invoke(any<DelegateExecution>(), any()) } doAnswer {
                        RestApiPlugin::restPost.javaMethod!!
                            .invoke(plugin, it.arguments[0], "/cases", null, "result", null, "422=INVALID")
                    }
                }
            return ProcessLinkServiceTaskStartListener(repository, pluginService)
        }
    }

    private companion object {
        val BPMN =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:operaton="http://operaton.org/schema/1.0/bpmn" targetNamespace="test">
              <error id="invalid" errorCode="INVALID"/>
              <process id="test" isExecutable="true" operaton:historyTimeToLive="1">
                <startEvent id="start"/>
                <sequenceFlow id="f1" sourceRef="start" targetRef="post"/>
                <serviceTask id="post" operaton:expression="${'$'}{null}"/>
                <sequenceFlow id="f2" sourceRef="post" targetRef="normal"/>
                <userTask id="normal"/>
                <boundaryEvent id="error" attachedToRef="post"><errorEventDefinition errorRef="invalid"/></boundaryEvent>
                <sequenceFlow id="f3" sourceRef="error" targetRef="caught"/>
                <userTask id="caught"/>
              </process>
            </definitions>
            """.trimIndent()
    }
}
