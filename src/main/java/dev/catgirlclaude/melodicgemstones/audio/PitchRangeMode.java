package dev.catgirlclaude.melodicgemstones.audio;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum PitchRangeMode {
	EXTENDED("extended", -24, 24, 0.25F, 4.0F, "4-octave range (0.25x to 4.0x, octave-folded)"),
	VANILLA("vanilla", -12, 12, 0.5F, 2.0F, "Vanilla 2-octave range (0.5x to 2.0x, octave-folded)");

	private final String cliName;
	private final int minSemitones;
	private final int maxSemitones;
	private final float minPitch;
	private final float maxPitch;
	private final String description;

	PitchRangeMode(
			String cliName,
			int minSemitones,
			int maxSemitones,
			float minPitch,
			float maxPitch,
			String description
	) {
		this.cliName = cliName;
		this.minSemitones = minSemitones;
		this.maxSemitones = maxSemitones;
		this.minPitch = minPitch;
		this.maxPitch = maxPitch;
		this.description = description;
	}

	public String cliName() {
		return cliName;
	}

	public int minSemitones() {
		return minSemitones;
	}

	public int maxSemitones() {
		return maxSemitones;
	}

	public float minPitch() {
		return minPitch;
	}

	public float maxPitch() {
		return maxPitch;
	}

	public String description() {
		return description;
	}

	public static Optional<PitchRangeMode> fromName(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		return Arrays.stream(values())
				.filter(mode -> mode.cliName.equals(normalized) || mode.name().equalsIgnoreCase(normalized))
				.findFirst();
	}
}
