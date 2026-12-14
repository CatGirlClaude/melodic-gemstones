package dev.catgirlclaude.melodicgemstones.midi;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class MidiMelodyParser {
	private static final int PERCUSSION_CHANNEL = 9;
	private static final int META_TRACK_NAME = 0x03;

	private MidiMelodyParser() {
	}

	public static ParsedMidi parse(Path path) throws MidiParseException {
		return parse(path, path.getFileName() != null ? path.getFileName().toString() : path.toString());
	}

	public static ParsedMidi parse(Path path, String displayName) throws MidiParseException {
		if (!Files.isRegularFile(path)) {
			throw new MidiParseException("MIDI file not found: " + displayName);
		}
		try (InputStream raw = Files.newInputStream(path);
			 BufferedInputStream in = new BufferedInputStream(raw)) {
			Sequence sequence = MidiSystem.getSequence(in);
			return fromSequence(sequence, displayName);
		} catch (InvalidMidiDataException e) {
			throw new MidiParseException("Invalid MIDI file '" + displayName + "': " + e.getMessage(), e);
		} catch (IOException e) {
			throw new MidiParseException("Failed to read MIDI file '" + displayName + "': " + e.getMessage(), e);
		}
	}

	public static ParsedMidi fromSequence(Sequence sequence, String displayName) throws MidiParseException {
		int resolution = sequence.getResolution();
		int chordWindowTicks = (sequence.getDivisionType() == Sequence.PPQ && resolution >= 24)
				? resolution / 24
				: 0;

		List<MidiNoteEvent> allEvents = new ArrayList<>();
		List<MidiTrackInfo> trackInfos = new ArrayList<>();

		Track[] tracks = sequence.getTracks();
		for (int trackIdx = 0; trackIdx < tracks.length; trackIdx++) {
			Track track = tracks[trackIdx];
			String trackName = null;
			int noteCount = 0;
			int minNote = Integer.MAX_VALUE;
			int maxNote = Integer.MIN_VALUE;

			for (int eventIdx = 0; eventIdx < track.size(); eventIdx++) {
				MidiEvent midiEvent = track.get(eventIdx);
				MidiMessage message = midiEvent.getMessage();

				if (message instanceof MetaMessage meta && meta.getType() == META_TRACK_NAME) {
					if (trackName == null) {
						String decoded = new String(meta.getData(), StandardCharsets.UTF_8).trim();
						if (!decoded.isEmpty()) {
							trackName = decoded;
						}
					}
				} else if (message instanceof ShortMessage shortMsg) {
					if (shortMsg.getCommand() == ShortMessage.NOTE_ON) {
						int velocity = shortMsg.getData2();
						int channel = shortMsg.getChannel();
						if (velocity > 0 && channel != PERCUSSION_CHANNEL) {
							int note = shortMsg.getData1();
							allEvents.add(new MidiNoteEvent(midiEvent.getTick(), note, velocity, trackIdx, channel));
							noteCount++;
							if (note < minNote) {
								minNote = note;
							}
							if (note > maxNote) {
								maxNote = note;
							}
						}
					}
				}
			}

			if (noteCount > 0) {
				trackInfos.add(new MidiTrackInfo(trackIdx, trackName, noteCount, minNote, maxNote));
			}
		}

		if (allEvents.isEmpty()) {
			throw new MidiParseException("MIDI file '" + displayName + "' contains no melodic notes.");
		}

		return new ParsedMidi(displayName, resolution, chordWindowTicks, allEvents, trackInfos);
	}
}
