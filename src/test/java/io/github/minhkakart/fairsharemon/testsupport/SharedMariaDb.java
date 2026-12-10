package io.github.minhkakart.fairsharemon.testsupport;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * One MariaDB container for the whole test run. A static field belongs to the class, not to a
 * Spring context, so every context that imports it gets the same container, however many
 * contexts the suite creates. Testcontainers' Ryuk container removes it when the JVM exits.
 *
 * <p>Same major version as production, so the tests run against the same SQL dialect, CHECK
 * constraints and generated columns.
 */
public interface SharedMariaDb {

	@ServiceConnection
	MariaDBContainer MARIADB = new MariaDBContainer("mariadb:11.7");

}
