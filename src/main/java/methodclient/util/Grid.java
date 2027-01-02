package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Schneller Ausschnitt der Welt zum Vorausrechnen: nur was fest ist, jeden Tick frisch gelesen.
 * Rechnet Zusammenstöße und Explosions-Sicht genauso wie Minecraft, aber ohne für jeden Schritt die Welt zu fragen.
 */
public final class Grid {
   /** Der Ausschnitt für alles, was im normalen Spieltakt rechnet. Wer nebenher auf einem anderen Kern rechnet, braucht einen eigenen. */
   public static final Grid MAIN = new Grid();
   private static final int N = 32;
   private static final int M = N - 1;
   private final long[] keys = new long[N * N * N];
   private final int[] stamps = new int[N * N * N];
   private final byte[] kinds = new byte[N * N * N];
   private final double[][] shapes = new double[N * N * N][];
   private final float[] slips = new float[N * N * N];
   private final byte[] marks = new byte[N * N * N];
   private final float[] tough = new float[N * N * N];
   /** Luft, ersetzbar (Gras, Luft), Obsidian oder Bedrock, anklickbar. */
   public static final int AIR = 1;
   public static final int SOFT = 2;
   public static final int BASE = 4;
   public static final int CLICK = 8;
   /** Bremst: Wasser und Spinnweben. */
   public static final int WATER = 16;
   public static final int WEB = 32;
   /** Hält nichts auf, aber ein Klick bleibt daran hängen: Gras, Blumen, Fackeln, Spinnweben. */
   public static final int VEIL = 64;
   /** Kam seit dem letzten Lesen überhaupt so etwas vor? Spart sonst das Nachsehen. */
   private boolean damp;
   private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
   private int stamp = 1;
   private static final byte EMPTY = 0;
   private static final byte FULL = 1;
   private static final byte SHAPE = 2;
   private static final double E = 1.0E-7;

   /** Ab jetzt neu lesen. */
   public void next() {
      stamp++;
      dugs = 0;
      damp = false;
   }

   // ---- Geplante Blöcke und Krater: direkt eingetragen und der Reihe nach wieder rückgängig gemacht

   private final int[] dug = new int[4096];
   private final long[] dugKey = new long[4096];
   private final byte[] dugKind = new byte[4096];
   private final byte[] dugMark = new byte[4096];
   private int dugs;
   private final int[] found = new int[4096];
   private final int[] seenAt = new int[N * N * N];
   private int look;

   private void put(int i, byte kind, int mark) {
      if (dugs < dug.length) {
         dug[dugs] = i;
         dugKey[dugs] = keys[i];
         dugKind[dugs] = kinds[i];
         dugMark[dugs++] = marks[i];
         kinds[i] = kind;
         marks[i] = (byte)mark;
         stir(i);
      }
   }

   /** Rechnet ab jetzt so, als stünde hier schon Obsidian. */
   public void add(BlockPos p) {
      if (p != null) {
         int i = index(p.getX(), p.getY(), p.getZ());
         kind(p.getX(), p.getY(), p.getZ(), i);
         put(i, FULL, BASE | CLICK);
      }
   }

   /** Rechnet ab jetzt so, als wären diese Blöcke weg. */
   public void dig(int[] cells) {
      for (int i : cells) {
         if (kinds[i] != EMPTY | marks[i] != (AIR | SOFT)) {
            put(i, EMPTY, AIR | SOFT);
         }
      }
   }

   public int dug() {
      return dugs;
   }

   /** Macht geplante Blöcke und Krater wieder rückgängig, bis nur noch so viele Änderungen übrig sind. */
   public void fill(int to) {
      while (dugs > to) {
         int i = dug[--dugs];
         if (keys[i] == dugKey[dugs]) {
            kinds[i] = dugKind[dugs];
            marks[i] = dugMark[dugs];
            stir(i);
         }
      }
   }

   // ---- Krater: was eine Explosion wegsprengt

   /** Alle Richtungen, in die eine Explosion wirkt, wie im Spiel. Erst die nach unten, dann die nach oben. */
   private static final double[] RAYS = rays();
   private static final int DOWN = 676 * 3;

   private static double[] rays() {
      double[] r = new double[1352 * 3];
      int n = 0;

      for (int half = 0; half < 2; half++) {
         for (int a = 0; a < 16; a++) {
            for (int b = half * 8; b < half * 8 + 8; b++) {
               for (int c = 0; c < 16; c++) {
                  if (a == 0 || a == 15 || b == 0 || b == 15 || c == 0 || c == 15) {
                     double dx = a / 15.0F * 2.0F - 1.0F, dy = b / 15.0F * 2.0F - 1.0F, dz = c / 15.0F * 2.0F - 1.0F;
                     double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                     r[n++] = dx / l * 0.3F;
                     r[n++] = dy / l * 0.3F;
                     r[n++] = dz / l * 0.3F;
                  }
               }
            }
         }
      }

      return r;
   }

   /** Was an dieser Stelle ist, als Bits. */
   public int mark(int x, int y, int z) {
      int i = index(x, y, z);
      kind(x, y, z, i);
      return marks[i];
   }

   /** Welche Blöcke ein Crystal an dieser Stelle wegsprengt, als Liste für dig. Nur Mitte und Stärke, der Zufall am Rand fehlt. */
   public int[] crater(double cx, double cy, double cz) {
      int n = 0;
      look++;
      boolean above = false;

      for (int x = Mth.floor(cx) - 5; x <= Mth.floor(cx) + 5 && !above; x++) {
         for (int z = Mth.floor(cz) - 5; z <= Mth.floor(cz) + 5 && !above; z++) {
            for (int y = Mth.floor(cy + 0.01); y <= Mth.floor(cy) + 5 && !above; y++) {
               above = (mark(x, y, z) & AIR) == 0;
            }
         }
      }

      for (int r = 0; r < (above ? RAYS.length : DOWN); r += 3) {
         double dx = RAYS[r], dy = RAYS[r + 1], dz = RAYS[r + 2], x = cx, y = cy, z = cz;

         for (float h = 6.0F * 1.12F; h > 0.0F; h -= 0.22500001F) {
            int ix = Mth.floor(x), iy = Mth.floor(y), iz = Mth.floor(z), i = index(ix, iy, iz);
            kind(ix, iy, iz, i);
            int m = marks[i];
            if ((m & AIR) == 0) {
               h -= ((m & BASE) != 0 ? 1200.0F : tough[i]) * 0.3F + 0.09F;
               if (h > 0.0F && seenAt[i] != look && n < found.length) {
                  seenAt[i] = look;
                  found[n++] = i;
               }
            }

            x += dx;
            y += dy;
            z += dz;
         }
      }

      return java.util.Arrays.copyOf(found, n);
   }

   // ---- Wo ein Crystal hinkann

   private final byte[] spots = new byte[N * N * N];
   private final int[] spotAt = new int[N * N * N];
   public static final int LIES = 2;
   public static final int GRASS = 128;

   /** Hat sich dieser Block geändert, stimmt es für ihn und die daneben nicht mehr. */
   private void stir(int i) {
      int x = i / (N * N), y = i / N & M, z = i & M;
      spotAt[i] = 0;
      spotAt[index(x - 1, y, z)] = 0;
      spotAt[index(x + 1, y, z)] = 0;
      spotAt[index(x, y - 1, z)] = 0;
      spotAt[index(x, y + 1, z)] = 0;
      spotAt[index(x, y, z - 1)] = 0;
      spotAt[index(x, y, z + 1)] = 0;
   }

   /** Kann hier Obsidian mit Crystal hin? 0: nein. Sonst Bits: 1 ja, LIES: liegt schon, ab 4 fünf Bits für die Seiten zum Anklicken, GRASS: Gras steht da. */
   public int spot(int x, int y, int z) {
      int i = index(x, y, z);
      kind(x, y, z, i);
      if (spotAt[i] != stamp) {
         spotAt[i] = stamp;
         spots[i] = (byte)look(x, y, z, marks[i]);
      }

      return spots[i] & 255;
   }

   private int look(int x, int y, int z, int f) {
      if ((f & (BASE | SOFT)) == 0 || (mark(x, y + 1, z) & AIR) == 0) {
         return 0;
      }

      if ((f & BASE) != 0) {
         return 1 | LIES;
      }

      int sides = ((mark(x, y - 1, z) & CLICK) != 0 ? 4 : 0) | ((mark(x - 1, y, z) & CLICK) != 0 ? 8 : 0) | ((mark(x + 1, y, z) & CLICK) != 0 ? 16 : 0)
         | ((mark(x, y, z - 1) & CLICK) != 0 ? 32 : 0) | ((mark(x, y, z + 1) & CLICK) != 0 ? 64 : 0);
      return sides == 0 ? 0 : 1 | sides | ((f & VEIL) != 0 ? GRASS : 0);
   }

   private static int index(int x, int y, int z) {
      return ((x & M) * N + (y & M)) * N + (z & M);
   }

   private byte kind(int x, int y, int z, int i) {
      long k = BlockPos.asLong(x, y, z);

      if (stamps[i] != stamp || keys[i] != k) {
         stamps[i] = stamp;
         keys[i] = k;
         spotAt[i] = 0;
         kinds[i] = read(x, y, z, i);
      }

      return kinds[i];
   }

   private byte read(int x, int y, int z, int i) {
      Minecraft mc = Minecraft.getInstance();
      at.set(x, y, z);
      BlockState s = mc.level.getBlockState(at);
      slips[i] = s.getBlock().getFriction();
      if (s.isAir()) {
         marks[i] = AIR | SOFT;
         tough[i] = 0.0F;
         return EMPTY;
      }

      if (this != MAIN && (s.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock || s.getBlock() instanceof net.minecraft.world.level.block.piston.MovingPistonBlock)) {
         // Deren Form steht in ihren Daten. Die darf nur das Spiel selbst anfassen, nebenher zählen sie als ganzer Block
         marks[i] = CLICK;
         tough[i] = 2.0F;
         return FULL;
      }

      boolean soft = s.canBeReplaced();
      marks[i] = (byte)((soft ? SOFT : 0) | (s.is(net.minecraft.world.level.block.Blocks.OBSIDIAN) || s.is(net.minecraft.world.level.block.Blocks.BEDROCK) ? BASE : 0)
         | (!soft && !s.getShape(mc.level, at).isEmpty() ? CLICK : 0));
      tough[i] = Math.max(s.getBlock().getExplosionResistance(), s.getFluidState().isEmpty() ? 0.0F : 100.0F);
      if (s.is(net.minecraft.world.level.block.Blocks.COBWEB) || s.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
         marks[i] |= s.is(net.minecraft.world.level.block.Blocks.COBWEB) ? WEB : WATER;
         damp = true;
      }

      VoxelShape v = s.getCollisionShape(mc.level, at);
      boolean veil = v.isEmpty();
      if (veil) {
         v = s.getShape(mc.level, at);
         if (v.isEmpty()) {
            return EMPTY;
         }

         marks[i] |= VEIL;
      }

      if (!veil && v == net.minecraft.world.phys.shapes.Shapes.block()) {
         return FULL;
      }

      java.util.List<AABB> l = v.toAabbs();
      if (!veil && l.size() == 1) {
         AABB b = l.get(0);
         if (b.minX == 0.0 && b.minY == 0.0 && b.minZ == 0.0 && b.maxX == 1.0 && b.maxY == 1.0 && b.maxZ == 1.0) {
            return FULL;
         }
      }

      double[] d = new double[l.size() * 6];

      for (int n = 0; n < l.size(); n++) {
         AABB b = l.get(n);
         d[n * 6] = b.minX;
         d[n * 6 + 1] = b.minY;
         d[n * 6 + 2] = b.minZ;
         d[n * 6 + 3] = b.maxX;
         d[n * 6 + 4] = b.maxY;
         d[n * 6 + 5] = b.maxZ;
      }

      shapes[i] = d;
      return veil ? EMPTY : SHAPE;
   }

   /** Wie glatt der Block an dieser Stelle ist: 0.6 normal, Eis fast 1. */
   public float slip(double x, double y, double z) {
      int a = Mth.floor(x), b = Mth.floor(y), c = Mth.floor(z);
      int i = index(a, b, c);
      kind(a, b, c, i);
      return stamps[i] == stamp && keys[i] == BlockPos.asLong(a, b, c) ? slips[i] : 0.6F;
   }

   public boolean solid(int x, int y, int z) {
      return kind(x, y, z, index(x, y, z)) != EMPTY;
   }

   /** Steckt diese Kiste in Wasser oder in einem Netz? Beides als Bits. */
   public int touch(double x0, double y0, double z0, double x1, double y1, double z1) {
      if (!damp) {
         return 0;
      }

      int got = 0;

      for (int x = Mth.floor(x0 + 0.001); x <= Mth.floor(x1 - 0.001); x++) {
         for (int y = Mth.floor(y0 + 0.001); y <= Mth.floor(y1 - 0.001); y++) {
            for (int z = Mth.floor(z0 + 0.001); z <= Mth.floor(z1 - 0.001); z++) {
               int m = mark(x, y, z);
               // Wasser ist oben nicht ganz voll, außer es steht noch welches darüber
               got |= m & WEB | ((m & WATER) != 0 && (y0 < y + 0.88 || (mark(x, y + 1, z) & WATER) != 0) ? WATER : 0);
            }
         }
      }

      return got;
   }

   /** Ein ganzer Block, an den man setzen und auf dem man stehen kann. */
   public boolean full(int x, int y, int z) {
      return kind(x, y, z, index(x, y, z)) == FULL;
   }

   /** Wie weit kommt diese Kiste auf der Achse (0 x, 1 y, 2 z), bis sie anstößt? */
   public double slide(int axis, double x0, double y0, double z0, double x1, double y1, double z1, double d) {
      if (Math.abs(d) < E) {
         return 0.0;
      }

      int ax = Mth.floor((axis == 0 && d < 0.0 ? x0 + d : x0) - E);
      int bx = Mth.floor((axis == 0 && d > 0.0 ? x1 + d : x1) + E);
      // Zäune und Mauern sind höher als ihr Block, darum einen tiefer anfangen
      int ay = Mth.floor((axis == 1 && d < 0.0 ? y0 + d : y0) - E) - 1;
      int by = Mth.floor((axis == 1 && d > 0.0 ? y1 + d : y1) + E);
      int az = Mth.floor((axis == 2 && d < 0.0 ? z0 + d : z0) - E);
      int bz = Mth.floor((axis == 2 && d > 0.0 ? z1 + d : z1) + E);

      for (int x = ax; x <= bx; x++) {
         for (int y = ay; y <= by; y++) {
            for (int z = az; z <= bz; z++) {
               int i = index(x, y, z);
               byte k = kind(x, y, z, i);
               if (k == EMPTY) {
                  continue;
               }

               if (k == FULL) {
                  d = stop(axis, x0, y0, z0, x1, y1, z1, d, x, y, z, x + 1.0, y + 1.0, z + 1.0);
               } else {
                  double[] s = shapes[i];

                  for (int n = 0; n < s.length; n += 6) {
                     d = stop(axis, x0, y0, z0, x1, y1, z1, d, x + s[n], y + s[n + 1], z + s[n + 2], x + s[n + 3], y + s[n + 4], z + s[n + 5]);
                  }
               }
            }
         }
      }

      return Math.abs(d) < E ? 0.0 : d;
   }

   private static double stop(
      int axis, double x0, double y0, double z0, double x1, double y1, double z1, double d, double a0, double b0, double c0, double a1, double b1, double c1
   ) {
      if (axis != 0 && (x1 - E <= a0 || x0 + E >= a1) || axis != 1 && (y1 - E <= b0 || y0 + E >= b1) || axis != 2 && (z1 - E <= c0 || z0 + E >= c1)) {
         return d;
      }

      double lo = axis == 0 ? x0 : axis == 1 ? y0 : z0;
      double hi = axis == 0 ? x1 : axis == 1 ? y1 : z1;
      double from = axis == 0 ? a0 : axis == 1 ? b0 : c0;
      double to = axis == 0 ? a1 : axis == 1 ? b1 : c1;
      if (d > 0.0) {
         double g = from - hi;
         return g >= -E && g < d ? g : d;
      }

      double g = to - lo;
      return g <= E && g > d ? g : d;
   }

   /** Ragt diese Kiste irgendwo in einen festen Block? */
   public boolean free(double x0, double y0, double z0, double x1, double y1, double z1) {
      int ax = Mth.floor(x0 + E), bx = Mth.floor(x1 - E);
      int ay = Mth.floor(y0 + E) - 1, by = Mth.floor(y1 - E);
      int az = Mth.floor(z0 + E), bz = Mth.floor(z1 - E);

      for (int x = ax; x <= bx; x++) {
         for (int y = ay; y <= by; y++) {
            for (int z = az; z <= bz; z++) {
               int i = index(x, y, z);
               byte k = kind(x, y, z, i);
               if (k == FULL && y >= ay + 1) {
                  return false;
               }

               if (k == SHAPE) {
                  double[] s = shapes[i];

                  for (int n = 0; n < s.length; n += 6) {
                     if (x + s[n] < x1 - E && x + s[n + 3] > x0 + E && y + s[n + 1] < y1 - E && y + s[n + 4] > y0 + E && z + s[n + 2] < z1 - E && z + s[n + 5] > z0 + E) {
                        return false;
                     }
                  }
               }
            }
         }
      }

      return true;
   }

   /** Der Boden unter dieser Kiste, höchstens so viele Blöcke tiefer. */
   public double floor(double x0, double y0, double z0, double x1, double y1, double z1, double most) {
      return y0 + slide(1, x0, y0, z0, x1, y1, z1, -most);
   }

   /** Anteil der Explosion, der bei dieser Kiste ankommt. Dieselben Strahlen wie im Server. */
   public float exposure(double cx, double cy, double cz, double x0, double y0, double z0, double x1, double y1, double z1) {
      double sy = 1.0 / ((y1 - y0) * 2.0 + 1.0);
      if ((y0 >= cy || sits(cx, cy, cz)) && open(cx, cy, cz, x0, y0, z0, x1, y1, z1)) {
         if (y0 >= cy) {
            return 1.0F;
         }

         // Alles unter der Oberkante verdeckt der Block, auf dem der Crystal steht. Alles darüber ist frei
         int free = 0, rows = 0;

         for (double b = 0.0; b <= 1.0; b += sy) {
            if (y0 + b * (y1 - y0) >= cy) {
               free++;
            }

            rows++;
         }

         return (float)free / rows;
      }

      return this.rays(cx, cy, cz, x0, y0, z0, x1, y1, z1);
   }

   /** Steht der Crystal genau auf einem vollen Block? */
   private boolean sits(double cx, double cy, double cz) {
      int x = Mth.floor(cx), y = Mth.floor(cy), z = Mth.floor(cz);
      return cy == y && Math.abs(cx - x - 0.5) < 0.4 && Math.abs(cz - z - 0.5) < 0.4 && kind(x, y - 1, z, index(x, y - 1, z)) == FULL;
   }

   private float rays(double cx, double cy, double cz, double x0, double y0, double z0, double x1, double y1, double z1) {
      double sx = 1.0 / ((x1 - x0) * 2.0 + 1.0);
      double sy = 1.0 / ((y1 - y0) * 2.0 + 1.0);
      double sz = 1.0 / ((z1 - z0) * 2.0 + 1.0);
      double ox = (1.0 - Math.floor(1.0 / sx) * sx) / 2.0;
      double oz = (1.0 - Math.floor(1.0 / sz) * sz) / 2.0;
      int hits = 0;
      int all = 0;

      for (double a = 0.0; a <= 1.0; a += sx) {
         for (double b = 0.0; b <= 1.0; b += sy) {
            for (double c = 0.0; c <= 1.0; c += sz) {
               if (sees(x0 + a * (x1 - x0) + ox, y0 + b * (y1 - y0), z0 + c * (z1 - z0) + oz, cx, cy, cz)) {
                  hits++;
               }

               all++;
            }
         }
      }

      return all == 0 ? 0.0F : (float)hits / all;
   }

   /** Ist zwischen dem Crystal und der Kiste überall nur Luft? Dann braucht es keine einzelnen Strahlen. */
   private boolean open(double cx, double cy, double cz, double x0, double y0, double z0, double x1, double y1, double z1) {
      int ax = Mth.floor(Math.min(cx, x0) - E), bx = Mth.floor(Math.max(cx, x1 + 0.2) + E);
      int az = Mth.floor(Math.min(cz, z0) - E), bz = Mth.floor(Math.max(cz, z1 + 0.2) + E);
      int by = Mth.floor(y1 + E);

      for (int x = ax; x <= bx; x++) {
         for (int z = az; z <= bz; z++) {
            for (int y = Mth.floor(cy + E); y <= by; y++) {
               if (kind(x, y, z, index(x, y, z)) != EMPTY) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   /** Komme ich mit dem Fadenkreuz bis dorthin? Dabei stören auch Gras und Spinnweben. */
   public boolean looks(double fx, double fy, double fz, double tx, double ty, double tz) {
      this.veiled = true;

      try {
         return sees(fx, fy, fz, tx, ty, tz);
      } finally {
         this.veiled = false;
      }
   }

   /** Wie looks, aber der geplante Block an dieser Stelle ist noch nicht da. */
   public boolean looks(double fx, double fy, double fz, double tx, double ty, double tz, BlockPos without) {
      int i = index(without.getX(), without.getY(), without.getZ());
      byte kind = kinds[i], mark = marks[i];

      for (int n = dugs - 1; n >= 0; n--) {
         if (dug[n] == i) {
            kinds[i] = dugKind[n];
            marks[i] = dugMark[n];
            break;
         }
      }

      try {
         return looks(fx, fy, fz, tx, ty, tz);
      } finally {
         kinds[i] = kind;
         marks[i] = mark;
      }
   }

   /** Die Mitte von dem, was man bei Gras und Ähnlichem anklickt. */
   public double[] tuft(int x, int y, int z) {
      double[] d = shapes[index(x, y, z)];
      return new double[]{x + (d[0] + d[3]) / 2.0, y + (d[1] + d[4]) / 2.0, z + (d[2] + d[5]) / 2.0};
   }

   private boolean veiled;

   /** Liegt zwischen diesen zwei Punkten kein fester Block? */
   public boolean sees(double fx, double fy, double fz, double tx, double ty, double tz) {
      if (fx == tx && fy == ty && fz == tz) {
         return true;
      }

      double ex = tx + E * (tx - fx), ey = ty + E * (ty - fy), ez = tz + E * (tz - fz);
      double bx = fx - E * (tx - fx), by = fy - E * (ty - fy), bz = fz - E * (tz - fz);
      int x = Mth.floor(bx), y = Mth.floor(by), z = Mth.floor(bz);
      if (blocks(x, y, z, fx, fy, fz, tx, ty, tz)) {
         return false;
      }

      double dx = ex - bx, dy = ey - by, dz = ez - bz;
      int px = dx > 0.0 ? 1 : dx < 0.0 ? -1 : 0;
      int py = dy > 0.0 ? 1 : dy < 0.0 ? -1 : 0;
      int pz = dz > 0.0 ? 1 : dz < 0.0 ? -1 : 0;
      double ux = px == 0 ? Double.MAX_VALUE : px / dx;
      double uy = py == 0 ? Double.MAX_VALUE : py / dy;
      double uz = pz == 0 ? Double.MAX_VALUE : pz / dz;
      double wx = ux * (px > 0 ? 1.0 - (bx - Math.floor(bx)) : bx - Math.floor(bx));
      double wy = uy * (py > 0 ? 1.0 - (by - Math.floor(by)) : by - Math.floor(by));
      double wz = uz * (pz > 0 ? 1.0 - (bz - Math.floor(bz)) : bz - Math.floor(bz));

      while (wx <= 1.0 || wy <= 1.0 || wz <= 1.0) {
         if (wx < wy) {
            if (wx < wz) {
               x += px;
               wx += ux;
            } else {
               z += pz;
               wz += uz;
            }
         } else if (wy < wz) {
            y += py;
            wy += uy;
         } else {
            z += pz;
            wz += uz;
         }

         if (blocks(x, y, z, fx, fy, fz, tx, ty, tz)) {
            return false;
         }
      }

      return true;
   }

   private boolean blocks(int x, int y, int z, double fx, double fy, double fz, double tx, double ty, double tz) {
      int i = index(x, y, z);
      byte k = kind(x, y, z, i);
      if (k == EMPTY && (!this.veiled || (marks[i] & VEIL) == 0 || (mark(x, y, z) & VEIL) == 0)) {
         return false;
      }

      if (k == FULL) {
         return cuts(x, y, z, x + 1.0, y + 1.0, z + 1.0, fx, fy, fz, tx, ty, tz);
      }

      double[] s = shapes[i];

      for (int n = 0; n < s.length; n += 6) {
         if (cuts(x + s[n], y + s[n + 1], z + s[n + 2], x + s[n + 3], y + s[n + 4], z + s[n + 5], fx, fy, fz, tx, ty, tz)) {
            return true;
         }
      }

      return false;
   }

   private static boolean cuts(
      double x0, double y0, double z0, double x1, double y1, double z1, double fx, double fy, double fz, double tx, double ty, double tz
   ) {
      double dx = tx - fx, dy = ty - fy, dz = tz - fz;
      double ix = fx + dx * 0.001, iy = fy + dy * 0.001, iz = fz + dz * 0.001;
      if (ix >= x0 && ix < x1 && iy >= y0 && iy < y1 && iz >= z0 && iz < z1) {
         return true;
      }

      return dx > E && face(dx, dy, dz, x0, y0, y1, z0, z1, fx, fy, fz)
         || dx < -E && face(dx, dy, dz, x1, y0, y1, z0, z1, fx, fy, fz)
         || dy > E && face(dy, dz, dx, y0, z0, z1, x0, x1, fy, fz, fx)
         || dy < -E && face(dy, dz, dx, y1, z0, z1, x0, x1, fy, fz, fx)
         || dz > E && face(dz, dx, dy, z0, x0, x1, y0, y1, fz, fx, fy)
         || dz < -E && face(dz, dx, dy, z1, x0, x1, y0, y1, fz, fx, fy);
   }

   private static boolean face(double d, double e, double f, double at, double lo1, double hi1, double lo2, double hi2, double a, double b, double c) {
      double t = (at - a) / d;
      if (!(0.0 < t && t < 1.0)) {
         return false;
      }

      double p = b + t * e;
      double q = c + t * f;
      return lo1 - E < p && p < hi1 + E && lo2 - E < q && q < hi2 + E;
   }

   public float exposure(Vec3 center, AABB b) {
      return exposure(center.x, center.y, center.z, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
   }
}
