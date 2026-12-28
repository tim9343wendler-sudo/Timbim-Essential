package de.timbim.essentials.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Zeichnet in eigenen Einheiten direkt auf Bildschirmpixel, damit Ecken und Schrift
 * glatt bleiben - egal welche GUI-Größe eingestellt ist.
 */
public final class Ui {
	private static final Identifier CIRCLE = id("textures/ui/circle.png");
	private static final Identifier RING = id("textures/ui/ring.png");
	private static final Identifier GLOW = id("textures/ui/glow.png");
	private static final Identifier ICONS = id("textures/ui/icons.png");

	public final GuiGraphicsExtractor g;
	/** Bildschirmpixel je Einheit. */
	private final float unit;
	private final float originX;
	private final float originY;

	/** originX/originY in Bildschirmpixeln. Muss mit end() beendet werden. */
	public Ui(GuiGraphicsExtractor g, double guiScale, float unit, float originX, float originY) {
		this.g = g;
		this.unit = unit;
		this.originX = originX;
		this.originY = originY;
		g.pose().pushMatrix();
		g.pose().scale((float) (1 / guiScale), (float) (1 / guiScale));
	}

	public void end() {
		g.pose().popMatrix();
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("timbim_essentials", path);
	}

	private int px(float x) {
		return Math.round(originX + x * unit);
	}

	private int py(float y) {
		return Math.round(originY + y * unit);
	}

	public void rect(float x, float y, float w, float h, int color) {
		g.nextStratum();
		g.fill(px(x), py(y), px(x + w), py(y + h), color);
	}

	/** Gefülltes Rechteck mit runden Ecken. */
	public void round(float x, float y, float w, float h, float radius, int color) {
		int x0 = px(x), y0 = py(y), x1 = px(x + w), y1 = py(y + h);
		int r = Math.min(Math.round(radius * unit), Math.min(x1 - x0, y1 - y0) / 2);
		// jede Form bekommt eine eigene Ebene, sonst vertauscht Minecraft die Reihenfolge (Striche)
		g.nextStratum();
		if (r <= 0) {
			g.fill(x0, y0, x1, y1, color);
			return;
		}
		corners(CIRCLE, x0, y0, x1, y1, r, color);
		g.fill(x0 + r, y0, x1 - r, y0 + r, color);
		g.fill(x0, y0 + r, x1, y1 - r, color);
		g.fill(x0 + r, y1 - r, x1 - r, y1, color);
	}

	/** Rundes Rechteck mit Farbverlauf von links nach rechts. */
	public void gradient(float x, float y, float w, float h, float radius, int left, int right) {
		int x0 = px(x), y0 = py(y), x1 = px(x + w), y1 = py(y + h);
		int r = Math.max(0, Math.min(Math.round(radius * unit), Math.min(x1 - x0, y1 - y0) / 2));
		float width = Math.max(1, x1 - x0);
		int startColor = mix(left, right, r / width);
		int endColor = mix(left, right, 1 - r / width);
		g.nextStratum();
		if (r > 0) {
			blit(CIRCLE, x0, y0, 0, 0, r, r, r, r, r * 2, r * 2, startColor);
			blit(CIRCLE, x0, y1 - r, 0, r, r, r, r, r, r * 2, r * 2, startColor);
			blit(CIRCLE, x1 - r, y0, r, 0, r, r, r, r, r * 2, r * 2, endColor);
			blit(CIRCLE, x1 - r, y1 - r, r, r, r, r, r, r, r * 2, r * 2, endColor);
			g.fill(x0, y0 + r, x0 + r, y1 - r, startColor);
			g.fill(x1 - r, y0 + r, x1, y1 - r, endColor);
		}
		if (x1 - r > x0 + r) {
			// ein einziges Rechteck, um 90 Grad gedreht: so gibt es keine Nähte
			g.pose().pushMatrix();
			g.pose().mul(new org.joml.Matrix3x2f(0, -1, 1, 0, x0 + r, y1));
			g.fillGradient(0, 0, y1 - y0, x1 - x0 - 2 * r, startColor, endColor);
			g.pose().popMatrix();
		}
	}

	/** Waagerechte Linie, die an beiden Enden weich ausläuft. */
	public void beam(float x, float y, float w, float h, int left, int right) {
		int steps = 48;
		for (int i = 0; i < steps; i++) {
			float t = (i + 0.5f) / steps;
			int color = mix(left, right, t);
			int alpha = Math.round((color >>> 24) * (float) Math.sin(Math.PI * t));
			rect(x + w * i / steps, y, w / steps, h, alpha << 24 | color & 0xFFFFFF);
		}
	}

	public static int mix(int from, int to, float t) {
		float f = Math.max(0, Math.min(1, t));
		int result = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = from >>> shift & 255;
			int b = to >>> shift & 255;
			result |= Math.round(a + (b - a) * f) << shift;
		}
		return result;
	}

	/** Ein Symbol aus dem Symbol-Streifen. */
	public void icon(int index, float x, float y, float size, int color) {
		int s = px(x + size) - px(x);
		g.nextStratum();
		blit(ICONS, px(x), py(y), index * s, 0, s, s, s, s, s * 13, s, color);
	}

	/** Großer Titel mit Farbverlauf und einem Lichtstreifen, der drüberwandert. */
	public void shine(String text, float x, float y, float size, int left, int right, float sweep) {
		float total = width(text, size, true);
		float cursor = x;
		for (int i = 0; i < text.length(); i++) {
			String letter = String.valueOf(text.charAt(i));
			float t = (cursor - x) / total;
			float light = Math.max(0, 1 - Math.abs(t - sweep) * 7);
			text(letter, cursor, y, size, true, mix(mix(left, right, t), 0xFFFFFFFF, light));
			cursor += width(letter, size, true);
		}
	}

	/** Dünner Rahmen mit runden Ecken. */
	public void outline(float x, float y, float w, float h, float radius, int color) {
		int x0 = px(x), y0 = py(y), x1 = px(x + w), y1 = py(y + h);
		int r = Math.min(Math.round(radius * unit), Math.min(x1 - x0, y1 - y0) / 2);
		int t = Math.max(1, Math.round(r * 0.11f));
		g.nextStratum();
		corners(RING, x0, y0, x1, y1, r, color);
		g.fill(x0 + r, y0, x1 - r, y0 + t, color);
		g.fill(x0 + r, y1 - t, x1 - r, y1, color);
		g.fill(x0, y0 + r, x0 + t, y1 - r, color);
		g.fill(x1 - t, y0 + r, x1, y1 - r, color);
	}

	private void corners(Identifier texture, int x0, int y0, int x1, int y1, int r, int color) {
		if (r <= 0) return;
		blit(texture, x0, y0, 0, 0, r, r, r, r, r * 2, r * 2, color);
		blit(texture, x1 - r, y0, r, 0, r, r, r, r, r * 2, r * 2, color);
		blit(texture, x0, y1 - r, 0, r, r, r, r, r, r * 2, r * 2, color);
		blit(texture, x1 - r, y1 - r, r, r, r, r, r, r, r * 2, r * 2, color);
	}

	private void blit(Identifier texture, int x, int y, float u, float v, int w, int h, int srcW, int srcH, int texW,
			int texH, int color) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, srcW, srcH, texW, texH, color);
	}

	/** Weiches Leuchten, z. B. hinter Vorschaubildern. */
	public void glow(float cx, float cy, float radius, int color) {
		int x = px(cx - radius), y = py(cy - radius);
		int size = Math.round(radius * 2 * unit);
		g.nextStratum();
		blit(GLOW, x, y, 0, 0, size, size, size, size, size, size, color);
	}

	/** Eine ganze Textur strecken. */
	public void image(Identifier texture, float x, float y, float w, float h, int texW, int texH, int color) {
		g.nextStratum();
		blit(texture, px(x), py(y), 0, 0, px(x + w) - px(x), py(y + h) - py(y), texW, texH, texW, texH, color);
	}

	/** Ausschnitt einer Textur, schräg verzerrt: eine Seite eines Würfels. */
	public void face(Identifier texture, float ox, float oy, float ax, float ay, float bx, float by, int texW,
			int texH, int color) {
		g.nextStratum();
		g.pose().pushMatrix();
		g.pose().mul(new org.joml.Matrix3x2f(ax * unit / 64, ay * unit / 64, bx * unit / 64, by * unit / 64,
				originX + ox * unit, originY + oy * unit));
		blit(texture, 0, 0, 0, 0, 64, 64, texW, texH, texW, texH, color);
		g.pose().popMatrix();
	}

	public void item(ItemStack stack, float x, float y, float size) {
		g.nextStratum();
		g.pose().pushMatrix();
		g.pose().translate(px(x), py(y));
		float scale = size * unit / 16;
		g.pose().scale(scale, scale);
		g.item(stack, 0, 0);
		g.pose().popMatrix();
	}

	private static Glyphs.Page page(boolean bold, float pixels) {
		if (pixels <= 28) return bold ? Glyphs.B24 : Glyphs.R24;
		return bold ? Glyphs.B48 : Glyphs.R48;
	}

	private static int glyph(char c) {
		int index = Glyphs.CHARS.indexOf(c);
		return index < 0 ? Glyphs.CHARS.indexOf('?') : index;
	}

	public float width(String text, float size, boolean bold) {
		Glyphs.Page page = page(bold, size * unit);
		float sum = 0;
		for (int i = 0; i < text.length(); i++) sum += page.advance()[glyph(text.charAt(i))] / 100f;
		return sum * size / page.em();
	}

	/** Text; y ist die Oberkante der Großbuchstaben, size die Schrifthöhe. */
	public void text(String text, float x, float y, float size, boolean bold, int color) {
		Glyphs.Page page = page(bold, size * unit);
		float scale = size * unit / page.em();
		float cursor = originX + x * unit;
		int baseline = py(y + size * 0.73f);
		int top = baseline - Math.round((page.pad() + page.em()) * scale);
		Identifier texture = id(page.file());
		g.nextStratum();
		for (int i = 0; i < text.length(); i++) {
			int index = glyph(text.charAt(i));
			if (text.charAt(i) != ' ') {
				blit(texture, Math.round(cursor - page.pad() * scale), top,
						index % page.columns() * page.cellWidth(), index / page.columns() * page.cellHeight(),
						Math.round(page.cellWidth() * scale), Math.round(page.cellHeight() * scale), page.cellWidth(),
						page.cellHeight(), page.cellWidth() * page.columns(), page.cellHeight() * page.rows(), color);
			}
			cursor += page.advance()[index] / 100f * scale;
		}
	}

	public void centered(String text, float cx, float y, float size, boolean bold, int color) {
		text(text, cx - width(text, size, bold) / 2, y, size, bold, color);
	}

	public String cut(String text, float max, float size, boolean bold) {
		if (width(text, size, bold) <= max) return text;
		while (!text.isEmpty() && width(text + "…", size, bold) > max) text = text.substring(0, text.length() - 1);
		return text + "…";
	}
}
