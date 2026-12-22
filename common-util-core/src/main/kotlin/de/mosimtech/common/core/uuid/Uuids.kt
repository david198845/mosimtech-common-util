package de.mosimtech.common.core.uuid

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

/**
 * Erzeugung von UUIDs für URNs (MoMaSoft-116).
 *
 * - [v4]: zufällig – Standard, so werden IDs beim Anlegen automatisch erzeugt.
 * - [v5]: namensbasiert nach RFC 9562 §5.5 (SHA-1 über Namespace-UUID + Name in UTF-8).
 *   Gleicher Namespace + gleicher Name ergeben auf jedem System dieselbe UUID, z. B. im Backend
 *   und in der App. Testvektoren: `docs/uuid-v5-test-vectors.md`.
 *
 * `java.util.UUID.nameUUIDFromBytes` erzeugt Version 3 (MD5) und ist **nicht** gleichwertig.
 */
object Uuids {

    /** RFC 9562 §6.6: Namespace für voll qualifizierte Domainnamen. */
    @JvmField
    val NAMESPACE_DNS: UUID = UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8")

    /** RFC 9562 §6.6: Namespace für URLs. */
    @JvmField
    val NAMESPACE_URL: UUID = UUID.fromString("6ba7b811-9dad-11d1-80b4-00c04fd430c8")

    /** RFC 9562 §6.6: Namespace für ISO-OIDs. */
    @JvmField
    val NAMESPACE_OID: UUID = UUID.fromString("6ba7b812-9dad-11d1-80b4-00c04fd430c8")

    /** RFC 9562 §6.6: Namespace für X.500-DNs. */
    @JvmField
    val NAMESPACE_X500: UUID = UUID.fromString("6ba7b814-9dad-11d1-80b4-00c04fd430c8")

    private const val VERSION_5 = 0x50
    private const val VERSION_MASK = 0x0f
    private const val VARIANT_RFC = 0x80
    private const val VARIANT_MASK = 0x3f
    private const val UUID_BYTES = 16

    /** Zufällige UUID (Version 4). */
    @JvmStatic
    fun v4(): UUID = UUID.randomUUID()

    /** Namensbasierte UUID (Version 5, SHA-1) für [name] im Namensraum [namespace]. */
    @JvmStatic
    fun v5(namespace: UUID, name: String): UUID {
        val sha1 = MessageDigest.getInstance("SHA-1")
        sha1.update(toBytes(namespace))
        sha1.update(name.toByteArray(Charsets.UTF_8))
        val hash = sha1.digest().copyOf(UUID_BYTES)
        hash[6] = ((hash[6].toInt() and VERSION_MASK) or VERSION_5).toByte()
        hash[8] = ((hash[8].toInt() and VARIANT_MASK) or VARIANT_RFC).toByte()
        val buffer = ByteBuffer.wrap(hash)
        return UUID(buffer.long, buffer.long)
    }

    private fun toBytes(uuid: UUID): ByteArray =
        ByteBuffer.allocate(UUID_BYTES)
            .putLong(uuid.mostSignificantBits)
            .putLong(uuid.leastSignificantBits)
            .array()
}
