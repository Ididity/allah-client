package methodbench;

import methodclient.core.Module;
import methodclient.core.Modules;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Ruckler suchen: Was kostet jedes Modul auf dem Zeichen-Thread pro Tick samt Bild an Zeit und an Müll, und wie schlimm ist der längste Tick? */
final class Lag {
   private static final ThreadMXBean BEAN = (ThreadMXBean)ManagementFactory.getThreadMXBean();
   /** Trennen, beenden oder verstellen die Uhr: hier nicht zu messen. */
   private static final List<String> SKIP = List.of("Auto Log", "Logout-Taste", "Timer", "Panik", "Auto Respawn", "Freecam", "KI");
   private static double[] base;
   private static int since;

   private Lag() {
   }

   static void scene(ClientGameTestContext c, TestSingleplayerContext w, MinecraftServer server, ServerLevel level, ServerPlayer player) {
      Mods.s = server;
      Mods.l = level;
      Mods.me = player;
      w.getServer().runOnServer(x -> {
         Land.sweep(level);
         for (Entity e : level.getAllEntities()) if (!(e instanceof Player)) e.discard();
         Land.build(new Variant(0), 1.0);
         for (int p = -Land.R; p <= Land.R; p++) for (int z = -Land.R; z <= Land.R; z++) for (int h = Land.LOW + 1; h <= Land.HIGH; h++) Mods.put(p, h, z, h <= 100 ? Blocks.STONE : Blocks.AIR);
         for (int i = -6; i <= 6; i += 2) {
            Mods.put(i, 101, 12, Blocks.CHEST);
            Mods.put(i, 99, 5, Blocks.DIAMOND_ORE);
         }

         Land.apply(level);
         Mods.say("gamerule advance_time false");
         Mods.say("gamerule advance_weather false");
         Mods.say("gamerule spawn_mobs false");
         Mods.say("time set noon");
         EntityType<?>[] kinds = {EntityTypes.COW, EntityTypes.ZOMBIE, EntityTypes.SHEEP, EntityTypes.SKELETON};
         for (int i = 0; i < 28; i++) {
            Entity e = kinds[i % kinds.length].create(level, EntitySpawnReason.COMMAND);
            if (e instanceof Mob m) {
               m.setNoAi(true);
               m.setPersistenceRequired();
            }

            e.setSilent(true);
            e.snapTo(-9.0 + i % 10 * 2.0, 101.0, 6.0 + i / 10 * 3.0, i * 40.0F, 0.0F);
            level.addFreshEntity(e);
         }

         for (int i = 0; i < 12; i++) level.addFreshEntity(new ItemEntity(level, -6.0 + i, 101.2, 4.5, new ItemStack(i % 2 == 0 ? Items.DIAMOND : Items.STONE, 3)));
         Mods.foe(2.5, 101, 6.5, 160.0F);
         player.getInventory().clearContent();
         for (int i = 0; i < 27; i++) player.getInventory().setItem(9 + i, new ItemStack(Items.STONE, 1 + i));
         player.connection.teleport(new PositionMoveRotation(new Vec3(0.5, 101.0, 0.5), Vec3.ZERO, 0.0F, 8.0F), Set.of());
      });
      c.runOnClient(mc -> mc.gui.setScreen(null));
      c.waitTicks(40);
   }

   /** Mitschnitt der JVM: wo auf dem Zeichen-Thread Zeit und Müll entstehen. 0 = so wie der Client startet, 1 = dazu der T-Tap neben einem Gegner, 2 = alle Anzeigen, 3 = Menü offen. */
   static void profile(ClientGameTestContext c, int id) {
      c.runOnClient(mc -> {
         for (Module m : Modules.ALL) {
            boolean show = id == 2 && m instanceof methodclient.modules.Hud.Element;
            if (id == 1 && m.name.equals("Auto T-Tap") || show) m.set(true, false);
         }

         if (id == 3) mc.gui.setScreen(new methodclient.gui.ClickGui());
      });
      c.waitTicks(200);
      try (jdk.jfr.Recording r = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"))) {
         r.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(5));
         r.enable("jdk.ObjectAllocationSample").with("throttle", "2000/s");
         r.start();
         double[] m = measure(c, Integer.getInteger("bench.profil", 1200));
         r.stop();
         java.nio.file.Path p = java.nio.file.Path.of(System.getProperty("bench.bilder", "."), "profil-" + id + ".jfr");
         r.dump(p);
         line("Profil " + id + " -> " + p, m, null);
      } catch (Exception e) {
         System.out.println("[BENCH] RUCKLER kaputt " + e);
      }

      c.runOnClient(mc -> mc.gui.setScreen(null));
   }

   static void round(ClientGameTestContext c, int id) {
      if (Integer.getInteger("bench.profil", 0) > 0) {
         profile(c, id);
         return;
      }

      if (base == null) {
         List<Module> on = c.computeOnClient(mc -> {
            List<Module> l = new ArrayList<>();
            for (Module m : Modules.ALL) if (m.enabled()) l.add(m);
            l.forEach(m -> m.set(false, false));
            return l;
         });
         c.waitTicks(20);
         measure(c, 60);
         base = measure(c, 160);
         line("alles aus", base, null);
         c.runOnClient(mc -> on.forEach(m -> m.set(true, false)));
         c.waitTicks(20);
         line("wie am Anfang (" + on.size() + " Module)", measure(c, 160), base);
         c.runOnClient(mc -> on.forEach(m -> m.set(false, false)));
         c.waitTicks(10);
      }

      List<Module> all = Modules.ALL;
      if (id >= all.size()) {
         return;
      }

      Module m = all.get(id);
      if (!m.switchable || SKIP.contains(m.name)) {
         return;
      }

      if (++since >= 12) {
         since = 0;
         base = measure(c, 100);
      }

      c.runOnClient(mc -> m.set(true, false));
      c.waitTicks(12);
      double[] r = measure(c, 70);
      c.runOnClient(mc -> {
         m.set(false, false);
         mc.gui.setScreen(null);
         Mods.free(mc);
      });
      c.waitTicks(4);
      line(id + " " + m.name, r, base);
   }

   private static void line(String what, double[] r, double[] b) {
      System.out.println(String.format(Locale.ROOT, "[BENCH] RUCKLER %s|%.0f|%.0f|%.0f|%.1f|mehr als ohne: %.0f us, längster %.0f us, %.1f KB", what, r[0], r[1], r[2], r[3], b == null ? 0.0 : r[0] - b[0], b == null ? 0.0 : r[2] - b[2], b == null ? 0.0 : r[3] - b[3]));
   }

   /** Mitte, die langsamsten fünf Prozent und der längste Tick in Mikrosekunden, dazu Müll in Kilobyte. */
   private static double[] measure(ClientGameTestContext c, int n) {
      double[] cpu = new double[n];
      long[] at = new long[2];
      double kb = 0.0;
      for (int i = 0; i < n; i++) {
         c.runOnClient(mc -> {
            at[1] = BEAN.getCurrentThreadAllocatedBytes();
            at[0] = BEAN.getCurrentThreadCpuTime();
         });
         c.waitTicks(1);
         long[] d = c.computeOnClient(mc -> new long[]{BEAN.getCurrentThreadCpuTime() - at[0], BEAN.getCurrentThreadAllocatedBytes() - at[1]});
         cpu[i] = d[0] / 1000.0;
         kb += d[1] / 1024.0 / n;
      }

      Arrays.sort(cpu);
      return new double[]{cpu[n / 2], cpu[n * 95 / 100], cpu[n - 1], kb};
   }
}
