package de.mosimtech.common.jpa.type.it

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable

/**
 * URN-Identifier gegen ein echtes PostgreSQL (MoMaSoft-115).
 *
 * Nur aktiv, wenn `COMMON_UTIL_TEST_PG_URL` gesetzt ist, z. B. gegen einen Wegwerf-Container:
 * ```
 * docker run -d --rm --name cu-pg -e POSTGRES_PASSWORD=test -p 55432:5432 postgres:17
 * COMMON_UTIL_TEST_PG_URL=jdbc:postgresql://localhost:55432/postgres ./gradlew :common-util-jpa:test
 * ```
 * Benutzer/Passwort über `COMMON_UTIL_TEST_PG_USER` / `COMMON_UTIL_TEST_PG_PASSWORD`
 * (Default `postgres` / `test`). Die Tabellen werden per `create-drop` angelegt und entfernt.
 */
@EnabledIfEnvironmentVariable(named = "COMMON_UTIL_TEST_PG_URL", matches = ".+")
class UrnIdentifierPostgresIT : UrnIdentifierContract() {

    override fun databaseProperties(): List<String> = listOf(
        "spring.datasource.url=${System.getenv("COMMON_UTIL_TEST_PG_URL")}",
        "spring.datasource.username=${System.getenv("COMMON_UTIL_TEST_PG_USER") ?: "postgres"}",
        "spring.datasource.password=${System.getenv("COMMON_UTIL_TEST_PG_PASSWORD") ?: "test"}",
    )

    @Test
    fun `findByNamespace uses split_part on the urn id`() {
        val id = persistItem("pg-namespace")

        val byNamespace = tx.execute { items.findByNamespace("test.jpa") }!!
        assertTrue(byNamespace.any { it.id == id })
        assertTrue(tx.execute { items.findByNamespace("other.ns") }!!.isEmpty())

        val byBoth = tx.execute { items.findByNamespaceAndSubNamespace("test.jpa", "item") }!!
        assertEquals(setOf(id), byBoth.filter { it.name == "pg-namespace" }.map { it.id }.toSet())
    }
}
