package io.github.minhkakart.fairsharemon.lesson12;

import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/** What Flyway did at startup, and what it does when an applied script is edited. */
@SpringBootTest
@ActiveProfiles("test")
class MigrationsTest {

	@Autowired
	Flyway flyway;

	@Autowired
	DataSource dataSource;

	@Autowired
	JdbcTemplate jdbc;

	@AfterEach
	void dropTheScratchTables() {
		jdbc.execute("DROP TABLE IF EXISTS lesson12_scratch");
		jdbc.execute("DROP TABLE IF EXISTS lesson12_history");
	}

	@Test
	void everyMigrationRanAtStartupAndNothingIsPending() {
		assertThat(flyway.info().pending()).isEmpty();
		assertThat(flyway.info().applied())
				.extracting(info -> info.getVersion() == null ? "R " + info.getDescription() : info.getVersion().getVersion())
				.containsSubsequence("1", "2", "3", "R demo user");
		assertThat(flyway.info().applied()).allMatch(info -> info.getState().isApplied());
	}

	@Test
	void hibernateStartedAfterFlywaySoValidateFoundEveryTable() {
		// If Hibernate had started first, ddl-auto=validate would have stopped the context.
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM members", Integer.class)).isPositive();
	}

	@Test
	void editingAScriptThatAlreadyRanFailsValidation(@TempDir Path dir) throws Exception {
		// A separate history table and folder, so this test can't disturb the real migrations.
		Path script = dir.resolve("V1__scratch.sql");
		Files.writeString(script, "CREATE TABLE lesson12_scratch (id INT PRIMARY KEY);");
		Flyway scratch = Flyway.configure()
				.dataSource(dataSource)
				.locations("filesystem:" + dir)
				.table("lesson12_history")
				.baselineOnMigrate(true)
				.baselineVersion("0")
				.load();
		scratch.migrate();

		Files.writeString(script, "CREATE TABLE lesson12_scratch (id BIGINT PRIMARY KEY);");

		assertThatExceptionOfType(FlywayValidateException.class)
				.isThrownBy(scratch::validate)
				.withMessageContaining("checksum mismatch");
		MigrationInfo applied = scratch.info().applied()[scratch.info().applied().length - 1];
		assertThat(applied.getDescription()).isEqualTo("scratch");
	}

}
