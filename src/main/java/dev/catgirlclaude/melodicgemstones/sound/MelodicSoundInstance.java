package dev.catgirlclaude.melodicgemstones.sound;

import dev.catgirlclaude.melodicgemstones.MelodyController;
import dev.catgirlclaude.melodicgemstones.audio.SoundVariantMode;
import dev.catgirlclaude.melodicgemstones.mixin.WeighedSoundEventsAccessor;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.client.sounds.Weighted;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public final class MelodicSoundInstance implements SoundInstance {
	private static final RandomSource VARIANT_LOOKUP_RANDOM = SoundInstance.createUnseededRandom();

	private final SoundInstance delegate;
	private final MelodyController controller;
	private final long tick;

	private Sound resolvedSound;
	private float computedPitch;
	private boolean pitchComputed;

	public MelodicSoundInstance(SoundInstance delegate, MelodyController controller, long tick) {
		this.delegate = delegate;
		this.controller = controller;
		this.tick = tick;
	}

	@Override
	public Identifier getIdentifier() {
		return delegate.getIdentifier();
	}

	@Override
	public WeighedSoundEvents resolve(SoundManager soundManager) {
		WeighedSoundEvents events = delegate.resolve(soundManager);
		if (events == null) {
			return null;
		}

		Sound candidate = selectSound(events);
		if (candidate == null
				|| candidate == SoundManager.EMPTY_SOUND
				|| candidate == SoundManager.INTENTIONALLY_EMPTY_SOUND) {
			return events;
		}

		if (delegate.getVolume() <= 0.0F) {
			this.resolvedSound = candidate;
			return events;
		}

		String soundPath = candidate.getLocation().getPath();
		Optional<Float> maybePitch = controller.consumeNoteForSound(soundPath, this.tick);
		this.resolvedSound = candidate;
		if (maybePitch.isPresent()) {
			this.computedPitch = maybePitch.get();
			this.pitchComputed = true;
		}
		return events;
	}

	private Sound selectSound(WeighedSoundEvents events) {
		SoundVariantMode variantMode = controller.variantMode();
		if (variantMode.isLocked()) {
			String suffix = variantMode.lockedSuffix();
			List<Weighted<Sound>> entries = ((WeighedSoundEventsAccessor) events).melodicgemstones$getList();
			for (Weighted<Sound> entry : entries) {
				Sound sound = entry instanceof Sound direct ? direct : entry.getSound(VARIANT_LOOKUP_RANDOM);
				if (sound == null || sound == SoundManager.EMPTY_SOUND || sound == SoundManager.INTENTIONALLY_EMPTY_SOUND) {
					continue;
				}
				String path = sound.getLocation().getPath().toLowerCase(Locale.ROOT);
				if (path.endsWith("/" + suffix) || path.equals(suffix)) {
					return sound;
				}
			}
		}
		return delegate.getSound();
	}

	public boolean hasComputedPitch() {
		return pitchComputed;
	}

	public float getComputedPitch() {
		return computedPitch;
	}

	@Override
	public Sound getSound() {
		return resolvedSound != null ? resolvedSound : delegate.getSound();
	}

	@Override
	public SoundSource getSource() {
		return delegate.getSource();
	}

	@Override
	public boolean isLooping() {
		return delegate.isLooping();
	}

	@Override
	public boolean isRelative() {
		return delegate.isRelative();
	}

	@Override
	public int getDelay() {
		return delegate.getDelay();
	}

	@Override
	public float getVolume() {
		return delegate.getVolume();
	}

	@Override
	public float getPitch() {
		return pitchComputed ? computedPitch : delegate.getPitch();
	}

	@Override
	public double getX() {
		return delegate.getX();
	}

	@Override
	public double getY() {
		return delegate.getY();
	}

	@Override
	public double getZ() {
		return delegate.getZ();
	}

	@Override
	public Attenuation getAttenuation() {
		return delegate.getAttenuation();
	}

	@Override
	public boolean canStartSilent() {
		return delegate.canStartSilent();
	}

	@Override
	public boolean canPlaySound() {
		return delegate.canPlaySound();
	}

	@Override
	public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, Identifier id, boolean repeatInstantly) {
		return delegate.getAudioStream(library, id, repeatInstantly);
	}
}
