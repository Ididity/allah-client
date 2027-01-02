package methodclient.core;

import methodclient.MethodClient;
import methodclient.modules.Client;
import methodclient.modules.Hud;
import methodclient.modules.Pvp;
import methodclient.render.Theme;
import methodclient.util.Targets;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private static final Path DIR = methodclient.util.Env.CONFIG;
   private static final Path FILE = DIR.resolve("method-client.json");
   private static final Path PROFILES = DIR.resolve("method-client-profile");
   private static int dirtyTicks = -1;

   private Config() {
   }

   public static void markDirty() {
      dirtyTicks = 40;
   }

   public static void tick() {
      if (dirtyTicks >= 0 && dirtyTicks-- == 0) {
         save();
      }
   }

   private static String id(Setting var0, List<Setting> var1) {
      int var2 = 0;

      for (Setting var4 : var1) {
         if (var4 == var0) {
            break;
         }

         if (var4.name.equals(var0.name)) {
            var2++;
         }
      }

      return var2 == 0 ? var0.name : var0.name + "#" + var2;
   }

   private static JsonObject write(List<Setting> var0) {
      JsonObject var1 = new JsonObject();

      for (Setting var3 : var0) {
         JsonElement var4 = var3.save();
         if (var4 != null) {
            var1.add(id(var3, var0), var4);
         }
      }

      return var1;
   }

   private static void read(List<Setting> var0, JsonElement var1, String var2) {
      if (var1 != null && var1.isJsonObject()) {
         JsonObject var3 = var1.getAsJsonObject();

         for (Setting var5 : var0) {
            String var6 = id(var5, var0);
            if (var3.has(var6)) {
               try {
                  var5.load(var3.get(var6));
               } catch (Exception var8) {
                  MethodClient.LOG.warn("{}: \"{}\" ist unlesbar", var2, var6);
               }
            }
         }
      }
   }

   private static void save(Path var0, boolean var1) {
      JsonObject var2 = new JsonObject();
      var2.addProperty("_version", 6);

      for (Module var4 : Modules.ALL) {
         if (var1 || var4.category != Category.CLIENT) {
            JsonObject var5 = new JsonObject();
            var5.addProperty("an", var4.enabled());
            var5.addProperty("favorit", var4.favorite);
            var5.add("taste", var4.key.save());
            var5.add("werte", write(var4.settings));
            var5.add("allgemein", write(var4.general));
            var2.add(var4.name, var5);
         }
      }

      // Serialisieren und auf die Platte schreiben läuft im Hintergrund, damit das Spiel nicht kurz hängt
      writeAsync(var0, var2);
   }

   private static final methodclient.util.Worker WRITER = new methodclient.util.Worker("Method-Config", Thread.NORM_PRIORITY);

   private static void write(Runnable r) {
      if (WRITER.submit(r) == null) {
         r.run();
      }
   }

   private static void writeAsync(Path file, JsonObject data) {
      String json = GSON.toJson(data);
      write(() -> {
         try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, json);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
         } catch (Exception e) {
            MethodClient.LOG.error("Config konnte nicht gespeichert werden", e);
         }
      });
   }

   private static boolean load(Path var0, boolean var1) {
      if (!Files.exists(var0)) {
         return false;
      }

      try {
         JsonObject var2 = JsonParser.parseString(Files.readString(var0)).getAsJsonObject();
         int var8 = var2.has("_version") ? var2.get("_version").getAsInt() : 0;
         if (var8 < 6) {
            try {
               six(var2);
            } catch (RuntimeException e) {
               MethodClient.LOG.warn("Alte Einstellungen ließen sich nicht ganz übernehmen", e);
            }
         }

         for (Module var4 : Modules.ALL) {
            if (var2.has(var4.name)) {
               JsonObject var5 = var2.getAsJsonObject(var4.name);
               read(var4.settings, var5.get("werte"), var4.name);
               read(var4.general, var5.get("allgemein"), var4.name);
               if (var5.has("favorit")) {
                  var4.favorite = var5.get("favorit").getAsBoolean();
               }

               if (var5.has("taste")) {
                  var4.key.load(var5.get("taste"));
               }

               boolean var6 = var5.has("an") && var5.get("an").getAsBoolean();
               // Ein Spiel soll nicht aufgehen, nur weil es in einem alten Profil noch auf "an" stand
               if (var4.opens() || var4.rules.keyMode.is(1) && !var4.key.none()) {
                  var6 = false;
               }

               if (var1) {
                  var4.set(var6, false);
               } else {
                  var4.loadEnabled(var6);
               }
            }
         }

         if (var8 < 2) {
            Hud.migrate();
         }

         if (var8 < 3) {
            singleplayer();
         }

         if (var8 < 4) {
            dhand();
         }

         if (var8 < 5) {
            totems();
         }

         return true;
      } catch (Exception var7) {
         MethodClient.LOG.error("Config {} konnte nicht geladen werden", var0, var7);
         return false;
      }
   }

   public static void save() {
      dirtyTicks = -1;
      save(FILE, true);
      style();
      methodclient.util.Learn.flush();
   }

   private static String told = "";

   /** Die Windows-App sieht aus wie der Client. Stil und Farbe liest sie aus einer Datei neben den Favoriten. */
   private static void style() {
      Client.Menu m = Modules.get(Client.Menu.class);
      boolean rainbow = m.tint.value == Theme.OWN && m.paint.rainbow;
      String s = Theme.pick("method " + (rainbow ? "regenbogen" : String.format("#%06X", Theme.plate() & 0xFFFFFF)), "cyber", "wueste");
      if (!s.equals(told)) {
         told = s;
         write(() -> {
            try {
               Path f = methodclient.util.Favorites.FILE.resolveSibling("stil.txt");
               Files.createDirectories(f.getParent());
               Files.writeString(f, s);
            } catch (Exception e) {
               MethodClient.LOG.warn("Stil konnte nicht gespeichert werden", e);
            }
         });
      }
   }

   /** Wie save(), wartet aber, bis wirklich geschrieben ist. Für den Moment beim Entfernen des Clients. */
   public static void saveBlocking() {
      save();

      try {
         WRITER.submit(() -> {}).get(3L, java.util.concurrent.TimeUnit.SECONDS);
      } catch (Exception var1) {
      }
   }

   /** Zusammengelegte Module, umbenannte Einstellungen und neue Vorgaben seit 1.9.15. Neue Vorgaben gelten nur, wo noch die alte stand. */
   private static void six(JsonObject all) {
      // Auto Mine gab es zweimal. Das mit der gehaltenen Maustaste gehört jetzt zum Auto Clicker
      JsonObject from = part(all, "Auto Mine"), to = part(all, "Auto Clicker");
      if (from != null && values(from).has("Wann")) {
         if (to != null && move(from, to)) {
            values(to).addProperty("Links: klicken oder halten", 1 + values(from).get("Wann").getAsInt());
         }

         all.remove("Auto Mine");
      }

      from = part(all, "Auto Smash");
      to = part(all, "Stun Slam");
      if (from != null && to != null && move(from, to)) {
         values(to).addProperty("Von selbst zuschlagen", true);
         if (values(from).has("Ab Fallhöhe")) {
            values(to).add("Ab Fallhöhe", values(from).get("Ab Fallhöhe"));
         }
      }

      from = part(all, "Schadens-Vorschau");
      to = part(all, "Schadens-Zahlen");
      if (from != null && to != null && on(from) && (!values(from).has("Auch Schaden neben dem Gegner") || values(from).get("Auch Schaden neben dem Gegner").getAsBoolean())) {
         to.addProperty("an", true);
      }

      from = part(all, "Auto Dtap");
      to = part(all, "Auto T-Tap");
      if (from != null && to != null) {
         JsonObject tap = values(to);
         if (on(from) && values(from).has("Art") && values(from).get("Art").getAsInt() == 1) {
            // Die Dtap-Taste hat bisher den T-Tap gestartet
            tap.addProperty("Start", 1);
            tap.add("Taste", values(from).get("Makro-Taste"));
            to.addProperty("an", true);
            from.addProperty("an", false);
         }

         most(tap, "Nach jedem Setzen", "Nach Obsidian 1", "Nach Crystal 1", "Nach Obsidian 2", "Nach jedem letzten Crystal");
         most(tap, "Nach jedem Sprengen", "Nach dem Sprengen", "Zwischen den letzten zwei");
      }

      swap(all, "Stun Slam", "Reichweite", 3.2, 3.0);
      swap(all, "TNT Cart", "Gegner-Reichweite", 5.0, 4.5);
      swap(all, "Crystal Aura", "Höchst-Schaden an mir", 8.0, 12.0);
      swap(all, "Crystal Aura", "Gegner- zu Eigenschaden", 1.0, 1.5);
   }

   private static JsonObject part(JsonObject all, String module) {
      return all.has(module) && all.get(module).isJsonObject() ? all.getAsJsonObject(module) : null;
   }

   private static JsonObject values(JsonObject module) {
      if (!module.has("werte")) {
         module.add("werte", new JsonObject());
      }

      return module.getAsJsonObject("werte");
   }

   private static boolean on(JsonObject module) {
      return module.has("an") && module.get("an").getAsBoolean();
   }

   /** Übernimmt an/aus, Favorit und Taste vom alten Modul, wenn es überhaupt benutzt wurde. */
   private static boolean move(JsonObject from, JsonObject to) {
      boolean key = from.has("taste") && from.get("taste").isJsonArray() && !from.getAsJsonArray("taste").isEmpty();
      if (!on(from) && !key || on(to)) {
         return false;
      }

      to.addProperty("an", on(from));
      if (key) {
         to.add("taste", from.get("taste"));
         if (from.has("allgemein")) {
            to.add("allgemein", from.get("allgemein"));
         }
      }

      if (from.has("favorit") && from.get("favorit").getAsBoolean()) {
         to.addProperty("favorit", true);
      }

      return true;
   }

   /** Mehrere alte Zeiten werden eine: die längste zählt. */
   private static void most(JsonObject values, String name, String... old) {
      double most = -1.0;

      for (String o : old) {
         if (values.has(o)) {
            most = Math.max(most, values.get(o).getAsDouble());
         }
      }

      if (most >= 0.0) {
         values.addProperty(name, most);
      }
   }

   private static void swap(JsonObject all, String module, String name, double old, double now) {
      JsonObject m = part(all, module);
      if (m != null && values(m).has(name) && Math.abs(values(m).get(name).getAsDouble() - old) < 1.0E-6) {
         values(m).addProperty(name, now);
      }
   }

   /** Ziel-Anzeige aus, dafür stehen Totems über den Spielern. Wer den Pop Counter aus hatte, bekommt keine Meldungen dazu. */
   private static void totems() {
      for (Module m : Modules.ALL) {
         if (m instanceof Hud.TargetHud) {
            m.set(false, false);
         } else if (m instanceof methodclient.modules.Render.PopCounter p && !p.enabled()) {
            p.message.value = false;
            p.set(true, false);
         }
      }
   }

   private static void dhand() {
      for (Module var1 : Modules.ALL) {
         for (Setting var3 : var1.settings) {
            if (var1 instanceof Pvp.DoubleHand && var3 instanceof Setting.Bool var4 && var4.name.equals("Nur wenn die Nebenhand kein Totem hat")) {
               var4.value = true;
            }
         }
      }
   }

   private static void singleplayer() {
      for (Targets var1 : Targets.ALL) {
         var1.monsters.value = true;
      }

      for (Module var6 : Modules.ALL) {
         for (Setting var3 : var6.settings) {
            if (var3 instanceof Setting.Bool var4 && var4.name.equals("Nur gegen Spieler")) {
               var4.value = false;
            }

            if (var6 instanceof Pvp.MaceDamage && var3.name.equals("Angriffs-Ladung")) {
               var3.reset();
            }
         }
      }
   }

   public static void load() {
      load(FILE, false);
      methodclient.util.Favorites.load();
   }

   private static Path profile(String var0) {
      return PROFILES.resolve(var0.replaceAll("[^\\p{L}\\p{N} _.-]", "_") + ".json");
   }

   public static void saveProfile(String var0) {
      save(profile(var0), false);
   }

   public static boolean loadProfile(String var0) {
      boolean ok = load(profile(var0), true);
      methodclient.util.Favorites.load();
      return ok;
   }

   public static void deleteProfile(String var0) {
      try {
         Files.deleteIfExists(profile(var0));
      } catch (Exception var2) {
         MethodClient.LOG.warn("Profil {}", var0, var2);
      }
   }

   public static List<String> profiles() {
      ArrayList<String> var0 = new ArrayList<>();
      if (Files.isDirectory(PROFILES)) {
         try (Stream<java.nio.file.Path> var1 = Files.list(PROFILES)) {
            var1.map(var0x -> var0x.getFileName().toString())
               .filter(var0x -> var0x.endsWith(".json"))
               .map(var0x -> var0x.substring(0, var0x.length() - 5))
               .sorted()
               .forEach(var0::add);
         } catch (Exception var6) {
            MethodClient.LOG.warn("Profile", var6);
         }
      }

      return var0;
   }
}
