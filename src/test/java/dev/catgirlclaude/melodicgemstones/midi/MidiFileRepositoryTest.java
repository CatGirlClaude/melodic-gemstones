package dev.catgirlclaude.melodicgemstones.midi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MidiFileRepositoryTest {
	@TempDir
	Path tempDir;

	@Test
	void listsOnlyMidiFilesIncludingSubdirectories() throws Exception {
		Path repoDir = tempDir.resolve(".melodicgemstones");
		MidiFileRepository repo = new MidiFileRepository(repoDir);
		repo.ensureDirectory();

		Files.writeString(repoDir.resolve("alpha.midi"), "dummy");
		Files.writeString(repoDir.resolve("Beta.MID"), "dummy");
		Files.writeString(repoDir.resolve("config.json"), "{}");
		Files.writeString(repoDir.resolve("notes.txt"), "text");

		Path subDir = Files.createDirectories(repoDir.resolve("ost"));
		Files.writeString(subDir.resolve("infinite_amethyst.midi"), "dummy");

		List<String> files = repo.listMidiFiles();
		assertEquals(List.of("alpha.midi", "Beta.MID", "ost/infinite_amethyst.midi"), files);
	}

	@Test
	void resolvesExactExtensionOmittedCaseInsensitiveAndBlocksTraversal() throws Exception {
		Path repoDir = tempDir.resolve(".melodicgemstones");
		MidiFileRepository repo = new MidiFileRepository(repoDir);
		repo.ensureDirectory();

		Path song = repoDir.resolve("My Song.midi");
		Files.writeString(song, "dummy");
		Path outside = tempDir.resolve("secret.midi");
		Files.writeString(outside, "dummy");

		assertEquals(song, repo.resolveMidiFile("My Song.midi").orElseThrow());
		assertEquals(song, repo.resolveMidiFile("My Song").orElseThrow());
		assertEquals(song, repo.resolveMidiFile("my song.MIDI").orElseThrow());
		assertEquals(song, repo.resolveMidiFile("\"My Song.midi\"").orElseThrow());

		assertTrue(repo.resolveMidiFile("../secret.midi").isEmpty());
		assertTrue(repo.resolveMidiFile(outside.toAbsolutePath().toString()).isEmpty());
		assertTrue(repo.resolveMidiFile("missing.midi").isEmpty());
		assertTrue(repo.resolveMidiFile("   ").isEmpty());
	}
}
