package de.mosimtech.common.core.builder

import de.mosimtech.common.core.annotations.UrnNamespace
import de.mosimtech.common.core.uuid.Uuids
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class UrnBuilderNameBasedTest {

    @UrnNamespace("momasoft.inventory", ["product"])
    private class AnnotatedType

    private class PlainType

    @Test
    fun `name based id uses uuid v5 as nss`() {
        val urn = UrnBuilder.generateNameBasedID(
            "momasoft.inventory", Uuids.NAMESPACE_URL, "https://momasoft.de/inventory/product/4006381333931", "product"
        )
        assertEquals("urn:momasoft.inventory:product:def0bd6b-99f3-5d5b-aebb-02ea4d60553e", urn.toUrnString())
    }

    @Test
    fun `name based id from UrnNamespace annotation is deterministic`() {
        val first = UrnBuilder.generateNameBasedID(AnnotatedType::class.java, Uuids.NAMESPACE_DNS, "momasoft.de")
        val second = UrnBuilder.generateNameBasedID(AnnotatedType::class.java, Uuids.NAMESPACE_DNS, "momasoft.de")
        assertEquals(first, second)
        assertEquals("urn:momasoft.inventory:product:32a0ff4d-bcee-5f81-a082-98f1862f8461", first.toUrnString())
    }

    @Test
    fun `name based id requires UrnNamespace annotation`() {
        assertFailsWith<IllegalStateException> {
            UrnBuilder.generateNameBasedID(PlainType::class.java, Uuids.NAMESPACE_DNS, "x")
        }
    }

    @Test
    fun `random id stays uuid v4`() {
        val urn = UrnBuilder.generateID("momasoft.inventory", "", "product")
        assertEquals(4, java.util.UUID.fromString(urn.nameSpecificString).version())
    }
}
