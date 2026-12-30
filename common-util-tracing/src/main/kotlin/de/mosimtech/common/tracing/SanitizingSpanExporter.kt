package de.mosimtech.common.tracing

import io.opentelemetry.sdk.common.CompletableResultCode
import io.opentelemetry.sdk.trace.data.SpanData
import io.opentelemetry.sdk.trace.export.SpanExporter

/**
 * Nimmt aus jedem Span, was Eingaben der Nutzer oder Zugangsdaten enthalten kann, bevor er den Dienst verlässt: die
 * Parameter in Adressen und den Text von Fehlern (er nennt z. B. den abgelehnten Wert). Es bleiben Pfad, Dauer und Art
 * des Fehlers.
 *
 * Ganz fallen weg: Abfragen von `/actuator` (alle paar Sekunden) sowie Datenbankabfragen und Redis-Befehle, die zu keiner
 * Anfrage und keinem Job gehören (Liquibase beim Start, Abgleich von Quartz). Dazu zählt auch die Redis-Abfrage des
 * Health-Checks: Der Redis-Client zeichnet in einem eigenen Thread auf und kennt die auslösende Anfrage dort nicht.
 */
class SanitizingSpanExporter(private val delegate: SpanExporter) : SpanExporter by delegate {

    override fun export(spans: Collection<SpanData>): CompletableResultCode {
        val sanitized = spans.filterNot { isActuator(it) || isLooseQuery(it) }.map { SanitizedSpan(it) }
        return if (sanitized.isEmpty()) CompletableResultCode.ofSuccess() else delegate.export(sanitized)
    }

    private fun isActuator(span: SpanData) =
        SpanAttributes.ADDRESSES.any { span.attributes.get(it)?.contains("/actuator/") == true }

    private fun isLooseQuery(span: SpanData) =
        !span.parentSpanContext.isValid &&
            (span.attributes.get(SpanAttributes.JDBC_QUERY) != null || span.attributes.get(SpanAttributes.DB_SYSTEM) == "redis")
}
