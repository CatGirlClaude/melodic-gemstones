package dev.catgirlclaude.melodicgemstones.audio;

import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PitchMapperTest {
	@Test
	void mapsBreak1ConcertPitchesAccurately() {
		// break1 rings at G#6; MIDI 68 (G#4) maps to 1.0F
		assertEquals(1.0F, PitchMapper.computePitch(68, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.EXTENDED), 1e-5F);
		assertEquals(2.0F, PitchMapper.computePitch(80, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.EXTENDED), 1e-5F);
		assertEquals(0.5F, PitchMapper.computePitch(56, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.EXTENDED), 1e-5F);
		assertEquals(4.0F, PitchMapper.computePitch(92, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.EXTENDED), 1e-5F);
		assertEquals(0.25F, PitchMapper.computePitch(44, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.EXTENDED), 1e-5F);
	}

	@Test
	void compensatesAllFourAmethystVariantsToSameConcertNote() {
		// Target MIDI 68 (G#4 -> concert G#6) across break1 (68), break2 (64), break3 (61), break4 (71)
		float p1 = PitchMapper.computePitch(68, 0, "block/amethyst/break1",
				SoundVariantMode.COMPENSATED, PitchRangeMode.EXTENDED);
		float p2 = PitchMapper.computePitch(68, 0, "block/amethyst/break2",
				SoundVariantMode.COMPENSATED, PitchRangeMode.EXTENDED);
		float p3 = PitchMapper.computePitch(68, 0, "block/amethyst/break3",
				SoundVariantMode.COMPENSATED, PitchRangeMode.EXTENDED);
		float p4 = PitchMapper.computePitch(68, 0, "block/amethyst/break4",
				SoundVariantMode.COMPENSATED, PitchRangeMode.EXTENDED);

		// Perceived frequency = nativeFreq * pitchMultiplier
		double concertGSharp6 = 1661.22;
		assertEquals(concertGSharp6, 1661.22 * p1, 2.0);
		assertEquals(concertGSharp6, 1318.51 * p2, 2.0); // E6 * 2^(4/12) == G#6
		assertEquals(concertGSharp6, 1108.73 * p3, 2.0); // C#6 * 2^(7/12) == G#6
		assertEquals(concertGSharp6, 1975.53 * p4, 2.0); // B6 * 2^(-3/12) == G#6
	}

	@Test
	void foldsOutOfRangeNotesIntoConfiguredOctaves() {
		// MIDI 32 is -36 semitones below 68 -> folded +12 into -24 -> 0.25F in EXTENDED
		assertEquals(0.25F, PitchMapper.computePitch(32, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.EXTENDED), 1e-5F);

		// MIDI 80 (+12) -> 2.0F in VANILLA; MIDI 81 (+13) -> folds down 12 to +1 semitone in VANILLA
		float plus1 = (float) Math.pow(2.0, 1.0 / 12.0);
		assertEquals(plus1, PitchMapper.computePitch(81, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.VANILLA), 1e-5F);

		// Verify bounds
		float vanillaLow = PitchMapper.computePitch(20, 0, "block/amethyst/break1",
				SoundVariantMode.BREAK1, PitchRangeMode.VANILLA);
		assertTrue(vanillaLow >= 0.5F && vanillaLow <= 2.0F);
	}

	@Test
	void autoTransposeCentersMelodyAroundReference() {
		List<MidiNoteEvent> lowMelody = List.of(
				new MidiNoteEvent(0, 40, 100, 0, 0),
				new MidiNoteEvent(1, 48, 100, 0, 0)
		);
		// midpoint = 44 -> target 68 => +24
		assertEquals(24, PitchMapper.computeAutoTranspose(lowMelody, 68));
	}
}
