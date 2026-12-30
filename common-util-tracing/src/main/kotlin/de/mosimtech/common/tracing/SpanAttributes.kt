package de.mosimtech.common.tracing

import io.opentelemetry.api.common.AttributeKey

/** Schlüssel der Span-Angaben, nach denen gefiltert und bereinigt wird. */
internal object SpanAttributes {

    /** Eingehende und ausgehende Anfragen tragen `http.url`, vom Gateway weitergeleitete `http.uri`. */
    val HTTP_URL: AttributeKey<String> = AttributeKey.stringKey("http.url")
    val HTTP_URI: AttributeKey<String> = AttributeKey.stringKey("http.uri")

    /** Pfadvorlage; bei ausgehenden Aufrufen ohne Vorlage steht hier die ganze Adresse. */
    val URI: AttributeKey<String> = AttributeKey.stringKey("uri")
    val DB_SYSTEM: AttributeKey<String> = AttributeKey.stringKey("db.system")
    val JDBC_QUERY: AttributeKey<String> = AttributeKey.stringKey("jdbc.query[0]")
    val EXCEPTION_TYPE: AttributeKey<String> = AttributeKey.stringKey("exception.type")

    val ADDRESSES: List<AttributeKey<String>> = listOf(HTTP_URL, HTTP_URI, URI)
}
