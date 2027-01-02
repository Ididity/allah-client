package methodbench;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Baut das Gelände einer Variante. Der Boden liegt auf 100, der Gegner steht am Anfang in der Mitte. */
final class Land {
   /** Halbe Breite der Fläche. Größer (-Dbench.r=34), damit Gegner, die weglaufen, nicht ins Leere fallen. */
   static final int R = Integer.getInteger("bench.r", 20);
   static final int LOW = 80;
   static final int HIGH = 116;
   private static final int N = 2 * R + 1;
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();
   private static final BlockState OBSIDIAN = Blocks.OBSIDIAN.defaultBlockState();
   private static final BlockState[] plan = new BlockState[N * N * (HIGH - LOW + 1)];
   private static final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

   private Land() {
   }

   /** Wo der Gegner beim Schlag stehen soll, wo er losläuft und wo ich starte. */
   record Place(Vec3 enemy, Vec3 from, Vec3 me, float yaw, int lead) {
   }

   private static int index(int x, int y, int z) {
      return ((y - LOW) * N + x + R) * N + z + R;
   }

   static void put(int x, int y, int z, BlockState s) {
      if (Math.abs(x) <= R && Math.abs(z) <= R && y >= LOW && y <= HIGH) {
         plan[index(x, y, z)] = s;
      }
   }

   static boolean inside(int x, int z) {
      return Math.abs(x) <= R && Math.abs(z) <= R;
   }

   static BlockState get(int x, int y, int z) {
      return plan[index(x, y, z)];
   }

   private static void top(int x, int z, int h, BlockState mat) {
      if (Math.abs(x) > R || Math.abs(z) > R) return;

      int floor = h <= -20 ? LOW : 100 + h;

      for (int y = LOW + 1; y <= 104; y++) {
         put(x, y, z, y <= floor && y >= 95 ? mat : AIR);
      }
   }

   static Place build(Variant v, double before) {
      Random r = v.r;
      BlockState mat = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(Variant.BLOCK[v.block])).defaultBlockState();

      for (int y = LOW; y <= HIGH; y++) {
         for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
               put(x, y, z, y == LOW || y >= 95 && y <= 100 ? mat : AIR);
            }
         }
      }

      double ang = Math.toRadians(v.angle);
      Vec3 out = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
      if (v.land == 10) {
         // Auf dem Steg stehen wir hintereinander
         int side = r.nextInt(4);
         ang = Math.toRadians(side * 90.0 + (r.nextDouble() - 0.5) * 16.0);
         out = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
      }

      Vec3 p = new Vec3(0.5 + v.ox, 101.0, 0.5 + v.oz);
      double half = 0.3 / Math.max(Math.abs(out.x), Math.abs(out.z));
      Vec3 hit = p.add(out.scale(v.want + half));
      Vec3 start = hit.add(out.scale(before));
      Vec3 left = new Vec3(-out.z, 0.0, out.x);
      Vec3 way = switch (v.move) {
         case 1 -> out;
         case 2 -> out.scale(-1.0);
         case 3 -> left;
         case 4 -> left.scale(-1.0);
         case 6 -> v.way;
         default -> Vec3.ZERO;
      };
      // So weit kommt er, bis ich zuschlage
      Vec3 from = p.subtract(way.scale(v.move == 0 || v.move == 5 || v.move == 7 ? 0.0 : v.run && v.move <= 2 || v.move == 6 ? 1.1 : 0.8));
      int lead = v.lead;
      if (lead > 0 && v.move != 5) {
         // Er läuft schon eine Weile, aber nicht durch mich durch
         Vec3 dir = v.move == 7 ? left : way;
         from = p.subtract(dir.scale(v.way(lead + 5)));

         while (lead > 0 && apart(start, from, p) < 0.95) from = p.subtract(dir.scale(v.way(--lead + 5)));
      }

      List<int[]> keep = new ArrayList<>();
      path(keep, start, hit, 0.32);
      path(keep, from, p, 0.0);
      int px = (int)Math.floor(p.x), pz = (int)Math.floor(p.z);
      shape(v, v.land, mat, px, pz, p, out);
      if (r.nextDouble() < 0.12) {
         shape(v, new int[]{2, 4, 5, 8, 11, 12, 14}[r.nextInt(7)], mat, px, pz, p, out);
      }

      // Mein Weg und sein Weg bis zum Schlag müssen Boden haben
      for (int[] k : keep) {
         boolean his = k[2] == 1;
         if (his && (v.land == 1 || v.land == 6 || v.land == 15)) {
            continue;
         }

         top(k[0], k[1], 0, mat);
      }

      // Zwischen uns darf eine Stufe sein, aber keine Mauer: sonst stehe ich nach dem Schlag eingemauert da
      List<int[]> gap = new ArrayList<>();
      path(gap, hit, p, 0.32);
      for (int[] k : gap) for (int y = 102; y <= 104; y++) put(k[0], y, k[1], AIR);

      if (!v.extra.isEmpty()) {
         java.util.Set<Long> ours = new java.util.HashSet<>();
         for (int[] k : keep) ours.add(BlockPos.asLong(k[0], 0, k[1]));
         for (int[] k : gap) ours.add(BlockPos.asLong(k[0], 0, k[1]));
         ours.add(BlockPos.asLong(px, 0, pz));
         decor(v, ours);
      }

      // Worauf steht er wirklich?
      int py = 102;

      while (py > LOW && get((int)Math.floor(from.x), py, (int)Math.floor(from.z)).isAir()) py--;

      int hy = 102;

      while (hy > LOW && get(px, hy, pz).isAir()) hy--;

      from = new Vec3(from.x, py + 1, from.z);
      p = new Vec3(p.x, hy + 1, p.z);
      // Niemand startet in einem Block
      clear(start, 101);
      clear(from, py + 1);
      clear(p, hy + 1);
      // Durch Wände kann niemand schlagen: Der Blick auf ihn muss beim Schlag frei sein
      Vec3 eye = new Vec3(hit.x, 101.0 + 1.62, hit.z), aim = p.add(0.0, 1.3, 0.0);

      for (int i = 0; i <= 80; i++) {
         Vec3 q = eye.lerp(aim, i / 80.0);
         int y = (int)Math.floor(q.y);
         if (y > LOW + 1) put((int)Math.floor(q.x), y, (int)Math.floor(q.z), AIR);
      }

      float yaw = (float)Math.toDegrees(Math.atan2(-(p.x - start.x), p.z - start.z));
      return new Place(p, from, start, yaw, lead);
   }

   /** Was es auf Servern sonst noch so gibt. Was im Weg stünde, kommt nicht auf unseren Anlauf. */
   private static void decor(Variant v, java.util.Set<Long> way) {
      Random r = new Random(v.id * 90001L + 3L);
      r.nextLong();
      BlockState dirt = Blocks.GRASS_BLOCK.defaultBlockState();
      BlockState[] plants = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState()};
      BlockState[] steps = {Blocks.STONE_SLAB.defaultBlockState(), Blocks.OAK_SLAB.defaultBlockState(), Blocks.STONE_BRICK_STAIRS.defaultBlockState(), Blocks.OAK_STAIRS.defaultBlockState()};
      BlockState[] ice = {Blocks.ICE.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState()};
      BlockState[] posts = {Blocks.OAK_FENCE.defaultBlockState(), Blocks.COBBLESTONE_WALL.defaultBlockState(), Blocks.GLASS_PANE.defaultBlockState(), Blocks.IRON_BARS.defaultBlockState()};

      for (int x = -9; x <= 9; x++) {
         for (int z = -9; z <= 9; z++) {
            int y = 104;

            while (y > LOW && get(x, y, z).isAir()) y--;

            if (y <= LOW + 1 || y >= 103) continue;

            boolean mine = way.contains(BlockPos.asLong(x, 0, z));
            double q = r.nextDouble();
            int k = r.nextInt(4);
            if (v.is("Gras")) {
               put(x, y, z, dirt);
               if (q < 0.45) put(x, y + 1, z, plants[k]);
            }

            if (v.is("Eis") && q < 0.75) put(x, y, z, ice[k % 3]);
            if (v.is("Wasser") && !mine && q < 0.16) put(x, y, z, Blocks.WATER.defaultBlockState());
            if (v.is("Schnee") && q < 0.7) put(x, y + 1, z, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 1 + r.nextInt(mine ? 2 : 6)));
            if (mine) continue;

            if (v.is("Stufen") && q < 0.2) {
               BlockState s = steps[k];
               if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
                  s = s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.from2DDataValue(r.nextInt(4)));
               }

               put(x, y + 1, z, s);
            }

            if (v.is("Spinnweben") && q < 0.1) put(x, y + 1, z, Blocks.COBWEB.defaultBlockState());
            if (v.is("Zäune") && q < 0.1) put(x, y + 1, z, posts[k]);
         }
      }

      for (int i = v.is("Bäume") ? 3 + r.nextInt(4) : 0; i > 0; i--) {
         int x = r.nextInt(13) - 6, z = r.nextInt(13) - 6, y = 101;
         if (way.contains(BlockPos.asLong(x, 0, z)) || get(x, 100, z).isAir()) continue;

         for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int h = 3; h <= 5; h++) {
            if (Math.abs(a) + Math.abs(b) < (h == 5 ? 3 : 4) && inside(x + a, z + b) && get(x + a, y + h, z + b).isAir()) put(x + a, y + h, z + b, Blocks.OAK_LEAVES.defaultBlockState());
         }

         for (int h = 0; h < 5; h++) put(x, y + h, z, Blocks.OAK_LOG.defaultBlockState());
      }
   }

   private static void clear(Vec3 p, int y) {
      for (double x : new double[]{-0.3, 0.3}) {
         for (double z : new double[]{-0.3, 0.3}) {
            for (int k = 0; k < 2; k++) {
               put((int)Math.floor(p.x + x), y + k, (int)Math.floor(p.z + z), AIR);
            }
         }
      }
   }

   /** Kleinster Abstand von m zur Strecke zwischen a und b, von oben gesehen. */
   private static double apart(Vec3 m, Vec3 a, Vec3 b) {
      double dx = b.x - a.x, dz = b.z - a.z, l = dx * dx + dz * dz;
      double f = l < 1.0E-6 ? 0.0 : Math.max(0.0, Math.min(1.0, ((m.x - a.x) * dx + (m.z - a.z) * dz) / l));
      return Math.hypot(m.x - a.x - dx * f, m.z - a.z - dz * f);
   }

   private static void path(List<int[]> l, Vec3 a, Vec3 b, double w) {
      int n = Math.max(12, (int)Math.ceil(a.distanceTo(b) * 4.0));

      for (int i = 0; i <= n; i++) {
         Vec3 q = a.lerp(b, (double)i / n);

         for (double x : new double[]{-w, w}) {
            for (double z : new double[]{-w, w}) {
               l.add(new int[]{(int)Math.floor(q.x + x), (int)Math.floor(q.z + z), w == 0.0 ? 1 : 0});
            }
         }
      }
   }

   private static void shape(Variant v, int land, BlockState mat, int px, int pz, Vec3 p, Vec3 out) {
      Random r = v.r;
      int[] drops = {1, 1, 2, 2, 3, 4, 5, 20};
      switch (land) {
         case 1 -> {
            top(px, pz, 1, mat);
            if (r.nextInt(3) == 0) top(px + r.nextInt(3) - 1, pz + r.nextInt(3) - 1, 1, mat);
         }
         case 2 -> edge(r.nextInt(4), 1 + Variant.pick(r, 45, 35, 20), -drops[r.nextInt(8)], px, pz, mat, 0);
         case 3 -> {
            int d = r.nextInt(4), h = -drops[r.nextInt(8)];
            edge(d, 1 + r.nextInt(3), h, px, pz, mat, 0);
            edge((d + 1) % 4, 1 + r.nextInt(3), h, px, pz, mat, 0);
         }
         case 4 -> {
            for (int i = 1 + r.nextInt(4); i > 0; i--) {
               int x = r.nextInt(5) - 2, z = r.nextInt(5) - 2;
               if (x != 0 || z != 0) top(px + x, pz + z, -1 - r.nextInt(4), mat);
            }
         }
         case 5 -> {
            int w = 2 + r.nextInt(2), h = 2 + r.nextInt(2), x0 = px + r.nextInt(5) - 2 - r.nextInt(2), z0 = pz + r.nextInt(5) - 2 - r.nextInt(2), d = -1 - r.nextInt(3);
            for (int x = 0; x < w; x++) for (int z = 0; z < h; z++) if (x0 + x != px || z0 + z != pz) top(x0 + x, z0 + z, d, mat);
         }
         case 6 -> {
            int w = r.nextInt(3), d = -1 - r.nextInt(2), sx = r.nextInt(w + 1), sz = r.nextInt(w + 1);
            for (int x = 0; x <= w; x++) for (int z = 0; z <= w; z++) top(px - sx + x, pz - sz + z, d, mat);
         }
         case 7 -> edge(r.nextInt(4), 1 + r.nextInt(3), 1, px, pz, mat, 0);
         case 8 -> edge(r.nextInt(4), 1 + r.nextInt(3), 2 + r.nextInt(3), px, pz, mat, r.nextBoolean() ? 1 : 0);
         case 9 -> {
            int d = r.nextInt(4), h = 2 + r.nextInt(3);
            edge(d, 1 + r.nextInt(2), h, px, pz, mat, 1);
            edge((d + 1) % 4, 1 + r.nextInt(2), h, px, pz, mat, 1);
         }
         case 10 -> {
            int w = r.nextInt(2), h = -drops[2 + r.nextInt(6)];
            boolean x = Math.abs(out.x) > Math.abs(out.z);
            for (int a = -R; a <= R; a++) for (int b = -R; b <= R; b++) if (Math.abs(x ? b - pz : a - px) > w) top(a, b, h, mat);
         }
         case 11 -> {
            double much = 0.1 + r.nextDouble() * 0.25;
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) if ((x != px || z != pz) && r.nextDouble() < much) top(x, z, r.nextBoolean() ? 1 : -1 - r.nextInt(2), mat);
         }
         case 12 -> {
            for (int i = 1 + r.nextInt(4); i > 0; i--) {
               double cx = px + (r.nextDouble() - 0.5) * 8.0, cz = pz + (r.nextDouble() - 0.5) * 8.0, rad = 1.0 + r.nextDouble() * 1.8;
               for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
                  double d = Math.hypot(x - cx, z - cz);
                  if (d < rad && (x != px || z != pz)) top(x, z, -(int)Math.ceil((rad - d) * 1.3), mat);
               }
            }
         }
         case 13 -> {
            int h = 103 + r.nextInt(4), w = 1 + r.nextInt(8);
            for (int x = -w; x <= w; x++) for (int z = -w; z <= w; z++) put(px + x, h, pz + z, mat);
         }
         case 14 -> {
            for (int i = 1 + r.nextInt(7); i > 0; i--) {
               int x = r.nextInt(7) - 3, z = r.nextInt(7) - 3;
               if (x == 0 && z == 0) continue;

               put(px + x, r.nextInt(3) == 0 ? 100 : 101, pz + z, OBSIDIAN);
            }
         }
         case 15 -> {
            // Die Hälfte, auf der er steht, liegt höher oder tiefer als meine
            int d = Math.abs(out.x) > Math.abs(out.z) ? (out.x > 0.0 ? 1 : 0) : (out.z > 0.0 ? 3 : 2);
            int h = r.nextInt(3) == 0 ? -2 : r.nextBoolean() ? 1 : -1;
            edge(d, -(r.nextInt(2)), h, px, pz, mat, 0);
         }
         default -> {
         }
      }
   }

   /** Alles ab n Blöcken neben ihm in diese Richtung bekommt eine andere Höhe. 0 = +x, 1 = -x, 2 = +z, 3 = -z. */
   private static void edge(int d, int n, int h, int px, int pz, BlockState mat, int thin) {
      for (int a = n; a <= (thin == 1 ? n : 2 * R); a++) {
         for (int b = -2 * R; b <= 2 * R; b++) {
            int x = d == 0 ? px + a : d == 1 ? px - a : px + b;
            int z = d == 2 ? pz + a : d == 3 ? pz - a : pz + b;
            top(x, z, h, mat);
         }
      }
   }

   /** Setzt nur, was anders ist als in der Welt, auch die Krater der letzten Runde. */
   static int apply(ServerLevel l) {
      int n = 0;

      for (int y = LOW; y <= HIGH; y++) {
         for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
               BlockState want = get(x, y, z);
               if (l.getBlockState(at.set(x, y, z)) != want) {
                  l.setBlock(at.immutable(), want, 2 | 16 | 32);
                  n++;
               }
            }
         }
      }

      return n;
   }

   static void sweep(ServerLevel l) {
      List<Entity> all = new ArrayList<>();
      l.getAllEntities().forEach(e -> {
         if (!(e instanceof Player)) all.add(e);
      });
      all.forEach(Entity::discard);
   }

   /** Obsidian, das während der Runde dazukam. */
   static int added(ServerLevel l) {
      int n = 0;

      for (int y = 95; y <= HIGH; y++) {
         for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
               if (get(x, y, z).isAir() && l.getBlockState(at.set(x, y, z)).is(Blocks.OBSIDIAN)) n++;
            }
         }
      }

      return n;
   }
}
