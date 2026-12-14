package dev.catgirlclaude.melodicgemstones.midi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class ParsedMidi {
	private static final Comparator<MidiNoteEvent> EVENT_ORDER = Comparator
			.comparingLong(MidiNoteEvent::tick)
			.thenComparingInt(MidiNoteEvent::trackIndex)
			.thenComparingInt(MidiNoteEvent::midiNote);

	private final String fileName;
	private final int resolution;
	private final int chordWindowTicks;
	private final List<MidiNoteEvent> allEvents;
	private final List<MidiTrackInfo> tracks;

	public ParsedMidi(
			String fileName,
			int resolution,
			int chordWindowTicks,
			List<MidiNoteEvent> allEvents,
			List<MidiTrackInfo> tracks
	) {
		this.fileName = fileName;
		this.resolution = resolution;
		this.chordWindowTicks = Math.max(0, chordWindowTicks);
		this.allEvents = List.copyOf(allEvents);
		this.tracks = List.copyOf(tracks);
	}

	public String fileName() {
		return fileName;
	}

	public int resolution() {
		return resolution;
	}

	public int chordWindowTicks() {
		return chordWindowTicks;
	}

	public List<MidiNoteEvent> allEvents() {
		return allEvents;
	}

	public List<MidiTrackInfo> tracks() {
		return tracks;
	}

	public Optional<MidiTrackInfo> findTrack(int trackIndex) {
		return tracks.stream().filter(track -> track.trackIndex() == trackIndex).findFirst();
	}

	public List<MidiNoteEvent> extractMelody(Integer trackFilter, ChordMode mode) {
		List<MidiNoteEvent> filtered = new ArrayList<>();
		for (MidiNoteEvent event : allEvents) {
			if (trackFilter == null || event.trackIndex() == trackFilter) {
				filtered.add(event);
			}
		}
		if (filtered.isEmpty()) {
			return List.of();
		}

		filtered.sort(EVENT_ORDER);

		List<MidiNoteEvent> result = new ArrayList<>();
		int index = 0;
		while (index < filtered.size()) {
			long groupStartTick = filtered.get(index).tick();
			int end = index + 1;
			while (end < filtered.size() && (filtered.get(end).tick() - groupStartTick) <= chordWindowTicks) {
				end++;
			}

			List<MidiNoteEvent> group = filtered.subList(index, end);
			switch (mode) {
				case MELODY -> result.add(pickHighest(group));
				case LOWEST -> result.add(pickLowest(group));
				case ARPEGGIATE -> {
					List<MidiNoteEvent> sorted = new ArrayList<>(group);
					sorted.sort(Comparator.comparingInt(MidiNoteEvent::midiNote)
							.thenComparingInt(MidiNoteEvent::trackIndex));
					result.addAll(sorted);
				}
			}

			index = end;
		}
		return List.copyOf(result);
	}

	private static MidiNoteEvent pickHighest(List<MidiNoteEvent> group) {
		MidiNoteEvent best = group.getFirst();
		for (int i = 1; i < group.size(); i++) {
			MidiNoteEvent candidate = group.get(i);
			if (candidate.midiNote() > best.midiNote()
					|| (candidate.midiNote() == best.midiNote() && candidate.velocity() > best.velocity())
					|| (candidate.midiNote() == best.midiNote() && candidate.velocity() == best.velocity()
					&& candidate.trackIndex() < best.trackIndex())) {
				best = candidate;
			}
		}
		return best;
	}

	private static MidiNoteEvent pickLowest(List<MidiNoteEvent> group) {
		MidiNoteEvent best = group.getFirst();
		for (int i = 1; i < group.size(); i++) {
			MidiNoteEvent candidate = group.get(i);
			if (candidate.midiNote() < best.midiNote()
					|| (candidate.midiNote() == best.midiNote() && candidate.velocity() > best.velocity())
					|| (candidate.midiNote() == best.midiNote() && candidate.velocity() == best.velocity()
					&& candidate.trackIndex() < best.trackIndex())) {
				best = candidate;
			}
		}
		return best;
	}
}
