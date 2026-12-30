package de.mosimtech.common.tracing

import com.zaxxer.hikari.HikariDataSource
import de.mosimtech.common.core.dto.vault.CredentialDTO
import de.mosimtech.common.vault.database.VaultDatabaseCredentialRefresher
import de.mosimtech.common.vault.database.VaultDatabaseLeaseAutoConfiguration
import io.micrometer.observation.ObservationRegistry
import io.micrometer.tracing.Tracer
import net.ttddyy.observation.boot.autoconfigure.DataSourceObservationAutoConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.vault.core.VaultOperations
import org.springframework.vault.core.lease.SecretLeaseContainer
import javax.sql.DataSource

/** Die Spans legen einen Proxy um die Datenquelle; die Zugangsdaten aus Vault müssen trotzdem im Pool ankommen. */
class VaultCredentialsWithTracingTest {

    private val runner = ApplicationContextRunner()
        .withInitializer { TracingDefaultsEnvironmentPostProcessor().postProcessEnvironment(it.environment, SpringApplication()) }
        .withConfiguration(
            AutoConfigurations.of(
                DataSourceAutoConfiguration::class.java,
                DataSourceObservationAutoConfiguration::class.java,
                VaultDatabaseLeaseAutoConfiguration::class.java,
            ),
        )
        .withBean(ObservationRegistry::class.java, { ObservationRegistry.create() })
        .withBean(Tracer::class.java, { Tracer.NOOP })
        .withBean(SecretLeaseContainer::class.java, { mock<SecretLeaseContainer>() })
        .withBean(VaultOperations::class.java, { mock<VaultOperations>() })
        .withPropertyValues(
            "spring.application.name=momasoft-test-service",
            "spring.datasource.url=jdbc:h2:mem:vault-with-tracing",
            "spring.datasource.username=first",
        )

    @Test
    fun `new vault credentials reach the pool behind the proxy`() {
        runner.run { context ->
            assertThat(context).hasNotFailed()
            val dataSource = context.getBean(DataSource::class.java)
            assertThat(dataSource).describedAs("ohne Proxy prüft dieser Test nichts").isNotInstanceOf(HikariDataSource::class.java)
            dataSource.connection.close()

            context.getBean(VaultDatabaseCredentialRefresher::class.java).refreshCredentials(CredentialDTO("second", "secret"))

            assertThat(dataSource.unwrap(HikariDataSource::class.java).hikariConfigMXBean).extracting("username").isEqualTo("second")
        }
    }
}
