package allahbench;

import allahclient.core.Module;
import allahclient.core.Modules;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Baut Gegner mit Auto Fullbox ein und misst, wie lange das dauert und ob die Kamera bei jedem Klick wirklich auf der angeklickten Stelle liegt. */
public final class Box {
   private static Dummy foe;
   private static boolean watch;
   private static int clicks, exact;
   private static double worst;
   private static long since;
   private static int base;
   private static final List<BlockPos> gaps = new ArrayList<>();

   private Box() {
   }

   /** Vom Server aus gesehen: Wohin schaut er, während er klickt? */
   public static void click(ServerPlayer p, BlockHitResult hit) {
      if (watch) {
         Vec3 eye = p.getEyePosition(), look = Vec3.directionFromRotation(p.getXRot(), p.getYRot());
         BlockHitResult h = p.level().clip(new ClipContext(eye, eye.add(look.scale(4.7)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
         clicks++;
         boolean ok = h.getType() == HitResult.Type.BLOCK && h.getBlockPos().equals(hit.getBlockPos()) && h.getDirection() == hit.getDirection();
         if (ok) {
            exact++;
         }

         double off = Math.toDegrees(Math.acos(Math.min(1.0, look.dot(hit.getLocation().subtract(eye).normalize()))));
         worst = Math.max(worst, off);
         if (Boolean.getBoolean("bench.trace")) {
            System.out.println(String.format(Locale.ROOT, "[BENCH] KLICK t%d setzt %s an %s %s %s %.1f Grad, ich %.2f %.2f %.2f, er %.2f %.2f %.2f", Sync.cycle - since, hit.getBlockPos().relative(hit.getDirection()).toShortString(), hit.getBlockPos().toShortString(), hit.getDirection(), ok ? "genau" : "daneben auf " + h.getBlockPos().toShortString() + " " + h.getDirection(), off, p.getX(), p.getY(), p.getZ(), foe.getX(), foe.getY(), foe.getZ()));
         }
      }
   }

   /** So viele Felder über meinem Kopf sind noch offen. */
   private static int lids(ServerLevel l, ServerPlayer me, double floor) {
      AABB b = me.getBoundingBox();
      int n = 0;

      for (int x = (int)Math.floor(b.minX + 0.01); x <= (int)Math.floor(b.maxX - 0.01); x++) {
         for (int z = (int)Math.floor(b.minZ + 0.01); z <= (int)Math.floor(b.maxZ - 0.01); z++) {
            n += l.getBlockState(BlockPos.containing(x + 0.5, floor + 2.2, z + 0.5)).canBeReplaced() ? 1 : 0;
         }
      }

      return n;
   }

   /** So viele Blöcke fehlen noch, bis er rundum zu ist. */
   private static int open(ServerLevel l) {
      AABB b = foe.getBoundingBox();
      // Beim Hüpfen zählt der Boden
      int y = Math.abs(foe.getY() - base) < 1.4 ? base : BlockPos.containing(foe.getX(), foe.getY() + 0.2, foe.getZ()).getY();
      List<BlockPos> in = new ArrayList<>();

      for (int x = (int)Math.floor(b.minX + 1.0E-7); x <= (int)Math.floor(b.maxX - 1.0E-7); x++) {
         for (int z = (int)Math.floor(b.minZ + 1.0E-7); z <= (int)Math.floor(b.maxZ - 1.0E-7); z++) {
            in.add(new BlockPos(x, y, z));
         }
      }

      Set<BlockPos> need = new java.util.HashSet<>();
      for (BlockPos p : in) {
         need.add(p.below());
         need.add(p.above(2));
         for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!in.contains(p.relative(d))) {
               need.add(p.relative(d));
               need.add(p.relative(d).above());
            }
         }
      }

      gaps.clear();
      need.stream().filter(p -> l.getBlockState(p).canBeReplaced()).forEach(gaps::add);
      return gaps.size();
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, MinecraftServer s, ServerLevel l, ServerPlayer me, int id, java.lang.reflect.Method latency) throws Exception {
      Random r = new Random(id * 7919L + 3L);
      r.nextLong();
      int mine = Variant.pick(r, 40, 35, 25), move = Variant.pick(r, 70, 15, 15);
      double far = 1.9 + r.nextDouble() * 1.9, a = r.nextDouble() * Math.PI * 2.0, ox = r.nextDouble() - 0.5, oz = r.nextDouble() - 0.5, turn = (r.nextDouble() - 0.5) * 60.0;
      // Ab 1000 auf den Geländen vom T-Tap, sonst flach. Ab 2000 stehe ich in einem Loch und mache mit der Selbst-Box über mir zu
      boolean self = id >= 2000, rough = id >= 1000 && !self;
      Variant v = new Variant(rough ? id : 0);
      Vec3[] spot = {new Vec3(0.5 + ox, 101.0, 0.5 + oz), null};
      spot[1] = new Vec3(spot[0].x + Math.cos(a) * far, 101.0, spot[0].z + Math.sin(a) * far);
      // 0: im Loch, 1: auf dem Boden mitten auf einem Block, 2: auf der Kante zwischen zwei oder vier Blöcken, 3: im Loch, neben dem schon etwas steht
      int hole = self ? id % 4 : 0;
      if (self) {
         spot[0] = new Vec3(5.5 + ox, 101.0, 0.5 + oz);
         spot[1] = hole == 1 || hole == 2 ? new Vec3((hole == 1 ? 0.5 : 0.0) + ox * 0.35, 101.0, (hole == 1 || id % 8 < 4 ? 0.5 : 0.0) + oz * 0.35) : new Vec3(0.5 + ox * 0.35, 100.0, 0.5 + oz * 0.35);
      }

      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         if (foe != null) foe.leave();
         Land.Place at = Land.build(v, 1.0);
         if (rough) {
            spot[0] = at.enemy();
            spot[1] = at.me();
         } else {
            for (int p = -Land.R; p <= Land.R; p++) for (int q = -Land.R; q <= Land.R; q++) for (int h = Land.LOW + 1; h <= Land.HIGH; h++) Land.put(p, h, q, (h <= 100 && !(self && (hole == 0 || hole == 3) && h == 100 && p == 0 && q == 0) || hole == 3 && h <= 102 && p == 1 && q == 0 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
         }

         Land.apply(l);
      });
      Vec3 him = spot[0], from = spot[1];
      base = (int)Math.floor(him.y + 0.01);
      float yaw = (float)(Math.toDegrees(Math.atan2(-(him.x - from.x), him.z - from.z)) + turn);
      w.getServer().runOnServer(x -> {
         me.setHealth(20.0F);
         me.getInventory().clearContent();
         me.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
         me.getInventory().setItem(2, new ItemStack(Items.OBSIDIAN, 64));
         foe = Dummy.join(s, l, new GameProfile(new UUID(id + 1L, 4713L), "Box" + id), him, 0.0F, false, 0, 0, false, false);
         me.connection.teleport(new PositionMoveRotation(from, Vec3.ZERO, yaw, 15.0F), Set.of());
      });
      Module m = Modules.ALL.stream().filter(x -> x.name.equals(self ? "Selbst-Box" : "Auto Fullbox")).findFirst().orElseThrow();
      c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
      for (int i = 0; i < 8; i++) step(w, 99, move);
      // Sonst sehe ich noch den Deckel aus der Runde davor
      if (self) c.waitTicks(5);
      Sync.up = mine / 2;
      Sync.down = mine - mine / 2;
      c.runOnClient(mc -> {
         try {
            latency.invoke(mc.getConnection().getPlayerInfo(mc.player.getUUID()), mine * 50);
         } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
         }

         m.set(true, false);
      });
      w.getServer().runOnServer(x -> {
         clicks = exact = 0;
         worst = 0.0;
         since = Sync.cycle;
         watch = true;
      });
      int t = 0, done = -1;
      int[] left = {99};

      for (; t < 90 && (done < 0 || t < done + 3); t++) {
         step(w, t, move);
         c.waitTicks(1);
         w.getServer().runOnServer(x -> left[0] = self ? lids(l, me, spot[1].y) : open(l));
         if (left[0] == 0 && done < 0) done = t + 1;
      }

      Sync.up = Sync.down = 0;
      c.runOnClient(mc -> m.set(false, false));
      int d = done;
      if (d < 0) {
         c.runOnClient(mc -> {
            StringBuilder q = new StringBuilder();
            for (BlockPos p : List.copyOf(gaps)) {
               q.append(' ').append(p.toShortString().replace(" ", ""));
               q.append(mc.player.getBoundingBox().intersects(new AABB(p)) ? "=ich steh drin" : !allahclient.util.Act.free(p) ? "=Wesen drin" : allahclient.util.Act.handHit(p, true) != null ? "=ginge" : allahclient.util.Act.handHit(p, false) != null ? "=ginge durch ihn" : allahclient.util.Act.placeHit(p) != null ? "=Seite nicht zu sehen" : "=nichts zum Anklicken");
            }
            System.out.println(String.format(Locale.ROOT, "[BENCH] LUECKEN %d ich %.2f %.2f %.2f er %.2f %.2f %.2f:%s", id, mc.player.getX(), mc.player.getY(), mc.player.getZ(), foe.getX(), foe.getY(), foe.getZ(), q));
         });
      }

      w.getServer().runOnServer(x -> {
         watch = false;
         System.out.println(String.format(Locale.ROOT, "[BENCH] BOX %d|%.2f|%s|%d|%s|%s|%d|%d|%d|%.1f", id, from.distanceTo(him), self ? new String[]{"ich im Loch", "ich auf dem Boden", "ich auf der Kante", "Loch mit Wand"}[hole] : rough ? Variant.LAND[v.land] : "flach", mine, new String[]{"steht", "läuft", "hüpft"}[move], d < 0 ? "offen" : "zu", d < 0 ? 90 : d, clicks, exact, worst));
      });
      c.waitTicks(1);
   }

   private static void step(TestSingleplayerContext w, int t, int move) {
      w.getServer().runOnServer(x -> {
         foe.forward = move == 1 && t < 4 ? 0.6F : 0.0F;
         foe.side = 0.0F;
         foe.jump = move == 2 && t < 90;
      });
   }
}
