package allahclient.core;

import allahclient.AllahClient;
import allahclient.modules.Hud;
import allahclient.modules.Pvp;
import allahclient.util.Targets;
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
   private static final Path DIR = allahclient.util.Env.CONFIG;
   private static final Path FILE = DIR.resolve("allah-client.json");
   private static final Path PROFILES = DIR.resolve("allah-client-profile");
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
                  AllahClient.LOG.warn("{}: \"{}\" ist unlesbar", var2, var6);
               }
            }
         }
      }
   }

   private static void save(Path var0, boolean var1) {
      JsonObject var2 = new JsonObject();
      var2.addProperty("_version", 5);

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

   private static final java.util.concurrent.ExecutorService WRITER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Allah-Config");
      t.setDaemon(true);
      return t;
   });

   private static void writeAsync(Path file, JsonObject data) {
      String json = GSON.toJson(data);
      WRITER.submit(() -> {
         try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, json);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
         } catch (Exception e) {
            AllahClient.LOG.error("Config konnte nicht gespeichert werden", e);
         }
      });
   }

   private static boolean load(Path var0, boolean var1) {
      if (!Files.exists(var0)) {
         return false;
      }

      try {
         JsonObject var2 = JsonParser.parseString(Files.readString(var0)).getAsJsonObject();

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
               if (var4.rules.keyMode.is(1) && !var4.key.none()) {
                  var6 = false;
               }

               if (var1) {
                  var4.set(var6, false);
               } else {
                  var4.loadEnabled(var6);
               }
            }
         }

         int var8 = var2.has("_version") ? var2.get("_version").getAsInt() : 0;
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
         AllahClient.LOG.error("Config {} konnte nicht geladen werden", var0, var7);
         return false;
      }
   }

   public static void save() {
      dirtyTicks = -1;
      save(FILE, true);
   }

   /** Wie save(), wartet aber, bis wirklich geschrieben ist. Für den Moment beim Entfernen des Clients. */
   public static void saveBlocking() {
      save();

      try {
         WRITER.submit(() -> {}).get(3L, java.util.concurrent.TimeUnit.SECONDS);
      } catch (Exception var1) {
      }
   }

   /** Ziel-Anzeige aus, dafür stehen Totems über den Spielern. Wer den Pop Counter aus hatte, bekommt keine Meldungen dazu. */
   private static void totems() {
      for (Module m : Modules.ALL) {
         if (m instanceof Hud.TargetHud) {
            m.set(false, false);
         } else if (m instanceof allahclient.modules.Render.PopCounter p && !p.enabled()) {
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
      allahclient.util.Favorites.load();
   }

   private static Path profile(String var0) {
      return PROFILES.resolve(var0.replaceAll("[^\\p{L}\\p{N} _.-]", "_") + ".json");
   }

   public static void saveProfile(String var0) {
      save(profile(var0), false);
   }

   public static boolean loadProfile(String var0) {
      boolean ok = load(profile(var0), true);
      allahclient.util.Favorites.load();
      return ok;
   }

   public static void deleteProfile(String var0) {
      try {
         Files.deleteIfExists(profile(var0));
      } catch (Exception var2) {
         AllahClient.LOG.warn("Profil {}", var0, var2);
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
            AllahClient.LOG.warn("Profile", var6);
         }
      }

      return var0;
   }
}
