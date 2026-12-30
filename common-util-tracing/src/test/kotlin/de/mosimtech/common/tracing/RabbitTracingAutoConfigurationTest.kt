package de.mosimtech.common.tracing

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.test.util.ReflectionTestUtils

class RabbitTracingAutoConfigurationTest {

    private val runner = ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(RabbitTracingAutoConfiguration::class.java))

    private fun ApplicationContextRunner.withOwnRabbitBeans() = this
        .withBean("ownTemplate", RabbitTemplate::class.java, { RabbitTemplate(mock()) })
        .withBean("ownFactory", SimpleRabbitListenerContainerFactory::class.java, { SimpleRabbitListenerContainerFactory() })

    @Test
    fun `own templates and listener factories are observed`() {
        runner.withOwnRabbitBeans().run { context ->
            assertThat(observed(context.getBean(RabbitTemplate::class.java))).isEqualTo(true)
            assertThat(observed(context.getBean(SimpleRabbitListenerContainerFactory::class.java))).isEqualTo(true)
        }
    }

    @Test
    fun `can be switched off`() {
        runner.withOwnRabbitBeans().withPropertyValues("mosimtech.tracing.rabbit.enabled=false").run { context ->
            assertThat(observed(context.getBean(RabbitTemplate::class.java))).isEqualTo(false)
        }
    }

    @Test
    fun `a service without rabbitmq starts`() {
        runner.withClassLoader(FilteredClassLoader(RabbitTemplate::class.java)).run { context ->
            assertThat(context).hasNotFailed().doesNotHaveBean("rabbitObservationPostProcessor")
        }
    }

    private fun observed(bean: Any): Any? = ReflectionTestUtils.getField(bean, "observationEnabled")
}
