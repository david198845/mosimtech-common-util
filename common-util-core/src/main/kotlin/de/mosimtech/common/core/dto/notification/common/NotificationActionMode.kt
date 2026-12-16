package de.mosimtech.common.core.dto.notification.common

/** Ausführungsart einer Benachrichtigungs-Aktion. */
enum class NotificationActionMode {
    /** Aktion öffnet die App. */
    OPEN,

    /** Aktion wird im Hintergrund ausgeführt, ohne die App zu öffnen. */
    BACKGROUND,
}
