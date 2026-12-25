package allahtest;

import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.ServerGate;
import allahclient.gui.ClickGui;
import allahclient.live.Live;
import java.util.concurrent.Callable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;

/** Prüft den live injizierten Client. live/test/TestAgent holt die Klasse ins laufende Spiel. */
public class LiveTest {
   private static int bad;

   private static void check(String what, boolean ok) {
      System.out.println("[PROBE] " + (ok ? "OK   " : "FAIL ") + what);
      if (!ok) bad++;
   }

   private static <T> T on(Callable<T> c) throws Exception {
      return Minecraft.getInstance().submit(() -> {
         try {
            return c.call();
         } catch (Exception e) {
            throw new RuntimeException(e);
         }
      }).get();
   }

   private static long active() throws Exception {
      return on(() -> Modules.ALL.stream().filter(m -> !m.harmless && m.active()).count());
   }

   public static void run(String phase) throws Exception {
      Minecraft mc = Minecraft.getInstance();
      switch (phase) {
         case "on" -> {
            check("Live an, in einer Welt", Live.on && on(() -> mc.level != null && ServerGate.allowed()));
            for (Module m : Modules.ALL) {
               if (m.switchable && !m.name.equals("Alles aus")) {
                  on(() -> { m.set(true, false); return 0; });
                  Thread.sleep(60);
               }
            }

            System.out.println("[PROBE] aktiv: " + on(() -> Modules.ALL.stream().filter(Module::active).count()) + " von " + Modules.ALL.size());
            for (Object[] g : new Object[][]{{"2b2t.org", true, false}, {"example.invalid", false, false}, {"example.invalid", true, true}, {"hugosmp.net", false, true}}) {
               on(() -> {
                  ServerGate.mustWarn((String)g[0], null);
                  if ((Boolean)g[2]) ServerGate.confirm((String)g[0], null);
                  ServerGate.pretendAddress = (String)g[0];
                  ServerGate.pretend = true;
                  return 0;
               });
               Thread.sleep(300);
               check("als " + g[0] + " -> " + g[1], on(ServerGate::allowed).equals(g[1]) && active() > 0 == (Boolean)g[1]);
            }

            on(() -> { ServerGate.pretend = false; mc.gui.setScreen(null); return 0; });
         }
         case "menu" -> on(() -> { mc.gui.setScreen(new ClickGui()); return 0; });
         case "cyber" -> on(() -> {
            Modules.get(allahclient.modules.Client.Menu.class).style.value = 1;
            mc.gui.setScreen(new ClickGui());
            return 0;
         });
         case "karten" -> on(() -> { mc.gui.setScreen(new allahclient.gui.Minigame.Blackjack(null)); return 0; });
         case "pause" -> { on(() -> { mc.gui.setScreen(new PauseScreen(true)); return 0; }); }
         case "zu" -> { on(() -> { mc.gui.setScreen(null); return 0; }); }
         case "off" -> {
            check("nach dem Entfernen läuft nichts mehr", !Live.on && active() == 0 && on(() -> mc.gui.screen() == null || !mc.gui.screen().getClass().getName().startsWith("allah")));
            java.nio.file.Path log = mc.gameDirectory.toPath().resolve("logs").resolve("latest.log");
            long spuren = 0;
            if (java.nio.file.Files.exists(log)) {
               for (String line : java.nio.file.Files.readAllLines(log, java.nio.charset.StandardCharsets.UTF_8)) {
                  String low = line.toLowerCase(java.util.Locale.ROOT);
                  if (low.contains("allahclient") || low.contains("itemmixer") || low.contains("allah client") || low.contains("cyber client") || low.contains("[auto t-tap]")) {
                     spuren++;
                     if (spuren <= 3) System.out.println("[PROBE] Rest-Spur: " + line);
                  }
               }
            }
            check("keine Client-Spuren mehr in latest.log (" + spuren + ")", spuren == 0);
            java.util.List<String> threads = Thread.getAllStackTraces().keySet().stream().map(Thread::getName).filter(n -> n.startsWith("Allah")).sorted().toList();
            System.out.println("[PROBE] Threads danach: " + threads);
            check("Rechen-Threads sind weg", !threads.contains("Allah-Plan") && !threads.contains("Allah-Himmel"));
         }
         case "leave" -> { mc.execute(Live::remove); Thread.sleep(3000); }
         case "again" -> {
            Thread.sleep(500);
            check("erneut injiziert, Einstellungen noch da", Live.on && active() > 20);
         }
         default -> check("unbekannt " + phase, false);
      }

      System.out.println("[PROBE] Phase " + phase + " fertig, Fehler=" + bad);
   }
}
