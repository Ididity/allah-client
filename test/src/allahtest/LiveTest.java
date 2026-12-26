package allahtest;

import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.ServerGate;
import allahclient.gui.ClickGui;
import allahclient.live.Live;
import allahclient.util.Act;
import allahclient.util.Dmg;
import allahclient.util.Marks;
import allahclient.util.Press;
import allahclient.util.Seen;
import java.util.concurrent.Callable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Prüft den live injizierten Client. live/test/TestAgent holt die Klasse ins laufende Spiel. */
public class LiveTest {
   static int bad;
   private static int booms;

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

   /** Bekommt der Client an den Stellen, an denen er sich ins Spiel einklinkt, wirklich etwas mit? Im Spiel-Thread rufen, eine Sekunde später heard. */
   static void hooks() {
      Minecraft mc = Minecraft.getInstance();
      var who = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(new java.util.UUID(7L, 7L), "Sammler"));
      who.setId(-4711);
      who.setPos(mc.player.position());
      var item = new net.minecraft.world.entity.item.ItemEntity(mc.level, mc.player.getX(), mc.player.getY(), mc.player.getZ(), new ItemStack(Items.END_CRYSTAL, 5));
      item.setId(-4712);
      mc.level.addEntity(who);
      mc.level.addEntity(item);
      mc.getConnection().handleTakeItemEntity(new net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket(-4712, -4711, 5));
      check("sieht, was andere aufheben", Seen.first(who).stream().anyMatch(e -> e.stack.is(Items.END_CRYSTAL) && e.stack.getCount() >= 5));
      mc.getConnection().handleEntityEvent(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(who, (byte)35));
      check("sieht, wenn ein Totem platzt", ghosts("fresh") > 0);
      mc.level.removeEntity(-4711, Entity.RemovalReason.DISCARDED);
      mc.level.removeEntity(-4712, Entity.RemovalReason.DISCARDED);

      // Mit allen Modulen an schwebt er manchmal ein Stück über dem Boden
      BlockPos feet = mc.player.blockPosition();
      for (int k = 0; k < 40 && mc.level.getBlockState(feet.below()).isAir(); k++) feet = feet.below();
      mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), new ItemStack(Items.OBSIDIAN, 64));

      check("zeigt, wo der Client etwas hinsetzt", place(feet, true));
      check("von Hand gesetzt leuchtet nichts", !place(feet, false));
      check("steuert die Lauftasten", steers(mc));
      Press.stay();
      Act.dash();
      boolean fast = Act.sprints();
      Act.jog();
      check("sagt dem Server den Sprint vor dem Schlag", fast && !Act.sprints());
      int seen = allahclient.util.Life.splashes;
      mc.getConnection().handleLevelEvent(new net.minecraft.network.protocol.game.ClientboundLevelEventPacket(
         2007, feet, net.minecraft.world.effect.MobEffects.INSTANT_HEALTH.value().getColor(), false));
      check("bemerkt Heiltränke", allahclient.util.Life.splashes > seen);
      booms = Dmg.others;
      var server = mc.getSingleplayerServer();
      server.execute(() -> {
         var p = server.getPlayerList().getPlayers().get(0);
         p.level().explode(null, p.getX() + 6.0, p.getY() + 12.0, p.getZ(), 1.0F, Level.ExplosionInteraction.NONE);
      });
   }

   /** Laufe ich, wenn der Client es will, und bleibe ich stehen, wenn er es will? */
   private static boolean steers(Minecraft mc) {
      // Mit Freecam fliegt nur die Kamera, ich selbst stehe dann immer
      Module cam = Modules.get(allahclient.modules.Movement.Freecam.class);
      if (cam.enabled()) {
         cam.set(false, false);
      }

      // Andere Module halten mich manchmal kurz an, zum Beispiel Auto Totem, solange das Inventar offen ist
      for (int k = 0; k < 8; k++) {
         Press.go(false, false, true, false);
         mc.player.input.tick();
         boolean runs = moves(mc);
         Press.go(false, false, false, false);
         mc.player.input.tick();
         if (runs && !moves(mc)) {
            return true;
         }
      }

      return false;
   }

   private static boolean moves(Minecraft mc) {
      var i = mc.player.input.keyPresses;
      return i.forward() || i.backward() || i.left() || i.right();
   }

   /** Setzt einen Block neben mir. Leuchtet er danach? client: als käme der Klick vom Client und nicht von der Maus. */
   private static boolean place(BlockPos feet, boolean client) {
      Minecraft mc = Minecraft.getInstance();

      for (BlockPos q : BlockPos.betweenClosed(feet.offset(-3, -2, -3), feet.offset(3, 0, 3))) {
         if (!mc.level.getBlockState(q).canBeReplaced() && mc.level.getBlockState(q.above()).isAir()) {
            BlockPos on = q.immutable();
            field(Act.class, "clicking", null, client);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0.0, 0.5, 0.0), Direction.UP, on, false));
            field(Act.class, "clicking", null, false);
            if (Marks.ALL.stream().anyMatch(m -> m.by == null && m.done && m.cells.contains(on.above()))) {
               return true;
            }

            if (!client && mc.level.getBlockState(on.above()).is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
               return false;
            }
         }
      }

      // Es ging nirgends: Beides ist dann falsch
      return !client;
   }

   /** Liest ein verstecktes Feld. Mit value wird es vorher gesetzt. */
   private static Object field(Class<?> c, String name, Object of, Object... value) {
      try {
         var f = c.getDeclaredField(name);
         f.setAccessible(true);
         if (value.length > 0) {
            f.set(of, value[0]);
         }

         return f.get(of);
      } catch (ReflectiveOperationException e) {
         throw new RuntimeException(e);
      }
   }

   private static int ghosts(String list) {
      return ((java.util.List<?>)field(allahclient.modules.Render.PopGhost.class, list, Modules.get(allahclient.modules.Render.PopGhost.class))).size();
   }

   /** Eine halbe Sekunde nach hooks. */
   static void ghost() {
      check("zeichnet die Figur, wo das Totem geplatzt ist", ghosts("ghosts") > 0);
   }

   static void heard() {
      check("hört Explosionen von anderen", Dmg.others > booms);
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
         case "haken" -> {
            on(() -> { hooks(); return 0; });
            Thread.sleep(500);
            on(() -> { ghost(); return 0; });
            Thread.sleep(1000);
            on(() -> { heard(); return 0; });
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
            check("Rechen-Threads sind weg", threads.isEmpty());
         }
         case "leave" -> { mc.execute(Live::remove); Thread.sleep(3000); }
         case "again" -> {
            Thread.sleep(500);
            check("erneut injiziert, Einstellungen noch da", Live.on && active() > 20);
            on(() -> { hooks(); return 0; });
            Thread.sleep(500);
            on(() -> { ghost(); return 0; });
            Thread.sleep(1000);
            on(() -> { heard(); return 0; });
         }
         default -> check("unbekannt " + phase, false);
      }

      System.out.println("[PROBE] Phase " + phase + " fertig, Fehler=" + bad);
   }
}
