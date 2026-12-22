package de.mosimtech.common.core.builder

import de.mosimtech.common.core.annotations.UrnNamespace
import de.mosimtech.common.core.namespace.DefaultNamespace
import de.mosimtech.common.core.namespace.Namespace
import de.mosimtech.common.core.urn.Urn
import de.mosimtech.common.core.uuid.Uuids
import java.util.UUID


/**
 * A builder class for constructing URNs (Uniform Resource Names) with specified namespaces and name identifiers.
 *
 * The `UrnBuilder` class extends `UrnGenerator` and provides a fluent interface for setting up and generating URNs.
 */
open class UrnBuilder : UrnGenerator() {

    protected var namespace: String = DefaultNamespace.Undefined.identifier
    protected var snid: Set<String> = emptySet()
    protected var nss: String = ""


    /**
     * Sets the namespace for the URN (Uniform Resource Name) being built.
     *
     * @param namespace The `Namespace` object representing the namespace to be used for the URN.
     * @return The `UrnBuilder` instance to allow method chaining.
     */
    open fun withNamespace(namespace: Namespace): UrnBuilder {
        this.namespace = namespace.identifier
        return this
    }

    /**
     * Sets the namespace for the URN (Uniform Resource Name) being built.
     *
     * @param namespace The string representing the namespace to be used for the URN.
     * @return The `UrnBuilder` instance to allow method chaining.
     */
    open fun withNamespace(namespace: String): UrnBuilder {
        this.namespace = namespace
        return this
    }

    /**
     * Sets the namespace identifiers (NIDs) for the URN (Uniform Resource Name) being built.
     *
     * @param snid Variable number of subnamespace identifiers to be used for the URN.
     * @return The `UrnBuilder` instance to allow method chaining.
     */
    open fun withSubNamespaceIdentifier(vararg snid: String): UrnBuilder {
        this.snid = snid.toSet()
        return this
    }

    open fun withNamespaceSpecificString(namespaceSpecificString: String): UrnBuilder {
        this.nss = namespaceSpecificString
        return this
    }

    /**
     * Constructs a new `Urn` instance using the provided namespace string and namespace identifiers (NIDs).
     *
     * @return A new `Urn` instance that represents the constructed Uniform Resource Name.
     */
    open fun build(): Urn {
        return generateUrn(namespace, nss, *snid.toTypedArray())
    }

    companion object {
        /**
         * Generates a URN (Uniform Resource Name) using the provided namespace and name identifiers.
         *
         * This method combines the namespace and the variable number of name identifiers
         * to create a standardized URN.
         *
         * @param namespace The Namespace within which the URN is being generated.
         * @param nameIdentifiers A variable number of strings that serve as the unique name identifiers for the URN.
         * @return The generated URN based on the provided namespace and name identifiers.
         */
        @JvmStatic
        fun generateID(
            namespace: Namespace,
            namespaceSpecificString: String = "",
            vararg nameIdentifiers: String
        ): Urn {
            return generateUrnBasedOnIdentifiers(namespace.identifier, namespaceSpecificString, *nameIdentifiers)
        }

        @JvmStatic
        fun generateID(namespace: String, namespaceSpecificString: String = "", vararg nameIdentifiers: String): Urn {
            return generateUrnBasedOnIdentifiers(namespace, namespaceSpecificString, *nameIdentifiers)
        }

        /**
         * Erzeugt eine deterministische URN, deren NSS eine UUID v5 ist ([Uuids.v5]).
         *
         * Gleiche Eingaben ergeben überall dieselbe URN (Backend, App). Für zufällige IDs
         * (Standard) stattdessen [generateID] verwenden bzw. die ID beim Persistieren automatisch
         * erzeugen lassen.
         *
         * @param namespace URN-Namespace, z. B. `momasoft.inventory`.
         * @param uuidNamespace Namespace-UUID für v5 (fachlich festgelegt, z. B. [Uuids.NAMESPACE_URL]).
         * @param name Name, aus dem die UUID abgeleitet wird (UTF-8).
         * @param nameIdentifiers Sub-Namespaces der URN, z. B. `product`.
         */
        @JvmStatic
        fun generateNameBasedID(
            namespace: String,
            uuidNamespace: UUID,
            name: String,
            vararg nameIdentifiers: String
        ): Urn = generateUrnBasedOnIdentifiers(namespace, Uuids.v5(uuidNamespace, name).toString(), *nameIdentifiers)

        /**
         * Wie [generateNameBasedID], Namespace und Sub-Namespaces kommen aus der `@UrnNamespace`-Annotation
         * von [type] – also dieselbe URN-Form, die der Entity-Listener beim Anlegen erzeugen würde.
         *
         * Wird die so erzeugte URN vor dem Persistieren als `id` gesetzt, bleibt sie erhalten.
         *
         * @throws IllegalStateException wenn [type] nicht mit `@UrnNamespace` annotiert ist.
         */
        @JvmStatic
        fun generateNameBasedID(type: Class<*>, uuidNamespace: UUID, name: String): Urn {
            val annotation = type.getAnnotation(UrnNamespace::class.java)
                ?: throw IllegalStateException("${type.simpleName} must be annotated with @UrnNamespace")
            return generateNameBasedID(annotation.value, uuidNamespace, name, *annotation.subNamespaces)
        }

        /**
         * Generates a URN (Uniform Resource Name) using the provided namespace and a variable number of name identifiers.
         *
         * This function combines the given namespace and name identifiers to create a standardized URN.
         *
         * @param namespace The Namespace within which the URN is being generated.
         * @param subNamespaceIdentifier A variable number of strings that serve as the unique name identifiers for the URN.
         * @return The generated URN based on the provided namespace and name identifiers.
         */
        protected fun generateUrnBasedOnIdentifiers(
            namespace: String,
            nameSpecificString: String = "",
            vararg subNamespaceIdentifier: String
        ): Urn {
            val urnGenerator = UrnBuilder()
            return if (subNamespaceIdentifier.isNotEmpty())
                urnGenerator.generateUrn(namespace, nameSpecificString, *subNamespaceIdentifier)
            else
                urnGenerator.generateUrn(namespace, nameSpecificString)
        }
    }


}
