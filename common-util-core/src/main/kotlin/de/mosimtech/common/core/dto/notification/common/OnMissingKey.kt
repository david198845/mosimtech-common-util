package de.mosimtech.common.core.dto.notification.common

/**
 * Verhalten, wenn für ein Zielgerät kein Verschlüsselungsschlüssel vorliegt,
 * die Nachricht aber als [NotificationRequestDTO.sensitive] markiert ist.
 */
enum class OnMissingKey {
    /** Neutrale Ersatznachricht (fallbackTitle/fallbackBody/fallbackData) senden. */
    GENERIC,

    /** Gerät für diese Nachricht überspringen. */
    SKIP,
}
