package dev.catgirlclaude.melodicgemstones.midi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MidiMelodyParserTest {
	@TempDir
	Path tempDir;

	@Test
	void parsesSequenceAndSkipsNoteOffAndPercussion() throws Exception {
		Sequence seq = new Sequence(Sequence.PPQ, 480);
		Track track = seq.createTrack();
		addTrackName(track, "Lead Synth");

		addNoteOn(track, 0, 0, 60, 100);     // C4
		addNoteOn(track, 240, 0, 60, 0);     // Note-off (vel 0) - ignored
		addNoteOn(track, 240, 9, 36, 127);   // Percussion channel 9 - skipped
		addNoteOn(track, 480, 0, 64, 90);    // E4
		addNoteOn(track, 960, 0, 67, 95);    // G4

		Path midiFile = tempDir.resolve("melody.midi");
		MidiSystem.write(seq, 1, midiFile.toFile());

		ParsedMidi parsed = MidiMelodyParser.parse(midiFile);
		assertEquals("melody.midi", parsed.fileName());
		assertEquals(1, parsed.tracks().size());
		assertEquals("Lead Synth", parsed.tracks().getFirst().displayName());
		assertEquals(3, parsed.tracks().getFirst().noteCount());

		List<MidiNoteEvent> melody = parsed.extractMelody(null, ChordMode.MELODY);
		assertEquals(List.of(60, 64, 67), melody.stream().map(MidiNoteEvent::midiNote).toList());
	}

	@Test
	void handlesChordModesAndTrackFiltering() throws Exception {
		Sequence seq = new Sequence(Sequence.PPQ, 480);
		Track lead = seq.createTrack();
		addTrackName(lead, "Melody");
		// Chord within chordWindowTicks (480 / 24 = 20 ticks): ticks 0, 5, 10
		addNoteOn(lead, 0, 0, 60, 80);   // C4
		addNoteOn(lead, 5, 0, 67, 100);  // G4
		addNoteOn(lead, 10, 0, 64, 90);  // E4
		addNoteOn(lead, 480, 0, 72, 95); // C5

		Track bass = seq.createTrack();
		addTrackName(bass, "Bass");
		addNoteOn(bass, 0, 1, 48, 100);   // C3
		addNoteOn(bass, 480, 1, 55, 100); // G3

		Path midiFile = tempDir.resolve("multi.mid");
		MidiSystem.write(seq, 1, midiFile.toFile());

		ParsedMidi parsed = MidiMelodyParser.parse(midiFile);
		assertEquals(2, parsed.tracks().size());

		// Track 0 only
		List<Integer> highest = parsed.extractMelody(0, ChordMode.MELODY)
				.stream().map(MidiNoteEvent::midiNote).toList();
		assertEquals(List.of(67, 72), highest);

		List<Integer> lowest = parsed.extractMelody(0, ChordMode.LOWEST)
				.stream().map(MidiNoteEvent::midiNote).toList();
		assertEquals(List.of(60, 72), lowest);

		List<Integer> arpeggiated = parsed.extractMelody(0, ChordMode.ARPEGGIATE)
				.stream().map(MidiNoteEvent::midiNote).toList();
		assertEquals(List.of(60, 64, 67, 72), arpeggiated);

		// Track 1 only
		List<Integer> bassNotes = parsed.extractMelody(1, ChordMode.MELODY)
				.stream().map(MidiNoteEvent::midiNote).toList();
		assertEquals(List.of(48, 55), bassNotes);

		// Combined all tracks -> highest picks 67 and 72, lowest picks 48 and 55
		assertEquals(List.of(67, 72),
				parsed.extractMelody(null, ChordMode.MELODY).stream().map(MidiNoteEvent::midiNote).toList());
		assertEquals(List.of(48, 55),
				parsed.extractMelody(null, ChordMode.LOWEST).stream().map(MidiNoteEvent::midiNote).toList());
	}

	@Test
	void rejectsCorruptAndEmptyMidiFiles() throws Exception {
		Path corrupt = tempDir.resolve("bad.midi");
		Files.writeString(corrupt, "not a midi file");
		assertThrows(MidiParseException.class, () -> MidiMelodyParser.parse(corrupt));

		Sequence emptySeq = new Sequence(Sequence.PPQ, 480);
		Track track = emptySeq.createTrack();
		addNoteOn(track, 0, 9, 36, 100); // Only percussion
		Path emptyMidi = tempDir.resolve("drums_only.mid");
		MidiSystem.write(emptySeq, 1, emptyMidi.toFile());

		MidiParseException ex = assertThrows(MidiParseException.class, () -> MidiMelodyParser.parse(emptyMidi));
		assertTrue(ex.getMessage().contains("no melodic notes"));
	}

	private static void addTrackName(Track track, String name) throws Exception {
		byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
		MetaMessage meta = new MetaMessage(0x03, bytes, bytes.length);
		track.add(new MidiEvent(meta, 0));
	}

	private static void addNoteOn(Track track, long tick, int channel, int note, int velocity) throws Exception {
		ShortMessage msg = new ShortMessage(ShortMessage.NOTE_ON, channel, note, velocity);
		track.add(new MidiEvent(msg, tick));
	}
}
