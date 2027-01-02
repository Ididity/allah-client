package methodbench;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.modules.Baritone;
import java.util.Locale;
import java.util.Random;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Läuft die Wegsuche durch viele Landschaften: Kommt er an, wie lange braucht er, tut er sich weh? */
final class Trek {
   static final String[] KIND = {"Säulen", "Hügel", "Gräben", "Haus", "Höhle", "Wasser", "Stein", "Wald", "Leiter", "Lava", "Erze", "Bereich"};
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();
   private static final BlockState ROCK = Blocks.STONE.defaultBlockState();
   private static final int R = Land.R;
   private static final boolean TRACE = Boolean.getBoolean("bench.trace");

   private Trek() {
   }

   private static int ground(int x, int z) {
      for (int y = Land.HIGH - 2; y > Land.LOW; y--) {
         BlockState b = Land.get(x, y, z);
         if (!b.isAir() && !b.is(Blocks.LADDER) && !b.is(Blocks.OAK_LEAVES)) {
            return y;
         }
      }

      return Land.LOW;
   }

   private static void column(int x, int z, int h, BlockState mat) {
      for (int y = Land.LOW + 1; y <= Land.HIGH; y++) {
         Land.put(x, y, z, y <= h ? mat : AIR);
      }
   }

   private static void room(int x, int y, int z, int r, int h) {
      for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) for (int c = 0; c < h; c++) Land.put(x + a, y + c, z + b, AIR);
   }

   /** Baut die Landschaft und gibt Start und Ziel zurück. */
   private static BlockPos[] build(int kind, Random r) {
      for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) column(x, z, 100, ROCK);

      int sx = -R + 3 + r.nextInt(4), sz = -R + 3 + r.nextInt(2 * R - 6), gx = R - 3 - r.nextInt(4), gz = -R + 3 + r.nextInt(2 * R - 6), sy = 0, gy = 0;
      switch (kind) {
         case 0 -> {
            double much = 0.06 + r.nextDouble() * 0.14;
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) if (r.nextDouble() < much) column(x, z, 101 + r.nextInt(3), ROCK);
            for (int i = r.nextInt(4); i > 0; i--) {
               int a = -8 + r.nextInt(17), b = -R + r.nextInt(R), l = 6 + r.nextInt(16);
               for (int z = b; z < Math.min(R, b + l); z++) column(a, z, 103, ROCK);
            }
         }
         case 1 -> {
            double p = r.nextDouble() * 6.0, q = r.nextDouble() * 6.0, f = 0.18 + r.nextDouble() * 0.25, h = 2.0 + r.nextDouble() * 4.0;
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) column(x, z, 100 + (int)Math.round((Math.sin(x * f + p) + Math.cos(z * f * 1.3 + q)) * h * 0.5 + r.nextDouble() * 0.7), ROCK);
         }
         case 2 -> {
            for (int x = -R + 9; x < R - 8; ) {
               int w = 1 + r.nextInt(3), bridge = r.nextInt(3) == 0 ? -R + r.nextInt(2 * R) : 99;
               for (int a = 0; a < w; a++) for (int z = -R; z <= R; z++) if (Math.abs(z - bridge) > 0) column(x + a, z, Land.LOW, ROCK);
               x += w + 2 + r.nextInt(5);
            }
         }
         case 3 -> {
            for (int i = 0; i < 4; i++) {
               int x = -13 + i * 8, d = -R + 2 + r.nextInt(2 * R - 4);
               for (int z = -R; z <= R; z++) column(x, z, 103, ROCK);
               Land.put(x, 101, d, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
               Land.put(x, 102, d, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            }
         }
         case 4 -> {
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) column(x, z, 112, ROCK);
            int x = sx, y = 101, z = sz, flat = 0;
            for (int i = 0; i < 400 && x < gx; i++) {
               room(x, y, z, r.nextInt(3) == 0 ? 1 : 0, 3);
               int k = r.nextInt(6);
               flat++;
               if (k < 3) x++; else if (k == 3) z = Math.min(R - 2, z + 1); else if (k == 4) z = Math.max(-R + 2, z - 1); else {
                  // Höchstens einen Block höher auf einmal, sonst käme niemand hoch. Dazwischen immer ein ebenes Stück
                  boolean up = r.nextBoolean();
                  if (!up || flat > 2) {
                     y = Math.max(97, Math.min(107, y + (up ? 1 : -1)));
                     flat = 0;
                  }

                  x++;
               }
            }
            room(x, y, z, 1, 3);
            gx = x;
            gz = z;
            gy = y;
            sy = 101;
         }
         case 5 -> {
            int a = -9 + r.nextInt(4), b = 4 + r.nextInt(6);
            for (int x = a; x <= b; x++) for (int z = -R; z <= R; z++) for (int y = 98; y <= 100; y++) Land.put(x, y, z, Blocks.WATER.defaultBlockState());
         }
         case 6, 10 -> {
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) column(x, z, 112, ROCK);
            sy = 98 + r.nextInt(8);
            gy = 98 + r.nextInt(8);
            for (int i = 0; i < 14; i++) room(-R + r.nextInt(2 * R), 97 + r.nextInt(11), -R + r.nextInt(2 * R), r.nextInt(3), 2 + r.nextInt(3));
            room(sx, sy, sz, 1, 3);
            room(gx, gy, gz, 1, 3);
            if (kind == 10) {
               for (int i = 0; i < 5; i++) {
                  int x = -R + 3 + r.nextInt(2 * R - 6), y = 97 + r.nextInt(12), z = -R + 3 + r.nextInt(2 * R - 6);
                  for (int k = 1 + r.nextInt(4); k > 0; k--) Land.put(x + r.nextInt(2), y + r.nextInt(2), z + r.nextInt(2), Blocks.IRON_ORE.defaultBlockState());
               }
               for (int i = 0; i < 3; i++) Land.put(-R + 3 + r.nextInt(2 * R - 6), 97 + r.nextInt(12), -R + 3 + r.nextInt(2 * R - 6), Blocks.LAVA.defaultBlockState());
            }
         }
         case 7 -> {
            for (int i = 0; i < 60; i++) {
               int x = -R + r.nextInt(2 * R), z = -R + r.nextInt(2 * R), h = 3 + r.nextInt(3);
               switch (r.nextInt(5)) {
                  case 0, 1 -> {
                     for (int y = 0; y < h; y++) Land.put(x, 101 + y, z, Blocks.OAK_LOG.defaultBlockState());
                     for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Land.inside(x + a, z + b) && Land.get(x + a, 101 + h, z + b).isAir()) Land.put(x + a, 101 + h, z + b, Blocks.OAK_LEAVES.defaultBlockState());
                  }
                  case 2 -> Land.put(x, 101, z, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, false));
                  case 3 -> Land.put(x, 101, z, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue(r.nextInt(4))));
                  default -> {
                     for (int a = 0; a < 5; a++) Land.put(x + a, 101, z, Blocks.OAK_FENCE.defaultBlockState());
                  }
               }
            }
         }
         case 8 -> {
            int a = -4 + r.nextInt(8), h = 104 + r.nextInt(4), d = -R + 2 + r.nextInt(2 * R - 4);
            for (int x = a; x <= R; x++) for (int z = -R; z <= R; z++) column(x, z, h, ROCK);
            for (int y = 101; y <= h; y++) Land.put(a - 1, y, d, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
         }
         default -> {
            for (int i = 0; i < 26; i++) {
               int x = -R + 6 + r.nextInt(2 * R - 12), z = -R + r.nextInt(2 * R), w = 1 + r.nextInt(3);
               boolean fire = r.nextInt(3) == 0;
               for (int a = 0; a < w; a++) for (int b = 0; b < w; b++) Land.put(x + a, fire ? 101 : 100, z + b, fire ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.LAVA.defaultBlockState());
            }
         }
      }

      if (sy == 0) {
         sy = ground(sx, sz) + 1;
         gy = ground(gx, gz) + 1;
         if (kind == 0 || kind == 7) {
            sy = gy = 101;
            room(sx, sy, sz, 0, 3);
            room(gx, gy, gz, 0, 3);
         }
      }

      return new BlockPos[]{new BlockPos(sx, sy, sz), new BlockPos(gx, gy, gz)};
   }

   private static void set(Module m, String name, double v) {
      for (Setting s : m.settings) {
         if (s.name.equals(name)) {
            if (s instanceof Setting.Num n) n.value = v;
            else if (s instanceof Setting.Bool b) b.value = v > 0.5;
            return;
         }
      }

      throw new IllegalStateException(m.name + " hat kein " + name);
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, ServerLevel l, ServerPlayer me, int id) throws Exception {
      // Ab 5000: ein ganzer Bereich soll weg
      int kind = id >= 5000 ? 11 : id % 11;
      Random r = new Random(id * 7919L + 13L);
      BlockPos[] at = new BlockPos[2];
      int[] ores = {0};
      BlockPos[] zone = new BlockPos[2];
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         BlockPos[] b = build(kind, r);
         at[0] = b[0];
         at[1] = b[1];
         Land.apply(l);
         me.removeAllEffects();
         me.setAbsorptionAmount(0.0F);
         me.setHealth(20.0F);
         me.getFoodData().setFoodLevel(20);
         me.clearFire();
         me.getInventory().clearContent();
         me.getInventory().setItem(0, new ItemStack(Items.NETHERITE_PICKAXE));
         me.getInventory().setItem(1, new ItemStack(Items.NETHERITE_AXE));
         me.getInventory().setItem(2, new ItemStack(Items.NETHERITE_SHOVEL));
         if (kind == 11) {
            // Ein Hügel mit Löchern, 5 bis 11 breit und 2 bis 6 hoch, um das Ziel herum
            int wide = 5 + r.nextInt(7), d = 5 + r.nextInt(7), h = 2 + r.nextInt(5), y = 101 - r.nextInt(3);
            b[1] = new BlockPos(b[1].getX() - 6, y, Math.max(-R + 8, Math.min(R - 8, b[1].getZ())));
            zone[0] = b[1].offset(-wide / 2, 0, -d / 2);
            zone[1] = zone[0].offset(wide - 1, h - 1, d - 1);
            for (BlockPos p : BlockPos.betweenClosed(zone[0], zone[1])) l.setBlock(p, r.nextInt(7) == 0 ? AIR : r.nextInt(3) == 0 ? Blocks.DIRT.defaultBlockState() : ROCK, 2);
         }
         if (kind == 6 || kind >= 10) me.addEffect(new MobEffectInstance(MobEffects.HASTE, 99999, 1, false, false));
         me.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         me.setDeltaMovement(Vec3.ZERO);
         me.connection.teleport(b[0].getX() + 0.5, b[0].getY(), b[0].getZ() + 0.5, r.nextInt(360) - 180, 5.0F);
         ores[0] = kind == 11 ? rest(l, zone) : count(l);
      });
      c.waitTicks(4);
      if (TRACE) {
         w.getServer().runOnServer(x -> {
            BlockPos g = at[1];
            for (int z = g.getZ() - 3; z <= g.getZ() + 3; z++) for (int y = g.getY() + 4; y >= g.getY() - 6; y--) {
               StringBuilder b = new StringBuilder();
               for (int q = g.getX() - 14; q <= g.getX() + 2; q++) {
                  BlockState t = l.getBlockState(new BlockPos(q, y, z));
                  b.append(q == g.getX() && y == g.getY() && z == g.getZ() ? 'Z' : t.isAir() ? '.' : '#');
               }
               System.out.println("[BENCH] SCHNITT z " + z + " y " + y + " " + b);
            }
         });
      }

      boolean mine = kind >= 10;
      Module m = kind == 11 ? Modules.get(methodclient.modules.Build.AreaMiner.class) : mine ? Modules.get(Baritone.AutoMine.class) : Modules.get(Baritone.GoTo.class);
      c.runOnClient(mc -> {
         if (kind == 11) {
            set(m, "Von alleine zum nächsten Block laufen", 1.0);
         } else if (mine) {
            for (Setting s : m.settings) {
               if (s instanceof Setting.Listing z) {
                  z.ids.clear();
                  z.ids.add("minecraft:iron_ore");
               }
            }
            set(m, "Drops einsammeln", 0.0);
         } else {
            set(m, "X", at[1].getX());
            set(m, "Y", at[1].getY());
            set(m, "Z", at[1].getZ());
            set(m, "Auf Y achten", 1.0);
            set(m, "Beim Einschalten das Fadenkreuz-Ziel nehmen", 0.0);
            set(m, "Blöcke im Weg abbauen", kind == 6 ? 1.0 : 0.0);
         }
         mc.player.setXRot(5.0F);
         m.set(true, false);
         if (kind == 11) ((methodclient.modules.Build.AreaMiner)m).area(zone[0], zone[1]);
      });
      Vec3 a = Vec3.atBottomCenterOf(at[0]), g = Vec3.atBottomCenterOf(at[1]);
      double way = 0.0, fast = 0.0, turn = 0.0;
      Vec3 last = a;
      float yaw = 0.0F;
      int t = 0, most = kind == 11 ? 6000 : mine ? 2400 : kind == 6 ? 1600 : 900;

      for (; t < most; t++) {
         c.waitTick();
         double[] p = c.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYRot(), mc.player.getXRot(), m.enabled() ? 1.0 : 0.0, mc.player.getHealth()});
         Vec3 q = new Vec3(p[0], p[1], p[2]);
         double d = Math.hypot(q.x - last.x, q.z - last.z), y = Math.abs(net.minecraft.util.Mth.wrapDegrees((float)p[3] - yaw));
         way += d;
         fast = Math.max(fast, d);
         if (t > 0) turn = Math.max(turn, y);
         yaw = (float)p[3];
         last = q;
         if (TRACE) {
            String more = c.computeOnClient(mc -> (m instanceof Baritone.Route q1 ? q1.wayForTest() : ((methodclient.modules.Build.AreaMiner)m).wayForTest()) + " " + m.info());
            System.out.println(String.format(Locale.ROOT, "[BENCH] WEGSPUR t%d %.2f %.2f %.2f blick %.0f %.0f leben %.1f %s", t, p[0], p[1], p[2], p[3], p[4], p[6], more));
         }
         if (p[5] < 0.5 || p[6] <= 0.0) break;
      }

      c.runOnClient(mc -> m.set(false, false));
      int[] left = {0};
      double[] life = {0.0};
      w.getServer().runOnServer(x -> {
         left[0] = kind == 11 ? rest(l, zone) : count(l);
         life[0] = me.getHealth();
      });
      if (kind == 11 && left[0] > 0) {
         // Was steht noch, und sieht der Client es auch?
         java.util.List<BlockPos> still = new java.util.ArrayList<>();
         w.getServer().runOnServer(x -> {
            for (BlockPos p : BlockPos.betweenClosed(zone[0], zone[1])) if (!l.getBlockState(p).isAir() && !damp(l, p)) still.add(p.immutable());
         });
         String z = c.computeOnClient(mc -> {
            StringBuilder b = new StringBuilder();
            for (BlockPos p : still) b.append(' ').append(p.toShortString().replace(" ", "")).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(p).getBlock()).getPath());
            return b + " | ich " + mc.player.position() + " Bereich " + zone[0].toShortString() + " bis " + zone[1].toShortString();
         });
         System.out.println("[BENCH] UEBRIG " + id + z);
      }

      double miss = last.distanceTo(g);
      boolean ok = mine ? left[0] == 0 : miss < 1.6;
      System.out.println(String.format(Locale.ROOT, "[BENCH] WEG %d|%s|%s|%s|%d|%.1f|%.1f|%.1f|%.0f|%.1f|%s", id, KIND[kind], at[0].toShortString(), at[1].toShortString(), t, a.distanceTo(g), way, miss, turn, life[0], ok ? "ok" : mine ? "offen " + left[0] + "/" + ores[0] : "nein"));
      c.waitTicks(2);
   }

   /** Neben Lava oder Wasser lässt der Area Miner Blöcke mit Absicht stehen. */
   private static boolean damp(ServerLevel l, BlockPos p) {
      for (Direction d : Direction.values()) if (!l.getFluidState(p.relative(d)).isEmpty()) return true;

      return false;
   }

   private static int rest(ServerLevel l, BlockPos[] z) {
      int n = 0;

      for (BlockPos p : BlockPos.betweenClosed(z[0], z[1])) if (!l.getBlockState(p).isAir() && !damp(l, p)) n++;

      return n;
   }

   private static int count(ServerLevel l) {
      int n = 0;

      for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) for (int y = 95; y <= 113; y++) if (l.getBlockState(new BlockPos(x, y, z)).is(Blocks.IRON_ORE)) n++;

      return n;
   }
}
