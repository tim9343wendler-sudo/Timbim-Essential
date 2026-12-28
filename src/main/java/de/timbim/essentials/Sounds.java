package de.timbim.essentials;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Eigene Klick- und Scrollgeräusche. */
public final class Sounds {
	private static final String[] FILES = {"crisp", "tick", "pop", "soft", "glass", "bowl"};
	public static final String[] NAMES = {"Crisp", "Tick", "Pop", "Sanft", "Glas", "Klangschale"};

	public static void play(int sound, float volume) {
		if (volume <= 0) return;
		SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("timbim_essentials",
				FILES[Math.floorMod(sound, FILES.length)]));
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, 1.0f, volume));
	}

	public static void click() {
		if (Config.data.clickSoundOn) play(Config.data.clickSound, Config.data.clickVolume);
	}

	public static void scroll() {
		if (Config.data.scrollSoundOn) play(Config.data.scrollSound, Config.data.scrollVolume);
	}
}
