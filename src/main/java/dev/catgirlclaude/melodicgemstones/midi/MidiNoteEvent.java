package dev.catgirlclaude.melodicgemstones.midi;

public record MidiNoteEvent(long tick, int midiNote, int velocity, int trackIndex, int channel) {
	private static final String[] NOTE_NAMES = {
			"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
	};

	public static String formatNoteName(int midiNote) {
		int clamped = Math.clamp(midiNote, 0, 127);
		int octave = (clamped / 12) - 1;
		return NOTE_NAMES[clamped % 12] + octave;
	}

	public String noteName() {
		return formatNoteName(midiNote);
	}
}
