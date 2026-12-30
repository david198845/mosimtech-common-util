package de.mosimtech.common.tracing

import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.context.annotation.Bean

/**
 * Führt einen Trace über RabbitMQ weiter: Der Sender legt die Trace-Kennung in die Kopfzeilen, der Empfänger hängt seine
 * Arbeit darunter. Wirkt auch auf die je vHost selbst angelegten Templates und Listener-Fabriken.
 * Abschalten: `mosimtech.tracing.rabbit.enabled: false`.
 */
@AutoConfiguration
@ConditionalOnClass(RabbitTemplate::class)
@ConditionalOnBooleanProperty(name = ["mosimtech.tracing.rabbit.enabled"], matchIfMissing = true)
open class RabbitTracingAutoConfiguration {

    companion object {
        @Bean
        @JvmStatic
        fun rabbitObservationPostProcessor(): RabbitObservationPostProcessor = RabbitObservationPostProcessor()
    }
}
