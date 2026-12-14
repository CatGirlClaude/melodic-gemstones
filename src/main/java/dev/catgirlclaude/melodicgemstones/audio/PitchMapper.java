package dev.catgirlclaude.melodicgemstones.audio;

import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;

import java.util.List;
import java.util.Locale;

public final class PitchMapper {
	public static final int DEFAULT_REFERENCE_MIDI = 68; // G#4 (2 octaves below break1's G#6 concert ring)
	public static final int MIN_TRANSPOSE = -36;
	public static final int MAX_TRANSPOSE = 36;

	private PitchMapper() {
	}

	public static int baseMidiForResolvedSound(String soundPath, SoundVariantMode variantMode) {
		if (variantMode.isLocked() || variantMode == SoundVariantMode.VANILLA) {
			return variantMode.baseMidi();
		}
		if (soundPath == null) {
			return DEFAULT_REFERENCE_MIDI;
		}
		String normalized = soundPath.toLowerCase(Locale.ROOT);
		if (normalized.endsWith("/break1") || normalized.endsWith("break1")) {
			return SoundVariantMode.BREAK1.baseMidi();
		}
		if (normalized.endsWith("/break2") || normalized.endsWith("break2")) {
			return SoundVariantMode.BREAK2.baseMidi();
		}
		if (normalized.endsWith("/break3") || normalized.endsWith("break3")) {
			return SoundVariantMode.BREAK3.baseMidi();
		}
		if (normalized.endsWith("/break4") || normalized.endsWith("break4")) {
			return SoundVariantMode.BREAK4.baseMidi();
		}
		return DEFAULT_REFERENCE_MIDI;
	}

	public static float computePitch(
			int midiNote,
			int transpose,
			String resolvedSoundPath,
			SoundVariantMode variantMode,
			PitchRangeMode rangeMode
	) {
		int baseMidi = baseMidiForResolvedSound(resolvedSoundPath, variantMode);
		int semitones = (midiNote + transpose) - baseMidi;

		while (semitones < rangeMode.minSemitones()) {
			semitones += 12;
		}
		while (semitones > rangeMode.maxSemitones()) {
			semitones -= 12;
		}

		float pitch = (float) Math.pow(2.0, semitones / 12.0);
		return Math.clamp(pitch, rangeMode.minPitch(), rangeMode.maxPitch());
	}

	public static int computeAutoTranspose(List<MidiNoteEvent> melody, int referenceMidi) {
		if (melody == null || melody.isEmpty()) {
			return 0;
		}
		int minNote = Integer.MAX_VALUE;
		int maxNote = Integer.MIN_VALUE;
		for (MidiNoteEvent event : melody) {
			if (event.midiNote() < minNote) {
				minNote = event.midiNote();
			}
			if (event.midiNote() > maxNote) {
				maxNote = event.midiNote();
			}
		}
		double midpoint = (minNote + maxNote) / 2.0;
		int shift = (int) Math.round(referenceMidi - midpoint);
		return Math.clamp(shift, MIN_TRANSPOSE, MAX_TRANSPOSE);
	}
}
