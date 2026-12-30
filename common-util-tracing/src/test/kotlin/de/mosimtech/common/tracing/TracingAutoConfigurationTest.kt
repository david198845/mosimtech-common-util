package de.mosimtech.common.tracing

import io.micrometer.observation.Observation
import io.micrometer.observation.ObservationRegistry
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.data.SpanData
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import java.lang.reflect.Proxy
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.TimeUnit
import javax.sql.DataSource

/**
 * Mit den Einstellungen aus Consul. Jaeger zeigt auf eine geschlossene Adresse: Anfragen gelingen also auch ohne ihn.
 * Was gesendet würde, sammelt ein zweiter Exporter.
 */
@SpringBootTest(
    classes = [TracingTestApplication::class],
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.test.tracing.export=true",
        "management.tracing.sampling.probability=1.0",
        "management.opentelemetry.tracing.export.otlp.endpoint=http://127.0.0.1:1/v1/traces",
    ],
)
class TracingAutoConfigurationTest {

    @LocalServerPort private var port = 0
    @Autowired private lateinit var tracerProvider: SdkTracerProvider
    @Autowired private lateinit var observations: ObservationRegistry
    @Autowired private lateinit var dataSource: DataSource
    @Autowired private lateinit var exporter: CollectingSpanExporter

    @BeforeEach
    fun reset() {
        flush()
        exporter.spans.clear()
    }

    @Test
    fun `a request and its queries form one trace without parameters`() {
        assertThat(get("/items?note=$SECRET")).isEqualTo(200)

        val spans = flush()
        val request = spans.single { !it.parentSpanContext.isValid }
        assertThat(spans.map { it.attributes.toString() }).anyMatch { it.contains("select 1") }
        assertThat(spans.map { it.traceId }.toSet()).containsExactly(request.traceId)
        assertNoSecret(spans)
    }

    @Test
    fun `an error keeps its type but not its message`() {
        val observation = Observation.start("failing", observations)
        observation.error(IllegalStateException(SECRET))
        observation.stop()

        val spans = flush()
        assertThat(spans.single().events.toString()).contains("java.lang.IllegalStateException")
        assertNoSecret(spans)
    }

    @Test
    fun `an outgoing address loses parameters and the bot token`() {
        listOf("http.url", "uri").forEach { key ->
            Observation.createNotStarted("call", observations)
                .highCardinalityKeyValue(key, "https://api.test/bot123:$SECRET/sendMessage?text=$SECRET").observe {}
        }

        val spans = flush()
        assertThat(spans.map { it.attributes.toString() }).hasSize(2).allMatch { it.contains("https://api.test/bot***/sendMessage") }
        assertNoSecret(spans)
    }

    @Test
    fun `a health check and its queries are not recorded`() {
        assertThat(get("/actuator/health")).isEqualTo(200)

        assertThat(flush().map { it.name }).isEmpty()
    }

    @Test
    fun `queries and redis commands are only recorded as part of a request`() {
        dataSource.connection.use { connection -> connection.createStatement().use { it.executeQuery("select 1").close() } }
        redisCommand("info")
        val request = Observation.start("request", observations)
        request.openScope().use { redisCommand("get") }
        request.stop()

        assertThat(flush().map { it.name }).containsExactlyInAnyOrder("get", "request")
    }

    /** Je gelesener Zeile ein Eintrag im Speicher legt bei großen Abfragen den Dienst lahm. */
    @Test
    fun `without any setting only the query is recorded and not every row`() {
        val request = Observation.start("request", observations)
        request.openScope().use {
            dataSource.connection.use { connection ->
                connection.createStatement().use { statement ->
                    val rows = statement.executeQuery("select x from system_range(1, 1000)")
                    assertThat(Proxy.isProxyClass(rows.javaClass)).describedAs("jede Zeile liefe durch den Proxy").isFalse()
                    while (rows.next()) rows.getString(1)
                    rows.close()
                }
            }
        }
        request.stop()

        assertThat(flush().map { it.name }).containsExactlyInAnyOrder("query", "request")
    }

    private fun redisCommand(name: String) =
        Observation.createNotStarted(name, observations).lowCardinalityKeyValue("db.system", "redis").observe {}

    /** Ohne Trace-Kopfzeile, wie eine Anfrage von außen. */
    private fun get(path: String): Int = HttpClient.newHttpClient().use {
        it.send(HttpRequest.newBuilder(URI("http://localhost:$port$path")).build(), HttpResponse.BodyHandlers.ofString()).statusCode()
    }

    /** Der Server schließt den Span der Anfrage erst kurz nach der Antwort ab. */
    private fun flush(): List<SpanData> {
        Thread.sleep(200)
        tracerProvider.forceFlush().join(10, TimeUnit.SECONDS)
        return exporter.spans.toList()
    }

    private fun assertNoSecret(spans: List<SpanData>) {
        assertThat(spans).isNotEmpty()
        assertThat(spans.map { "${it.name} ${it.attributes} ${it.status} ${it.events.map { e -> e.attributes }}" })
            .noneMatch { it.contains(SECRET) }
    }

    private companion object {
        const val SECRET = "Geheimbuchung"
    }
}
