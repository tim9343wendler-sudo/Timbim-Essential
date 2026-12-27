package de.timbim.essentials;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Findet die Mods im mods-Ordner und merkt sich, was beim Beenden umgeschaltet wird. */
public final class ModManager {
	private static final Set<String> LOCKED = Set.of("timbim_essentials", "fabric-api");

	public static final class Entry {
		public final String id;
		public final String name;
		public final String version;
		public final Path file;
		/** false bei Mods, die schon als .disabled im Ordner liegen. */
		public final boolean loaded;
		public boolean wanted;

		Entry(String id, String name, String version, Path file, boolean loaded) {
			this.id = id;
			this.name = name;
			this.version = version;
			this.file = file;
			this.loaded = loaded;
			this.wanted = loaded;
		}

		public boolean changed() {
			return wanted != loaded;
		}

		public boolean locked() {
			return LOCKED.contains(id);
		}
	}

	private static List<Entry> entries;

	public static List<Entry> entries() {
		if (entries == null) scan();
		return entries;
	}

	private static void scan() {
		entries = new ArrayList<>();
		Path mods = FabricLoader.getInstance().getGameDir().resolve("mods").toAbsolutePath().normalize();
		for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
			if (mod.getOrigin().getKind() != ModOrigin.Kind.PATH) continue;
			for (Path path : mod.getOrigin().getPaths()) {
				Path file = path.toAbsolutePath().normalize();
				if (mods.equals(file.getParent()) && file.toString().endsWith(".jar")) {
					entries.add(new Entry(mod.getMetadata().getId(), mod.getMetadata().getName(),
							mod.getMetadata().getVersion().getFriendlyString(), file, true));
				}
			}
		}
		try (Stream<Path> files = Files.list(mods)) {
			files.filter(f -> f.toString().endsWith(".disabled")).forEach(f -> {
				String name = f.getFileName().toString().replace(".disabled", "").replace(".jar", "");
				entries.add(new Entry("", name, "ausgeschaltet", f, false));
			});
		} catch (IOException e) {
			System.err.println("[Timbim Essentials] mods-Ordner nicht lesbar: " + e);
		}
		entries.sort(Comparator.comparing(e -> e.name.toLowerCase()));
	}

	/** Schaltet um. Gibt eine Meldung zurück, falls es nicht geht. */
	public static String toggle(Entry entry) {
		if (entry.locked()) return entry.name + " muss an bleiben.";
		if (entry.wanted && entry.loaded) {
			ModContainer target = FabricLoader.getInstance().getModContainer(entry.id).orElse(null);
			for (Entry other : entries) {
				if (other == entry || !other.wanted || !other.loaded) continue;
				ModContainer container = FabricLoader.getInstance().getModContainer(other.id).orElse(null);
				if (container == null || target == null) continue;
				for (ModDependency dep : container.getMetadata().getDependencies()) {
					if (dep.getKind() == ModDependency.Kind.DEPENDS && (dep.getModId().equals(entry.id)
							|| target.getMetadata().getProvides().contains(dep.getModId()))) {
						return "Wird von " + other.name + " gebraucht.";
					}
				}
			}
		}
		entry.wanted = !entry.wanted;
		return null;
	}

	public static boolean hasChanges() {
		return entries != null && entries.stream().anyMatch(Entry::changed);
	}

	/** Startet beim Beenden das Hilfsprogramm, das die Dateien umbenennt. */
	public static void applyOnExit() {
		if (!hasChanges()) return;
		try {
			Path self = FabricLoader.getInstance().getModContainer("timbim_essentials").orElseThrow()
					.getOrigin().getPaths().getFirst();
			boolean windows = System.getProperty("os.name").toLowerCase().startsWith("windows");
			List<String> command = new ArrayList<>(List.of(
					Path.of(System.getProperty("java.home"), "bin", windows ? "javaw.exe" : "java").toString(),
					"-cp", self.toString(), ModSwitcher.class.getName(),
					Long.toString(ProcessHandle.current().pid())));
			for (Entry entry : entries) {
				if (!entry.changed()) continue;
				String name = entry.file.getFileName().toString();
				String newName = entry.wanted ? name.substring(0, name.length() - ".disabled".length()) : name + ".disabled";
				command.add(entry.file.toString());
				command.add(entry.file.resolveSibling(newName).toString());
			}
			new ProcessBuilder(command)
					.redirectOutput(ProcessBuilder.Redirect.DISCARD)
					.redirectError(ProcessBuilder.Redirect.DISCARD)
					.start();
		} catch (IOException | RuntimeException e) {
			System.err.println("[Timbim Essentials] Mods konnten nicht umgeschaltet werden: " + e);
		}
	}
}
