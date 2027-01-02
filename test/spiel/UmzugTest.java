package methodclient.core;

import java.nio.file.Files;
import java.nio.file.Path;

/** Prüft, dass Einstellungen, Favoriten und Rekorde vom Allah Client richtig mitkommen und der alte Ordner bleibt, wie er war. */
public final class UmzugTest {
   private static int bad;

   private static void check(boolean ok, String what) {
      System.out.println((ok ? "OK   " : "FEHLER ") + what);
      if (!ok) {
         bad++;
      }
   }

   public static void main(String[] a) throws Exception {
      Path d = Files.createTempDirectory("umzug"), old = d.resolve(".allah-client"), now = d.resolve(".method-client");
      Files.createDirectories(old);
      String conf = "{\"Falkenflug\":{\"enabled\":false},\"Wüstenhimmel\":{\"enabled\":true,\"Höhe der Dünen\":40.0},\"Freunde\":[\"Falkenflug99\"]}";
      Files.writeString(d.resolve("allah-client.json"), conf);
      Umzug.copy(d.resolve("allah-client.json"), d.resolve("method-client.json"));
      String s = Files.readString(d.resolve("method-client.json"));
      check(s.equals("{\"Flappy Falke\":{\"enabled\":false},\"Method-Himmel\":{\"enabled\":true,\"Höhe der Kristalle\":40.0},\"Freunde\":[\"Falkenflug99\"]}"), "Einstellungen: " + s);
      check(Files.readString(d.resolve("allah-client.json")).equals(conf), "die alte Datei bleibt, wie sie war");

      Files.writeString(old.resolve("favoriten.txt"), "Falkenflug\nWüstenhimmel\nKill Aura\n");
      Umzug.copy(old.resolve("favoriten.txt"), now.resolve("favoriten.txt"));
      s = Files.readString(now.resolve("favoriten.txt"));
      check(s.equals("Flappy Falke\nMethod-Himmel\nKill Aura\n"), "Favoriten: " + s.replace("\n", " | "));

      Files.writeString(old.resolve("rekorde.txt"), "Falkenflug=42\n");
      Umzug.copy(old.resolve("rekorde.txt"), now.resolve("rekorde.txt"));
      check(Files.readString(now.resolve("rekorde.txt")).equals("Falkenflug=42\n"), "der Rekord bleibt lesbar");

      Files.writeString(now.resolve("rekorde.txt"), "Falkenflug=50\n");
      Umzug.copy(old.resolve("rekorde.txt"), now.resolve("rekorde.txt"));
      check(Files.readString(now.resolve("rekorde.txt")).equals("Falkenflug=50\n"), "Neues wird nie überschrieben");
      System.out.println("ENDE Fehler=" + bad);
      System.exit(bad == 0 ? 0 : 1);
   }
}
