package methodclient.util;

import methodclient.modules.World;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sucht Wege zu Fuß: gehen, springen, hinunterlassen, schräg um Ecken, über kleine Lücken, schwimmen und klettern.
 * Auf Wunsch auch mitten durch Stein, wenn das schneller geht als außen herum.
 * Alle Kosten sind Ticks. Die Suche lässt sich über mehrere Ticks verteilen.
 */
public final class Path {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final double INF = 1.0E9;
   private static final double RUN = 3.56;
   private static final double SWIM = 9.0;

   public enum How {
      WALK, JUMP, DROP, LEAP, SWIM, CLIMB
   }

   /** Ein Schritt: dahin kommen die Füße. */
   public static final class Step {
      public final int x, y, z;
      /** So hoch ist der Boden dort genau. */
      public final double floor;
      public final Path.How how;
      /** Das muss vorher noch weg. */
      public final List<BlockPos> dig;

      private Step(int x, int y, int z, double floor, Path.How how, List<BlockPos> dig) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.floor = floor;
         this.how = how;
         this.dig = dig;
      }

      public Vec3 mid() {
         return new Vec3(this.x + 0.5, this.floor, this.z + 0.5);
      }
   }

   /** Wohin es gehen soll. */
   public interface Goal {
      boolean done(int x, int y, int z);

      /** So viele Ticks dauert es von hier mindestens noch. */
      double left(int x, int y, int z);
   }

   /** Bis auf so viele Blöcke an diese Stelle heran. up: auch die Höhe muss ungefähr stimmen. */
   /** Raus aus der Lava und so weit weg, dass sie nicht gleich nachfließt. */
   public static Path.Goal dry() {
      return new Path.Goal() {
         @Override
         public boolean done(int x, int y, int z) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int a = -2; a <= 2; a++) {
               for (int b = -2; b <= 2; b++) {
                  for (int h = 0; h <= 3; h++) {
                     if (Math.abs(a) + Math.abs(b) < 4 && mc.level.getFluidState(p.set(x + a, y + h, z + b)).is(FluidTags.LAVA)) {
                        return false;
                     }
                  }
               }
            }

            return true;
         }

         @Override
         public double left(int x, int y, int z) {
            return 0.0;
         }
      };
   }

   public static Path.Goal near(double gx, double gy, double gz, double radius, boolean up) {
      return new Path.Goal() {
         @Override
         public boolean done(int x, int y, int z) {
            double dx = x + 0.5 - gx, dz = z + 0.5 - gz;
            return dx * dx + dz * dz <= radius * radius && (!up || Math.abs(y - gy) <= Math.max(1.0, radius));
         }

         @Override
         public double left(int x, int y, int z) {
            double dy = up ? y - gy : 0.0;
            return Math.max(0.0, flat(x + 0.5 - gx, z + 0.5 - gz) - radius) * RUN + (dy > 0.0 ? dy * 1.2 : -dy * 4.0);
         }
      };
   }

   /** Irgendwohin, von wo aus dieser Block in Reichweite ist. */
   public static Path.Goal reach(BlockPos p, double range) {
      return new Path.Goal() {
         @Override
         public boolean done(int x, int y, int z) {
            double dx = x - p.getX(), dy = y + 1.12 - p.getY(), dz = z - p.getZ();
            return dx * dx + dy * dy + dz * dz <= range * range;
         }

         @Override
         public double left(int x, int y, int z) {
            double dy = y + 1.12 - p.getY();
            return Math.max(0.0, flat(x - p.getX(), z - p.getZ()) - range) * RUN + Math.max(0.0, Math.abs(dy) - range) * (dy > 0.0 ? 1.2 : 4.0);
         }
      };
   }

   private static double flat(double dx, double dz) {
      double a = Math.abs(dx), b = Math.abs(dz);
      return Math.max(a, b) + 0.414 * Math.min(a, b);
   }

   // ---- Was der Weg darf

   public boolean dig;
   public boolean leaps = true;
   public boolean swims = true;
   public int fall = 3;
   /** Ich stehe schon in der Lava: Dann geht es auch durch sie hindurch, nur möglichst kurz. */
   public boolean brave;
   public int most = 40000;
   /** Diese Blöcke niemals abbauen. */
   public java.util.function.Predicate<BlockState> keep = s -> false;
   /** Nur hier darf gegraben werden. */
   public java.util.function.Predicate<BlockPos> only = p -> true;
   /** Um diese Stellen einen Bogen machen, weil es dort eben nicht weiterging. */
   public final java.util.Set<Long> avoid = new java.util.HashSet<>();

   // ---- Suche

   private static final class Node {
      final int x, y, z;
      double g = INF, f;
      Node from;
      Path.How how = Path.How.WALK;
      List<BlockPos> dig = List.of();
      int at = -1;
      boolean closed;

      Node(int x, int y, int z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }
   }

   private final Path.Goal goal;
   private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
   private final Long2IntOpenHashMap cells = new Long2IntOpenHashMap();
   private final Long2DoubleOpenHashMap digs = new Long2DoubleOpenHashMap();
   private Node[] heap = new Node[1024];
   private int size;
   private Node best;
   private Node first;
   private Node end;
   private boolean over;
   private boolean cut;
   private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

   public Path(BlockPos from, Path.Goal goal) {
      this.goal = goal;
      this.first = this.node(from.getX(), from.getY(), from.getZ());
      this.first.g = 0.0;
      this.first.f = goal.left(from.getX(), from.getY(), from.getZ());
      this.best = this.first;
      this.push(this.first);
   }

   /** Rechnet höchstens so viele Nanosekunden weiter. Wahr, wenn die Suche fertig ist. */
   public boolean run(long nanos) {
      long t = System.nanoTime() + nanos;
      int n = 0;

      while (!this.over) {
         if ((++n & 31) == 0 && System.nanoTime() > t) {
            return false;
         }

         Node a = this.pop();
         if (a == null || this.nodes.size() > this.most) {
            this.over = true;
            break;
         }

         a.closed = true;
         if (this.goal.done(a.x, a.y, a.z)) {
            this.end = a;
            this.over = true;
            break;
         }

         if (a.f - a.g < this.best.f - this.best.g - 0.01) {
            this.best = a;
         }

         this.expand(a);
      }

      return true;
   }

   /** Kommt der Weg bis ganz zum Ziel? */
   public boolean whole() {
      return this.end != null && !this.cut;
   }

   public int seen() {
      return this.nodes.size();
   }

   /** Der Weg ohne die Stelle, an der ich stehe. Geht es nicht bis zum Ziel, dann so nah wie möglich heran. Leer: geht gar nicht. */
   public List<Path.Step> steps() {
      ArrayList<Path.Step> l = new ArrayList<>();

      for (Node a = this.end != null ? this.end : this.best; a != null && a.from != null; a = a.from) {
         int f = this.floor(a.x, a.y, a.z);
         l.add(new Path.Step(a.x, a.y, a.z, a.y + (f <= NONE ? 0 : f) / 16.0, a.how, a.dig));
      }

      java.util.Collections.reverse(l);
      if (this.dig) {
         // Führt der Weg später über einen Block, den er vorher abbaut, geht er nur bis dorthin. Von da aus wird neu gesucht
         java.util.Set<BlockPos> gone = new java.util.HashSet<>();

         for (int i = 0; i < l.size(); i++) {
            Path.Step s = l.get(i);
            if (i > 0 && gone.contains(new BlockPos(s.x, s.y - 1, s.z))) {
               this.cut = true;
               return new ArrayList<>(l.subList(0, i));
            }

            gone.addAll(s.dig);
         }
      }

      return l;
   }

   private Node node(int x, int y, int z) {
      long k = BlockPos.asLong(x, y, z);
      Node a = this.nodes.get(k);
      if (a == null) {
         a = new Node(x, y, z);
         this.nodes.put(k, a);
      }

      return a;
   }

   private void offer(Node from, int x, int y, int z, double cost, Path.How how, List<BlockPos> dig) {
      if (cost >= INF) {
         return;
      }

      Node a = this.node(x, y, z);
      if (a.closed || this.dig && this.gone(from, x, y - 1, z)) {
         return;
      }

      if (!this.avoid.isEmpty() && this.avoid.contains(BlockPos.asLong(x, y, z))) {
         cost += 60.0;
      }

      double g = from.g + cost + this.risk(x, y, z);
      if (g < a.g - 1.0E-6) {
         a.g = g;
         a.f = g + this.goal.left(x, y, z) * (this.dig ? 2.0 : 1.02);
         a.from = from;
         a.how = how;
         a.dig = dig.isEmpty() ? List.of() : List.copyOf(dig);
         if (a.at < 0) {
            this.push(a);
         } else {
            this.up(a.at);
         }
      }
   }

   /** Habe ich diesen Block auf den letzten Schritten bis hierher selbst abgebaut? Dann trägt er mich nicht mehr. */
   private boolean gone(Node a, int x, int y, int z) {
      for (int i = 0; i < 12 && a != null; i++, a = a.from) {
         for (int k = 0; k < a.dig.size(); k++) {
            BlockPos p = a.dig.get(k);
            if (p.getY() == y && p.getX() == x && p.getZ() == z) {
               return true;
            }
         }
      }

      return false;
   }

   private void push(Node a) {
      if (this.size == this.heap.length) {
         this.heap = java.util.Arrays.copyOf(this.heap, this.size * 2);
      }

      this.heap[this.size] = a;
      a.at = this.size++;
      this.up(a.at);
   }

   private Node pop() {
      if (this.size == 0) {
         return null;
      }

      Node a = this.heap[0], b = this.heap[--this.size];
      this.heap[this.size] = null;
      a.at = -1;
      if (this.size > 0) {
         this.heap[0] = b;
         b.at = 0;
         int i = 0;

         while (true) {
            int c = i * 2 + 1;
            if (c >= this.size) {
               break;
            }

            if (c + 1 < this.size && this.heap[c + 1].f < this.heap[c].f) {
               c++;
            }

            if (this.heap[c].f >= b.f) {
               break;
            }

            this.heap[i] = this.heap[c];
            this.heap[i].at = i;
            i = c;
         }

         this.heap[i] = b;
         b.at = i;
      }

      return a;
   }

   private void up(int i) {
      Node a = this.heap[i];

      while (i > 0) {
         int p = (i - 1) / 2;
         if (this.heap[p].f <= a.f) {
            break;
         }

         this.heap[i] = this.heap[p];
         this.heap[i].at = i;
         i = p;
      }

      this.heap[i] = a;
      a.at = i;
   }

   // ---- Die Welt

   private static final int TOP = 31;
   private static final int BAD = 32;
   private static final int WET = 64;
   private static final int RUNG = 128;
   private static final int THIN = 256;
   private static final int DOOR = 512;
   private static final int LOOSE = 1024;
   private static final int LAVA = 2048;
   private static final int SLOW = 4096;
   private static final int READ = 1 << 20;
   private static final int NONE = -100;
   private static final int WATER = -101;
   private static final int LADDER = -102;
   private static final int WALL = -103;

   private int cell(int x, int y, int z) {
      long k = BlockPos.asLong(x, y, z);
      int c = this.cells.get(k);
      if (c == 0) {
         c = this.look(x, y, z) | READ;
         this.cells.put(k, c);
      }

      return c;
   }

   private int look(int x, int y, int z) {
      if (!mc.level.hasChunk(x >> 4, z >> 4)) {
         return 16 | BAD;
      }

      this.at.set(x, y, z);
      BlockState s = mc.level.getBlockState(this.at);
      if (s.isAir()) {
         return 0;
      }

      Block b = s.getBlock();
      int r = 0;
      if (!s.getFluidState().isEmpty()) {
         r |= s.getFluidState().is(FluidTags.LAVA) ? (this.brave ? LAVA : LAVA | BAD) : WET;
      }

      if (b instanceof BaseFireBlock
         || b instanceof CampfireBlock
         || s.is(Blocks.CACTUS)
         || s.is(Blocks.SWEET_BERRY_BUSH)
         || s.is(Blocks.MAGMA_BLOCK)
         || s.is(Blocks.WITHER_ROSE)
         || s.is(Blocks.POWDER_SNOW)
         || s.is(Blocks.NETHER_PORTAL)
         || s.is(Blocks.END_PORTAL)) {
         r |= BAD;
      }

      if (s.is(Blocks.COBWEB) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.HONEY_BLOCK)) {
         r |= SLOW;
      }

      if (b instanceof FallingBlock) {
         r |= LOOSE;
      }

      if (s.is(BlockTags.CLIMBABLE) && !s.is(Blocks.SCAFFOLDING)) {
         return r | RUNG;
      }

      VoxelShape v = s.getCollisionShape(mc.level, this.at);
      if (b instanceof DoorBlock && s.is(BlockTags.WOODEN_DOORS) || b instanceof FenceGateBlock) {
         return r | DOOR;
      }

      if (v.isEmpty()) {
         return r;
      }

      int top = (int)Math.ceil(v.max(Direction.Axis.Y) * 16.0 - 1.0E-4);
      if (v.max(Direction.Axis.X) - v.min(Direction.Axis.X) < 0.7 || v.max(Direction.Axis.Z) - v.min(Direction.Axis.Z) < 0.7) {
         r |= THIN;
      }

      return r | Math.max(1, Math.min(TOP, top));
   }

   private boolean open(int x, int y, int z) {
      int c = this.cell(x, y, z);
      return (c & TOP) == 0 && (c & BAD) == 0;
   }

   /** Boden für die Füße in diesem Feld, in Sechzehnteln: 0 genau unten, bis 8 für halbe Stufen. Sonst Wasser, Leiter, Luft oder Wand. */
   private int floor(int x, int y, int z) {
      int c = this.cell(x, y, z), t = c & TOP;
      if ((c & BAD) != 0 || t > 8 || t > 0 && (c & THIN) != 0) {
         return WALL;
      }

      if (t > 0) {
         return t;
      }

      if ((c & WET) != 0 && (this.cell(x, y + 1, z) & WET) != 0) {
         // Tiefes Wasser: da wird geschwommen, nicht auf dem Grund gelaufen
         return WATER;
      }

      int u = this.cell(x, y - 1, z), h = u & TOP;
      if (h >= 9 && h <= 16 && (u & THIN) == 0) {
         return (u & BAD) != 0 ? WALL : h - 16;
      }

      return (c & RUNG) != 0 || (u & RUNG) != 0 && t == 0 ? LADDER : (c & WET) != 0 ? WATER : NONE;
   }

   /** Passt der Körper hinein, wenn die Füße hier so hoch stehen? */
   private boolean body(int x, int y, int z, int floor) {
      return this.open(x, y + 1, z) && (floor <= 3 || this.open(x, y + 2, z));
   }

   /** Was es kostet, dieses Feld frei zu machen. 0: ist schon frei. */
   private double make(int x, int y, int z, List<BlockPos> out) {
      int c = this.cell(x, y, z);
      if ((c & TOP) == 0 && (c & BAD) == 0) {
         return (c & DOOR) != 0 ? 4.0 : 0.0;
      }

      if (!this.dig) {
         return INF;
      }

      long k = BlockPos.asLong(x, y, z);
      double d = this.digs.getOrDefault(k, -1.0);
      if (d < 0.0) {
         d = this.effort(x, y, z, c);
         this.digs.put(k, d);
      }

      if (d < INF) {
         out.add(new BlockPos(x, y, z));
      }

      return d;
   }

   private double effort(int x, int y, int z, int c) {
      if ((c & (LAVA | WET)) != 0) {
         return INF;
      }

      BlockPos p = new BlockPos(x, y, z);
      BlockState s = mc.level.getBlockState(p);
      if (s.getBlock() instanceof BaseEntityBlock || this.keep.test(s) || !mc.level.hasChunk(x >> 4, z >> 4) || !this.only.test(p)) {
         return INF;
      }

      // Neben Lava oder Wasser nichts aufmachen
      for (Direction d : Direction.values()) {
         if (d != Direction.DOWN && (this.cell(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ()) & (LAVA | WET)) != 0) {
            return INF;
         }
      }

      double t = World.AutoTool.ticks(s, p);
      if (t > 400.0) {
         return INF;
      }

      // Nach jedem Block macht das Spiel eine kurze Pause, dazu kommt das Umschauen
      t = t <= 1.0 ? 3.0 : t * 1.05 + 7.0;

      for (int i = 1; i < 12 && (this.cell(x, y + i, z) & LOOSE) != 0; i++) {
         t += 12.0;
      }

      return t;
   }

   /** Aufschlag für Stellen, an denen man ungern langläuft. */
   private double risk(int x, int y, int z) {
      double r = (this.cell(x, y, z) & LAVA) != 0 ? 30.0 : 0.0;

      for (int i = 0; i < 4; i++) {
         int a = x + DX[i], b = z + DZ[i];
         if (((this.cell(a, y, b) | this.cell(a, y - 1, b)) & LAVA) != 0) {
            r += 12.0;
         }
      }

      if ((this.cell(x, y + 1, z) & WET) != 0) {
         // Kopf unter Wasser: langsamer, und die Luft wird knapp
         r += 6.0;
      } else if ((this.cell(x, y, z) & WET) != 0 && this.floor(x, y, z) > NONE) {
         r += 3.5;
      }

      return r + ((this.cell(x, y, z) | this.cell(x, y - 1, z)) & SLOW) * 4.0 / SLOW;
   }

   private static final int[] DX = {1, 0, -1, 0};
   private static final int[] DZ = {0, 1, 0, -1};

   private void expand(Node a) {
      int x = a.x, y = a.y, z = a.z, here = this.floor(x, y, z);
      boolean wet = here == WATER, rung = here == LADDER || (this.cell(x, y, z) & RUNG) != 0;
      double base = here > NONE ? here / 16.0 : 0.0;
      ArrayList<BlockPos> l = new ArrayList<>(4);

      for (int i = 0; i < 4; i++) {
         int dx = DX[i], dz = DZ[i], nx = x + dx, nz = z + dz;
         // Geradeaus
         l.clear();
         double d = this.make(nx, y, nz, l);
         int f = this.floor(nx, y, nz);
         if (f == WALL && d < INF && !l.isEmpty()) {
            // Erst freimachen, dann stehe ich auf dem Block darunter
            int u = this.cell(nx, y - 1, nz), h = u & TOP;
            f = h >= 9 && h <= 16 && (u & (THIN | BAD)) == 0 ? h - 16 : NONE;
         } else if (f > 0) {
            // Eine halbe Stufe: darauf laufen statt sie abzubauen
            l.clear();
            d = 0.0;
         }

         boolean low = d < INF;
         if (low) {
            d += this.make(nx, y + 1, nz, l);
            if (f > 3) {
               d += this.make(nx, y + 2, nz, l);
            }
         }

         if (d < INF) {
            double pace = wet || f == WATER ? SWIM : l.isEmpty() ? RUN : 4.7;
            if (f > NONE) {
               double rise = f / 16.0 - base;
               if (rise <= 0.6 || !wet && this.open(x, y + 2, z)) {
                  this.offer(a, nx, y, nz, pace + d + (rise > 0.6 ? 3.0 : 0.0), rise > 0.6 ? Path.How.JUMP : wet ? Path.How.SWIM : Path.How.WALK, l);
               }
            } else if (f == WATER && this.swims) {
               this.offer(a, nx, y, nz, pace + d, Path.How.SWIM, l);
            } else if (f == LADDER) {
               this.offer(a, nx, y, nz, pace + d + 2.0, Path.How.WALK, l);
            } else if (f == NONE) {
               this.down(a, nx, y, nz, pace + d, l);
            }
         }

         // Eins hoch
         l.clear();
         int g = this.floor(nx, y + 1, nz);
         double e = 0.0;
         if (g == WALL || !this.body(nx, y + 1, nz, Math.max(0, g))) {
            int u = this.cell(nx, y, nz), h = u & TOP;
            e = h >= 9 && h <= 16 && (u & (THIN | BAD)) == 0 ? this.make(nx, y + 1, nz, l) + this.make(nx, y + 2, nz, l) : INF;
            g = h - 16;
         }

         if (e < INF && g > NONE && 1.0 + g / 16.0 - base <= 1.2) {
            e += this.make(x, y + 2, z, l);
            if (e < INF) {
               this.offer(a, nx, y + 1, nz, (wet ? SWIM : RUN) + 4.0 + e, Path.How.JUMP, l);
            }
         }

         if (this.leaps && !wet && here > NONE && here <= 0 && this.floor(nx, y, nz) <= NONE) {
            this.leap(a, dx, dz);
         }
      }

      // Schräg, wenn beide Ecken frei sind
      for (int i = 0; i < 4; i++) {
         int dx = DX[i] + DX[(i + 1) % 4], dz = DZ[i] + DZ[(i + 1) % 4], nx = x + dx, nz = z + dz;
         int f = this.floor(nx, y, nz);
         if ((f > NONE || f == WATER && this.swims) && this.body(nx, y, nz, Math.max(0, f)) && Math.abs(Math.max(0, f) / 16.0 - base) <= 0.6
            && this.free(nx, y, z) && this.free(x, y, nz)) {
            this.offer(a, nx, y, nz, (wet || f == WATER ? SWIM : RUN) * 1.414, f == WATER ? Path.How.SWIM : Path.How.WALK, List.of());
         }
      }

      if (rung || wet) {
         int f = this.floor(x, y + 1, z);
         if ((f > NONE || f == LADDER || f == WATER) && this.open(x, y + 2, z)) {
            this.offer(a, x, y + 1, z, rung ? 8.5 : 6.0, rung ? Path.How.CLIMB : Path.How.SWIM, List.of());
         }

         f = this.floor(x, y - 1, z);
         if (f > NONE || f == LADDER || f == WATER) {
            this.offer(a, x, y - 1, z, 6.7, rung ? Path.How.CLIMB : Path.How.SWIM, List.of());
         }
      } else if (this.floor(x, y - 1, z) == LADDER) {
         this.offer(a, x, y - 1, z, 7.5, Path.How.CLIMB, List.of());
      }

      if (this.dig && !wet && !rung) {
         // Nach unten graben, aber nie ins Leere
         l.clear();
         double d = this.make(x, y - 1, z, l);
         if (d < INF && !l.isEmpty()) {
            for (int k = 1; k <= this.fall; k++) {
               int u = this.cell(x, y - 1 - k, z), h = u & TOP;
               if ((u & (BAD | LAVA)) != 0) {
                  break;
               }

               if (h >= 9 && h <= 16 && (u & THIN) == 0) {
                  this.offer(a, x, y - k, z, d + 5.0 + 2.0 * k, Path.How.DROP, l);
                  break;
               }

               if (h > 0) {
                  break;
               }
            }
         }
      }
   }

   private boolean free(int x, int y, int z) {
      return this.open(x, y, z) && this.open(x, y + 1, z) && ((this.cell(x, y - 1, z) & BAD) == 0);
   }

   /** Über die Kante hinunter. Ins Wasser darf es tief gehen. */
   private void down(Node a, int x, int y, int z, double cost, List<BlockPos> l) {
      for (int k = 1; k <= 24; k++) {
         int f = this.floor(x, y - k, z);
         if (f > NONE) {
            if (k <= this.fall) {
               this.offer(a, x, y - k, z, cost + 3.0 + 2.2 * k, Path.How.DROP, l);
            }

            return;
         }

         if (f == WATER && this.swims) {
            this.offer(a, x, y - k, z, cost + 4.0 + 1.5 * k, Path.How.DROP, l);
            return;
         }

         if (f == WALL) {
            return;
         }
      }
   }

   /** Mit Anlauf über eine Lücke von höchstens drei Blöcken. */
   private void leap(Node a, int dx, int dz) {
      if (!this.open(a.x, a.y + 2, a.z)) {
         return;
      }

      boolean speed = a.from != null && a.x - a.from.x == dx && a.z - a.from.z == dz && a.y == a.from.y && a.how == Path.How.WALK;

      for (int k = 1; k <= 4; k++) {
         int x = a.x + dx * k, z = a.z + dz * k;
         if (!this.open(x, a.y, z) && this.floor(x, a.y, z) <= NONE || !this.open(x, a.y + 1, z) || !this.open(x, a.y + 2, z)) {
            return;
         }

         if (k < 2) {
            continue;
         }

         int f = this.floor(x, a.y, z), h = a.y;
         if (f <= NONE && k < 4 && this.open(x, a.y - 1, z)) {
            f = this.floor(x, a.y - 1, z);
            h--;
         }

         if (f > NONE) {
            if (f <= 0 && (k < 4 || speed)) {
               this.offer(a, x, h, z, k * RUN + (k == 2 ? 7.0 : k == 3 ? 12.0 : 30.0), Path.How.LEAP, List.of());
            }

            return;
         }
      }
   }
}
