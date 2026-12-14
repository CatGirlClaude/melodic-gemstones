package dev.catgirlclaude.melodicgemstones.midi;

import java.util.Arrays;
import java.util.Optional;

public enum ChordMode {
	MELODY("melody", "Highest note per simultaneous chord"),
	ARPEGGIATE("arpeggiate", "All notes in each chord ascending"),
	LOWEST("lowest", "Lowest note per simultaneous chord");

	private final String cliName;
	private final String description;

	ChordMode(String cliName, String description) {
		this.cliName = cliName;
		this.description = description;
	}

	public String cliName() {
		return cliName;
	}

	public String description() {
		return description;
	}

	public static Optional<ChordMode> fromName(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase();
		return Arrays.stream(values())
				.filter(mode -> mode.cliName.equals(normalized) || mode.name().equalsIgnoreCase(normalized))
				.findFirst();
	}
}
