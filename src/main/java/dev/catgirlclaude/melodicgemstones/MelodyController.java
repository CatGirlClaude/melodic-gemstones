package dev.catgirlclaude.melodicgemstones;

import dev.catgirlclaude.melodicgemstones.audio.PitchRangeMode;
import dev.catgirlclaude.melodicgemstones.audio.SoundScope;
import dev.catgirlclaude.melodicgemstones.audio.SoundVariantMode;
import dev.catgirlclaude.melodicgemstones.midi.ChordMode;
import dev.catgirlclaude.melodicgemstones.midi.MidiFileRepository;
import dev.catgirlclaude.melodicgemstones.midi.MidiMelodyParser;
import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;
import dev.catgirlclaude.melodicgemstones.midi.MidiParseException;
import dev.catgirlclaude.melodicgemstones.midi.ParsedMidi;
import dev.catgirlclaude.melodicgemstones.playback.MelodyPlayer;
import dev.catgirlclaude.melodicgemstones.playback.ModConfig;
import dev.catgirlclaude.melodicgemstones.playback.PlaybackState;
import dev.catgirlclaude.melodicgemstones.playback.PlaybackStep;
import dev.catgirlclaude.melodicgemstones.sound.MelodicSoundInstance;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class MelodyController {
	public static final String MOD_ID = "melodicgemstones";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static volatile MelodyController instance;

	private final MidiFileRepository repository;
	private final Path configPath;
	private final ModConfig config;
	private final MelodyPlayer player;

	private Path currentFilePath;
	private String currentDisplayName;

	private MelodyController(Path baseDir) {
		this.repository = new MidiFileRepository(baseDir);
		try {
			this.repository.ensureDirectory();
		} catch (IOException e) {
			LOGGER.warn("Failed to create MIDI directory {}", baseDir, e);
		}
		this.configPath = baseDir.resolve("config.json");
		this.config = ModConfig.load(configPath);
		this.player = new MelodyPlayer(config);
	}

	public static synchronized MelodyController initialize(Path baseDir) {
		instance = new MelodyController(baseDir);
		return instance;
	}

	public static MelodyController getInstance() {
		MelodyController current = instance;
		if (current == null) {
			Path fallbackDir = FabricLoader.getInstance().getGameDir().resolve("." + MOD_ID);
			current = initialize(fallbackDir);
		}
		return current;
	}

	public Path midiDirectory() {
		return repository.baseDir();
	}

	public List<String> listMidiFiles() {
		return repository.listMidiFiles();
	}

	public synchronized ParsedMidi startFile(String requestedFile) throws MidiParseException {
		Optional<Path> resolved = repository.resolveMidiFile(requestedFile);
		if (resolved.isEmpty()) {
			throw new MidiParseException("Could not find '" + requestedFile + "' in " + repository.baseDir());
		}
		Path filePath = resolved.get();
		String displayName = repository.toRelativeDisplayPath(filePath);
		ParsedMidi parsed = MidiMelodyParser.parse(filePath, displayName);
		this.currentFilePath = filePath;
		this.currentDisplayName = displayName;
		this.player.load(parsed, true);
		return parsed;
	}

	public synchronized ParsedMidi reloadCurrent() throws MidiParseException {
		if (currentFilePath == null) {
			throw new MidiParseException("No MIDI file is currently loaded.");
		}
		Integer previousTrack = player.selectedTrack();
		ParsedMidi parsed = MidiMelodyParser.parse(currentFilePath, currentDisplayName);
		boolean keepPlaying = player.state() == PlaybackState.PLAYING;
		this.player.load(parsed, keepPlaying);
		if (previousTrack != null) {
			player.setSelectedTrack(previousTrack);
		}
		return parsed;
	}

	public void saveConfig() {
		try {
			config.save(configPath);
		} catch (IOException e) {
			LOGGER.warn("Failed to save config to {}", configPath, e);
		}
	}

	public boolean shouldSuppressForTickLimit(SoundInstance soundInstance, long tick) {
		if (!player.isTickConsumed(tick)) {
			return false;
		}
		Identifier id = soundInstance.getIdentifier();
		return id != null && config.scope().matches(id.toString());
	}

	public SoundInstance maybeWrap(SoundInstance soundInstance, long tick) {
		if (!player.isActive() || player.isTickConsumed(tick)) {
			return soundInstance;
		}
		Identifier id = soundInstance.getIdentifier();
		if (id == null || !config.scope().matches(id.toString())) {
			return soundInstance;
		}
		return new MelodicSoundInstance(soundInstance, this, tick);
	}

	public Optional<Float> consumeNoteForSound(String resolvedSoundPath, long tick) {
		Optional<PlaybackStep> maybeStep = player.nextStep(resolvedSoundPath, tick);
		if (maybeStep.isEmpty()) {
			return Optional.empty();
		}

		PlaybackStep step = maybeStep.get();
		if (config.actionBarHud()) {
			showActionBar(step);
		}
		if (step.finishedSong()) {
			sendChatFeedback(Component.literal("[Melodic Gemstones] ")
					.withStyle(ChatFormatting.LIGHT_PURPLE)
					.append(Component.literal("Finished '" + currentNameOrDefault() + "' (loop is off).")
							.withStyle(ChatFormatting.GRAY)));
		}
		return Optional.of(step.pitch());
	}

	public SoundVariantMode variantMode() {
		return config.variantMode();
	}

	public MelodyPlayer player() {
		return player;
	}

	public ModConfig config() {
		return config;
	}

	public synchronized Optional<String> currentDisplayName() {
		return Optional.ofNullable(currentDisplayName);
	}

	private String currentNameOrDefault() {
		if (currentDisplayName != null) {
			return currentDisplayName;
		}
		ParsedMidi midi = player.loadedMidi();
		return midi != null ? midi.fileName() : "melody";
	}

	private void showActionBar(PlaybackStep step) {
		String name = currentNameOrDefault();
		String noteLabel = step.note().noteName();
		String pitchStr = String.format(Locale.ROOT, "%.2fx", step.pitch());
		String suffix = step.looped() ? " ↻" : (step.finishedSong() ? " ✓" : "");

		Component overlay = Component.literal("♪ ")
				.withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal(name + " ").withStyle(ChatFormatting.WHITE))
				.append(Component.literal("[" + step.noteNumberOneBased() + "/" + step.totalNotes() + "] ")
						.withStyle(ChatFormatting.GRAY))
				.append(Component.literal(noteLabel + " ").withStyle(ChatFormatting.AQUA))
				.append(Component.literal("(" + pitchStr + ")" + suffix).withStyle(ChatFormatting.DARK_PURPLE));

		runOnClientThread(() -> {
			Minecraft client = Minecraft.getInstance();
			if (client.gui != null && client.gui.hud != null) {
				client.gui.hud.setOverlayMessage(overlay, false);
			}
		});
	}

	private void sendChatFeedback(Component message) {
		runOnClientThread(() -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player != null) {
				client.player.sendSystemMessage(message);
			}
		});
	}

	private static void runOnClientThread(Runnable task) {
		Minecraft client = Minecraft.getInstance();
		if (client == null) {
			return;
		}
		if (client.isSameThread()) {
			task.run();
		} else {
			client.execute(task);
		}
	}

	public synchronized void setLoop(boolean loop) {
		player.setLoop(loop);
		saveConfig();
	}

	public synchronized void setTranspose(int semitones) {
		player.setTranspose(semitones);
		saveConfig();
	}

	public synchronized int autoTranspose() {
		int shift = player.autoTranspose();
		saveConfig();
		return shift;
	}

	public synchronized void setChordMode(ChordMode mode) {
		player.setChordMode(mode);
		saveConfig();
	}

	public synchronized void setScope(SoundScope scope) {
		player.setScope(scope);
		saveConfig();
	}

	public synchronized void setVariantMode(SoundVariantMode mode) {
		player.setVariantMode(mode);
		saveConfig();
	}

	public synchronized void setPitchRangeMode(PitchRangeMode mode) {
		player.setPitchRangeMode(mode);
		saveConfig();
	}

	public synchronized void setActionBarHud(boolean enabled) {
		player.setActionBarHud(enabled);
		saveConfig();
	}

	public synchronized Optional<MidiNoteEvent> peekNextNote() {
		return player.peekNextNote();
	}
}
