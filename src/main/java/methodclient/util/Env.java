package methodclient.util;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

/** Umgebung ohne Mod-Loader: der Client läuft als Fabric-Mod und live injiziert gleich. */
public final class Env {
   public static final Path CONFIG = Minecraft.getInstance().gameDirectory.toPath().resolve("config");

   private Env() {
   }

   /** Datei aus unserer Jar. Live injiziert kennt der Klassenlader sie nicht, dann kommt sie direkt aus der Jar. */
   public static InputStream open(String path) throws java.io.IOException {
      var jar = methodclient.live.Live.jar;
      return jar == null ? Env.class.getResourceAsStream(path) : java.nio.file.Files.newInputStream(jar.getPath(path));
   }

   public static String version() {
      try (InputStream in = open("/methodclient.version")) {
         return in == null ? "?" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
      } catch (java.io.IOException e) {
         return "?";
      }
   }

   public static boolean has(String cls) {
      try {
         Class.forName(cls, false, Env.class.getClassLoader());
         return true;
      } catch (Throwable e) {
         return false;
      }
   }
}
