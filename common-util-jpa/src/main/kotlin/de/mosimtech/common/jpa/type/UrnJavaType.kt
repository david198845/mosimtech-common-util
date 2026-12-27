package de.mosimtech.common.jpa.type

import de.mosimtech.common.core.urn.Urn
import org.hibernate.type.SqlTypes
import org.hibernate.type.descriptor.WrapperOptions
import org.hibernate.type.descriptor.java.AbstractClassJavaType
import org.hibernate.type.descriptor.java.CoercionException
import org.hibernate.type.descriptor.java.ImmutableMutabilityPlan
import org.hibernate.type.descriptor.java.spi.JdbcTypeRecommendationException
import org.hibernate.type.descriptor.jdbc.JdbcType
import org.hibernate.type.descriptor.jdbc.JdbcTypeIndicators

/**
 * Hibernate-Java-Typ für [Urn].
 *
 * Bildet eine URN auf eine `VARCHAR`-Spalte ab, und zwar in exakt derselben Textform wie der
 * [de.mosimtech.common.jpa.converter.UrnStringConverter] (`Urn.toUrnString()` / `Urn.parse()`).
 *
 * Anders als ein `AttributeConverter` ist ein Java-Typ auch am `@Id` erlaubt. Dadurch kann der
 * Identifier selbst vom Typ [Urn] sein, und Hibernate erkennt `getId()` als Identifier-Getter:
 * ein Zugriff auf `entity.id` initialisiert einen Lazy-Proxy nicht mehr.
 *
 * Gleichheit und Hash-Code bildet Hibernate über die gespeicherte Textform (`toUrnString()`), nicht
 * über `Urn.equals`: dieses vergleicht Sub-Namespaces als Menge, sodass `urn:ns:a:b:x` und
 * `urn:ns:b:a:x` gleich wären – als Identifier aber zwei verschiedene Zeilen sind.
 *
 * Auch die Reihenfolge folgt der Textform. [Urn] ist nicht `Comparable`, Hibernate braucht für
 * `hibernate.order_updates` aber einen Vergleicher: Ohne ihn bricht der Flush ab, sobald eine Transaktion
 * mehrere Entities derselben Klasse ändert.
 *
 * Der Typ wird als unveränderlich behandelt (keine Kopie, kein Dirty-Check des Inhalts).
 * [Urn] ist jedoch technisch veränderlich (`namespace`, `nameSpecificString`, … sind `var`):
 * Eine als ID verwendete Urn darf nach dem Persistieren **nicht** verändert werden – sonst passen
 * Persistence-Context-Schlüssel und Datenbankzeile nicht mehr zusammen. Für eine andere ID eine neue
 * Urn verwenden.
 */
class UrnJavaType : AbstractClassJavaType<Urn>(
    Urn::class.java,
    ImmutableMutabilityPlan.instance(),
    compareBy(Urn::toUrnString),
) {

    override fun getRecommendedJdbcType(indicators: JdbcTypeIndicators): JdbcType =
        indicators.typeConfiguration.jdbcTypeRegistry.getDescriptor(SqlTypes.VARCHAR)
            ?: throw JdbcTypeRecommendationException("No VARCHAR JdbcType registered for Urn")

    override fun toString(value: Urn): String = value.toUrnString()

    override fun areEqual(one: Urn?, another: Urn?): Boolean =
        one === another || (one != null && another != null && one.toUrnString() == another.toUrnString())

    override fun extractHashCode(value: Urn): Int = value.toUrnString().hashCode()

    override fun fromString(string: CharSequence): Urn = parseOrFail(string.toString())

    @Suppress("UNCHECKED_CAST")
    override fun <X : Any?> unwrap(value: Urn?, type: Class<X>, options: WrapperOptions): X? {
        if (value == null) return null
        return when {
            Urn::class.java.isAssignableFrom(type) -> value as X
            String::class.java.isAssignableFrom(type) || CharSequence::class.java == type -> value.toUrnString() as X
            else -> throw unknownUnwrap(type)
        }
    }

    override fun <X : Any?> wrap(value: X?, options: WrapperOptions): Urn? = when (value) {
        null -> null
        is Urn -> value
        is CharSequence -> parseOrFail(value.toString())
        else -> throw unknownWrap(value.javaClass)
    }

    /**
     * Erlaubt, dass Aufrufer weiterhin den URN-String übergeben, z. B. `findById("urn:...")`
     * aus dem String-typisierten Spring-Data-Repository oder `setParameter("id", "urn:...")`.
     *
     * Nicht umwandelbare Werte werfen eine [CoercionException]: Hibernate fängt sie z. B. beim
     * Binden einer Collection an `IN :ids` ab und bindet dann die Elemente einzeln.
     */
    override fun coerce(value: Any?): Urn? = when (value) {
        null -> null
        is Urn -> value
        is CharSequence -> Urn.parse(value.toString())
            ?: throw CoercionException("Not a valid URN: '$value'")
        else -> throw CoercionException("Cannot coerce ${value.javaClass.name} to Urn")
    }

    /**
     * Wandelt einen Spaltenwert in eine [Urn]. Ein ungültiger Wert (z. B. Altdaten ohne `urn:`-Präfix)
     * führt zu einer klaren Fehlermeldung mit dem Wert, statt später als `null`-ID aufzufallen.
     */
    private fun parseOrFail(value: String): Urn =
        Urn.parse(value) ?: throw IllegalArgumentException(
            "Invalid URN value '$value' in identifier column, expected 'urn:<namespace>[:<snid>...]:<nss>'"
        )

    companion object {
        /** Gemeinsame Instanz; der Typ ist zustandslos. */
        @JvmField
        val INSTANCE = UrnJavaType()
    }
}
