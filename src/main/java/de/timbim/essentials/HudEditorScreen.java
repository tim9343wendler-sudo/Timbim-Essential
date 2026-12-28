package de.timbim.essentials;

import de.timbim.essentials.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Anzeigen mit der Maus dorthin ziehen, wo man sie haben will. */
public class HudEditorScreen extends Screen {
	private List<Hud.Box> boxes = new ArrayList<>();
	private String dragging;
	private float grabX, grabY;
	private float screenW = 1, screenH = 1;
	private float unit = 1;
	private double guiScale = 1;

	public HudEditorScreen() {
		super(Component.literal("HUD verschieben"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
		g.fill(0, 0, width, height, 0x50000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return;
		guiScale = client.getWindow().getGuiScale();
		unit = (float) (guiScale * Config.data.hudScale);
		screenW = Hud.screenWidth(g, guiScale, unit);
		screenH = Hud.screenHeight(g, guiScale, unit);
		Ui ui = new Ui(g, guiScale, unit, 0, 0);
		boxes = Hud.layout(client, ui, screenW, screenH);
		int accent = Theme.current().accent();
		float mouseX = (float) (mx * guiScale) / unit;
		float mouseY = (float) (my * guiScale) / unit;
		for (Hud.Box box : boxes) {
			boolean active = box.key().equals(dragging) || dragging == null && inside(box, mouseX, mouseY);
			Hud.draw(client, ui, box);
			ui.outline(box.x() - 1.5f, box.y() - 1.5f, box.w() + 3, box.h() + 3, 5,
					active ? accent : 0x60FFFFFF);
		}
		String hint = boxes.isEmpty() ? "Erst im Menü unter HUD etwas anschalten"
				: "Mit der Maus ziehen - ESC = fertig";
		ui.centered(hint, screenW / 2, screenH / 2 - 16, 9, true, 0xFFFFFFFF);
		ui.round(screenW / 2 - 66, screenH / 2, 62, 18, 9, accent);
		ui.centered("Fertig", screenW / 2 - 35, screenH / 2 + 6, 8, true, 0xFF10121A);
		ui.round(screenW / 2 + 4, screenH / 2, 62, 18, 9, 0xC0101218);
		ui.centered("Zurücksetzen", screenW / 2 + 35, screenH / 2 + 6, 8, true, 0xFFFFFFFF);
		ui.end();
	}

	private static boolean inside(Hud.Box box, float x, float y) {
		return x >= box.x() && x < box.x() + box.w() && y >= box.y() && y < box.y() + box.h();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return super.mouseClicked(event, doubleClick);
		float x = (float) (event.x() * guiScale) / unit;
		float y = (float) (event.y() * guiScale) / unit;
		// zuerst die Anzeigen, damit man auch unter den Knöpfen noch greifen kann
		for (int i = boxes.size() - 1; i >= 0; i--) {
			Hud.Box box = boxes.get(i);
			if (!inside(box, x, y)) continue;
			// alle anderen bleiben, wo sie gerade sind
			for (Hud.Box other : boxes) place(other.key(), other, other.x(), other.y());
			dragging = box.key();
			grabX = x - box.x();
			grabY = y - box.y();
			return true;
		}
		if (y >= screenH / 2 && y < screenH / 2 + 18) {
			if (x >= screenW / 2 - 66 && x < screenW / 2 - 4) onClose();
			else if (x >= screenW / 2 + 4 && x < screenW / 2 + 66) Config.data.hudPos.clear();
		}
		return true;
	}

	private void place(String key, Hud.Box box, float x, float y) {
		float fx = Math.max(0, Math.min(1, x / Math.max(1, screenW - box.w())));
		float fy = Math.max(0, Math.min(1, y / Math.max(1, screenH - box.h())));
		Config.data.hudPos.put(key, new float[] {fx, fy});
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (dragging == null) return super.mouseDragged(event, deltaX, deltaY);
		for (Hud.Box box : boxes) {
			if (!box.key().equals(dragging)) continue;
			place(dragging, box, (float) (event.x() * guiScale) / unit - grabX,
					(float) (event.y() * guiScale) / unit - grabY);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		return super.mouseReleased(event);
	}

	@Override
	public void onClose() {
		Config.save();
		Minecraft.getInstance().gui.setScreen(new TimbimScreen());
	}
}
