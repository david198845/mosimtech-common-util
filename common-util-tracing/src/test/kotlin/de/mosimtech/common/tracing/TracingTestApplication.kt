package de.mosimtech.common.tracing

import com.zaxxer.hikari.HikariDataSource
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import

/** Ein Dienst, der nur die Bibliothek einbindet. */
@Configuration
@EnableAutoConfiguration(
    excludeName = [
        "org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration",
        "org.springframework.boot.rabbitmq.autoconfigure.health.RabbitHealthContributorAutoConfiguration",
    ],
)
@Import(TracingTestController::class)
open class TracingTestApplication {

    @Bean
    open fun collectingSpanExporter() = CollectingSpanExporter()

    @Bean
    open fun dataSource() = HikariDataSource().apply {
        jdbcUrl = "jdbc:h2:mem:tracing"
        connectionTestQuery = "select 2"
    }
}
