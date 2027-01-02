package methodclient.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import methodclient.MethodClient;
import methodclient.util.Env;

/**
 * Bis 1.9.23 hieß der Client anders. Beim ersten Start unter dem neuen Namen kommt alles Eigene mit: Einstellungen, Profile, Favoriten und
 * Gelerntes. Es wird kopiert und nichts verschoben, damit der alte Client daneben weiterläuft wie bisher.
 */
public final class Umzug {
   private static final String OLD = "allah-client", NEW = "method-client";
   /** Module und Einstellungen, die den alten Namen im Namen hatten. */
   private static final String[][] WORDS = {
      {"Allah Client", "Method Client"}, {"Allah-Client", "Method-Client"}, {"Allah-Himmel", "Method-Himmel"},
      {"\"Sternmuster im Menü\"", "\"Muster im Menü\""},
      {"\"Sand im Wind\"", "\"Glitzer in der Luft\""},
      {"\"Goldene Knöpfe\"", "\"Geschliffene Knöpfe\""},
      {"\"Goldener Rand\"", "\"Farbiger Rand\""},
      {"\"Goldstreifen am Rand\"", "\"Farbstreifen am Rand\""},
      {"\"Sonnen-Logo\"", "\"Logo davor\""},
      {"\"Wandernder Goldverlauf\"", "\"Wandernder Farbverlauf\""},
      {"\"Wüstenhimmel\"", "\"Method-Himmel\""},
      {"\"Höhe der Dünen\"", "\"Höhe der Kristalle\""},
      {"\"Karawane, Palmen und Festung\"", "\"Polarlicht und Funkeln\""},
      {"\"Bei Regen Sandsturm\"", "\"Bei Regen trüber Himmel\""},
      {"\"Falkenflug\"", "\"Flappy Falke\""}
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
         copy(old.resolve("rekorde.txt"), now.resolve("rekorde.txt"));
      } catch (IOException | RuntimeException e) {
         MethodClient.LOG.warn("Die alten Einstellungen konnten nicht übernommen werden", e);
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
      // In der Liste der Favoriten steht in jeder Zeile ein Name, ohne Anführungszeichen
      boolean list = to.endsWith("favoriten.txt");
      if (list) {
         s = "\"" + s.replace("\n", "\"\n\"") + "\"";
      }

      for (String[] w : WORDS) {
         s = s.replace(w[0], w[1]);
      }

      if (list) {
         s = s.replace("\"", "");
      }

      Files.writeString(to, s);
   }
}
