package de.mosimtech.common.core.builder

import de.mosimtech.common.core.dto.notification.email.EmailBlockDTO
import de.mosimtech.common.core.dto.notification.email.EmailRequestDTO
import de.mosimtech.common.core.dto.notification.email.enums.EmailBlockType
import de.mosimtech.common.core.i18n.LocalizedTextCatalog

/**
 * Baut einen [EmailRequestDTO] aus dem Textkatalog des Absenders, in dessen Sprache.
 *
 * Die Texte einer Mailart stehen im Katalog unter `<mail>.<teil>`, z. B. für `mail = "access-request-new"`:
 *
 * ```properties
 * access-request-new.subject=Zugriffsantrag für {0}
 * access-request-new.heading=Neuer Zugriffsantrag
 * access-request-new.intro={0} möchte Zugriff auf {1}.
 * access-request-new.button=Antrag ansehen
 * ```
 *
 * ```kotlin
 * val request = EmailRequestBuilder.compose(texts.forLanguage(language), to, "access-request-new") {
 *     subject(appName)
 *     heading()
 *     paragraph("intro", requesterName, appName)
 *     details { detail("mail.label.app", appName) }
 *     button("button", url)
 * }
 * ```
 *
 * Teile der Mail ([subject], [heading], [paragraph], [note], [button]) werden relativ zu `mail` aufgelöst.
 * Beschriftungen in [details] sind dagegen absolute Schlüssel, weil sie meist für mehrere Mailarten gelten.
 * Werte wie Namen oder ein Grund werden nie übersetzt und gehen roh hinein. Ob alle Sprachen dieselben
 * Schlüssel haben, prüft [de.mosimtech.common.core.i18n.LocalizedTexts.problems] im Test des Absenders.
 */
class EmailRequestBuilder(
    private val catalog: LocalizedTextCatalog,
    private val to: String,
    private val mail: String,
) {
    private var subject: String? = null
    private var heading: String? = null
    private val blocks = mutableListOf<EmailBlockDTO>()

    /** Betreff aus `<mail>.subject`. */
    fun subject(vararg args: Any) {
        subject = part("subject", args)
    }

    /** Überschrift aus `<mail>.heading`. */
    fun heading(vararg args: Any) {
        heading = part("heading", args)
    }

    /** Absatz aus `<mail>.<key>`. */
    fun paragraph(key: String, vararg args: Any) {
        blocks += EmailBlockDTO(EmailBlockType.PARAGRAPH, text = part(key, args))
    }

    /** Abgesetzter Hinweis aus `<mail>.<key>`. */
    fun note(key: String, vararg args: Any) {
        blocks += EmailBlockDTO(EmailBlockType.NOTE, text = part(key, args))
    }

    /** Knopf mit der Beschriftung aus `<mail>.<key>` und dem Ziel [url] (`https://`). */
    fun button(key: String, url: String, vararg args: Any) {
        blocks += EmailBlockDTO(EmailBlockType.BUTTON, text = part(key, args), url = url)
    }

    /** Angabenliste; ohne Zeile entfällt der Baustein. */
    fun details(block: EmailDetailsBuilder.() -> Unit) {
        val details = EmailDetailsBuilder(catalog).apply(block).build()
        if (details.isNotEmpty()) blocks += EmailBlockDTO(EmailBlockType.DETAILS, details = details)
    }

    fun build(): EmailRequestDTO =
        EmailRequestDTO(
            to = to,
            locale = catalog.language.code,
            subject = checkNotNull(subject) { "Email '$mail' has no subject" },
            heading = checkNotNull(heading) { "Email '$mail' has no heading" },
            blocks = blocks.toList(),
        )

    private fun part(key: String, args: Array<out Any>): String = catalog.text("$mail.$key", *args)

    companion object {
        /** Kurzform: Builder anlegen, [block] ausführen, Auftrag zurückgeben. */
        fun compose(
            catalog: LocalizedTextCatalog,
            to: String,
            mail: String,
            block: EmailRequestBuilder.() -> Unit,
        ): EmailRequestDTO = EmailRequestBuilder(catalog, to, mail).apply(block).build()
    }
}
