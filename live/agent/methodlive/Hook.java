package methodlive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ein Eingriff in eine Minecraft-Methode. Arten:
 * HEAD (V), CUT (kann abbrechen), RET / TAIL (vor dem Ende), VAL (ändert den Rückgabewert), VAR (ändert ein Argument),
 * AFTER (ändert das Ergebnis eines Befehls), BEFORE (vor einem Befehl), PAST (danach), WRAP (ersetzt einen Aufruf).
 */
public record Hook(String kind, String target, String name, String desc, String owner, String hook, String hookDesc, String extra, boolean optional) {
   public String line() {
      return String.join("\t", this.kind, this.target, this.name, this.desc, this.owner, this.hook, this.hookDesc, this.extra, this.optional ? "1" : "0");
   }

   public static Map<String, List<Hook>> read(String text) {
      Map<String, List<Hook>> m = new LinkedHashMap<>();
      for (String l : text.split("\n")) {
         if (!l.isBlank()) {
            String[] p = l.split("\t", -1);
            m.computeIfAbsent(p[1], k -> new ArrayList<>()).add(new Hook(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8].trim().equals("1")));
         }
      }

      return m;
   }
}
