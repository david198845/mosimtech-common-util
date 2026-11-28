package de.mosimtech.common.core.builder

import de.mosimtech.common.core.dto.notification.email.EmailDetailDTO
import de.mosimtech.common.core.i18n.LocalizedTextCatalog

/** Zeilen einer Angabenliste in [EmailRequestBuilder.details]; die Beschriftung ist ein absoluter Schlüssel, der Wert roh. */
class EmailDetailsBuilder internal constructor(private val catalog: LocalizedTextCatalog) {
    private val details = mutableListOf<EmailDetailDTO>()

    /** Zeile mit der Beschriftung aus [labelKey]; ein leerer [value] lässt die Zeile weg. */
    fun detail(labelKey: String, value: String?) {
        if (!value.isNullOrBlank()) details += EmailDetailDTO(catalog.text(labelKey), value)
    }

    internal fun build(): List<EmailDetailDTO> = details.toList()
}
