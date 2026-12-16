package de.mosimtech.common.vault.messaging

import org.springframework.vault.core.VaultOperations
import org.springframework.vault.support.Plaintext
import org.springframework.vault.support.Signature
import java.time.Instant

class VaultTransitMessageVerifier(
    private val vaultOperations: VaultOperations,
    private val keyName: String,
) {
    /**
     * @param rawBody der unveränderte Body der empfangenen Nachricht (die serialisierte Envelope).
     *   Ist er angegeben, wird zuerst über den Payload geprüft, wie er empfangen wurde (siehe
     *   [ReceivedPayload]); so bleibt die Signatur gültig, wenn Sender und Empfänger verschiedene
     *   DTO-Stände haben. Ohne ihn bzw. als Rückfall wird das gelesene DTO neu serialisiert.
     */
    fun <T> verify(
        envelope: SignedMessageEnvelope<T>,
        serviceAccountToken: String,
        userToken: String? = null,
        rawBody: ByteArray? = null,
    ): Boolean =
        isSignatureValid(envelope, serviceAccountToken, userToken, rawBody)
            && isMessageNotExpired(envelope)

    /**
     * Der Modus kommt aus der Envelope; fehlt er, wurde vollständig signiert.
     *
     * Bei vollständiger Signatur wird gegen die aktuelle Serialisierung und, falls das fehlschlaegt,
     * gegen die bis 3.3.7 gueltige geprueft. So kann jeder Service einzeln aktualisiert werden, statt
     * dass Sender und Empfaenger gleichzeitig umgestellt werden muessen. Die Signatur muss in beiden
     * Faellen stimmen — akzeptiert werden nur diese zwei fest definierten Serialisierungen.
     *
     * Der Hash-Modus kam erst nach der UTC-Festlegung und kennt deshalb nur die aktuelle.
     *
     * Vor allen DTO-Serialisierungen steht, wenn [rawBody] vorliegt, der empfangene Payload selbst.
     * Die Prüfungen laufen nacheinander und brechen beim ersten Treffer ab, im Normalfall ist das
     * also ein einziger Vault-Aufruf.
     */
    private fun <T> isSignatureValid(
        envelope: SignedMessageEnvelope<T>,
        serviceAccountToken: String,
        userToken: String?,
        rawBody: ByteArray?,
    ): Boolean {
        val mode = envelope.payloadSigning ?: PayloadSigningMode.FULL
        val received = rawBody?.let { ReceivedPayload.bytes(it) }
        fun matches(payloadBytes: () -> ByteArray) =
            matchesSignature(payloadBytes(), envelope, serviceAccountToken, userToken, mode)

        return (received != null && matches { received })
            || matches { CanonicalMessageMapper.mapper.writeValueAsBytes(envelope.payload) }
            || (mode == PayloadSigningMode.FULL &&
                matches { CanonicalMessageMapper.legacyMapper.writeValueAsBytes(envelope.payload) })
    }

    private fun <T> matchesSignature(
        payloadBytes: ByteArray,
        envelope: SignedMessageEnvelope<T>,
        serviceAccountToken: String,
        userToken: String?,
        mode: PayloadSigningMode,
    ): Boolean {
        // Der Hash wird hier aus dem empfangenen Payload berechnet — nie aus einem mitgeschickten Wert.
        val input = buildSigningInput(
            payloadBytes,
            envelope.issuedAt,
            envelope.exp,
            envelope.messageId,
            serviceAccountToken,
            userToken,
            mode,
        )
        return vaultOperations.opsForTransit().verify(
            keyName,
            Plaintext.of(input),
            Signature.of(envelope.signature),
        )
    }

    private fun isMessageNotExpired(envelope: SignedMessageEnvelope<*>): Boolean =
        envelope.exp == null || Instant.now().isBefore(envelope.exp)

    // jwt.iat <= envelope.issuedAt < jwt.exp (exp ist exklusiv gemäß JWT RFC 7519 §4.1.4)
    fun <T> isTokenValidAtIssuance(envelope: SignedMessageEnvelope<T>, jwtIat: Instant, jwtExp: Instant): Boolean =
        !envelope.issuedAt.isBefore(jwtIat) && envelope.issuedAt.isBefore(jwtExp)
}
