package dev.catgirlclaude.melodicgemstones.audio;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public enum SoundScope {
	BLOCK("block", "Only amethyst block break sounds (block.amethyst_block.break)", Set.of(
			"minecraft:block.amethyst_block.break"
	)),
	ALL_AMETHYST("all_amethyst", "Amethyst blocks, clusters, and buds break sounds", Set.of(
			"minecraft:block.amethyst_block.break",
			"minecraft:block.amethyst_cluster.break",
			"minecraft:block.large_amethyst_bud.break",
			"minecraft:block.medium_amethyst_bud.break",
			"minecraft:block.small_amethyst_bud.break"
	));

	private final String cliName;
	private final String description;
	private final Set<String> soundIds;

	SoundScope(String cliName, String description, Set<String> soundIds) {
		this.cliName = cliName;
		this.description = description;
		this.soundIds = soundIds;
	}

	public String cliName() {
		return cliName;
	}

	public String description() {
		return description;
	}

	public boolean matches(String soundId) {
		if (soundId == null) {
			return false;
		}
		String normalized = soundId.trim().toLowerCase(Locale.ROOT);
		if (!normalized.contains(":")) {
			normalized = "minecraft:" + normalized;
		}
		return soundIds.contains(normalized);
	}

	public static Optional<SoundScope> fromName(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		return Arrays.stream(values())
				.filter(scope -> scope.cliName.equals(normalized) || scope.name().equalsIgnoreCase(normalized))
				.findFirst();
	}
}
