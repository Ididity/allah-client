package methclient.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import methclient.MethClient;
import methclient.util.Env;

/**
 * Bis 1.9.22 hieß der Client anders. Beim ersten Start unter dem neuen Namen zieht alles Eigene mit um: Einstellungen, Profile, Favoriten,
 * Gelerntes und die Modelle der KI. Die alten Einstellungen bleiben liegen, falls jemand zurückwechselt.
 */
public final class Umzug {
   private static final String OLD = "allah-client", NEW = "meth-client";
   /** Module und Einstellungen, die den alten Namen im Namen hatten. */
   private static final String[][] WORDS = {
      {"Allah Client", "Meth Client"}, {"Allah-Client", "Meth-Client"}, {"Allah-Himmel", "Kristall-Himmel"},
      {"\"Sternmuster im Menü\"", "\"Muster im Menü\""},
      {"\"Sand im Wind\"", "\"Glitzer in der Luft\""},
      {"\"Goldene Knöpfe\"", "\"Geschliffene Knöpfe\""},
      {"\"Goldener Rand\"", "\"Farbiger Rand\""},
      {"\"Goldstreifen am Rand\"", "\"Farbstreifen am Rand\""},
      {"\"Sonnen-Logo\"", "\"Kristall-Logo\""},
      {"\"Wandernder Goldverlauf\"", "\"Wandernder Farbverlauf\""},
      {"\"Wüstenhimmel\"", "\"Kristall-Himmel\""},
      {"\"Höhe der Dünen\"", "\"Höhe der Kristalle\""},
      {"\"Karawane, Palmen und Festung\"", "\"Polarlicht und Funkeln\""},
      {"\"Bei Regen Sandsturm\"", "\"Bei Regen trüber Himmel\""}
   };

   private Umzug() {
   }

   public static void run() {
      try {
         for (String s : new String[]{".json", "-sprache.json", "-gelernt.json", "-profile"}) {
            copy(Env.CONFIG.resolve(OLD + s), Env.CONFIG.resolve(NEW + s));
         }

         Path home = Path.of(System.getProperty("user.home", ".")), old = home.resolve("." + OLD), now = home.resolve("." + NEW);
         copy(old.resolve("favoriten.txt"), now.resolve("favoriten.txt"));
         copy(old.resolve("stil.txt"), now.resolve("stil.txt"));
         // Die Modelle sind groß, darum umziehen statt kopieren
         if (Files.isDirectory(old.resolve("ki")) && !Files.exists(now.resolve("ki"))) {
            Files.createDirectories(now);
            Files.move(old.resolve("ki"), now.resolve("ki"));
         }
      } catch (IOException | RuntimeException e) {
         MethClient.LOG.warn("Die alten Einstellungen konnten nicht übernommen werden", e);
      }
   }

   /** Nur wenn es unter dem neuen Namen noch nichts gibt. */
   static void copy(Path from, Path to) throws IOException {
      if (!Files.exists(from) || Files.exists(to)) {
         return;
      }

      if (Files.isDirectory(from)) {
         Files.createDirectories(to);
         try (Stream<Path> all = Files.list(from)) {
            for (Path p : all.toList()) {
               copy(p, to.resolve(from.relativize(p).toString()));
            }
         }

         return;
      }

      Files.createDirectories(to.getParent());
      String s = Files.readString(from);
      for (String[] w : WORDS) {
         s = s.replace(w[0], w[1]);
      }

      Files.writeString(to, s);
   }
}
