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
		if (pressed && !(client.gui.screen() instanceof TimbimScreen)) {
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
		if (client.player == null || client.level == null || client.gui.screen() instanceof TimbimScreen) return;
		// Klicks werden bei jedem Bild gezählt, 20-mal pro Sekunde wäre zu ungenau
		boolean left = client.mouseHandler.isLeftPressed();
		if (left && !leftSeen) clicks.add(System.currentTimeMillis());
		leftSeen = left;
		while (!clicks.isEmpty() && System.currentTimeMillis() - clicks.peek() > 1000) clicks.poll();

		List<String[]> lines = new ArrayList<>();
		if (Config.data.fps) lines.add(new String[] {"FPS", String.valueOf(client.getFps())});
		if (on("cps")) lines.add(new String[] {"CPS", String.valueOf(clicks.size())});
		if (on("ping")) {
			int ping = ping(client, client.player.getUUID());
			lines.add(new String[] {"Ping", ping < 0 ? "-" : ping + " ms"});
		}
		if (on("coords")) {
			lines.add(new String[] {"XYZ", (int) Math.floor(client.player.getX()) + " "
					+ (int) Math.floor(client.player.getY()) + " " + (int) Math.floor(client.player.getZ())});
		}
		if (on("clock")) {
			LocalTime time = LocalTime.now();
			lines.add(new String[] {"Zeit", String.format("%02d:%02d", time.getHour(), time.getMinute())});
		}
		if (on("armor")) {
			StringBuilder armor = new StringBuilder();
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
					EquipmentSlot.FEET}) {
				ItemStack stack = client.player.getItemBySlot(slot);
				armor.append(stack.isDamageableItem() ? percent(stack) : "-").append("  ");
			}
			lines.add(new String[] {"Rüstung", armor.toString().trim()});
		}
		if (on("durability")) {
			ItemStack held = client.player.getMainHandItem();
			lines.add(new String[] {"Haltbar", held.isDamageableItem() ? percent(held) : "-"});
		}
		if (on("totems")) {
			int totems = 0;
			for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
				ItemStack stack = client.player.getInventory().getItem(i);
				if (stack.getItem() == Items.TOTEM_OF_UNDYING) totems += stack.getCount();
			}
			lines.add(new String[] {"Totems", String.valueOf(totems)});
		}
		if (on("direction")) {
			String[] directions = {"Süden", "Westen", "Norden", "Osten"};
			lines.add(new String[] {"Blick", directions[Math.floorMod(Math.round(client.player.getYRot() / 90), 4)]});
		}
		if (on("speed")) lines.add(new String[] {"Tempo", String.format("%.1f b/s", speed)});
		if (on("biome")) {
			String biome = client.level.getBiome(client.player.blockPosition()).getRegisteredName();
			lines.add(new String[] {"Biom", biome.substring(biome.indexOf(':') + 1).replace('_', ' ')});
		}
		if (lines.isEmpty() && !on("keys")) return;

		double guiScale = client.getWindow().getGuiScale();
		float unit = (float) (guiScale * Config.data.hudScale);
		int corner = Math.floorMod(Config.data.hudCorner, 4);
		float screenWidth = (float) (g.guiWidth() * guiScale) / unit;
		float screenHeight = (float) (g.guiHeight() * guiScale) / unit;
		Ui ui = new Ui(g, guiScale, unit, 0, 0);
		float width = 62;
		for (String[] line : lines) width = Math.max(width, 14 + ui.width(line[0] + "  " + line[1], 7, true));
		float height = lines.size() * 13 + (on("keys") ? 46 : 0);
		float x = corner % 2 == 0 ? 4 : screenWidth - width - 4;
		float y = corner < 2 ? 4 : screenHeight - height - 4;
		int accent = Theme.current().accent();
		for (String[] line : lines) {
			float w = 14 + ui.width(line[0] + "  " + line[1], 7, true);
			float lx = corner % 2 == 0 ? x : x + width - w;
			ui.round(lx, y, w, 11.5f, 4, 0xA0101218);
			ui.text(line[0], lx + 5, y + 2.6f, 7, true, accent);
			ui.text(line[1], lx + w - 5 - ui.width(line[1], 7, false), y + 2.6f, 7, false, 0xFFFFFFFF);
			y += 13;
		}
		if (on("keys")) {
			float kx = corner % 2 == 0 ? x : x + width - 44;
			key(ui, "W", kx + 15, y, 13, client.options.keyUp.isDown());
			key(ui, "A", kx, y + 15, 13, client.options.keyLeft.isDown());
			key(ui, "S", kx + 15, y + 15, 13, client.options.keyDown.isDown());
			key(ui, "D", kx + 30, y + 15, 13, client.options.keyRight.isDown());
			key(ui, "SPACE", kx, y + 30, 43, client.options.keyJump.isDown());
		}
		ui.end();
	}

	private static String percent(ItemStack stack) {
		return Math.round(100f * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage()) + "%";
	}

	private static void key(Ui ui, String label, float x, float y, float w, boolean down) {
		ui.round(x, y, w, 13, 4, down ? Theme.current().accent() : 0xA0101218);
		ui.centered(label, x + w / 2, y + 3.4f, 7, true, down ? 0xFF10121A : 0xFFFFFFFF);
	}
}
