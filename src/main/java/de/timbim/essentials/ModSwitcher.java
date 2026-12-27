package de.timbim.essentials;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Kleines Hilfsprogramm, das nach dem Beenden von Minecraft die Mod-Dateien umbenennt
 * (Windows erlaubt das nicht, solange das Spiel sie geöffnet hat).
 * Argumente: Prozessnummer des Spiels, dann Paare aus altem und neuem Dateipfad.
 * Benutzt absichtlich nur Java selbst, keine Minecraft-Klassen.
 */
public final class ModSwitcher {
	public static void main(String[] args) throws Exception {
		var game = ProcessHandle.of(Long.parseLong(args[0]));
		if (game.isPresent()) game.get().onExit().get(5, TimeUnit.MINUTES);
		for (int i = 1; i + 1 < args.length; i += 2) {
			Path from = Path.of(args[i]);
			Path to = Path.of(args[i + 1]);
			for (int attempt = 0; attempt < 20 && Files.exists(from) && !Files.exists(to); attempt++) {
				try {
					Files.move(from, to);
				} catch (IOException e) {
					Thread.sleep(500);
				}
			}
		}
	}
}
