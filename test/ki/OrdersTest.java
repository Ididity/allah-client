package methclient.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Prüft, welche Aufträge Methy aus einem Satz macht. OrdersTest namen.json auftraege.txt, oder mit einem Satz als drittem Wort. */
public final class OrdersTest {
   static Book book(Path p) throws Exception {
      JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
      Book b = new Book();
      o.getAsJsonObject("modules").entrySet().forEach(e -> b.modules.put(e.getKey(), e.getValue().getAsString()));
      o.getAsJsonArray("fixed").forEach(e -> b.fixed.add(e.getAsString()));
      o.getAsJsonObject("items").entrySet().forEach(e -> b.items.put(e.getKey(), e.getValue().getAsString()));
      o.getAsJsonObject("mobs").entrySet().forEach(e -> b.mobs.put(e.getKey(), e.getValue().getAsString()));
      o.getAsJsonArray("craftable").forEach(e -> b.craftable.add(e.getAsString()));
      o.getAsJsonArray("minable").forEach(e -> b.minable.add(e.getAsString()));
      for (JsonElement e : o.getAsJsonArray("settings")) {
         JsonObject x = e.getAsJsonObject();
         List<String> opt = new ArrayList<>();
         x.getAsJsonArray("options").forEach(q -> opt.add(q.getAsString()));
         b.setting(x.get("module").getAsString(), new Book.Conf(x.get("name").getAsString(), x.get("kind").getAsString().charAt(0), x.get("main").getAsBoolean(), opt), x.get("key").getAsString());
      }

      b.players = Map.of("steve_99", "Steve_99", "1234", "1234", "alex", "Alex");
      b.places = Map.of("farm", "Farm", "basis", "Basis", "tod", "Tod");
      b.profiles = Map.of("pvp", "PvP", "test1", "Test 1");
      return b;
   }

   static String say(List<Order> l) {
      StringBuilder b = new StringBuilder();
      if (l != null) {
         l.forEach(o -> b.append(b.isEmpty() ? "" : "; ").append(o));
      }

      return b.toString();
   }

   public static void main(String[] a) throws Exception {
      Book b = book(Path.of(a[0]));
      if (a.length > 2) {
         System.out.println(say(Orders.split(a[2], b)));
         return;
      }

      int bad = 0, n = 0;
      long t = System.nanoTime(), most = 0;
      String slow = "";
      for (String l : Files.readAllLines(Path.of(a[1]))) {
         if (l.isBlank() || l.startsWith("#")) {
            continue;
         }

         int e = l.lastIndexOf('|');
         String q = l.substring(0, e), want = l.substring(e + 1);
         long s = System.nanoTime();
         String is = say(Orders.split(q, b));
         s = System.nanoTime() - s;
         if (s > most && n > 20) {
            most = s;
            slow = q;
         }

         n++;
         if (!is.equals(want)) {
            bad++;
            System.out.println("FALSCH: " + q + "\n   soll " + want + "\n   ist  " + is);
         }
      }

      System.out.println(bad + " von " + n + " falsch, im Schnitt " + (System.nanoTime() - t) / 1000000L / Math.max(1, n) + " ms, am längsten " + most / 1000000L + " ms: " + slow);
   }
}
