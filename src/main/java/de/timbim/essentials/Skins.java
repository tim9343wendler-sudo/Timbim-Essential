package de.timbim.essentials;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;

/** Die eingebauten Ressourcenpakete: eigene Skins und das kleine Bodenfeuer. */
public final class Skins {
	public static final String[] CATEGORIES = {"pearl", "web", "obsidian", "crystal", "apple", "totem"};
	public static final String[] NAMES = {"Enderperle", "Spinnennetz", "Obsidian", "Ender-Kristall", "Goldapfel", "Totem"};
	public static final String[] STYLES = {"neon", "eis", "lava"};
	public static final String[] STYLE_NAMES = {"Neon", "Eis", "Lava"};
	public static final int[] STYLE_COLORS = {0xFFFF28C8, 0xFF64B4FF, 0xFFFF6A14};
	public static final String LOW_FIRE = "lowfire";

	public static void register() {
		ModContainer mod = FabricLoader.getInstance().getModContainer("timbim_essentials").orElseThrow();
		for (int c = 0; c < CATEGORIES.length; c++) {
			for (int s = 0; s < STYLES.length; s++) {
				register(mod, CATEGORIES[c] + "_" + STYLES[s], "Timbim " + NAMES[c] + " " + STYLE_NAMES[s]);
			}
		}
		register(mod, LOW_FIRE, "Timbim kleines Bodenfeuer");
	}

	private static void register(ModContainer mod, String name, String title) {
		ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("timbim_essentials", name), mod,
				Component.literal(title), PackActivationType.NORMAL);
	}

	public static boolean isActive(String name) {
		return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains("timbim_essentials:" + name);
	}

	/** Wählt einen Stil für eine Kategorie; -1 bedeutet Standard. */
	public static void select(String category, int style) {
		PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
		for (String other : STYLES) repo.removePack("timbim_essentials:" + category + "_" + other);
		if (style >= 0) repo.addPack("timbim_essentials:" + category + "_" + STYLES[style]);
		Minecraft.getInstance().options.updateResourcePacks(repo);
	}

	public static void setLowFire(boolean on) {
		PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
		if (on) repo.addPack("timbim_essentials:" + LOW_FIRE);
		else repo.removePack("timbim_essentials:" + LOW_FIRE);
		Minecraft.getInstance().options.updateResourcePacks(repo);
	}
}
