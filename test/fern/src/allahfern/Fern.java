package allahfern;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/** Zwei Rollen auf einem fremden Server: Der Angreifer prüft den Client, der Gegner steht da und hält Totems. */
public final class Fern implements ClientModInitializer {
   static final String ME = System.getProperty("fern.ich"), FOE = System.getProperty("fern.gegner"), SERVER = System.getProperty("fern.server"), WORD = System.getProperty("fern.wort", "");
   static final boolean ATTACK = Boolean.getBoolean("fern.angriff");
   static final List<long[]> pops = new ArrayList<>();
   static final List<String> lines = new ArrayList<>();
   static volatile int ghosts;
   /** Beide laufen auf demselben Rechner: Solange es diese Datei gibt, hüpft der Gegner. */
   static final java.io.File JUMP = new java.io.File(System.getProperty("fern.zeichen", "huepf"));
   private static final long BEGIN = System.currentTimeMillis();

   @Override
   public void onInitializeClient() {
      Thread t = new Thread(Fern::go, "Fern");
      t.setDaemon(true);
      t.start();
   }

   public static void log(String s) {
      System.out.printf(Locale.ROOT, "[FERN] %.2f %s%n", (System.currentTimeMillis() - BEGIN) / 1000.0, s);
   }

   static <T> T on(Callable<T> c) throws Exception {
      return Minecraft.getInstance().submit(() -> {
         try {
            return c.call();
         } catch (Exception e) {
            throw new RuntimeException(e);
         }
      }).get();
   }

   public static void ghost(BlockPos p, BlockState now, BlockState s) {
      ghosts++;
      log("GEIST " + p.toShortString() + ": ich hatte " + now.getBlock() + ", Server sagt " + s.getBlock());
   }

   /** Setzt ein Klick auch da, wo das Fadenkreuz hinzeigt? Alles andere könnte man von Hand gar nicht. */
   static volatile int clicks, blind;

   public static void click(net.minecraft.client.player.LocalPlayer p, net.minecraft.world.InteractionHand h, net.minecraft.world.phys.BlockHitResult hit) {
      net.minecraft.world.phys.Vec3 eye = p.getEyePosition(), look = net.minecraft.world.phys.Vec3.directionFromRotation(p.getXRot(), p.getYRot());
      net.minecraft.world.phys.BlockHitResult see = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(p.blockInteractionRange())), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
      boolean ok = see.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && see.getBlockPos().equals(hit.getBlockPos()) && see.getDirection() == hit.getDirection();
      clicks++;
      if (!ok) blind++;
      log(String.format(Locale.ROOT, "Klick %s: %s an %s %s, ich %.2f %.2f %.2f, Weg %.2f%s", p.getItemInHand(h).getItem(), hit.getBlockPos().relative(hit.getDirection()).toShortString(), hit.getBlockPos().toShortString(), hit.getDirection(),
         p.getX(), p.getY(), p.getZ(), hit.getLocation().distanceTo(eye), ok ? "" : " BLIND, dort ist " + (see.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? see.getBlockPos().toShortString() + " " + see.getDirection() : "nichts")));
   }

   public static void pop(ClientboundEntityEventPacket p) {
      Minecraft mc = Minecraft.getInstance();
      Entity e = p.getEntity(mc.level);
      if (e == null) return;
      log("Pop bei " + e.getScoreboardName());
      if (e == mc.player && !ATTACK) {
         // Wie jemand, der schnell nachlegt: nächster Platz in der Leiste, dort liegt schon das nächste Totem
         for (int i = 1; i <= 9; i++) {
            int k = (mc.player.getInventory().getSelectedSlot() + i) % 9;
            if (mc.player.getInventory().getItem(k).is(Items.TOTEM_OF_UNDYING)) {
               mc.player.getInventory().setSelectedSlot(k);
               break;
            }
         }
      } else if (e != mc.player) {
         if (Angriff.HUMAN && e.getScoreboardName().equals(FOE)) mc.getConnection().sendCommand("minecraft:item replace entity " + FOE + " weapon.offhand with totem_of_undying");
         synchronized (pops) {
            pops.add(new long[]{System.currentTimeMillis(), mc.level.getGameTime()});
         }
      }
   }

   public static void chat(String s) {
      log("Chat: " + s);
      synchronized (lines) {
         lines.add(s);
      }

      // Anmelde-Plugins auf cracked Servern
      String l = s.toLowerCase(Locale.ROOT);
      Minecraft mc = Minecraft.getInstance();
      if (!WORD.isEmpty() && l.contains("/reg")) mc.getConnection().sendCommand("register " + WORD + " " + WORD);
      else if (!WORD.isEmpty() && l.contains("/login")) mc.getConnection().sendCommand("login " + WORD);
   }

   static boolean here() throws Exception {
      return on(() -> Minecraft.getInstance().player != null && Minecraft.getInstance().level != null);
   }

   private static void go() {
      Minecraft mc;
      try {
         while ((mc = Minecraft.getInstance()) == null || mc.gui == null) Thread.sleep(200);
         Minecraft m = mc;
         Thread.sleep(3000);
         while (on(() -> m.gui.overlay() != null || m.gui.screen() == null)) Thread.sleep(200);
         Thread.sleep(1500);
         if (ATTACK) Angriff.prepare();
         // Der Server lässt dieselbe Adresse nur mit Abstand wieder rein
         if (ATTACK) Thread.sleep(15000);
         for (int k = 1; !here(); k++) {
            on(() -> {
               ServerData d = new ServerData("Test", SERVER, ServerData.Type.OTHER);
               d.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED);
               m.gui.setScreen(new TitleScreen());
               ConnectScreen.startConnecting(new TitleScreen(), m, ServerAddress.parseString(SERVER), d, false, null);
               return 0;
            });
            long end = System.currentTimeMillis() + 90000;
            while (!here() && !on(() -> m.gui.screen() instanceof DisconnectedScreen) && System.currentTimeMillis() < end) Thread.sleep(200);
            if (here()) break;
            String why = on(() -> m.gui.screen() == null ? "Zeit um" : m.gui.screen().getNarrationMessage().getString());
            log("NICHT DRAUF: " + why);
            if (k >= 3 || !why.contains("throttled")) return;
            Thread.sleep(20000);
         }

         log("bin drauf als " + ME);
         if (Integer.getInteger("fern.ping", 0) > 0) Weg.on(Integer.getInteger("fern.ping"));
         Thread.sleep(5000);
         // Beim letzten Mal gestorben: Tote dürfen keine Befehle schicken
         on(() -> { if (m.player.isDeadOrDying() || m.gui.screen() instanceof DeathScreen) m.player.respawn(); return 0; });
         Thread.sleep(1000);
         if (ATTACK) {
            Angriff.run();
         } else {
            // Bis der Angreifer fertig ist. Höchstens 25 Minuten
            long end = System.currentTimeMillis() + 1500000;
            boolean seen = false;
            while (here() && System.currentTimeMillis() < end) {
               boolean there = on(() -> m.getConnection().getPlayerInfo(FOE) != null);
               seen |= there;
               if (seen && !there) break;
               on(() -> {
                  m.options.keyJump.setDown(JUMP.exists());
                  if (m.gui.screen() instanceof DeathScreen) {
                     log("bin gestorben");
                     m.player.respawn();
                  }

                  return 0;
               });
               Thread.sleep(100);
            }
         }
      } catch (Throwable t) {
         log("ABBRUCH " + t);
         t.printStackTrace(System.out);
      } finally {
         try {
            Minecraft m = Minecraft.getInstance();
            if (on(() -> m.gui.screen() instanceof DisconnectedScreen)) log("RAUSGEFLOGEN: " + on(() -> m.gui.screen().getNarrationMessage().getString()));
         } catch (Exception e) {
         }

         log("ENDE");
         Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
      }
   }
}
