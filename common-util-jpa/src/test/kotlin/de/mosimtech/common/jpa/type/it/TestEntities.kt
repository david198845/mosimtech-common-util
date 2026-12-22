package de.mosimtech.common.jpa.type.it

import de.mosimtech.common.core.annotations.UrnNamespace
import de.mosimtech.common.jpa.entity.AbstractBaseEntity
import de.mosimtech.common.jpa.repository.UrnCrudRepository
import de.mosimtech.common.jpa.repository.UserUrnRepository
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.stereotype.Repository

// Test-Entities sind "open", weil dieses Modul kein kotlin-allopen/jpa-Plugin nutzt (Services tun es).

@Entity
@Table(name = "test_items")
@UrnNamespace("test.jpa", ["item"])
open class TestItemEntity : AbstractBaseEntity() {
    @Column(name = "name", nullable = false)
    open var name: String = ""
}

@Entity
@Table(name = "test_children")
@UrnNamespace("test.jpa", ["child"])
open class TestChildEntity : AbstractBaseEntity() {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    open lateinit var item: TestItemEntity
}

@Repository
interface TestItemRepository : UserUrnRepository<TestItemEntity>

@Repository
interface TestChildRepository : UrnCrudRepository<TestChildEntity>

/** Ergebnis einer DTO-Konstruktor-Projektion auf die ID (siehe StringIdQueriesTest). */
data class StringIdView(val id: String)

data class UrnIdView(val id: de.mosimtech.common.core.urn.Urn)
