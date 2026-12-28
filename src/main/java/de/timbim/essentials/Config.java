package de.timbim.essentials;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Alle Einstellungen, gespeichert in config/timbim_essentials.json. */
public final class Config {
	public static class Data {
		public boolean fullbright = false;
		public boolean dropProtection = true;
		public Set<String> protectedItems = new HashSet<>();
		public float handScale = 1.0f;
		public float hotbarScale = 1.0f;
		public float totemHandScale = 1.0f;
		public float totemHotbarScale = 1.0f;
		public Map<String, Float> itemScales = new HashMap<>();
		public int theme = 0;
		public boolean particles = true;
		public boolean explosions = true;
		/** Klickeffekt: 0 keiner, 1 Ring, 2 Funken, 3 Sterne, 4 Herzen, 5 Schnee. */
		public int clickEffect = 1;
		/** Größe aller Items, die auf dem Boden liegen. */
		public float droppedScale = 1.0f;
		/** Größe der ausgesuchten Wunsch-Items auf dem Boden. */
		public float wantedScale = 2.0f;
		public Set<String> wantedItems = new HashSet<>();
		/** Farbe je Skin-Kategorie; fehlt der Eintrag, gilt das Original. */
		public Map<String, Integer> skinColors = new HashMap<>();
		public boolean fps = false;
		public boolean enemyPing = false;
		/** Welche HUD-Anzeigen an sind. */
		public Set<String> hud = new HashSet<>();
		public int hudCorner = 0;
		public float hudScale = 1.0f;
		public int deathEffect = 0;
		public boolean animation = true;
		public int animationMs = 220;
		public float glass = 0.86f;
		public boolean blur = false;
		public boolean smoothScroll = true;
		public boolean clickSoundOn = true;
		public int clickSound = 0;
		/** Stand der Einstellungen, für einmalige Umstellungen nach Updates. */
		public int version = 0;
		/** Eigene Plätze der Anzeigen: Anteil 0..1 von Breite und Höhe. */
		public Map<String, float[]> hudPos = new HashMap<>();
		public float clickVolume = 0.4f;
		public boolean scrollSoundOn = true;
		public int scrollSound = 1;
		public float scrollVolume = 0.25f;
		public boolean soundInGame = false;
		public boolean soundOtherMenus = false;
		public boolean soundRightClick = true;
		public Set<String> favorites = new HashSet<>();
		/** Gespeicherte Skin-Auswahl je Profil. */
		public Map<String, Map<String, Integer>> profiles = new HashMap<>();
	}

	public static Data data = new Data();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("timbim_essentials.json");
	}

	public static void load() {
		try {
			if (Files.exists(file())) {
				Data loaded = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
				if (loaded != null) data = loaded;
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Timbim Essentials] Einstellungen nicht lesbar: " + e);
		}
		if (data.protectedItems == null) data.protectedItems = new HashSet<>();
		if (data.itemScales == null) data.itemScales = new HashMap<>();
		if (data.wantedItems == null) data.wantedItems = new HashSet<>();
		if (data.skinColors == null) data.skinColors = new HashMap<>();
		if (data.hud == null) data.hud = new HashSet<>();
		if (data.favorites == null) data.favorites = new HashSet<>();
		if (data.profiles == null) data.profiles = new HashMap<>();
		if (data.hudPos == null) data.hudPos = new HashMap<>();
		if (data.version < 7) {
			// Klangschale ist raus, Weichzeichnen aus für mehr Leistung
			if (data.clickSound == 5) data.clickSound = 0;
			if (data.scrollSound == 5) data.scrollSound = 1;
			data.blur = false;
			data.version = 7;
		}
	}

	public static void save() {
		try {
			Files.writeString(file(), GSON.toJson(data), StandardCharsets.UTF_8);
		} catch (IOException e) {
			System.err.println("[Timbim Essentials] Speichern fehlgeschlagen: " + e);
		}
	}

	public static String id(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	public static boolean isProtected(ItemStack stack) {
		return data.dropProtection && !stack.isEmpty() && data.protectedItems.contains(id(stack));
	}

	public static float handScale(ItemStack stack) {
		return scale(stack, stack.getItem() == Items.TOTEM_OF_UNDYING ? data.totemHandScale : data.handScale);
	}

	public static float hotbarScale(ItemStack stack) {
		return scale(stack, stack.getItem() == Items.TOTEM_OF_UNDYING ? data.totemHotbarScale : data.hotbarScale);
	}

	public static float droppedScale(ItemStack stack) {
		if (stack.isEmpty()) return 1.0f;
		if (data.wantedItems.isEmpty()) return data.droppedScale;
		return data.wantedItems.contains(id(stack)) ? data.wantedScale : data.droppedScale;
	}

	/** Allgemeine Größe mal die Größe, die für genau dieses Item eingestellt ist. */
	private static float scale(ItemStack stack, float base) {
		if (data.itemScales.isEmpty()) return base;
		return base * data.itemScales.getOrDefault(id(stack), 1.0f);
	}
}
