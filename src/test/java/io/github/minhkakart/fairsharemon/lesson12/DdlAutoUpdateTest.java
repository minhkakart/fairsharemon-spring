package io.github.minhkakart.fairsharemon.lesson12;

import java.util.Map;
import java.util.stream.Collectors;

import io.github.minhkakart.elsewhere.lesson12.Notes.RenamedNote;
import io.github.minhkakart.elsewhere.lesson12.Notes.ShorterNote;
import io.github.minhkakart.elsewhere.lesson12.Notes.WiderNote;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.jpa.HibernatePersistenceConfiguration;
import org.hibernate.tool.schema.Action;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

/**
 * What spring.jpa.hibernate.ddl-auto=update does (Hibernate 7.4, MariaDB 11.7) to a table that
 * already holds data. The table starts as version 1: text VARCHAR(50) NOT NULL, one row "Rent for
 * December". Each test starts Hibernate with a changed entity and the UPDATE action, then looks
 * at the real table.
 */
@SpringBootTest
@ActiveProfiles("test")
class DdlAutoUpdateTest {

	private static final String WITHOUT_STRICT_MODE = "?sessionVariables=sql_mode=NO_ENGINE_SUBSTITUTION";

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	Environment env;

	@BeforeEach
	void createVersion1() {
		jdbc.execute("DROP TABLE IF EXISTS lesson12_notes");
		jdbc.execute("CREATE TABLE lesson12_notes (id BIGINT PRIMARY KEY, text VARCHAR(50) NOT NULL)");
		jdbc.update("INSERT INTO lesson12_notes (id, text) VALUES (1, 'Rent for December')");
	}

	@AfterEach
	void dropIt() {
		jdbc.execute("DROP TABLE IF EXISTS lesson12_notes");
	}

	private EntityManagerFactory startHibernateWithUpdate(Class<?> entity, String urlSuffix) {
		return new HibernatePersistenceConfiguration("lesson12")
				.managedClass(entity)
				.jdbcUrl(env.getRequiredProperty("spring.datasource.url") + urlSuffix)
				.jdbcCredentials(env.getRequiredProperty("spring.datasource.username"),
						env.getRequiredProperty("spring.datasource.password"))
				.schemaToolingAction(Action.UPDATE)
				.createEntityManagerFactory();
	}

	private Map<String, String> columns() {
		return jdbc.queryForList("""
				SELECT COLUMN_NAME, COLUMN_TYPE FROM INFORMATION_SCHEMA.COLUMNS
				WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'lesson12_notes'""").stream()
				.collect(Collectors.toMap(row -> (String) row.get("COLUMN_NAME"), row -> (String) row.get("COLUMN_TYPE")));
	}

	private String textOfRow1() {
		return jdbc.queryForObject("SELECT text FROM lesson12_notes WHERE id = 1", String.class);
	}

	@Test
	void makingAColumnLongerAltersIt() {
		try (EntityManagerFactory emf = startHibernateWithUpdate(WiderNote.class, "")) {
			// alter table if exists lesson12_notes modify column text varchar(100) not null
			assertThat(columns()).containsEntry("text", "varchar(100)");
			assertThat(textOfRow1()).isEqualTo("Rent for December");
		}
	}

	@Test
	void makingItShorterFailsWithOnlyAWarningAndTheAppStartsAnyway() {
		// Strict mode (MariaDB's default) refuses the ALTER: "Data truncated for column 'text'".
		// Hibernate logs a WARN and carries on, so the entity says 10 and the column says 50.
		try (EntityManagerFactory emf = startHibernateWithUpdate(ShorterNote.class, "")) {
			assertThat(emf.isOpen()).isTrue();
			assertThat(columns()).containsEntry("text", "varchar(50)");
			assertThat(textOfRow1()).isEqualTo("Rent for December");
		}
	}

	@Test
	void withoutStrictModeMakingItShorterCutsTheData() {
		try (EntityManagerFactory emf = startHibernateWithUpdate(ShorterNote.class, WITHOUT_STRICT_MODE)) {
			assertThat(columns()).containsEntry("text", "varchar(10)");
			assertThat(textOfRow1()).isEqualTo("Rent for D");
		}
	}

	@Test
	void renamingAFieldAddsAColumnAndStrandsTheData() {
		try (EntityManagerFactory emf = startHibernateWithUpdate(RenamedNote.class, "")) {
			// A new column next to the old one. Nothing renamed, nothing copied, nothing dropped.
			assertThat(columns()).containsOnlyKeys("id", "text", "body");
			assertThat(textOfRow1()).isEqualTo("Rent for December");

			// Hibernate reads the new column, which is empty for every existing row.
			String body = emf.callInTransaction(em -> em.find(RenamedNote.class, 1L).body);
			assertThat(body).isEmpty();

			// And the old NOT NULL column, which the entity no longer knows, blocks every insert.
			assertThatException().isThrownBy(() -> emf.runInTransaction(
					em -> em.persist(new RenamedNote(3, "Electricity"))));
		}
	}

}
