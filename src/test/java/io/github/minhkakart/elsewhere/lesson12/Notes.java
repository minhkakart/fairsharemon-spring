package io.github.minhkakart.elsewhere.lesson12;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Two versions of one entity, for DdlAutoUpdateTest. They live outside the application's package
 * so that the application's own entity scan never picks them up.
 */
public final class Notes {

	private Notes() {
	}

	/** Version 2a: the text column made longer, 50 to 100 characters. */
	@Entity(name = "WiderNote")
	@Table(name = "lesson12_notes")
	public static class WiderNote {

		@Id
		public Long id;

		@Column(name = "text", nullable = false, length = 100)
		public String text;

		protected WiderNote() {
		}

		public WiderNote(long id, String text) {
			this.id = id;
			this.text = text;
		}

	}

	/** Version 2c: the text column made shorter, 50 to 10 characters. */
	@Entity(name = "ShorterNote")
	@Table(name = "lesson12_notes")
	public static class ShorterNote {

		@Id
		public Long id;

		@Column(name = "text", nullable = false, length = 10)
		public String text;

		protected ShorterNote() {
		}

	}

	/** Version 2b: the field renamed from text to body. */
	@Entity(name = "RenamedNote")
	@Table(name = "lesson12_notes")
	public static class RenamedNote {

		@Id
		public Long id;

		@Column(name = "body", nullable = false, length = 50)
		public String body;

		protected RenamedNote() {
		}

		public RenamedNote(long id, String body) {
			this.id = id;
			this.body = body;
		}

	}

}
