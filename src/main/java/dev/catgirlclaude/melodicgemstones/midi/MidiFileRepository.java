package dev.catgirlclaude.melodicgemstones.midi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public final class MidiFileRepository {
	private static final int MAX_SEARCH_DEPTH = 3;

	private final Path baseDir;

	public MidiFileRepository(Path baseDir) {
		this.baseDir = baseDir.toAbsolutePath().normalize();
	}

	public Path baseDir() {
		return baseDir;
	}

	public void ensureDirectory() throws IOException {
		Files.createDirectories(baseDir);
	}

	public List<String> listMidiFiles() {
		if (!Files.isDirectory(baseDir)) {
			return List.of();
		}
		try (Stream<Path> walk = Files.walk(baseDir, MAX_SEARCH_DEPTH)) {
			return walk
					.filter(Files::isRegularFile)
					.filter(MidiFileRepository::hasMidiExtension)
					.map(path -> toRelativeUnixPath(baseDir.relativize(path)))
					.sorted(String.CASE_INSENSITIVE_ORDER)
					.toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	public Optional<Path> resolveMidiFile(String rawInput) {
		if (rawInput == null) {
			return Optional.empty();
		}
		String trimmed = stripSurroundingQuotes(rawInput.trim());
		if (trimmed.isEmpty()) {
			return Optional.empty();
		}

		String unixInput = trimmed.replace('\\', '/');
		Path candidateRelative;
		try {
			candidateRelative = Path.of(unixInput);
		} catch (Exception e) {
			return Optional.empty();
		}
		if (candidateRelative.isAbsolute()) {
			return Optional.empty();
		}

		Optional<Path> direct = resolveContainedRegularFile(unixInput);
		if (direct.isPresent()) {
			return direct;
		}

		if (!hasMidiExtensionName(unixInput)) {
			Optional<Path> withMidi = resolveContainedRegularFile(unixInput + ".midi");
			if (withMidi.isPresent()) {
				return withMidi;
			}
			Optional<Path> withMid = resolveContainedRegularFile(unixInput + ".mid");
			if (withMid.isPresent()) {
				return withMid;
			}
		}

		// Case-insensitive match against discovered files (supports files like "Song.MIDI" or omitted extension)
		List<String> available = listMidiFiles();
		String lower = unixInput.toLowerCase(Locale.ROOT);
		for (String entry : available) {
			String entryLower = entry.toLowerCase(Locale.ROOT);
			if (entryLower.equals(lower)
					|| (!hasMidiExtensionName(lower)
					&& (entryLower.equals(lower + ".midi") || entryLower.equals(lower + ".mid")))) {
				Optional<Path> resolved = resolveContainedRegularFile(entry);
				if (resolved.isPresent()) {
					return resolved;
				}
			}
		}

		return Optional.empty();
	}

	public String toRelativeDisplayPath(Path resolvedPath) {
		Path normalized = resolvedPath.toAbsolutePath().normalize();
		if (normalized.startsWith(baseDir)) {
			return toRelativeUnixPath(baseDir.relativize(normalized));
		}
		return normalized.getFileName() != null ? normalized.getFileName().toString() : normalized.toString();
	}

	private Optional<Path> resolveContainedRegularFile(String relativeUnixPath) {
		try {
			Path resolved = baseDir.resolve(relativeUnixPath).normalize();
			if (!resolved.startsWith(baseDir) || resolved.equals(baseDir)) {
				return Optional.empty();
			}
			if (Files.isRegularFile(resolved) && hasMidiExtension(resolved)) {
				return Optional.of(resolved);
			}
			return Optional.empty();
		} catch (Exception e) {
			return Optional.empty();
		}
	}

	public static boolean hasMidiExtension(Path path) {
		Path fileName = path.getFileName();
		return fileName != null && hasMidiExtensionName(fileName.toString());
	}

	public static boolean hasMidiExtensionName(String name) {
		String lower = name.toLowerCase(Locale.ROOT);
		return lower.endsWith(".midi") || lower.endsWith(".mid");
	}

	private static String toRelativeUnixPath(Path relativePath) {
		return relativePath.toString().replace('\\', '/');
	}

	private static String stripSurroundingQuotes(String value) {
		if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
				|| (value.startsWith("'") && value.endsWith("'")))) {
			return value.substring(1, value.length() - 1).trim();
		}
		return value;
	}
}
