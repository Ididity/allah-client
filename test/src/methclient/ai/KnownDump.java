package methclient.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Schreibt das Wörterbuch aus dem Spiel in eine Datei. Damit prüft OrdersTest Sätze, ohne dass ein Spiel läuft. */
public final class KnownDump {
   private KnownDump() {
   }

   public static void write(Path to) {
      Book b = Known.words();
      Gson g = new Gson();
      JsonObject o = new JsonObject();
      o.add("modules", g.toJsonTree(b.modules));
      o.add("fixed", g.toJsonTree(b.fixed));
      o.add("items", g.toJsonTree(b.items));
      o.add("mobs", g.toJsonTree(b.mobs));
      o.add("craftable", g.toJsonTree(b.craftable));
      o.add("minable", g.toJsonTree(b.minable));
      JsonArray l = new JsonArray();
      b.settings.forEach((m, all) -> all.forEach((k, c) -> {
         JsonObject x = new JsonObject();
         x.addProperty("module", m);
         x.addProperty("key", k);
         x.addProperty("name", c.name());
         x.addProperty("kind", String.valueOf(c.kind()));
         x.addProperty("main", c.main());
         x.add("options", g.toJsonTree(c.options()));
         l.add(x);
      }));
      o.add("settings", l);
      try {
         Files.writeString(to, g.toJson(o));
      } catch (IOException e) {
         throw new java.io.UncheckedIOException(e);
      }
   }
}
