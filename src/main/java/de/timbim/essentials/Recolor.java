package de.timbim.essentials;

import java.awt.image.BufferedImage;

/** Färbt eine Textur um: Form und Schattierung bleiben, nur die Farbe ändert sich. */
public final class Recolor {
	/** Mehrere Farben ergeben einen Verlauf von oben nach unten (bei Animationen je Bild). */
	public static BufferedImage apply(BufferedImage source, int[] colors) {
		return apply(source, colors, source);
	}

	/** reference bestimmt Hell und Dunkel, damit zusammengehörige Texturen gleich aussehen. */
	public static BufferedImage apply(BufferedImage source, int[] colors, BufferedImage reference) {
		int width = source.getWidth();
		int height = source.getHeight();
		double low = 255;
		double high = 0;
		for (int y = 0; y < reference.getHeight(); y++) {
			for (int x = 0; x < reference.getWidth(); x++) {
				int argb = reference.getRGB(x, y);
				if (argb >>> 24 == 0) continue;
				double light = light(argb);
				low = Math.min(low, light);
				high = Math.max(high, light);
			}
		}
		int frame = height > width && height % width == 0 ? width : height;
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < height; y++) {
			int color = blend(colors, frame > 1 ? (y % frame) / (double) (frame - 1) : 0);
			for (int x = 0; x < width; x++) {
				int argb = source.getRGB(x, y);
				if (argb >>> 24 == 0) continue;
				double light = light(argb);
				double stretched = high > low ? Math.max(0, Math.min(1, (light - low) / (high - low))) : 0.5;
				double t = 0.65 * stretched + 0.35 * light / 255;
				int r = shade(color >> 16 & 255, t);
				int g = shade(color >> 8 & 255, t);
				int b = shade(color & 255, t);
				result.setRGB(x, y, argb & 0xFF000000 | r << 16 | g << 8 | b);
			}
		}
		return result;
	}

	private static int blend(int[] colors, double position) {
		if (colors.length == 1) return colors[0];
		double scaled = position * (colors.length - 1);
		int index = Math.min(colors.length - 2, (int) scaled);
		double f = scaled - index;
		int result = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			double a = colors[index] >> shift & 255;
			double b = colors[index + 1] >> shift & 255;
			result |= (int) Math.round(a + (b - a) * f) << shift;
		}
		return result;
	}

	private static double light(int argb) {
		return 0.299 * (argb >> 16 & 255) + 0.587 * (argb >> 8 & 255) + 0.114 * (argb & 255);
	}

	/** Dunkle Stellen: gedämpfte Farbe, Mitte: volle Farbe, helle Stellen: Richtung Weiß. */
	private static int shade(int channel, double t) {
		double value = t < 0.6 ? channel * (0.2 + 0.8 * t / 0.6) : channel + (255 - channel) * (t - 0.6) / 0.4 * 0.75;
		return (int) Math.max(0, Math.min(255, Math.round(value)));
	}
}
