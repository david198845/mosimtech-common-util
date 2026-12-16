package de.mosimtech.common.core.dto.notification.common

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import de.mosimtech.common.core.urn.Urn

/**
 * Unified notification request DTO for all notification channels.
 *
 * Sent over RabbitMQ to the appropriate notification service via routing key on [NOTIFICATION_EXCHANGE]:
 *   - "notification.push"     → Push Notification Service (Firebase/FCM)
 *   - "notification.telegram" → Telegram Notification Service
 *
 * Broadcast vs. targeted:
 *   - userId = null → broadcast to all subscribers of the application topic
 *   - userId = Urn  → targeted notification to a specific user
 *
 * Ende-zu-Ende-Verschlüsselung: Nachrichten mit [sensitive] = true werden für Geräte mit Schlüssel
 * verschlüsselt zugestellt. Verschlüsselt werden [title], [body], [data] und [actions].
 * **Im Klartext** (für FCM/Google lesbar) bleiben dagegen immer:
 *   - [fallbackTitle], [fallbackBody], [fallbackData] (gehen an Geräte ohne Schlüssel),
 *   - [collapseKey] / [notificationKey] (für Bibliotheksgeräte gehasht, für Altgeräte im Klartext),
 *   - [channelId], [icon], [color], [priority],
 *   - die Routing-Angaben [application] und [userId].
 * Diese Felder dürfen deshalb nur neutrale Inhalte tragen.
 *
 * Hinweis zu allen Kennungen ([notificationKey], [collapseKey]): sie dürfen keine personenbezogenen
 * Daten enthalten, die nicht auch im Titel stehen dürften.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class NotificationRequestDTO(
    val application: String,
    val userId: Urn? = null,
    val title: String,
    val body: String,
    val type: NotificationType = NotificationType.INFO,
    val data: Map<String, String> = emptyMap(),
    val channelId: String? = null,
    val collapseKey: String? = null,
    val priority: String? = null,
    val dataOnly: Boolean = false,
    val icon: String? = null,
    val color: String? = null,
    val androidId: String? = null,
    /** Markiert den Inhalt als schützenswert; er wird (wo möglich) Ende-zu-Ende verschlüsselt. */
    val sensitive: Boolean = false,
    /** Neutraler Titel für Geräte ohne Schlüssel (nur bei [OnMissingKey.GENERIC]). */
    val fallbackTitle: String? = null,
    /** Neutraler Text für Geräte ohne Schlüssel (nur bei [OnMissingKey.GENERIC]). */
    val fallbackBody: String? = null,
    /** Neutrale Datenfelder für Geräte ohne Schlüssel. */
    val fallbackData: Map<String, String> = emptyMap(),
    /** Verhalten bei fehlendem Geräteschlüssel einer sensiblen Nachricht. */
    val onMissingKey: OnMissingKey = OnMissingKey.GENERIC,
    /** Fachliche Kennung zum Ersetzen/Entfernen der Nachricht; hat Vorrang vor [collapseKey]. */
    val notificationKey: String? = null,
    /** Aktions-Schaltflächen der Benachrichtigung. */
    val actions: List<NotificationActionDTO> = emptyList(),
) {

    /** Wirksame Kennung: [notificationKey], sonst [collapseKey]. */
    @JsonIgnore
    fun effectiveKey(): String? = notificationKey ?: collapseKey

    /** True, wenn dies eine Dismiss-Nachricht (Benachrichtigung entfernen) ist. */
    @JsonIgnore
    fun isDismiss(): Boolean = data["action"] == DISMISS_ACTION && !data["key"].isNullOrBlank()

    companion object {
        const val DISMISS_ACTION = "dismiss"

        /**
         * Baut eine datenlose Dismiss-Nachricht (MPT-186-Wire-Format) für die Kennung [key].
         *
         * @throws IllegalArgumentException wenn [key] leer ist
         */
        fun dismiss(application: String, userId: Urn, key: String): NotificationRequestDTO {
            require(key.isNotBlank()) { "dismiss requires a non-blank key" }
            return NotificationRequestDTO(
                application = application,
                userId = userId,
                title = "",
                body = "",
                data = mapOf("action" to DISMISS_ACTION, "key" to key),
                collapseKey = key,
                dataOnly = true,
            )
        }
    }
}
