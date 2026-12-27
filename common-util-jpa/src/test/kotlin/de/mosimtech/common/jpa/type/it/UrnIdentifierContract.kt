package de.mosimtech.common.jpa.type.it

import de.mosimtech.common.core.builder.UrnBuilder
import de.mosimtech.common.core.urn.Urn
import de.mosimtech.common.core.uuid.Uuids
import de.mosimtech.common.jpa.converter.UrnStringConverter
import jakarta.persistence.EntityManager
import org.hibernate.Hibernate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.WebApplicationType
import org.springframework.data.repository.query.QueryCreationException
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.transaction.support.TransactionTemplate

/**
 * Beweist, dass der Identifier als [Urn] (Hibernate-JavaType) alle bisherigen Automatismen
 * behält und Lazy-Proxies beim Lesen der ID nicht mehr initialisiert werden (MoMaSoft-115).
 *
 * Läuft gegen jede Datenbank, die eine Unterklasse über [databaseProperties] einstellt
 * (H2 immer, PostgreSQL optional).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class UrnIdentifierContract {

    protected lateinit var context: ConfigurableApplicationContext

    /** Datenbankspezifische Spring-Properties (leer = eingebettete H2). */
    protected abstract fun databaseProperties(): List<String>

    // Kontext von Hand gestartet: die SpringExtension (spring-test 7) braucht JUnit >= 5.13,
    // dieses Projekt testet mit JUnit 5.10.
    @BeforeAll
    fun startContext() {
        val properties = listOf(
            "spring.main.banner-mode=off",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.jpa.properties.jakarta.persistence.validation.mode=none",
            // Gebündelte Schreibzugriffe wie in den Diensten: Hibernate sortiert die Updates dann nach der ID
            "spring.jpa.properties.hibernate.jdbc.batch_size=50",
            "spring.jpa.properties.hibernate.order_inserts=true",
            "spring.jpa.properties.hibernate.order_updates=true",
        ) + databaseProperties()
        context = SpringApplicationBuilder(JpaTestApplication::class.java)
            .web(WebApplicationType.NONE)
            .properties(*properties.toTypedArray())
            .run()
    }

    @AfterAll
    fun stopContext() = context.close()

    protected val tx: TransactionTemplate get() = context.getBean(TransactionTemplate::class.java)
    protected val em: EntityManager get() = context.getBean(EntityManager::class.java)
    protected val items: TestItemRepository get() = context.getBean(TestItemRepository::class.java)
    private val children: TestChildRepository get() = context.getBean(TestChildRepository::class.java)

    protected val owner = Urn("user", "owner-1", setOf("keycloak"))

    protected fun newItem(name: String) = TestItemEntity().apply {
        this.name = name
        this.userId = owner
    }

    protected fun insertRaw(id: String, name: String) = tx.executeWithoutResult {
        em.createNativeQuery(
            "INSERT INTO test_items (id, name, user_id, created_by, creation_date, revision, valid) " +
                    "VALUES (?1, ?2, ?3, ?3, CURRENT_TIMESTAMP, 0, true)"
        ).setParameter(1, id).setParameter(2, name).setParameter(3, owner.toUrnString()).executeUpdate()
    }

    protected fun persistItem(name: String): Urn = tx.execute {
        val item = newItem(name)
        items.persist(item)
        item.id!!
    }!!

    @Test
    fun `persist generates urn from UrnNamespace`() {
        val item = newItem("generated")
        assertNull(item.id)
        assertTrue(item.isNew())

        tx.executeWithoutResult { items.persist(item) }

        val id = requireNotNull(item.id)
        assertEquals("test.jpa", id.namespace)
        assertEquals(setOf("item"), id.subNamespaceIdentifier)
        assertFalse(id.isDefault())
        assertFalse(item.isNew())
    }

    @Test
    fun `id is stored as the same varchar string as UrnStringConverter`() {
        val id = persistItem("roundtrip")

        val raw = tx.execute {
            em.createNativeQuery("SELECT id FROM test_items WHERE name = 'roundtrip'").singleResult as String
        }
        assertEquals(UrnStringConverter().convertToDatabaseColumn(id), raw)
        assertEquals(id.toUrnString(), raw)

        val column = tx.execute {
            em.createNativeQuery(
                "SELECT UPPER(DATA_TYPE), CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS " +
                        "WHERE UPPER(TABLE_NAME) = 'TEST_ITEMS' AND UPPER(COLUMN_NAME) = 'ID'"
            ).singleResult as Array<*>
        }!!
        assertEquals("CHARACTER VARYING", column[0])
        assertEquals(255L, (column[1] as Number).toLong())
    }

    @Test
    fun `row written as plain string is read back as equal urn`() {
        val raw = "urn:test.jpa:item:legacy-0001"
        insertRaw(raw, "legacy")

        val loaded = requireNotNull(tx.execute { items.findById(Urn.parse(raw)!!) })
        assertEquals(raw, loaded.id!!.toUrnString())

        // Update an dieser Zeile muss die WHERE-Klausel mit dem unveränderten String treffen.
        tx.executeWithoutResult {
            val managed = items.findById(Urn.parse(raw)!!)!!
            managed.name = "legacy-updated"
        }
        assertEquals("legacy-updated", tx.execute { items.findById(Urn.parse(raw)!!)!!.name })
    }

    @Test
    fun `several updates in one transaction are ordered by id`() {
        val ids = listOf("batch-a", "batch-b", "batch-c").map { persistItem(it) }

        tx.executeWithoutResult {
            ids.forEach { id -> items.findById(id)!!.name += "-updated" }
        }

        val names = tx.execute { ids.map { items.findById(it)!!.name } }
        assertEquals(listOf("batch-a-updated", "batch-b-updated", "batch-c-updated"), names)
    }

    @Test
    fun `reading id of getReference proxy does not initialise it`() {
        val id = persistItem("proxy")

        tx.executeWithoutResult {
            val ref = em.getReference(TestItemEntity::class.java, id)
            assertFalse(Hibernate.isInitialized(ref))
            assertEquals(id, ref.id)
            assertFalse(Hibernate.isInitialized(ref), "reading ref.id must not initialise the proxy")
        }
    }

    @Test
    fun `reading id of lazy association does not initialise it`() {
        val itemId = persistItem("parent")
        val childId = tx.execute {
            val child = TestChildEntity().apply {
                userId = owner
                item = em.getReference(TestItemEntity::class.java, itemId)
            }
            children.persist(child)
            child.id!!
        }!!

        tx.executeWithoutResult {
            em.clear()
            val child = children.findById(childId)!!
            val lazyItem = child.item
            assertFalse(Hibernate.isInitialized(lazyItem))
            assertEquals(itemId, lazyItem.id)
            assertFalse(Hibernate.isInitialized(lazyItem), "reading child.item.id must not initialise the proxy")
        }
    }

    @Test
    fun `UrnCrudRepository finds, checks and deletes by urn`() {
        val id = persistItem("repo")

        assertEquals("repo", tx.execute { items.findById(id) }?.name)
        assertTrue(tx.execute { items.existsById(id) }!!)
        assertNull(tx.execute { items.findById(Urn("test.jpa", "missing", setOf("item"))) })

        tx.executeWithoutResult { items.deleteById(id) }
        assertFalse(tx.execute { items.existsById(id) }!!)
    }

    @Test
    fun `string based lookups keep working via coercion`() {
        val id = persistItem("string-lookup")

        // Spring-Data-Methoden mit String-ID (Repository ist weiterhin <T, String> typisiert)
        assertEquals("string-lookup", tx.execute { items.findById(id.toUrnString()) }?.orElse(null)?.name)
        assertTrue(tx.execute { items.existsById(id.toUrnString()) }!!)

        // Eigene JPQL in Services, die die ID noch als String binden
        val viaJpql = tx.execute {
            em.createQuery("SELECT t FROM TestItemEntity t WHERE t.id = :id", TestItemEntity::class.java)
                .setParameter("id", id.toUrnString())
                .singleResult
        }
        assertEquals(id, viaJpql?.id)

        // IN-Liste mit String-IDs (z. B. @Query("... WHERE e.id IN :ids") mit Collection<String>)
        val viaInList = tx.execute {
            em.createQuery("SELECT t FROM TestItemEntity t WHERE t.id IN :ids", TestItemEntity::class.java)
                .setParameter("ids", listOf(id.toUrnString(), "urn:test.jpa:item:does-not-exist"))
                .resultList
        }!!
        assertEquals(listOf(id), viaInList.map { it.id })
    }

    @Test
    fun `selecting the id returns Urn objects, not strings`() {
        // Verhaltensänderung: "SELECT t.id" lieferte bisher String (_id), jetzt Urn.
        val id = persistItem("select-id")
        val selected = tx.execute {
            em.createQuery("SELECT t.id FROM TestItemEntity t WHERE t.name = 'select-id'").singleResult
        }
        assertEquals(id, selected)
        assertTrue(selected is Urn)
    }

    @Test
    fun `sub namespace query on id still works`() {
        val id = persistItem("namespace")
        val found = tx.execute { items.findBySubNamespace("item") }!!
        assertTrue(found.any { it.id == id })
    }

    @Test
    fun `auditing fields are filled automatically`() {
        val id = persistItem("audited")

        val item = tx.execute { items.findById(id) }!!
        assertNotNull(item.creationDate)
        assertNotNull(item.lastModifiedDate)
        assertEquals(Urn("user", "SYSTEM"), item.createdBy)
        assertEquals(Urn("user", "SYSTEM"), item.lastModifiedBy)
        assertEquals(0L, item.version)
        assertTrue(item.valid)
        assertEquals(owner, item.userId)
    }

    @Test
    fun `invalid id in database fails with the column value in the message`() {
        insertRaw("not-a-urn-4711", "broken")

        val error = assertThrows<RuntimeException> {
            tx.execute {
                em.createQuery("SELECT t FROM TestItemEntity t WHERE t.name = 'broken'", TestItemEntity::class.java)
                    .resultList
            }
        }
        val messages = generateSequence<Throwable>(error) { it.cause }.mapNotNull { it.message }.toList()
        assertTrue(messages.any { "not-a-urn-4711" in it }, "messages: $messages")

        tx.executeWithoutResult {
            em.createNativeQuery("DELETE FROM test_items WHERE name = 'broken'").executeUpdate()
        }
    }

    @Test
    fun `id set before persist is kept by the listener`() {
        val preset = Urn("test.jpa", "fixed-0001", setOf("item"))
        val item = newItem("preset").apply { id = preset }

        tx.executeWithoutResult { items.persist(item) }

        assertEquals(preset, item.id)
        assertEquals("preset", tx.execute { items.findById(preset) }?.name)
    }

    @Test
    fun `name based v5 id set before persist is kept and deterministic`() {
        val name = "https://momasoft.de/test/item/v5-0001"
        val preset = UrnBuilder.generateNameBasedID(TestItemEntity::class.java, Uuids.NAMESPACE_URL, name)
        val item = newItem("preset-v5").apply { id = preset }

        tx.executeWithoutResult { items.persist(item) }

        assertEquals(preset, item.id)
        assertEquals(UrnBuilder.generateNameBasedID(TestItemEntity::class.java, Uuids.NAMESPACE_URL, name), item.id)
        assertEquals(5, java.util.UUID.fromString(item.id!!.nameSpecificString).version())
        assertEquals("preset-v5", tx.execute { items.findById(preset) }?.name)
    }

    @Test
    fun `generated id without preset is uuid v4`() {
        val id = persistItem("random-v4")
        assertEquals(4, java.util.UUID.fromString(id.nameSpecificString).version())
    }

    @Test
    fun `ids differing only in sub namespace order are different entities`() {
        val ab = Urn("test.jpa", "same-nss", linkedSetOf("a", "b"))
        val ba = Urn("test.jpa", "same-nss", linkedSetOf("b", "a"))
        assertEquals(ab, ba, "Urn.equals vergleicht Sub-Namespaces als Menge")
        assertFalse(ab.toUrnString() == ba.toUrnString())

        tx.executeWithoutResult {
            items.persist(newItem("order-ab").apply { id = ab })
            items.persist(newItem("order-ba").apply { id = ba })
        }

        tx.executeWithoutResult {
            val first = items.findById(ab)!!
            val second = items.findById(ba)!!
            assertEquals("order-ab", first.name)
            assertEquals("order-ba", second.name)
            assertEquals(ab.toUrnString(), first.id!!.toUrnString())
            assertEquals(ba.toUrnString(), second.id!!.toUrnString())
        }
    }

    @Test
    fun `user scoped lookups bind urn for id and userId`() {
        val id = persistItem("user-scoped")
        val stranger = Urn("user", "someone-else", setOf("keycloak"))

        assertEquals("user-scoped", tx.execute { items.findByIdAndUserId(id, owner) }?.name)
        assertNull(tx.execute { items.findByIdAndUserId(id, stranger) })
        assertEquals("user-scoped", tx.execute { items.findByIdAndUserIdAndValidTrue(id, owner) }?.name)
        assertNull(tx.execute { items.findByIdAndUserIdAndValidFalse(id, owner) })
        assertEquals("user-scoped", tx.execute { items.findByIdAndUserIdAndValid(id, owner, true) }?.name)
        assertNull(tx.execute { items.findByIdAndUserIdAndValid(id, owner, false) })
        assertNull(tx.execute { items.findByIdAndUserIdAndValid(id, stranger, true) })
    }

    // --- Spring-Data-Abfragen aus Services mit String-ID (Review MoMaSoft-115) ---

    private inline fun <reified R : Any> repo(): R = StringIdQueriesContract.create(em, R::class.java)

    @Test
    fun `derived queries with urn parameters work`() {
        val id = persistItem("derived-urn")
        val queries = repo<StringIdQueriesContract.DerivedUrnIdQueries>()
        assertEquals(listOf(id), tx.execute { queries.findAllByIdIn(listOf(id)) }!!.map { it.id })
        assertTrue(tx.execute { queries.existsByIdAndUserId(id, owner) }!!)
    }

    @Test
    fun `derived queries with string parameters still work`() {
        val id = persistItem("derived-string")
        val queries = repo<StringIdQueriesContract.DerivedStringIdQueries>()
        assertEquals(listOf(id), tx.execute { queries.findAllByIdIn(listOf(id.toUrnString())) }!!.map { it.id })
        assertTrue(tx.execute { queries.existsByIdAndUserId(id.toUrnString(), owner) }!!)
    }

    @Test
    fun `constructor projection with urn parameter works`() {
        val id = persistItem("projection-urn")
        val queries = repo<StringIdQueriesContract.UrnConstructorProjection>()
        assertEquals(UrnIdView(id), tx.execute { queries.findIdViewByName("projection-urn") })
    }

    @Test
    fun `constructor projection with string parameter is a breaking change`() {
        // BRUCH ab 3.13.0: "new Dto(e.id)" mit String-Konstruktor scheitert schon beim Anlegen des
        // Repositories (also beim Start des Dienstes). Ersatz: Konstruktor mit Urn oder CAST(e.id AS String).
        assertThrows<QueryCreationException> { repo<StringIdQueriesContract.StringConstructorProjection>() }
    }

    @Test
    fun `constructor projection with cast to string works`() {
        val id = persistItem("projection-cast")
        val queries = repo<StringIdQueriesContract.CastStringConstructorProjection>()
        assertEquals(StringIdView(id.toUrnString()), tx.execute { queries.findIdViewByName("projection-cast") })
    }
}
