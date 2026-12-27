package de.mosimtech.common.vault.messaging

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.vault.core.VaultOperations
import org.springframework.vault.core.VaultTransitOperations
import org.springframework.vault.support.Plaintext
import org.springframework.vault.support.Signature
import java.math.BigDecimal
import java.time.Instant

/**
 * Prüfung über den empfangenen Payload: Der Empfänger kennt einen anderen DTO-Stand als der Sender.
 * Vault (Mock) akzeptiert nur die Eingabe, die der Sender tatsächlich signiert hat.
 */
class VerifierReceivedPayloadTest {

    /** DTO des Empfängers: hat ein Feld mit Standardwert, das der Sender nicht kannte. */
    data class ReceiverDto(val text: String, val newFlag: Boolean = false)

    data class AmountDto(val amount: BigDecimal)

    private val vaultOperations: VaultOperations = mock()
    private val transit: VaultTransitOperations = mock()
    private lateinit var verifier: VaultTransitMessageVerifier

    private val issuedAt = Instant.parse("2026-12-17T00:00:00Z")

    @BeforeEach
    fun setUp() {
        whenever(vaultOperations.opsForTransit()).thenReturn(transit)
        verifier = VaultTransitMessageVerifier(vaultOperations, "test-key")
    }

    private fun acceptOnly(signedPayloadJson: String, mode: PayloadSigningMode = PayloadSigningMode.FULL) {
        val expected = buildSigningInput(
            signedPayloadJson.toByteArray(), issuedAt, null, "m1", "svc", null, mode
        )
        whenever(transit.verify(eq("test-key"), any<Plaintext>(), any<Signature>())).thenAnswer {
            (it.arguments[1] as Plaintext).plaintext.contentEquals(expected)
        }
    }

    private fun body(payloadJson: String, extra: String = "") =
        """{"issuedAt":"2026-12-17T00:00:00Z","messageId":"m1","payload":$payloadJson,"signature":"vault:v1:sig"$extra}"""
            .toByteArray()

    private fun <T> envelope(payload: T, mode: PayloadSigningMode? = null) =
        SignedMessageEnvelope(payload, issuedAt, null, "vault:v1:sig", "m1", mode)

    @Test
    fun `older sender without the new field is accepted via the received payload`() {
        acceptOnly("""{"text":"hallo"}""")

        assertThat(verifier.verify(envelope(ReceiverDto("hallo")), "svc", null, body("""{"text":"hallo"}"""))).isTrue()
    }

    @Test
    fun `same message is rejected without the raw body (DTO serialization adds newFlag)`() {
        acceptOnly("""{"text":"hallo"}""")

        assertThat(verifier.verify(envelope(ReceiverDto("hallo")), "svc")).isFalse()
    }

    @Test
    fun `newer sender with a field unknown to the receiver is accepted`() {
        acceptOnly("""{"text":"hallo","unknown":"x"}""")

        assertThat(
            verifier.verify(envelope(ReceiverDto("hallo")), "svc", null, body("""{"text":"hallo","unknown":"x"}"""))
        ).isTrue()
    }

    /** Der Nachrichtenwandler schreibt in Deklarationsreihenfolge und mit `null`, signiert ist sortiert und ohne `null`. */
    @Test
    fun `wire order and nulls differ from the signed form at every level`() {
        acceptOnly("""{"items":[{"a":1,"b":{"x":"1","y":"2"}}],"text":"hallo"}""")

        val sent = """{"text":"hallo","none":null,"items":[{"b":{"y":"2","x":"1"},"none":null,"a":1}]}"""
        assertThat(verifier.verify(envelope(ReceiverDto("hallo")), "svc", null, body(sent))).isTrue()
    }

    @Test
    fun `changed list order is rejected`() {
        acceptOnly("""{"items":["a","b"],"text":"hallo"}""")

        assertThat(
            verifier.verify(envelope(ReceiverDto("hallo")), "svc", null, body("""{"text":"hallo","items":["b","a"]}"""))
        ).isFalse()
    }

    @Test
    fun `decimal places of amounts are preserved`() {
        acceptOnly("""{"amount":10.00}""")

        assertThat(
            verifier.verify(envelope(AmountDto(BigDecimal("10.00"))), "svc", null, body("""{"amount":10.00}"""))
        ).isTrue()
    }

    @Test
    fun `digest mode also uses the received payload`() {
        acceptOnly("""{"text":"hallo"}""", PayloadSigningMode.DIGEST)

        assertThat(
            verifier.verify(
                envelope(ReceiverDto("hallo"), PayloadSigningMode.DIGEST), "svc", null, body("""{"text":"hallo"}""")
            )
        ).isTrue()
    }

    @Test
    fun `tampered payload is rejected even with raw body`() {
        acceptOnly("""{"text":"hallo"}""")

        assertThat(
            verifier.verify(envelope(ReceiverDto("böse")), "svc", null, body("""{"text":"böse"}"""))
        ).isFalse()
    }

    @Test
    fun `a matching received payload needs a single vault call`() {
        acceptOnly("""{"text":"hallo"}""")

        verifier.verify(envelope(ReceiverDto("hallo")), "svc", null, body("""{"text":"hallo"}"""))

        verify(transit, times(1)).verify(eq("test-key"), any<Plaintext>(), any<Signature>())
    }

    @Test
    fun `unreadable raw body falls back to the DTO serialization`() {
        acceptOnly("""{"text":"hallo"}""")

        assertThat(verifier.verify(envelope("ignored"), "svc", null, "kein json".toByteArray())).isFalse()
        assertThat(ReceivedPayload.bytes("kein json".toByteArray())).isNull()
    }
}
