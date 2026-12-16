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

    /**
     * Der Verifier im Empfänger serialisiert das gelesene DTO neu und prüft die Signatur über diese
     * Bytes. Eine Nachricht eines Absenders mit common-util ≤ 3.10 muss deshalb byte-gleich
     * serialisiert werden – die neuen Felder dürfen mit Standardwert nicht erscheinen.
     */
    @Test
    fun `message without new fields serializes byte-identical to the 3_10 format`() {
        val legacy = Legacy310NotificationRequest(
            application = "pellets", title = "t", body = "b",
            data = mapOf("k" to "v"), channelId = "c", collapseKey = "ck", priority = "high",
        )
        val current = NotificationRequestDTO(
            application = "pellets", title = "t", body = "b",
            data = mapOf("k" to "v"), channelId = "c", collapseKey = "ck", priority = "high",
        )

        assertEquals(mapper.writeValueAsString(legacy), mapper.writeValueAsString(current))
    }

    @Test
    fun `new fields with non-default values are serialized and read back`() {
        val dto = NotificationRequestDTO(
            application = "financial", title = "t", body = "b",
            sensitive = true, fallbackTitle = "ft", fallbackBody = "fb", fallbackData = mapOf("a" to "1"),
            onMissingKey = OnMissingKey.SKIP, notificationKey = "nk",
            actions = listOf(NotificationActionDTO("snooze", "Später", NotificationActionMode.OPEN)),
        )

        val json = mapper.writeValueAsString(dto)

        listOf("sensitive", "fallbackTitle", "fallbackBody", "fallbackData", "onMissingKey", "notificationKey", "actions")
            .forEach { assertTrue(json.contains("\"$it\""), "$it fehlt in $json") }
        assertEquals(dto, mapper.readValue(json, NotificationRequestDTO::class.java))
    }

    /** Feldstand von NotificationRequestDTO in common-util 3.10.x (Reihenfolge wie dort). */
    private data class Legacy310NotificationRequest(
        val application: String,
        val userId: de.mosimtech.common.core.urn.Urn? = null,
        val title: String,
        val body: String,
        val type: de.mosimtech.common.core.dto.notification.common.NotificationType =
            de.mosimtech.common.core.dto.notification.common.NotificationType.INFO,
        val data: Map<String, String> = emptyMap(),
        val channelId: String? = null,
        val collapseKey: String? = null,
        val priority: String? = null,
        val dataOnly: Boolean = false,
        val icon: String? = null,
        val color: String? = null,
        val androidId: String? = null,
    )
}
