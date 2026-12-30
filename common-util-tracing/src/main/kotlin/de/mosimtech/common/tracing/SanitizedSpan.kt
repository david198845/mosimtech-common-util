package de.mosimtech.common.tracing

import io.opentelemetry.api.common.Attributes
import io.opentelemetry.sdk.trace.data.DelegatingSpanData
import io.opentelemetry.sdk.trace.data.EventData
import io.opentelemetry.sdk.trace.data.SpanData
import io.opentelemetry.sdk.trace.data.StatusData

/** Ein Span ohne Eingaben der Nutzer und ohne Zugangsdaten: Adresse ohne Parameter, von Fehlern nur die Art. */
internal class SanitizedSpan(span: SpanData) : DelegatingSpanData(span) {

    private val sanitizedAttributes: Attributes = span.attributes.toBuilder().also { attributes ->
        SpanAttributes.ADDRESSES.forEach { key -> span.attributes.get(key)?.let { attributes.put(key, sanitizeAddress(it)) } }
    }.build()

    private val sanitizedEvents: List<EventData> = span.events.map { event ->
        val type = event.attributes.get(SpanAttributes.EXCEPTION_TYPE)
        val attributes = type?.let { Attributes.of(SpanAttributes.EXCEPTION_TYPE, it) } ?: Attributes.empty()
        EventData.create(event.epochNanos, event.name, attributes)
    }

    override fun getAttributes(): Attributes = sanitizedAttributes

    override fun getEvents(): List<EventData> = sanitizedEvents

    override fun getStatus(): StatusData = StatusData.create(super.getStatus().statusCode, "")

    private companion object {
        /** Telegram verlangt den Zugangsschlüssel des Bots im Pfad: `/bot<Kennung>:<Schlüssel>/sendMessage`. */
        val BOT_TOKEN = Regex("/bot[0-9]+(:|%3A)[^/?]+", RegexOption.IGNORE_CASE)

        fun sanitizeAddress(address: String): String = address.substringBefore('?').replace(BOT_TOKEN, "/bot***")
    }
}
