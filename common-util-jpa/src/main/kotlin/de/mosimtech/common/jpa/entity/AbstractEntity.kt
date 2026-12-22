package de.mosimtech.common.jpa.entity

import de.mosimtech.common.core.domain.Identifiable
import de.mosimtech.common.core.urn.Urn
import de.mosimtech.common.jpa.listener.UrnEntityListener
import de.mosimtech.common.jpa.type.UrnJavaType
import jakarta.persistence.*
import org.hibernate.annotations.JavaType

/**
 * Basis aller URN-identifizierten Entities.
 *
 * Der Identifier ist direkt vom Typ [Urn] und wird über den Hibernate-Java-Typ [UrnJavaType]
 * als `VARCHAR` in der Spalte `id` gespeichert (gleiche Textform wie `UrnStringConverter`).
 * Weil `id` damit das echte Identifier-Attribut ist, liefert `entity.id` auf einem Lazy-Proxy
 * die ID, ohne den Proxy zu initialisieren.
 *
 * Neue Entities bekommen ihre URN beim Persistieren automatisch über den [UrnEntityListener]
 * (Namespace aus `@UrnNamespace`). Eine vor dem Persistieren gesetzte ID bleibt erhalten.
 *
 * **Migrationshinweis für Dienste (ab 3.13.0, MoMaSoft-115):**
 * - Das private Feld `_id: String` gibt es nicht mehr. Reflection auf `_id` (z. B. in Tests)
 *   durch `entity.id = urn` ersetzen; JPQL immer über `e.id`.
 * - Projektionen auf die ID (`SELECT e.id ...`) liefern jetzt [Urn], nicht mehr `String`.
 *   Rückgabetypen wie `List<String>` auf `List<Urn>` umstellen – wegen Type-Erasure meldet der
 *   Compiler das nicht, der Fehler zeigt sich sonst erst als `ClassCastException` beim Zugriff.
 *   DTO-Konstruktor-Projektionen `new Dto(e.id)` brauchen einen `Urn`-Parameter (oder
 *   `CAST(e.id AS String)`), sonst startet das Repository nicht.
 * - Parameter dürfen weiter als String gebunden werden (`= :id`, `IN :ids`, `findById(String)`);
 *   [UrnJavaType] wandelt sie um. Bevorzugt ist die [Urn].
 * - Workarounds für Lazy-Proxies (ID über `HibernateProxy` lesen, doppelte FK-Spalten mit
 *   `insertable = false, updatable = false`) sind nicht mehr nötig: `ref.id` initialisiert nicht.
 * - Ein ungültiger Wert in der Spalte `id` führt beim Laden zu einem Fehler mit dem Wert in der
 *   Meldung (bisher: `id == null`).
 */
@MappedSuperclass
@EntityListeners(value = [UrnEntityListener::class])
open class AbstractEntity : Identifiable {

    /**
     * URN-Identifier, beim Persistieren automatisch erzeugt (v4), sofern nicht vorher gesetzt.
     *
     * Achtung: [Urn] ist veränderlich. Die hier gespeicherte Urn nach dem Persistieren nicht mehr
     * verändern (weder `id` neu setzen noch ihre Felder ändern) – die Spalte ist `updatable = false`,
     * und der Persistence Context kennt die Entity unter der ursprünglichen ID.
     */
    @field:Id
    @field:JavaType(UrnJavaType::class)
    @field:Column(name = "id", updatable = false, nullable = false)
    override var id: Urn? = null


    @Version
    @Column(name = "revision", nullable = false)
    override var version: Long? = null

    @Column(name = "valid", nullable = false, columnDefinition = "boolean default true")
    override var valid: Boolean = true

    override fun isNew(): Boolean {
        return id == null || (id != null && id!!.isDefault())
    }


    override fun toString(): String {
        return "AbstractEntity(id=$id, version=$version, valid=$valid)"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AbstractEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int {
        return id?.hashCode() ?: 0
    }


}
