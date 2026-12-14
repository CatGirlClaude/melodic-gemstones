package dev.catgirlclaude.melodicgemstones.playback;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.catgirlclaude.melodicgemstones.audio.PitchMapper;
import dev.catgirlclaude.melodicgemstones.audio.PitchRangeMode;
import dev.catgirlclaude.melodicgemstones.audio.SoundScope;
import dev.catgirlclaude.melodicgemstones.audio.SoundVariantMode;
import dev.catgirlclaude.melodicgemstones.midi.ChordMode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ModConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private boolean loop = true;
	private int transpose = 0;
	private ChordMode chordMode = ChordMode.MELODY;
	private SoundScope scope = SoundScope.BLOCK;
	private SoundVariantMode variantMode = SoundVariantMode.BREAK1;
	private PitchRangeMode pitchRangeMode = PitchRangeMode.EXTENDED;
	private boolean actionBarHud = true;

	public static ModConfig load(Path path) {
		if (path == null || !Files.isRegularFile(path)) {
			return new ModConfig();
		}
		try {
			String raw = Files.readString(path, StandardCharsets.UTF_8);
			ModConfig loaded = GSON.fromJson(raw, ModConfig.class);
			if (loaded == null) {
				return new ModConfig();
			}
			loaded.sanitize();
			return loaded;
		} catch (IOException | JsonParseException e) {
			return new ModConfig();
		}
	}

	public void save(Path path) throws IOException {
		sanitize();
		if (path.getParent() != null) {
			Files.createDirectories(path.getParent());
		}
		Files.writeString(path, GSON.toJson(this) + System.lineSeparator(), StandardCharsets.UTF_8);
	}

	public void sanitize() {
		transpose = Math.clamp(transpose, PitchMapper.MIN_TRANSPOSE, PitchMapper.MAX_TRANSPOSE);
		if (chordMode == null) {
			chordMode = ChordMode.MELODY;
		}
		if (scope == null) {
			scope = SoundScope.BLOCK;
		}
		if (variantMode == null) {
			variantMode = SoundVariantMode.BREAK1;
		}
		if (pitchRangeMode == null) {
			pitchRangeMode = PitchRangeMode.EXTENDED;
		}
	}

	public boolean loop() {
		return loop;
	}

	public void setLoop(boolean loop) {
		this.loop = loop;
	}

	public int transpose() {
		return transpose;
	}

	public void setTranspose(int transpose) {
		this.transpose = Math.clamp(transpose, PitchMapper.MIN_TRANSPOSE, PitchMapper.MAX_TRANSPOSE);
	}

	public ChordMode chordMode() {
		return chordMode;
	}

	public void setChordMode(ChordMode chordMode) {
		this.chordMode = chordMode != null ? chordMode : ChordMode.MELODY;
	}

	public SoundScope scope() {
		return scope;
	}

	public void setScope(SoundScope scope) {
		this.scope = scope != null ? scope : SoundScope.BLOCK;
	}

	public SoundVariantMode variantMode() {
		return variantMode;
	}

	public void setVariantMode(SoundVariantMode variantMode) {
		this.variantMode = variantMode != null ? variantMode : SoundVariantMode.BREAK1;
	}

	public PitchRangeMode pitchRangeMode() {
		return pitchRangeMode;
	}

	public void setPitchRangeMode(PitchRangeMode pitchRangeMode) {
		this.pitchRangeMode = pitchRangeMode != null ? pitchRangeMode : PitchRangeMode.EXTENDED;
	}

	public boolean actionBarHud() {
		return actionBarHud;
	}

	public void setActionBarHud(boolean actionBarHud) {
		this.actionBarHud = actionBarHud;
	}
}
