package de.mosimtech.common.tracing

import org.springframework.amqp.rabbit.config.BaseRabbitListenerContainerFactory
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.config.BeanPostProcessor

/** Schaltet die Beobachtung an jedem RabbitTemplate und jeder Listener-Fabrik des Dienstes ein. */
class RabbitObservationPostProcessor : BeanPostProcessor {

    override fun postProcessBeforeInitialization(bean: Any, beanName: String): Any {
        when (bean) {
            is RabbitTemplate -> bean.setObservationEnabled(true)
            is BaseRabbitListenerContainerFactory<*> -> bean.setObservationEnabled(true)
        }
        return bean
    }
}
