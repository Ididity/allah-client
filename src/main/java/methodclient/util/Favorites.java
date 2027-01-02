package methodclient.util;

import methodclient.MethodClient;
import methodclient.core.Module;
import methodclient.core.Modules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.TreeSet;

/** Favoriten in einer Datei im Benutzer-Ordner. So sind sie in jeder Minecraft-Version und jedem Profil dieselben. */
public final class Favorites {
   public static final Path FILE = Path.of(System.getProperty("methodclient.favorites", System.getProperty("user.home", ".") + "/.method-client/favoriten.txt"));

   private Favorites() {
   }

   /** Nach dem Laden der Einstellungen: gibt es die Datei schon, gilt sie. Sonst wird sie aus den jetzigen Sternen angelegt. */
   public static void load() {
      try {
         if (Files.exists(FILE)) {
            List<String> names = Files.readAllLines(FILE);
            for (Module m : Modules.ALL) {
               m.favorite = names.contains(m.name);
            }
         } else if (Modules.ALL.stream().anyMatch(m -> m.favorite)) {
            save();
         }
      } catch (Exception e) {
         MethodClient.LOG.warn("Favoriten konnten nicht gelesen werden", e);
      }
   }

   public static void toggle(Module m) {
      m.favorite = !m.favorite;
      methodclient.core.Config.markDirty();
      save();
   }

   private static void save() {
      try {
         TreeSet<String> names = new TreeSet<>();
         if (Files.exists(FILE)) {
            // Module, die es nur in einer anderen Version gibt, behalten ihren Stern
            names.addAll(Files.readAllLines(FILE));
         }

         for (Module m : Modules.ALL) {
            if (m.favorite) {
               names.add(m.name);
            } else {
               names.remove(m.name);
            }
         }

         names.remove("");
         Files.createDirectories(FILE.getParent());
         Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
         Files.write(tmp, names);
         Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception e) {
         MethodClient.LOG.warn("Favoriten konnten nicht gespeichert werden", e);
      }
   }
}
