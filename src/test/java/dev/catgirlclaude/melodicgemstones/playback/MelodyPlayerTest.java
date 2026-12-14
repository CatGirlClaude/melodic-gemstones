package dev.catgirlclaude.melodicgemstones.playback;

import dev.catgirlclaude.melodicgemstones.audio.PitchRangeMode;
import dev.catgirlclaude.melodicgemstones.audio.SoundScope;
import dev.catgirlclaude.melodicgemstones.audio.SoundVariantMode;
import dev.catgirlclaude.melodicgemstones.midi.ChordMode;
import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;
import dev.catgirlclaude.melodicgemstones.midi.MidiTrackInfo;
import dev.catgirlclaude.melodicgemstones.midi.ParsedMidi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MelodyPlayerTest {
	@TempDir
	Path tempDir;

	@Test
	void playsSequentiallyAndHandlesLoopingVsStopping() {
		ModConfig cfg = new ModConfig();
		cfg.setLoop(true);
		MelodyPlayer player = new MelodyPlayer(cfg);
		player.load(sampleMidi(), true);

		assertEquals(PlaybackState.PLAYING, player.state());
		assertEquals(3, player.totalNotes());

		PlaybackStep s1 = player.nextStep("block/amethyst/break1", 1L).orElseThrow();
		assertEquals(1, s1.noteNumberOneBased());
		assertEquals(68, s1.note().midiNote());
		assertEquals(1.0F, s1.pitch(), 1e-5F);
		assertFalse(s1.looped());

		PlaybackStep s2 = player.nextStep("block/amethyst/break1", 2L).orElseThrow();
		assertEquals(2, s2.noteNumberOneBased());
		assertEquals(70, s2.note().midiNote());

		PlaybackStep s3 = player.nextStep("block/amethyst/break1", 3L).orElseThrow();
		assertEquals(3, s3.noteNumberOneBased());
		assertTrue(s3.looped());
		assertFalse(s3.finishedSong());
		assertEquals(1, player.nextNoteNumberOneBased());
		assertEquals(PlaybackState.PLAYING, player.state());

		// Turn loop off and finish song
		player.setLoop(false);
		player.seek(3);
		PlaybackStep endStep = player.nextStep("block/amethyst/break1", 4L).orElseThrow();
		assertTrue(endStep.finishedSong());
		assertFalse(endStep.looped());
		assertEquals(PlaybackState.STOPPED, player.state());
		assertTrue(player.nextStep("block/amethyst/break1", 5L).isEmpty());
	}

	@Test
	void limitsPlaybackToOneNotePerTick() {
		ModConfig cfg = new ModConfig();
		MelodyPlayer player = new MelodyPlayer(cfg);
		player.load(sampleMidi(), true);

		// Tick 0 works cleanly on initial load
		assertFalse(player.isTickConsumed(0L));
		PlaybackStep tickZero = player.nextStep("block/amethyst/break1", 0L).orElseThrow();
		assertEquals(1, tickZero.noteNumberOneBased());
		assertTrue(player.isTickConsumed(0L));
		assertTrue(player.nextStep("block/amethyst/break1", 0L).isEmpty());
		assertEquals(2, player.nextNoteNumberOneBased());

		// Tick 100 plays note 2; duplicate call on tick 100 is rejected without advancing
		PlaybackStep tick100 = player.nextStep("block/amethyst/break1", 100L).orElseThrow();
		assertEquals(2, tick100.noteNumberOneBased());
		assertTrue(player.isTickConsumed(100L));
		assertFalse(player.isTickConsumed(101L));
		assertTrue(player.nextStep("block/amethyst/break1", 100L).isEmpty());
		assertEquals(3, player.nextNoteNumberOneBased());

		// Tick 101 succeeds with note 3
		PlaybackStep tick101 = player.nextStep("block/amethyst/break1", 101L).orElseThrow();
		assertEquals(3, tick101.noteNumberOneBased());
		assertTrue(player.isTickConsumed(101L));
		assertFalse(player.isTickConsumed(102L));

		// Restart resets the per-tick guard so tick 101 can play again immediately if restarted
		assertTrue(player.restart());
		assertFalse(player.isTickConsumed(101L));
		assertEquals(1, player.nextStep("block/amethyst/break1", 101L).orElseThrow().noteNumberOneBased());
	}

	@Test
	void supportsPauseResumeStopSkipSeekAndTrackSwitch() {
		ModConfig cfg = new ModConfig();
		MelodyPlayer player = new MelodyPlayer(cfg);
		player.load(sampleMidi(), true);

		assertTrue(player.pause());
		assertEquals(PlaybackState.PAUSED, player.state());
		assertTrue(player.nextStep("block/amethyst/break1", 1L).isEmpty());

		assertTrue(player.resume());
		assertEquals(PlaybackState.PLAYING, player.state());

		assertEquals(3, player.skip(2));
		assertEquals(2, player.skip(-1));
		assertTrue(player.seek(1));
		assertFalse(player.seek(99));

		assertTrue(player.setSelectedTrack(1));
		assertEquals(2, player.totalNotes());
		assertFalse(player.setSelectedTrack(42));

		assertTrue(player.stop());
		assertEquals(PlaybackState.STOPPED, player.state());
		assertEquals(1, player.nextNoteNumberOneBased());

		assertTrue(player.restart());
		assertEquals(PlaybackState.PLAYING, player.state());
	}

	@Test
	void configRoundTripsAndRecoversFromCorruptJson() throws Exception {
		Path cfgPath = tempDir.resolve("config.json");
		ModConfig original = new ModConfig();
		original.setLoop(false);
		original.setTranspose(-5);
		original.setChordMode(ChordMode.ARPEGGIATE);
		original.setScope(SoundScope.ALL_AMETHYST);
		original.setVariantMode(SoundVariantMode.COMPENSATED);
		original.setPitchRangeMode(PitchRangeMode.VANILLA);
		original.setActionBarHud(false);
		original.save(cfgPath);

		ModConfig loaded = ModConfig.load(cfgPath);
		assertFalse(loaded.loop());
		assertEquals(-5, loaded.transpose());
		assertEquals(ChordMode.ARPEGGIATE, loaded.chordMode());
		assertEquals(SoundScope.ALL_AMETHYST, loaded.scope());
		assertEquals(SoundVariantMode.COMPENSATED, loaded.variantMode());
		assertEquals(PitchRangeMode.VANILLA, loaded.pitchRangeMode());
		assertFalse(loaded.actionBarHud());

		Files.writeString(cfgPath, "{broken json");
		ModConfig fallback = ModConfig.load(cfgPath);
		assertTrue(fallback.loop());
		assertEquals(SoundVariantMode.BREAK1, fallback.variantMode());
	}

	private static ParsedMidi sampleMidi() {
		List<MidiNoteEvent> events = List.of(
				new MidiNoteEvent(0, 68, 100, 0, 0),
				new MidiNoteEvent(480, 70, 100, 0, 0),
				new MidiNoteEvent(960, 72, 100, 0, 0),
				new MidiNoteEvent(0, 56, 100, 1, 1),
				new MidiNoteEvent(480, 58, 100, 1, 1)
		);
		List<MidiTrackInfo> tracks = List.of(
				new MidiTrackInfo(0, "Lead", 3, 68, 72),
				new MidiTrackInfo(1, "Bass", 2, 56, 58)
		);
		return new ParsedMidi("sample.midi", 480, 20, events, tracks);
	}
}
