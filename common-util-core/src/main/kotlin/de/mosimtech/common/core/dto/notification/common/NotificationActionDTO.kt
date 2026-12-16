package de.mosimtech.common.core.dto.notification.common

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/**
 * Eine Aktions-Schaltfläche an einer Benachrichtigung.
 *
 * Achtung: Bezeichner und Beschriftung dürfen keine personenbezogenen Daten enthalten,
 * die nicht auch im Titel stehen dürften.
 *
 * @property id Kennung der Aktion, wird beim Auslösen an die App zurückgemeldet
 * @property label Sichtbare Beschriftung
 * @property mode Ausführungsart, siehe [NotificationActionMode]
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class NotificationActionDTO(
    val id: String,
    val label: String,
    val mode: NotificationActionMode,
)
