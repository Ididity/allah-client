package methodclient.core;

import methodclient.MethodClient;
import methodclient.modules.Client;
import methodclient.render.Theme;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;

public final class Lang {
   public static final Path OWN = methodclient.util.Env.CONFIG.resolve("method-client-sprache.json");
   private static final Map<String, String> EN = new HashMap<>();
   private static Map<String, String> own;
   /** Was im Cyber-Stil anders heißt. Gespeichert wird immer der Name aus dem Stil Method, sonst gingen beim Wechseln Einstellungen verloren. */
   private static final Map<String, String> CYBER = Map.ofEntries(
      Map.entry("Landschaft", "Neon-Stadt"),
      Map.entry("Beim Start von Minecraft setzt sich METHOD aus geschliffenen Splittern zusammen.", "Neon-Buchstaben über der Stadt beim Start von Minecraft."),
      Map.entry("Glitzer in der Luft", "Funken in der Luft"),
      Map.entry("Eine Landschaft in deiner Farbe mit METHOD aus geschliffenem Stein als Hintergrund im Startbildschirm und in den anderen Menüs.", "Neon-Stadt mit leuchtenden Buchstaben als Hintergrund im Startbildschirm und in den anderen Menüs."),
      Map.entry("Als Method Client beschriften", "Als Cyber Client beschriften"),
      Map.entry("Macht aus \"Minecraft Java Edition\" unten links \"Method Client\" und aus dem gelben Spruch einen Cheat-Spruch", "Macht aus \"Minecraft Java Edition\" unten links \"Cyber Client\" und aus dem gelben Spruch einen Cheat-Spruch"),
      Map.entry("Geschliffene Knöpfe", "Neon-Knöpfe"),
      Map.entry("Zeigeruhr mit geschliffenem Rand.", "Leuchtende Zeigeruhr."),
      Map.entry("Farbiger Rand", "Neon-Rand"),
      Map.entry("Farbstreifen am Rand", "Neonstreifen am Rand"),
      Map.entry("Das Method-Client-Logo oben im Bild.", "Das Cyber-Client-Logo oben im Bild."),
      Map.entry("Wandernder Farbverlauf", "Wandernder Neon-Verlauf"),
      Map.entry("Method-Himmel", "Cyber-Himmel"),
      Map.entry("Eigener Himmel in deiner Farbe: Kristallkämme am Horizont, Polarlicht und eine Sonne mit Ring.", "Eigener Himmel im Cyber-Stil: Neon-Stadt am Horizont, Polarlicht und Sternennacht."),
      Map.entry("Polarnacht", "Neon-Nacht"),
      Map.entry("Höhe der Kristalle", "Höhe der Häuser"),
      Map.entry("Leicht: ohne Polarlicht, Funkeln und Milchstraße. Normal: ohne Glitzer in der Luft. Schön: alles, kostet am meisten FPS", "Leicht: ohne Gleiter, Polarlicht und Gitter, weniger Fenster. Normal: ohne Lichtstrahlen, gröbere Fenster. Schön: alles, kostet am meisten FPS"),
      Map.entry("Polarlicht und Funkeln", "Polarlicht, Gleiter und Lichtstrahlen"),
      Map.entry("Schleierwolken", "Wolken und Polarlicht"),
      Map.entry("Bei Regen trüber Himmel", "Bei Regen dichter Nebel"),
      Map.entry("Splitter", "Neonfunken"),
      Map.entry("Funken und Töne bei deinen Treffern, Blitz oder Splitterregen bei einem Sieg.", "Funken und Töne bei deinen Treffern, Blitz oder Neonregen bei einem Sieg."),
      Map.entry("Splitterregen", "Neonregen"),
      Map.entry("Kreisende Kristalle oder ein Ring um deine Figur (siehst nur du).", "Kreisende Leuchtperlen oder ein Ring um deine Figur (siehst nur du)."),
      Map.entry("Sonnenaufgang", "Dämmerung")
   );
   /** Dasselbe für den Stil Allah: alles heißt wieder wie im Allah Client. */
   private static final Map<String, String> SAND = Map.ofEntries(
      Map.entry("Muster im Menü", "Sternmuster im Menü"),
      Map.entry("Landschaft", "Wüste"),
      Map.entry("Passend zum Stil", "Geschwungen"),
      Map.entry("Beim Start von Minecraft setzt sich METHOD aus geschliffenen Splittern zusammen.", "Goldene Buchstaben in der Wüste beim Start von Minecraft."),
      Map.entry("Glitzer in der Luft", "Sand im Wind"),
      Map.entry("Eine Landschaft in deiner Farbe mit METHOD aus geschliffenem Stein als Hintergrund im Startbildschirm und in den anderen Menüs.", "Wüste mit goldenen Buchstaben als Hintergrund im Startbildschirm und in den anderen Menüs."),
      Map.entry("Als Method Client beschriften", "Als Allah Client beschriften"),
      Map.entry("Macht aus \"Minecraft Java Edition\" unten links \"Method Client\" und aus dem gelben Spruch einen Cheat-Spruch", "Macht aus \"Minecraft Java Edition\" unten links \"Allah Client\" und aus dem gelben Spruch einen Cheat-Spruch"),
      Map.entry("Geschliffene Knöpfe", "Goldene Knöpfe"),
      Map.entry("Zeigeruhr mit geschliffenem Rand.", "Goldene Zeigeruhr."),
      Map.entry("Farbiger Rand", "Goldener Rand"),
      Map.entry("Farbstreifen am Rand", "Goldstreifen am Rand"),
      Map.entry("Das Method-Client-Logo oben im Bild.", "Das Allah-Client-Logo oben im Bild."),
      Map.entry("Logo davor", "Sonnen-Logo"),
      Map.entry("Wandernder Farbverlauf", "Wandernder Goldverlauf"),
      Map.entry("Leuchtender Rahmen um den Block, den du anschaust.", "Goldener Rahmen um den Block, den du anschaust."),
      Map.entry("Method-Himmel", "Wüstenhimmel"),
      Map.entry("Eigener Himmel in deiner Farbe: Kristallkämme am Horizont, Polarlicht und eine Sonne mit Ring.", "Eigener Himmel im Wüstenstil: Dünen am Horizont, Abendsonne oder Sternennacht."),
      Map.entry("Heller Tag", "Goldener Tag"),
      Map.entry("Polarnacht", "Wüstennacht"),
      Map.entry("Höhe der Kristalle", "Höhe der Dünen"),
      Map.entry("Leicht: ohne Polarlicht, Funkeln und Milchstraße. Normal: ohne Glitzer in der Luft. Schön: alles, kostet am meisten FPS", "Leicht: ohne Karawane, Wellen und Milchstraße, gröbere Dünen. Normal: ohne Karawane und Wellen. Schön: alles, kostet am meisten FPS"),
      Map.entry("Polarlicht und Funkeln", "Karawane, Palmen und Festung"),
      Map.entry("Bei Regen trüber Himmel", "Bei Regen Sandsturm"),
      Map.entry("Splitter", "Goldfunken"),
      Map.entry("Funken und Töne bei deinen Treffern, Blitz oder Splitterregen bei einem Sieg.", "Funken und Töne bei deinen Treffern, Blitz oder Goldregen bei einem Sieg."),
      Map.entry("Splitterregen", "Goldregen"),
      Map.entry("Kreisende Kristalle oder ein Ring um deine Figur (siehst nur du).", "Kreisende Goldperlen oder ein Ring um deine Figur (siehst nur du)."),
      Map.entry("Ein leuchtender Ring breitet sich aus, wenn du springst.", "Ein goldener Ring breitet sich aus, wenn du springst."),
      Map.entry("Zieht ein leuchtendes Band hinter dir her.", "Zieht ein goldenes Band hinter dir her.")
   );
   public static final Set<String> MISSING = new LinkedHashSet<>();

   private Lang() {
   }

   private static void read(Reader r, Map<String, String> to) {
      JsonObject o = JsonParser.parseReader(r).getAsJsonObject();

      for (String k : o.keySet()) {
         to.put(k, o.get(k).getAsString());
      }
   }

   private static int mode() {
      Client.Menu m = Modules.get(Client.Menu.class);
      return m == null ? 0 : m.language.value;
   }

   public static boolean german() {
      int m = mode();
      if (m != 0) {
         return m == 1;
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getLanguageManager() != null) {
            String c = mc.getLanguageManager().getSelected();
            return c == null || c.startsWith("de") || c.equals("nds_de") || c.equals("bar") || c.equals("ksh") || c.equals("swg") || c.equals("sxu");
         } else {
            return true;
         }
      }
   }

   public static String t(String de) {
      if (de != null && !Theme.method()) {
         de = (Theme.sand() ? SAND : CYBER).getOrDefault(de, de);
      }

      if (de != null && !de.isEmpty() && !german()) {
         if (mode() == 3) {
            if (own == null) {
               loadOwn();
            }

            String s = own.get(de);
            if (s != null && !s.isBlank()) {
               return s;
            }
         }

         String s = EN.get(de);
         if (s == null) {
            if (MISSING.size() < 5000) {
               MISSING.add(de);
            }

            return de;
         } else {
            return s;
         }
      } else {
         return de;
      }
   }

   /** In dieser Sprache, egal welche im Client eingestellt ist. */
   public static String in(boolean german, String de, Object... a) {
      String s = german ? de : EN.getOrDefault(de, de);
      return a.length == 0 ? s : String.format(s, a);
   }

   public static String f(String de, Object... a) {
      return String.format(t(de), a);
   }

   /** Zahl mit so vielen Stellen nach dem Komma. Das eingebaute format ist für jedes Bild viel zu langsam. */
   public static String num(double v, int digits) {
      if (digits >= 0 && digits < 5 && Math.abs(v) < 1.0E9) {
         long p = 1L;

         for (int i = 0; i < digits; i++) {
            p *= 10L;
         }

         long q = Math.round(Math.abs(v) * p);
         StringBuilder b = new StringBuilder(12);
         if (v < 0.0) {
            b.append('-');
         }

         b.append(q / p);
         if (digits > 0) {
            b.append(german() ? ',' : '.');
            String r = Long.toString(q % p);

            for (int i = r.length(); i < digits; i++) {
               b.append('0');
            }

            b.append(r);
         }

         return b.toString();
      }

      return String.format(german() ? Locale.GERMANY : Locale.ROOT, "%." + digits + "f", v);
   }

   public static void loadOwn() {
      own = new HashMap<>();
      if (Files.exists(OWN)) {
         try (Reader r = Files.newBufferedReader(OWN)) {
            read(r, own);
         } catch (Exception e) {
            MethodClient.LOG.error("Eigene Sprachdatei ist kaputt", e);
         }
      }
   }

   public static void writeTemplate() {
      try {
         JsonObject o = new JsonObject();
         new TreeMap<>(EN).forEach(o::addProperty);
         if (!Files.exists(OWN)) {
            Files.writeString(OWN, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o));
         }

         own = null;
         Notify.good(t("Sprachdatei"), OWN.getFileName().toString());
      } catch (Exception e) {
         MethodClient.LOG.error("Sprachdatei", e);
      }
   }

   static {
      try (InputStream in = methodclient.util.Env.open("/assets/methodclient/sprache/en.json")) {
         if (in != null) {
            read(new InputStreamReader(in, StandardCharsets.UTF_8), EN);
         }
      } catch (Exception e) {
         MethodClient.LOG.error("Sprachdatei fehlt", e);
      }
   }
}
