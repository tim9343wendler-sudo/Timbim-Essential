package de.timbim.essentials;

import de.timbim.essentials.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Anzeigen auf dem Bildschirm, Klickgeräusche im Spiel und der Todeseffekt. */
public final class Hud {
	public static final String[] KEYS = {"cps", "ping", "coords", "clock", "keys", "armor", "durability", "totems",
			"direction", "speed", "biome"};
	public static final String[] NAMES = {"Klicks pro Sekunde", "Eigener Ping", "Koordinaten", "Uhrzeit",
			"Bewegungstasten", "Rüstung", "Haltbarkeit", "Totems", "Richtung", "Geschwindigkeit", "Biom"};
	public static final String[] CORNERS = {"Oben links", "Oben rechts", "Unten links", "Unten rechts"};
	public static final String[] DEATH_EFFECTS = {"Aus", "Feuerwerk", "Herzen", "Flammen", "Seelen", "Totem"};

	private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
	private static final Set<UUID> dead = new HashSet<>();
	private static boolean leftDown, rightDown, leftSeen;
	private static double lastX, lastZ, speed;

	private static boolean on(String key) {
		return Config.data.hud.contains(key);
	}

	/** Läuft 20-mal pro Sekunde. */
	public static void tick(Minecraft client) {
		boolean left = client.mouseHandler.isLeftPressed();
		boolean right = client.mouseHandler.isRightPressed();
		boolean pressed = left && !leftDown || Config.data.soundRightClick && right && !rightDown;
		if (pressed && !(client.gui.screen() instanceof TimbimScreen)
				&& !(client.gui.screen() instanceof HudEditorScreen)) {
			boolean inGame = client.gui.screen() == null;
			if (inGame ? Config.data.soundInGame : Config.data.soundOtherMenus) Sounds.click();
		}
		leftDown = left;
		rightDown = right;

		if (client.player == null || client.level == null) {
			dead.clear();
			return;
		}
		double dx = client.player.getX() - lastX;
		double dz = client.player.getZ() - lastZ;
		double now = Math.sqrt(dx * dx + dz * dz) * 20;
		speed = now > 200 ? 0 : now;
		lastX = client.player.getX();
		lastZ = client.player.getZ();

		for (Player player : client.level.players()) {
			if (!player.isDeadOrDying()) dead.remove(player.getUUID());
			else if (dead.add(player.getUUID())) deathEffect(client, player);
		}
	}

	private static void deathEffect(Minecraft client, Player player) {
		ParticleOptions particle = switch (Config.data.deathEffect) {
			case 1 -> ParticleTypes.FIREWORK;
			case 2 -> ParticleTypes.HEART;
			case 3 -> ParticleTypes.FLAME;
			case 4 -> ParticleTypes.SOUL;
			case 5 -> ParticleTypes.TOTEM_OF_UNDYING;
			default -> null;
		};
		if (particle == null) return;
		for (int i = 0; i < 40; i++) {
			client.level.addParticle(particle, player.getX(), player.getY() + 1, player.getZ(),
					(Math.random() - 0.5) * 0.4, Math.random() * 0.4, (Math.random() - 0.5) * 0.4);
		}
	}

	private static int ping(Minecraft client, UUID id) {
		if (client.getConnection() == null) return -1;
		PlayerInfo info = client.getConnection().getPlayerInfo(id);
		return info == null ? -1 : info.getLatency();
	}

	/** Text hinter dem Namen eines Gegners, farbig nach Ping. */
	public static String pingTag(UUID id) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.player.getUUID().equals(id)) return null;
		int ping = ping(client, id);
		if (ping < 0) return null;
		return (ping < 80 ? " §a" : ping < 150 ? " §e" : " §c") + ping + "ms";
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft client = Minecraft.getInstance();
		// bei offener Kiste oder offenem Menü wird nichts gezeichnet, das spart Leistung
		if (client.player == null || client.level == null || client.gui.screen() != null) return;
		// Klicks werden bei jedem Bild gezählt, 20-mal pro Sekunde wäre zu ungenau
		boolean left = client.mouseHandler.isLeftPressed();
		if (left && !leftSeen) clicks.add(System.currentTimeMillis());
		leftSeen = left;
		while (!clicks.isEmpty() && System.currentTimeMillis() - clicks.peek() > 1000) clicks.poll();

		double guiScale = client.getWindow().getGuiScale();
		float unit = (float) (guiScale * Config.data.hudScale);
		Ui ui = new Ui(g, guiScale, unit, 0, 0);
		for (Box box : layout(client, ui, screenWidth(g, guiScale, unit), screenHeight(g, guiScale, unit))) {
			draw(client, ui, box);
		}
		ui.end();
	}

	/** Eine Anzeige mit ihrem Platz; label ist bei den Bewegungstasten null. */
	public record Box(String key, String label, String value, float x, float y, float w, float h) {
	}

	public static float screenWidth(GuiGraphicsExtractor g, double guiScale, float unit) {
		return (float) (g.guiWidth() * guiScale) / unit;
	}

	public static float screenHeight(GuiGraphicsExtractor g, double guiScale, float unit) {
		return (float) (g.guiHeight() * guiScale) / unit;
	}

	/** Verschobene Anzeigen stehen an ihrem Platz, alle anderen gestapelt in der Ecke. */
	public static List<Box> layout(Minecraft client, Ui ui, float screenWidth, float screenHeight) {
		List<String[]> lines = new ArrayList<>();
		if (Config.data.fps) lines.add(new String[] {"fps", "FPS", String.valueOf(client.getFps())});
		if (on("cps")) lines.add(new String[] {"cps", "CPS", String.valueOf(clicks.size())});
		if (on("ping")) {
			int ping = ping(client, client.player.getUUID());
			lines.add(new String[] {"ping", "Ping", ping < 0 ? "-" : ping + " ms"});
		}
		if (on("coords")) {
			lines.add(new String[] {"coords", "XYZ", (int) Math.floor(client.player.getX()) + " "
					+ (int) Math.floor(client.player.getY()) + " " + (int) Math.floor(client.player.getZ())});
		}
		if (on("clock")) {
			LocalTime time = LocalTime.now();
			lines.add(new String[] {"clock", "Zeit", String.format("%02d:%02d", time.getHour(), time.getMinute())});
		}
		if (on("armor")) {
			StringBuilder armor = new StringBuilder();
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
					EquipmentSlot.FEET}) {
				ItemStack stack = client.player.getItemBySlot(slot);
				armor.append(stack.isDamageableItem() ? percent(stack) : "-").append("  ");
			}
			lines.add(new String[] {"armor", "Rüstung", armor.toString().trim()});
		}
		if (on("durability")) {
			ItemStack held = client.player.getMainHandItem();
			lines.add(new String[] {"durability", "Haltbar", held.isDamageableItem() ? percent(held) : "-"});
		}
		if (on("totems")) {
			int totems = 0;
			for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
				ItemStack stack = client.player.getInventory().getItem(i);
				if (stack.getItem() == Items.TOTEM_OF_UNDYING) totems += stack.getCount();
			}
			lines.add(new String[] {"totems", "Totems", String.valueOf(totems)});
		}
		if (on("direction")) {
			String[] directions = {"Süden", "Westen", "Norden", "Osten"};
			lines.add(new String[] {"direction", "Blick", directions[Math.floorMod(Math.round(client.player.getYRot() / 90), 4)]});
		}
		if (on("speed")) lines.add(new String[] {"speed", "Tempo", String.format("%.1f b/s", speed)});
		if (on("biome")) {
			String biome = client.level.getBiome(client.player.blockPosition()).getRegisteredName();
			lines.add(new String[] {"biome", "Biom", biome.substring(biome.indexOf(':') + 1).replace('_', ' ')});
		}
		int corner = Math.floorMod(Config.data.hudCorner, 4);
		boolean right = corner % 2 == 1;
		float stack = 0;
		for (String[] line : lines) if (!Config.data.hudPos.containsKey(line[0])) stack += 13;
		if (on("keys") && !Config.data.hudPos.containsKey("keys")) stack += 46;
		float next = corner < 2 ? 4 : screenHeight - stack - 4;
		List<Box> boxes = new ArrayList<>();
		for (String[] line : lines) {
			float w = 14 + ui.width(line[1] + "  " + line[2], 7, true);
			float[] own = Config.data.hudPos.get(line[0]);
			float x = own != null ? own[0] * (screenWidth - w) : right ? screenWidth - w - 4 : 4;
			float y = own != null ? own[1] * (screenHeight - 11.5f) : next;
			if (own == null) next += 13;
			boxes.add(new Box(line[0], line[1], line[2], x, y, w, 11.5f));
		}
		if (on("keys")) {
			float[] own = Config.data.hudPos.get("keys");
			float x = own != null ? own[0] * (screenWidth - 43) : right ? screenWidth - 47 : 4;
			float y = own != null ? own[1] * (screenHeight - 43) : next;
			boxes.add(new Box("keys", null, null, x, y, 43, 43));
		}
		return boxes;
	}

	public static void draw(Minecraft client, Ui ui, Box box) {
		if (box.label() != null) {
			ui.round(box.x(), box.y(), box.w(), box.h(), 4, 0xA0101218);
			ui.text(box.label(), box.x() + 5, box.y() + 2.6f, 7, true, Theme.current().accent());
			ui.text(box.value(), box.x() + box.w() - 5 - ui.width(box.value(), 7, false), box.y() + 2.6f, 7, false,
					0xFFFFFFFF);
			return;
		}
		float x = box.x(), y = box.y();
		key(ui, "W", x + 15, y, 13, client.options.keyUp.isDown());
		key(ui, "A", x, y + 15, 13, client.options.keyLeft.isDown());
		key(ui, "S", x + 15, y + 15, 13, client.options.keyDown.isDown());
		key(ui, "D", x + 30, y + 15, 13, client.options.keyRight.isDown());
		key(ui, "SPACE", x, y + 30, 43, client.options.keyJump.isDown());
	}

	private static String percent(ItemStack stack) {
		return Math.round(100f * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage()) + "%";
	}

	private static void key(Ui ui, String label, float x, float y, float w, boolean down) {
		ui.round(x, y, w, 13, 4, down ? Theme.current().accent() : 0xA0101218);
		ui.centered(label, x + w / 2, y + 3.4f, 7, true, down ? 0xFF10121A : 0xFFFFFFFF);
	}
}
