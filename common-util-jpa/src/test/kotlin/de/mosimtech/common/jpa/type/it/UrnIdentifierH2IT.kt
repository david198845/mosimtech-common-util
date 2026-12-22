package de.mosimtech.common.jpa.type.it

/** URN-Identifier gegen die eingebettete H2 (läuft immer). */
class UrnIdentifierH2IT : UrnIdentifierContract() {
    override fun databaseProperties(): List<String> = emptyList()
}
