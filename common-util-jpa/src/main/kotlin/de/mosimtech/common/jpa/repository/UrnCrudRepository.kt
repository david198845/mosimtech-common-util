package de.mosimtech.common.jpa.repository

import de.mosimtech.common.jpa.entity.AbstractEntity
import org.springframework.data.repository.NoRepositoryBean

/**
 * Repository interface for performing CRUD operations on entities identified by URN.
 *
 * This interface extends `JpaRepository` and provides additional methods for
 * working with entities of notificationType `AbstractEntity`, using URN as the identifier notificationType.
 *
 * The implementation of this interface is automatically provided by Spring Data JPA, except for
 * cases where custom specifications or behaviors are defined.
 *
 * Generic NotificationType:
 * @param T The notificationType of the entity, which must extend `AbstractEntity`.
 *
 * Methods:
 * - `findById(id: Urn): Optional<T>`: Retrieves an entity by its URN identifier.
 * - `existsById(id: Urn): Boolean`: Checks the existence of an entity by its URN identifier.
 * - `deleteById(id: Urn)`: Deletes an entity by its URN identifier.
 * - `findByNamespace(namespace: String): List<T>`: Finds all entities by a specific namespace.
 * - `findByNamespace(namespace: Namespace): List<T>`: Finds all entities by a `Namespace` object.
 * - `findBySubNamespace(subNamespace: List<String>): List<T>`: Finds all entities with a sub-namespace from a list of strings.
 * - `findBySubNamespace(subNamespace: String): List<T>`: Finds all entities by a specific sub-namespace.
 * - `findByNamespaceAndSubNamespace(namespace: String, subNamespace: String): List<T>`: Finds all entities by both namespace and sub-namespace.
 *
 * ID-Typ (ab 3.13.0, MoMaSoft-115):
 * Die Entity-ID ist ein echtes [de.mosimtech.common.core.urn.Urn]-Attribut. Der generische ID-Typ
 * bleibt aus Kompatibilitätsgründen `String`; `findById(String)` und Co. funktionieren weiter, weil
 * Hibernate den String in eine Urn umwandelt. Eigene Abfragen, die die ID selektieren
 * (`@Query("SELECT e.id FROM ...")`), liefern jedoch Urn-Objekte – deklariere sie als `List<Urn>`,
 * nicht als `List<String>`.
 *
 * Note:
 * This is a Spring Data repository interface and should be used with Spring's JPA repository mechanism.
 * The `@NoRepositoryBean` annotation ensures that no instance of this interface is created directly.
 * Use `UserUrnRepository` for user-scoped queries that depend on `userId`.
 */
@NoRepositoryBean
interface UrnCrudRepository<T : AbstractEntity> : IdentifiableRepository<T> {
}
