package de.mosimtech.common.vault.messaging

import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.cfg.JsonNodeFeature
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode

/**
 * Bildet die Signatur-Bytes des Payloads aus der **empfangenen** Nachricht, ohne Umweg über das DTO.
 *
 * Der Payload wird als JSON-Baum gelesen und in der signierten Form wieder geschrieben. Felder, die der
 * Empfänger nicht kennt, bleiben erhalten, und Standardwerte eines neueren DTOs kommen nicht hinzu.
 * Eine DTO-Erweiterung auf einer Seite bricht die Signatur deshalb nicht mehr.
 *
 * Signiert wird mit [CanonicalMessageMapper] (sortiert, ohne `null`), verschickt wird die Envelope aber über
 * den Nachrichtenwandler des Senders: Felder in Deklarationsreihenfolge und mit `null`. Deshalb werden die
 * Schlüssel hier auf jeder Ebene sortiert und `null`-Felder weggelassen; Listen behalten ihre Reihenfolge.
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
        treeMapper.readTree(rawBody).get("payload")?.let { treeMapper.writeValueAsBytes(canonical(it)) }
    }.getOrNull()

    private fun canonical(node: JsonNode): JsonNode = when (node) {
        is ObjectNode -> treeMapper.createObjectNode().also { sorted ->
            node.properties().filterNot { it.value.isNull }.sortedBy { it.key }
                .forEach { sorted.set(it.key, canonical(it.value)) }
        }
        is ArrayNode -> treeMapper.createArrayNode().also { list -> node.forEach { list.add(canonical(it)) } }
        else -> node
    }
}
