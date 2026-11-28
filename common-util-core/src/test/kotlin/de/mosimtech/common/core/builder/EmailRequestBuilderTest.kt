package de.mosimtech.common.core.builder

import de.mosimtech.common.core.dto.notification.email.EmailBlockDTO
import de.mosimtech.common.core.dto.notification.email.EmailDetailDTO
import de.mosimtech.common.core.dto.notification.email.enums.EmailBlockType
import de.mosimtech.common.core.i18n.AccountLanguage
import de.mosimtech.common.core.i18n.LocalizedTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EmailRequestBuilderTest {
    private val texts = LocalizedTexts("i18n/test-mails", javaClass.classLoader)

    @Test
    fun `builds subject, heading and blocks in the language of the catalog`() {
        val request = EmailRequestBuilder.compose(texts.forLanguage(AccountLanguage.ENGLISH), "ada@example.com", "welcome") {
            subject("Cam")
            heading("Ada")
            paragraph("intro", "Cam")
            details {
                detail("mail.label.app", "Cam")
                detail("mail.label.reason", "Team")
            }
            button("button", "https://momasoft.de/cam", "Cam")
            note("hint")
        }

        assertEquals("ada@example.com", request.to)
        assertEquals("en", request.locale)
        assertEquals("Welcome to Cam", request.subject)
        assertEquals("Hello Ada", request.heading)
        assertEquals(
            listOf(
                EmailBlockDTO(EmailBlockType.PARAGRAPH, text = "You now have access to Cam."),
                EmailBlockDTO(
                    EmailBlockType.DETAILS,
                    details = listOf(EmailDetailDTO("App", "Cam"), EmailDetailDTO("Reason", "Team")),
                ),
                EmailBlockDTO(EmailBlockType.BUTTON, text = "Open Cam", url = "https://momasoft.de/cam"),
                EmailBlockDTO(EmailBlockType.NOTE, text = "Ignore this mail if it was not you."),
            ),
            request.blocks,
        )
    }

    @Test
    fun `falls back to German without a language`() {
        val request = EmailRequestBuilder.compose(texts.forLanguage(null), "ada@example.com", "welcome") {
            subject("Cam")
            heading("Ada")
        }

        assertEquals("de", request.locale)
        assertEquals("Willkommen bei Cam", request.subject)
    }

    @Test
    fun `leaves out empty detail rows and an empty details block`() {
        val request = EmailRequestBuilder.compose(texts.forLanguage(null), "ada@example.com", "welcome") {
            subject("Cam")
            heading("Ada")
            details {
                detail("mail.label.app", "Cam")
                detail("mail.label.reason", " ")
            }
            details { detail("mail.label.reason", null) }
        }

        assertEquals(
            listOf(EmailBlockDTO(EmailBlockType.DETAILS, details = listOf(EmailDetailDTO("App", "Cam")))),
            request.blocks,
        )
    }

    @Test
    fun `refuses a mail without subject or heading`() {
        val catalog = texts.forLanguage(null)

        assertFailsWith<IllegalStateException> { EmailRequestBuilder.compose(catalog, "a@example.com", "welcome") { heading("A") } }
        assertFailsWith<IllegalStateException> { EmailRequestBuilder.compose(catalog, "a@example.com", "welcome") { subject("A") } }
    }
}
