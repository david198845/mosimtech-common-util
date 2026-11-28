package de.mosimtech.common.core.dto.notification.email

import de.mosimtech.common.core.dto.notification.email.enums.EmailBlockType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

internal class EmailRequestDTOTest {

    private val objectMapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()

    @Test
    fun `survives a json round trip with every block type`() {
        val request = EmailRequestDTO(
            to = "anna@example.com",
            locale = "en",
            subject = "Access request for Cam",
            heading = "New access request",
            blocks = listOf(
                EmailBlockDTO(EmailBlockType.PARAGRAPH, text = "Max would like access."),
                EmailBlockDTO(EmailBlockType.DETAILS, details = listOf(EmailDetailDTO("App", "Cam"))),
                EmailBlockDTO(EmailBlockType.BUTTON, text = "Open", url = "https://momasoft.de/x"),
                EmailBlockDTO(EmailBlockType.NOTE, text = "Ignore this if it was not you."),
            ),
        )

        val json = objectMapper.writeValueAsString(request)

        assertEquals(request, objectMapper.readValue(json, EmailRequestDTO::class.java))
    }

    @Test
    fun `ignores unknown properties and defaults to German`() {
        val json = """{"to":"anna@example.com","subject":"S","heading":"H","templateId":"old","unknown":"x"}"""

        val parsed = objectMapper.readValue(json, EmailRequestDTO::class.java)

        assertEquals(EmailRequestDTO(to = "anna@example.com", subject = "S", heading = "H"), parsed)
        assertEquals("de", parsed.locale)
    }
}
