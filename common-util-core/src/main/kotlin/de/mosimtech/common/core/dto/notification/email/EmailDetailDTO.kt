package de.mosimtech.common.core.dto.notification.email

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

/** Eine Zeile einer Angabenliste ([de.mosimtech.common.core.dto.notification.email.enums.EmailBlockType.DETAILS]), z. B. „App: Cam". */
@JsonIgnoreProperties(ignoreUnknown = true)
data class EmailDetailDTO(
    val label: String,
    val value: String,
)
