package de.mosimtech.common.tracing

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource

/**
 * Vorgaben, mit denen ein Dienst das Modul gefahrlos einbinden kann; jede Einstellung aus Consul geht vor.
 *
 * Ohne sie zeichnet `datasource-micrometer` auch jede gelesene Zeile auf. Bei großen Abfragen füllt das den Speicher,
 * bis der Dienst nicht mehr antwortet.
 */
class TracingDefaultsEnvironmentPostProcessor : EnvironmentPostProcessor {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        if (!environment.propertySources.contains(SOURCE_NAME)) {
            environment.propertySources.addLast(MapPropertySource(SOURCE_NAME, DEFAULTS))
        }
    }

    private companion object {
        const val SOURCE_NAME = "mosimtechTracingDefaults"
        val DEFAULTS: Map<String, Any> = mapOf(
            "jdbc.includes" to "query",
            "jdbc.resultset-operations.enabled" to "false",
            "management.observations.enable.spring.security" to "false",
        )
    }
}
