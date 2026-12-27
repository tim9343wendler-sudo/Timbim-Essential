package de.timbim.essentials;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Farb-Skins: Die Original-Texturen aus dem Spiel werden nur umgefärbt und als
 * Ressourcenpaket "Timbim-Farben" gespeichert. Dazu kommt das kleine Bodenfeuer.
 */
public final class Skins {
	public static final String[] CATEGORIES = {"pearl", "web", "obsidian", "crystal", "apple", "totem"};
	public static final String[] NAMES = {"Enderperle", "Spinnennetz", "Obsidian", "Ender-Kristall", "Goldapfel", "Totem"};
	private static final String[][] TEXTURES = {
			{"item/ender_pearl"},
			{"block/cobweb"},
			{"block/obsidian"},
			{"item/end_crystal", "entity/end_crystal/end_crystal"},
			{"item/golden_apple"},
			{"item/totem_of_undying"},
	};
	public static final String[] COLOR_NAMES = {"Original", "Rot", "Orange", "Gelb", "Grün", "Türkis", "Blau",
			"Lila", "Pink", "Weiß", "Schwarz"};
	public static final int[] COLORS = {0xFF8A91A3, 0xFFE8323A, 0xFFFF8A1E, 0xFFFFD624, 0xFF37C850, 0xFF22D3D0,
			0xFF2F7BFF, 0xFF9B4DEB, 0xFFFF4FB4, 0xFFEDF2F7, 0xFF34343E};
	private static final String PACK = "file/Timbim-Farben";
	private static final String LOW_FIRE = "timbim_essentials:lowfire";

	/** Fehlermeldung für das Menü, leer wenn alles klappt. */
	public static String problem = "";

	public static void register() {
		ModContainer mod = FabricLoader.getInstance().getModContainer("timbim_essentials").orElseThrow();
		ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("timbim_essentials", "lowfire"), mod,
				Component.literal("Timbim kleines Bodenfeuer"), PackActivationType.NORMAL);
	}

	public static int color(String category) {
		return Math.floorMod(Config.data.skinColors.getOrDefault(category, 0), COLORS.length);
	}

	public static boolean isLowFire() {
		return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(LOW_FIRE);
	}

	public static void setLowFire(boolean on) {
		PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
		if (on) repo.addPack(LOW_FIRE);
		else repo.removePack(LOW_FIRE);
		Minecraft.getInstance().options.updateResourcePacks(repo);
	}

	/** Wählt eine Farbe für eine Kategorie; 0 bedeutet Original. */
	public static void select(String category, int color) {
		if (color(category) == color) return;
		if (color == 0) Config.data.skinColors.remove(category);
		else Config.data.skinColors.put(category, color);
		Config.save();
		try {
			boolean any = writePack();
			Minecraft client = Minecraft.getInstance();
			PackRepository repo = client.getResourcePackRepository();
			boolean wasSelected = repo.getSelectedIds().contains(PACK);
			repo.reload();
			if (any) repo.addPack(PACK);
			else repo.removePack(PACK);
			client.options.updateResourcePacks(repo);
			// war das Paket schon aktiv, ändert sich die Liste nicht - dann selbst neu laden
			if (wasSelected && any) client.reloadResourcePacks();
			problem = "";
		} catch (IOException | RuntimeException e) {
			problem = "Skin ging nicht: " + e.getMessage();
			System.err.println("[Timbim Essentials] " + problem);
		}
	}

	/** Schreibt alle gewählten Farben ins Paket. Gibt false zurück, wenn alles Original ist. */
	private static boolean writePack() throws IOException {
		Path root = FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve("Timbim-Farben");
		Files.createDirectories(root);
		Files.writeString(root.resolve("pack.mcmeta"),
				"{\"pack\":{\"description\":\"Timbim Farben\",\"min_format\":88,\"max_format\":88}}",
				StandardCharsets.UTF_8);
		boolean any = false;
		for (int c = 0; c < CATEGORIES.length; c++) {
			int color = color(CATEGORIES[c]);
			for (String texture : TEXTURES[c]) {
				String path = "assets/minecraft/textures/" + texture + ".png";
				Path target = root.resolve(path);
				if (color == 0) {
					Files.deleteIfExists(target);
					continue;
				}
				try (InputStream in = Minecraft.class.getResourceAsStream("/" + path)) {
					if (in == null) throw new IOException("Textur fehlt: " + texture);
					BufferedImage image = ImageIO.read(in);
					Files.createDirectories(target.getParent());
					ImageIO.write(Recolor.apply(image, COLORS[color]), "png", target.toFile());
				}
				any = true;
			}
		}
		return any;
	}
}
