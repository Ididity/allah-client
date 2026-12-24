package allahclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Rechnet die nächsten Crystals im Voraus durch: wohin der Obsidian kommt, wann gesprengt wird, wohin es ihn und mich dann schleudert
 * und ob danach noch einer geht. Gesucht wird die Reihenfolge, mit der am sichersten die meisten Totems platzen.
 * Alle Zeiten sind Ticks ab jetzt: 0 heißt noch in diesem Tick.
 */
public final class Planner {
   private static final Minecraft mc = Minecraft.getInstance();
   /** So viele Ticks weit wird höchstens geschaut. */
   private static final int N = 46;
   private static final int DEEP = 8;
   private static final int MOST = 1500;
   /** So viele Millisekunden darf die gründliche Suche dauern. */
   private static final int LONG = Integer.getInteger("allahclient.tief", 14);
   /** So lange nach der Landung lohnt sich ein Crystal noch. */
   public static final int GROUND = Integer.getInteger("allahclient.ground", 16);
   /** Beim Laufen ziele ich dahin, wo er in so vielen Ticks ist. */
   private static final int LEAD = 8;
   private static final boolean BOUND = !Boolean.getBoolean("allahclient.nobound");
   /** So viel weiter als der Abstand zum Stehenbleiben muss es noch sein, damit sich ein Sprung lohnt. */
   private static final double FAR = 2.5;
   /** Renne ich mit Sprüngen hinterher? Das ist ein Viertel schneller, aber in der Luft schleudert mich eine Explosion auch viel weiter weg. */
   public boolean bound;
   private double far;
   private int ground = GROUND;
   /** Reserve beim Schaden, die auf diesem Server nötig ist. */
   private double reserve;

   /** Weg nach so vielen Ticks bei Tempo 1: zur Seite, nach oben, und was die Schwerkraft davon abzieht. */
   private static final double[] SIDE = new double[N + 4];
   private static final double[] RISE = new double[N + 4];
   private static final double[] DROP = new double[N + 4];

   static {
      double s = 1.0, r = 1.0, g = 0.0;

      for (int i = 1; i < N + 4; i++) {
         SIDE[i] = SIDE[i - 1] + s;
         RISE[i] = RISE[i - 1] + r;
         DROP[i] = DROP[i - 1] + g;
         s *= 0.91F;
         r *= 0.98F;
         g = (g + 0.08) * 0.98F;
      }
   }

   /** Eine Stelle für Obsidian mit Crystal darauf. */
   public static final class Spot {
      public int x, y, z;
      public double cx, cy, cz;
      /** Dort liegt schon Obsidian. */
      public boolean lies;
      /** An welchen Nachbarn man klicken kann: 1 unten, 2 -x, 4 +x, 8 -z, 16 +z. */
      public int sides;
      /** Hier steht schon ein Crystal: seine Nummer, sonst -1. */
      int live = -1;

      public BlockPos pos() {
         return new BlockPos(this.x, this.y, this.z);
      }

      boolean is(BlockPos p) {
         return p != null && p.getX() == this.x && p.getY() == this.y && p.getZ() == this.z;
      }

      @Override
      public String toString() {
         return this.x + " " + this.y + " " + this.z;
      }
   }

   /** Ein Schritt im Plan: ein Crystal oder ein Schlag. */
   public static final class Shot {
      public boolean hit;
      /** Schwächt ihn nur, lässt noch kein Totem platzen. */
      public boolean soft;
      public Spot spot;
      /** Wann Obsidian gesetzt wird (-1: liegt schon), wann der Crystal, wann es knallt. */
      public int obs, cry, at;
      public float dmg, need, raw;
      public double sure;
      int rank;
      /** Wo er und ich dann laut Rechnung sind. */
      public double ex, ey, ez, mx, my, mz;
      /** Wohin ich gleich danach laufe. */
      public double gx, gy, gz;
      public boolean go;

      private void set(Shot o) {
         this.hit = o.hit;
         this.soft = o.soft;
         this.spot = o.spot;
         this.obs = o.obs;
         this.cry = o.cry;
         this.at = o.at;
         this.dmg = o.dmg;
         this.need = o.need;
         this.raw = o.raw;
         this.sure = o.sure;
         this.rank = o.rank;
         this.ex = o.ex;
         this.ey = o.ey;
         this.ez = o.ez;
         this.mx = o.mx;
         this.my = o.my;
         this.mz = o.mz;
         this.gx = o.gx;
         this.gy = o.gy;
         this.gz = o.gz;
         this.go = o.go;
      }

      private void at(Flight e, Flight m) {
         this.ex = e.x;
         this.ey = e.y;
         this.ez = e.z;
         this.mx = m.x;
         this.my = m.y;
         this.mz = m.z;
      }

      public String where() {
         return String.format(java.util.Locale.ROOT, " <%.2f %.2f %.2f|%.2f %.2f %.2f>", this.ex, this.ey, this.ez, this.mx, this.my, this.mz);
      }

      @Override
      public String toString() {
         return this.hit
            ? String.format(java.util.Locale.ROOT, "Schlag@%d", this.at)
            : String.format(java.util.Locale.ROOT, "[%s o%d c%d @%d %.1f/%.1f %.0f%%]", this.spot, this.obs, this.cry, this.at, this.dmg, this.need, this.sure * 100.0);
      }
   }

   /** Was nach Rüstung und Schutz übrig bleibt: einmal abgelesen, danach nur noch gerechnet. */
   private static final class Skin {
      float armor, soft, magic, resist = 1.0F;
      int hard;

      void read(LivingEntity e) {
         this.armor = Dmg.armor(e);
         this.soft = 2.0F + Dmg.toughness(e) / 4.0F;
         MobEffectInstance r = e.getEffect(MobEffects.RESISTANCE);
         this.resist = r == null ? 1.0F : Math.max(0.0F, 1.0F - 0.2F * (r.getAmplifier() + 1));
         int p = 0;

         for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack i = e.getItemBySlot(s);
            p += Inv.enchant(i, Enchantments.PROTECTION) + 2 * Inv.enchant(i, Enchantments.BLAST_PROTECTION);
         }

         this.magic = 1.0F - Math.max(0, Math.min(20, p)) / 25.0F;
         Difficulty d = mc.level.getDifficulty();
         this.hard = !(e instanceof Player) ? 2 : d == Difficulty.PEACEFUL ? 0 : d == Difficulty.EASY ? 1 : d == Difficulty.HARD ? 3 : 2;
      }

      float reduce(float raw) {
         if (raw <= 0.0F) {
            return 0.0F;
         }

         float g = Math.max(this.armor * 0.2F, Math.min(20.0F, this.armor - raw / this.soft));
         return raw * (1.0F - g / 25.0F) * this.resist * this.magic;
      }

      float raw(double far, double seen) {
         if (far > 12.0 || this.hard == 0) {
            return 0.0F;
         }

         double i = (1.0 - far / 12.0) * seen;
         float d = (float)((i * i + i) / 2.0 * 84.0 + 1.0);
         return this.hard == 3 ? d * 1.5F : this.hard == 1 ? Math.min(d / 2.0F + 1.0F, d) : d;
      }

      /** So viel roher Schaden ist nötig, damit das übrig bleibt. */
      float needed(float left) {
         float a = 0.0F, b = 400.0F;

         for (int i = 0; i < 18; i++) {
            float m = (a + b) / 2.0F;
            if (this.reduce(m) < left) {
               a = m;
            } else {
               b = m;
            }
         }

         return b;
      }

      /** So nah muss der Crystal dafür sein, wenn nichts dazwischen ist. Unter 0: geht gar nicht. */
      double range(float raw) {
         double d = this.hard == 3 ? raw / 1.5 : this.hard == 1 ? Math.max(raw, (raw - 1.0) * 2.0) : raw;
         if (this.hard == 0) {
            return -1.0;
         }

         double i = (Math.sqrt(1.0 + 4.0 * Math.max(0.0, d - 1.0) / 42.0) - 1.0) / 2.0;
         return 12.0 * (1.0 - i);
      }
   }

   // ---- Eingaben

   public LivingEntity enemy;
   /** So viele Totems sollen noch platzen. */
   public int goal = 3;
   /** Was er gerade noch aushält. */
   public float health;
   /** So viele Ticks ist er noch geschützt, mit einem Tick Reserve, und der Treffer, der ihn schützt. */
   public int prot;
   public float last;
   /** Ab wann ich Obsidian setzen, Crystals setzen und schlagen kann. */
   public int obsIn, cryIn, hitIn;
   /** Schaden vom Schlag in der Luft vor der Rüstung, 0 = ohne. Dazu wie viele Ticks die Waffe zum Aufladen braucht und wie lange mein letzter Schlag her ist. */
   public float strike;
   public double charge = 5.0;
   public int rested;
   /** Alle Crystals, die schon stehen oder gleich auftauchen: wo, und ab wann ich sie sehe. Sie sperren Plätze und Klicks, lassen sich aber auch direkt sprengen. */
   private final double[] liveX = new double[16], liveY = new double[16], liveZ = new double[16];
   private final int[] liveFrom = new int[16];
   private int lives;
   /** Es ist noch kein Crystal geknallt. */
   public boolean first;
   public boolean walk = true;
   public boolean land = true;
   /** Mein eigenes Leben, wie viele Totems mich noch retten, und wie lange ich selbst geschützt bin. Leben unter 0: egal. */
   public float mine0 = -1.0F;
   public int saves;
   public int myProt;
   public float myLast;
   /** Extra-Wartezeiten aus den Einstellungen: nach dem Obsidian, nach dem Crystal, nach dem Sprengen. Erst der erste Crystal, dann die anderen. */
   public final int[] gapObs = new int[2], gapCry = new int[2], gapBlow = new int[]{1, 1};
   /** Dahin darf gerade nichts, weil es eben nicht ging. */
   private final java.util.Map<Long, Long> avoid = new java.util.HashMap<>();
   /** So viele erste Crystals werden ganz bis zum Ende durchgerechnet. */
   public int width = Integer.getInteger("allahclient.plan", 5), then = Integer.getInteger("allahclient.plan2", 4), last3 = Integer.getInteger("allahclient.plan3", 3);
   /** Reichweiten. */
   public double block = 4.5, reach = 3.0;

   // ---- Ergebnis

   public final Shot[] plan = new Shot[DEEP];
   public int shots;
   public double value;
   /** Wohin ich laufen soll und wie nah heran. */
   public double goalX, goalY, goalZ, stop = Double.parseDouble(System.getProperty("allahclient.stop", "2.0"));
   public int tried;

   // ---- Innenleben

   private final Skin his = new Skin();
   private final Skin me = new Skin();
   private double hisFree, myFree, pace;
   private boolean human;
   private int lag;

   private final Flight[][] foe = new Flight[DEEP][N + 1];
   private final Flight[][] own = new Flight[DEEP][N + 1];
   /** Ab wann die Bahn dieser Stufe gilt, bis wohin sie gerechnet ist und wann er landet. */
   private final int[] foeFrom = new int[DEEP], ownFrom = new int[DEEP], foeUp = new int[DEEP], ownUp = new int[DEEP], end = new int[DEEP], down = new int[DEEP];
   private final int[] protAt = new int[DEEP], popAt = new int[DEEP], obs0 = new int[DEEP], cry0 = new int[DEEP], pre = new int[DEEP], start = new int[DEEP];
   private final float[] lastRaw = new float[DEEP], life = new float[DEEP];
   private final double[] lookX = new double[DEEP], lookY = new double[DEEP], lookZ = new double[DEEP];
   private final boolean[] struck = new boolean[DEEP];
   /** Wann die ersten Crystals alle weg sind, weil einer davon geknallt hat, und der Crystal der Stufe davor: wo und von wann bis wann. */
   private final int[] gone = new int[DEEP], wasFrom = new int[DEEP];
   private final double[] wasX = new double[DEEP], wasY = new double[DEEP], wasZ = new double[DEEP];
   /** Es darf auch ein Crystal dabei sein, der ihn nur schwächt. */
   private boolean soft;
   private final float[] myLife = new float[DEEP], myHurt = new float[DEEP];
   private final int[] mySaves = new int[DEEP], mySafe = new int[DEEP];
   /** Der Plan vom letzten Mal, in festen Ticks. Er bleibt, solange kein anderer deutlich besser ist. */
   private final long[] oldPos = new long[DEEP], oldAt = new long[DEEP];
   private final boolean[] oldHit = new boolean[DEEP];
   private int olds, oldFrom;
   private final int[] trail = new int[DEEP];
   /** Bis dahin darf die Suche dauern, 0: egal. */
   private long until;
   private static final double KEEP = 0.06;
   private final Spot[][] spots = new Spot[DEEP][];
   private final int[] spotN = new int[DEEP];
   private final int[][] obsAt = new int[DEEP][400], cryAt = new int[DEEP][400], ready = new int[DEEP][400];
   private final int[][] laid = new int[DEEP][3];
   /** So viel Obsidian ist dann noch da. */
   private final int[] stock = new int[DEEP];
   public int blocks = 64;
   private final byte[][] used = new byte[DEEP][400];
   private final int[] near = new int[400];
   /** Welche ersten Plätze zuletzt wann ganz durchgerechnet wurden. Jeden Tick kommen andere dran. */
   private final java.util.Map<Long, Long> tries = new java.util.HashMap<>();
   private int missed;
   /** Nur für Tests: woran die Stellen für den ersten Crystal gescheitert sind. */
   private final int[] miss = new int[11];
   private int cause;
   private static final boolean TRACE = Boolean.getBoolean("allahclient.ttaptrace");
   private final String[] broke = new String[DEEP];
   private static final String[] MISS = {"Stellen", "zu weit für mich", "noch nicht fertig", "zu wenig Schaden", "kein Blick zum Sprengen", "kein Klick", "mein Leben", "Obsidian zu weit", "Obsidian steht wer", "Crystal zu weit", "Crystal steht wer"};
   private final int[][] pick = new int[DEEP][MOST];
   private final float[][] rough = new float[DEEP][MOST];
   private final Shot[][] line = new Shot[DEEP][DEEP];
   private final int[] lines = new int[DEEP];
   private final Shot[] spare = new Shot[DEEP];
   private final Flight ghost = new Flight();
   private final java.util.Map<Long, int[]> craters = new java.util.HashMap<>();
   private final java.util.Map<Long, Spot[]> after = new java.util.HashMap<>();
   private final java.util.List<double[]> kicks = new java.util.ArrayList<>();
   private final java.util.List<double[]> holes = new java.util.ArrayList<>();
   private long time;
   /** Wohin ich beim Laufen schaue, im Bogenmaß von +x nach +z. */
   private double face;

   private final Flight dreamHis = new Flight();
   private final Flight dreamOwn = new Flight();
   private boolean dream;

   /** Was wäre, wenn ich ihn von dieser Stelle aus schlage? him: wie er dann ist. Alles andere muss wie für think() gesetzt sein. */
   public double imagine(Flight him, Vec3 from, double extra) {
      double dx = from.x - him.x, dz = from.z - him.z, l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
      this.dreamHis.from(him).hit(dx, dz, extra, (float)Math.toDegrees(Math.atan2(dx, -dz)), Spots.kbRes(this.enemy), true);
      Flight m = this.dreamOwn.from(this.self()).at(from.x, from.y, from.z);
      m.vx = -dx / l * 0.09;
      m.vz = -dz / l * 0.09;
      m.vy = Flight.REST;
      m.ground = true;
      m.run = false;
      this.reset();
      this.bound = false;
      this.dream = true;

      try {
         return this.think() ? this.value : 0.0;
      } finally {
         this.dream = false;
      }
   }

   public Planner() {
      for (int i = 0; i < DEEP; i++) {
         this.plan[i] = new Shot();
         this.spare[i] = new Shot();

         for (int k = 0; k <= N; k++) {
            this.foe[i][k] = new Flight();
            this.own[i][k] = new Flight();
         }

         for (int k = 0; k < DEEP; k++) {
            this.line[i][k] = new Shot();
         }
      }
   }

   public void reset() {
      this.bound = false;
      this.kicks.clear();
      this.holes.clear();
      this.shots = 0;
      this.value = 0.0;
      this.avoid.clear();
      this.tries.clear();
      this.olds = 0;
      this.oldFrom = 0;
   }

   /** So viele Crystals stehen gerade oder tauchen gleich auf. */
   public int alive() {
      return this.lives;
   }

   public void clearCrystals() {
      this.lives = 0;
   }

   /** Ein Crystal, der steht oder in so vielen Ticks bei mir auftaucht. */
   public void crystal(double x, double y, double z, int from) {
      for (int i = 0; i < this.lives; i++) {
         if (Math.abs(this.liveX[i] - x) + Math.abs(this.liveY[i] - y) + Math.abs(this.liveZ[i] - z) < 0.1) {
            this.liveFrom[i] = Math.min(this.liveFrom[i], from);
            return;
         }
      }

      if (this.lives < this.liveX.length) {
         this.liveX[this.lives] = x;
         this.liveY[this.lives] = y;
         this.liveZ[this.lives] = z;
         this.liveFrom[this.lives++] = from;
      }
   }

   /** Hier ging es gerade nicht: für so viele Ticks woanders suchen. */
   public void avoid(BlockPos p, int ticks) {
      this.avoid.put(p.asLong(), Inv.now() + ticks);
   }

   /** Der erste Schritt vom Plan ist erledigt, weiter geht es mit dem zweiten. */
   public void next() {
      this.oldFrom++;
   }

   /** Ich habe gerade hier einen Crystal gesprengt: der Schub auf mich und der Krater kommen erst noch an. */
   public void blown(Vec3 c) {
      long now = Inv.now();
      Flight m = this.self();
      float seen = m.seen(c.x, c.y, c.z);
      double free = 1.0 - Compat.clamp(mc.player.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
      double[] k = kick(m, c.x, c.y, c.z, seen, free);
      this.kicks.add(new double[]{now + Spots.lag(), k[0], k[1], k[2]});
      this.holes.add(new double[]{now + Spots.lag(), c.x, c.y, c.z});
      if (Spots.lag() <= 1) {
         // Ohne Ping schiebt es mich schon im nächsten Tick
         this.own[0][1].x += k[0];
         this.own[0][1].y += k[1];
         this.own[0][1].z += k[2];
      }

   }

   private static double[] kick(Flight f, double cx, double cy, double cz, double seen, double free) {
      double dx = f.x - cx, dy = f.y - cy, dz = f.z - cz;
      double far = Math.sqrt(dx * dx + dy * dy + dz * dz) / 12.0;
      double ey = dy + f.eye;
      double l = Math.sqrt(dx * dx + ey * ey + dz * dz);
      double k = far > 1.0 || l < 1.0E-5 ? 0.0 : (1.0 - far) * seen * free / l;
      return new double[]{dx * k, ey * k, dz * k};
   }

   private Flight self() {
      Flight m = new Flight();
      m.run = mc.player.isSprinting();
      Vec3 p = mc.player.position(), v = mc.player.getDeltaMovement();
      m.at(p.x, p.y, p.z);
      m.vx = v.x;
      m.vy = v.y;
      m.vz = v.z;
      m.ground = mc.player.onGround();
      m.half = mc.player.getBbWidth() / 2.0;
      m.tall = mc.player.getBbHeight();
      m.eye = mc.player.getEyeHeight();
      m.up = mc.player.getAttributeValue(Attributes.STEP_HEIGHT);
      m.gravity = mc.player.getAttributeValue(Attributes.GRAVITY);
      m.jump = mc.player.getAttributeValue(Attributes.JUMP_STRENGTH);
      return m;
   }

   /** Soll ich auf dem Weg zu einer Stelle, die noch so weit weg ist, springen? */
   public boolean bounds(double left, double stop) {
      return this.bound && left > stop + FAR;
   }

   /** Rechnet auch, ob es mit Sprüngen hinterher besser geht, und nimmt das Bessere. */
   public boolean weigh() {
      boolean ok = this.think(false);
      if (BOUND && this.walk && this.far >= this.stop + FAR && this.own[0][0].ground && mc.player.isSprinting() && this.value <= this.goal - 0.15) {
         double v = this.value;
         this.bound = !this.bound;
         ok = this.think(false);
         if (this.value < v + (this.bound ? 0.12 : 0.0)) {
            this.bound = !this.bound;
            ok = this.think(false);
         }
      }

      return this.value < this.goal - 0.6 ? this.think(true) : ok;
   }

   /** So weit bewege ich mich laut Rechnung bis zum nächsten Tick. */
   public Vec3 stride() {
      Flight a = this.own[0][0], b = this.own[0][1];
      return new Vec3(b.x - a.x, b.y - a.y, b.z - a.z);
   }

   /** Wo meine Augen laut Rechnung in so vielen Ticks sind. */
   public Vec3 eyes(int k) {
      Flight m = this.own[0][Math.max(0, Math.min(N, k))];
      return new Vec3(m.x, m.y + m.eye, m.z);
   }

   private Flight foe(int l, int t) {
      while (t < this.foeFrom[l]) l--;

      return this.foe[l][Math.min(t, this.foeUp[l])];
   }

   private Flight own(int l, int t) {
      while (t < this.ownFrom[l]) l--;

      return this.own[l][Math.min(t, this.ownUp[l])];
   }

   // ---- Suche

   public boolean think() {
      return this.think(!this.dream);
   }

   /** more: Fehlt noch ein Totem im Plan, gleich noch einmal viel gründlicher suchen, aber nur ein paar Millisekunden lang. */
   private boolean think(boolean more) {
      this.tried = 0;
      this.missed = 0;
      java.util.Arrays.fill(this.miss, 0);
      java.util.Arrays.fill(this.broke, null);
      this.shots = 0;
      this.value = 0.0;
      this.craters.clear();
      this.after.clear();
      this.lag = Spots.lag();
      this.reserve = Learn.reserve();
      this.ground = this.land ? GROUND : 24;
      this.his.read(this.enemy);
      this.me.read(mc.player);
      this.human = Spots.human(this.enemy);
      this.hisFree = 1.0 - Compat.clamp(this.enemy.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
      this.myFree = 1.0 - Compat.clamp(mc.player.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
      this.pace = mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / (mc.player.isSprinting() ? 1.3 : 1.0);
      long now = Inv.now();
      this.kicks.removeIf(k -> k[0] <= now);
      this.holes.removeIf(k -> k[0] <= now);
      this.avoid.values().removeIf(t -> t <= now);

      for (double[] h : this.holes) {
         Grid.dig(Grid.crater(h[1], h[2], h[3]));
      }

      this.base(now);
      this.protAt[0] = this.prot;
      this.lastRaw[0] = this.last;
      this.life[0] = this.health;
      this.popAt[0] = -1000;
      this.obs0[0] = this.obsIn;
      this.cry0[0] = this.cryIn;
      this.start[0] = 0;
      this.pre[0] = -1;
      this.struck[0] = false;
      this.gone[0] = 999;
      this.wasFrom[0] = 999;
      this.myLife[0] = this.mine0;
      this.mySaves[0] = this.saves;
      this.mySafe[0] = this.myProt;
      this.myHurt[0] = this.myLast;
      this.trail[0] = this.oldFrom < this.olds ? this.oldFrom : -1;
      this.time = now;
      this.laid[0][0] = this.laid[0][1] = this.laid[0][2] = -1;
      this.stock[0] = this.blocks;
      this.scan(0);
      // Am Anfang gründlicher, danach reicht es, den Plan nachzurechnen und ein paar andere Plätze zu prüfen
      double v = this.search(0, Math.min(this.goal, 3), this.olds == 0 ? this.width * 2 : this.width);
      if (v < 0.9 && this.first && this.goal > 1) {
         // Einer allein reicht nicht: vorher einen, der ihn nur schwächt
         for (int i = 0; i < this.lines[0]; i++) {
            this.spare[i].set(this.line[0][i]);
         }

         int n = this.lines[0];
         this.soft = true;
         this.trail[0] = this.oldFrom < this.olds ? this.oldFrom : -1;
         double w = this.search(0, Math.min(this.goal, 3), this.width);
         this.soft = false;
         if (w > v) {
            v = w;
         } else {
            for (int i = 0; i < n; i++) {
               this.line[0][i].set(this.spare[i]);
            }

            this.lines[0] = n;
         }
      }

      if (MESS && !this.dream && v < Math.min(this.goal, 3) - 0.6) {
         this.mess(v);
      } else if (more && LONG > 0 && v < Math.min(this.goal, 3) - 0.6) {
         v = this.deeper(v, LONG);
      }

      Grid.fill(0);
      Grid.clear();
      this.value = v;
      this.shots = v > 0.0 ? this.lines[0] : 0;

      this.olds = this.shots;
      this.oldFrom = 0;

      for (int i = 0; i < this.shots; i++) {
         Shot q = this.plan[i];
         q.set(this.line[0][i]);
         this.oldHit[i] = q.hit;
         this.oldAt[i] = now + q.at;
         this.oldPos[i] = q.hit ? 0L : q.spot.pos().asLong();
      }

      return this.shots > 0;
   }

   private static final boolean MESS = Boolean.getBoolean("allahclient.mess");
   private String deep = "";

   /** Nur zum Messen: Was fände die gründliche Suche, und an wievielter Stelle? */
   private void mess(double v) {
      Shot[] keep = new Shot[DEEP];
      int n = this.lines[0];

      for (int i = 0; i < n; i++) {
         keep[i] = new Shot();
         keep[i].set(this.line[0][i]);
      }

      java.util.HashMap<Long, Long> old = new java.util.HashMap<>(this.tries);
      double w = this.deeper(v, 100000);
      StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "Tief %.2f statt %.2f:", w, v));

      for (int i = 0; w > v && i < this.lines[0]; i++) {
         Shot q = this.line[0][i];
         b.append(" #").append(q.rank).append(' ').append(q).append(q.where());
      }

      this.deep = b.toString();
      this.tries.clear();
      this.tries.putAll(old);

      for (int i = 0; i < n; i++) {
         this.line[0][i].set(keep[i]);
      }

      this.lines[0] = n;
   }

   public String deep() {
      String d = this.deep;
      this.deep = "";
      return d;
   }

   private double deeper(double v, int most) {
      int n = this.lines[0], a = this.then, b = this.last3;

      for (int i = 0; i < n; i++) {
         this.spare[i].set(this.line[0][i]);
      }

      this.until = System.nanoTime() + most * 1000000L;
      this.then = 14;
      this.last3 = 9;
      this.trail[0] = this.oldFrom < this.olds ? this.oldFrom : -1;
      double w = this.search(0, Math.min(this.goal, 3), 30);
      this.until = 0L;
      this.then = a;
      this.last3 = b;
      if (w > v) {
         return w;
      }

      for (int i = 0; i < n; i++) {
         this.line[0][i].set(this.spare[i]);
      }

      this.lines[0] = n;
      return v;
   }

   /** Seine und meine Bahn, wenn nichts weiter passiert. */
   private void base(long now) {
      boolean air = !(this.dream ? this.dreamHis : Spots.ahead(this.enemy, 0)).ground;
      int d = N + 1;

      for (int k = 0; k <= N; k++) {
         Flight f = this.foe[0][k].from(!this.dream ? Spots.ahead(this.enemy, k) : k == 0 ? this.dreamHis : this.foe[0][k - 1]);
         if (this.dream && k > 0) {
            f.step();
         }

         if (!f.ground) {
            air = true;
         } else if (air && d > N) {
            d = k;
         }
      }

      this.foeFrom[0] = 0;
      this.foeUp[0] = N;
      this.down[0] = d;
      this.end[0] = d > N ? N : Math.min(N, d + this.ground);
      Flight to = this.foe[0][Math.min(N, Math.min(d, LEAD))];
      this.goalX = to.x;
      this.goalY = to.y;
      this.goalZ = to.z;
      this.own[0][0].from(this.dream ? this.dreamOwn : this.self());
      this.far = Math.hypot(to.x - this.own[0][0].x, to.z - this.own[0][0].z);
      this.face = this.dream ? Math.atan2(this.foe[0][0].z - this.own[0][0].z, this.foe[0][0].x - this.own[0][0].x) : Math.toRadians(mc.player.getYRot() + 90.0F);
      if (this.oldFrom < this.olds && !this.oldHit[this.oldFrom]) {
         long q = this.oldPos[this.oldFrom];
         this.face = Math.atan2(BlockPos.getZ(q) + 0.5 - this.own[0][0].z, BlockPos.getX(q) + 0.5 - this.own[0][0].x);
      }


      for (int k = 0; k < N; k++) {
         Flight m = this.own[0][k + 1].from(this.own[0][k]);

         for (double[] q : this.kicks) {
            if (q[0] - now - 1 == k) {
               m.vx += q[1];
               m.vy += q[2];
               m.vz += q[3];
            }
         }

         Flight g = this.foe[0][Math.min(N, Math.min(d, k + LEAD))];
         this.steer(m, g, this.stop);
         m.step();
      }

      this.ownFrom[0] = 0;
      this.ownUp[0] = N;
   }

   /**
    * Geht es dort so weit runter, dass ich nicht mehr zu ihm hochkomme, oder in ein enges Loch? Vom Boden aus laufe ich da nicht hinein.
    * his: so hoch ist er. Ist er selbst da unten, darf ich hinterher, höchstens drei Blöcke.
    */
   public static boolean cliff(double x, double y, double z, double his) {
      int bx = Mth.floor(x), by = Mth.floor(y + 0.01), bz = Mth.floor(z), most = Math.max(1, Math.min(3, (int)Math.ceil(y - his - 0.2)));

      for (int k = 0; k <= most + 1; k++) {
         if (Grid.solid(bx, by - k, bz)) {
            return k > 2 && shut(bx + 1, by - k, bz) && shut(bx - 1, by - k, bz) && shut(bx, by - k, bz + 1) && shut(bx, by - k, bz - 1);
         }
      }

      return true;
   }

   /** Steht hier über dieser Bodenhöhe eine Wand, auf die ich nicht springen kann? */
   private static boolean shut(int x, int y, int z) {
      return Grid.solid(x, y + 2, z) || Grid.solid(x, y + 1, z) && Grid.solid(x, y + 3, z);
   }

   /** Laufen wie nachher auch in echt: auf die Stelle zu, bis ich nah genug bin. */
   private void steer(Flight m, Flight g, double stop) {
      double dx = g.x - m.x, dz = g.z - m.z, l = Math.sqrt(dx * dx + dz * dz);
      if (!this.walk || l <= stop || m.ground && cliff(m.x + dx / l * 0.6, m.y, m.z + dz / l * 0.6, g.y)) {
         m.ix = m.iz = 0.0;
         m.run = false;
         return;
      }

      // Mit den Tasten geht es nur in acht Richtungen. Sie wechseln so, dass es im Schnitt genau stimmt, nur etwas langsamer
      double turn = Math.IEEEremainder(Math.atan2(dz, dx) - this.face, Math.PI * 2.0), step = Math.PI / 4.0;
      double part = Math.abs(turn / step - Math.floor(turn / step));
      m.run = Math.abs(turn) < step * 1.1 && (l > stop + 1.0 || m.run);
      double v = this.pace * (m.run ? 1.3 : 1.0) * 0.98 * (1.0 - 0.3 * part * (1.0 - part));
      m.ix = dx / l * v;
      m.iz = dz / l * v;
      if (m.ground && m.rest == 0 && (m.stuck || this.bound && m.run && l > stop + FAR && Math.abs(turn) < 0.6)) {
         if (m.run) {
            m.jx = Math.cos(this.face) * 0.2;
            m.jz = Math.sin(this.face) * 0.2;
         } else {
            m.jx = m.jz = 0.0;
         }

         m.leap();
      }
   }

   /** Wo er bei mir auf dem Bildschirm steht. Das Bild hinkt dem Server etwas hinterher, und Klicks gehen nur an dem vorbei, was ich sehe. */
   private Flight view(int l, int k) {
      int d = this.lag + 1;
      if (k >= d) {
         return this.foe(l, k - d);
      }

      Flight b = this.foe(0, 0);
      double t = k / (double)d;
      this.ghost.half = b.half;
      this.ghost.tall = b.tall;
      this.ghost.at(this.enemy.getX() + (b.x - this.enemy.getX()) * t, this.enemy.getY() + (b.y - this.enemy.getY()) * t, this.enemy.getZ() + (b.z - this.enemy.getZ()) * t);
      return this.ghost;
   }

   private boolean free(Flight f, double x0, double y0, double z0, double x1, double y1, double z1) {
      return f.x + f.half <= x0 || f.x - f.half >= x1 || f.y + f.tall <= y0 || f.y >= y1 || f.z + f.half <= z0 || f.z - f.half >= z1;
   }

   /** So viel Luft ist zwischen ihm und dem Platz, den ein Crystal auf diesem Block braucht. Unter 0 steht er drin. */
   private static double gap(Flight f, double x, double y, double z) {
      double a = Math.max(x - f.x - f.half, f.x - f.half - x - 1.0), b = Math.max(z - f.z - f.half, f.z - f.half - z - 1.0), c = Math.max(y + 1.0 - f.y - f.tall, f.y - y - 3.0);
      return Math.max(c, Math.max(a, b));
   }

   /** Dasselbe für jetzt, wenn mein Klick beim Server ankommt. */
   public double gap(BlockPos p) {
      return gap(this.foe(0, 0), p.getX(), p.getY(), p.getZ());
   }

   /** Alle Stellen in der Nähe, an denen ein Crystal stehen könnte. */
   private void scan(int l) {
      Flight m = this.own[0][0], e = this.foe(l, Math.min(this.end[l], this.down[l]));
      int cx = Mth.floor((m.x * 2.0 + e.x) / 3.0), cz = Mth.floor((m.z * 2.0 + e.z) / 3.0);
      int lo = Mth.floor(Math.min(m.y, m.y)) - 5, hi = Mth.floor(m.y) + 4;
      Spot[] list = new Spot[400];
      int n = 0;

      for (int r = 0; r <= 8; r++) {
         for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
               if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != r) {
                  continue;
               }

               for (int y = lo; y <= hi && n < list.length; y++) {
                  if ((Grid.mark(x, y + 1, z) & Grid.AIR) == 0) {
                     continue;
                  }

                  int f = Grid.mark(x, y, z);
                  boolean lies = (f & Grid.BASE) != 0;
                  int sides = 0;
                  if (!lies) {
                     if ((f & Grid.SOFT) == 0) {
                        continue;
                     }

                     sides = ((Grid.mark(x, y - 1, z) & Grid.CLICK) != 0 ? 1 : 0) | ((Grid.mark(x - 1, y, z) & Grid.CLICK) != 0 ? 2 : 0) | ((Grid.mark(x + 1, y, z) & Grid.CLICK) != 0 ? 4 : 0)
                        | ((Grid.mark(x, y, z - 1) & Grid.CLICK) != 0 ? 8 : 0) | ((Grid.mark(x, y, z + 1) & Grid.CLICK) != 0 ? 16 : 0);
                     if (sides == 0) {
                        continue;
                     }
                  }

                  Spot s = new Spot();
                  s.x = x;
                  s.y = y;
                  s.z = z;
                  s.cx = x + 0.5;
                  s.cy = y + 1.0;
                  s.cz = z + 0.5;
                  s.lies = lies;
                  s.sides = sides;

                  for (int j = 0; l == 0 && lies && j < this.lives; j++) {
                     if (Math.abs(this.liveX[j] - s.cx) + Math.abs(this.liveY[j] - s.cy) + Math.abs(this.liveZ[j] - s.cz) < 0.1) {
                        s.live = j;
                     }
                  }

                  if (this.avoid.isEmpty() || !this.avoid.containsKey(BlockPos.asLong(x, y, z))) {
                     list[n++] = s;
                  }
               }
            }
         }
      }

      this.spots[l] = list;
      this.spotN[l] = n;
   }

   /** Kann ich von hier auf eine der Flächen klicken, an die der Obsidian kommt? */
   private boolean near(Flight m, Spot s, double most) {
      double ey = m.y + m.eye;
      double dx = Math.max(0.0, Math.abs(m.x - s.cx) - 0.3), dz = Math.max(0.0, Math.abs(m.z - s.cz) - 0.3);
      if ((s.sides & 1) != 0 && ey > s.y + 0.05 && dx * dx + dz * dz + (ey - s.y) * (ey - s.y) <= most * most) {
         return true;
      }

      double dy = ey < s.y + 0.2 ? s.y + 0.2 - ey : ey > s.y + 0.8 ? ey - s.y - 0.8 : 0.0;
      if ((s.sides & 6) != 0) {
         double a = (s.sides & 2) != 0 && m.x > s.x + 0.05 ? m.x - s.x : (s.sides & 4) != 0 && m.x < s.x + 0.95 ? s.x + 1.0 - m.x : 99.0;
         if (a * a + dy * dy + dz * dz <= most * most) {
            return true;
         }
      }

      if ((s.sides & 24) != 0) {
         double a = (s.sides & 8) != 0 && m.z > s.z + 0.05 ? m.z - s.z : (s.sides & 16) != 0 && m.z < s.z + 0.95 ? s.z + 1.0 - m.z : 99.0;
         return a * a + dy * dy + dx * dx <= most * most;
      }

      return false;
   }

   /** Kann ich den liegenden Block anklicken? */
   private boolean touch(Flight m, Spot s, double most) {
      double ey = m.y + m.eye;
      double dx = Math.max(0.0, Math.abs(m.x - s.cx) - 0.45), dz = Math.max(0.0, Math.abs(m.z - s.cz) - 0.45);
      double dy = ey < s.y ? s.y - ey : ey > s.cy ? ey - s.cy : 0.0;
      double d = dx * dx + dy * dy + dz * dz;
      return d <= most * most && d > 0.01;
   }

   private double boxFar(Flight m, Spot s) {
      double ey = m.y + m.eye;
      double dx = Math.max(0.0, Math.abs(m.x - s.cx) - 1.0), dz = Math.max(0.0, Math.abs(m.z - s.cz) - 1.0);
      double dy = ey < s.cy ? s.cy - ey : ey > s.cy + 2.0 ? ey - s.cy - 2.0 : 0.0;
      return dx * dx + dy * dy + dz * dz;
   }

   private boolean laid(int l, int i) {
      return i == this.laid[l][0] || i == this.laid[l][1] || i == this.laid[l][2];
   }

   /** Ab wann könnte auf dieser Stelle ein Crystal gesprengt werden? 999: gar nicht. */
   private int ready(int l, int i) {
      int r = this.ready[l][i];
      if (r >= 0) {
         return r;
      }

      return this.ready[l][i] = this.prepare(l, i, this.spots[l][i]);
   }

   private int prepare(int l, int i, Spot s) {
      this.obsAt[l][i] = -1;
      this.cryAt[l][i] = -1;
      if (s.live >= 0 && this.gone[l] > 900) {
         // Steht schon da, nur noch hinschauen und schlagen
         return Math.max(this.liveFrom[s.live], l == 0 ? this.onto(s) : this.start[l] + this.swing(l, s));
      }

      double most = this.block - 0.12;
      int until = Math.min(N, this.end[l]);
      int which = l == 0 && this.first ? 0 : 1;
      // So lange dauert es, vom letzten Schritt hierher zu schauen
      int turn = l == 0 ? this.turn(s) : this.swing(l, s);
      int c = Math.max(this.cry0[l], this.start[l] + turn);
      if (!s.lies && !this.laid(l, i)) {
         if (this.stock[l] <= 0) {
            return 999;
         }

         int o = -1, early = l == 0 ? 999 : this.pre[l] == -9 ? Math.max(this.obs0[0], this.turn(s)) : this.pre[l] + turn;
         if (early + turn <= this.start[l] && this.near(this.own(l, early), s, most) && this.open(l, early, s, true)) {
            // Vor dem letzten Schritt war noch Zeit, ihn schon hinzulegen
            o = early;
         } else {
            for (int k = Math.max(this.start[l] + turn, this.obs0[l]); k <= this.obs0[l] + 9 && k <= until; k++) {
               if (this.near(this.own(l, k), s, most) && this.open(l, k, s, true)) {
                  o = k;
                  break;
               }
            }
         }

         if (o < 0) {
            this.no(l, this.near(this.own(l, this.obs0[l]), s, most) ? 8 : 7);

            return 999;
         }

         this.obsAt[l][i] = o;
         c = Math.max(c, o + Math.max(1, this.gapObs[which]));
      }

      for (int k = c; k <= c + 9 && k <= until; k++) {
         if (this.touch(this.own(l, k), s, most) && this.open(l, k, s, false)) {
            this.cryAt[l][i] = k;
            return k + Math.max(this.lag, this.gapCry[which]);
         }
      }

      this.no(l, this.touch(this.own(l, Math.min(N, c)), s, most) ? 10 : 9);

      return 999;
   }

   /** Vom letzten Schritt zu dieser Stelle schauen: ein Tick, bei großen Drehungen zwei. */
   private int swing(int l, Spot s) {
      Flight m = this.own(l, this.start[l]);
      double ax = this.lookX[l] - m.x, ay = this.lookY[l] - m.y - m.eye, az = this.lookZ[l] - m.z;
      double bx = s.cx - m.x, by = s.y + 0.5 - m.y - m.eye, bz = s.cz - m.z;
      double c = (ax * bx + ay * by + az * bz) / Math.sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz));
      return c > 0.4 ? 1 : 2;
   }

   /** So viele Ticks brauche ich, um auf den Crystal hier zu schauen. */
   private int onto(Spot s) {
      Vec3 look = Rot.look(), eye = mc.player.getEyePosition();
      double in = 0.0, out = 99.0;

      for (int a = 0; a < 3; a++) {
         double d = a == 0 ? look.x : a == 1 ? look.y : look.z, o = a == 0 ? eye.x : a == 1 ? eye.y : eye.z;
         double lo = a == 0 ? s.cx - 1.0 : a == 1 ? s.cy : s.cz - 1.0;
         double q = (lo - o) / d, w = (lo + 2.0 - o) / d;
         in = Math.max(in, Math.min(q, w));
         out = Math.min(out, Math.max(q, w));
      }

      if (in <= out) {
         return 0;
      }

      double dx = s.cx - eye.x, dy = s.cy + 0.8 - eye.y, dz = s.cz - eye.z;
      return (dx * look.x + dy * look.y + dz * look.z) / Math.sqrt(dx * dx + dy * dy + dz * dz) > 0.35 ? 1 : 2;
   }

   /** So viele Ticks brauche ich, um dorthin zu schauen. 0: Das Fadenkreuz liegt schon richtig. */
   private int turn(Spot s) {
      Vec3 look = Rot.look(), eye = mc.player.getEyePosition();
      double ax = (look.x > 0.0 ? s.x : s.x + 1) - eye.x, bx = (look.x > 0.0 ? s.x + 1 : s.x) - eye.x;
      double ay = (look.y > 0.0 ? s.y : s.y + 1) - eye.y, by = (look.y > 0.0 ? s.y + 1 : s.y) - eye.y;
      double az = (look.z > 0.0 ? s.z : s.z + 1) - eye.z, bz = (look.z > 0.0 ? s.z + 1 : s.z) - eye.z;
      double x0 = ax / look.x, x1 = bx / look.x, y0 = ay / look.y, y1 = by / look.y, z0 = az / look.z, z1 = bz / look.z;
      double in = Math.max(x0, Math.max(y0, z0)), out = Math.min(x1, Math.min(y1, z1));
      if (in <= out && out > 0.0) {
         int side = out == y1 ? look.y < 0.0 ? 1 : 0 : out == x1 ? look.x < 0.0 ? 2 : 4 : look.z < 0.0 ? 8 : 16;
         if (s.lies || (s.sides & side) != 0) {
            return 0;
         }
      }

      double dx = s.cx - eye.x, dy = s.y + (s.lies ? 0.8 : 0.0) - eye.y, dz = s.cz - eye.z;
      return (dx * look.x + dy * look.y + dz * look.z) / Math.sqrt(dx * dx + dy * dy + dz * dz) > 0.25 ? 1 : 2;
   }

   /** Bei echten Spielern weiß ich nur auf einen Tick genau, wo sie sind. Steht er dann doch im Weg, lehnt der Server den Klick ab. */
   private double room(int l, int i, Spot s) {
      if (!this.human) {
         return 1.0;
      }

      double g = 1.0;
      if (this.cryAt[l][i] >= 0) {
         g = gap(this.foe(l, this.cryAt[l][i] + 1), s.x, s.y, s.z);
      }

      if (this.obsAt[l][i] >= 0) {
         Flight f = this.foe(l, this.obsAt[l][i] + 1);
         double a = Math.max(s.x - f.x - f.half, f.x - f.half - s.x - 1.0), b = Math.max(s.z - f.z - f.half, f.z - f.half - s.z - 1.0), c = Math.max(s.y - f.y - f.tall, f.y - s.y - 1.0);
         g = Math.min(g, Math.max(c, Math.max(a, b)));
      }

      return g < 0.0 ? 0.6 : g < 0.06 ? 0.85 : 1.0;
   }

   /** Steht in diesem Tick keiner im Weg, wenn hier der Block (oder der Crystal darauf) hinkommt? */
   private boolean open(int l, int k, Spot s, boolean block) {
      double y0 = block ? s.y : s.cy, y1 = block ? s.cy : s.cy + 2.0;
      if (!this.free(this.foe(l, k), s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0) || !this.free(this.view(l, k), s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0)) {
         return false;
      }

      Flight m = this.own(l, k);
      return this.free(m, s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0) && !this.standing(l, k, s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0);
   }

   private static boolean in(double cx, double cy, double cz, double x0, double y0, double z0, double x1, double y1, double z1) {
      return cx + 1.0 > x0 && cx - 1.0 < x1 && cy + 2.0 > y0 && cy < y1 && cz + 1.0 > z0 && cz - 1.0 < z1;
   }

   /** Steht dann noch ein Crystal in diesem Platz? */
   private boolean standing(int l, int k, double x0, double y0, double z0, double x1, double y1, double z1) {
      if (k <= this.gone[l]) {
         for (int i = 0; i < this.lives; i++) {
            if (in(this.liveX[i], this.liveY[i], this.liveZ[i], x0, y0, z0, x1, y1, z1)) {
               return true;
            }
         }
      }

      return k > this.wasFrom[l] && k <= this.start[l] && in(this.wasX[l], this.wasY[l], this.wasZ[l], x0, y0, z0, x1, y1, z1);
   }

   /** Trifft das Fadenkreuz auf dem Weg dorthin erst einen anderen Crystal? */
   private boolean hidden(int l, int k, double ox, double oy, double oz, double px, double py, double pz, int self) {
      if (k <= this.gone[l]) {
         for (int i = 0; i < this.lives; i++) {
            if (i != self && k >= this.liveFrom[i] && through(this.liveX[i], this.liveY[i], this.liveZ[i], ox, oy, oz, px, py, pz)) {
               return true;
            }
         }
      }

      return k >= this.wasFrom[l] + this.lag && k <= this.start[l] && through(this.wasX[l], this.wasY[l], this.wasZ[l], ox, oy, oz, px, py, pz);
   }

   private static boolean through(double cx, double cy, double cz, double ox, double oy, double oz, double px, double py, double pz) {
      double t0 = 0.0, t1 = 1.0;

      for (int a = 0; a < 3; a++) {
         double o = a == 0 ? ox : a == 1 ? oy : oz, d = (a == 0 ? px : a == 1 ? py : pz) - o;
         double lo = a == 0 ? cx - 1.0 : a == 1 ? cy : cz - 1.0;
         if (Math.abs(d) < 1.0E-7) {
            if (o < lo || o > lo + 2.0) return false;
         } else {
            double q = (lo - o) / d, w = (lo + 2.0 - o) / d;
            t0 = Math.max(t0, Math.min(q, w));
            t1 = Math.min(t1, Math.max(q, w));
         }
      }

      return t0 <= t1;
   }

   private float need(int l, int t) {
      return this.popAt[l] < -500 ? this.life[l] + (this.enemy instanceof Player ? t / 25.0F : 0.0F) : this.life[l] + (this.enemy instanceof Player ? (t - this.popAt[l]) / 14.0F : 0.0F);
   }

   /** Wie sicher platzt sein Totem? Gemessen an vielen Runden: Je weiter weg der Knall noch ist, desto mehr Reserve braucht er. */
   private double chance(float dmg, float need, int t) {
      double m = dmg - need - this.reserve;
      if (m < -0.1) {
         return 0.0;
      }

      double a = this.human ? 0.04 * t : 0.06 * Math.max(0, t - 4), w = this.human ? 1.2 : 0.25 + 0.045 * t;
      return 1.0 / (1.0 + Math.exp(-1.7 * (m - a) / w));
   }

   /** Alle Stellen und Zeiten, an denen ein Totem platzen könnte, grob bewertet. */
   private int gather(int l, int left) {
      int n = 0;
      Spot[] list = this.spots[l];
      int most = this.end[l];
      int t0 = Math.max(this.start[l] + (l > 0 ? 1 : 0), this.lives > 0 && this.gone[l] > 900 ? 0 : this.cry0[l] + this.lag);
      double hit = this.reach - 0.07;
      // Nur Stellen, an denen ich überhaupt vorbeikomme
      double x0 = 1.0E9, y0 = 1.0E9, z0 = 1.0E9, x1 = -1.0E9, y1 = -1.0E9, z1 = -1.0E9;

      for (int t = t0; t <= most; t++) {
         Flight m = this.own(l, t);
         x0 = Math.min(x0, m.x);
         x1 = Math.max(x1, m.x);
         y0 = Math.min(y0, m.y);
         y1 = Math.max(y1, m.y);
         z0 = Math.min(z0, m.z);
         z1 = Math.max(z1, m.z);
      }

      x0 -= hit + 1.0;
      x1 += hit + 1.0;
      z0 -= hit + 1.0;
      z1 += hit + 1.0;
      y0 += 1.62 - hit - 2.0;
      y1 += 1.62 + hit;
      int c = 0;

      for (int i = 0; i < this.spotN[l]; i++) {
         Spot s = list[i];
         this.ready[l][i] = -1;
         if (s.cx >= x0 && s.cx <= x1 && s.cy >= y0 && s.cy <= y1 && s.cz >= z0 && s.cz <= z1) {
            this.near[c++] = i;
         }
      }

      double next = left > 1 ? this.his.range(this.his.needed(11.0F)) : 0.0;

      for (int t = t0; t <= most; t += t - t0 < 14 ? 1 : 2) {
         boolean full = t >= this.protAt[l] - 1;
         double r = this.his.range(this.his.needed(this.need(l, t) * (this.soft && l == 0 ? 0.35F : 1.0F)) + (full ? 0.0F : this.lastRaw[l]));
         if (r <= 0.3) {
            continue;
         }

         Flight e = this.foe(l, t), m = this.own(l, t);
         int wait = Math.max(1 + this.lag, full ? 11 : this.protAt[l] - t);

         for (int j = 0; j < c; j++) {
            int i = this.near[j];
            Spot s = list[i];
            double dx = e.x - s.cx, dy = e.y - s.cy, dz = e.z - s.cz, d = dx * dx + dy * dy + dz * dz;
            if (d > r * r) {
               continue;
            }

            if (this.boxFar(m, s) > hit * hit || this.ready(l, i) > t) {
               if (l == 0) {
                  this.miss[this.boxFar(m, s) > hit * hit ? 1 : 2]++;
               }

               continue;
            }

            d = Math.sqrt(d);
            double v = 0.6 + Math.min(1.0, (r - d) / 0.6) * 0.4 - 0.002 * t - (t == this.protAt[l] - 1 ? 0.05 : 0.0);
            if (left > 1) {
               v *= 1.0 + this.hope(e, m, s, d, wait, next);
            }

            if (l == 0) {
               Long was = this.tries.get(BlockPos.asLong(s.x, s.y, s.z));
               if (was != null && this.time - was < 4L) {
                  v -= 0.35;
               }
            }

            if (n < MOST) {
               this.pick[l][n] = i * 64 + t;
               this.rough[l][n++] = (float)v;
            }
         }
      }

      return n;
   }

   /** Grob: Kommt nach diesem Crystal noch einer nah genug an ihn heran? */
   private double hope(Flight e, Flight m, Spot s, double d, int wait, double range) {
      double k = (1.0 - d / 12.0) * this.hisFree;
      double ax = e.x - s.cx, ay = e.y + e.eye - s.cy, az = e.z - s.cz, l = Math.sqrt(ax * ax + ay * ay + az * az);
      double vx = e.vx + ax / l * k, vy = e.vy + ay / l * k, vz = e.vz + az / l * k;
      double bx = m.x - s.cx, by = m.y + m.eye - s.cy, bz = m.z - s.cz, q = Math.sqrt(bx * bx + by * by + bz * bz);
      double far = Math.sqrt(bx * bx + (m.y - s.cy) * (m.y - s.cy) + bz * bz);
      double p = (1.0 - far / 12.0) * this.myFree / q;
      double ux = m.vx + bx * p, uy = m.vy + by * p, uz = m.vz + bz * p;
      int air = 1;

      while (air < 24 && uy * RISE[air] > DROP[air]) air++;

      double floor = Math.min(e.y, s.cy - 1.0);
      double best = -9.0;
      int stood = 0;

      for (int j = wait; j <= wait + 21 && j < N; j += 3) {
         double ey = e.y + vy * RISE[j] - DROP[j];
         if (ey < floor) {
            ey = floor;
            if (++stood > 3) {
               break;
            }
         }

         int jm = Math.max(0, j - this.lag + 1);
         double side = SIDE[Math.min(jm, air)];
         double dx = e.x + vx * SIDE[j] - m.x - ux * side, dz = e.z + vz * SIDE[j] - m.z - uz * side;
         double flat = Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - 3.5 - (this.walk ? 0.2 * Math.max(0, jm - air) : 0.0));
         best = Math.max(best, range - Math.sqrt(flat * flat + (ey - s.cy) * (ey - s.cy)));
      }

      return Math.max(0.0, Math.min(1.0, 0.45 + best * 0.4));
   }

   /** Beste Fortsetzung ab dieser Stufe. Die Schritte stehen danach in line. */
   private double search(int l, int left, int wide) {
      this.lines[l] = 0;
      int n = this.gather(l, left);
      double best = 0.0, bar = 0.0;
      int old = this.trail[l];
      if (old >= 0) {
         double got = this.oldHit[old] ? left >= 2 && this.strikes(l) ? this.hits(l, left, 0.0, (int)(this.oldAt[old] - this.time)) : 0.0 : this.again(l, left, old);
         if (got > 0.0) {
            best = got;
            bar = got + (l == 0 ? KEEP : 0.02);
            this.line[l][0].rank = 0;
         }
      }

      float[] r = this.rough[l];
      int[] p = this.pick[l];
      java.util.Arrays.fill(this.used[l], 0, this.spotN[l], (byte)0);
      int done = 0, look = 0, each = l == 0 ? 3 : 2;

      while (done < wide && look < n) {
         if (this.until != 0L && System.nanoTime() - this.until > 0L) {
            break;
         }

         int top = look;

         for (int i = look + 1; i < n; i++) {
            if (r[i] > r[top]) top = i;
         }

         float v = r[top];
         int c = p[top];
         r[top] = r[look];
         p[top] = p[look];
         look++;
         // Selbst wenn alles klappt, wäre es nicht besser
         if (left == 1 && v < bar - 0.45) {
            break;
         }

         if (this.used[l][c / 64] >= each) {
            continue;
         }

         double got = this.shoot(l, left, c / 64, c % 64, bar);
         this.used[l][c / 64]++;
         if (l == 0) {
            this.tries.put(this.spots[0][c / 64].pos().asLong(), this.time);
         }

         if (got < 0.0) {
            if (++this.missed > 4000) {
               break;
            }

            continue;
         }

         done++;
         if (got > bar) {
            best = bar = got;
            this.line[l][0].rank = done;
         }
      }

      if (left >= 2 && this.strikes(l)) {
         best = Math.max(best, this.hits(l, left, bar, -1));
      }

      return best;
   }

   private boolean strikes(int l) {
      return this.strike > 0.0F && !this.struck[l] && (l > 0 || !this.first);
   }

   /** Den alten Plan noch einmal rechnen, notfalls ein paar Ticks später. */
   private double again(int l, int left, int old) {
      double v = this.redo(l, left, old);
      if (TRACE && v <= 0.0 && this.broke[l] == null) {
         this.broke[l] = "Stufe " + l + " bei " + BlockPos.of(this.oldPos[old]).toShortString() + " @" + (this.oldAt[old] - this.time) + (this.cause < 0 ? " ?" : ": " + MISS[this.cause]);
      }

      return v;
   }

   private double redo(int l, int left, int old) {
      Spot[] list = this.spots[l];
      this.cause = -1;

      for (int i = 0; i < this.spotN[l]; i++) {
         if (BlockPos.asLong(list[i].x, list[i].y, list[i].z) == this.oldPos[old]) {
            int t = Math.max((int)(this.oldAt[old] - this.time), this.ready(l, i));

            for (int k = 0; k < 3 && t + k <= this.end[l]; k++) {
               double got = this.shoot(l, left, i, t + k, 0.0);
               if (got > 0.0) {
                  return got;
               }
            }

            return 0.0;
         }
      }

      return 0.0;
   }

   private double beside(int l, int t, Spot s, boolean full, float need) {
      Flight e = this.foe(l, Math.max(t, 0));
      float raw = this.his.raw(e.far(s.cx, s.cy, s.cz), e.seen(s.cx, s.cy, s.cz));
      return this.chance(this.his.reduce(full ? raw : Math.max(0.0F, raw - this.lastRaw[l])), need, t);
   }

   /** Ein Crystal an dieser Stelle zu dieser Zeit, genau gerechnet, und das Beste danach. Unter 0: geht nicht. */
   private double shoot(int l, int left, int i, int t, double best) {
      Spot s = this.spots[l][i];
      Flight e = this.foe(l, t), m = this.own(l, t);
      int add = Grid.added();
      if (!s.lies) {
         Grid.add(s.pos());
      }

      try {
         float seen = e.seen(s.cx, s.cy, s.cz);
         float raw = this.his.raw(e.far(s.cx, s.cy, s.cz), seen);
         boolean full = t >= this.protAt[l] - 1;
         float dmg = this.his.reduce(full ? raw : Math.max(0.0F, raw - this.lastRaw[l])), need = this.need(l, t);
         double sure = this.chance(dmg, need, t);
         if (this.human && sure > 0.05) {
            // Bei echten Spielern stimmt die Zeit nur auf einen Tick genau: Es soll auch kurz davor und danach noch reichen
            sure = 0.5 * sure + 0.25 * this.beside(l, t - 1, s, full, need) + 0.25 * this.beside(l, t + 1, s, full, need);
         }

         boolean wear = this.soft && l == 0 && sure < 0.05 && dmg > need * 0.3F;
         if (sure < 0.05 && !wear) {
            return this.no(l, 3);
         }

         if (!this.sight(l, t, m, this.view(l, t), s)) {
            return this.no(l, 4);
         }

         if (!this.clicks(l, i, s)) {
            return this.no(l, 5);
         }

         // Ein neuer Block darf bis dahin keinem in den Weg kommen, sonst stimmen die Bahnen nicht mehr
         if (this.obsAt[l][i] >= 0) {
            for (int k = this.obsAt[l][i] + 1; k <= t; k++) {
               if (!this.open(l, k, s, true)) {
                  sure *= 0.75;
                  break;
               }
            }
         }

         float hurt = 0.0F, blow = 0.0F;
         boolean saved = false;
         if (this.mine0 >= 0.0F) {
            blow = this.me.raw(m.far(s.cx, s.cy, s.cz), m.seen(s.cx, s.cy, s.cz));
            hurt = this.me.reduce(t >= this.mySafe[l] ? blow : Math.max(0.0F, blow - this.myHurt[l]));
            if (hurt >= this.myLife[l] - 0.2F) {
               if (this.mySaves[l] <= 0) {
                  return this.no(l, 6);
               }

               saved = true;
            }
         }

         // Jeder Handgriff bis dahin kann schiefgehen. Darum zählt mehr, was schon liegt
         sure *= (this.obsAt[l][i] >= 0 ? 0.975 : 1.0) * (this.cryAt[l][i] >= 0 ? 0.98 : 1.0) * this.room(l, i, s);

         if (t == this.protAt[l] - 1) {
            sure *= 0.94;
         } else if (t == this.protAt[l] - 2) {
            sure *= 0.98;
         }

         this.tried++;
         double v = wear ? -0.05 - 0.002 * t : sure + 0.004 * Math.min(4.0, dmg - need) - 0.002 * t;
         if (left > 1 || wear) {
            int dug = Grid.dug();
            if (l == 0) {
               Grid.dig(this.craters.computeIfAbsent(s.pos().asLong(), k -> Grid.crater(s.cx, s.cy, s.cz)));
            }

            this.fling(l, t, i, s, seen, full, raw, need);
            this.trail[l + 1] = this.trail[l] >= 0 && !this.oldHit[this.trail[l]] && this.oldPos[this.trail[l]] == s.pos().asLong() ? this.trail[l] + 1 : -1;
            if (this.trail[l + 1] >= this.olds) {
               this.trail[l + 1] = -1;
            }

            this.myLife[l + 1] = saved ? 9.0F : this.myLife[l] - hurt;
            this.mySaves[l + 1] = saved ? this.mySaves[l] - 1 : this.mySaves[l];
            this.mySafe[l + 1] = t >= this.mySafe[l] ? t + 10 : this.mySafe[l];
            this.myHurt[l + 1] = t >= this.mySafe[l] ? blow : Math.max(blow, this.myHurt[l]);
            if (l == 0) {
               Spot[] list = this.after.get(s.pos().asLong());
               if (list == null) {
                  this.scan(l + 1);
                  this.after.put(s.pos().asLong(), java.util.Arrays.copyOf(this.spots[l + 1], this.spotN[l + 1]));
               } else {
                  this.spots[l + 1] = list;
                  this.spotN[l + 1] = list.length;
               }

               this.laid[l + 1][0] = this.laid[l + 1][1] = this.laid[l + 1][2] = -1;
            }

            if (wear) {
               this.life[l + 1] = Math.max(1.0F, need - dmg);
               this.popAt[l + 1] = this.popAt[l];
               v += 0.95 * this.search(l + 1, left, this.last3);
            } else {
               v += sure * this.search(l + 1, left - 1, l == 0 ? this.then : this.last3);
            }

            Grid.fill(dug);
         } else {
            this.lines[l + 1] = 0;
         }

         if (v > best) {
            Shot q = this.line[l][0];
            q.hit = false;
            q.soft = wear;
            q.spot = s;
            q.obs = this.obsAt[l][i];
            q.cry = this.cryAt[l][i];
            q.at = t;
            q.dmg = dmg;
            q.need = need;
            q.raw = raw;
            q.sure = sure;
            q.at(e, m);
            q.go = left > 1 || wear;
            if (q.go) {
               Flight g = this.foe[l + 1][Math.min(this.end[l + 1], Math.min(this.down[l + 1], t + LEAD))];
               q.gx = g.x;
               q.gy = g.y;
               q.gz = g.z;
            }

            this.keep(l);
         }

         return v;
      } finally {
         Grid.drop(add);
      }
   }

   private double no(int l, int why) {
      this.cause = why;
      if (l == 0) {
         this.miss[why]++;
      }

      return -1.0;
   }

   private void keep(int l) {
      int n = Math.min(this.lines[l + 1], DEEP - 2);

      for (int k = 0; k < n; k++) {
         this.line[l][k + 1].set(this.line[l + 1][k]);
      }

      this.lines[l] = n + 1;
   }

   /** Beide fliegen nach dieser Explosion weg: ihre Bahnen bis er wieder steht. */
   private void fling(int l, int t, int i, Spot s, float seen, boolean full, float raw, float need) {
      int to = l + 1;
      Flight[] f = this.foe[to];
      f[t].from(this.foe(l, t));
      f[t].blast(s.cx, s.cy, s.cz, seen, this.hisFree, full);
      this.fall(to, t, f[t].human ? f[t].delay + 2 : 2);
      Flight[] o = this.own[to];
      o[t].from(this.own(l, t));
      double[] k = kick(o[t], s.cx, s.cy, s.cz, o[t].seen(s.cx, s.cy, s.cz), this.myFree);
      if (o[t].run && this.charged(l, i, t)) {
         // Ein voller Schlag im Sprint bremst mich
         o[t].vx *= 0.6;
         o[t].vz *= 0.6;
      }

      Flight goal = f[Math.min(this.end[to], Math.min(this.down[to], t + 16))];
      this.face = Math.atan2(goal.z - o[t].z, goal.x - o[t].x);

      for (int j = t; j < this.end[to]; j++) {
         Flight m = o[j + 1].from(o[j]);
         if (j == t + this.lag - 1) {
            m.vx += k[0];
            m.vy += k[1];
            m.vz += k[2];
         }

         Flight g = f[Math.min(this.end[to], Math.min(this.down[to], j + LEAD))];
         this.steer(m, g, this.stop);
         m.step();
      }

      this.ownFrom[to] = t;
      this.ownUp[to] = this.end[to];
      this.protAt[to] = full ? t + 11 : this.protAt[l];
      this.lastRaw[to] = full ? raw : Math.max(raw, this.lastRaw[l]);
      this.life[to] = this.enemy instanceof Player ? 10.0F : 9.0F;
      this.popAt[to] = t;
      this.obs0[to] = t + Math.max(1, this.gapBlow[l == 0 && this.first ? 0 : 1]);
      this.cry0[to] = this.obs0[to];
      int c = this.cryAt[l][i];
      // Zwischen Setzen und Sprengen ist noch Zeit für den nächsten Obsidian
      this.pre[to] = c >= 0 ? c : -9;
      this.lookX[to] = s.cx;
      this.lookY[to] = s.cy + 0.8;
      this.lookZ[to] = s.cz;
      this.struck[to] = false;
      this.gone[to] = Math.min(this.gone[l], t);
      this.wasX[to] = s.cx;
      this.wasY[to] = s.cy;
      this.wasZ[to] = s.cz;
      this.wasFrom[to] = c >= 0 ? c : 999;
      this.start[to] = t;
      this.spots[to] = this.spots[l];
      this.spotN[to] = this.spotN[l];
      this.laid[to][0] = this.laid[l][0];
      this.laid[to][1] = this.laid[l][1];
      this.laid[to][2] = i;
      this.stock[to] = this.stock[l] - (this.obsAt[l][i] >= 0 ? 1 : 0);
   }

   /** Ist mein Schlag auf diesen Crystal schon voll aufgeladen? Der Crystal kommt gleich nach dem Obsidian in die Hand. */
   private boolean charged(int l, int i, int t) {
      int o = this.obsAt[l][i];
      return o >= 0 ? t - o >= 6 : l > 0 ? t - this.start[l] >= 5 : mc.player.getMainHandItem().is(net.minecraft.world.item.Items.END_CRYSTAL) ? mc.player.getAttackStrengthScale(0.5F) + t / 5.0F > 0.9F : t >= 6;
   }

   /** Lässt ihn ab t weiterfliegen, bis er eine Weile wieder steht. */
   private void fall(int l, int t, int grace) {
      Flight[] f = this.foe[l];
      int d = N + 1, e = N;
      boolean up = false;

      for (int k = t + 1; k <= N; k++) {
         f[k].from(f[k - 1]).step();
         if (!f[k].ground) {
            up = true;
         } else if ((up || k > t + grace) && d > N) {
            d = k;
         }

         if (d <= N && k >= d + this.ground) {
            e = k;
            break;
         }
      }

      this.foeFrom[l] = t;
      this.foeUp[l] = e;
      this.end[l] = e;
      this.down[l] = d;
   }

   /** Kommt mein Schlag an ihn heran, oder steht eine Wand dazwischen? */
   private boolean meets(Flight m, Flight e) {
      double ey = m.y + m.eye, dx = e.x - m.x, dz = e.z - m.z, l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), w = e.half * 0.8;

      for (double h = 0.15; h < 1.0; h += 0.35) {
         double y = e.y + e.tall * h;
         if (Grid.sees(m.x, ey, m.z, e.x, y, e.z) || Grid.sees(m.x, ey, m.z, e.x - dz / l * w, y, e.z + dx / l * w) || Grid.sees(m.x, ey, m.z, e.x + dz / l * w, y, e.z - dx / l * w)) {
            return true;
         }
      }

      return false;
   }

   /** Ein Schlag in der Luft: bremst ihn, und danach zählen zwei Crystals kurz hintereinander. */
   private double hits(int l, int left, double best, int want) {
      int from = Math.max(want, Math.max(this.protAt[l] - 1, l == 0 ? this.hitIn : this.start[l] + 1));
      int tried = 0;

      for (int t = from; t <= from + 6 && t < Math.min(this.end[l], this.down[l]) && tried < (want >= 0 ? 1 : 2); t++) {
         Flight e = this.foe(l, t), m = this.own(l, t);
         double ey = m.y + m.eye;
         double dx = Math.max(0.0, Math.abs(m.x - e.x) - e.half), dz = Math.max(0.0, Math.abs(m.z - e.z) - e.half);
         double dy = ey < e.y ? e.y - ey : ey > e.y + e.tall ? ey - e.y - e.tall : 0.0;
         if (dx * dx + dy * dy + dz * dz > (this.reach - 0.12) * (this.reach - 0.12) || !this.meets(m, e)) {
            continue;
         }

         tried++;
         int to = l + 1;
         double full = Math.min(1.0, ((l == 0 ? this.rested + t : t - this.start[l]) + 0.5) / this.charge);
         float raw = (float)(this.strike * (0.2 + 0.8 * full * full)), dmg = this.his.reduce(raw), need = this.need(l, t);
         this.foe[to][t].from(e).hit(m.x - e.x, m.z - e.z, 0.0, 0.0F, Spots.kbRes(this.enemy), true);
         this.fall(to, t, 2);
         this.ownFrom[to] = N + 1;
         this.ownUp[to] = N;
         this.protAt[to] = t + 11;
         this.lastRaw[to] = raw;
         boolean pop = dmg >= need;
         this.life[to] = pop ? 10.0F : Math.max(0.5F, need - dmg);
         this.popAt[to] = t;
         this.obs0[to] = t + 1;
         this.cry0[to] = t + 1;
         this.pre[to] = l > 0 ? this.start[l] : -9;
         this.lookX[to] = e.x;
         this.lookY[to] = e.y + 1.0;
         this.lookZ[to] = e.z;
         this.struck[to] = true;
         this.gone[to] = this.gone[l];
         this.wasFrom[to] = 999;
         this.start[to] = t;
         this.spots[to] = this.spots[l];
         this.spotN[to] = this.spotN[l];
         System.arraycopy(this.laid[l], 0, this.laid[to], 0, 3);
         this.stock[to] = this.stock[l];
         this.myLife[to] = this.myLife[l];
         this.mySaves[to] = this.mySaves[l];
         this.mySafe[to] = this.mySafe[l];
         this.myHurt[to] = this.myHurt[l];
         this.trail[to] = this.trail[l] >= 0 && this.oldHit[this.trail[l]] && this.trail[l] + 1 < this.olds ? this.trail[l] + 1 : -1;
         double v = (pop ? 1.0 : 0.0) - 0.02 - (t == this.protAt[l] - 1 ? 0.03 : 0.0);
         v += this.search(to, pop ? left - 1 : left, this.last3);
         if (v > best) {
            best = v;
            Shot q = this.line[l][0];
            q.hit = true;
            q.soft = false;
            q.spot = null;
            q.obs = q.cry = -1;
            q.at = t;
            q.dmg = dmg;
            q.need = need;
            q.sure = 1.0;
            q.at(e, m);
            q.go = false;
            this.keep(l);
         }
      }

      return best;
   }

   // ---- Sieht mein Fadenkreuz die Stelle?

   private static boolean cuts(Flight e, double ox, double oy, double oz, double px, double py, double pz) {
      double h = e.half + 0.05;
      double t0 = 0.0, t1 = 1.0;
      double d = px - ox;
      if (Math.abs(d) < 1.0E-7) {
         if (ox < e.x - h || ox > e.x + h) return false;
      } else {
         double a = (e.x - h - ox) / d, b = (e.x + h - ox) / d;
         t0 = Math.max(t0, Math.min(a, b));
         t1 = Math.min(t1, Math.max(a, b));
      }

      d = pz - oz;
      if (Math.abs(d) < 1.0E-7) {
         if (oz < e.z - h || oz > e.z + h) return false;
      } else {
         double a = (e.z - h - oz) / d, b = (e.z + h - oz) / d;
         t0 = Math.max(t0, Math.min(a, b));
         t1 = Math.min(t1, Math.max(a, b));
      }

      d = py - oy;
      if (Math.abs(d) < 1.0E-7) {
         if (oy < e.y - 0.05 || oy > e.y + e.tall + 0.05) return false;
      } else {
         double a = (e.y - 0.05 - oy) / d, b = (e.y + e.tall + 0.05 - oy) / d;
         t0 = Math.max(t0, Math.min(a, b));
         t1 = Math.min(t1, Math.max(a, b));
      }

      return t0 <= t1;
   }

   /** Kann ich den Crystal in diesem Tick treffen, ohne dass er oder ein Block davor ist? */
   private boolean sight(int l, int k, Flight m, Flight e, Spot s) {
      return this.sight(l, k, m, e, s, null) != null;
   }

   /** Wo am Crystal ich beim Sprengen hinschauen muss. Bis dahin sind er und ich ja schon wieder woanders. */
   public Vec3 peek(Shot s) {
      int k = Math.max(0, Math.min(N, s.at));
      return this.sight(0, k, this.own(0, k), this.view(0, k), s.spot, Rot.look());
   }

   /** Mit look: von allen freien Stellen die, zu der es am wenigsten zu drehen ist. */
   private Vec3 sight(int l, int k, Flight m, Flight e, Spot s, Vec3 look) {
      double ox = m.x, oy = m.y + m.eye, oz = m.z;
      double most = (this.reach - 0.05) * (this.reach - 0.05), near = -2.0;
      Vec3 best = null;

      for (int i = 0; i < 9; i++) {
         double px = s.cx + (i % 3 - 1) * 0.75 * (Math.abs(oz - s.cz) > Math.abs(ox - s.cx) ? 1.0 : 0.0);
         double pz = s.cz + (i % 3 - 1) * 0.75 * (Math.abs(oz - s.cz) > Math.abs(ox - s.cx) ? 0.0 : 1.0);
         double py = s.cy + 0.3 + i / 3 * 0.7;
         // Wo der Blick in die Kiste eintritt
         double t = 0.0;
         double d = px - ox;
         if (Math.abs(d) > 1.0E-7) t = Math.max(t, Math.min((s.cx - 1.0 - ox) / d, (s.cx + 1.0 - ox) / d));
         d = pz - oz;
         if (Math.abs(d) > 1.0E-7) t = Math.max(t, Math.min((s.cz - 1.0 - oz) / d, (s.cz + 1.0 - oz) / d));
         d = py - oy;
         if (Math.abs(d) > 1.0E-7) t = Math.max(t, Math.min((s.cy - oy) / d, (s.cy + 2.0 - oy) / d));
         double ix = ox + (px - ox) * t, iy = oy + (py - oy) * t, iz = oz + (pz - oz) * t;
         double far = (ix - ox) * (ix - ox) + (iy - oy) * (iy - oy) + (iz - oz) * (iz - oz);
         if (far <= most && !cuts(e, ox, oy, oz, ix, iy, iz) && !this.hidden(l, k, ox, oy, oz, ix, iy, iz, s.live) && Grid.sees(ox, oy, oz, ix, iy, iz)) {
            if (look == null) {
               return Vec3.ZERO;
            }

            double dx = px - ox, dy = py - oy, dz = pz - oz;
            // Ganz am Rand rutscht der Blick leicht ab
            double c = (dx * look.x + dy * look.y + dz * look.z) / Math.sqrt(dx * dx + dy * dy + dz * dz) - (i % 3 == 1 ? 0.0 : 0.05) - (i / 3 == 1 ? 0.0 : 0.02);
            if (c > near) {
               near = c;
               best = new Vec3(px, py, pz);
            }
         }
      }

      return best;
   }

   private boolean clicks(int l, int i, Spot s) {
      int o = this.obsAt[l][i], c = this.cryAt[l][i];
      if (o >= 0) {
         Flight m = this.own(l, o), e = this.view(l, o);
         boolean ok = false;

         for (int f = 0; f < 5 && !ok; f++) {
            if ((s.sides & 1 << f) != 0) {
               ok = this.face(l, o, m, e, s, f, true);
            }
         }

         if (!ok) {
            return false;
         }
      }

      if (c >= 0) {
         Flight m = this.own(l, c), e = this.view(l, c);

         for (int f = 0; f < 6; f++) {
            if (this.face(l, c, m, e, s, f, false)) {
               return true;
            }
         }

         return false;
      }

      return true;
   }

   /**
    * Ist diese Fläche frei zu sehen? inner: die Fläche des Nachbarn, an die der neue Block kommt. Sonst eine Fläche vom Block selbst.
    * 0 unten (oder oben beim Block selbst), 1 -x, 2 +x, 3 -z, 4 +z, 5 unten.
    */
   private boolean face(int l, int k, Flight m, Flight e, Spot s, int f, boolean inner) {
      double ox = m.x, oy = m.y + m.eye, oz = m.z;
      double nx = 0.0, ny = 0.0, nz = 0.0, mx = s.cx, my = s.y + 0.5, mz = s.cz;
      double dir = inner ? 1.0 : -1.0;
      switch (f) {
         case 0 -> {
            ny = 1.0;
            my = inner ? s.y : s.cy;
         }
         case 1 -> {
            nx = dir;
            mx = s.x;
         }
         case 2 -> {
            nx = -dir;
            mx = s.x + 1.0;
         }
         case 3 -> {
            nz = dir;
            mz = s.z;
         }
         case 4 -> {
            nz = -dir;
            mz = s.z + 1.0;
         }
         default -> {
            ny = -1.0;
            my = s.y;
         }
      }

      if ((ox - mx) * nx + (oy - my) * ny + (oz - mz) * nz <= 0.02) {
         return false;
      }

      double most = (this.block - 0.05) * (this.block - 0.05);

      for (int i = 0; i < 5; i++) {
         double a = i == 0 ? 0.0 : (i & 1) == 0 ? 0.3 : -0.3, b = i == 0 ? 0.0 : i < 3 ? 0.3 : -0.3;
         double px = mx + (nx != 0.0 ? 0.0 : a) + nx * 0.002, py = my + (ny != 0.0 ? 0.0 : nx != 0.0 ? a : b) + ny * 0.002, pz = mz + (nz != 0.0 ? 0.0 : b) + nz * 0.002;
         double far = (px - ox) * (px - ox) + (py - oy) * (py - oy) + (pz - oz) * (pz - oz);
         if (far <= most && !cuts(e, ox, oy, oz, px, py, pz) && !this.hidden(l, k, ox, oy, oz, px, py, pz, -1) && this.clear(s, inner, ox, oy, oz, px, py, pz)) {
            return true;
         }
      }

      return false;
   }

   /** Beim Setzen vom Obsidian ist er selbst noch nicht da und darf den Blick nicht stören. */
   private boolean clear(Spot s, boolean inner, double ox, double oy, double oz, double px, double py, double pz) {
      int n = Grid.added();
      if (inner && !s.lies && n > 0) {
         Grid.drop(n - 1);

         try {
            return Grid.sees(ox, oy, oz, px, py, pz);
         } finally {
            Grid.add(s.pos());
         }
      }

      return Grid.sees(ox, oy, oz, px, py, pz);
   }

   /** Nur für Tests: woran der Plan vom letzten Tick jetzt scheitert. */
   public String broken() {
      StringBuilder b = new StringBuilder();

      for (String x : this.broke) {
         if (x != null) {
            b.append(' ').append(x).append(';');
         }
      }

      return b.toString();
   }

   /** Nur für Tests: warum es gerade gar nicht geht. */
   public String missing() {
      StringBuilder b = new StringBuilder("Plätze " + this.spotN[0]);

      for (int i = 0; i < MISS.length; i++) {
         if (this.miss[i] > 0) {
            b.append(", ").append(MISS[i]).append(' ').append(this.miss[i]);
         }
      }

      return b.toString();
   }

   /** Nur für Tests: wo ich und er gerade sind und wo die Rechnung beide in ein paar Ticks sieht. */
   public String trace() {
      Vec3 p = mc.player.position(), v = mc.player.getDeltaMovement();
      StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "Spur ich %.3f %.3f %.3f v %.3f %.3f %.3f %s%s%s w %.0f a %.0f", p.x, p.y, p.z, v.x, v.y, v.z, mc.player.isSprinting() ? "s" : "", mc.player.onGround() ? "b" : "",
         mc.player.horizontalCollision ? "w" : "", mc.player.getYRot(), Math.toDegrees(this.face) - 90.0));

      for (int k : new int[]{1, 2, 3, 5, 8, 12}) {
         Flight m = this.own[0][k];
         b.append(String.format(java.util.Locale.ROOT, " |%d %.3f %.3f %.3f", k, m.x, m.y, m.z));
      }

      b.append(String.format(java.util.Locale.ROOT, " er %.3f %.3f %.3f", this.enemy.getX(), this.enemy.getY(), this.enemy.getZ()));

      for (int k = 0; k <= 12; k++) {
         Flight m = this.foe[0][k];
         b.append(String.format(java.util.Locale.ROOT, " |%d %.3f %.3f %.3f", k, m.x, m.y, m.z));
      }

      if (this.shots > 0 && !this.plan[0].hit && this.plan[0].obs > 0) {
         b.append(" wegen ").append(this.why(this.plan[0].spot, this.plan[0].obs - 1));
      }

      return b.append(' ').append(Rot.state()).toString();
   }

   /** Nur für Tests: warum der Obsidian nicht schon in diesem Tick geht. */
   private String why(Spot s, int k) {
      Flight m = this.own(0, k);
      double y0 = s.y, y1 = s.cy;
      return k < this.obs0[0] ? "Hand" : k < this.turn(s) ? "Blick" : !this.near(m, s, this.block - 0.12) ? "Weg" : !this.free(m, s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0) ? "ich" : !this.free(this.foe(0, k), s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0) ? "er"
         : !this.free(this.view(0, k), s.x, y0, s.z, s.x + 1.0, y1, s.z + 1.0) ? "Bild" : "Plan";
   }

   public String text() {
      StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "Wert %.2f, %d geprüft:", this.value, this.tried));

      for (int i = 0; i < this.shots; i++) {
         b.append(' ').append(this.plan[i]).append(this.plan[i].where());
      }

      return b.toString();
   }
}
