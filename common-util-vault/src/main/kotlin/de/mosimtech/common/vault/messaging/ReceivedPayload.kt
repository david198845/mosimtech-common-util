package de.mosimtech.common.vault.messaging

import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.cfg.JsonNodeFeature
import tools.jackson.databind.json.JsonMapper

/**
 * Bildet die Signatur-Bytes des Payloads aus der **empfangenen** Nachricht, ohne Umweg über das DTO.
 *
 * Der Payload wird als JSON-Baum gelesen und unverändert wieder geschrieben. Felder, die der
 * Empfänger nicht kennt, bleiben erhalten, und Standardwerte eines neueren DTOs kommen nicht hinzu.
 * Eine DTO-Erweiterung auf einer Seite bricht die Signatur deshalb nicht mehr. Der Sender schreibt mit
 * [CanonicalMessageMapper] (sortiert, ohne `null`), die Reihenfolge im Baum ist also schon die signierte.
 *
 * Kommazahlen werden als BigDecimal mit allen Nachkommastellen gelesen (`10.00` bleibt `10.00`).
 * Weicht eine Zahl in der Schreibweise trotzdem ab (z. B. Exponentialschreibweise), passt diese
 * Variante nicht. Der Verifier fällt dann auf die DTO-Serialisierung zurück.
 */
internal object ReceivedPayload {

    private val treeMapper = JsonMapper.builder()
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES)
        .build()

    /** Die Bytes des Felds `payload` der Nachricht [rawBody]; `null`, wenn es fehlt oder kein JSON ist. */
    fun bytes(rawBody: ByteArray): ByteArray? = runCatching {
        treeMapper.readTree(rawBody).get("payload")?.let { treeMapper.writeValueAsBytes(it) }
    }.getOrNull()
}
