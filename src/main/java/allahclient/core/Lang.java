package allahclient.core;

import allahclient.AllahClient;
import allahclient.modules.Client;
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
   public static final Path OWN = allahclient.util.Env.CONFIG.resolve("allah-client-sprache.json");
   private static final Map<String, String> EN = new HashMap<>();
   private static Map<String, String> own;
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
            AllahClient.LOG.error("Eigene Sprachdatei ist kaputt", e);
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
         AllahClient.LOG.error("Sprachdatei", e);
      }
   }

   static {
      try (InputStream in = allahclient.util.Env.open("/assets/allahclient/sprache/en.json")) {
         if (in != null) {
            read(new InputStreamReader(in, StandardCharsets.UTF_8), EN);
         }
      } catch (Exception e) {
         AllahClient.LOG.error("Sprachdatei fehlt", e);
      }
   }
}
