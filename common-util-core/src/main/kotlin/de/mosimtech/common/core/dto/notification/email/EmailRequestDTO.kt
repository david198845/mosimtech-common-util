package de.mosimtech.common.core.dto.notification.email

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/**
 * Mail-Auftrag an den Notification-Service, gesendet über RabbitMQ.
 *
 * Der Absender liefert den fertigen Inhalt in der Sprache des Empfängers; der Notification-Service kennt keine
 * Texte der Module. Er setzt [heading] und [blocks] in das einheitliche Layout, ergänzt den Fuß in der Sprache
 * [locale] und versendet das Ergebnis an [to]. Aufbauen lässt sich der Auftrag mit
 * [de.mosimtech.common.core.builder.EmailRequestBuilder] aus einem Textkatalog des Absenders.
 *
 * Alle Texte sind roh; das Maskieren für HTML und Betreff übernimmt der Empfänger.
 *
 * @property to genau eine Empfängeradresse
 * @property locale Sprache der Mail, z. B. `de` oder `en-US`; bestimmt Fuß und `lang` des Layouts, nur der
 *   Sprachteil zählt, Unbekanntes fällt auf Deutsch zurück
 * @property subject Betreff, einzeilig
 * @property heading Überschrift der Mail, zugleich Vorschautext im Posteingang
 * @property blocks Inhalt in der Reihenfolge der Anzeige
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class EmailRequestDTO(
    val to: String,
    val locale: String = "de",
    val subject: String,
    val heading: String,
    val blocks: List<EmailBlockDTO> = emptyList(),
)
