package de.mosimtech.common.core.dto.notification.email

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import de.mosimtech.common.core.dto.notification.email.enums.EmailBlockType

/**
 * Ein Baustein im Inhalt einer Mail. Welche Felder gelten, bestimmt [type]:
 *
 * | [type] | Felder |
 * | --- | --- |
 * | [EmailBlockType.PARAGRAPH] | [text] |
 * | [EmailBlockType.NOTE] | [text] |
 * | [EmailBlockType.DETAILS] | [details] |
 * | [EmailBlockType.BUTTON] | [text] als Beschriftung, [url] als Ziel (`https://`) |
 *
 * Felder, die der Typ nicht verwendet, ignoriert der Empfänger.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
data class EmailBlockDTO(
    val type: EmailBlockType,
    val text: String? = null,
    val url: String? = null,
    val details: List<EmailDetailDTO> = emptyList(),
)
