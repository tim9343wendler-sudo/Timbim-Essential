package de.timbim.essentials;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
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
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Skins: Die Original-Texturen werden nur umgefärbt (oder durch ein eigenes PNG ersetzt)
 * und als Ressourcenpaket "Timbim-Farben" gespeichert.
 */
public final class Skins {
	public static final String[] CATEGORIES = {"crystal", "pearl", "totem", "apple", "xp", "anchor", "obsidian",
			"glowstone", "web", "wind"};
	public static final String[] NAMES = {"Endkristalle", "Enderperlen", "Totems", "Goldäpfel", "XP-Flaschen",
			"Seelenanker", "Obsidian", "Glowstone", "Spinnennetze", "Windladungen"};
	/** Die erste Textur ist auch das Vorschaubild. */
	private static final String[][] TEXTURES = {
			{"item/end_crystal", "entity/end_crystal/end_crystal"},
			{"item/ender_pearl"},
			{"item/totem_of_undying"},
			{"item/golden_apple"},
			{"item/experience_bottle"},
			{"block/respawn_anchor_side0", "block/respawn_anchor_side1", "block/respawn_anchor_side2",
					"block/respawn_anchor_side3", "block/respawn_anchor_side4", "block/respawn_anchor_top",
					"block/respawn_anchor_top_off", "block/respawn_anchor_bottom"},
			{"block/obsidian"},
			{"block/glowstone"},
			{"block/cobweb"},
			{"item/wind_charge", "entity/projectiles/wind_charge"},
	};
	public static final String[] STYLES = {"Original", "Rubin", "Bernstein", "Gold", "Limette", "Jade", "Minze",
			"Eis", "Azur", "Kobalt", "Violett", "Orchidee", "Rosa", "Frost", "Silber", "Onyx", "Sonne", "Ozean",
			"Galaxie", "Regenbogen"};
	public static final int[][] COLORS = {{0x8A91A3}, {0xE8323A}, {0xFF8A1E}, {0xFFD624}, {0x9BE32D},
			{0x2FBF5B}, {0x4FE6B0}, {0x6FE3FF}, {0x2F9BFF}, {0x3D55E8}, {0x9B4DEB}, {0xD84BE0}, {0xFF6FB5},
			{0xEDF2F7}, {0x9AA4B2}, {0x34343E}, {0xFFE14D, 0xFF7A1F, 0xE8327A}, {0x5CF2D6, 0x2F7BFF, 0x2A2F9E},
			{0xFF5FD2, 0x7B4DEB, 0x25307A}, {0xFF4040, 0xFFB020, 0x50D850, 0x30B0FF, 0xA050F0}};
	/** Wert für "eigenes PNG". */
	public static final int CUSTOM = -1;
	private static final String PACK = "file/Timbim-Farben";
	private static final String LOW_FIRE = "timbim_essentials:lowfire";
	private static final Map<String, Preview> PREVIEWS = new HashMap<>();

	public record Preview(Identifier texture, int width, int height) {
	}

	/** Fehlermeldung für das Menü, leer wenn alles klappt. */
	public static String problem = "";

	public static void register() {
		ModContainer mod = FabricLoader.getInstance().getModContainer("timbim_essentials").orElseThrow();
		ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("timbim_essentials", "lowfire"), mod,
				Component.literal("Timbim kleines Bodenfeuer"), PackActivationType.NORMAL);
		// Paket beim Start neu schreiben, damit alte Farben die Korrektur bekommen
		if (chosenCount() > 0) {
			try {
				writePack();
			} catch (IOException | RuntimeException e) {
				System.err.println("[Timbim Essentials] Farbpaket: " + e);
			}
		}
	}

	public static int style(String category) {
		int style = Config.data.skinColors.getOrDefault(category, 0);
		return style >= COLORS.length || style < CUSTOM ? 0 : style;
	}

	public static int chosenCount() {
		int count = 0;
		for (String category : CATEGORIES) if (style(category) != 0) count++;
		return count;
	}

	private static Path customFile(String category) {
		return FabricLoader.getInstance().getConfigDir().resolve("timbim_skins").resolve(category + ".png");
	}

	public static boolean hasCustom(String category) {
		return Files.exists(customFile(category));
	}

	/** Übernimmt ein reingezogenes PNG für eine Kategorie und wählt es aus. */
	public static void importPng(int c, Path file) {
		try {
			if (!file.getFileName().toString().toLowerCase().endsWith(".png")) throw new IOException("nur PNG-Dateien");
			BufferedImage image = ImageIO.read(file.toFile());
			if (image == null || image.getWidth() > 1024 || image.getHeight() > 8192) {
				throw new IOException("Bild nicht lesbar oder zu groß");
			}
			Path target = customFile(CATEGORIES[c]);
			Files.createDirectories(target.getParent());
			Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
			PREVIEWS.remove(c + ":" + CUSTOM);
			Config.data.skinColors.put(CATEGORIES[c], CUSTOM);
			apply();
		} catch (IOException | RuntimeException e) {
			problem = "PNG ging nicht: " + e.getMessage();
		}
	}

	private static BufferedImage original(String path) throws IOException {
		try (InputStream in = Minecraft.class.getResourceAsStream("/" + path)) {
			if (in == null) throw new IOException("Textur fehlt: " + path);
			return ImageIO.read(in);
		}
	}

	private static String path(String texture) {
		return "assets/minecraft/textures/" + texture + ".png";
	}

	/** Alle Anker richten sich nach dem leeren Anker, sonst wird er beim Laden dunkel. */
	private static String reference(int c, int i) {
		if (!CATEGORIES[c].equals("anchor")) return path(TEXTURES[c][i]);
		if (i < 5) return path("block/respawn_anchor_side0");
		return path(TEXTURES[c][i].equals("block/respawn_anchor_bottom") ? TEXTURES[c][i]
				: "block/respawn_anchor_top_off");
	}

	/** Kleines Vorschaubild für die Karten, wird nur einmal erzeugt. */
	public static Preview preview(int c, int style) {
		String key = c + ":" + style;
		if (PREVIEWS.containsKey(key)) return PREVIEWS.get(key);
		Preview preview = null;
		try {
			BufferedImage image = style == CUSTOM ? ImageIO.read(customFile(CATEGORIES[c]).toFile())
					: original(path(TEXTURES[c][0]));
			if (style > 0) image = Recolor.apply(image, COLORS[style]);
			// bei Animationen nur das erste Bild zeigen
			int width = image.getWidth();
			int height = Math.min(image.getHeight(), width);
			NativeImage pixels = new NativeImage(width, height, false);
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) pixels.setPixel(x, y, image.getRGB(x, y));
			}
			Identifier id = Identifier.fromNamespaceAndPath("timbim_essentials",
					"preview/" + CATEGORIES[c] + "_" + (style + 1));
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, pixels));
			preview = new Preview(id, width, height);
		} catch (IOException | RuntimeException e) {
			System.err.println("[Timbim Essentials] Vorschau: " + e);
		}
		PREVIEWS.put(key, preview);
		return preview;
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

	public static void select(int c, int style) {
		if (style(CATEGORIES[c]) == style) return;
		if (style == 0) Config.data.skinColors.remove(CATEGORIES[c]);
		else Config.data.skinColors.put(CATEGORIES[c], style);
		apply();
	}

	public static void resetAll() {
		if (chosenCount() == 0) return;
		Config.data.skinColors.clear();
		apply();
	}

	/** Schreibt das Paket neu und lädt die Texturen. */
	public static void apply() {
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

	private static boolean writePack() throws IOException {
		Path root = FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve("Timbim-Farben");
		Files.createDirectories(root);
		Files.writeString(root.resolve("pack.mcmeta"),
				"{\"pack\":{\"description\":\"Timbim Farben\",\"min_format\":88,\"max_format\":88}}",
				StandardCharsets.UTF_8);
		boolean any = false;
		for (int c = 0; c < CATEGORIES.length; c++) {
			int style = style(CATEGORIES[c]);
			BufferedImage custom = null;
			if (style == CUSTOM && hasCustom(CATEGORIES[c])) custom = ImageIO.read(customFile(CATEGORIES[c]).toFile());
			for (int i = 0; i < TEXTURES[c].length; i++) {
				String path = path(TEXTURES[c][i]);
				Path target = root.resolve(path);
				Path meta = root.resolve(path + ".mcmeta");
				Files.deleteIfExists(target);
				Files.deleteIfExists(meta);
				if (style == 0 || (style == CUSTOM && custom == null)) continue;
				BufferedImage image;
				if (style == CUSTOM) {
					// ein 2:1-Bild gehört zum Kristall in der Welt, sonst ist es das Item
					boolean wide = custom.getWidth() == custom.getHeight() * 2;
					if (CATEGORIES[c].equals("crystal") ? (i == 1) != wide
							: CATEGORIES[c].equals("anchor") ? i > 4 : i > 0) continue;
					image = custom;
				} else {
					image = Recolor.apply(original(path), COLORS[style], original(reference(c, i)));
				}
				Files.createDirectories(target.getParent());
				ImageIO.write(image, "png", target.toFile());
				// Animationen brauchen ihre Beschreibung im selben Paket
				try (InputStream in = Minecraft.class.getResourceAsStream("/" + path + ".mcmeta")) {
					if (in != null && style != CUSTOM) Files.copy(in, meta);
				}
				any = true;
			}
		}
		return any;
	}
}
