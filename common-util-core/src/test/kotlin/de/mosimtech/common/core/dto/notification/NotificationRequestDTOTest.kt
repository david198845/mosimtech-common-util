package de.mosimtech.common.core.dto.notification

import tools.jackson.module.kotlin.jacksonObjectMapper
import de.mosimtech.common.core.dto.notification.common.NotificationActionDTO
import de.mosimtech.common.core.dto.notification.common.NotificationActionMode
import de.mosimtech.common.core.dto.notification.common.NotificationRequestDTO
import de.mosimtech.common.core.dto.notification.common.OnMissingKey
import de.mosimtech.common.core.util.toUrn
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotificationRequestDTOTest {

    private val mapper = jacksonObjectMapper()

    @Test
    fun `old JSON without new fields deserializes with defaults`() {
        val dto = mapper.readValue(
            """{"application":"pellets","title":"t","body":"b"}""",
            NotificationRequestDTO::class.java,
        )
        assertEquals(false, dto.sensitive)
        assertEquals(OnMissingKey.GENERIC, dto.onMissingKey)
        assertTrue(dto.actions.isEmpty())
        assertNull(dto.notificationKey)
    }

    @Test
    fun `dismiss builds the MPT-186 wire format`() {
        val dto = NotificationRequestDTO.dismiss("pellets", "urn:momasoft:user:u1".toUrn()!!, "monitor-s1")
        assertEquals("", dto.title)
        assertEquals("", dto.body)
        assertTrue(dto.dataOnly)
        assertEquals("monitor-s1", dto.collapseKey)
        assertEquals(mapOf("action" to "dismiss", "key" to "monitor-s1"), dto.data)
        assertTrue(dto.isDismiss())
    }

    @Test
    fun `dismiss rejects a blank key`() {
        val user = "urn:momasoft:user:u1".toUrn()!!
        assertFailsWith<IllegalArgumentException> { NotificationRequestDTO.dismiss("pellets", user, "") }
        assertFailsWith<IllegalArgumentException> { NotificationRequestDTO.dismiss("pellets", user, "  ") }
    }

    @Test
    fun `effectiveKey prefers notificationKey over collapseKey`() {
        val both = NotificationRequestDTO(
            application = "a", title = "t", body = "b", collapseKey = "b", notificationKey = "a",
        )
        assertEquals("a", both.effectiveKey())
        val onlyCollapse = NotificationRequestDTO(application = "a", title = "t", body = "b", collapseKey = "b")
        assertEquals("b", onlyCollapse.effectiveKey())
        assertNull(NotificationRequestDTO(application = "a", title = "t", body = "b").effectiveKey())
    }

    @Test
    fun `actions round-trip through JSON and helpers are not serialized`() {
        val dto = NotificationRequestDTO(
            application = "a", title = "t", body = "b", sensitive = true,
            actions = listOf(
                NotificationActionDTO("open", "Open", NotificationActionMode.OPEN),
                NotificationActionDTO("ack", "Ack", NotificationActionMode.BACKGROUND),
            ),
        )
        val json = mapper.writeValueAsString(dto)
        assertFalse(json.contains("effectiveKey"))
        assertFalse(json.contains("dismiss\":"))
        val back = mapper.readValue(json, NotificationRequestDTO::class.java)
        assertEquals(dto.actions, back.actions)
        assertTrue(back.sensitive)
    }
}
