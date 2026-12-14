package dev.catgirlclaude.melodicgemstones.playback;

import dev.catgirlclaude.melodicgemstones.audio.PitchMapper;
import dev.catgirlclaude.melodicgemstones.audio.PitchRangeMode;
import dev.catgirlclaude.melodicgemstones.audio.SoundScope;
import dev.catgirlclaude.melodicgemstones.audio.SoundVariantMode;
import dev.catgirlclaude.melodicgemstones.midi.ChordMode;
import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;
import dev.catgirlclaude.melodicgemstones.midi.ParsedMidi;

import java.util.List;
import java.util.Optional;

public final class MelodyPlayer {
	private final ModConfig config;

	private ParsedMidi loadedMidi;
	private List<MidiNoteEvent> melody = List.of();
	private Integer selectedTrack;
	private int currentIndex = 0;
	private PlaybackState state = PlaybackState.STOPPED;
	private long lastPlayedTick = Long.MIN_VALUE;

	public MelodyPlayer(ModConfig config) {
		this.config = config;
	}

	public synchronized void load(ParsedMidi midi, boolean startImmediately) {
		this.loadedMidi = midi;
		this.selectedTrack = null;
		this.melody = midi.extractMelody(null, config.chordMode());
		this.currentIndex = 0;
		this.lastPlayedTick = Long.MIN_VALUE;
		this.state = (startImmediately && !melody.isEmpty()) ? PlaybackState.PLAYING : PlaybackState.STOPPED;
	}

	public synchronized boolean isTickConsumed(long tick) {
		return isActive() && lastPlayedTick == tick;
	}

	public synchronized Optional<PlaybackStep> nextStep(String resolvedSoundPath, long tick) {
		if (state != PlaybackState.PLAYING || melody.isEmpty() || lastPlayedTick == tick) {
			return Optional.empty();
		}
		if (currentIndex < 0 || currentIndex >= melody.size()) {
			currentIndex = 0;
		}

		MidiNoteEvent note = melody.get(currentIndex);
		int noteNumber = currentIndex + 1;
		int total = melody.size();
		float pitch = PitchMapper.computePitch(
				note.midiNote(),
				config.transpose(),
				resolvedSoundPath,
				config.variantMode(),
				config.pitchRangeMode()
		);

		this.lastPlayedTick = tick;

		boolean looped = false;
		boolean finishedSong = false;
		if (currentIndex + 1 < total) {
			currentIndex++;
		} else if (config.loop()) {
			currentIndex = 0;
			looped = true;
		} else {
			currentIndex = 0;
			state = PlaybackState.STOPPED;
			finishedSong = true;
		}

		return Optional.of(new PlaybackStep(note, noteNumber, total, pitch, looped, finishedSong));
	}

	public synchronized Optional<MidiNoteEvent> peekNextNote() {
		if (melody.isEmpty() || currentIndex < 0 || currentIndex >= melody.size()) {
			return Optional.empty();
		}
		return Optional.of(melody.get(currentIndex));
	}

	public synchronized float previewPitchForNextNote() {
		return peekNextNote()
				.map(note -> PitchMapper.computePitch(
						note.midiNote(),
						config.transpose(),
						null,
						config.variantMode(),
						config.pitchRangeMode()
				))
				.orElse(1.0F);
	}

	public synchronized boolean startOrResume() {
		if (loadedMidi == null || melody.isEmpty()) {
			return false;
		}
		if (currentIndex < 0 || currentIndex >= melody.size()) {
			currentIndex = 0;
		}
		state = PlaybackState.PLAYING;
		return true;
	}

	public synchronized boolean stop() {
		boolean wasLoaded = loadedMidi != null;
		state = PlaybackState.STOPPED;
		currentIndex = 0;
		lastPlayedTick = Long.MIN_VALUE;
		return wasLoaded;
	}

	public synchronized boolean pause() {
		if (state != PlaybackState.PLAYING) {
			return false;
		}
		state = PlaybackState.PAUSED;
		return true;
	}

	public synchronized boolean resume() {
		if (loadedMidi == null || melody.isEmpty() || state == PlaybackState.PLAYING) {
			return false;
		}
		state = PlaybackState.PLAYING;
		return true;
	}

	public synchronized boolean restart() {
		if (loadedMidi == null || melody.isEmpty()) {
			return false;
		}
		currentIndex = 0;
		lastPlayedTick = Long.MIN_VALUE;
		state = PlaybackState.PLAYING;
		return true;
	}

	public synchronized int skip(int delta) {
		if (melody.isEmpty()) {
			return -1;
		}
		int target = currentIndex + delta;
		if (config.loop()) {
			currentIndex = Math.floorMod(target, melody.size());
		} else {
			currentIndex = Math.clamp(target, 0, melody.size() - 1);
		}
		return currentIndex + 1;
	}

	public synchronized boolean seek(int oneBasedIndex) {
		if (melody.isEmpty() || oneBasedIndex < 1 || oneBasedIndex > melody.size()) {
			return false;
		}
		currentIndex = oneBasedIndex - 1;
		return true;
	}

	public synchronized boolean setSelectedTrack(Integer trackIndex) {
		if (loadedMidi == null) {
			if (trackIndex == null) {
				this.selectedTrack = null;
				return true;
			}
			return false;
		}
		if (trackIndex != null && loadedMidi.findTrack(trackIndex).isEmpty()) {
			return false;
		}
		List<MidiNoteEvent> extracted = loadedMidi.extractMelody(trackIndex, config.chordMode());
		if (extracted.isEmpty()) {
			return false;
		}
		this.selectedTrack = trackIndex;
		this.melody = extracted;
		this.currentIndex = 0;
		return true;
	}

	public synchronized void setChordMode(ChordMode mode) {
		config.setChordMode(mode);
		if (loadedMidi != null) {
			List<MidiNoteEvent> extracted = loadedMidi.extractMelody(selectedTrack, config.chordMode());
			this.melody = extracted;
			if (melody.isEmpty()) {
				this.currentIndex = 0;
			} else {
				this.currentIndex = Math.clamp(currentIndex, 0, melody.size() - 1);
			}
		}
	}

	public synchronized void setTranspose(int semitones) {
		config.setTranspose(semitones);
	}

	public synchronized int autoTranspose() {
		int shift = PitchMapper.computeAutoTranspose(melody, config.variantMode().baseMidi());
		config.setTranspose(shift);
		return shift;
	}

	public synchronized void setLoop(boolean loop) {
		config.setLoop(loop);
	}

	public synchronized void setScope(SoundScope scope) {
		config.setScope(scope);
	}

	public synchronized void setVariantMode(SoundVariantMode mode) {
		config.setVariantMode(mode);
	}

	public synchronized void setPitchRangeMode(PitchRangeMode mode) {
		config.setPitchRangeMode(mode);
	}

	public synchronized void setActionBarHud(boolean enabled) {
		config.setActionBarHud(enabled);
	}

	public synchronized boolean isActive() {
		return state == PlaybackState.PLAYING && !melody.isEmpty();
	}

	public synchronized PlaybackState state() {
		return state;
	}

	public synchronized ParsedMidi loadedMidi() {
		return loadedMidi;
	}

	public synchronized Integer selectedTrack() {
		return selectedTrack;
	}

	public synchronized int currentIndexZeroBased() {
		return currentIndex;
	}

	public synchronized int nextNoteNumberOneBased() {
		return melody.isEmpty() ? 0 : currentIndex + 1;
	}

	public synchronized int totalNotes() {
		return melody.size();
	}

	public synchronized ModConfig config() {
		return config;
	}
}
