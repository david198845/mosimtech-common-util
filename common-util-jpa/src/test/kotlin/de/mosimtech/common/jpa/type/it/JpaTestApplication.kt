package de.mosimtech.common.jpa.type.it

import de.mosimtech.common.core.aware.SpringSecurityAuditorAware
import de.mosimtech.common.core.aware.SpringSecurityTimeProviderAware
import de.mosimtech.common.jpa.annotaions.EnableUrnRepositories
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.data.jpa.repository.config.EnableJpaAuditing

/**
 * Minimaler Spring-Boot-Kontext wie in den Services: URN-Repositories + JPA-Auditing auf H2.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableUrnRepositories
@EnableJpaAuditing(
    dateTimeProviderRef = "SpringSecurityTimeProviderAware",
    auditorAwareRef = "SpringSecurityAuditorAware"
)
open class JpaTestApplication {

    @Bean(name = ["SpringSecurityTimeProviderAware"])
    open fun springSecurityTimeProviderAware() = SpringSecurityTimeProviderAware()

    @Bean(name = ["SpringSecurityAuditorAware"])
    open fun springSecurityAuditorAware() = SpringSecurityAuditorAware()
}
