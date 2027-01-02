package methodclient.ai;
import java.nio.file.*; import java.util.*;
public final class WishTest {
   public static void main(String[] a) throws Exception {
      String r = Files.readString(Path.of(a[0])); r = r.substring(r.indexOf("Diese gibt es: ") + 15).strip(); r = r.substring(0, r.length() - 1);
      List<String> names = new ArrayList<>(List.of(r.split(", "))); for (String n : r.split(", ")) if (n.startsWith("Auto ") && n.length() > 8 && !names.contains(n.substring(5))) names.add(n.substring(5));
      int bad = 0;
      for (String l : Files.readAllLines(Path.of(a[1]))) {
         if (l.isBlank()) continue;
         String[] p = l.split("\\|", -1);
         StringBuilder b = new StringBuilder();
         (a.length > 2 ? Wish.guess(p[0], names) : Wish.read(p[0], names)).forEach((n, on) -> b.append(b.isEmpty() ? "" : ", ").append(on ? "+" : "-").append(n));
         boolean ok = b.toString().equals(p[1].strip());
         if (!ok) { bad++; System.out.println("FALSCH: " + p[0] + "  soll " + p[1] + "  ist " + b); }
      }
      System.out.println(bad + " falsch");
   }
}
