package dev.catgirlclaude.melodicgemstones;

import dev.catgirlclaude.melodicgemstones.command.MelodicGemstonesCommands;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public final class MelodicGemstonesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Path midiDirectory = FabricLoader.getInstance().getGameDir().resolve("." + MelodyController.MOD_ID);
		MelodyController controller = MelodyController.initialize(midiDirectory);
		MelodyController.LOGGER.info("Melodic Gemstones initialized; MIDI folder: {}", controller.midiDirectory());

		ClientCommandRegistrationCallback.EVENT.register(MelodicGemstonesCommands::register);
	}
}
