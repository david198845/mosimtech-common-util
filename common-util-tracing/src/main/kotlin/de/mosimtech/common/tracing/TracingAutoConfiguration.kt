package de.mosimtech.common.tracing

import io.micrometer.observation.ObservationPredicate
import io.opentelemetry.sdk.trace.export.SpanExporter
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
import org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.SpanExporters
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

/**
 * Traces nach Jaeger. Ein Dienst muss dafür nur die Bibliothek einbinden; Adresse und Anteil der aufgezeichneten Anfragen
 * stehen in Consul. Ohne Adresse verlässt kein Span den Dienst. Gesendet wird gebündelt im Hintergrund, ein nicht
 * erreichbarer Jaeger hält keine Anfrage auf.
 */
@AutoConfiguration(
    beforeName = ["org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.OpenTelemetryTracingAutoConfiguration"],
)
open class TracingAutoConfiguration {

    /** Ersetzt die Liste von Spring Boot: Jeder Exporter bekommt nur bereinigte Spans. */
    @Bean
    @ConditionalOnMissingBean
    open fun spanExporters(exporters: ObjectProvider<SpanExporter>): SpanExporters =
        SpanExporters.of(exporters.orderedStream().map { SanitizingSpanExporter(it) }.toList())

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(name = ["org.springframework.web.context.request.RequestContextHolder", "jakarta.servlet.http.HttpServletRequest"])
    open class ServletConfiguration {

        /**
         * Was ein Health-Check oder der Metrik-Abruf auslöst (Datenbank, Redis), wird gar nicht erst aufgezeichnet. Der
         * Exporter verwirft nur die Anfrage selbst; ihre Teile blieben sonst alle paar Sekunden als Traces ohne Anfang übrig.
         */
        @Bean
        @ConditionalOnMissingBean(name = ["actuatorPartsExcluded"])
        open fun actuatorPartsExcluded(): ObservationPredicate = ObservationPredicate { _, _ ->
            val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
            request?.requestURI?.contains("/actuator/") != true
        }
    }
}
