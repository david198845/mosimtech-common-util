package de.mosimtech.common.jpa.type.it

import de.mosimtech.common.core.urn.Urn
import de.mosimtech.common.jpa.repository.UrnCrudRepository
import de.mosimtech.common.jpa.repository.impl.UrnCrudRepositoryImpl
import jakarta.persistence.EntityManager
import org.springframework.data.jpa.repository.Query
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import org.springframework.data.repository.query.Param

/**
 * Typische Service-Abfragen, die die ID noch als String führen. Bewusst als verschachteltes
 * Interface (wird nicht gescannt) und von Hand erzeugt, damit eine nicht startfähige Abfrage nur
 * ihren eigenen Test betrifft und nicht den ganzen Kontext.
 */
object StringIdQueriesContract {

    interface DerivedStringIdQueries : UrnCrudRepository<TestItemEntity> {
        fun findAllByIdIn(ids: Collection<String>): List<TestItemEntity>
        fun existsByIdAndUserId(id: String, userId: Urn): Boolean
    }

    interface DerivedUrnIdQueries : UrnCrudRepository<TestItemEntity> {
        fun findAllByIdIn(ids: Collection<Urn>): List<TestItemEntity>
        fun existsByIdAndUserId(id: Urn, userId: Urn): Boolean
    }

    interface StringConstructorProjection : UrnCrudRepository<TestItemEntity> {
        @Query("SELECT new de.mosimtech.common.jpa.type.it.StringIdView(t.id) FROM TestItemEntity t WHERE t.name = :name")
        fun findIdViewByName(@Param("name") name: String): StringIdView?
    }

    interface CastStringConstructorProjection : UrnCrudRepository<TestItemEntity> {
        @Query("SELECT new de.mosimtech.common.jpa.type.it.StringIdView(CAST(t.id AS String)) FROM TestItemEntity t WHERE t.name = :name")
        fun findIdViewByName(@Param("name") name: String): StringIdView?
    }

    interface UrnConstructorProjection : UrnCrudRepository<TestItemEntity> {
        @Query("SELECT new de.mosimtech.common.jpa.type.it.UrnIdView(t.id) FROM TestItemEntity t WHERE t.name = :name")
        fun findIdViewByName(@Param("name") name: String): UrnIdView?
    }

    fun <R : Any> create(em: EntityManager, type: Class<R>): R =
        JpaRepositoryFactory(em)
            .apply { setRepositoryBaseClass(UrnCrudRepositoryImpl::class.java) }
            .getRepository(type)
}
