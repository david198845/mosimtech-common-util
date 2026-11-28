package de.mosimtech.common.core.dto.notification.email.enums

/** Art eines Bausteins im Inhalt einer Mail, siehe [de.mosimtech.common.core.dto.notification.email.EmailBlockDTO]. */
enum class EmailBlockType {
    /** Fließtext-Absatz. */
    PARAGRAPH,

    /** Angabenliste aus Beschriftung und Wert, z. B. App und Stufe. */
    DETAILS,

    /** Knopf mit Link; der Link steht zusätzlich als Text darunter. */
    BUTTON,

    /** Abgesetzter, kleinerer Hinweis, z. B. „Ignorieren, wenn du das nicht warst". */
    NOTE,
}
