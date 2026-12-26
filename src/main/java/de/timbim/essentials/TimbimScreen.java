package de.timbim.essentials;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Das Menü: links die Kategorien, rechts die Einstellungen. */
public class TimbimScreen extends Screen {
	private static final int W = 320;
	private static final int H = 224;
	private static final int SIDE = 90;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int MUTED = 0xFFA0A8B8;
	private static final String[] TABS = {"Fullbright", "Drop-Schutz", "Item-Größe", "Totem", "Themen"};

	private static int tab = 0;
	private static int selectedSlot = 0;

	/** Ein anklickbarer Bereich; wird bei jedem Bild neu aufgebaut. */
	private record Zone(int x, int y, int w, int h, Consumer<Double> action, boolean slider) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Zone> zones = new ArrayList<>();
	private Zone dragging;

	public TimbimScreen() {
		super(Component.literal("Timbim Essentials"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		g.fill(0, 0, width, height, 0x70000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		zones.clear();
		Theme theme = Theme.current();
		int left = (width - W) / 2;
		int top = (height - H) / 2;

		g.fill(left - 2, top - 2, left + W + 2, top + H + 2, theme.border());
		g.fill(left, top, left + W, top + H, theme.background());
		g.fill(left, top, left + SIDE, top + H, theme.sidebar());
		g.text(font, "Timbim", left + 10, top + 8, theme.accent(), true);
		g.text(font, "Essentials", left + 10, top + 18, TEXT, true);

		for (int i = 0; i < TABS.length; i++) {
			int index = i;
			int y = top + 38 + i * 22;
			boolean active = tab == i;
			boolean hover = mouseX >= left && mouseX < left + SIDE && mouseY >= y && mouseY < y + 20;
			if (active || hover) g.fill(left + 4, y, left + SIDE - 4, y + 20, active ? 0x40FFFFFF : 0x20FFFFFF);
			if (active) g.fill(left + 4, y, left + 6, y + 20, theme.accent());
			g.text(font, TABS[i], left + 11, y + 6, active ? TEXT : MUTED, false);
			zones.add(new Zone(left + 4, y, SIDE - 8, 20, mx -> tab = index, false));
		}

		int x = left + SIDE + 12;
		int y = top + 10;
		g.text(font, TABS[tab], x, y, theme.accent(), true);
		y += 18;

		switch (tab) {
			case 0 -> drawFullbright(g, x, y);
			case 1 -> drawProtection(g, x, y);
			case 2 -> drawSizes(g, x, y);
			case 3 -> drawTotem(g, x, y);
			default -> drawThemes(g, x, y);
		}
	}

	private void drawFullbright(GuiGraphicsExtractor g, int x, int y) {
		toggle(g, x, y, "Fullbright", Config.data.fullbright, () -> Config.data.fullbright = !Config.data.fullbright);
		g.text(font, "Alles ist hell, auch in Höhlen.", x, y + 28, MUTED, false);
	}

	private void drawProtection(GuiGraphicsExtractor g, int x, int y) {
		toggle(g, x, y, "Drop-Schutz", Config.data.dropProtection,
				() -> Config.data.dropProtection = !Config.data.dropProtection);
		g.text(font, "Klick ein Item an, um es", x, y + 28, MUTED, false);
		g.text(font, "zu schützen oder freizugeben:", x, y + 39, MUTED, false);

		ItemStack stack = slots(g, x, y + 54, true);
		if (!stack.isEmpty()) {
			boolean locked = Config.data.protectedItems.contains(Config.id(stack));
			g.text(font, shorten(stack.getHoverName().getString()), x, y + 102, TEXT, false);
			button(g, x, y + 116, 130, locked ? "Freigeben" : "Schützen", () -> flipProtection(stack));
		}
		g.text(font, "Geschützt: " + Config.data.protectedItems.size() + " Item-Arten", x, y + 148, MUTED, false);
		button(g, x, y + 162, 130, "Alle freigeben", () -> Config.data.protectedItems.clear());
	}

	private void drawSizes(GuiGraphicsExtractor g, int x, int y) {
		slider(g, x, y, "In der Hand", Config.data.handScale, 0.1f, 2.0f, v -> Config.data.handScale = v);
		slider(g, x, y + 30, "In der Hotbar", Config.data.hotbarScale, 0.4f, 1.5f, v -> Config.data.hotbarScale = v);
		g.text(font, "Einzelnes Item (anklicken):", x, y + 64, MUTED, false);

		ItemStack stack = slots(g, x, y + 77, false);
		if (stack.isEmpty()) return;
		String id = Config.id(stack);
		g.text(font, shorten(stack.getHoverName().getString()), x, y + 122, TEXT, false);
		slider(g, x, y + 135, "Nur dieses Item", Config.data.itemScales.getOrDefault(id, 1.0f), 0.1f, 2.0f,
				v -> Config.data.itemScales.put(id, v));
		button(g, x, y + 168, 130, "Alles zurücksetzen", () -> {
			Config.data.handScale = 1.0f;
			Config.data.hotbarScale = 1.0f;
			Config.data.itemScales.clear();
		});
	}

	private void drawTotem(GuiGraphicsExtractor g, int x, int y) {
		slider(g, x, y, "Totem in der Hand", Config.data.totemHandScale, 0.1f, 2.0f,
				v -> Config.data.totemHandScale = v);
		slider(g, x, y + 34, "Totem in der Hotbar", Config.data.totemHotbarScale, 0.4f, 1.5f,
				v -> Config.data.totemHotbarScale = v);
		button(g, x, y + 76, 130, "Zurücksetzen", () -> {
			Config.data.totemHandScale = 1.0f;
			Config.data.totemHotbarScale = 1.0f;
		});
	}

	private void drawThemes(GuiGraphicsExtractor g, int x, int y) {
		for (int i = 0; i < Theme.ALL.length; i++) {
			int index = i;
			Theme theme = Theme.ALL[i];
			int bx = x + (i % 2) * 106;
			int by = y + (i / 2) * 30;
			if (Config.data.theme == i) g.fill(bx - 1, by - 1, bx + 101, by + 25, TEXT);
			g.fill(bx, by, bx + 100, by + 24, theme.border());
			g.fill(bx + 2, by + 2, bx + 98, by + 22, theme.background() | 0xFF000000);
			g.text(font, theme.name(), bx + 8, by + 8, theme.accent(), false);
			zones.add(new Zone(bx, by, 100, 24, mx -> Config.data.theme = index, false));
		}
	}

	/** Zeichnet Hotbar plus Zweithand und gibt das ausgewählte Item zurück. */
	private ItemStack slots(GuiGraphicsExtractor g, int x, int y, boolean markProtected) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return ItemStack.EMPTY;
		ItemStack selected = ItemStack.EMPTY;
		for (int i = 0; i < 10; i++) {
			int index = i;
			ItemStack stack = i < 9 ? mc.player.getInventory().getItem(i) : mc.player.getOffhandItem();
			int bx = x + (i % 5) * 22;
			int by = y + (i / 5) * 22;
			boolean locked = markProtected && !stack.isEmpty() && Config.data.protectedItems.contains(Config.id(stack));
			int frame = selectedSlot == i ? TEXT : locked ? Theme.current().accent() : 0x50FFFFFF;
			g.fill(bx, by, bx + 20, by + 20, frame);
			g.fill(bx + 1, by + 1, bx + 19, by + 19, locked ? 0xFF3A3320 : 0xFF202430);
			if (!stack.isEmpty()) g.item(stack, bx + 2, by + 2);
			if (selectedSlot == i) selected = stack;
			zones.add(new Zone(bx, by, 20, 20, mx -> selectedSlot = index, false));
		}
		return selected;
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, String label, boolean on, Runnable action) {
		g.text(font, label, x, y + 5, TEXT, false);
		int bx = x + 160;
		g.fill(bx, y, bx + 44, y + 18, on ? Theme.current().accent() : 0xFF4A4F5C);
		int knob = on ? bx + 28 : bx + 2;
		g.fill(knob, y + 2, knob + 14, y + 16, TEXT);
		zones.add(new Zone(bx, y, 44, 18, mx -> action.run(), false));
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, Runnable action) {
		g.fill(x, y, x + w, y + 18, Theme.current().border());
		g.fill(x + 1, y + 1, x + w - 1, y + 17, 0xFF262B38);
		g.centeredText(font, label, x + w / 2, y + 5, TEXT);
		zones.add(new Zone(x, y, w, 18, mx -> action.run(), false));
	}

	private void slider(GuiGraphicsExtractor g, int x, int y, String label, float value, float min, float max,
			Consumer<Float> setter) {
		int w = 204;
		g.text(font, label + ": " + Math.round(value * 100) + " %", x, y, TEXT, false);
		int ty = y + 14;
		float progress = Math.max(0, Math.min(1, (value - min) / (max - min)));
		int knob = x + Math.round(progress * (w - 6));
		g.fill(x, ty + 2, x + w, ty + 6, 0xFF4A4F5C);
		g.fill(x, ty + 2, knob, ty + 6, Theme.current().accent());
		g.fill(knob, ty - 2, knob + 6, ty + 10, TEXT);
		zones.add(new Zone(x, ty - 3, w, 14, mx -> {
			float p = (float) Math.max(0, Math.min(1, (mx - x - 3) / (w - 6)));
			// auf 5-%-Schritte runden
			setter.accept(Math.round((min + p * (max - min)) * 20) / 20.0f);
		}, true));
	}

	private void flipProtection(ItemStack stack) {
		String id = Config.id(stack);
		if (!Config.data.protectedItems.remove(id)) Config.data.protectedItems.add(id);
	}

	private String shorten(String name) {
		return name.length() > 30 ? name.substring(0, 28) + "..." : name;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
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
	public void removed() {
		Config.save();
		super.removed();
	}
}
