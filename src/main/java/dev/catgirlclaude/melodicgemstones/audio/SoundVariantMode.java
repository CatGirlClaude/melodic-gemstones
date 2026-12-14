package dev.catgirlclaude.melodicgemstones.audio;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum SoundVariantMode {
	BREAK1("break1", "break1", 68, "Lock to break1 (G#6, cleanest tone)"),
	BREAK2("break2", "break2", 64, "Lock to break2 (E6)"),
	BREAK3("break3", "break3", 61, "Lock to break3 (C#6)"),
	BREAK4("break4", "break4", 71, "Lock to break4 (B6)"),
	COMPENSATED("compensated", null, 68, "Keep random break1-4 with per-sample pitch compensation"),
	VANILLA("vanilla", null, 68, "Keep random break1-4 without sample compensation");

	private final String cliName;
	private final String lockedSuffix;
	private final int baseMidi;
	private final String description;

	SoundVariantMode(String cliName, String lockedSuffix, int baseMidi, String description) {
		this.cliName = cliName;
		this.lockedSuffix = lockedSuffix;
		this.baseMidi = baseMidi;
		this.description = description;
	}

	public String cliName() {
		return cliName;
	}

	public String lockedSuffix() {
		return lockedSuffix;
	}

	public boolean isLocked() {
		return lockedSuffix != null;
	}

	public int baseMidi() {
		return baseMidi;
	}

	public String description() {
		return description;
	}

	public static Optional<SoundVariantMode> fromName(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		return Arrays.stream(values())
				.filter(mode -> mode.cliName.equals(normalized) || mode.name().equalsIgnoreCase(normalized))
				.findFirst();
	}
}
