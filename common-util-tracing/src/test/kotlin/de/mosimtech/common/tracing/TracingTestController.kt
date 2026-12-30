package de.mosimtech.common.tracing

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import javax.sql.DataSource

@RestController
class TracingTestController(private val dataSource: DataSource) {

    @GetMapping("/items")
    fun items(): String {
        dataSource.connection.use { connection -> connection.createStatement().use { it.executeQuery("select 1").close() } }
        return "ok"
    }
}
