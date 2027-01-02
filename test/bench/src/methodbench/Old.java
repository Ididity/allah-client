package methodbench;

import methodclient.core.Config;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import java.nio.file.Files;
import java.nio.file.Path;

/** Lädt Einstellungen, wie sie 1.9.14 gespeichert hat, und vergleicht, was davon ankommt. */
final class Old {
   private static int bad;

   private Old() {
   }

   static void check() {
      try {
         one("Taste, Auto Mine und Auto Smash an", """
            {"_version":5,
             "Auto Mine":{"an":true,"favorit":true,"taste":[[88]],"werte":{"Wann":1}},
             "Auto Clicker":{"an":false,"favorit":false,"taste":[],"werte":{"Linke Maustaste":12.0}},
             "Auto Smash":{"an":true,"favorit":false,"taste":[[71]],"werte":{"Ab Fallhöhe":4.0}},
             "Stun Slam":{"an":false,"favorit":false,"taste":[],"werte":{"Reichweite":3.2,"Von selbst zuschlagen":false,"Ab Fallhöhe":1.6}},
             "TNT Cart":{"an":false,"werte":{"Gegner-Reichweite":5.0}},
             "Schadens-Vorschau":{"an":true,"werte":{"Auch Schaden neben dem Gegner":true}},
             "Schadens-Zahlen":{"an":false,"werte":{}},
             "Auto Dtap":{"an":true,"werte":{"Art":1,"Makro-Taste":[[90]]}},
             "Auto T-Tap":{"an":false,"werte":{"Start":0,"Taste":[[66]],"Nach Obsidian 1":0,"Nach Crystal 1":2,"Nach Obsidian 2":1,"Nach jedem letzten Crystal":0,"Nach dem Sprengen":1,"Zwischen den letzten zwei":3}}}
            """,
            "Auto Clicker", "an", "true", "Auto Clicker", "taste", "88", "Auto Clicker", "Links: klicken oder halten", "2", "Auto Clicker", "Linke Maustaste", "12.0",
            "Auto Mine", "an", "false", "Stun Slam", "an", "true", "Stun Slam", "taste", "71", "Stun Slam", "Ab Fallhöhe", "4.0", "Stun Slam", "Von selbst zuschlagen", "true",
            "Stun Slam", "Reichweite", "3.0", "TNT Cart", "Gegner-Reichweite", "4.5", "Schadens-Zahlen", "an", "true", "Auto T-Tap", "an", "true", "Auto T-Tap", "Start", "1",
            "Auto T-Tap", "Taste", "90", "Auto Dtap", "an", "false", "Auto T-Tap", "Nach jedem Setzen", "2.0", "Auto T-Tap", "Nach jedem Sprengen", "3.0");
         one("Nichts davon benutzt, eigene Werte", """
            {"_version":5,
             "Auto Mine":{"an":false,"favorit":false,"taste":[],"werte":{"Wann":0}},
             "Auto Clicker":{"an":true,"favorit":false,"taste":[[82]],"werte":{"Linke Maustaste":9.0}},
             "Auto Smash":{"an":false,"favorit":false,"taste":[],"werte":{"Ab Fallhöhe":7.0}},
             "Stun Slam":{"an":true,"favorit":false,"taste":[],"werte":{"Reichweite":4.1,"Von selbst zuschlagen":false,"Ab Fallhöhe":2.5}},
             "TNT Cart":{"an":false,"werte":{"Gegner-Reichweite":3.5}},
             "Schadens-Vorschau":{"an":true,"werte":{"Auch Schaden neben dem Gegner":false}},
             "Schadens-Zahlen":{"an":false,"werte":{}},
             "Auto Dtap":{"an":true,"werte":{"Art":0,"Makro-Taste":[[90]]}},
             "Auto T-Tap":{"an":true,"werte":{"Start":0,"Taste":[[66]]}}}
            """,
            "Auto Clicker", "an", "true", "Auto Clicker", "taste", "82", "Auto Clicker", "Links: klicken oder halten", "0", "Auto Clicker", "Linke Maustaste", "9.0",
            "Stun Slam", "an", "true", "Stun Slam", "Ab Fallhöhe", "2.5", "Stun Slam", "Von selbst zuschlagen", "false", "Stun Slam", "Reichweite", "4.1",
            "TNT Cart", "Gegner-Reichweite", "3.5", "Schadens-Zahlen", "an", "false", "Auto T-Tap", "Start", "0", "Auto T-Tap", "Taste", "66", "Auto Dtap", "an", "true", "Auto Dtap", "Makro-Taste", "90");
         one("Neue Version bleibt, wie sie ist", """
            {"_version":6,
             "Auto Mine":{"an":true,"favorit":false,"taste":[[77]],"werte":{}},
             "Stun Slam":{"an":false,"werte":{"Reichweite":3.2}},
             "TNT Cart":{"an":false,"werte":{"Gegner-Reichweite":5.0}}}
            """,
            "Auto Mine", "taste", "77", "Stun Slam", "Reichweite", "3.2", "TNT Cart", "Gegner-Reichweite", "5.0");
         // Jeder Name darf nur einmal vorkommen, sonst teilen sich zwei Module ihre Einstellungen
         java.util.Set<String> names = new java.util.HashSet<>();

         for (Module m : Modules.ALL) {
            if (!names.add(m.name)) {
               say("Doppelter Name: " + m.name);
            }
         }
      } catch (Exception e) {
         say(e.toString());
      }

      System.out.println("[BENCH] EINSTELLUNGEN " + (bad == 0 ? "alles richtig" : bad + " falsch") + ", " + Modules.ALL.size() + " Module");
   }

   private static void one(String what, String json, String... want) throws Exception {
      for (Module m : Modules.ALL) {
         if (m.category != methodclient.core.Category.CLIENT) {
            m.set(false, false);
            m.key.binds.clear();
            m.settings.forEach(Setting::reset);
         }
      }

      Path p = methodclient.util.Env.CONFIG.resolve("method-client-profile").resolve("alt.json");
      Files.createDirectories(p.getParent());
      Files.writeString(p, json);
      if (!Config.loadProfile("alt")) {
         say(what + ": lässt sich nicht laden");
      }

      for (int i = 0; i < want.length; i += 3) {
         String has = "fehlt";

         for (Module m : Modules.ALL) {
            if (m.name.equals(want[i])) {
               if (want[i + 1].equals("an")) has = "" + m.enabled();
               else if (want[i + 1].equals("taste")) has = m.key.binds.isEmpty() ? "keine" : "" + m.key.binds.get(0)[0];

               for (Setting s : m.settings) {
                  if (s.name.equals(want[i + 1])) {
                     has = s instanceof Setting.Num n ? "" + n.value : s instanceof Setting.Bool b ? "" + b.value : s instanceof Setting.Mode o ? "" + o.value : s instanceof Setting.Key k ? k.binds.isEmpty() ? "keine" : "" + k.binds.get(0)[0] : "?";
                  }
               }
            }
         }

         if (!has.equals(want[i + 2])) {
            say(what + ": " + want[i] + " / " + want[i + 1] + " ist " + has + ", soll " + want[i + 2]);
         }
      }
   }

   private static void say(String s) {
      bad++;
      System.out.println("[BENCH] FALSCH " + s);
   }
}
