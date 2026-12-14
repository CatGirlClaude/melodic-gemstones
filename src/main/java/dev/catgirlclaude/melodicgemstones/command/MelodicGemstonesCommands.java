package dev.catgirlclaude.melodicgemstones.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.catgirlclaude.melodicgemstones.MelodyController;
import dev.catgirlclaude.melodicgemstones.audio.PitchMapper;
import dev.catgirlclaude.melodicgemstones.audio.PitchRangeMode;
import dev.catgirlclaude.melodicgemstones.audio.SoundScope;
import dev.catgirlclaude.melodicgemstones.audio.SoundVariantMode;
import dev.catgirlclaude.melodicgemstones.midi.ChordMode;
import dev.catgirlclaude.melodicgemstones.midi.MidiNoteEvent;
import dev.catgirlclaude.melodicgemstones.midi.MidiParseException;
import dev.catgirlclaude.melodicgemstones.midi.MidiTrackInfo;
import dev.catgirlclaude.melodicgemstones.midi.ParsedMidi;
import dev.catgirlclaude.melodicgemstones.playback.MelodyPlayer;
import dev.catgirlclaude.melodicgemstones.playback.ModConfig;
import dev.catgirlclaude.melodicgemstones.playback.PlaybackState;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class MelodicGemstonesCommands {
	private static final SuggestionProvider<FabricClientCommandSource> MIDI_FILE_SUGGESTIONS = (context, builder) -> {
		String remaining = builder.getRemainingLowerCase();
		List<String> files = MelodyController.getInstance().listMidiFiles();
		List<String> prefixMatches = new ArrayList<>();
		List<String> containsMatches = new ArrayList<>();
		for (String file : files) {
			String lower = file.toLowerCase(Locale.ROOT);
			if (remaining.isEmpty() || lower.startsWith(remaining)) {
				prefixMatches.add(file);
			} else if (lower.contains(remaining)) {
				containsMatches.add(file);
			}
		}
		prefixMatches.forEach(builder::suggest);
		containsMatches.forEach(builder::suggest);
		return builder.buildFuture();
	};

	private static final SuggestionProvider<FabricClientCommandSource> TRACK_INDEX_SUGGESTIONS = (context, builder) -> {
		ParsedMidi midi = MelodyController.getInstance().player().loadedMidi();
		if (midi != null) {
			String remaining = builder.getRemainingLowerCase();
			for (MidiTrackInfo track : midi.tracks()) {
				String idx = Integer.toString(track.trackIndex());
				if (remaining.isEmpty() || idx.startsWith(remaining)) {
					builder.suggest(track.trackIndex(), Component.literal(
							track.displayName() + " (" + track.noteCount() + " notes)"
					));
				}
			}
		}
		return builder.buildFuture();
	};

	private MelodicGemstonesCommands() {
	}

	public static void register(
			CommandDispatcher<FabricClientCommandSource> dispatcher,
			CommandBuildContext buildContext
	) {
		LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal("melodicgemstones")
				.executes(MelodicGemstonesCommands::executeHelp)
				.then(ClientCommands.literal("start")
						.executes(MelodicGemstonesCommands::executeStartCurrent)
						.then(ClientCommands.argument("file", StringArgumentType.greedyString())
								.suggests(MIDI_FILE_SUGGESTIONS)
								.executes(MelodicGemstonesCommands::executeStartFile)))
				.then(ClientCommands.literal("stop").executes(MelodicGemstonesCommands::executeStop))
				.then(ClientCommands.literal("pause").executes(MelodicGemstonesCommands::executePause))
				.then(ClientCommands.literal("resume").executes(MelodicGemstonesCommands::executeResume))
				.then(ClientCommands.literal("restart").executes(MelodicGemstonesCommands::executeRestart))
				.then(ClientCommands.literal("skip")
						.executes(ctx -> executeSkip(ctx, 1))
						.then(ClientCommands.argument("amount", IntegerArgumentType.integer(-10000, 10000))
								.executes(ctx -> executeSkip(ctx, IntegerArgumentType.getInteger(ctx, "amount")))))
				.then(ClientCommands.literal("seek")
						.then(ClientCommands.argument("note", IntegerArgumentType.integer(1))
								.executes(ctx -> executeSeek(ctx, IntegerArgumentType.getInteger(ctx, "note")))))
				.then(ClientCommands.literal("list").executes(MelodicGemstonesCommands::executeList))
				.then(ClientCommands.literal("status").executes(MelodicGemstonesCommands::executeStatus))
				.then(ClientCommands.literal("reload").executes(MelodicGemstonesCommands::executeReload))
				.then(ClientCommands.literal("tracks").executes(MelodicGemstonesCommands::executeTracks))
				.then(ClientCommands.literal("track")
						.then(ClientCommands.literal("all").executes(ctx -> executeTrackSelect(ctx, null)))
						.then(ClientCommands.argument("index", IntegerArgumentType.integer(0))
								.suggests(TRACK_INDEX_SUGGESTIONS)
								.executes(ctx -> executeTrackSelect(ctx, IntegerArgumentType.getInteger(ctx, "index")))))
				.then(ClientCommands.literal("loop")
						.executes(MelodicGemstonesCommands::executeLoopToggle)
						.then(ClientCommands.literal("on").executes(ctx -> executeLoopSet(ctx, true)))
						.then(ClientCommands.literal("off").executes(ctx -> executeLoopSet(ctx, false))))
				.then(ClientCommands.literal("transpose")
						.then(ClientCommands.literal("auto").executes(MelodicGemstonesCommands::executeTransposeAuto))
						.then(ClientCommands.literal("reset").executes(ctx -> executeTransposeSet(ctx, 0)))
						.then(ClientCommands.argument("semitones",
										IntegerArgumentType.integer(PitchMapper.MIN_TRANSPOSE, PitchMapper.MAX_TRANSPOSE))
								.executes(ctx -> executeTransposeSet(ctx, IntegerArgumentType.getInteger(ctx, "semitones")))))
				.then(buildModeBranch())
				.then(buildScopeBranch())
				.then(buildVariantBranch())
				.then(buildRangeBranch())
				.then(ClientCommands.literal("hud")
						.executes(MelodicGemstonesCommands::executeHudToggle)
						.then(ClientCommands.literal("on").executes(ctx -> executeHudSet(ctx, true)))
						.then(ClientCommands.literal("off").executes(ctx -> executeHudSet(ctx, false))))
				.then(ClientCommands.literal("test").executes(MelodicGemstonesCommands::executeTest))
				.then(ClientCommands.literal("help").executes(MelodicGemstonesCommands::executeHelp));

		dispatcher.register(root);
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> buildModeBranch() {
		LiteralArgumentBuilder<FabricClientCommandSource> branch = ClientCommands.literal("mode");
		for (ChordMode mode : ChordMode.values()) {
			branch.then(ClientCommands.literal(mode.cliName()).executes(ctx -> {
				MelodyController.getInstance().setChordMode(mode);
				int total = MelodyController.getInstance().player().totalNotes();
				feedback(ctx, "Chord mode set to " + mode.cliName() + " (" + mode.description() + ")"
						+ (total > 0 ? " — " + total + " notes" : "") + ".");
				return Command.SINGLE_SUCCESS;
			}));
		}
		return branch;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> buildScopeBranch() {
		LiteralArgumentBuilder<FabricClientCommandSource> branch = ClientCommands.literal("scope");
		for (SoundScope scope : SoundScope.values()) {
			branch.then(ClientCommands.literal(scope.cliName()).executes(ctx -> {
				MelodyController.getInstance().setScope(scope);
				feedback(ctx, "Sound scope set to " + scope.cliName() + " (" + scope.description() + ").");
				return Command.SINGLE_SUCCESS;
			}));
		}
		return branch;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> buildVariantBranch() {
		LiteralArgumentBuilder<FabricClientCommandSource> branch = ClientCommands.literal("variant");
		for (SoundVariantMode mode : SoundVariantMode.values()) {
			branch.then(ClientCommands.literal(mode.cliName()).executes(ctx -> {
				MelodyController.getInstance().setVariantMode(mode);
				feedback(ctx, "Variant mode set to " + mode.cliName() + " (" + mode.description() + ").");
				return Command.SINGLE_SUCCESS;
			}));
		}
		return branch;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> buildRangeBranch() {
		LiteralArgumentBuilder<FabricClientCommandSource> branch = ClientCommands.literal("range");
		for (PitchRangeMode mode : PitchRangeMode.values()) {
			branch.then(ClientCommands.literal(mode.cliName()).executes(ctx -> {
				MelodyController.getInstance().setPitchRangeMode(mode);
				feedback(ctx, "Pitch range set to " + mode.cliName() + " (" + mode.description() + ").");
				return Command.SINGLE_SUCCESS;
			}));
		}
		return branch;
	}

	private static int executeStartCurrent(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		MelodyPlayer player = controller.player();
		if (player.loadedMidi() == null) {
			error(ctx, "No melody loaded yet. Use /melodicgemstones start <file> or /melodicgemstones list.");
			return 0;
		}
		if (player.state() == PlaybackState.PLAYING) {
			player.restart();
			feedback(ctx, "Restarted '" + player.loadedMidi().fileName() + "' (" + player.totalNotes() + " notes).");
		} else {
			player.startOrResume();
			feedback(ctx, "Playing '" + player.loadedMidi().fileName() + "' from note "
					+ player.nextNoteNumberOneBased() + "/" + player.totalNotes() + ".");
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int executeStartFile(CommandContext<FabricClientCommandSource> ctx) {
		String requested = StringArgumentType.getString(ctx, "file");
		MelodyController controller = MelodyController.getInstance();
		try {
			ParsedMidi parsed = controller.startFile(requested);
			MelodyPlayer player = controller.player();
			feedback(ctx, "Started '" + parsed.fileName() + "' (" + player.totalNotes() + " melody notes across "
					+ parsed.tracks().size() + " track(s); mode=" + controller.config().chordMode().cliName()
					+ ", loop=" + onOff(controller.config().loop()) + ").");
			return Command.SINGLE_SUCCESS;
		} catch (MidiParseException e) {
			error(ctx, e.getMessage());
			return 0;
		}
	}

	private static int executeStop(CommandContext<FabricClientCommandSource> ctx) {
		MelodyPlayer player = MelodyController.getInstance().player();
		if (!player.stop()) {
			error(ctx, "No melody is currently loaded.");
			return 0;
		}
		feedback(ctx, "Stopped playback and rewound to note 1.");
		return Command.SINGLE_SUCCESS;
	}

	private static int executePause(CommandContext<FabricClientCommandSource> ctx) {
		MelodyPlayer player = MelodyController.getInstance().player();
		if (!player.pause()) {
			error(ctx, "Playback is not currently active.");
			return 0;
		}
		feedback(ctx, "Paused at note " + player.nextNoteNumberOneBased() + "/" + player.totalNotes() + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeResume(CommandContext<FabricClientCommandSource> ctx) {
		MelodyPlayer player = MelodyController.getInstance().player();
		if (!player.resume()) {
			error(ctx, player.loadedMidi() == null
					? "No melody loaded. Use /melodicgemstones start <file>."
					: "Playback is already active.");
			return 0;
		}
		feedback(ctx, "Resumed '" + player.loadedMidi().fileName() + "' at note "
				+ player.nextNoteNumberOneBased() + "/" + player.totalNotes() + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeRestart(CommandContext<FabricClientCommandSource> ctx) {
		MelodyPlayer player = MelodyController.getInstance().player();
		if (!player.restart()) {
			error(ctx, "No melody loaded. Use /melodicgemstones start <file>.");
			return 0;
		}
		feedback(ctx, "Restarted '" + player.loadedMidi().fileName() + "' at note 1/" + player.totalNotes() + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeSkip(CommandContext<FabricClientCommandSource> ctx, int amount) {
		MelodyPlayer player = MelodyController.getInstance().player();
		int nextNote = player.skip(amount);
		if (nextNote < 0) {
			error(ctx, "No melody loaded.");
			return 0;
		}
		String nextName = player.peekNextNote().map(MidiNoteEvent::noteName).orElse("?");
		feedback(ctx, "Moved by " + amount + " -> next note is " + nextNote + "/" + player.totalNotes()
				+ " (" + nextName + ").");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeSeek(CommandContext<FabricClientCommandSource> ctx, int note) {
		MelodyPlayer player = MelodyController.getInstance().player();
		if (!player.seek(note)) {
			error(ctx, player.totalNotes() == 0
					? "No melody loaded."
					: "Note index must be between 1 and " + player.totalNotes() + ".");
			return 0;
		}
		String nextName = player.peekNextNote().map(MidiNoteEvent::noteName).orElse("?");
		feedback(ctx, "Seeked to note " + note + "/" + player.totalNotes() + " (" + nextName + ").");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeList(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		List<String> files = controller.listMidiFiles();
		if (files.isEmpty()) {
			feedback(ctx, "No .midi or .mid files found in: " + controller.midiDirectory());
			return Command.SINGLE_SUCCESS;
		}

		MutableComponent header = prefix()
				.append(Component.literal("Found " + files.size() + " MIDI file(s) in ")
						.withStyle(ChatFormatting.WHITE))
				.append(Component.literal(controller.midiDirectory().toString()).withStyle(ChatFormatting.GRAY))
				.append(Component.literal(":").withStyle(ChatFormatting.WHITE));
		ctx.getSource().sendFeedback(header);

		String current = controller.currentDisplayName().orElse(null);
		for (String file : files) {
			boolean isLoaded = file.equals(current);
			MutableComponent line = Component.literal("  • ")
					.withStyle(ChatFormatting.DARK_PURPLE)
					.append(Component.literal(file)
							.withStyle(style -> style
									.withColor(isLoaded ? ChatFormatting.AQUA : ChatFormatting.WHITE)
									.withUnderlined(true)
									.withClickEvent(new ClickEvent.RunCommand("/melodicgemstones start " + file))
									.withHoverEvent(new HoverEvent.ShowText(
											Component.literal("Click to play " + file)
									))));
			if (isLoaded) {
				line.append(Component.literal(" [" + controller.player().state().name().toLowerCase(Locale.ROOT) + "]")
						.withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			ctx.getSource().sendFeedback(line);
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int executeStatus(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		MelodyPlayer player = controller.player();
		ModConfig cfg = controller.config();

		ParsedMidi midi = player.loadedMidi();
		String fileLabel = midi == null ? "(none)" : midi.fileName();
		String trackLabel = player.selectedTrack() == null ? "all" : ("#" + player.selectedTrack());
		Optional<MidiNoteEvent> next = player.peekNextNote();
		String nextLabel = next.map(n -> n.noteName() + " ("
						+ String.format(Locale.ROOT, "%.2fx", player.previewPitchForNextNote()) + ")")
				.orElse("-");

		feedback(ctx, "State: " + player.state() + " | File: " + fileLabel
				+ " | Progress: " + player.nextNoteNumberOneBased() + "/" + player.totalNotes()
				+ " | Next: " + nextLabel + " | Track: " + trackLabel);
		feedback(ctx, "Settings: loop=" + onOff(cfg.loop())
				+ ", transpose=" + formatSigned(cfg.transpose())
				+ ", mode=" + cfg.chordMode().cliName()
				+ ", scope=" + cfg.scope().cliName()
				+ ", variant=" + cfg.variantMode().cliName()
				+ ", range=" + cfg.pitchRangeMode().cliName()
				+ ", hud=" + onOff(cfg.actionBarHud()));
		return Command.SINGLE_SUCCESS;
	}

	private static int executeReload(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		try {
			ParsedMidi parsed = controller.reloadCurrent();
			feedback(ctx, "Reloaded '" + parsed.fileName() + "' ("
					+ controller.player().totalNotes() + " melody notes).");
			return Command.SINGLE_SUCCESS;
		} catch (MidiParseException e) {
			error(ctx, e.getMessage());
			return 0;
		}
	}

	private static int executeTracks(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		MelodyPlayer player = controller.player();
		ParsedMidi midi = player.loadedMidi();
		if (midi == null) {
			error(ctx, "No melody loaded. Use /melodicgemstones start <file>.");
			return 0;
		}

		Integer activeTrack = player.selectedTrack();
		feedback(ctx, "Tracks in '" + midi.fileName() + "' (active: "
				+ (activeTrack == null ? "all" : "#" + activeTrack) + "):");

		for (MidiTrackInfo track : midi.tracks()) {
			boolean selected = activeTrack != null && activeTrack == track.trackIndex();
			String range = MidiNoteEvent.formatNoteName(track.minNote()) + "-"
					+ MidiNoteEvent.formatNoteName(track.maxNote());
			MutableComponent line = Component.literal("  #" + track.trackIndex() + " ")
					.withStyle(selected ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE)
					.append(Component.literal(track.displayName())
							.withStyle(style -> style
									.withColor(selected ? ChatFormatting.AQUA : ChatFormatting.WHITE)
									.withClickEvent(new ClickEvent.RunCommand(
											"/melodicgemstones track " + track.trackIndex()))
									.withHoverEvent(new HoverEvent.ShowText(
											Component.literal("Click to select track #" + track.trackIndex())))))
					.append(Component.literal(" — " + track.noteCount() + " notes [" + range + "]")
							.withStyle(ChatFormatting.GRAY));
			ctx.getSource().sendFeedback(line);
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int executeTrackSelect(CommandContext<FabricClientCommandSource> ctx, Integer trackIndex) {
		MelodyPlayer player = MelodyController.getInstance().player();
		if (player.loadedMidi() == null) {
			error(ctx, "No melody loaded. Use /melodicgemstones start <file>.");
			return 0;
		}
		if (!player.setSelectedTrack(trackIndex)) {
			error(ctx, "Track #" + trackIndex + " does not exist or has no melodic notes.");
			return 0;
		}
		String label = trackIndex == null ? "all tracks" : ("track #" + trackIndex);
		feedback(ctx, "Selected " + label + " (" + player.totalNotes() + " melody notes, rewound to note 1).");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeLoopToggle(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		boolean next = !controller.config().loop();
		controller.setLoop(next);
		feedback(ctx, "Looping " + onOff(next) + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeLoopSet(CommandContext<FabricClientCommandSource> ctx, boolean enabled) {
		MelodyController.getInstance().setLoop(enabled);
		feedback(ctx, "Looping " + onOff(enabled) + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeTransposeAuto(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		if (controller.player().totalNotes() == 0) {
			error(ctx, "No melody loaded to auto-transpose.");
			return 0;
		}
		int shift = controller.autoTranspose();
		feedback(ctx, "Auto-transposed by " + formatSigned(shift) + " semitones.");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeTransposeSet(CommandContext<FabricClientCommandSource> ctx, int semitones) {
		MelodyController.getInstance().setTranspose(semitones);
		feedback(ctx, "Transpose set to " + formatSigned(semitones) + " semitones.");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeHudToggle(CommandContext<FabricClientCommandSource> ctx) {
		MelodyController controller = MelodyController.getInstance();
		boolean next = !controller.config().actionBarHud();
		controller.setActionBarHud(next);
		feedback(ctx, "Action-bar HUD " + onOff(next) + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeHudSet(CommandContext<FabricClientCommandSource> ctx, boolean enabled) {
		MelodyController.getInstance().setActionBarHud(enabled);
		feedback(ctx, "Action-bar HUD " + onOff(enabled) + ".");
		return Command.SINGLE_SUCCESS;
	}

	private static int executeTest(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft client = ctx.getSource().getClient();
		if (client.player == null) {
			error(ctx, "Must be in a world to test amethyst sounds.");
			return 0;
		}
		var pos = client.player.position();
		client.getSoundManager().play(new SimpleSoundInstance(
				SoundEvents.AMETHYST_BLOCK_BREAK,
				SoundSource.BLOCKS,
				1.0F,
				1.0F,
				SoundInstance.createUnseededRandom(),
				pos.x,
				pos.y,
				pos.z
		));
		return Command.SINGLE_SUCCESS;
	}

	private static int executeHelp(CommandContext<FabricClientCommandSource> ctx) {
		feedback(ctx, "Commands (put .midi/.mid files in .minecraft/.melodicgemstones/):");
		sendHelpLine(ctx, "/melodicgemstones start [file]", "Start a MIDI file (TAB autocomplete) or current melody");
		sendHelpLine(ctx, "/melodicgemstones list | reload | status", "Browse files, reload current file, inspect state");
		sendHelpLine(ctx, "/melodicgemstones pause | resume | stop | restart", "Control playback state");
		sendHelpLine(ctx, "/melodicgemstones skip [n] | seek <note>", "Jump relative or to a 1-based note index");
		sendHelpLine(ctx, "/melodicgemstones tracks | track <idx|all>", "Inspect or filter MIDI tracks");
		sendHelpLine(ctx, "/melodicgemstones transpose <n|auto|reset>", "Shift pitch in semitones (-36..36)");
		sendHelpLine(ctx, "/melodicgemstones loop [on|off]", "Toggle or set melody looping");
		sendHelpLine(ctx, "/melodicgemstones mode <melody|arpeggiate|lowest>", "Choose how chords are mapped");
		sendHelpLine(ctx, "/melodicgemstones scope <block|all_amethyst>", "Only block break or all amethyst breaks");
		sendHelpLine(ctx, "/melodicgemstones variant <break1..4|compensated|vanilla>", "Sample variant calibration");
		sendHelpLine(ctx, "/melodicgemstones range <extended|vanilla>", "4-octave (0.25x-4x) vs vanilla (0.5x-2x)");
		sendHelpLine(ctx, "/melodicgemstones hud [on|off] | test", "Toggle action-bar HUD or trigger a test note");
		return Command.SINGLE_SUCCESS;
	}

	private static void sendHelpLine(CommandContext<FabricClientCommandSource> ctx, String cmd, String desc) {
		ctx.getSource().sendFeedback(Component.literal("  " + cmd)
				.withStyle(ChatFormatting.AQUA)
				.append(Component.literal(" — " + desc).withStyle(ChatFormatting.GRAY)));
	}

	private static MutableComponent prefix() {
		return Component.literal("[Melodic Gemstones] ").withStyle(ChatFormatting.LIGHT_PURPLE);
	}

	private static void feedback(CommandContext<FabricClientCommandSource> ctx, String message) {
		ctx.getSource().sendFeedback(prefix().append(Component.literal(message).withStyle(ChatFormatting.WHITE)));
	}

	private static void error(CommandContext<FabricClientCommandSource> ctx, String message) {
		ctx.getSource().sendError(Component.literal("[Melodic Gemstones] " + message));
	}

	private static String onOff(boolean value) {
		return value ? "on" : "off";
	}

	private static String formatSigned(int value) {
		return value > 0 ? "+" + value : Integer.toString(value);
	}
}
