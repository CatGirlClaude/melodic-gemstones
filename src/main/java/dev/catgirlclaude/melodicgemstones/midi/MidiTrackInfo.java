package dev.catgirlclaude.melodicgemstones.midi;

public record MidiTrackInfo(int trackIndex, String name, int noteCount, int minNote, int maxNote) {
	public String displayName() {
		return name == null || name.isBlank() ? "Track " + trackIndex : name;
	}
}
