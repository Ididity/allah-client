package methodtest;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.gui.FalconScreen;
import methodclient.gui.Flight;
import methodclient.modules.Client;
import methodclient.modules.Minigames;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.KeyEvent;

/** Spielt Flappy Falke mit echten Tastendrücken. Mit -Dprobe.flug=true nur das, ohne Welt, samt Bildern von jeder Tageszeit. -Dprobe.stil=0,1,2 wählt die Stile. */
final class Games {
   private static ClientGameTestContext c;

   private Games() {
   }

   private static FalconScreen open(ClientGameTestContext ctx) {
      c = ctx;
      Module m = Modules.get(Minigames.Falcon.class);
      c.runOnClient(mc -> m.set(true, false));
      c.waitTicks(8);
      return c.computeOnClient(mc -> mc.gui.screen() instanceof FalconScreen s ? s : null);
   }

   /** Die Leertaste, so wie Minecraft sie meldet: ab 26.3 mit anderen Nummern. */
   private static KeyEvent key() {
      int k = methodclient.util.Compat.keyOut(32);
      //#if >=26.4
      return new KeyEvent(k, 57, 0, false);
      //#else
      return new KeyEvent(k, 57, 0);
      //#endif
   }

   /** Über Screen aufgerufen, denn nur diesen Namen übersetzt der Bau für 1.21.11 in der Test-Datei richtig. */
   private static void space(net.minecraft.client.gui.screens.Screen s) {
      s.keyPressed(key());
      s.keyReleased(key());
   }

   /** Ein Tick von einem Spieler, der nie tiefer als die Kante der nächsten Lücke sinkt. */
   private static boolean fly(FalconScreen s) {
      return c.computeOnClient(mc -> {
         Flight f = s.flight;
         if (f.phase != Flight.Phase.FLIES) {
            return false;
         }

         Flight.Column next = f.columns.stream().filter(q -> f.x(q) + Flight.WIDE + Flight.LIP > f.x() - Flight.R).findFirst().orElse(null);
         float low = next == null ? 160.0F : next.low() - Flight.R - 6.0F;
         // So tief wäre er beim nächsten Bild, hier im Test ist das manchmal erst nach 0,1 Sekunden
         if (f.y() + f.vy() * 0.1F + 5.0F > low) {
            space(s);
         }

         return true;
      });
   }

   private static Flight.Phase phase(FalconScreen s) {
      return c.computeOnClient(mc -> s.flight.phase);
   }

   /** Drückt die Leertaste, bis eine neue Runde läuft. */
   private static boolean start(FalconScreen s) {
      for (int i = 0; i < 900 && phase(s) != Flight.Phase.FLIES; i++) {
         c.runOnClient(mc -> space(s));
         c.waitTick();
      }

      return phase(s) == Flight.Phase.FLIES;
   }

   /** Fliegt, bis so viele Punkte da sind. Stürzt er ab, fängt er mit from Punkten neu an. */
   private static int until(FalconScreen s, int from, int points, int ticks) {
      for (int i = 0; i < ticks && c.computeOnClient(mc -> s.flight.score) < points; i++) {
         if (!fly(s)) {
            start(s);
            c.runOnClient(mc -> s.flight.score = from);
         }

         c.waitTick();
      }

      return c.computeOnClient(mc -> s.flight.score);
   }

   /** Für die große Runde: fliegt durch mindestens zwei Lücken, stürzt ab und fängt neu an. */
   static String check(ClientGameTestContext ctx) {
      FalconScreen s = open(ctx);
      if (s == null) {
         return "der Bildschirm ist nicht aufgegangen";
      }

      if (c.computeOnClient(mc -> Modules.get(Minigames.Falcon.class).enabled())) {
         return "das Modul bleibt eingeschaltet hängen";
      }

      start(s);
      int most = until(s, 0, 2, 4000);
      if (most < 2) {
         return "nur " + most + " Punkte";
      }

      c.takeScreenshot("mini-falkenflug-fliegt");
      // Loslassen: fällt herunter, und die Karte kommt
      for (int i = 0; i < 600 && c.computeOnClient(mc -> s.flight.phase != Flight.Phase.OVER); i++) {
         c.waitTick();
      }

      if (c.computeOnClient(mc -> s.flight.phase != Flight.Phase.OVER)) {
         return "ohne Flattern fällt er nicht herunter";
      }

      pause(1600);
      c.takeScreenshot("mini-falkenflug-vorbei");
      boolean kept = java.nio.file.Files.exists(methodclient.util.Favorites.FILE.resolveSibling("rekorde.txt"));
      boolean again = start(s) && c.computeOnClient(mc -> s.flight.score) == 0;
      return !kept ? "der Rekord wurde nicht gespeichert" : again ? "" : "die Leertaste startet keine neue Runde";
   }

   /** Echte Zeit, denn danach richtet sich das Spiel. */
   private static void pause(long ms) {
      long end = System.currentTimeMillis() + ms;
      while (System.currentTimeMillis() < end) {
         c.waitTick();
      }
   }

   /** Ohne Welt, im Startbildschirm: Aus dem Menü heraus starten, spielen, mit Esc zurück ins Menü. Dazu Bilder von jeder Tageszeit. */
   static void pictures(ClientGameTestContext ctx) {
      c = ctx;
      int wrong = 0;

      for (String q : System.getProperty("probe.stil", "0,1,2").split(",")) {
         int st = Integer.parseInt(q);
         c.runOnClient(mc -> {
            Modules.get(Client.Menu.class).style.value = st;
            mc.gui.setScreen(new methodclient.gui.ClickGui(mc.gui.screen()));
            methodclient.gui.ClickGui.show(Modules.get(Minigames.Falcon.class));
         });
         pause(900);
         c.takeScreenshot("flug-" + st + "-0-menue");
         c.runOnClient(mc -> Modules.get(Minigames.Falcon.class).toggle());
         c.waitTicks(3);
         FalconScreen s = c.computeOnClient(mc -> mc.gui.screen() instanceof FalconScreen f ? f : null);
         if (s == null) {
            System.out.println("[PROBE] FEHLER: Im Startbildschirm geht das Spiel nicht auf");
            wrong++;
            continue;
         }

         pause(700);
         c.takeScreenshot("flug-" + st + "-1-wartet");
         start(s);
         int now = until(s, 0, 2, 1500);
         c.takeScreenshot("flug-" + st + "-2-punkte" + now);

         for (int i = 1; i < 4; i++) {
            float sky = i;
            c.runOnClient(mc -> {
               Look.set(s, "sky", sky);
               s.flight.score = Math.max(s.flight.score, (int)sky * 10);
            });
            now = until(s, i * 10, i * 10 + 1, 400);
            c.takeScreenshot("flug-" + st + "-" + (i + 2) + "-punkte" + now);
         }

         for (int i = 0; i < 400 && phase(s) != Flight.Phase.FALLS && phase(s) != Flight.Phase.OVER; i++) {
            c.waitTick();
         }

         c.takeScreenshot("flug-" + st + "-6-sturz");
         pause(2000);
         c.takeScreenshot("flug-" + st + "-7-vorbei");
         c.runOnClient(mc -> mc.gui.screen().onClose());
         c.waitTicks(3);
         if (!c.computeOnClient(mc -> mc.gui.screen() instanceof methodclient.gui.ClickGui)) {
            System.out.println("[PROBE] FEHLER: Nach dem Spiel geht es nicht zurück ins Menü");
            wrong++;
         }

         c.runOnClient(mc -> mc.gui.screen().onClose());
         c.waitTicks(3);
      }

      c.runOnClient(mc -> Modules.get(Client.Menu.class).style.value = 0);
      System.out.println("[PROBE] ENDE Fehler=" + wrong);
   }
}
