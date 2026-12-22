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
 * (Namespace aus `@UrnNamespace`).
 */
@MappedSuperclass
@EntityListeners(value = [UrnEntityListener::class])
open class AbstractEntity : Identifiable {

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
