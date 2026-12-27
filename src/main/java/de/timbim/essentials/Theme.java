package de.timbim.essentials;

public record Theme(String name, int border, int accent, int background, int sidebar) {
	public static final Theme[] ALL = {
			new Theme("Blau", 0xFF2F7BFF, 0xFF5AA0FF, 0xF0101522, 0xF00B0F19),
			new Theme("Grün", 0xFF2FBF5B, 0xFF55E080, 0xF0101B14, 0xF00A130D),
			new Theme("Winter", 0xFFBDE8FF, 0xFF7FD4FF, 0xF0142030, 0xF00E1724),
			new Theme("Frühling", 0xFFFF9ECF, 0xFF9BE36D, 0xF01D1720, 0xF0151117),
			new Theme("Sommer", 0xFFFFD21F, 0xFFFF9F1C, 0xF0211C10, 0xF017130A),
			new Theme("Herbst", 0xFFD9641E, 0xFFE89B3C, 0xF01F140D, 0xF0160E09),
			new Theme("Rot", 0xFFE5383B, 0xFFFF6B6E, 0xF01E1012, 0xF0150A0C),
			new Theme("Lila", 0xFF9B5DE5, 0xFFC08BFF, 0xF0181222, 0xF0100C18),
	};

	/** Zweite Farbe je Thema für die Farbverläufe. */
	private static final int[] SECOND = {0xFFA66BFF, 0xFF2FD9D0, 0xFFA9A6FF, 0xFFFF8FD0, 0xFFFF5E7A, 0xFFFF5B3D,
			0xFFFF5FC4, 0xFFFF7AD9};

	public int second() {
		for (int i = 0; i < ALL.length; i++) if (ALL[i] == this) return SECOND[i];
		return accent;
	}

	public static Theme current() {
		return ALL[Math.floorMod(Config.data.theme, ALL.length)];
	}
}
