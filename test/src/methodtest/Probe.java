package methodtest;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.ServerGate;
import methodclient.gui.ClickGui;
import methodclient.gui.ConfirmScreen;
import methodclient.gui.IntroScreen;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Startet das echte Spiel, prüft die Server-Freigabe und lässt alle Module laufen. */
public class Probe implements FabricClientGameTest {
   private static int bad;

   private static void check(String what, boolean ok) {
      System.out.println("[PROBE] " + (ok ? "OK   " : "FAIL ") + what);
      if (!ok) bad++;
   }

   @Override
   public void runTest(ClientGameTestContext c) {
      c.waitTicks(20);
      if (Look.wanted()) {
         Look.before(c);
         try (var w = c.worldBuilder().create()) {
            c.waitTicks(40);
            Look.world(c, w);
         }
         System.out.println("[PROBE] ENDE Fehler=0");
         return;
      }

      if (Boolean.getBoolean("probe.flug")) {
         Games.pictures(c);
         return;
      }

      if (!Boolean.getBoolean("probe.combo")) this.menus(c);
      this.world(c);
   }

   /** Alles vor der Welt. Bei einzelnen Messungen ausgelassen, die große Runde prüft es weiter jedes Mal. */
   private void menus(ClientGameTestContext c) {
      c.takeScreenshot("1-titel");
      c.runOnClient(mc -> mc.gui.setScreen(new IntroScreen(mc.gui.screen())));
      c.waitTicks(60);
      c.takeScreenshot("2-intro");
      check("2b2t frei", ServerGate.free("2b2t.org") && ServerGate.free("play.2b2t.org:25565") && ServerGate.free("2B2T.org."));
      check("Nachahmer nicht frei", !ServerGate.free("evil2b2t.org") && !ServerGate.free("2b2t.org.evil.com") && !ServerGate.free(null));
      check("2b2t ohne Warnung", c.computeOnClient(mc -> !ServerGate.mustWarn("2b2t.org", null)));
      check("fremder Server warnt", c.computeOnClient(mc -> ServerGate.mustWarn("example.invalid", null)));
      check("hugosmp gesperrt", c.computeOnClient(mc -> { ServerGate.confirm("hugosmp.net", null); return ServerGate.mustWarn("hugosmp.net", null); }));
      check("andere Namen nur mit Warnung auf Hugo", c.computeOnClient(mc -> !ServerGate.noJoin("play.hugosmp.net", null)));
      if (System.getProperty("probe.names") != null) {
         check("Namen", java.util.stream.Stream.of(System.getProperty("probe.names").split(",")).filter(x -> !x.isBlank()).allMatch(ServerGate::out) && !ServerGate.out("Test") && !ServerGate.out(""));
         c.runOnClient(mc -> {
            ServerGate.pretendName = System.getProperty("probe.names").split(",")[0];
            ServerData d = new ServerData("Test", "play.hugosmp.net", ServerData.Type.OTHER);
            ConnectScreen.startConnecting(mc.gui.screen(), mc, ServerAddress.parseString(d.ip), d, false, null);
         });
         c.waitTicks(5);
         check("gesperrter Name kommt nicht auf Hugo", c.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen));
         c.takeScreenshot("3-kein-beitritt");
         check("gesperrter Name darf woanders hin", c.computeOnClient(mc -> !ServerGate.noJoin("example.invalid", null) && !ServerGate.noJoin("2b2t.org", null)));
         c.runOnClient(mc -> { ServerGate.pretendName = null; mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()); });
      }
      c.runOnClient(mc -> {
         ServerData d = new ServerData("Test", "example.invalid", ServerData.Type.OTHER);
         ConnectScreen.startConnecting(mc.gui.screen(), mc, ServerAddress.parseString(d.ip), d, false, null);
      });
      c.waitTicks(20);
      check("Warnbildschirm", c.computeOnClient(mc -> mc.gui.screen() instanceof ConfirmScreen));
      c.takeScreenshot("3-warnung");
      c.runOnClient(mc -> {
         try {
            var f = ConfirmScreen.class.getDeclaredField("deny");
            f.setAccessible(true);
            ((Runnable)f.get(mc.gui.screen())).run();
         } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
         }
      });
      c.waitTicks(2);
      String after = c.computeOnClient(mc -> String.valueOf(mc.gui.screen()));
      check("nach Bestätigung wird verbunden: " + after, c.computeOnClient(mc -> !(mc.gui.screen() instanceof ConfirmScreen)));
      c.waitTicks(40);
      c.runOnClient(mc -> mc.gui.setScreen(null));
      c.waitTicks(10);
   }

   private void world(ClientGameTestContext c) {
      try (var w = c.worldBuilder().create()) {
         c.waitTicks(60);
         check("Einzelspieler erlaubt", c.computeOnClient(mc -> ServerGate.allowed()));
         c.takeScreenshot("4-welt");
         if (Boolean.getBoolean("probe.combo")) {
            Combo.run(c, w);
            return;
         }
         if (Boolean.getBoolean("probe.sky")) {
            c.waitTicks(100);
            c.takeScreenshot("4b-spaeter");
            c.runOnClient(mc -> Modules.ALL.stream().filter(m -> m.name.contains("himmel")).forEach(m -> { System.out.println("[PROBE] aus: " + m.name); m.set(false, false); }));
            c.waitTicks(20);
            c.takeScreenshot("4c-ohne-himmel");
            return;
         }
         c.runOnClient(mc -> LiveTest.look());
         c.waitTicks(12);
         c.takeScreenshot("4d-fake-spieler");
         c.runOnClient(mc -> LiveTest.looked());
         for (String s : new String[]{"time set night", "give @a netherite_sword", "give @a obsidian 64", "give @a end_crystal 64", "give @a totem_of_undying", "give @a bow", "give @a arrow 64", "give @a ender_pearl 16",
            "execute at @p run summon zombie ~3 ~ ~3", "execute at @p run summon item ~2 ~ ~", "execute at @p run setblock ~4 ~ ~ chest", "execute at @p run setblock ~4 ~ ~1 water", "effect give @a fire_resistance 99"}) {
            w.getServer().runCommand(s);
         }
         c.waitTicks(10);
         List<Module> all = c.computeOnClient(mc -> new ArrayList<>(Modules.ALL));
         System.out.println("[PROBE] Module: " + all.size());
         for (Module m : all) {
            try {
               if (m.switchable && !m.name.equals("Alles aus")) {
                  c.runOnClient(mc -> m.set(true, false));
                  c.waitTicks(3);
               }
            } catch (Throwable t) {
               check("Modul " + m.name + " " + t, false);
            }
         }
         System.out.println("[PROBE] aktiv: " + c.computeOnClient(mc -> Modules.ALL.stream().filter(Module::active).count()));
         c.waitTicks(100);
         c.takeScreenshot("5-alle-module");
         c.runOnClient(mc -> LiveTest.hooks());
         c.waitTicks(10);
         c.runOnClient(mc -> LiveTest.ghost());
         for (int k = 0; k < 40 && !c.computeOnClient(mc -> LiveTest.slower()); k++) c.waitTicks(1);
         c.waitTicks(20);
         c.runOnClient(mc -> LiveTest.heard());
         bad += LiveTest.bad;
         c.runOnClient(mc -> mc.gui.setScreen(new ClickGui()));
         c.waitTicks(30);
         c.takeScreenshot("6-menue");
         c.runOnClient(mc -> mc.gui.setScreen(null));
         gate(c, "2b2t.org", true, false);
         gate(c, "example.invalid", false, false);
         gate(c, "example.invalid", true, true);
         gate(c, "hugosmp.net", false, true);
         c.runOnClient(mc -> ServerGate.pretend = false);
      }
      c.waitTicks(20);
      System.out.println("[PROBE] ENDE Fehler=" + bad);
      if (bad > 0) throw new AssertionError(bad + " Fehler");
   }

   private static void gate(ClientGameTestContext c, String host, boolean want, boolean confirm) {
      c.runOnClient(mc -> {
         ServerGate.mustWarn(host, null);
         if (confirm) ServerGate.confirm(host, null);
         ServerGate.pretendAddress = host;
         ServerGate.pretend = true;
      });
      c.waitTicks(5);
      long n = c.computeOnClient(mc -> Modules.ALL.stream().filter(m -> !m.harmless && m.active()).count());
      check("in der Welt als " + host + (confirm ? " bestätigt" : "") + " -> " + want + ", aktive Cheat-Module " + n,
         c.computeOnClient(mc -> ServerGate.allowed()) == want && (n > 0) == want);
   }
}
