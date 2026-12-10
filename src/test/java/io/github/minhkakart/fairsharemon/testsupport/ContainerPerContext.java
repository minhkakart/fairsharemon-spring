package io.github.minhkakart.fairsharemon.testsupport;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * The first try, kept for lesson 13: the container as a @Bean. Every distinct Spring test context
 * calls this method again, so every context starts a MariaDB container of its own.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ContainerPerContext {

	@Bean
	@ServiceConnection
	MariaDBContainer mariadb() {
		return new MariaDBContainer("mariadb:11.7");
	}

}
