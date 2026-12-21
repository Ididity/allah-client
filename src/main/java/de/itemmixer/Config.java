package de.itemmixer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   public static final String DEFAULT_NAME = "Mein Mix";
   public String name = "Mein Mix";
   public Map<String, String> choices = new TreeMap<>();

   static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("itemmixer.json");
   }

   public static Config load() {
      try {
         if (Files.exists(file())) {
            Config c = GSON.fromJson(Files.readString(file()), Config.class);
            if (c != null) {
               if (c.choices == null) {
                  c.choices = new TreeMap<>();
               }

               if (c.name == null || c.name.isBlank()) {
                  c.name = "Mein Mix";
               }

               return c;
            }
         }
      } catch (Exception ex) {
         ItemMixer.LOG.warn("Einstellungen nicht lesbar, fange neu an", ex);
      }

      return new Config();
   }

   public static void save(String name, Map<Identifier, String> choices) {
      Config c = new Config();
      c.name = name != null && !name.isBlank() ? name : "Mein Mix";
      choices.forEach((k, v) -> c.choices.put(k.toString(), v));

      try {
         Files.createDirectories(file().getParent());
         Files.writeString(file(), GSON.toJson(c));
      } catch (Exception ex) {
         ItemMixer.LOG.warn("Einstellungen nicht gespeichert", ex);
      }
   }

   public static String cleanName(String s) {
      String r = s == null ? "" : s.replaceAll("[^\\p{L}\\p{N} _-]", "").replaceAll("\\s+", " ").trim();
      if (r.length() > 40) {
         r = r.substring(0, 40).trim();
      }

      return r.isEmpty() ? "Mein Mix" : r;
   }
}
