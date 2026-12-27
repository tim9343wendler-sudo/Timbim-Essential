package de.timbim.essentials;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Das Menü: Titel oben, links die Kategorien, rechts die Einstellungen. */
public class TimbimScreen extends Screen {
	private static final int TEXT = 0xFFFFFFFF;
	private static final int MUTED = 0xFFB4BCCB;
	private static final int SIDE = 82;
	private static final String[] TABS = {"Mods", "Drop-Schutz", "Größe", "Skins", "Themen"};
	private static final String[] FIRE_MODES = {"Normal", "Klein", "Aus"};

	private static int tab = 0;
	private static boolean installedMods = false;

	/** Ein anklickbarer Bereich; wird bei jedem Bild neu aufgebaut. */
	private record Zone(int x, int y, int w, int h, Consumer<Double> action, boolean slider) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record Ripple(double x, double y, long start) {
	}

	private record SearchItem(ItemStack stack, String id, String name) {
	}

	private final List<Zone> zones = new ArrayList<>();
	private final List<Ripple> ripples = new ArrayList<>();
	private final List<SearchItem> allItems = new ArrayList<>();
	private Zone dragging;
	private EditBox search;
	private String query = "";
	private int scroll = 0;
	private String message = "";

	// Maße des Fensters
	private int left, top, w, h, cx, cy, cw, ch;
	private int mouseX, mouseY;

	public TimbimScreen() {
		super(Component.literal("Timbim Essentials"));
	}

	@Override
	protected void init() {
		w = Math.min(420, width - 12);
		h = Math.min(264, height - 12);
		left = (width - w) / 2;
		top = (height - h) / 2;
		cx = left + SIDE + 14;
		cy = top + 34;
		cw = w - SIDE - 22;
		ch = h - 42;
		search = new EditBox(font, cx, cy + 22, cw, 16, Component.literal("Item suchen"));
		search.setHint(Component.literal("Item suchen..."));
		search.setValue(query);
		search.setResponder(value -> {
			query = value;
			scroll = 0;
		});
		search.visible = tab == 1;
		addRenderableWidget(search);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
		g.fill(0, 0, width, height, 0x90050810);
		Theme theme = Theme.current();
		sprite(g, "panel", left, top, w, h, theme.background() | 0xFF000000);
		sprite(g, "card", left + 6, top + 30, SIDE, h - 36, theme.sidebar() | 0xFF000000);
		g.fill(left + 8, top + 27, left + w - 8, top + 28, theme.border());
		sprite(g, "frame", left - 3, top - 3, w + 6, h + 6, theme.border());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		mouseX = mx;
		mouseY = my;
		zones.clear();
		Theme theme = Theme.current();
		search.visible = tab == 1;

		int icon = Math.floorMod(Config.data.theme, Theme.ALL.length);
		String title = "Timbim Essentials";
		int titleWidth = font.width(title);
		g.centeredText(font, title, left + w / 2, top + 11, theme.accent());
		sprite(g, "theme" + icon, left + w / 2 - titleWidth / 2 - 18, top + 7, 14, 14, theme.accent());
		sprite(g, "theme" + icon, left + w / 2 + titleWidth / 2 + 4, top + 7, 14, 14, theme.accent());

		drawSidebar(g);
		switch (tab) {
			case 0 -> drawMods(g);
			case 1 -> drawProtection(g);
			case 2 -> drawSizes(g);
			case 3 -> drawSkins(g);
			default -> drawThemes(g);
		}
		super.extractRenderState(g, mx, my, a);
		drawRipples(g);
	}

	private void drawSidebar(GuiGraphicsExtractor g) {
		Item[] icons = {Items.COMPASS, Items.SHIELD, Items.SPYGLASS, Items.ENDER_PEARL, Items.PAINTING};
		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int x = left + 10;
			int y = top + 36 + i * 26;
			boolean active = tab == i;
			if (active || over(x, y, SIDE - 8, 23)) {
				sprite(g, "card", x, y, SIDE - 8, 23, active ? Theme.current().accent() : 0x50FFFFFF);
			}
			if (active) sprite(g, "card", x + 2, y + 2, SIDE - 12, 19, 0xD0101420);
			g.item(new ItemStack(icons[i]), x + 3, y + 3);
			g.text(font, TABS[i], x + 21, y + 8, active ? TEXT : MUTED, false);
			zone(x, y, SIDE - 8, 23, () -> {
				tab = index;
				scroll = 0;
				message = "";
				setFocused(null);
			});
		}
	}

	// ---------------------------------------------------------------- Mods

	private void drawMods(GuiGraphicsExtractor g) {
		int half = cw / 2 - 2;
		chip(g, cx, cy, half, "Timbim-Mods", !installedMods, () -> {
			installedMods = false;
			scroll = 0;
		});
		chip(g, cx + half + 4, cy, half, "Installierte Mods", installedMods, () -> {
			installedMods = true;
			scroll = 0;
			message = "";
		});
		if (installedMods) {
			drawInstalled(g);
			return;
		}
		int y = cy + 22;
		y = row(g, y, "Fullbright", "Alles ist hell", Config.data.fullbright,
				() -> Config.data.fullbright = !Config.data.fullbright);
		y = row(g, y, "Partikel", "Alle Partikel im Spiel", Config.data.particles,
				() -> Config.data.particles = !Config.data.particles);
		y = row(g, y, "Explosionen", "Auch Kristall und Anker", Config.data.explosions,
				() -> Config.data.explosions = !Config.data.explosions);
		y = row(g, y, "Kleines Bodenfeuer", "Ohne schwarzen Rauch", Skins.isActive(Skins.LOW_FIRE),
				() -> Skins.setLowFire(!Skins.isActive(Skins.LOW_FIRE)));
		sprite(g, "card", cx, y, cw, 30, 0x60000000);
		g.text(font, "Feuer am Bild", cx + 6, y + 11, TEXT, false);
		int bw = 34;
		for (int i = 0; i < 3; i++) {
			int mode = i;
			chip(g, cx + cw - (3 - i) * (bw + 2) - 3, y + 7, bw, FIRE_MODES[i], Config.data.screenFire == i,
					() -> Config.data.screenFire = mode);
		}
	}

	private int row(GuiGraphicsExtractor g, int y, String name, String info, boolean on, Runnable action) {
		sprite(g, "card", cx, y, cw, 30, over(cx, y, cw, 30) ? 0x90000000 : 0x60000000);
		g.text(font, name, cx + 6, y + 6, TEXT, false);
		g.text(font, info, cx + 6, y + 17, MUTED, false);
		toggle(g, cx + cw - 38, y + 8, on);
		zone(cx, y, cw, 30, action);
		return y + 33;
	}

	private void drawInstalled(GuiGraphicsExtractor g) {
		List<ModManager.Entry> mods = ModManager.entries();
		int rows = Math.max(1, (ch - 46) / 22);
		scroll = Math.max(0, Math.min(scroll, mods.size() - rows));
		int y = cy + 22;
		for (int i = scroll; i < Math.min(mods.size(), scroll + rows); i++) {
			ModManager.Entry mod = mods.get(i);
			sprite(g, "card", cx, y, cw, 20, over(cx, y, cw, 20) ? 0x90000000 : 0x60000000);
			g.text(font, cut(mod.name, cw - 52), cx + 6, y + 6,
					mod.changed() ? Theme.current().accent() : mod.wanted ? TEXT : MUTED, false);
			if (mod.locked()) {
				g.text(font, "fest", cx + cw - 28, y + 6, MUTED, false);
			} else {
				toggle(g, cx + cw - 36, y + 3, mod.wanted);
			}
			zone(cx, y, cw, 20, () -> {
				String problem = ModManager.toggle(mod);
				message = problem == null ? "" : problem;
			});
			y += 22;
		}
		String info = !message.isEmpty() ? message
				: ModManager.hasChanges() ? "Gilt nach Minecraft-Neustart!"
				: mods.size() + " Mods - Mausrad zum Scrollen";
		g.text(font, cut(info, cw), cx, cy + ch - 10, Theme.current().accent(), false);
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

	private void drawProtection(GuiGraphicsExtractor g) {
		loadItems();
		g.text(font, "Drop-Schutz", cx, cy + 6, TEXT, false);
		toggle(g, cx + cw - 36, cy + 2, Config.data.dropProtection);
		zone(cx + cw - 36, cy + 2, 32, 14, () -> Config.data.dropProtection = !Config.data.dropProtection);

		String needle = query.toLowerCase(Locale.ROOT).trim();
		List<SearchItem> found = new ArrayList<>();
		for (SearchItem item : allItems) {
			if (needle.isEmpty() || item.name().toLowerCase(Locale.ROOT).contains(needle) || item.id().contains(needle)) {
				found.add(item);
			}
		}
		// ohne Suchbegriff stehen die geschützten Items vorne
		if (needle.isEmpty()) {
			found.sort((a, b) -> Boolean.compare(!Config.data.protectedItems.contains(a.id()),
					!Config.data.protectedItems.contains(b.id())));
		}

		int columns = Math.max(1, cw / 22);
		int gridTop = cy + 42;
		int rows = Math.max(1, (ch - 76) / 22);
		scroll = Math.max(0, Math.min(scroll, (found.size() + columns - 1) / columns - rows));
		SearchItem hovered = null;
		for (int i = 0; i < rows * columns; i++) {
			int index = scroll * columns + i;
			if (index >= found.size()) break;
			SearchItem item = found.get(index);
			int x = cx + (i % columns) * 22;
			int y = gridTop + (i / columns) * 22;
			boolean locked = Config.data.protectedItems.contains(item.id());
			boolean hover = over(x, y, 21, 21);
			sprite(g, "card", x, y, 21, 21, locked ? Theme.current().accent() : hover ? 0x90FFFFFF : 0x50000000);
			g.item(item.stack(), x + 2, y + 2);
			if (hover) hovered = item;
			zone(x, y, 21, 21, () -> {
				if (!Config.data.protectedItems.remove(item.id())) Config.data.protectedItems.add(item.id());
			});
		}
		String info = hovered != null
				? hovered.name() + (Config.data.protectedItems.contains(hovered.id()) ? " (geschützt)" : "")
				: found.isEmpty() ? "Nichts gefunden" : "Anklicken = schützen / freigeben";
		g.text(font, cut(info, cw), cx, cy + ch - 30, MUTED, false);
		button(g, cx, cy + ch - 18, cw, "Alle freigeben (" + Config.data.protectedItems.size() + ")",
				() -> Config.data.protectedItems.clear());
	}

	// ---------------------------------------------------------------- Größe

	private void drawSizes(GuiGraphicsExtractor g) {
		int y = cy;
		slider(g, y, "Items in der Hand", Config.data.handScale, 0.1f, 2.0f, v -> Config.data.handScale = v);
		slider(g, y + 29, "Items in der Hotbar", Config.data.hotbarScale, 0.4f, 1.5f, v -> Config.data.hotbarScale = v);
		slider(g, y + 62, "Totem in der Hand", Config.data.totemHandScale, 0.1f, 2.0f,
				v -> Config.data.totemHandScale = v);
		slider(g, y + 91, "Totem in der Hotbar", Config.data.totemHotbarScale, 0.4f, 1.5f,
				v -> Config.data.totemHotbarScale = v);

		Minecraft mc = Minecraft.getInstance();
		ItemStack held = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
		if (!held.isEmpty()) {
			String id = Config.id(held);
			slider(g, y + 124, "Nur " + cut(held.getHoverName().getString(), cw - 70),
					Config.data.itemScales.getOrDefault(id, 1.0f), 0.1f, 2.0f, v -> Config.data.itemScales.put(id, v));
		} else {
			g.text(font, "Nimm ein Item in die Hand,", cx, y + 126, MUTED, false);
			g.text(font, "um nur dieses zu ändern.", cx, y + 137, MUTED, false);
		}
		button(g, cx, cy + ch - 18, cw, "Alles zurücksetzen", () -> {
			Config.data.handScale = 1.0f;
			Config.data.hotbarScale = 1.0f;
			Config.data.totemHandScale = 1.0f;
			Config.data.totemHotbarScale = 1.0f;
			Config.data.itemScales.clear();
		});
	}

	// ---------------------------------------------------------------- Skins

	private void drawSkins(GuiGraphicsExtractor g) {
		int step = Math.min(34, ch / Skins.CATEGORIES.length);
		int chipWidth = (cw - 26) / 4;
		for (int c = 0; c < Skins.CATEGORIES.length; c++) {
			String category = Skins.CATEGORIES[c];
			int y = cy + c * step;
			int active = -1;
			for (int s = 0; s < Skins.STYLES.length; s++) {
				if (Skins.isActive(category + "_" + Skins.STYLES[s])) active = s;
			}
			sprite(g, "card", cx, y, cw, step - 3, 0x60000000);
			if (active >= 0) {
				sprite(g, "preview_" + category + "_" + Skins.STYLES[active], cx + 4, y + (step - 3) / 2 - 8, 16, 16, TEXT);
			} else {
				Item[] icons = {Items.ENDER_PEARL, Items.COBWEB, Items.OBSIDIAN, Items.END_CRYSTAL, Items.GOLDEN_APPLE,
						Items.TOTEM_OF_UNDYING};
				g.item(new ItemStack(icons[c]), cx + 4, y + (step - 3) / 2 - 8);
			}
			g.text(font, Skins.NAMES[c], cx + 26, y + 3, TEXT, false);
			for (int s = -1; s < Skins.STYLES.length; s++) {
				int style = s;
				int x = cx + 24 + (s + 1) * chipWidth;
				int by = y + step - 17;
				chip(g, x, by, chipWidth - 2, s < 0 ? "Original" : Skins.STYLE_NAMES[s], active == s,
						() -> Skins.select(category, style));
				if (s >= 0) g.fill(x + 3, by + 11, x + chipWidth - 5, by + 12, Skins.STYLE_COLORS[s]);
			}
		}
	}

	// ---------------------------------------------------------------- Themen

	private void drawThemes(GuiGraphicsExtractor g) {
		int tileWidth = cw / 2 - 3;
		int tileHeight = Math.min(48, ch / 4 - 3);
		for (int i = 0; i < Theme.ALL.length; i++) {
			int index = i;
			Theme theme = Theme.ALL[i];
			int x = cx + (i % 2) * (tileWidth + 6);
			int y = cy + (i / 2) * (tileHeight + 3);
			boolean active = Config.data.theme == i;
			sprite(g, "panel", x, y, tileWidth, tileHeight, theme.background() | 0xFF000000);
			sprite(g, "frame", x - 1, y - 1, tileWidth + 2, tileHeight + 2,
					active || over(x, y, tileWidth, tileHeight) ? TEXT : theme.border());
			sprite(g, "theme" + i, x + 8, y + tileHeight / 2 - 8, 16, 16, theme.accent());
			g.text(font, theme.name(), x + 30, y + tileHeight / 2 - (active ? 9 : 4), theme.accent(), true);
			if (active) g.text(font, "Aktiv", x + 30, y + tileHeight / 2 + 2, TEXT, false);
			zone(x, y, tileWidth, tileHeight, () -> Config.data.theme = index);
		}
	}

	// ---------------------------------------------------------------- Bausteine

	private void sprite(GuiGraphicsExtractor g, String name, int x, int y, int width, int height, int color) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("timbim_essentials", name),
				x, y, width, height, color);
	}

	private boolean over(int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private void zone(int x, int y, int width, int height, Runnable action) {
		zones.add(new Zone(x, y, width, height, mx -> action.run(), false));
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		sprite(g, "card", x, y, 32, 14, on ? Theme.current().accent() : 0xFF555B6B);
		sprite(g, "card", on ? x + 19 : x + 2, y + 2, 11, 10, TEXT);
	}

	private void chip(GuiGraphicsExtractor g, int x, int y, int width, String label, boolean active, Runnable action) {
		int color = active ? Theme.current().accent() : over(x, y, width, 14) ? 0xFF5A6276 : 0xFF363D4E;
		sprite(g, "card", x, y, width, 14, color);
		if (active) sprite(g, "card", x + 1, y + 1, width - 2, 12, 0xC0101420);
		g.centeredText(font, label, x + width / 2, y + 3, active ? TEXT : MUTED);
		zone(x, y, width, 14, action);
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int width, String label, Runnable action) {
		sprite(g, "card", x, y, width, 18, over(x, y, width, 18) ? Theme.current().accent() : Theme.current().border());
		sprite(g, "card", x + 1, y + 1, width - 2, 16, 0xE0171B28);
		g.centeredText(font, label, x + width / 2, y + 5, TEXT);
		zone(x, y, width, 18, action);
	}

	private void slider(GuiGraphicsExtractor g, int y, String label, float value, float min, float max,
			Consumer<Float> setter) {
		g.text(font, label, cx, y, TEXT, false);
		String percent = Math.round(value * 100) + " %";
		g.text(font, percent, cx + cw - font.width(percent), y, Theme.current().accent(), false);
		int ty = y + 13;
		float progress = Math.max(0, Math.min(1, (value - min) / (max - min)));
		int knob = cx + Math.round(progress * (cw - 10));
		sprite(g, "card", cx, ty + 2, cw, 6, 0xFF4A4F5C);
		sprite(g, "card", cx, ty + 2, Math.max(8, knob - cx + 5), 6, Theme.current().accent());
		sprite(g, "card", knob, ty - 1, 10, 12, TEXT);
		zones.add(new Zone(cx, ty - 3, cw, 15, mx -> {
			float p = (float) Math.max(0, Math.min(1, (mx - cx - 5) / (cw - 10)));
			// auf 5-%-Schritte runden
			setter.accept(Math.round((min + p * (max - min)) * 20) / 20.0f);
		}, true));
	}

	/** Klickeffekt: ein Ring, der sich ausbreitet und verblasst. */
	private void drawRipples(GuiGraphicsExtractor g) {
		long now = System.currentTimeMillis();
		ripples.removeIf(r -> now - r.start() > 350);
		for (Ripple r : ripples) {
			float t = (now - r.start()) / 350.0f;
			int size = 8 + Math.round(t * 30);
			int alpha = Math.round((1 - t) * 255);
			sprite(g, "ripple", (int) r.x() - size / 2, (int) r.y() - size / 2, size, size,
					(alpha << 24) | (Theme.current().accent() & 0xFFFFFF));
		}
	}

	private String cut(String text, int maxWidth) {
		if (font.width(text) <= maxWidth) return text;
		while (!text.isEmpty() && font.width(text + "...") > maxWidth) text = text.substring(0, text.length() - 1);
		return text + "...";
	}

	// ---------------------------------------------------------------- Eingaben

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			ripples.add(new Ripple(event.x(), event.y(), System.currentTimeMillis()));
			for (Zone zone : zones) {
				if (zone.contains(event.x(), event.y())) {
					Minecraft.getInstance().getSoundManager()
							.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
					zone.action().accept(event.x());
					if (zone.slider()) dragging = zone;
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (dragging != null) {
			dragging.action().accept(event.x());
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
		scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
		return true;
	}

	@Override
	public void removed() {
		Config.save();
		super.removed();
	}
}
