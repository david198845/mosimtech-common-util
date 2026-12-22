package de.mosimtech.common.core.uuid

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * Testvektoren für UUID v5 (MoMaSoft-116). Die eigenen Vektoren stehen auch in
 * `docs/uuid-v5-test-vectors.md`, damit die Dart-App dieselben prüft; Referenz: Python `uuid.uuid5`.
 */
class UuidsTest {

    @Test
    fun `v5 matches RFC 9562 example`() {
        // RFC 9562 Appendix A.4: DNS-Namespace + "www.example.com"
        assertEquals(
            UUID.fromString("2ed6657d-e927-568b-95e1-2665a8aea6a2"),
            Uuids.v5(Uuids.NAMESPACE_DNS, "www.example.com")
        )
    }

    @Test
    fun `v5 matches own test vectors`() {
        assertEquals(
            UUID.fromString("32a0ff4d-bcee-5f81-a082-98f1862f8461"),
            Uuids.v5(Uuids.NAMESPACE_DNS, "momasoft.de")
        )
        assertEquals(
            UUID.fromString("def0bd6b-99f3-5d5b-aebb-02ea4d60553e"),
            Uuids.v5(Uuids.NAMESPACE_URL, "https://momasoft.de/inventory/product/4006381333931")
        )
        // Nicht-ASCII-Name: UTF-8-Kodierung
        assertEquals(
            UUID.fromString("17fb8a4e-a846-5ef6-b13a-902823823ef2"),
            Uuids.v5(Uuids.NAMESPACE_OID, "Käse-Brot 🍞")
        )
        // Eigener Namespace, leerer Name
        assertEquals(
            UUID.fromString("c4b7dd59-976e-561f-9c3b-03d9ac25d290"),
            Uuids.v5(UUID.fromString("2ed6657d-e927-568b-95e1-2665a8aea6a2"), "")
        )
    }

    @Test
    fun `v5 sets version 5 and RFC variant`() {
        val uuid = Uuids.v5(Uuids.NAMESPACE_URL, "anything")
        assertEquals(5, uuid.version())
        assertEquals(2, uuid.variant())
    }

    @Test
    fun `v5 differs from java nameUUIDFromBytes which is v3`() {
        val v3 = UUID.nameUUIDFromBytes("www.example.com".toByteArray())
        assertEquals(3, v3.version())
        assertNotEquals(v3, Uuids.v5(Uuids.NAMESPACE_DNS, "www.example.com"))
    }

    @Test
    fun `v4 is random version 4`() {
        val a = Uuids.v4()
        assertEquals(4, a.version())
        assertNotEquals(a, Uuids.v4())
    }
}
