package de.timbim.essentials;

import de.timbim.essentials.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Das Menü: Titel oben, links die Kategorien, rechts die Einstellungen. */
public class TimbimScreen extends Screen {
	private static final int W = 660;
	private static final int H = 390;
	/** Bereich rechts neben der Leiste. */
	private static final float CX = 140, CY = 52, CW = 506, CH = 326;
	private static final int TEXT = 0xFFF4F6FB;
	private static final int MUTED = 0xFF8E96A8;
	private static final int CARD = 0x14FFFFFF;
	private static final int CARD_HOVER = 0x26FFFFFF;
	private static final int LINE = 0x1CFFFFFF;
	private static final int DARK = 0xFF10131A;
	private static final String[] TABS = {"Mods", "HUD", "Skins", "Drop-Schutz", "Größe", "Themen", "Sounds"};
	private static final String[] EFFECTS = {"Keiner", "Ring", "Funken", "Sterne", "Herzen", "Schnee"};

	private static int tab = 0;
	private static int category = 0;
	private static boolean favoritesOnly = false;
	private static boolean groundSizes = false;
	private static int profile = 0;

	/** Ein anklickbarer Bereich; wird bei jedem Bild neu aufgebaut. */
	private record Zone(float x, float y, float w, float h, Consumer<Float> action, Runnable rightClick,
			boolean slider) {
		boolean contains(float mx, float my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record Ripple(float x, float y, long start) {
	}

	private record SearchItem(ItemStack stack, String id, String name) {
	}

	private final List<Zone> zones = new ArrayList<>();
	private final List<Ripple> ripples = new ArrayList<>();
	private final List<SearchItem> allItems = new ArrayList<>();
	private final Map<String, Float> animations = new HashMap<>();
	private Zone dragging;
	private EditBox search;
	private Ui ui;
	private int scrollTarget = 0;
	private float scroll = 0;
	private long opened;
	private long tabOpened;
	private long lastFrame;
	private float delta;
	private float mouseX, mouseY;
	private float unit = 1, originX, originY;
	private double guiScale = 1;
	private String message = "";

	public TimbimScreen() {
		super(Component.literal("Timbim Essentials"));
	}

	@Override
	protected void init() {
		if (opened == 0) {
			opened = System.currentTimeMillis();
			tabOpened = opened;
		}
		String query = search == null ? "" : search.getValue();
		// unsichtbares Eingabefeld außerhalb des Bildes, gezeichnet wird selbst
		search = new EditBox(font, -1000, -1000, 200, 16, Component.literal("Item suchen"));
		search.setValue(query);
		search.setResponder(value -> {
			scrollTarget = 0;
			scroll = 0;
		});
		addWidget(search);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
		if (Config.data.blur) super.extractBackground(g, mx, my, a);
		g.fill(0, 0, width, height, 0x66050609);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		long now = System.currentTimeMillis();
		delta = lastFrame == 0 ? 16 : Math.min(100, now - lastFrame);
		lastFrame = now;

		guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		float screenW = (float) (width * guiScale);
		float screenH = (float) (height * guiScale);
		unit = Math.min(screenW * 0.96f / W, screenH * 0.94f / H);
		float open = 1;
		if (Config.data.animation) {
			float t = Math.min(1, (now - opened) / (float) Math.max(1, Config.data.animationMs));
			open = 1 - (1 - t) * (1 - t) * (1 - t);
			unit *= 0.92f + 0.08f * open;
		}
		originX = (screenW - W * unit) / 2;
		originY = (screenH - H * unit) / 2 + (1 - open) * 40;
		mouseX = (float) (mx * guiScale - originX) / unit;
		mouseY = (float) (my * guiScale - originY) / unit;

		if (Config.data.smoothScroll) scroll += (scrollTarget - scroll) * Math.min(1, delta / 70);
		else scroll = scrollTarget;
		if (Math.abs(scroll - scrollTarget) < 0.02f) scroll = scrollTarget;

		zones.clear();
		if (searching() && getFocused() != search) setFocused(search);

		ui = new Ui(g, guiScale, unit, originX, originY);
		drawFrame();
		switch (tab) {
			case 0 -> drawMods();
			case 1 -> drawHud();
			case 2 -> drawSkins();
			case 3 -> drawProtection();
			case 4 -> drawSizes();
			case 5 -> drawThemes();
			default -> drawSounds();
		}
		drawRipples();
		ui.end();
	}

	private static int accent() {
		return Theme.current().accent();
	}

	private static int second() {
		return Theme.current().second();
	}

	/** Versatz für Karten, die beim Öffnen eines Reiters nacheinander reinrutschen. */
	private float slide(int index) {
		if (!Config.data.animation) return 0;
		float t = Math.max(0, Math.min(1, (System.currentTimeMillis() - tabOpened - index * 28L) / 240f));
		return (1 - t) * (1 - t) * (1 - t) * 12;
	}

	private static int alpha(int color, int alpha) {
		return alpha << 24 | (color & 0xFFFFFF);
	}

	private static int mix(int from, int to, float t) {
		int result = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = from >>> shift & 255;
			int b = to >>> shift & 255;
			result |= Math.round(a + (b - a) * t) << shift;
		}
		return result;
	}

	/** Gleitet weich zwischen 0 und 1, z. B. beim Drüberfahren mit der Maus. */
	private float anim(String key, boolean on) {
		float value = animations.getOrDefault(key, on ? 1f : 0f);
		value += ((on ? 1 : 0) - value) * Math.min(1, delta / 80);
		animations.put(key, value);
		return value;
	}

	private boolean over(float x, float y, float w, float h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private void zone(float x, float y, float w, float h, Runnable action) {
		zones.add(new Zone(x, y, w, h, mx -> action.run(), null, false));
	}

	private void drawFrame() {
		Theme theme = Theme.current();
		int glass = Math.round(Config.data.glass * 255);
		double time = System.currentTimeMillis() / 1000.0;
		// Leuchten rund um das Fenster
		ui.glow(70 + (float) Math.sin(time * 0.6) * 30, 40, 250, alpha(accent(), 70));
		ui.glow(W - 70 - (float) Math.sin(time * 0.5) * 30, H - 30, 250, alpha(second(), 70));
		ui.gradient(-1.5f, -1.5f, W + 3, H + 3, 19, accent(), second());
		ui.round(0, 0, W, H, 18, alpha(mix(0xFF07080D, theme.background() | 0xFF000000, 0.25f), Math.max(glass, 190)));

		// Polarlicht im Hintergrund
		ui.glow(170 + (float) Math.sin(time * 0.35) * 70, 120 + (float) Math.cos(time * 0.45) * 40, 120,
				alpha(accent(), 34));
		ui.glow(480 + (float) Math.cos(time * 0.3) * 80, 270 + (float) Math.sin(time * 0.4) * 40, 118,
				alpha(second(), 34));
		ui.glow(360 + (float) Math.sin(time * 0.25) * 130, 140, 100, alpha(mix(accent(), second(), 0.5f), 20));
		// aufsteigende Lichtpunkte
		for (int i = 0; i < 28; i++) {
			float speed = 7 + i % 5 * 3;
			float py = H - 8 - (float) ((time * speed + i * 53.0) % (H - 16));
			float px = 12 + (i * 97 % (W - 24)) + (float) Math.sin(time * 0.8 + i) * 6;
			float fade = (float) Math.sin(Math.PI * (py - 8) / (H - 16));
			float size = 1.2f + i % 3 * 0.6f;
			ui.round(px, py, size, size, size / 2, alpha(i % 2 == 0 ? accent() : second(), Math.round(110 * fade)));
		}

		// Kopfzeile: Titel oben in der Mitte
		String title = "TIMBIM ESSENTIALS";
		float tw = ui.width(title, 18, true);
		ui.glow(W / 2f, 22, 62, alpha(mix(accent(), second(), 0.5f), 75));
		ui.shine(title, W / 2f - tw / 2, 16, 18, accent(), second(), (float) (time % 3.2 / 1.6) - 0.3f);
		ui.beam(40, 43, W - 80, 1.4f, accent(), second());
		float hover = anim("close", over(W - 36, 11, 24, 24));
		ui.round(W - 36, 11, 24, 24, 12, mix(CARD, 0xD0FF4D6A, hover));
		ui.centered("×", W - 24, 16.5f, 13, false, TEXT);
		zone(W - 36, 11, 24, 24, this::onClose);

		// Leiste links
		ui.round(8, 50, 118, H - 58, 13, 0x66000000);
		float marker = animations.getOrDefault("tab", (float) tab);
		marker += (tab - marker) * Math.min(1, delta / 70);
		animations.put("tab", marker);
		ui.glow(67, 72 + marker * 36, 58, alpha(accent(), 80));
		ui.gradient(14, 56 + marker * 36, 106, 31, 10, accent(), second());
		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			float y = 56 + i * 36;
			float h = anim("tab" + i, over(14, y, 106, 31) && tab != i);
			if (h > 0.02f) ui.round(14, y, 106, 31, 10, mix(0x00FFFFFF, CARD_HOVER, h));
			boolean active = tab == i;
			ui.icon(i, 23 + h * 3, y + 8, 15, active ? DARK : mix(MUTED, accent(), h));
			ui.text(TABS[i], 45 + h * 3, y + 12, 9, true, active ? DARK : mix(MUTED, TEXT, h));
			zone(14, y, 106, 31, () -> openTab(index));
		}
		ui.centered("Version 7.0", 67, H - 20, 7, false, 0x70FFFFFF);
	}

	private void openTab(int index) {
		if (tab != index) tabOpened = System.currentTimeMillis();
		tab = index;
		resetScroll();
		search.setValue("");
		message = "";
		setFocused(null);
	}

	private void resetScroll() {
		scrollTarget = 0;
		scroll = 0;
	}

	private boolean searching() {
		return tab == 3 || tab == 4 && groundSizes;
	}

	// ---------------------------------------------------------------- Bausteine

	private void heading(String title, float x, float y) {
		ui.gradient(x, y - 1, 4, 13, 2, accent(), second());
		ui.text(title, x + 11, y, 13, true, TEXT);
	}

	private void toggle(String key, float x, float y, boolean on) {
		float t = anim("toggle" + key, on);
		if (t > 0.05f) ui.glow(x + 14, y + 7.5f, 21, alpha(accent(), Math.round(100 * t)));
		ui.gradient(x, y, 28, 15, 7.5f, mix(0xFF2C3040, accent(), t), mix(0xFF2C3040, second(), t));
		ui.round(x + 2 + t * 13, y + 2, 11, 11, 5.5f, mix(0xFFAEB4C4, 0xFFFFFFFF, t));
	}

	/** Karte mit Verlaufsrand; an = farbig, aus = schlicht. */
	private void panel(String key, float x, float y, float w, float h, float on) {
		float hover = anim("panel" + key, over(x, y, w, h));
		float lift = hover * 1.5f;
		int edgeLeft = mix(mix(LINE, 0x50FFFFFF, hover), accent(), on);
		int edgeRight = mix(mix(LINE, 0x50FFFFFF, hover), second(), on);
		ui.gradient(x - 0.8f, y - 0.8f - lift, w + 1.6f, h + 1.6f, 11.5f, edgeLeft, edgeRight);
		int base = mix(0xF0121420, 0xF01C1F30, hover);
		ui.gradient(x, y - lift, w, h, 11, mix(base, 0xF0000000 | accent() & 0xFFFFFF, on * 0.16f),
				mix(base, 0xF0000000 | second() & 0xFFFFFF, on * 0.06f));
	}

	private void switchCard(String name, float x, float y, float w, float h, boolean on, Runnable action) {
		panel(name, x, y, w, h, anim("on" + name, on));
		ui.text(ui.cut(name, w - 50, 9, true), x + 10, y + h / 2 - 3.5f, 9, true, on ? TEXT : 0xFFB6BCCD);
		toggle(name, x + w - 37, y + h / 2 - 7.5f, on);
		zone(x, y, w, h, action);
	}

	private void chip(String label, float x, float y, float w, boolean active, Runnable action) {
		float hover = anim("chip" + label + x, over(x, y, w, 20));
		if (active) {
			ui.glow(x + w / 2, y + 10, Math.min(30, w / 2 + 6), alpha(accent(), 90));
			ui.gradient(x, y, w, 20, 10, accent(), second());
		} else {
			ui.round(x, y, w, 20, 10, mix(CARD, CARD_HOVER, hover));
		}
		ui.centered(label, x + w / 2, y + 7, 8.5f, active, active ? DARK : TEXT);
		zone(x, y, w, 20, action);
	}

	/** Auswahl mit Pfeilen: < Wert > */
	private void stepper(float x, float y, float w, String value, Consumer<Integer> change) {
		ui.round(x, y, w, 22, 8, 0x50000000);
		ui.outline(x, y, w, 22, 8, LINE);
		ui.centered("‹", x + 12, y + 6, 12, false, over(x, y, 24, 22) ? accent() : TEXT);
		ui.centered("›", x + w - 12, y + 6, 12, false, over(x + w - 24, y, 24, 22) ? accent() : TEXT);
		ui.centered(value, x + w / 2, y + 8, 8.5f, true, TEXT);
		zone(x, y, w / 2, 22, () -> change.accept(-1));
		zone(x + w / 2, y, w / 2, 22, () -> change.accept(1));
	}

	private void slider(String label, float x, float y, float w, float value, float min, float max, String shown,
			Consumer<Float> setter) {
		ui.text(label, x, y, 9, false, TEXT);
		ui.text(shown, x + w - ui.width(shown, 9, true), y, 9, true, accent());
		float progress = Math.max(0, Math.min(1, (value - min) / (max - min)));
		float knob = x + progress * w;
		ui.round(x, y + 16, w, 4, 2, 0xFF2E333F);
		ui.gradient(x, y + 16, Math.max(4, progress * w), 4, 2, accent(), second());
		ui.glow(knob, y + 18, 14, alpha(mix(accent(), second(), progress), 150));
		ui.round(knob - 6, y + 12, 12, 12, 6, 0xFFFFFFFF);
		ui.round(knob - 2.5f, y + 15.5f, 5, 5, 2.5f, mix(accent(), second(), progress));
		zones.add(new Zone(x - 6, y + 9, w + 12, 18, mx -> {
			float p = Math.max(0, Math.min(1, (mx - x) / w));
			// auf 5-%-Schritte runden
			setter.accept(Math.round((min + p * (max - min)) * 20) / 20.0f);
		}, null, true));
	}

	private static String percent(float value) {
		return Math.round(value * 100) + " %";
	}

	private void button(String label, float x, float y, float w, boolean primary, Runnable action) {
		float hover = anim("button" + label + x, over(x, y, w, 22));
		if (primary) {
			ui.gradient(x, y, w, 22, 11, mix(accent(), 0xFFFFFFFF, hover * 0.25f),
					mix(second(), 0xFFFFFFFF, hover * 0.25f));
		} else {
			ui.round(x, y, w, 22, 11, mix(CARD, CARD_HOVER, hover));
			ui.outline(x, y, w, 22, 11, mix(LINE, alpha(accent(), 200), hover));
		}
		ui.centered(label, x + w / 2, y + 8, 8.5f, true, primary ? DARK : TEXT);
		zone(x, y, w, 22, action);
	}

	private void searchBar(String placeholder, float x, float y, float w) {
		ui.round(x, y, w, 22, 8, 0x60000000);
		ui.outline(x, y, w, 22, 8, alpha(accent(), 90));
		String value = search.getValue();
		ui.text(value.isEmpty() ? placeholder : value, x + 10, y + 8, 8.5f, false, value.isEmpty() ? MUTED : TEXT);
		if (System.currentTimeMillis() / 500 % 2 == 0) {
			float cursor = x + 10 + (value.isEmpty() ? -2 : ui.width(value, 8.5f, false) + 1);
			ui.rect(cursor, y + 6, 0.8f, 10, TEXT);
		}
	}

	private void scrollBar(float x, float y, float h, int visible, int total) {
		if (total <= visible) return;
		float size = Math.max(16, h * visible / total);
		float offset = (h - size) * scroll / (total - visible);
		ui.round(x, y, 3, h, 1.5f, 0x18FFFFFF);
		ui.round(x, y + Math.max(0, Math.min(h - size, offset)), 3, size, 1.5f, alpha(accent(), 190));
	}

	private void limitScroll(int visible, int total) {
		int max = Math.max(0, total - visible);
		scrollTarget = Math.max(0, Math.min(scrollTarget, max));
		scroll = Math.max(0, Math.min(scroll, max));
	}

	// ---------------------------------------------------------------- Mods

	private void drawMods() {
		heading("Mods", CX, CY + 4);
		float w = (CW - 20) / 3;
		String[] names = {"Fullbright", "Partikel", "Explosionen", "Bodenfeuer klein", "FPS anzeigen",
				"Gegner-Ping"};
		boolean[] on = {Config.data.fullbright, Config.data.particles, Config.data.explosions, Skins.isLowFire(),
				Config.data.fps, Config.data.enemyPing};
		Runnable[] actions = {() -> Config.data.fullbright = !Config.data.fullbright,
				() -> Config.data.particles = !Config.data.particles,
				() -> Config.data.explosions = !Config.data.explosions,
				() -> Skins.setLowFire(!Skins.isLowFire()), () -> Config.data.fps = !Config.data.fps,
				() -> Config.data.enemyPing = !Config.data.enemyPing};
		for (int i = 0; i < names.length; i++) {
			modCard(i, names[i], CX + (i % 3) * (w + 10), CY + 28 + (i / 3) * 148 + slide(i), w, 138, on[i],
					actions[i]);
		}
	}

	private void modCard(int index, String name, float x, float y, float w, float h, boolean on, Runnable action) {
		float state = anim("on" + name, on);
		float hover = anim("mod" + index, over(x, y, w, h));
		panel(name, x, y, w, h, state);
		float cx = x + w / 2;
		float cy = y + 45 - hover * 3;
		float pulse = (float) Math.sin(System.currentTimeMillis() / 500.0 + index) * 0.5f + 0.5f;
		if (state > 0.05f) ui.glow(cx, cy, 40 + pulse * 3, alpha(mix(accent(), second(), 0.5f),
				Math.round(state * (105 + pulse * 40))));
		float size = 46 + hover * 4;
		ui.round(cx - size / 2, cy - size / 2, size, size, size / 2,
				mix(0xFF23263A, mix(accent(), second(), 0.5f), state));
		ui.icon(7 + index, cx - size * 0.29f, cy - size * 0.29f, size * 0.58f, mix(0xFF8F96AC, 0xFFFFFFFF, state));
		ui.centered(name, cx, y + 84, 10, true, on ? TEXT : 0xFFB6BCCD);
		ui.gradient(cx - 24, y + 108, 48, 17, 8.5f, mix(0x22FFFFFF, accent(), state),
				mix(0x22FFFFFF, second(), state));
		ui.centered(on ? "AN" : "AUS", cx, y + 113.5f, 8, true, on ? DARK : MUTED);
		zone(x, y, w, h, action);
	}

	// ---------------------------------------------------------------- HUD

	private void drawHud() {
		heading("HUD", CX, CY + 4);
		float w = (CW - 16) / 3;
		for (int i = 0; i < Hud.KEYS.length; i++) {
			String key = Hud.KEYS[i];
			switchCard(Hud.NAMES[i], CX + (i % 3) * (w + 8), CY + 26 + (i / 3) * 40 + slide(i / 3), w, 34,
					Config.data.hud.contains(key), () -> {
						if (!Config.data.hud.remove(key)) Config.data.hud.add(key);
					});
		}
		float y = CY + 196;
		ui.round(CX, y, CW, 72, 10, CARD);
		float col = (CW - 48) / 3;
		ui.text("Position", CX + 12, y + 14, 9, false, TEXT);
		stepper(CX + 12, y + 34, col, Hud.CORNERS[Math.floorMod(Config.data.hudCorner, 4)],
				step -> {
					Config.data.hudCorner = Math.floorMod(Config.data.hudCorner + step, 4);
					Config.data.hudPos.clear();
				});
		slider("Größe", CX + 24 + col, y + 14, col, Config.data.hudScale, 0.5f, 2.0f,
				percent(Config.data.hudScale), v -> Config.data.hudScale = v);
		ui.text("Todeseffekt", CX + 36 + col * 2, y + 14, 9, false, TEXT);
		stepper(CX + 36 + col * 2, y + 34, col,
				Hud.DEATH_EFFECTS[Math.floorMod(Config.data.deathEffect, Hud.DEATH_EFFECTS.length)],
				step -> Config.data.deathEffect = Math.floorMod(Config.data.deathEffect + step,
						Hud.DEATH_EFFECTS.length));
		button("Anzeigen frei verschieben", CX + CW / 2 - 90, CY + 280, 180, true,
				() -> Minecraft.getInstance().gui.setScreen(new HudEditorScreen()));
	}

	// ---------------------------------------------------------------- Skins

	/** Eine Karte im Skin-Raster; NEW_PNG ist die Karte zum Hinzufügen. */
	private static final int NEW_PNG = -2;

	private void drawSkins() {
		// Liste der zehn Sachen
		for (int i = 0; i < Skins.CATEGORIES.length; i++) {
			int index = i;
			float y = CY + i * 32;
			boolean active = category == i;
			float h = anim("skin" + i, over(CX, y, 124, 29));
			if (active) {
				ui.glow(CX + 62, y + 14.5f, 50, alpha(accent(), 70));
				ui.gradient(CX, y, 124, 29, 10, alpha(accent(), 150), alpha(second(), 60));
				ui.gradient(CX, y + 7, 3, 15, 1.5f, 0xFFFFFFFF, 0xFFFFFFFF);
			} else {
				ui.round(CX, y, 124, 29, 10, mix(0x0CFFFFFF, CARD_HOVER, h));
			}
			icon(i, Skins.style(Skins.CATEGORIES[i]), CX + 7, y + 6, 17);
			ui.text(ui.cut(Skins.NAMES[i], 82, 8.5f, active), CX + 30, y + 11, 8.5f, active, active ? TEXT : 0xFFC3C9D6);
			int style = Skins.style(Skins.CATEGORIES[i]);
			if (style != 0) {
				int dot = style == Skins.CUSTOM ? 0xFFFFFFFF : 0xFF000000 | Skins.COLORS[style][0];
				ui.round(CX + 114, y + 11.5f, 6, 6, 3, dot);
			}
			zone(CX, y, 124, 29, () -> {
				category = index;
				resetScroll();
			});
		}

		float gx = CX + 134;
		float gw = CW - 134;
		String key = Skins.CATEGORIES[category];
		heading(Skins.NAMES[category], gx, CY + 4);
		chip("Alle", gx + gw - 122, CY, 46, !favoritesOnly, () -> {
			favoritesOnly = false;
			resetScroll();
		});
		chip("Favoriten", gx + gw - 72, CY, 72, favoritesOnly, () -> {
			favoritesOnly = true;
			resetScroll();
		});

		List<Integer> styles = new ArrayList<>();
		for (int s = 0; s < Skins.STYLES.length; s++) {
			if (!favoritesOnly || Config.data.favorites.contains(key + ":" + s)) styles.add(s);
		}
		if (!favoritesOnly) {
			if (Skins.hasCustom(key)) styles.add(Skins.CUSTOM);
			styles.add(NEW_PNG);
		}

		int columns = 4;
		float cw = (gw - 8 - (columns - 1) * 7) / columns;
		float ch = 82;
		int rows = (styles.size() + columns - 1) / columns;
		limitScroll(3, rows);
		int first = (int) Math.floor(scroll);
		float shift = (scroll - first) * (ch + 7);
		float top = CY + 28;
		for (int row = first; row <= first + 3 && row < rows; row++) {
			float y = top + (row - first) * (ch + 7) - shift;
			// halb sichtbare Reihen werden weggelassen, damit nichts überlappt
			if (y < top - 14 || y + ch > CY + 300) continue;
			for (int column = 0; column < columns && row * columns + column < styles.size(); column++) {
				card(styles.get(row * columns + column), gx + column * (cw + 7), y + slide(column), cw, ch);
			}
		}
		scrollBar(gx + gw - 3, top, 260, 3, rows);

		String info = !Skins.problem.isEmpty() ? Skins.problem
				: favoritesOnly && styles.isEmpty() ? "Rechtsklick auf eine Karte macht sie zum Favoriten"
				: "Rechtsklick = Favorit";
		ui.text(ui.cut(info, 170, 7.5f, false), gx, CY + CH - 14, 7.5f, false,
				Skins.problem.isEmpty() ? MUTED : 0xFFFF7A7E);
		button("Zurücksetzen", gx + gw - 176, CY + CH - 22, 84, false, () -> Skins.select(category, 0));
		button("Alle zurück", gx + gw - 86, CY + CH - 22, 86, false, Skins::resetAll);
	}

	private void card(int style, float x, float y, float w, float h) {
		boolean over = over(x, y, w, h);
		float hover = anim("style" + category + ":" + style, over);
		float lift = hover * 2;
		if (style == NEW_PNG) {
			ui.round(x, y, w, h, 10, mix(0x08FFFFFF, CARD, hover));
			ui.outline(x, y, w, h, 10, alpha(accent(), 110));
			ui.centered("+", x + w / 2, y + 16, 22, false, accent());
			ui.centered("PNG reinziehen", x + w / 2, y + 48, 7.5f, true, TEXT);
			ui.centered("oder klicken", x + w / 2, y + 61, 7, false, MUTED);
			zone(x, y, w, h, this::openSkinFolder);
			return;
		}
		String key = Skins.CATEGORIES[category];
		boolean selected = Skins.style(key) == style;
		int tint = style == Skins.CUSTOM ? accent() : 0xFF000000 | Skins.COLORS[style][0];
		int quiet = mix(LINE, alpha(tint, 190), hover);
		ui.gradient(x - 1, y - 1 - lift, w + 2, h + 2, 12, selected ? accent() : quiet, selected ? second() : quiet);
		int base = mix(0xF0121420, 0xF01C1F30, hover);
		ui.round(x, y - lift, w, h, 11, mix(base, 0xF0000000 | tint & 0xFFFFFF, selected ? 0.18f : 0.07f));
		ui.glow(x + w / 2, y + 30 - lift, 30, alpha(tint, 90 + Math.round(hover * 90)));
		float size = 36 + hover * 4;
		float bob = over ? (float) Math.sin(System.currentTimeMillis() / 260.0) * 1.5f : 0;
		icon(category, style, x + w / 2 - size / 2, y + 30 - size / 2 - lift + bob, size);
		String name = style == Skins.CUSTOM ? "Eigenes" : Skins.STYLES[style];
		ui.centered(name, x + w / 2, y + h - 17 - lift, 8.5f, selected, TEXT);
		if (selected) {
			ui.gradient(x + w - 17, y + 5 - lift, 12, 12, 6, accent(), second());
			ui.centered("✓", x + w - 11, y + 8 - lift, 7.5f, true, DARK);
		}
		boolean favorite = Config.data.favorites.contains(key + ":" + style);
		if (favorite) ui.text("★", x + 7, y + 7 - lift, 9, false, 0xFFFFD34D);
		int c = category;
		zones.add(new Zone(x, y, w, h, mx -> Skins.select(c, style), () -> {
			String id = key + ":" + style;
			if (style >= 0 && !Config.data.favorites.remove(id)) Config.data.favorites.add(id);
		}, false));
	}

	/** Vorschaubild; Blöcke als kleiner Würfel. */
	private void icon(int c, int style, float x, float y, float size) {
		Skins.Preview preview = Skins.preview(c, style);
		if (preview == null) return;
		String key = Skins.CATEGORIES[c];
		if (key.equals("obsidian") || key.equals("glowstone") || key.equals("anchor")) {
			float half = size * 0.46f;
			float quarter = half / 2;
			float side = size * 0.5f;
			float mid = x + size / 2;
			Identifier t = preview.texture();
			int tw = preview.width(), th = preview.height();
			// oben, links, rechts
			ui.face(t, mid - half, y + quarter, half, -quarter, half, quarter, tw, th, 0xFFFFFFFF);
			ui.face(t, mid - half, y + quarter, half, quarter, 0, side, tw, th, 0xFFB4B4B4);
			ui.face(t, mid, y + half, half, -quarter, 0, side, tw, th, 0xFF808080);
		} else {
			ui.image(preview.texture(), x, y, size, size, preview.width(), preview.height(), 0xFFFFFFFF);
		}
	}

	private Path skinFolder() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("timbim_skins");
	}

	/** Öffnet den Ordner für eigene Bilder; die Datei heißt wie die Kategorie. */
	private void openSkinFolder() {
		try {
			java.nio.file.Files.createDirectories(skinFolder());
			String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
			String command = os.startsWith("windows") ? "explorer.exe" : os.startsWith("mac") ? "open" : "xdg-open";
			new ProcessBuilder(command, skinFolder().toString()).start();
			Skins.problem = "";
		} catch (java.io.IOException e) {
			Skins.problem = "Ordner ging nicht auf, zieh das PNG ins Fenster";
		}
	}

	/** Minecraft ruft das auf, wenn man Dateien ins Fenster zieht. */
	public void onFilesDrop(List<Path> files) {
		if (tab == 2 && !files.isEmpty()) Skins.importPng(category, files.get(0));
	}

	// ---------------------------------------------------------------- Drop-Schutz

	private void loadItems() {
		if (!allItems.isEmpty()) return;
		for (Item item : BuiltInRegistries.ITEM) {
			if (item == Items.AIR) continue;
			ItemStack stack = new ItemStack(item);
			allItems.add(new SearchItem(stack, Config.id(stack), stack.getHoverName().getString()));
		}
	}

	private void drawProtection() {
		heading("Drop-Schutz", CX, CY + 4);
		toggle("protection", CX + CW - 28, CY + 2, Config.data.dropProtection);
		zone(CX + CW - 34, CY, 34, 20, () -> Config.data.dropProtection = !Config.data.dropProtection);
		searchBar("Item suchen…", CX, CY + 26, CW);
		itemGrid(CY + 56, 8, Config.data.protectedItems, CY + CH - 14, "geschützt",
				"Anklicken = schützen / freigeben", CW - 140);
		button("Alle freigeben (" + Config.data.protectedItems.size() + ")", CX + CW - 130, CY + CH - 22, 130, false,
				() -> Config.data.protectedItems.clear());
	}

	/** Raster aller Items mit Suche; ein Klick wählt ein Item aus oder ab. */
	private void itemGrid(float top, int rows, Set<String> selected, float infoY, String marked, String hint,
			float infoWidth) {
		loadItems();
		String needle = search.getValue().toLowerCase(Locale.ROOT).trim();
		List<SearchItem> found = new ArrayList<>();
		for (SearchItem item : allItems) {
			if (needle.isEmpty() || item.name().toLowerCase(Locale.ROOT).contains(needle) || item.id().contains(needle)) {
				found.add(item);
			}
		}
		// ohne Suchbegriff stehen die ausgewählten Items vorne
		if (needle.isEmpty()) {
			found.sort((a, b) -> Boolean.compare(!selected.contains(a.id()), !selected.contains(b.id())));
		}
		int columns = 17;
		float step = (CW - 8) / columns;
		int total = (found.size() + columns - 1) / columns;
		limitScroll(rows, total);
		int first = Math.round(scroll);
		SearchItem hovered = null;
		for (int i = 0; i < rows * columns; i++) {
			int index = first * columns + i;
			if (index >= found.size()) break;
			SearchItem item = found.get(index);
			float x = CX + (i % columns) * step;
			float y = top + (i / columns) * step;
			boolean chosen = selected.contains(item.id());
			boolean hover = over(x, y, step - 2, step - 2);
			ui.round(x, y, step - 2, step - 2, 7, chosen ? alpha(accent(), 90) : hover ? CARD_HOVER : CARD);
			if (chosen) ui.outline(x, y, step - 2, step - 2, 7, accent());
			float size = hover ? 20 : 17;
			ui.item(item.stack(), x + (step - 2 - size) / 2, y + (step - 2 - size) / 2, size);
			if (hover) hovered = item;
			zone(x, y, step - 2, step - 2, () -> {
				if (!selected.remove(item.id())) selected.add(item.id());
			});
		}
		scrollBar(CX + CW - 3, top, rows * step - 2, rows, total);
		String info = hovered != null
				? hovered.name() + (selected.contains(hovered.id()) ? " (" + marked + ")" : "")
				: found.isEmpty() ? "Nichts gefunden" : hint;
		ui.text(ui.cut(info, infoWidth, 8.5f, false), CX, infoY, 8.5f, false, hovered != null ? TEXT : MUTED);
	}

	// ---------------------------------------------------------------- Größe

	private void drawSizes() {
		heading("Größe", CX, CY + 4);
		chip("Hand & Hotbar", CX + CW - 200, CY, 96, !groundSizes, () -> switchSizes(false));
		chip("Auf dem Boden", CX + CW - 100, CY, 100, groundSizes, () -> switchSizes(true));
		if (groundSizes) {
			float w = (CW - 20) / 2;
			slider("Alle gedroppten Items", CX, CY + 32, w, Config.data.droppedScale, 0.5f, 3.0f,
					percent(Config.data.droppedScale), v -> Config.data.droppedScale = v);
			slider("Meine Wunsch-Items", CX + w + 20, CY + 32, w, Config.data.wantedScale, 0.5f, 5.0f,
					percent(Config.data.wantedScale), v -> Config.data.wantedScale = v);
			searchBar("Wunsch-Item suchen…", CX, CY + 66, CW);
			itemGrid(CY + 96, 7, Config.data.wantedItems, CY + CH - 10, "Wunsch-Item",
					"Wunsch-Items anklicken", CW);
			return;
		}
		ui.round(CX, CY + 28, CW, 230, 10, 0xB0121420);
		float x = CX + 16;
		float w = CW - 32;
		slider("Items in der Hand", x, CY + 42, w, Config.data.handScale, 0.1f, 2.0f,
				percent(Config.data.handScale), v -> Config.data.handScale = v);
		slider("Items in der Hotbar", x, CY + 86, w, Config.data.hotbarScale, 0.4f, 1.5f,
				percent(Config.data.hotbarScale), v -> Config.data.hotbarScale = v);
		slider("Totem in der Hand", x, CY + 130, w, Config.data.totemHandScale, 0.1f, 2.0f,
				percent(Config.data.totemHandScale), v -> Config.data.totemHandScale = v);
		slider("Totem in der Hotbar", x, CY + 174, w, Config.data.totemHotbarScale, 0.4f, 1.5f,
				percent(Config.data.totemHotbarScale), v -> Config.data.totemHotbarScale = v);
		Minecraft mc = Minecraft.getInstance();
		ItemStack held = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
		if (!held.isEmpty()) {
			String id = Config.id(held);
			float value = Config.data.itemScales.getOrDefault(id, 1.0f);
			slider("Nur " + ui.cut(held.getHoverName().getString(), w - 80, 9, false), x, CY + 218, w, value, 0.1f,
					2.0f, percent(value), v -> Config.data.itemScales.put(id, v));
		} else {
			ui.text("Nimm ein Item in die Hand, um nur dieses zu ändern.", x, CY + 228, 8.5f, false, MUTED);
		}
		button("Alles zurücksetzen", CX + CW - 130, CY + CH - 22, 130, false, () -> {
			Config.data.handScale = 1.0f;
			Config.data.hotbarScale = 1.0f;
			Config.data.totemHandScale = 1.0f;
			Config.data.totemHotbarScale = 1.0f;
			Config.data.itemScales.clear();
		});
	}

	private void switchSizes(boolean ground) {
		groundSizes = ground;
		resetScroll();
		search.setValue("");
		setFocused(null);
	}

	// ---------------------------------------------------------------- Themen

	private void drawThemes() {
		heading("Themen", CX, CY + 4);
		float w = (CW - 21) / 4;
		Item[] icons = {Items.LAPIS_LAZULI, Items.EMERALD, Items.SNOWBALL, Items.PINK_TULIP, Items.SUNFLOWER,
				Items.PUMPKIN, Items.REDSTONE, Items.AMETHYST_SHARD};
		for (int i = 0; i < Theme.ALL.length; i++) {
			int index = i;
			Theme theme = Theme.ALL[i];
			float x = CX + (i % 4) * (w + 7);
			float y = CY + 26 + (i / 4) * 49;
			boolean active = Config.data.theme == i;
			float h = anim("theme" + i, over(x, y, w, 43));
			ui.round(x, y - h * 2, w, 43, 10, alpha(mix(theme.background() | 0xFF000000, theme.accent(),
					0.18f + h * 0.12f), 235));
			ui.outline(x, y - h * 2, w, 43, 10, active ? theme.accent() : LINE);
			ui.item(new ItemStack(icons[i]), x + 9, y + 12 - h * 2, 19);
			ui.text(theme.name(), x + 36, y + 18 - h * 2, 9.5f, true, theme.accent());
			if (active) ui.round(x + w - 13, y + 6 - h * 2, 7, 7, 3.5f, theme.accent());
			zone(x, y, w, 43, () -> Config.data.theme = index);
		}

		float y = CY + 132;
		ui.text("Klickeffekt", CX, y, 9, true, TEXT);
		float cw = (CW - 30) / 6;
		for (int i = 0; i < EFFECTS.length; i++) {
			int effect = i;
			chip(EFFECTS[i], CX + i * (cw + 6), y + 12, cw, Config.data.clickEffect == i,
					() -> Config.data.clickEffect = effect);
		}

		float half = (CW - 10) / 2;
		y = CY + 174;
		ui.round(CX, y, half, 152, 10, CARD);
		ui.text("Öffnungsanimation", CX + 12, y + 13, 9, true, TEXT);
		toggle("animation", CX + half - 40, y + 9, Config.data.animation);
		zone(CX, y, half, 30, () -> Config.data.animation = !Config.data.animation);
		slider("Dauer", CX + 12, y + 34, half - 24, Config.data.animationMs / 1000f, 0.05f, 0.6f,
				Config.data.animationMs + " ms", v -> Config.data.animationMs = Math.round(v * 1000));
		slider("Schwarzes Glas", CX + 12, y + 66, half - 24, Config.data.glass, 0.4f, 1.0f,
				percent(Config.data.glass), v -> Config.data.glass = v);
		ui.text("Hintergrund weichzeichnen", CX + 12, y + 108, 9, false, TEXT);
		toggle("blur", CX + half - 40, y + 104, Config.data.blur);
		zone(CX, y + 100, half, 24, () -> Config.data.blur = !Config.data.blur);
		ui.text("Sanft scrollen", CX + 12, y + 132, 9, false, TEXT);
		toggle("smooth", CX + half - 40, y + 128, Config.data.smoothScroll);
		zone(CX, y + 124, half, 24, () -> Config.data.smoothScroll = !Config.data.smoothScroll);

		float px = CX + half + 10;
		ui.round(px, y, half, 152, 10, CARD);
		ui.text("Skin-Profile", px + 12, y + 13, 9, true, TEXT);
		ui.text("Speichert deine gewählten Skins.", px + 12, y + 28, 7.5f, false, MUTED);
		float pw = (half - 36) / 3;
		for (int i = 0; i < 3; i++) {
			int index = i;
			float x = px + 12 + i * (pw + 6);
			Map<String, Integer> saved = Config.data.profiles.get("p" + i);
			ui.round(x, y + 44, pw, 40, 9, profile == i ? alpha(accent(), 46) : CARD);
			ui.outline(x, y + 44, pw, 40, 9, profile == i ? accent() : LINE);
			ui.centered("Profil " + (i + 1), x + pw / 2, y + 54, 8.5f, true, TEXT);
			ui.centered(saved == null ? "Leer" : saved.size() + " Skins", x + pw / 2, y + 69, 7.5f, false, MUTED);
			zone(x, y + 44, pw, 40, () -> profile = index);
		}
		button("Speichern", px + 12, y + 96, (half - 30) / 2, false, () -> {
			Config.data.profiles.put("p" + profile, new HashMap<>(Config.data.skinColors));
			Config.save();
		});
		button("Laden", px + 18 + (half - 30) / 2, y + 96, (half - 30) / 2, true, () -> {
			Map<String, Integer> saved = Config.data.profiles.get("p" + profile);
			if (saved == null) return;
			Config.data.skinColors = new HashMap<>(saved);
			Skins.apply();
		});
		ui.text("Menütaste: in Optionen › Steuerung", px + 12, y + 132, 7.5f, false, MUTED);
	}

	// ---------------------------------------------------------------- Sounds

	private void drawSounds() {
		heading("Maus & Sounds", CX, CY + 4);
		float half = (CW - 10) / 2;
		soundCard("Klicksound", CX, half, Config.data.clickSoundOn,
				() -> Config.data.clickSoundOn = !Config.data.clickSoundOn, Config.data.clickSound,
				step -> Config.data.clickSound = Math.floorMod(Config.data.clickSound + step, Sounds.NAMES.length),
				Config.data.clickVolume, v -> Config.data.clickVolume = v);
		soundCard("Scrollsound", CX + half + 10, half, Config.data.scrollSoundOn,
				() -> Config.data.scrollSoundOn = !Config.data.scrollSoundOn, Config.data.scrollSound,
				step -> Config.data.scrollSound = Math.floorMod(Config.data.scrollSound + step, Sounds.NAMES.length),
				Config.data.scrollVolume, v -> Config.data.scrollVolume = v);
		ui.text("Klicksound auch hier", CX, CY + 160, 9, true, TEXT);
		float w = (CW - 16) / 3;
		switchCard("Im Spiel", CX, CY + 174, w, 42, Config.data.soundInGame,
				() -> Config.data.soundInGame = !Config.data.soundInGame);
		switchCard("Andere Menüs", CX + w + 8, CY + 174, w, 42, Config.data.soundOtherMenus,
				() -> Config.data.soundOtherMenus = !Config.data.soundOtherMenus);
		switchCard("Rechtsklick", CX + (w + 8) * 2, CY + 174, w, 42, Config.data.soundRightClick,
				() -> Config.data.soundRightClick = !Config.data.soundRightClick);
	}

	private void soundCard(String title, float x, float w, boolean on, Runnable flip, int sound,
			Consumer<Integer> change, float volume, Consumer<Float> setVolume) {
		float y = CY + 26;
		ui.round(x, y, w, 120, 10, CARD);
		ui.text(title, x + 12, y + 13, 10, true, TEXT);
		toggle(title, x + w - 40, y + 9, on);
		zone(x, y, w, 30, flip);
		stepper(x + 12, y + 36, w - 52, Sounds.NAMES[Math.floorMod(sound, Sounds.NAMES.length)], change);
		button("›", x + w - 34, y + 36, 22, true, () -> Sounds.play(sound, volume));
		slider("Lautstärke", x + 12, y + 74, w - 24, volume, 0f, 1f, percent(volume), setVolume);
	}

	// ---------------------------------------------------------------- Effekte

	/** Klickeffekt: Ring oder kleine Teilchen, die auseinanderfliegen und verblassen. */
	private void drawRipples() {
		long now = System.currentTimeMillis();
		ripples.removeIf(r -> now - r.start() > 450);
		int effect = Math.floorMod(Config.data.clickEffect, EFFECTS.length);
		if (effect == 0) return;
		for (Ripple r : ripples) {
			float t = (now - r.start()) / 450.0f;
			int color = alpha(accent(), Math.round((1 - t) * 255));
			if (effect == 1) {
				float size = 8 + t * 30;
				ui.outline(r.x() - size / 2, r.y() - size / 2, size, size, size / 2, color);
				continue;
			}
			for (int i = 0; i < 8; i++) {
				double angle = i * Math.PI / 4;
				double radius = 5 + t * 20;
				float x = (float) (r.x() + Math.cos(angle) * radius);
				// Herzen steigen nach oben, Schnee sinkt nach unten
				float drift = effect == 4 ? -14 * t : effect == 5 ? 14 * t : 0;
				float y = (float) (r.y() + Math.sin(angle) * radius) + drift;
				if (effect == 2) ui.round(x - 2, y - 2, 4, 4, 2, color);
				else if (effect == 3) ui.text("★", x - 4, y - 4, 9, false, color);
				else if (effect == 4) heart(x, y, color);
				else {
					ui.rect(x - 3, y - 0.5f, 6, 1, color);
					ui.rect(x - 0.5f, y - 3, 1, 6, color);
					ui.round(x - 1.5f, y - 1.5f, 3, 3, 1.5f, color);
				}
			}
		}
	}

	private void heart(float x, float y, int color) {
		ui.round(x - 3.5f, y - 3, 4, 4, 2, color);
		ui.round(x - 0.5f, y - 3, 4, 4, 2, color);
		ui.rect(x - 3, y - 0.5f, 6, 1.5f, color);
		ui.rect(x - 2, y + 1, 4, 1.2f, color);
		ui.rect(x - 1, y + 2.2f, 2, 1.2f, color);
	}

	// ---------------------------------------------------------------- Eingaben

	private float toUnitX(double x) {
		return (float) (x * guiScale - originX) / unit;
	}

	private float toUnitY(double y) {
		return (float) (y * guiScale - originY) / unit;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		float x = toUnitX(event.x());
		float y = toUnitY(event.y());
		if (event.button() == 0 || event.button() == 1) {
			ripples.add(new Ripple(x, y, System.currentTimeMillis()));
			for (Zone zone : zones) {
				if (!zone.contains(x, y)) continue;
				if (event.button() == 1) {
					if (zone.rightClick() == null) return true;
					zone.rightClick().run();
				} else {
					zone.action().accept(x);
					if (zone.slider()) dragging = zone;
				}
				Sounds.click();
				return true;
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (dragging != null) {
			dragging.action().accept(toUnitX(event.x()));
			return true;
		}
		return super.mouseDragged(event, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		int before = scrollTarget;
		scrollTarget = Math.max(0, scrollTarget - (int) Math.signum(scrollY));
		if (scrollTarget != before) Sounds.scroll();
		return true;
	}

	@Override
	public void removed() {
		Config.save();
		super.removed();
	}
}
