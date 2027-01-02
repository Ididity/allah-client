package methodclient.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/**
 * Hält den live injizierten Client aus der Spiel-Log heraus. quiet() sorgt dafür, dass ab der Injektion
 * keine Client-Zeilen mehr in latest.log landen. scrub() entfernt beim Entfernen die, die vorher schon drin waren.
 * Alles über Reflection, damit nichts von log4j fest im Code steht und es über alle Versionen läuft.
 */
public final class LogClean {
   /** Woran man eine Zeile des Clients erkennt (alles klein geschrieben). */
   private static final String[] MARKS = {"methodclient", "method client", "method-client", "cyber client", "itemmixer", "methodinjector", "[auto t-tap]"};
   private static boolean quieted;

   private LogClean() {
   }

   private static boolean ours(String lower) {
      for (String m : MARKS) {
         if (lower.contains(m)) {
            return true;
         }
      }

      return false;
   }

   /** Ab jetzt schreiben unsere Logger nichts mehr in die Spiel-Log. Einmal reicht. */
   public static void quiet() {
      if (quieted) {
         return;
      }

      try {
         Object ctx = Class.forName("org.apache.logging.log4j.LogManager").getMethod("getContext", boolean.class).invoke(null, false);
         Object config = ctx.getClass().getMethod("getConfiguration").invoke(ctx);
         Class<?> filterClass = Class.forName("org.apache.logging.log4j.core.Filter");
         Object filter = java.lang.reflect.Proxy.newProxyInstance(
            LogClean.class.getClassLoader(), new Class[]{filterClass}, (proxy, method, args) -> allow(method, args)
         );
         config.getClass().getMethod("addFilter", filterClass).invoke(config, filter);
         ctx.getClass().getMethod("updateLoggers").invoke(ctx);
         quieted = true;
      } catch (ReflectiveOperationException | RuntimeException var5) {
         // Nicht schlimm: dann bleiben höchstens ein paar Zeilen drin, die scrub() nachher entfernt
      }
   }

   /** Antwort des Filters: DENY für unsere Logger, sonst NEUTRAL. */
   private static Object allow(java.lang.reflect.Method method, Object[] args) throws ReflectiveOperationException {
      Class<?> res = Class.forName("org.apache.logging.log4j.core.Filter$Result");
      Object neutral = Enum.valueOf(res.asSubclass(Enum.class), "NEUTRAL");
      String name = method.getName();
      if (name.equals("getOnMatch") || name.equals("getOnMismatch")) {
         return neutral;
      }

      if (!name.equals("filter")) {
         return name.equals("toString") ? "MethodClientFilter" : (name.equals("isStarted") ? Boolean.TRUE : null);
      }

      // Verschiedene filter(...)-Formen: wir suchen den Logger-Namen im ersten LogEvent oder String-Argument
      String who = null;
      if (args != null) {
         for (Object a : args) {
            if (a != null && a.getClass().getName().contains("LogEvent")) {
               who = (String)a.getClass().getMethod("getLoggerName").invoke(a);
               break;
            }

            if (a instanceof String s && s.contains(".")) {
               who = s;
            }
         }
      }

      boolean mine = who != null && ours(who.toLowerCase(Locale.ROOT));
      return Enum.valueOf(res.asSubclass(Enum.class), mine ? "DENY" : "NEUTRAL");
   }

   /** Entfernt beim Uninject alle Client-Zeilen aus logs/latest.log. */
   public static void scrub() {
      Path log = Minecraft.getInstance().gameDirectory.toPath().resolve("logs").resolve("latest.log");
      if (!Files.exists(log)) {
         return;
      }

      // Die Datei-Appender kurz schließen, sonst schreibt log4j an alter Stelle weiter und reißt Lücken
      Object ctx = null;

      try {
         ctx = Class.forName("org.apache.logging.log4j.LogManager").getMethod("getContext", boolean.class).invoke(null, false);
         Object config = ctx.getClass().getMethod("getConfiguration").invoke(ctx);
         java.util.Map<?, ?> appenders = (java.util.Map<?, ?>)config.getClass().getMethod("getAppenders").invoke(config);

         for (Object app : appenders.values()) {
            if (app.getClass().getName().toLowerCase(Locale.ROOT).contains("file")) {
               try {
                  app.getClass().getMethod("stop").invoke(app);
               } catch (ReflectiveOperationException var12) {
               }
            }
         }
      } catch (ReflectiveOperationException | RuntimeException var13) {
      }

      try {
         List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
         List<String> keep = new ArrayList<>(lines.size());
         boolean drop = false;

         for (String line : lines) {
            String lower = line.toLowerCase(Locale.ROOT);
            // Mehrzeilige Stapelspuren (Exceptions) mitnehmen, solange sie eingerückt weitergehen
            boolean cont = line.startsWith("\t") || line.startsWith("    at ") || line.startsWith("Caused by") || line.startsWith("\tat ");
            if (!cont) {
               drop = ours(lower);
            }

            if (!drop) {
               keep.add(line);
            }
         }

         Files.write(log, keep, StandardCharsets.UTF_8);
      } catch (IOException var11) {
      }

      if (ctx != null) {
         try {
            // Alles neu aufbauen: die Appender öffnen die Datei wieder im Anhäng-Modus am neuen Ende
            ctx.getClass().getMethod("reconfigure").invoke(ctx);
         } catch (ReflectiveOperationException | RuntimeException var10) {
         }
      }
   }
}
