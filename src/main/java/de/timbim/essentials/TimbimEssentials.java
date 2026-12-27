package de.timbim.essentials;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.lwjgl.glfw.GLFW;

public class TimbimEssentials implements ClientModInitializer {
	private static KeyMapping menuKey;

	@Override
	public void onInitializeClient() {
		Config.load();
		Skins.register();
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("timbim_essentials", "hud"),
				(graphics, delta) -> Hud.render(graphics));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.timbim_essentials.menu",
				InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

		ClientTickEvents.START_CLIENT_TICK.register(TimbimEssentials::blockDropKey);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (menuKey.consumeClick()) {
				client.gui.setScreen(new TimbimScreen());
			}
			updateFullbright(client);
			Hud.tick(client);
		});
	}

	/** Schluckt die Drop-Taste, solange ein geschütztes Item in der Hand liegt. */
	private static void blockDropKey(Minecraft client) {
		if (client.player == null || !Config.isProtected(client.player.getMainHandItem())) return;
		while (client.options.keyDrop.consumeClick()) {
			// Tastendruck verwerfen
		}
	}

	/** Fullbright über eine unsichtbare Nachtsicht, die nur auf diesem PC existiert. */
	private static void updateFullbright(Minecraft client) {
		if (client.player == null) return;
		MobEffectInstance current = client.player.getEffect(MobEffects.NIGHT_VISION);
		boolean ours = current != null && current.isInfiniteDuration() && !current.isVisible() && !current.showIcon();
		if (Config.data.fullbright) {
			if (current == null) {
				client.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,
						MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
			}
		} else if (ours) {
			client.player.removeEffect(MobEffects.NIGHT_VISION);
		}
	}
}
