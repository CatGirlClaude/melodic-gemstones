package dev.catgirlclaude.melodicgemstones.playback;

import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;

public record PlaybackStep(
		MidiNoteEvent note,
		int noteNumberOneBased,
		int totalNotes,
		float pitch,
		boolean looped,
		boolean finishedSong
) {
}
