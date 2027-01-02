package methodclient.util;

import methodclient.MethodClient;
import methodclient.core.Modules;
import methodclient.modules.Crystal;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Lernt beim Zocken mit: ob ein Crystal wirklich gepoppt hat, wie lange der Server braucht und wie sich ein Gegner bewegt.
 * Es sind nur ein paar Zahlen je Server und Spieler, und sie bleiben auf diesem PC.
 */
public final class Learn {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Path FILE = Env.CONFIG.resolve("method-client-gelernt.json");
   private static final int MOST = 300;

   /** Was auf einem Server gilt. */
   private static final class Place {
      /** So viel mehr Schaden als ausgerechnet braucht ein Pop hier. */
      double reserve;
      /** So viele Ticks antwortet der Server später, als es der Ping sagt. */
      double late;
      int shots;
      int pops;
      int tries;
      int good;
   }

   private static final Map<String, Place> places = new LinkedHashMap<>();
   private static final Map<UUID, int[]> people = new LinkedHashMap<>();
   private static Place here = new Place();
   private static String name = "";
   private static boolean loaded;
   private static int wait = -1;

   private Learn() {
   }

   private static final boolean NEVER = Boolean.getBoolean("methodclient.nolearn");

   public static boolean on() {
      if (NEVER) {
         return false;
      }

      Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
      return t != null && t.learns();
   }

   public static void tick() {
      if (wait >= 0 && wait-- == 0) {
         save();
      }

      if (mc.player == null || mc.player.tickCount % 20 != 1) {
         return;
      }

      load();
      ServerData s = mc.getCurrentServer();
      String now = s == null || s.ip == null ? "einzelspieler" : s.ip.toLowerCase(java.util.Locale.ROOT).trim();
      if (!now.equals(name)) {
         name = now;
         here = places.computeIfAbsent(now, k -> new Place());
      }
   }

   /** So viel Reserve soll jeder Crystal hier haben. */
   public static double reserve() {
      return on() ? here.reserve : 0.0;
   }

   /** Um so viele Ticks kommt die Antwort hier später als der Ping sagt. */
   public static int late() {
      return on() ? (int)Math.round(here.late) : 0;
   }

   /** Ein Crystal, der poppen sollte. spare: so viel Schaden war übrig. */
   public static void shot(double spare, boolean popped) {
      if (!on()) {
         return;
      }

      here.shots++;
      if (popped) {
         here.pops++;
         // Hat es auch mit weniger geklappt, darf die Reserve wieder kleiner werden
         here.reserve = Math.max(0.0, here.reserve * 0.98 - (spare < here.reserve ? 0.3 * (here.reserve - spare) : 0.0));
      } else {
         here.reserve = Math.min(5.0, here.reserve + Compat.clamp(0.35 * (spare + 0.5 - here.reserve), 0.0, 0.6));
      }

      dirty();
   }

   /** So viele Ticks hat ein Crystal von mir gebraucht, bis er da war, verglichen mit dem Ping. */
   static void answered(int more) {
      if (on() && Math.abs(more) <= 4) {
         here.late += (more - here.late) * 0.15;
         dirty();
      }
   }

   public static void done(boolean good) {
      if (on()) {
         here.tries++;
         here.good += good ? 1 : 0;
         dirty();
      }
   }

   /** {Mensch 0/1, Verzögerung in Ticks} oder null. */
   static int[] who(UUID id) {
      load();
      return on() ? people.get(id) : null;
   }

   static void who(UUID id, boolean human, int delay) {
      int[] p = people.get(id);
      if (!on() || p != null && p[0] == (human ? 1 : 0) && p[1] == delay) {
         return;
      }

      people.remove(id);
      people.put(id, new int[]{human ? 1 : 0, delay});
      while (people.size() > MOST) people.remove(people.keySet().iterator().next());

      dirty();
   }

   /** Kurz für die Anzeige: geklappt von versucht. */
   public static String text() {
      return here.tries == 0 ? "" : here.good + "/" + here.tries;
   }

   public static void forget() {
      places.clear();
      people.clear();
      here = new Place();
      places.put(name, here);
      dirty();
   }

   /** Beim Beenden: was noch nicht in der Datei steht, gleich speichern. */
   public static void flush() {
      if (wait >= 0) {
         wait = -1;
         save();
      }
   }

   private static void dirty() {
      if (wait < 0) {
         wait = 200;
      }
   }

   private static void load() {
      if (loaded) {
         return;
      }

      loaded = true;

      try {
         if (!Files.exists(FILE)) {
            return;
         }

         JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();

         for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("server").entrySet()) {
            JsonArray a = e.getValue().getAsJsonArray();
            Place p = new Place();
            p.reserve = Compat.clamp(a.get(0).getAsDouble(), 0.0, 5.0);
            p.late = Compat.clamp(a.get(1).getAsDouble(), -4.0, 4.0);
            p.shots = a.get(2).getAsInt();
            p.pops = a.get(3).getAsInt();
            p.tries = a.get(4).getAsInt();
            p.good = a.get(5).getAsInt();
            places.put(e.getKey(), p);
         }

         for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("spieler").entrySet()) {
            JsonArray a = e.getValue().getAsJsonArray();
            people.put(UUID.fromString(e.getKey()), new int[]{a.get(0).getAsInt(), Math.max(1, Math.min(20, a.get(1).getAsInt()))});
         }
      } catch (Exception e) {
         MethodClient.LOG.warn("Gelerntes ist unlesbar, fange neu an");
         places.clear();
         people.clear();
      }
   }

   private static void save() {
      JsonObject o = new JsonObject(), server = new JsonObject(), spieler = new JsonObject();
      places.forEach((k, p) -> {
         if (p.shots + p.tries > 0 || p.late != 0.0) {
            JsonArray a = new JsonArray();
            a.add(Math.round(p.reserve * 100.0) / 100.0);
            a.add(Math.round(p.late * 100.0) / 100.0);
            a.add(p.shots);
            a.add(p.pops);
            a.add(p.tries);
            a.add(p.good);
            server.add(k, a);
         }
      });
      people.forEach((k, p) -> {
         JsonArray a = new JsonArray();
         a.add(p[0]);
         a.add(p[1]);
         spieler.add(k.toString(), a);
      });
      o.add("server", server);
      o.add("spieler", spieler);
      String json = o.toString();
      Thread t = new Thread(() -> {
         try {
            Files.createDirectories(FILE.getParent());
            Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            Files.writeString(tmp, json);
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
         } catch (Exception e) {
            MethodClient.LOG.warn("Gelerntes konnte nicht gespeichert werden");
         }
      }, "Method-Lernen");
      t.setDaemon(true);
      t.start();
   }
}
