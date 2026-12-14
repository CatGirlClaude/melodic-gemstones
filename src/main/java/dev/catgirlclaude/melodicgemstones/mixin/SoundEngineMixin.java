package dev.catgirlclaude.melodicgemstones.mixin;

import dev.catgirlclaude.melodicgemstones.MelodyController;
import dev.catgirlclaude.melodicgemstones.sound.MelodicSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	@Shadow
	private boolean loaded;

	@Shadow
	private int tickCount;

	@Shadow
	protected abstract float calculateVolume(float volume, SoundSource source);

	@Inject(
			method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
			at = @At("HEAD"),
			cancellable = true
	)
	private void melodicgemstones$limitOnePerTick(
			SoundInstance soundInstance,
			CallbackInfoReturnable<SoundEngine.PlayResult> cir
	) {
		if (!this.loaded
				|| soundInstance == null
				|| !soundInstance.canPlaySound()
				|| soundInstance instanceof TickableSoundInstance) {
			return;
		}
		if (MelodyController.getInstance().shouldSuppressForTickLimit(soundInstance, this.tickCount)) {
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		}
	}

	@ModifyVariable(
			method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
			at = @At("HEAD"),
			argsOnly = true
	)
	private SoundInstance melodicgemstones$wrapIncomingAmethystSound(SoundInstance soundInstance) {
		if (!this.loaded
				|| soundInstance == null
				|| !soundInstance.canPlaySound()
				|| soundInstance instanceof MelodicSoundInstance
				|| soundInstance instanceof TickableSoundInstance) {
			return soundInstance;
		}
		if (!soundInstance.canStartSilent()
				&& soundInstance.getSource() != SoundSource.MUSIC
				&& this.calculateVolume(1.0F, soundInstance.getSource()) <= 0.0F) {
			return soundInstance;
		}
		return MelodyController.getInstance().maybeWrap(soundInstance, this.tickCount);
	}

	@Inject(
			method = "calculatePitch(Lnet/minecraft/client/resources/sounds/SoundInstance;)F",
			at = @At("HEAD"),
			cancellable = true
	)
	private void melodicgemstones$bypassVanillaPitchClamp(SoundInstance soundInstance, CallbackInfoReturnable<Float> cir) {
		if (soundInstance instanceof MelodicSoundInstance melodic && melodic.hasComputedPitch()) {
			cir.setReturnValue(melodic.getComputedPitch());
		}
	}
}
