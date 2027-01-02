package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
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
   /** Der Ausschnitt der Welt, mit dem dieser hier rechnet. */
   private final Grid grid;
   /** So viele Ticks weit wird höchstens geschaut. */
   private static final int N = 46;
   private static final int DEEP = 8;
   private static final int MOST = 1500;
   /** So viele Millisekunden darf die gründliche Suche pro Tick dauern. */
   private static final int LONG = Integer.getInteger("methodclient.tief", 5);
   /** So lange nach der Landung lohnt sich ein Crystal noch. */
   public static final int GROUND = Integer.getInteger("methodclient.ground", 16);
   /** Beim Laufen ziele ich dahin, wo er in so vielen Ticks ist. */
   private static final int LEAD = 8;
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
      /** Hier wächst Gras oder Ähnliches, und diese Stelle davon klickt man an. */
      boolean tuft;
      double tx, ty, tz;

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
      /** Was ich selbst dabei abbekomme. */
      public float mine;
      public double sure;
      int rank;
      /** Nur bei clear(): so viel Platz macht er. */
      public double won;
      /** Wo er und ich dann laut Rechnung sind. */
      public double ex, ey, ez, mx, my, mz;
      /** Wohin ich gleich danach laufe. */
      public double gx, gy, gz;
      public boolean go;
      /** So viel kostet es im Vergleich, dass ich mich dafür weit umdrehen muss. */
      double bend;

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
         this.mine = o.mine;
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
         this.bend = o.bend;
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
         this.resist = Dmg.resist(e);
         int p = 0;

         for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack i = e.getItemBySlot(s);
            p += Inv.enchant(i, Enchantments.PROTECTION) + 2 * Inv.enchant(i, Enchantments.BLAST_PROTECTION);
         }

         this.magic = 1.0F - Math.max(0, Math.min(20, p)) / 25.0F;
         Difficulty d = mc.level.getDifficulty();
         this.hard = !(e instanceof Player) ? 2 : d == Difficulty.PEACEFUL ? 0 : d == Difficulty.EASY ? 1 : d == Difficulty.HARD ? 3 : 2;
      }

      void set(Skin o) {
         this.armor = o.armor;
         this.soft = o.soft;
         this.magic = o.magic;
         this.resist = o.resist;
         this.hard = o.hard;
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
   /** So viele Ticks zählt nach einem Treffer der nächste nicht voll, und um wie viele früher er schon ziemlich sicher drin ist. */
   private int gap = 11, brave = 1;
   /** So viele Ticks vor dem sicheren Ende vom Schutz zählt ein Treffer meistens schon voll. */
   private int soon = 1;
   /** Wie wahrscheinlich der Schutz so viele Ticks nach einem Treffer schon vorbei ist. */
   private final double[] past = new double[24];
   /** Wie wahrscheinlich dieser frühe Treffer doch noch zu früh kommt. */
   private double hasty = 0.02;
   public float last;
   /** Ab wann ich Obsidian setzen, Crystals setzen und schlagen kann. */
   public int obsIn, cryIn, hitIn;
   /** Schaden vom Schlag in der Luft vor der Rüstung, 0 = ohne. Dazu wie viele Ticks die Waffe zum Aufladen braucht und wie lange mein letzter Schlag her ist. */
   public float strike;
   public double charge = 5.0;
   public int rested;
   /** So viel an Aussicht darf es kosten, dass zwischen dem ersten Pop und den letzten beiden Crystals ein Schlag kommt. */
   public double like;
   /** So viel an Aussicht ist es wert, dass ein Crystal einen Tick früher knallt. */
   public double hurry = 0.002;
   /** Was jeder Tick kostet, den der Crystal direkt nach dem Schlag in der Luft länger wartet als nötig. */
   public double brisk;
   /** Der Schlag in der Luft war gerade, und seitdem ist noch kein Crystal hochgegangen. */
   public boolean quick;
   /** Seit dem Schlag am Boden ist schon ein Totem geplatzt. Vorher bringt ein Schlag in der Luft nichts. */
   public boolean popped;
   /** So viel darf eine halbe Drehung um mich selbst höchstens kosten. */
   public double calm;
   /** Alle Crystals, die schon stehen oder gleich auftauchen: wo, und ab wann ich sie sehe. Sie sperren Plätze und Klicks, lassen sich aber auch direkt sprengen. */
   private final double[] liveX = new double[16], liveY = new double[16], liveZ = new double[16];
   private final int[] liveFrom = new int[16];
   private int lives;
   /** Es ist noch kein Crystal geknallt. */
   public boolean first;
   /** Noch kein Totem ist weg: Ein Crystal darf ihn auch nur schwächen. */
   public boolean weaken;
   /** So viel Leben, dass kein einzelner Crystal reicht. */
   public boolean heavy;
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
   private final java.util.Map<Long, Integer> refused = new java.util.HashMap<>();
   /** So viele erste Crystals werden ganz bis zum Ende durchgerechnet. */
   public int width = Integer.getInteger("methodclient.plan", 5), then = Integer.getInteger("methodclient.plan2", 4), last3 = Integer.getInteger("methodclient.plan3", 3);
   /** Reichweiten. */
   public double block = 4.5, reach = 3.0;
   /** Meine Enderperle ist unterwegs: Ab diesem Tick stehe ich dort. 0: keine. */
   public int jumpAt;
   public double jumpX, jumpY, jumpZ;
   /** Ab wann ich wieder eine Enderperle werfen kann. Über 900: Ich habe keine. */
   public int tossIn = 999;

   // ---- Ergebnis

   public final Shot[] plan = new Shot[DEEP];
   public int shots;
   public double value;
   /** Wohin ich laufen soll und wie nah heran. */
   public double goalX, goalY, goalZ, stop = Double.parseDouble(System.getProperty("methodclient.stop", "2.0"));
   public int tried;

   // ---- Innenleben

   private final Skin his = new Skin();
   private final Skin me = new Skin();
   private double hisFree, myFree, pace;
   /** Wohin ich gerade schaue, wo meine Augen sind, wo er auf dem Bildschirm steht und wie fest er bei Schlägen steht. */
   private Vec3 look = Vec3.ZERO, eye = Vec3.ZERO;
   /** Wo er in den nächsten Ticks auf meinem Bildschirm steht, und ab wann dort zu sehen ist, was der Plan für jetzt rechnet. */
   private final Vec3[] shown = new Vec3[24];
   private int behind = 1;
   private double kbRes;
   /** Ich habe schon einen Crystal in der Hand, und so weit ist mein Schlag aufgeladen. */
   private boolean held;
   private float full;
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
   private final Spot[] was = new Spot[DEEP];
   /** Es darf auch ein Crystal dabei sein, der ihn nur schwächt. */
   private boolean soft;
   private final float[] myLife = new float[DEEP], myHurt = new float[DEEP];
   private final int[] mySaves = new int[DEEP], mySafe = new int[DEEP];
   /** Der Plan vom letzten Mal, in festen Ticks. Er bleibt, solange kein anderer deutlich besser ist. */
   private final long[] oldPos = new long[2 * DEEP], oldAt = new long[2 * DEEP];
   /** Wann laut Plan Obsidian und Crystal dran sind. */
   private final long[] oldObs = new long[DEEP], oldCry = new long[DEEP];
   private final boolean[] oldHit = new boolean[2 * DEEP];
   private int olds, oldFrom;
   /** So viele Schritte hat der Plan, den die Suche nebenher gefunden hat. Er steht hinter dem eigenen. */
   private int mores;
   private final int[] trail = new int[DEEP];
   /** Bis dahin darf die Suche dauern, 0: egal. */
   private long until;
   private static final double KEEP = 0.06;
   /** Liegt der Obsidian noch nicht, dreht jeder andere Platz die Kamera noch einmal herum und kostet Zeit: So viel besser muss er dann sein. */
   private static final double STAY = Double.parseDouble(System.getProperty("methodclient.treue", "0.15"));
   /** So viel davon gilt für den Plan, der gerade vorn liegt. */
   private double firm;
   private final Spot[][] spots = new Spot[DEEP][];
   private final int[] spotN = new int[DEEP];
   private final int[][] obsAt = new int[DEEP][400], cryAt = new int[DEEP][400], ready = new int[DEEP][400];
   private final int[][] laid = new int[DEEP][3];
   /** So viel Obsidian ist dann noch da. */
   private final int[] stock = new int[DEEP], left = new int[DEEP];
   public int blocks = 64;
   /** So viele Crystals habe ich noch. */
   public int gems = 64;
   /** So viele Obsidian habe ich in diesem Ablauf schon gesetzt, so viele sollen reichen, und so viel an Aussicht kostet jeder weitere. */
   public int stones, enough = 99;
   public double stone;
   /** Beim T-Tap kommt nichts unter ihn, nur neben ihn. */
   public boolean aside;
   private final byte[][] used = new byte[DEEP][400];
   private final int[] near = new int[400];
   /** Welche ersten Plätze zuletzt wann ganz durchgerechnet wurden. Jeden Tick kommen andere dran. */
   private final java.util.Map<Long, Long> tries = new java.util.HashMap<>();
   /** Diese Plätze hat sich die gründliche Suche gerade erst angesehen. So kommt sie in jedem Tick an andere. */
   private final java.util.Map<Long, Long> seen = new java.util.HashMap<>();
   private int missed;
   /** Nur für Tests: woran die Stellen für den ersten Crystal gescheitert sind. */
   private final int[] miss = new int[11];
   private int cause;
   private static final boolean TRACE = Boolean.getBoolean("methodclient.ttaptrace");
   private final String[] broke = new String[DEEP];
   private static final String[] MISS = {"Stellen", "zu weit für mich", "noch nicht fertig", "zu wenig Schaden", "kein Blick zum Sprengen", "kein Klick", "mein Leben", "Obsidian zu weit", "Obsidian steht wer", "Crystal zu weit", "Crystal steht wer"};
   private final int[][] pick = new int[DEEP][MOST];
   private final float[][] rough = new float[DEEP][MOST];
   private final Shot[][] line = new Shot[DEEP][DEEP];
   private final int[] lines = new int[DEEP];
   private final Shot[] spare = new Shot[DEEP];
   private final Flight ghost;
   private final java.util.Map<Long, int[]> craters = new java.util.HashMap<>();
   private final java.util.Map<Long, Spot[]> after = new java.util.HashMap<>();
   private final java.util.List<double[]> holes = new java.util.ArrayList<>();
   private long time;
   /** Wohin ich beim Laufen schaue, im Bogenmaß von +x nach +z. */
   private double face;

   private final Flight dreamHis;
   private final Flight dreamOwn;
   private boolean dream;

   /** Was wäre, wenn ich ihn von dieser Stelle aus schlage? him: wie er dann ist. blast: Hier hat vorher ein Crystal einen Krater gemacht, sonst null. Alles andere muss wie für think() gesetzt sein. */
   public double imagine(Flight him, Vec3 from, double extra, Vec3 blast) {
      if (blast != null) {
         this.grid.dig(this.grid.crater(blast.x, blast.y, blast.z));
         double his = this.grid.floor(him.x - him.half, him.y + 0.02, him.z - him.half, him.x + him.half, him.y + 0.5, him.z + him.half, 4.5);
         double mine = this.grid.floor(from.x - 0.3, from.y + 0.02, from.z - 0.3, from.x + 0.3, from.y + 0.5, from.z + 0.3, 4.5);
         this.close();
         if (his < him.y - 4.0 || mine < from.y - 4.0) {
            return 0.0;
         }

         him = this.body().from(him).at(him.x, his, him.z);
         from = new Vec3(from.x, mine, from.z);
      }

      this.picture(him, from, extra);
      if (blast != null) {
         this.holes.add(new double[]{Inv.now() + 99.0, blast.x, blast.y, blast.z});
      }

      try {
         return this.think() ? this.worth() : 0.0;
      } finally {
         this.dream = false;
      }
   }

   private void picture(Flight him, Vec3 from, double extra) {
      double dx = from.x - him.x, dz = from.z - him.z, l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
      this.dreamHis.from(him).hit(dx, dz, extra, (float)Math.toDegrees(Math.atan2(dx, -dz)), Spots.kbRes(this.enemy), true);
      Flight m = this.dreamOwn.from(this.self()).at(from.x, from.y, from.z);
      m.vx = -dx / l * 0.09;
      m.vz = -dz / l * 0.09;
      m.vy = Flight.REST;
      m.ground = true;
      m.run = false;
      this.reset();
      this.dream = true;
   }

   /** Einer, der auf dem zweiten Kern üben darf. */
   public static Planner coach() {
      return new Planner(new Grid());
   }

   /** Rechnet er noch? Dann nichts an ihm ändern. */
   public boolean busy() {
      return this.job != null && !this.job.isDone();
   }

   /** Sofort aufhören, der zweite Kern wird gebraucht. */
   public void halt() {
      this.halt = true;
   }

   /** Rechnet nebenher einen gedachten Schlag durch. Das Ergebnis ist egal: Java macht den Code dabei schon schnell. Alles muss wie für imagine() gesetzt sein. */
   public void train(Flight him, Vec3 from, double extra) {
      this.picture(him, from, extra);
      this.read(Inv.now());
      this.halt = false;
      this.job = POOL.submit(() -> {
         this.until = nano() + 200000000L;

         try {
            this.grid.next();
            this.fresh();
            this.base(this.time);
            this.open();
            this.take(this.all(this.width * 2));
         } catch (RuntimeException e) {
            methodclient.MethodClient.LOG.error("T-Tap: Aufwärmen ging schief", e);
         } finally {
            this.until = 0L;
            this.dream = false;
            this.close();
         }
      });
   }

   public Planner() {
      this(Grid.MAIN);
   }

   private Planner(Grid grid) {
      this.grid = grid;
      this.ghost = this.body();
      this.dreamHis = this.body();
      this.dreamOwn = this.body();

      for (int i = 0; i < DEEP; i++) {
         this.plan[i] = new Shot();
         this.spare[i] = new Shot();
         this.rest[i] = new Shot();

         for (int k = 0; k <= N; k++) {
            this.foe[i][k] = this.body();
            this.own[i][k] = this.body();
         }

         for (int k = 0; k < DEEP; k++) {
            this.line[i][k] = new Shot();
         }
      }
   }

   private Flight body() {
      Flight f = new Flight();
      f.grid = this.grid;
      return f;
   }

   public void reset() {
      this.cap = 0L;
      this.slid = 0;
      this.holes.clear();
      this.shots = 0;
      this.value = 0.0;
      this.avoid.clear();
      this.refused.clear();
      this.tries.clear();
      this.seen.clear();
      this.olds = 0;
      this.oldFrom = 0;
      this.mores = 0;
      this.patient = this.brief = false;
      this.jumpAt = 0;
      this.tossIn = 999;
      this.time = -1L;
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

   /** Hier ging es gerade nicht: für so viele Ticks woanders suchen. Klappt es an derselben Stelle immer wieder nicht, dann viel länger. */
   public void avoid(BlockPos p, int ticks) {
      int n = this.refused.merge(p.asLong(), 1, Integer::sum);
      this.avoid.put(p.asLong(), Inv.now() + (n < 3 ? ticks : Math.min(80, ticks << Math.min(8, 2 * n - 4))));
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
      Spots.shove(k[0], k[1], k[2], this.myProt <= this.brave);
      this.holes.add(new double[]{now + Spots.lag(), c.x, c.y, c.z});
      if (Spots.lag() <= 1) {
         // Ohne Ping schiebt es mich schon im nächsten Tick
         Flight n = this.own[0][1];
         double ix = n.ix, iz = n.iz;
         n.from(this.self());
         n.ix = ix;
         n.iz = iz;
         n.step();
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
      Flight m = this.body();
      m.run = mc.player.isSprinting();
      m.keys = Math.toRadians(this.keys);
      m.steady = this.steady;
      Vec3 p = mc.player.position(), v = mc.player.getDeltaMovement();
      m.at(p.x, p.y, p.z);
      m.vx = v.x;
      m.vy = v.y;
      m.vz = v.z;
      m.ground = mc.player.onGround();
      // Dann springe ich schon im nächsten Tick
      m.stuck = mc.player.horizontalCollision;
      m.half = mc.player.getBbWidth() / 2.0;
      m.tall = mc.player.getBbHeight();
      m.eye = mc.player.getEyeHeight();
      m.up = mc.player.getAttributeValue(Attributes.STEP_HEIGHT);
      m.gravity = mc.player.getAttributeValue(Attributes.GRAVITY);
      m.floats = Dmg.level(mc.player, MobEffects.SLOW_FALLING) > 0;
      m.jump = mc.player.getAttributeValue(Attributes.JUMP_STRENGTH);
      return m.mind(Spots.mine());
   }

   /** Fehlt am Ende noch ein Totem, gleich noch einmal gründlicher. */
   public boolean weigh() {
      boolean ok = this.think(false);
      return this.worth() < this.goal - 0.6 ? this.think(true) : ok;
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

   /** So sehe ich ihn laut Rechnung in so vielen Ticks. */
   public net.minecraft.world.phys.AABB seen(int k) {
      Flight f = this.view(0, Math.max(0, Math.min(N, k)));
      return new net.minecraft.world.phys.AABB(f.x - f.half, f.y, f.z - f.half, f.x + f.half, f.y + f.tall, f.z + f.half);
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
      long now = Inv.now(), t0 = nano();
      if (!this.dream) {
         if (this.time != now) {
            this.mores = 0;
            this.spent = 0L;
         }

         this.fetch();
         // Der Rest kommt vom zweiten Kern, sonst ruckelt es im wichtigsten Moment
         this.cap = HELP && TAKT > 0L ? t0 + Math.max(TAKT / 4L, TAKT - this.spent) : 0L;
      }

      this.read(now);
      this.fresh();
      this.base(now);
      this.open();
      // Am Anfang gründlicher, danach reicht es, den Plan nachzurechnen und ein paar andere Plätze zu prüfen
      double v = this.all(this.olds == 0 ? this.width * 2 : this.width);

      if (MESS && !this.dream && v < Math.min(this.goal, 3) - 0.6) {
         this.mess(v);
      } else if (more && LONG > 0 && !HELP && v < Math.min(this.goal, 3) - 0.6) {
         v = this.deeper(v, LONG);
      }

      this.take(v);
      if (!this.dream) {
         Shot q = this.shots > 0 && !this.plan[0].hit ? this.plan[0] : null;
         if (q == null || q.spot.live < 0 || this.oldFrom >= this.olds || this.oldHit[this.oldFrom] || this.oldPos[this.oldFrom] != q.spot.pos().asLong()) {
            this.slid = 0;
         } else if (q.at > this.time(this.oldFrom)) {
            this.slid++;
         }
      }

      this.olds = this.shots;
      this.oldFrom = 0;

      for (int i = 0; i < this.shots; i++) {
         this.old(i, this.plan[i]);
      }

      this.patient = LATE && !this.dream && this.shots > 0 && this.later(v, this.scant() ? 1 : 1 + SPARE + Spots.shaky(), this.scant() ? 0.12 : 0.02);
      this.brief = this.patient || BRIEF && LATE && !this.dream && this.shots > 0 && this.untold() && !this.sinks() && this.later(v, 1, 0.002);
      this.close();
      this.cap = 0L;
      if (!this.dream) {
         this.spent += nano() - t0;
      }

      return this.shots > 0;
   }

   /** So lange darf die Suche in jedem Tick im Spiel selbst dauern, in Nanosekunden. */
   private static final long TAKT = (long)(Double.parseDouble(System.getProperty("methodclient.takt", "6")) * 1.0E6);
   private long cap, spent;
   /** So oft hintereinander wurde das Sprengen schon aufgeschoben. */
   private int slid;

   /** Liest ein, wie es gerade steht: er, ich, der Ping und was gleich noch ankommt. */
   private void read(long now) {
      this.lag = Spots.lag();
      this.reserve = Learn.reserve();
      this.ground = this.land ? GROUND : 24;
      this.his.read(this.enemy);
      this.me.read(mc.player);
      this.human = Spots.human(this.enemy);
      this.hisFree = 1.0 - Compat.clamp(this.enemy.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
      this.myFree = 1.0 - Compat.clamp(mc.player.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
      this.pace = mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / (mc.player.isSprinting() ? 1.3 : 1.0);
      this.look = Rot.look();
      this.told = Rot.told();
      this.eye = mc.player.getEyePosition();
      this.behind = Math.min(this.shown.length, Spots.behind(this.enemy));
      this.shown[0] = this.enemy.position();

      for (int m = 1; m < this.behind; m++) {
         this.shown[m] = Spots.shown(this.enemy, m);
      }

      this.kbRes = Spots.kbRes(this.enemy);
      this.held = mc.player.getMainHandItem().is(net.minecraft.world.item.Items.END_CRYSTAL);
      this.full = mc.player.getAttackStrengthScale(0.5F);
      this.holes.removeIf(k -> k[0] <= now);
      this.avoid.values().removeIf(t -> t <= now);
      this.time = now;
   }

   // ---- Er steht unter einer Decke oder im Loch: erst einmal Platz machen

   /** So viel ist ihm hier beim Hochfliegen im Weg: die Decke gleich über ihm und die Wände dicht neben ihm. */
   private double cramped(double x, double y, double z) {
      int fx = Mth.floor(x), fy = Mth.floor(y + 0.01), fz = Mth.floor(z);
      double v = 0.0;

      for (int a = fx - 2; a <= fx + 2; a++) {
         for (int c = fz - 2; c <= fz + 2; c++) {
            double far = Math.hypot(a + 0.5 - x, c + 0.5 - z);

            for (int h = 0; h < 4 && far < 2.6; h++) {
               if ((this.grid.mark(a, fy + h, c) & Grid.AIR) == 0) {
                  v += (far < 1.3 ? 1.5 : 1.0) * (h == 3 ? 0.5 : 1.0);
               }
            }
         }
      }

      return v;
   }

   /**
    * Kein Schlag hebt ihn hoch, weil eine Decke oder Wände im Weg sind: Welche Crystals sprengen davon am meisten weg?
    * only: nur diese Stelle, und gleich als Plan. Sonst die besten, höchstens so viele. Alles muss wie für think() gesetzt sein.
    */
   public java.util.List<Shot> clear(BlockPos only, int most) {
      long now = Inv.now();
      this.dream = false;
      this.read(now);
      this.fresh();
      this.base(now);
      this.open();
      java.util.Arrays.fill(this.ready[0], 0, this.spotN[0], -1);
      java.util.List<Shot> out = new java.util.ArrayList<>();

      try {
         Flight h = this.foe[0][0];
         double hit = this.reach - 0.07;

         for (int i = 0; i < this.spotN[0]; i++) {
            Spot s = this.spots[0][i];
            double far = Math.hypot(s.cx - h.x, s.cz - h.z);
            if (only != null ? !s.is(only) : far > 4.0 || Math.abs(s.cy - h.y) > 4.0) {
               continue;
            }

            int t = this.ready(0, i);
            if (t > 14) {
               continue;
            }

            Flight m = this.own(0, t), e = this.foe(0, t);
            int add = this.grid.dug();
            if (!s.lies) {
               this.grid.add(s.pos());
            }

            try {
               if (this.boxFar(m, s) > hit * hit || !this.sight(0, t, m, s) || !this.clicks(0, i, s)) {
                  continue;
               }

               Shot q = new Shot();
               float blow = this.me.raw(m.far(s.cx, s.cy, s.cz), m.seen(s.cx, s.cy, s.cz));
               q.mine = this.me.reduce(t >= this.myProt - this.brave ? blow : Math.max(0.0F, blow - this.myLast));
               if (this.mine0 >= 0.0F && q.mine > this.mine0 - 2.0F && this.saves <= 0) {
                  continue;
               }

               q.spot = s;
               q.obs = this.obsAt[0][i];
               q.cry = this.cryAt[0][i];
               q.at = t;
               q.raw = this.his.raw(e.far(s.cx, s.cy, s.cz), e.seen(s.cx, s.cy, s.cz));
               q.dmg = this.his.reduce(t >= this.protAt[0] - this.brave ? q.raw : Math.max(0.0F, q.raw - this.last));
               q.need = this.need(0, t);
               q.sure = this.chance(q.dmg, q.need, t);
               q.soft = q.sure < 0.5;
               q.at(e, m);
               q.won = 3.0 - far - 0.1 * t - 0.15 * q.mine + (s.lies ? 0.5 : 0.0);
               out.add(q);
            } finally {
               this.grid.fill(add);
            }
         }

         if (only != null) {
            if (!out.isEmpty()) {
               this.plan[0].set(out.get(0));
               this.shots = 1;
               this.olds = 0;
               this.patient = this.brief = false;
            }

            return out;
         }

         out.sort((a, b) -> Double.compare(b.won, a.won));
         double full = this.cramped(h.x, h.y, h.z);

         for (int i = 0; i < out.size(); i++) {
            Shot q = out.get(i);
            Spot s = q.spot;
            // Den Krater nur für die nächsten ausrechnen, das dauert
            double free = 0.0;
            if (i < 14) {
               int dug = this.grid.dug();
               if (!s.lies) {
                  this.grid.add(s.pos());
               }

               this.grid.dig(this.grid.crater(s.cx, s.cy, s.cz));
               free = full - this.cramped(h.x, h.y, h.z);
               this.grid.fill(dug);
            }

            q.won = free < 2.0 ? -1.0 : free - 0.3 * q.mine - 0.15 * q.at;
         }

         out.removeIf(q -> q.won < 0.0);
         out.sort((a, b) -> Double.compare(b.won, a.won));
         return out.size() > most ? new java.util.ArrayList<>(out.subList(0, most)) : out;
      } finally {
         this.close();
      }
   }

   private static final boolean LATE = !Boolean.getBoolean("methodclient.frueh");
   /** So viele Ticks Luft sollen beim späten Setzen noch bleiben, falls ein Klick nicht gleich klappt. Schwankt der Ping, etwas mehr. */
   private static final int SPARE = Integer.getInteger("methodclient.luft", 1);
   /**
    * Der Block oder Crystal, der jetzt dran wäre, kann noch warten: Einen Tick später klappt alles genauso.
    * Je später er steht, desto länger kann ich noch rechnen, und desto weniger kann er dagegen tun.
    */
   public boolean patient;
   /** Einen einzigen Tick kann er noch warten. Der reicht, damit auch der Server meinen neuen Blick kennt. */
   public boolean brief;

   private static final boolean BRIEF = !Boolean.getBoolean("methodclient.ohnekurz");

   /** Landet er gleich? Dann zählt jeder Tick. */
   private boolean sinks() {
      for (int k = 0; k <= 4; k++) {
         if (this.view(0, k).ground) {
            return true;
         }
      }

      return false;
   }

   /** Kennt der Server den Blick auf die Stelle, die jetzt dran ist, noch nicht? */
   private boolean untold() {
      Shot s = this.plan[0], n = this.shots > 1 ? this.plan[1] : null;
      Shot due = !s.hit && (s.obs == 0 || s.obs < 0 && s.cry == 0) ? s : !s.hit && s.obs < 0 && s.cry < 0 && n != null && !n.hit && n.obs == 0 && n.obs < s.at ? n : null;
      return due != null && this.jumpAt <= 0 && this.turn(due.spot, this.told, this.block) > 0;
   }

   /** by: so viele Ticks später. slack: So viel schlechter darf es dadurch werden. */
   private boolean later(double v, int by, double slack) {
      Shot s = this.plan[0], n = this.shots > 1 ? this.plan[1] : null;
      int due = s.hit ? -1 : s.obs >= 0 ? s.obs : s.cry >= 0 ? s.cry : n != null && !n.hit && n.obs >= 0 && n.obs < s.at ? n.obs : -1;
      if (due != 0) {
         return false;
      }

      // Denselben Plan noch einmal, aber setzen geht erst später
      int o = this.obs0[0], c = this.cry0[0];
      double got = 0.0;
      boolean scant = this.scant();
      if (s.obs < 0 && s.cry < 0 && s.at <= by) {
         // Sein Crystal steht schon: Mit jedem Warten käme auch das Sprengen einen Tick später
         return false;
      }

      this.obs0[0] = Math.max(o, by);
      this.cry0[0] = Math.max(c, by);
      java.util.Arrays.fill(this.ready[0], 0, this.spotN[0], -1);
      this.trail[0] = 0;
      this.soft = s.soft;

      for (int i = 0; i < this.spotN[0]; i++) {
         if (this.spots[0][i].is(s.spot.pos())) {
            int r = this.ready(0, i);
            if (r <= s.at || scant && r < N) {
               got = this.shoot(0, Math.min(this.goal, 3), i, Math.max(r, s.at), 0.0);
            }

            break;
         }
      }

      this.soft = false;
      this.obs0[0] = o;
      this.cry0[0] = c;
      return got > v - slack;
   }

   /** So viele Ticks nach dem Schlag darf der erste Obsidian warten, solange im Plan noch etwas fehlt. */
   private static final int HOLD = Integer.getInteger("methodclient.warten", 2);

   /**
    * Fehlt dem Plan gleich nach dem Schlag noch ein Totem oder der Schlag in der Luft? Dann erst weiterrechnen und dann bauen:
    * Bis der Schlag in der Luft zählt, ist noch Zeit. Wer mit einem halben Plan anfängt, muss meistens umbauen und braucht einen Obsidian mehr.
    */
   private boolean scant() {
      if (!HELP || this.popped || this.goal < 3 || this.like <= 0.0 || this.strike <= 0.0F || this.prot < this.gap - HOLD) {
         return false;
      }

      boolean hit = false;
      double pops = 0.0;

      for (int i = 0; i < this.shots; i++) {
         hit |= this.plan[i].hit;
         pops += this.plan[i].hit || this.plan[i].soft ? 0.0 : this.plan[i].sure;
      }

      return !hit || pops < 2.55;
   }

   /** Merkt sich diesen Schritt an der Stelle, in festen Ticks. */
   private void old(int i, Shot q) {
      this.oldHit[i] = q.hit;
      this.oldAt[i] = this.time + q.at;
      this.oldPos[i] = q.hit ? 0L : q.spot.pos().asLong();
      this.oldObs[i] = q.hit || q.obs < 0 ? Long.MAX_VALUE : this.time + q.obs;
      this.oldCry[i] = q.hit || q.cry < 0 ? Long.MAX_VALUE : this.time + q.cry;
   }

   /** War dieser Platz laut Plan genau jetzt dran? */
   private boolean due(int l, Spot s, long[] when) {
      int i = this.oldFrom;
      return l == 0 && i < this.olds && !this.oldHit[i] && this.oldPos[i] == BlockPos.asLong(s.x, s.y, s.z) && when[i] <= this.time;
   }

   /** Alles vom letzten Mal weg, und die Krater, die gleich da sind, schon wegdenken. */
   private void fresh() {
      this.tried = 0;
      this.missed = 0;
      java.util.Arrays.fill(this.miss, 0);
      java.util.Arrays.fill(this.broke, null);
      this.shots = 0;
      this.value = 0.0;
      this.craters.clear();
      this.after.clear();

      for (double[] h : this.holes) {
         this.grid.dig(this.grid.crater(h[1], h[2], h[3]));
      }

      if (this.grid == Grid.MAIN && this.grid.dug() > 0) {
         // An dem, was der Knall gerade wegsprengt, bleibt er nicht mehr hängen
         Spots.afresh(this.enemy);
      }
   }

   /** Wie es gerade steht: der Anfang für die Suche. */
   private void open() {
      this.gap = Pace.gap();
      this.brave = Pace.brave();
      this.hasty = Pace.early(10, this.gap - 1);
      this.soon = Math.max(this.brave, this.gap - Pace.likely());
      for (int k = 0; k < this.past.length; k++) {
         this.past[k] = Pace.over(k);
      }

      this.protAt[0] = this.prot;
      this.lastRaw[0] = this.last;
      this.life[0] = this.health;
      this.heavy = this.weaken && this.goal > 1 && this.health > this.his.reduce(this.his.raw(0.7, 1.0)) - 0.3F;
      this.popAt[0] = -1000;
      this.obs0[0] = Math.max(this.obsIn, this.jumpAt);
      this.cry0[0] = Math.max(this.cryIn, this.jumpAt);
      this.start[0] = 0;
      this.pre[0] = -1;
      this.struck[0] = false;
      this.gone[0] = 999;
      this.wasFrom[0] = 999;
      this.myLife[0] = this.mine0;
      this.mySaves[0] = this.saves;
      this.mySafe[0] = Math.max(0, this.myProt - this.brave);
      this.myHurt[0] = this.myLast;
      this.trail[0] = this.oldFrom < this.olds ? this.oldFrom : -1;
      this.laid[0][0] = this.laid[0][1] = this.laid[0][2] = -1;
      this.stock[0] = this.blocks;
      this.left[0] = this.gems;
      this.scan(0);
   }

   /** Der beste Plan. Reicht einer allein nicht, darf vorher einer kommen, der ihn nur schwächt. */
   private double all(int wide) {
      double v = this.stages(Math.min(this.goal, 3), wide, 0.0);
      // Einer, der ihn nur schwächt, fehlt am Ende für einen Pop: nur, wenn ich noch einen übrig habe oder es anders gar nicht reicht
      if (v < 0.9 && (this.first || this.weaken) && this.goal > 1 && (this.heavy || this.gems > this.goal)) {
         for (int i = 0; i < this.lines[0]; i++) {
            this.spare[i].set(this.line[0][i]);
         }

         int n = this.lines[0];
         this.soft = true;
         this.trail[0] = this.oldFrom < this.olds ? this.oldFrom : -1;
         double w = this.search(0, Math.min(this.goal, 3), Math.max(this.width, wide / 2), 0.0);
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

      return v;
   }

   /** Nur Pläne, die mit so vielen Obsidian auskommen, wie es sein sollen. */
   private boolean strict;

   /** Erst nur nach Plänen suchen, die mit so vielen Obsidian auskommen, wie es sein sollen: Davon gibt es viel weniger, also kommt die Suche viel weiter. Erst wenn das nicht für alle reicht, darf es einer mehr sein. */
   private double stages(int left, int wide, double floor) {
      if (!STRICT || this.stone <= 0.0 || left < 2) {
         return this.search(0, left, wide, floor);
      }

      long until = this.until, cap = this.cap, now = nano();
      int most = this.most, tried = this.tried;
      if (until != 0L) {
         this.until = now + (until - now) * 7L / 10L;
         this.most = tried + (most - tried) * 7 / 10;
      }

      if (cap != 0L) {
         this.cap = now + (cap - now) * 7L / 10L;
      }

      this.strict = true;
      double v = this.search(0, left, wide, floor);
      this.strict = false;
      this.until = until;
      this.most = most;
      this.cap = cap;
      // Fehlt darin nichts, wird auch mit einem mehr nichts besser
      if (v > floor && this.whole(left) || until != 0L && this.halt) {
         return v;
      }

      int n = this.lines[0];

      for (int i = 0; i < n; i++) {
         this.spare[i].set(this.line[0][i]);
      }

      this.missed = 0;
      double w = this.search(0, left, wide, Math.max(floor, v > floor ? v + this.firm : v));
      if (w > v) {
         return w;
      }

      for (int i = 0; i < n; i++) {
         this.line[0][i].set(this.spare[i]);
      }

      this.lines[0] = n;
      return v;
   }

   private final Shot[] rest = new Shot[DEEP];
   private static final boolean WIDE = !Boolean.getBoolean("methodclient.schmal");

   /** Fehlt dem Plan noch etwas und ist noch Zeit, kommen auch die Stellen dran, die auf den ersten Blick schlechter aussehen. */
   private double wider(double v) {
      int left = Math.min(this.goal, 3), a = this.then, b = this.last3, wide = 40;

      for (int k = 0; k < 2 && WIDE && left > 1 && !this.halt && (!this.whole(left) || !this.swift(this.line[0], this.lines[0])) && this.until - nano() > 5000000L; k++) {
         wide *= 3;
         this.then *= 2;
         this.last3 *= 2;
         int n = this.lines[0];

         for (int i = 0; i < n; i++) {
            this.rest[i].set(this.line[0][i]);
         }

         this.missed = 0;
         // Fehlt nur Tempo, soll dafür kein Obsidian mehr draufgehen
         boolean only = STRICT && this.stone > 0.0 && this.whole(left);
         this.strict = only;
         double w = only ? this.search(0, left, wide, v) : this.stages(left, wide, v);
         this.strict = false;
         if (w > v) {
            v = w;
         } else {
            for (int i = 0; i < n; i++) {
               this.line[0][i].set(this.rest[i]);
            }

            this.lines[0] = n;
         }
      }

      this.then = a;
      this.last3 = b;
      return v;
   }

   private static final boolean STRICT = !Boolean.getBoolean("methodclient.locker");

   /** Fehlt in dem gefundenen Plan nichts: alle Totems, der Schlag in der Luft, und kein Obsidian zu viel? */
   private boolean whole(int left) {
      boolean hit = this.like <= 0.0 || this.strike <= 0.0F || left < (this.popped ? 2 : 3);
      int more = this.stones;
      double pops = 0.0;

      for (int i = 0; i < this.lines[0]; i++) {
         Shot q = this.line[0][i];
         hit |= q.hit;
         more += q.obs >= 0 ? 1 : 0;
         pops += q.hit || q.soft ? 0.0 : q.sure;
      }

      return hit && more <= this.enough && pops > left - 0.45;
   }

   /** So viele Totems platzen mit diesem Plan im Schnitt, ohne den Zuschlag für einen Schlag in der Luft und für Tempo. */
   /** So viele Crystals zünden in diesem Plan. */
   public int crystals() {
      int n = 0;

      for (int i = 0; i < this.shots; i++) {
         n += this.plan[i].hit ? 0 : 1;
      }

      return n;
   }

   public double worth() {
      double v = this.value;

      for (int i = 0; i < this.shots; i++) {
         v += (this.plan[i].hit ? 0.0 : (this.hurry - 0.002) * this.plan[i].at) + this.plan[i].bend;
      }

      return v;
   }

   /** In diesem Plan fehlt nichts mehr. Sonst findet die Suche nebenher gleich vielleicht noch einen ganz anderen. */
   public boolean sound;

   /** Der beste Plan aus der Suche wird der Plan. */
   private void take(double v) {
      this.value = v;
      this.shots = v > 0.0 ? this.lines[0] : 0;
      this.sound = this.shots > 0 && this.whole(Math.min(this.goal, 3));

      for (int i = 0; i < this.shots; i++) {
         this.plan[i].set(this.line[0][i]);
      }
   }

   private void close() {
      this.grid.fill(0);
   }

   // ---- Nebenher auf einem zweiten Kern viel gründlicher suchen

   /** Hat der Rechner nur einen Kern, bliebe dem Spiel sonst zu wenig. */
   private static final boolean HELP = !Boolean.getBoolean("methodclient.allein") && Runtime.getRuntime().availableProcessors() > 1;
   /** Nur für Tests: Dort vergeht die Zeit viel schneller, darum bis zum Ende warten statt nach einem Tick abzubrechen. */
   private static final boolean WAIT = Boolean.getBoolean("methodclient.wait");
   /** Nur im Test: Der Zeitraffer lässt der Suche nebenher sonst kaum Zeit. So bekommt sie, was sie in einem echten Tick hätte, auch wenn sich mehrere Spiele den Rechner teilen. */
   private static final boolean FAIR = Boolean.getBoolean("methodclient.fair");
   private static final java.lang.management.ThreadMXBean CPU = FAIR ? java.lang.management.ManagementFactory.getThreadMXBean() : null;

   private static long nano() {
      return FAIR ? CPU.getCurrentThreadCpuTime() : System.nanoTime();
   }

   /** So viele Pläne darf sie pro Tick höchstens prüfen, und so viele Millisekunden darf das dauern. */
   private static final int NODES = Integer.getInteger("methodclient.mehr", 1500);
   private static final int WHILE = 42;
   /** So viele Kerne suchen nebenher, jeder an anderen Stellen. Die Hälfte vom Rechner bleibt für das Spiel frei. */
   private static final int HELPERS = Integer.getInteger("methodclient.helfer", Math.max(1, Math.min(3, Runtime.getRuntime().availableProcessors() / 2 - 1)));
   private static final Worker POOL = new Worker("Method-Plan", Thread.MIN_PRIORITY, HELPERS);
   private Planner[] back;
   private java.util.concurrent.Future<?>[] jobs;
   private java.util.concurrent.Future<?> job;
   /** Dieser hier probiert nur jede wievielte Stelle, und ab welchem Schritt. Nach einem Schlag als erstem Schritt teilen sie sich, was danach kommt. */
   private int part, parts = 1, split;
   private volatile boolean halt;
   private int most = Integer.MAX_VALUE;
   /** Lohnt sich nach der Suche auch noch die nach einem Wurf? Und was dabei herauskam. */
   public boolean pearl;
   private Toss found, hint;
   private long hintAt = -1L;

   /** Lohnt es sich, bis zum nächsten Tick nebenher weiterzusuchen? */
   public boolean eager() {
      return HELP && this.time == Inv.now() && this.oldFrom == 0 && this.jobs == null && (this.worth() < Math.min(this.goal, 3) - 0.08 || !this.neat() || !this.swift(this.plan, this.shots));
   }

   /** Läuft der Plan genau so, wie er soll: mit dem Schlag in der Luft und ohne einen Obsidian zu viel? */
   private boolean neat() {
      boolean hit = this.like <= 0.0 || this.strike <= 0.0F || Math.min(this.goal, 3) < (this.popped ? 2 : 3);
      int more = this.stones;

      for (int i = 0; i < this.shots; i++) {
         hit |= this.plan[i].hit;
         more += this.plan[i].obs >= 0 ? 1 : 0;
      }

      return hit && (this.stone <= 0.0 || more <= this.enough);
   }

   /** Sucht bis zum nächsten Tick nebenher weiter. Erst aufrufen, wenn für diesen Tick alles getan ist. */
   public void more() {
      if (this.back == null) {
         this.back = new Planner[HELPERS];

         for (int i = 0; i < HELPERS; i++) {
            this.back[i] = new Planner(new Grid());
            this.back[i].part = i;
            this.back[i].parts = HELPERS;
         }
      }

      this.jobs = new java.util.concurrent.Future<?>[HELPERS];

      for (int i = 0; i < HELPERS; i++) {
         this.back[i].like(this);
         this.jobs[i] = POOL.submit(this.back[i]::dig);
      }
   }

   /** Ist diese Stelle meine? Immer dieselben, dann weiß jeder, was er schon probiert hat. */
   private boolean mine(Spot s) {
      return this.parts < 2 || (int)((s.pos().asLong() * -7046029254386353131L >>> 33) % this.parts) == this.part;
   }

   /** Holt, was die Suche nebenher gefunden hat. Ist es klar besser, rechnet think() es mit dem neuen Stand noch einmal genau nach. */
   private void fetch() {
      if (this.jobs == null) {
         return;
      }

      long end = nano() + 4000000L;

      for (Planner b : this.back) {
         b.halt |= !WAIT && !FAIR;
      }

      Planner best = null;
      boolean all = true;

      for (int i = 0; i < this.jobs.length; i++) {
         Planner b = this.back[i];
         if (this.jobs[i] == null) {
            continue;
         }

         try {
            if (WAIT || FAIR) {
               this.jobs[i].get();
            } else {
               this.jobs[i].get(Math.max(0L, end - nano()), java.util.concurrent.TimeUnit.NANOSECONDS);
            }
         } catch (java.util.concurrent.TimeoutException e) {
            all = false;
            continue;
         } catch (Exception e) {
            b.shots = 0;
            methodclient.MethodClient.LOG.error("T-Tap: Suche nebenher ging schief", e);
         }

         this.jobs[i] = null;
         if (TRACE) {
            methodclient.MethodClient.LOG.info("[Auto T-Tap] Nebenher {} geprüft, {} nicht, in {} ms", b.tried, b.missed, b.spent / 100000L / 10.0);
         }

         if (b.time == this.time) {
            if (b.found != null) {
               this.hint = b.found;
               this.hintAt = Inv.now();
            }

            if (b.shots > 0 && (best == null || b.value > best.value)) {
               best = b;
            }
         }
      }

      if (all) {
         this.jobs = null;
      }

      if (best != null && best.value > this.value + 0.03) {
         this.mores = best.shots;

         for (int i = 0; i < best.shots; i++) {
            Shot q = best.plan[i];
            this.oldHit[DEEP + i] = q.hit;
            this.oldAt[DEEP + i] = best.time + q.at;
            this.oldPos[DEEP + i] = q.hit ? 0L : q.spot.pos().asLong();
         }
      }
   }

   /** Läuft auf dem zweiten Kern. Hier darf nichts mehr aus dem Spiel gelesen werden außer Blöcken. */
   private void dig() {
      long t0 = nano();
      this.until = nano() + (WAIT ? 60000 : WHILE) * 1000000L;

      try {
         this.grid.next();
         this.fresh();
         this.open();
         this.take(this.wider(this.all(40)));
      } finally {
         this.until = 0L;
         this.close();
      }

      this.spent = nano() - t0;
      if (this.part == 0 && this.pearl && this.tossIn <= 1 && !this.halt && this.worth() < Math.min(this.goal, 3) - 0.4) {
         this.found = this.toss(1, false, null, WAIT ? 60000 : 30);
      }
   }

   /** Nur im Test: Dort ist der Rechner überlastet, die Zeit zählt nicht. */
   public static boolean waits() {
      return WAIT;
   }

   /** Sucht gerade ein zweiter Kern nach Würfen? Dann muss es das Spiel nicht selbst tun. */
   public static boolean helped() {
      return HELP;
   }

   /** Der Wurf, den die Suche nebenher gerade gefunden hat. null: keiner. */
   public Toss hint() {
      return this.hintAt == Inv.now() ? this.hint : null;
   }

   /** Übernimmt alles, womit der andere gerade rechnet. */
   private void like(Planner o) {
      if (this.enemy != o.enemy || o.time - this.time > 20L) {
         this.seen.clear();
      }

      this.enemy = o.enemy;
      this.goal = o.goal;
      this.health = o.health;
      this.prot = o.prot;
      this.last = o.last;
      this.obsIn = o.obsIn;
      this.cryIn = o.cryIn;
      this.hitIn = o.hitIn;
      this.strike = o.strike;
      this.charge = o.charge;
      this.rested = o.rested;
      this.like = o.like;
      this.hurry = o.hurry;
      this.brisk = o.brisk;
      this.quick = o.quick;
      this.calm = o.calm;
      this.popped = o.popped;
      this.lives = o.lives;
      System.arraycopy(o.liveX, 0, this.liveX, 0, o.lives);
      System.arraycopy(o.liveY, 0, this.liveY, 0, o.lives);
      System.arraycopy(o.liveZ, 0, this.liveZ, 0, o.lives);
      System.arraycopy(o.liveFrom, 0, this.liveFrom, 0, o.lives);
      this.first = o.first;
      this.weaken = o.weaken;
      this.walk = o.walk;
      this.land = o.land;
      this.mine0 = o.mine0;
      this.saves = o.saves;
      this.myProt = o.myProt;
      this.myLast = o.myLast;

      for (int i = 0; i < 2; i++) {
         this.gapObs[i] = o.gapObs[i];
         this.gapCry[i] = o.gapCry[i];
         this.gapBlow[i] = o.gapBlow[i];
      }

      this.avoid.clear();
      this.avoid.putAll(o.avoid);
      this.blocks = o.blocks;
      this.gems = o.gems;
      this.stones = o.stones;
      this.enough = o.enough;
      this.stone = o.stone;
      this.aside = o.aside;
      this.block = o.block;
      this.reach = o.reach;
      this.stop = o.stop;
      this.tossIn = o.tossIn;
      this.jumpAt = o.jumpAt;
      this.jumpX = o.jumpX;
      this.jumpY = o.jumpY;
      this.jumpZ = o.jumpZ;
      this.his.set(o.his);
      this.me.set(o.me);
      this.hisFree = o.hisFree;
      this.myFree = o.myFree;
      this.pace = o.pace;
      this.human = o.human;
      this.lag = o.lag;
      this.reserve = o.reserve;
      this.ground = o.ground;
      this.look = o.look;
      this.told = o.told;
      this.aims = o.aims;
      this.sure = o.sure;
      this.eye = o.eye;
      this.behind = o.behind;
      System.arraycopy(o.shown, 0, this.shown, 0, this.shown.length);
      this.kbRes = o.kbRes;
      this.held = o.held;
      this.full = o.full;
      this.face = o.face;
      this.holes.clear();
      this.holes.addAll(o.holes);

      for (int k = 0; k <= N; k++) {
         this.foe[0][k].from(o.foe[0][k]);
         this.own[0][k].from(o.own[0][k]);
      }

      this.foeFrom[0] = o.foeFrom[0];
      this.foeUp[0] = o.foeUp[0];
      this.ownFrom[0] = o.ownFrom[0];
      this.ownUp[0] = o.ownUp[0];
      this.down[0] = o.down[0];
      this.end[0] = o.end[0];
      this.olds = o.olds;
      this.oldFrom = o.oldFrom;
      this.slid = o.slid;
      this.mores = 0;
      System.arraycopy(o.oldPos, 0, this.oldPos, 0, DEEP);
      System.arraycopy(o.oldAt, 0, this.oldAt, 0, DEEP);
      System.arraycopy(o.oldObs, 0, this.oldObs, 0, DEEP);
      System.arraycopy(o.oldCry, 0, this.oldCry, 0, DEEP);
      System.arraycopy(o.oldHit, 0, this.oldHit, 0, DEEP);
      this.time = o.time;
      this.shots = 0;
      this.value = 0.0;
      this.pearl = o.pearl;
      this.found = null;
      this.then = 16;
      this.last3 = 10;
      this.most = NODES;
      this.halt = false;
   }

   private static final boolean MESS = Boolean.getBoolean("methodclient.mess");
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
      long c = this.cap;
      this.cap = 0L;
      double w = this.deeper(v, 100000);
      this.cap = c;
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

      this.until = nano() + most * 1000000L;
      this.then = 14;
      this.last3 = 9;
      this.trail[0] = this.oldFrom < this.olds ? this.oldFrom : -1;
      double w = this.search(0, Math.min(this.goal, 3), 30, 0.0);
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
      this.face = this.dream ? Math.atan2(this.foe[0][0].z - this.own[0][0].z, this.foe[0][0].x - this.own[0][0].x) : Math.toRadians(mc.player.getYRot() + 90.0F);
      if (this.oldFrom < this.olds && !this.oldHit[this.oldFrom]) {
         long q = this.oldPos[this.oldFrom];
         this.face = Math.atan2(BlockPos.getZ(q) + 0.5 - this.own[0][0].z, BlockPos.getX(q) + 0.5 - this.own[0][0].x);
      }

      double yaw = this.face;

      for (int k = 0, i = this.oldFrom; k < N; k++) {
         Flight m = this.own[0][k + 1].from(this.own[0][k]);

         if (k + 1 == this.jumpAt) {
            drop(m, this.jumpX, this.jumpY, this.jumpZ);
         }

         // Die Tasten gelten immer zum Blick. Der dreht sich erst noch zu Ende, danach ist er da, wo der letzte Plan ihn braucht
         while (i < this.olds && this.oldAt[i] <= this.time + k) {
            i++;
         }

         boolean old = !this.dream && i < this.olds, hit = old && this.oldHit[i];
         if (!this.dream && k < 2) {
            yaw = Math.toRadians(Rot.soon(k + 1) + 90.0F);
         } else if (old) {
            Flight e = this.foe[0][k];
            yaw = Math.atan2((hit ? e.z : BlockPos.getZ(this.oldPos[i]) + 0.5) - m.z, (hit ? e.x : BlockPos.getX(this.oldPos[i]) + 0.5) - m.x);
         }

         Flight g = this.foe[0][Math.min(N, Math.min(d, k + LEAD))];
         // Kurz vor dem Schlag renne ich nicht, sonst fliegt er zu weit weg
         this.steer(m, g, this.stop, yaw, true, !hit || this.oldAt[i] - this.time - k >= 4);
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
      return cliff(Grid.MAIN, x, y, z, his);
   }

   private static boolean cliff(Grid g, double x, double y, double z, double his) {
      int bx = Mth.floor(x), by = Mth.floor(y + 0.01), bz = Mth.floor(z), most = Math.max(1, Math.min(3, (int)Math.ceil(y - his - 0.2)));

      for (int k = 0; k <= most + 1; k++) {
         if (g.solid(bx, by - k, bz)) {
            return k > 2 && shut(g, bx + 1, by - k, bz) && shut(g, bx - 1, by - k, bz) && shut(g, bx, by - k, bz + 1) && shut(g, bx, by - k, bz - 1);
         }
      }

      return true;
   }

   /** Ginge es in dieser Richtung gleich tief hinunter? Hänge ich selbst schon halb über der Kante, zählt nur, ob meine Füße dort noch aufliegen. */
   public static boolean edge(double x, double y, double z, double dx, double dz, double his) {
      return edge(Grid.MAIN, x, y, z, dx, dz, his);
   }

   private static boolean edge(Grid g, double x, double y, double z, double dx, double dz, double his) {
      if (!cliff(g, x + dx * 0.6, y, z + dz * 0.6, his)) {
         return false;
      }

      if (!cliff(g, x, y, z, his)) {
         return true;
      }

      double a = x + dx * 0.35, b = z + dz * 0.35;
      return g.floor(a - 0.25, y + 0.02, b - 0.25, a + 0.25, y + 0.5, b + 0.25, 1.2) < y - 1.1;
   }

   /** Läge ich an dieser Stelle mit den Füßen nirgends mehr auf, und ginge es dort tief hinunter? */
   public static boolean drops(double x, double y, double z, double his) {
      return cliff(x, y, z, his) && Grid.MAIN.floor(x - 0.28, y + 0.02, z - 0.28, x + 0.28, y + 0.5, z + 0.28, 1.2) < y - 1.1;
   }

   /** Steht hier über dieser Bodenhöhe eine Wand, auf die ich nicht springen kann? */
   private static boolean shut(Grid g, int x, int y, int z) {
      return g.solid(x, y + 2, z) || g.solid(x, y + 1, z) && g.solid(x, y + 3, z);
   }

   /** Liegt in dieser Richtung gleich Obsidian, oder berühre ich schon welchen? Da springe ich nicht hinauf, denn darauf steht gleich ein Crystal. */
   public static boolean base(double x, double y, double z, double dx, double dz) {
      return base(Grid.MAIN, x, y, z, dx, dz);
   }

   private static boolean base(Grid g, double x, double y, double z, double dx, double dz) {
      int h = Mth.floor(y + 0.05);
      // An einer Ecke bleibe ich auch hängen, wenn die Stelle selbst daran vorbei liegt
      double u = dx * 0.4, w = dz * 0.4;

      for (int a = Mth.floor(x + Math.min(0.0, u) - 0.36); a <= Mth.floor(x + Math.max(0.0, u) + 0.36); a++) {
         for (int b = Mth.floor(z + Math.min(0.0, w) - 0.36); b <= Mth.floor(z + Math.max(0.0, w) + 0.36); b++) {
            if ((g.mark(a, h, b) & Grid.BASE) != 0) {
               return true;
            }
         }
      }

      return false;
   }

   /** So lange bleiben dieselben Tasten gedrückt, auch wenn die Richtung nicht mehr genau stimmt (Grad), und so weit muss es sein, bis ich loslaufe. */
   public static final double GRIP = Double.parseDouble(System.getProperty("methodclient.halten", "35")), TAP = Double.parseDouble(System.getProperty("methodclient.tippen", "0.25"));
   /** Die Tasten von jetzt: Richtung zum Blick in Grad, und seit so vielen Ticks. */
   public double keys;
   public int steady;

   /** Halte ich die Tasten in dieser Richtung weiter, obwohl ich jetzt eigentlich turn Grad zum Blick laufen will? */
   public static boolean holds(int steady, double off) {
      return steady > 0 && Math.abs(off) < (steady < 4 ? GRIP + 25.0 : GRIP);
   }

   /** Laufen wie nachher auch in echt: auf die Stelle zu, bis ich nah genug bin. Wohin ich dabei schaue, steht noch nicht fest, darum so, wie es im Schnitt herauskommt. */
   private void steer(Flight m, Flight g, double stop) {
      this.steer(m, g, stop, this.face, false, true);
   }

   /** exact: Ich weiß, wohin ich dabei schaue, und damit auch, welche Tasten gedrückt sind. fast: Dabei darf ich rennen. */
   private void steer(Flight m, Flight g, double stop, double yaw, boolean exact, boolean fast) {
      double dx = g.x - m.x, dz = g.z - m.z, l = Math.sqrt(dx * dx + dz * dz);
      if (!this.walk || l <= stop + (m.steady > 0 ? 0.0 : TAP) || m.ground && edge(this.grid, m.x, m.y, m.z, dx / l, dz / l, g.y)) {
         m.ix = m.iz = m.jx = m.jz = 0.0;
         m.run = false;
         m.steady = 0;
         return;
      }

      // Mit den Tasten geht es nur in acht Richtungen
      double turn = Math.IEEEremainder(Math.atan2(dz, dx) - yaw, Math.PI * 2.0), step = Math.PI / 4.0, v = this.pace * 0.98;
      if (exact) {
         boolean same = holds(m.steady, Math.toDegrees(Math.IEEEremainder(turn - m.keys, Math.PI * 2.0)));
         if (!same) {
            m.keys = Math.rint(turn / step) * step;
         }

         m.steady = same ? m.steady + 1 : 1;
         m.run = fast && Math.abs(m.keys) < step * 1.5 && (l > stop + 1.0 || m.run);
         // Schräg zählt das Spiel etwas mehr
         v *= (m.run ? 1.3 : 1.0) * ((int)Math.rint(m.keys / step) % 2 != 0 ? 1.0 / 0.98 : 1.0);
         m.ix = Math.cos(yaw + m.keys) * v;
         m.iz = Math.sin(yaw + m.keys) * v;
      } else {
         double part = Math.abs(turn / step - Math.floor(turn / step));
         m.steady++;
         m.run = Math.abs(turn) < step * 1.1 && (l > stop + 1.0 || m.run);
         v *= (m.run ? 1.3 : 1.0) * (1.0 - 0.3 * part * (1.0 - part));
         m.ix = dx / l * v;
         m.iz = dz / l * v;
      }

      if (m.ground && m.rest == 0 && m.stuck && !base(this.grid, m.x, m.y, m.z, dx / l, dz / l)) {
         if (m.run) {
            m.jx = Math.cos(yaw) * 0.2;
            m.jz = Math.sin(yaw) * 0.2;
         } else {
            m.jx = m.jz = 0.0;
         }

         m.leap();
      } else {
         m.jx = m.run ? Math.cos(yaw) * 0.2 : 0.0;
         m.jz = m.run ? Math.sin(yaw) * 0.2 : 0.0;
      }
   }

   /** Wo er bei mir auf dem Bildschirm steht. Das Bild hinkt dem Server etwas hinterher, und Klicks gehen nur an dem vorbei, was ich sehe. */
   private Flight view(int l, int k) {
      if (k >= this.behind) {
         return this.foe(l, k - this.behind);
      }

      Flight b = this.foe(0, 0);
      Vec3 p = this.shown[Math.max(0, k)];
      this.ghost.half = b.half;
      this.ghost.tall = b.tall;
      this.ghost.at(p.x, p.y, p.z);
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
      Flight m = this.tossing ? this.mid : this.own[0][Math.min(N, this.jumpAt)], e = this.foe(l, Math.min(this.end[l], this.down[l]));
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
                  int f = this.grid.spot(x, y, z);
                  if (f == 0) {
                     continue;
                  }

                  boolean lies = (f & Grid.LIES) != 0;
                  int sides = f >> 2 & 31;
                  Spot s = new Spot();
                  s.x = x;
                  s.y = y;
                  s.z = z;
                  s.cx = x + 0.5;
                  s.cy = y + 1.0;
                  s.cz = z + 0.5;
                  s.lies = lies;
                  s.sides = sides;
                  if ((f & Grid.GRASS) != 0) {
                     double[] t = this.grid.tuft(x, y, z);
                     s.tuft = true;
                     s.tx = t[0];
                     s.ty = t[1];
                     s.tz = t[2];
                  }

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
         return Math.max(this.liveFrom[s.live], l == 0 ? this.onto(s) : this.start[l] + this.swing(l, s, this.sure));
      }

      if (this.left[l] <= 0) {
         return 999;
      }

      // Etwas Spielraum, denn meine Schritte gehen nie ganz genau auf. Ist der Platz laut Plan genau jetzt dran, zählt auch der, sonst käme alles einen Tick zu spät
      double most = this.block - 0.12;
      int until = Math.min(N, this.end[l]);
      int which = l == 0 && this.first ? 0 : 1;
      // So lange dauert es, vom letzten Schritt hierher zu schauen
      int turn = l == 0 ? this.turn(s) : this.swing(l, s, this.aims);
      int c = Math.max(this.cry0[l], this.start[l] + turn);
      if (!s.lies && !this.laid(l, i)) {
         if (this.stock[l] <= 0) {
            return 999;
         }

         int o = -1, early = l == 0 ? 999 : this.pre[l] == -9 ? Math.max(this.obs0[0], this.turn(s)) : this.pre[l] + turn;
         if (early + turn <= this.start[l] && this.near(this.own(l, early), s, most) && this.fits(l, early, s, true) && !this.shades(l, s)) {
            // Vor dem letzten Schritt war noch Zeit, ihn schon hinzulegen
            o = early;
         } else {
            for (int k = Math.max(this.start[l] + turn, this.obs0[l]); k <= this.obs0[l] + 9 && k <= until; k++) {
               if (this.near(this.own(l, k), s, k == 0 && this.due(l, s, this.oldObs) ? this.block - 0.02 : most) && this.fits(l, k, s, true)) {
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
         if (this.touch(this.own(l, k), s, k == 0 && this.due(l, s, this.oldCry) ? this.block - 0.02 : most) && this.fits(l, k, s, false)) {
            this.cryAt[l][i] = k;
            return k + Math.max(this.lag, this.gapCry[which]);
         }
      }

      this.no(l, this.touch(this.own(l, Math.min(N, c)), s, most) ? 10 : 9);

      return 999;
   }

   /** Stünde der nächste Obsidian beim Knall davor im Weg? Dann bekäme er weniger ab und flöge anders als ausgerechnet, oder ich käme nicht mehr an den Crystal. */
   private boolean shades(int l, Spot s) {
      int t = this.start[l];
      double cx = this.wasX[l], cy = this.wasY[l], cz = this.wasZ[l];
      Flight e = this.foe(l, t), m = this.own(l, t);
      boolean his = between(e, s, cx, cy, cz, 0.0), mine = between(m, s, cx, cy, cz, 1.0);
      if (!his && !mine) {
         return false;
      }

      float a = his ? e.seen(cx, cy, cz) : 0.0F, b = mine ? m.seen(cx, cy, cz) : 0.0F;
      int add = this.grid.dug();
      this.grid.add(s.pos());

      try {
         return his && e.seen(cx, cy, cz) < a - 0.01F || mine && (m.seen(cx, cy, cz) < b - 0.01F || !this.sight(l - 1, t, m, this.was[l]));
      } finally {
         this.grid.fill(add);
      }
   }

   /** Könnte dieser Block zwischen ihm und dem Crystal stehen? */
   private static boolean between(Flight f, Spot s, double cx, double cy, double cz, double r) {
      return Math.min(cx - r, f.x - f.half) < s.x + 1.0 && Math.max(cx + r, f.x + f.half) > s.x
         && Math.min(cz - r, f.z - f.half) < s.z + 1.0 && Math.max(cz + r, f.z + f.half) > s.z
         && Math.min(cy, f.y) < s.y + 1.0 && Math.max(cy + 2.0 * r, f.y + f.tall) > s.y;
   }

   /** Wer die Kamera zwischen links und rechts hin und her reißt, klickt leicht daneben. Darum kosten weite Drehungen etwas. */
   private double bend(int l, Spot s) {
      if (this.calm <= 0.0 || l == 0 && this.jumpAt > 0) {
         return 0.0;
      }

      double x = this.eye.x, y = this.eye.y, z = this.eye.z, ax = this.look.x, ay = this.look.y, az = this.look.z;
      if (l > 0) {
         Flight m = this.own(l, this.start[l]);
         x = m.x;
         y = m.y + m.eye;
         z = m.z;
         ax = this.lookX[l] - x;
         ay = this.lookY[l] - y;
         az = this.lookZ[l] - z;
      }

      double bx = s.cx - x, by = s.y + 0.5 - y, bz = s.cz - z;
      double c = (ax * bx + ay * by + az * bz) / Math.sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz));
      return c > 0.7 ? 0.0 : this.calm * (0.7 - c) / 1.7;
   }

   /** Vom letzten Schritt zu dieser Stelle schauen: ein Tick, bei großen Drehungen zwei. */
   private int swing(int l, Spot s, boolean first) {
      Flight m = this.own(l, this.start[l]);
      double ax = this.lookX[l] - m.x, ay = this.lookY[l] - m.y - m.eye, az = this.lookZ[l] - m.z;
      double bx = s.cx - m.x, by = s.y + 0.5 - m.y - m.eye, bz = s.cz - m.z;
      double c = (ax * bx + ay * by + az * bz) / Math.sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz));
      // Bleibt der Blick auf derselben Stelle, kennt der Server ihn schon
      int more = first && (this.lookX[l] != s.cx || this.lookZ[l] != s.cz) ? 1 : 0;
      return (c > 0.4 ? 1 : 2) + more;
   }

   /** Erst hinschauen, dann klicken: Es zählt erst, wenn auch der Blick passt, den der Server zuletzt bekommen hat. aims: beim Setzen, sure: beim Sprengen. */
   public boolean aims, sure;
   private Vec3 told = Vec3.ZERO;

   /** So viele Ticks brauche ich, um auf den Crystal hier zu schauen. */
   private int onto(Spot s) {
      int t = this.onto(s, this.look);
      return !this.sure ? t : t > 0 ? t + 1 : this.onto(s, this.told) > 0 ? 1 : 0;
   }

   private int onto(Spot s, Vec3 look) {
      Vec3 eye = this.eye;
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
      if (this.jumpAt > 0) {
         // Bis ich gelandet bin, schaue ich längst richtig
         return this.jumpAt;
      }

      int t = this.turn(s, this.look, 99.0);
      return !this.aims ? t : t > 0 ? t + 1 : this.turn(s, this.told, this.block) > 0 ? 1 : 0;
   }

   /** most: Weiter weg als so zählt der Klick mit diesem Blick nicht. */
   private int turn(Spot s, Vec3 look, double most) {
      Vec3 eye = this.eye;
      double ax = (look.x > 0.0 ? s.x : s.x + 1) - eye.x, bx = (look.x > 0.0 ? s.x + 1 : s.x) - eye.x;
      double ay = (look.y > 0.0 ? s.y : s.y + 1) - eye.y, by = (look.y > 0.0 ? s.y + 1 : s.y) - eye.y;
      double az = (look.z > 0.0 ? s.z : s.z + 1) - eye.z, bz = (look.z > 0.0 ? s.z + 1 : s.z) - eye.z;
      double x0 = ax / look.x, x1 = bx / look.x, y0 = ay / look.y, y1 = by / look.y, z0 = az / look.z, z1 = bz / look.z;
      double in = Math.max(x0, Math.max(y0, z0)), out = Math.min(x1, Math.min(y1, z1));
      if (in <= out && out > 0.0) {
         int side = out == y1 ? look.y < 0.0 ? 1 : 0 : out == x1 ? look.x < 0.0 ? 2 : 4 : look.z < 0.0 ? 8 : 16;
         if ((s.lies ? in : out) <= most && (s.lies || (s.sides & side) != 0)) {
            return 0;
         }
      }

      double dx = s.cx - eye.x, dy = s.y + (s.lies ? 0.8 : 0.0) - eye.y, dz = s.cz - eye.z;
      return (dx * look.x + dy * look.y + dz * look.z) / Math.sqrt(dx * dx + dy * dy + dz * dz) > 0.25 ? 1 : 2;
   }

   /** So viel zählt der Tick davor und danach, und so viel weniger ist ein Schlag wert, der dann nicht mehr geht. Meine Pakete sind beim Server mal einen Tick früher dran, mal einen später */
   private static final double LOOSE = Double.parseDouble(System.getProperty("methodclient.wackel", "0.25"));
   private static final double FIRM = Double.parseDouble(System.getProperty("methodclient.fest", "0.1"));

   /** Ich weiß nur auf einen Tick genau, wo er ist. Steht er dann doch im Weg, lehnt der Server den Klick ab. */
   private double room(int l, int i, Spot s) {
      if (LOOSE <= 0.0) {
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

      return g < 0.0 ? 1.0 - 1.6 * LOOSE : g < 0.06 ? 1.0 - 0.6 * LOOSE : 1.0;
   }

   /** Fliegt er in der Luft über diesem Block, oder fast? */
   private static boolean over(Flight f, Spot s) {
      double r = f.half + 0.6;
      return Math.abs(f.x - s.x - 0.5) < r && Math.abs(f.z - s.z - 0.5) < r && f.y > s.y + 1.05;
   }

   /** So viel schlechter ist ein Crystal, der erst später unter ihm hochgeht, obwohl er daneben gesetzt war. */
   private static final double UNDER = Double.parseDouble(System.getProperty("methodclient.drunter", "0.15"));

   /** Kann ich hier in diesem Tick setzen? Beim T-Tap nicht unter ihn, weder da, wo er ist, noch da, wo ich ihn sehe. */
   private boolean fits(int l, int k, Spot s, boolean block) {
      return this.open(l, k, s, block) && !(this.aside && (over(this.foe(l, k), s) || over(this.view(l, k), s)));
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

   /** Flöge eine Perle hier durch einen stehenden Crystal? Sie sprengt ihn, und ich stehe dann mittendrin. */
   private boolean pops(double ox, double oy, double oz, double px, double py, double pz) {
      for (int i = 0; i < this.lives; i++) {
         if (through(this.liveX[i], this.liveY[i], this.liveZ[i], 0.4, ox, oy, oz, px, py, pz)) {
            return true;
         }
      }

      return false;
   }

   private static boolean through(double cx, double cy, double cz, double ox, double oy, double oz, double px, double py, double pz) {
      return through(cx, cy, cz, 0.0, ox, oy, oz, px, py, pz);
   }

   private static boolean through(double cx, double cy, double cz, double more, double ox, double oy, double oz, double px, double py, double pz) {
      double t0 = 0.0, t1 = 1.0;

      for (int a = 0; a < 3; a++) {
         double o = a == 0 ? ox : a == 1 ? oy : oz, d = (a == 0 ? px : a == 1 ? py : pz) - o;
         double lo = (a == 0 ? cx - 1.0 : a == 1 ? cy : cz - 1.0) - more, hi = lo + 2.0 + 2.0 * more;
         if (Math.abs(d) < 1.0E-7) {
            if (o < lo || o > hi) return false;
         } else {
            double q = (lo - o) / d, w = (hi - o) / d;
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

   /** So viel kommt höchstens noch heraus, wenn hier in Tick t einer knallt und danach alles so schnell wie möglich klappt. */
   private double roof(int l, int t, int left) {
      double v = 1.02 - this.hurry * t;
      return left > 1 ? v + this.roofs(this.after(l, t), left - 1, this.strike > 0.0F) : v;
   }

   /** Ab wann nach einem Knall in Tick t der nächste zählt. */
   private int after(int l, int t) {
      return t >= this.protAt[l] - this.soon ? t + this.gap - this.brave : Math.max(t + 1 + this.lag, this.protAt[l] - this.brave);
   }

   /** Dasselbe für die nächsten Totems, von denen das erste frühestens in Tick n platzt. */
   private double roofs(int n, int left, boolean hit) {
      double v = left == 2 && hit ? Math.max(0.0, this.like - this.hurry) : 0.0;

      for (int i = 0; i < left; i++) {
         v += 0.98 - this.hurry * (n + i * (this.gap - this.brave));
      }

      return v;
   }

   /** Alle Stellen und Zeiten, an denen ein Totem platzen könnte, grob bewertet. Nur, was mehr als floor bringen kann. */
   private int gather(int l, int left, double floor) {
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
         if (s.cx >= x0 && s.cx <= x1 && s.cy >= y0 && s.cy <= y1 && s.cz >= z0 && s.cz <= z1) {
            this.near[c++] = i;
         }
      }

      double next = left > 1 ? this.his.range(this.his.needed(11.0F)) : 0.0;

      for (int t = t0; t <= most; t += t - t0 < 14 ? 1 : 2) {
         if (floor > 0.0 && this.roof(l, t, left) <= floor) {
            break;
         }

         boolean full = t >= this.protAt[l] - this.brave;
         double r = this.his.range(this.his.needed(this.need(l, t) * (this.soft && l == 0 ? 0.35F : 1.0F)) + (full ? 0.0F : this.lastRaw[l]));
         if (r <= 0.3) {
            continue;
         }

         Flight e = this.foe(l, t), m = this.own(l, t);
         int wait = Math.max(1 + this.lag, t >= this.protAt[l] - this.soon ? this.gap : this.protAt[l] - t);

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

            // Selbst wenn alles klappt, wäre ein Obsidian mehr nicht besser
            double more = this.extra(l, i);
            if (more > 0.0 && (this.strict || floor > 0.0 && this.roof(l, t, left) - more <= floor)) {
               continue;
            }

            d = Math.sqrt(d);
            double v = 0.6 + Math.min(1.0, (r - d) / 0.6) * 0.4 - this.hurry * t - (full && t < this.protAt[l] ? 0.03 + this.hasty : 0.0);
            if (left > 1) {
               v *= 1.0 + this.hope(e, m, s, d, wait, next, left == 3 && this.strike > 0.0F && this.like > 0.0, this.stones + this.stock[0] - this.stock[l] + (this.obsAt[l][i] >= 0 ? 1 : 0) >= this.enough, t >= this.mySafe[l]);
            }

            v -= more + this.idle(l, t, left) + (this.aside && over(e, s) ? UNDER : 0.0);
            if (l == 0 && !this.tossing) {
               Long was = (this.until != 0L ? this.seen : this.tries).get(BlockPos.asLong(s.x, s.y, s.z));
               if (was != null && was < this.time && this.time - was < (this.until != 0L ? 6L : 4L)) {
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

   /** Nach dem Schlag in der Luft zählt der nächste Crystal sofort: So viel kostet es, ihn trotzdem hinauszuschieben. */
   private double idle(int l, int t, int left) {
      if (left == 1) {
         // Der letzte soll kommen, sobald der Schutz vorbei ist. Darauf warte ich aber lieber, als noch einen Obsidian zu setzen
         return Math.min(0.75 * this.stone, DRAG * Math.max(0, t - this.protAt[l]));
      }

      return l == 0 ? this.quick ? this.brisk * t : 0.0 : this.struck[l] ? this.brisk * Math.max(0, t - this.start[l] - 2 - Math.max(this.lag, this.gapCry[1])) : 0.0;
   }

   private static final double DRAG = Double.parseDouble(System.getProperty("methodclient.zoegern", "0.06"));
   private static final boolean SWIFT = !Boolean.getBoolean("methodclient.gemuetlich");

   /** Kommt in diesem Plan nach dem Schlag in der Luft jeder Crystal so früh dran, wie es geht? Sonst lohnt es sich, nebenher nach einem schnelleren zu suchen. */
   private boolean swift(Shot[] p, int n) {
      int safe = this.prot, from = this.prot - this.gap;
      boolean hit = this.quick || !SWIFT;

      for (int i = 0; i < n && SWIFT; i++) {
         Shot q = p[i];
         if (q.hit) {
            hit = true;
            from = q.at;
            safe = q.at + this.gap;
         } else if (hit && q.at > (q.at < safe - this.brave ? from + 4 + this.lag : safe)) {
            return false;
         } else if (q.at >= safe - this.soon) {
            safe = q.at + this.gap;
         }
      }

      return true;
   }

   /** Bräuchte diese Stelle einen Obsidian mehr, als reichen sollen? Dann das, was er kostet. */
   private double extra(int l, int i) {
      return this.obsAt[l][i] >= 0 && this.stones + this.stock[0] - this.stock[l] >= this.enough ? this.stone : 0.0;
   }

   /** Grob: Kommt nach diesem Crystal noch einer nah genug an ihn heran? scarce: Dafür sollte es derselbe Obsidian noch einmal sein. */
   private double hope(Flight e, Flight m, Spot s, double d, int wait, double range, boolean strike, boolean scarce, boolean jolt) {
      double k = (1.0 - d / 12.0) * this.hisFree;
      double ax = e.x - s.cx, ay = e.y + e.eye - s.cy, az = e.z - s.cz, l = Math.sqrt(ax * ax + ay * ay + az * az);
      double vx = e.vx + ax / l * k, vy = e.vy + ay / l * k, vz = e.vz + az / l * k;
      double bx = m.x - s.cx, by = m.y + m.eye - s.cy, bz = m.z - s.cz, q = Math.sqrt(bx * bx + by * by + bz * bz);
      double far = Math.sqrt(bx * bx + (m.y - s.cy) * (m.y - s.cy) + bz * bz);
      double p = (1.0 - far / 12.0) * this.myFree / q;
      double ux = (jolt ? m.sx : m.vx) + bx * p, uy = (jolt ? m.sy : m.vy) + by * p, uz = (jolt ? m.sz : m.vz) + bz * p;
      int air = 1;

      while (air < 24 && uy * RISE[air] > DROP[air]) air++;

      double floor = Math.min(e.y, s.cy - 1.0);
      double best = -9.0, fly = -9.0, meet = 0.0;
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
         if (strike && j <= wait + 6) {
            // Bleibt er so nah, dass ich ihn dazwischen auch noch schlagen kann?
            double eye = Math.max(floor, m.y + uy * RISE[jm] - DROP[jm]) + m.eye, up = Math.max(0.0, Math.max(ey - eye, eye - ey - e.tall));
            double off = Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - e.half - (this.walk ? 0.1 * jm : 0.0));
            if (up * up + off * off < 7.8) {
               meet = this.like;
               strike = false;
            }
         }

         double flat = Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - 3.5 - (this.walk ? 0.2 * Math.max(0, jm - air) : 0.0));
         double up = (ey - s.cy) * (ey - s.cy), next = range - Math.sqrt(flat * flat + up);
         if (scarce) {
            double hx = e.x + vx * SIDE[j] - s.cx, hz = e.z + vz * SIDE[j] - s.cz;
            next = Math.max(next - this.stone * 2.5, range - Math.sqrt(hx * hx + hz * hz + up));
         }

         best = Math.max(best, Math.min(1.0, 0.45 + next * 0.4) - this.hurry * (j - wait));
         if (this.tossIn < 900 && !this.tossing && ey > floor + 0.6 && j >= 3 + 2 * this.lag + Math.max(3.0, (Math.sqrt(dx * dx + dz * dz) - 4.0) / 1.4)) {
            // Zu Fuß zu weit, aber mit einer Perle hinterher ginge es
            fly = Math.max(fly, Math.min(0.8, 0.35 + (range - Math.abs(ey - s.cy)) * 0.3) - this.hurry * (j - wait));
         }
      }

      return Math.max(0.0, Math.max(best, fly)) + meet;
   }

   /** Beste Fortsetzung ab dieser Stufe. Die Schritte stehen danach in line. Was nicht mehr als floor bringt, hilft dem Plan davor nicht und wird gar nicht erst ausgerechnet. */
   private double search(int l, int left, int wide, double floor) {
      this.lines[l] = 0;
      java.util.Arrays.fill(this.ready[l], 0, this.spotN[l], -1);
      double best = 0.0, bar = floor;
      int old = this.trail[l];
      if (l == 0) {
         this.firm = 0.0;
      }

      if (old >= 0) {
         double got = this.repeat(l, left, old, floor);
         if (got > floor) {
            best = got;
            bar = got + (l == 0 ? KEEP : 0.02);
            this.line[l][0].rank = 0;
            if (l == 0 && !this.tossing && !this.line[0][0].hit && this.line[0][0].obs >= 0 && this.whole(left)) {
               this.firm = STAY;
               bar = got + STAY;
            }
         }
      }

      if (l == 0 && this.mores > 0 && !this.tossing) {
         // Was die Suche nebenher gefunden hat, mit dem neuen Stand noch einmal genau
         this.trail[0] = DEEP;
         double got = this.repeat(0, left, DEEP, best > 0.0 ? best + (this.firm > 0.0 && this.oldPos[DEEP] != this.oldPos[old] ? this.firm : 0.03) : 0.0);
         this.trail[0] = old;
         if (got > best) {
            best = got;
            if (this.firm > 0.0 && this.oldPos[DEEP] != this.oldPos[old]) {
               this.firm = 0.0;
            }

            bar = got + Math.max(KEEP, this.firm);
            this.line[0][0].rank = -1;
         }
      }

      boolean hit = left >= 2 && this.strikes(l), soon = hit && this.like > 0.3;
      if (soon) {
         // Der Schlag kommt fast immer dazu: Steht der Ablauf damit schon, fällt das meiste andere gleich weg
         double got = this.hits(l, left, bar, -1);
         if (got > bar) {
            best = bar = got;
            this.line[l][0].rank = 0;
            if (l == 0) {
               this.firm = 0.0;
            }
         }
      }

      if (l > 0 && left == 1 && this.stone > 0.0) {
         double got = this.same(l, bar);
         if (got > bar) {
            best = bar = got;
            this.line[l][0].rank = 0;
         }
      }

      int n = this.gather(l, left, bar);
      float[] r = this.rough[l];
      int[] p = this.pick[l];
      java.util.Arrays.fill(this.used[l], 0, this.spotN[l], (byte)0);
      int done = 0, look = 0, each = l == 0 ? 3 : 2;

      while (done < wide && look < n) {
         if (this.until != 0L && (this.halt || this.tried > this.most || nano() - this.until > 0L)) {
            break;
         }

         if (this.cap != 0L && this.tried > 5 && nano() - this.cap > 0L) {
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

         if (this.used[l][c / 64] >= each || l == this.split && !this.mine(this.spots[l][c / 64])) {
            continue;
         }

         // Der Crystal steht schon: Lieber jetzt sprengen, als es von Tick zu Tick weiter aufzuschieben, weil es später immer etwas besser aussieht
         boolean same = l == 0 && this.firm > 0.0 && this.spots[0][c / 64].pos().asLong() == this.oldPos[old];
         double more = l == 0 && old >= 0 && !this.oldHit[old] && c % 64 > this.time(old) && this.spots[0][c / 64].live >= 0 && this.spots[0][c / 64].pos().asLong() == this.oldPos[old] ? 0.05 + 0.1 * this.slid : 0.0;
         if (same) {
            // Nur früher oder später am selben Platz: Dafür dreht sich nichts
            more -= this.firm - KEEP;
         }

         double got = this.shoot(l, left, c / 64, c % 64, bar + more);
         if (got == SKIP) {
            if (++this.missed > (this.tossing ? 150 : this.most < Integer.MAX_VALUE ? 8000 : 4000)) {
               break;
            }

            continue;
         }

         this.used[l][c / 64]++;
         if (l == 0 && !this.tossing) {
            (this.until != 0L ? this.seen : this.tries).put(this.spots[0][c / 64].pos().asLong(), this.time);
         }

         if (got < 0.0) {
            if (++this.missed > (this.tossing ? 150 : this.most < Integer.MAX_VALUE ? 8000 : 4000)) {
               break;
            }

            continue;
         }

         done++;
         if (got > bar + more) {
            best = bar = got;
            if (l == 0 && !same) {
               this.firm = 0.0;
            } else if (same) {
               bar = got + this.firm;
            }

            this.line[l][0].rank = done;
            // Was da nicht mehr mithalten kann, braucht ab jetzt niemand mehr anzuschauen
            int k = look;

            for (int i = look; i < n; i++) {
               if (this.roof(l, p[i] % 64, left) > bar) {
                  r[k] = r[i];
                  p[k++] = p[i];
               }
            }

            n = k;
         }
      }

      if (hit && !soon) {
         double got = this.hits(l, left, bar, -1);
         best = got > bar ? got : best;
      }

      return best;
   }

   /** Der letzte Crystal zuerst auf die Obsidian aus diesem Plan: Reicht einer davon noch einmal, sind die anderen Stellen meistens egal. */
   private double same(int l, double bar) {
      double best = bar;

      for (int i : this.laid[l]) {
         if (i < 0) {
            continue;
         }

         int from = Math.max(this.ready(l, i), this.protAt[l] - this.brave);

         for (int t = from; t < from + 3 && t <= this.end[l] && this.roof(l, t, 1) > best; t++) {
            best = Math.max(best, this.shoot(l, 1, i, t, best));
         }
      }

      return best;
   }

   /** Geht einer der gemerkten Pläne nach diesem Schritt weiter? Dann sein nächster Schritt, sonst -1. */
   private int follow(int l, boolean hit, long pos) {
      int a = this.trail[l];
      if (a >= 0 && this.oldHit[a] == hit && (hit || this.oldPos[a] == pos)) {
         return a + 1 < (a < DEEP ? this.olds : DEEP + this.mores) ? a + 1 : -1;
      }

      return l == 0 && this.mores > 1 && !this.tossing && this.oldHit[DEEP] == hit && (hit || this.oldPos[DEEP] == pos) ? DEEP + 1 : -1;
   }

   /** So antwortet shoot, wenn es sich nicht lohnt, weiterzurechnen. */
   private static final double SKIP = -2.0;

   private boolean strikes(int l) {
      return this.strike > 0.0F && !this.struck[l] && (l > 0 || !this.first);
   }

   /** Den nächsten Schritt von einem gemerkten Plan noch einmal rechnen. Nur wenn er besser ist als bar, sonst 0. */
   private double repeat(int l, int left, int old, double bar) {
      if (!this.oldHit[old]) {
         return this.again(l, left, old, bar);
      }

      double v = left >= 2 && this.strikes(l) ? this.hits(l, left, bar, (int)(this.oldAt[old] - this.time)) : 0.0;
      return v > bar ? v : 0.0;
   }

   /** Den alten Plan noch einmal rechnen, notfalls ein paar Ticks später. */
   private double again(int l, int left, int old, double bar) {
      double v = this.redo(l, left, old, bar);
      if (TRACE && v <= 0.0 && bar <= 0.0 && this.broke[l] == null) {
         this.broke[l] = "Stufe " + l + " bei " + BlockPos.of(this.oldPos[old]).toShortString() + " @" + (this.oldAt[old] - this.time) + (this.cause < 0 ? " ?" : ": " + MISS[this.cause] + (this.cause == 3 ? String.format(java.util.Locale.ROOT, " (roh %.1f, frei %.2f, vorher %.1f, %.1f von %.1f, er %.2f %.2f %.2f)", this.tell[0], this.tell[1], this.tell[2], this.tell[3], this.tell[4], this.tell[5], this.tell[6], this.tell[7]) : ""));
      }

      return v;
   }

   private int time(int old) {
      return (int)(this.oldAt[old] - this.time);
   }

   private double redo(int l, int left, int old, double bar) {
      Spot[] list = this.spots[l];
      this.cause = -1;

      for (int i = 0; i < this.spotN[l]; i++) {
         if (BlockPos.asLong(list[i].x, list[i].y, list[i].z) == this.oldPos[old]) {
            int t = Math.max(this.time(old), this.ready(l, i));

            int why = -1;

            for (int k = 0; k < 3 && t + k <= this.end[l]; k++) {
               this.cause = -1;
               double got = this.shoot(l, left, i, t + k, bar);
               if (got > bar) {
                  if (TRACE && l == 0 && time(old) < t + k) {
                     this.broke[0] = "verschoben von @" + this.time(old) + " auf @" + (t + k) + (k == 0 ? ": noch nicht so weit" : why < 0 ? ": lohnt nicht" : ": " + MISS[why]);
                  }

                  return got;
               }

               why = k == 0 ? this.cause : why;
            }

            if (l == 0 && !list[i].lies) {
               // Er fliegt schon etwas früher als gedacht: Dann eben eher, statt sich noch einmal ganz woandershin zu drehen
               for (int k = 1; k <= 3 && t - k >= this.ready(l, i); k++) {
                  double got = this.shoot(l, left, i, t - k, bar);
                  if (got > bar) {
                     return got;
                  }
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
      int add = this.grid.dug();
      if (!s.lies) {
         this.grid.add(s.pos());
      }

      try {
         float seen = e.seen(s.cx, s.cy, s.cz);
         float raw = this.his.raw(e.far(s.cx, s.cy, s.cz), seen);
         boolean full = t >= this.protAt[l] - this.brave;
         float dmg = this.his.reduce(full ? raw : Math.max(0.0F, raw - this.lastRaw[l])), need = this.need(l, t);
         double sure = this.chance(dmg, need, t);
         if (LOOSE > 0.0 && sure > 0.05) {
            // Die Zeit stimmt nur auf einen Tick genau: Es soll auch kurz davor und danach noch reichen
            sure = (1.0 - 2.0 * LOOSE) * sure + LOOSE * (this.beside(l, t - 1, s, full, need) + this.beside(l, t + 1, s, full, need));
         }

         boolean wear = this.soft && l == 0 && sure < 0.05 && dmg > need * 0.3F;
         if (sure < 0.05 && !wear) {
            if (TRACE) {
               this.tell[0] = raw;
               this.tell[1] = seen;
               this.tell[2] = full ? 0.0F : this.lastRaw[l];
               this.tell[3] = dmg;
               this.tell[4] = need;
               this.tell[5] = e.x;
               this.tell[6] = e.y;
               this.tell[7] = e.z;
            }

            return this.no(l, 3);
         }

         // Selbst wenn danach alles klappt, wäre es nicht besser
         double stone = this.extra(l, i) + this.idle(l, t, left) + (this.aside && over(e, s) ? UNDER : 0.0), top = sure + 0.016 - this.hurry * t - stone;
         if (!wear && best > 0.0 && (left > 1 ? top + sure * this.roofs(this.after(l, t), left - 1, this.strike > 0.0F) : top) <= best) {
            this.cause = -1;
            return SKIP;
         }

         if (!this.sight(l, t, m, s)) {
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

         if (full && t < this.protAt[l]) {
            sure *= Math.min(0.94, 1.0 - 1.5 * this.hasty);
         } else if (t < this.protAt[l] && t >= this.protAt[l] - 1 - this.brave) {
            sure *= 0.98;
         }

         this.tried++;
         double bend = this.bend(l, s) + stone;
         double v = (wear ? -0.05 : sure + 0.004 * Math.min(4.0, dmg - need)) - this.hurry * t - bend;
         if (left > 1 || wear) {
            int dug = this.grid.dug();
            if (l == 0) {
               this.grid.dig(this.craters.computeIfAbsent(s.pos().asLong(), k -> this.grid.crater(s.cx, s.cy, s.cz)));
            }

            // Kurz vor dem sicheren Ende vom Schutz zählt er meistens schon voll, und dann fängt der Schutz neu an
            this.fling(l, t, i, s, seen, t >= this.protAt[l] - this.soon, raw, need);
            this.trail[l + 1] = this.follow(l, false, s.pos().asLong());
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

            // Zählt er wider Erwarten schon voll, geht der Schlag danach ins Leere
            int k = t - this.protAt[l] + this.gap;
            double keep = t >= this.protAt[l] - this.soon || k < 0 ? 1.0 : 1.0 - 0.6 * this.past[Math.min(k, this.past.length - 1)];
            if (wear) {
               this.life[l + 1] = Math.max(1.0F, need - dmg);
               this.popAt[l + 1] = this.popAt[l];
               double more = this.search(l + 1, left, this.last3, 0.0);
               v += 0.95 * keep * more;
               if (this.heavy && more < 0.5) {
                  // Auch der nächste reicht noch nicht: Einer, der viel abzieht, ist trotzdem ein Schritt
                  v = Math.max(v, 0.15 + 0.5 * dmg / need - this.hurry * t);
               }
            } else {
               double more = this.search(l + 1, left - 1, l == 0 ? this.then : this.last3, Math.max(0.0, (best - v) / Math.max(0.2, sure)));
               if (more < 0.8 * (left - 1)) {
                  // Nach der Perle braucht es noch einen Obsidian. Lieber warte ich etwas auf den Platz, an dem zwei reichen
                  double run = this.chase(l + 1, left - 1) - (this.stones + this.stock[0] - this.stock[l + 1] >= this.enough ? this.stone : 0.0);
                  if (run > more) {
                     more = run;
                     bend += sure * this.late;
                     this.lines[l + 1] = 0;
                  }
               }

               v += sure * keep * more;
            }

            this.grid.fill(dug);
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
            q.mine = hurt;
            q.sure = sure;
            q.at(e, m);
            q.bend = bend;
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
         this.grid.fill(add);
      }
   }

   private final double[] tell = new double[8];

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

      // Trifft es mich voll, ist mein Tempo von vorher weg
      o[t].push(k[0], k[1], k[2], t >= this.mySafe[l]);
      Flight goal = f[Math.min(this.end[to], Math.min(this.down[to], t + 16))];
      this.face = Math.atan2(goal.z - o[t].z, goal.x - o[t].x);

      for (int j = t; j < this.end[to]; j++) {
         Flight m = o[j + 1].from(o[j]);
         if (j + 1 == this.jumpAt) {
            drop(m, this.jumpX, this.jumpY, this.jumpZ);
         }

         Flight g = f[Math.min(this.end[to], Math.min(this.down[to], j + LEAD))];
         this.steer(m, g, this.stop);
         m.step();
      }

      this.ownFrom[to] = t;
      this.ownUp[to] = this.end[to];
      this.protAt[to] = full ? t + this.gap : this.protAt[l];
      this.lastRaw[to] = full ? raw : Math.max(raw, this.lastRaw[l]);
      this.life[to] = this.enemy instanceof Player ? 10.0F : 9.0F;
      this.popAt[to] = t;
      this.obs0[to] = t + Math.max(1, this.gapBlow[l == 0 && this.first ? 0 : 1]);
      this.cry0[to] = this.obs0[to];
      int c = this.cryAt[l][i];
      // Zwischen Setzen und Sprengen ist noch Zeit für den nächsten Obsidian. Den für den dritten Crystal gibt es erst nach dem zweiten Knall
      this.pre[to] = l > 0 || !this.first ? 999 : c >= 0 ? c : -9;
      this.lookX[to] = s.cx;
      this.lookY[to] = s.cy + 0.8;
      this.lookZ[to] = s.cz;
      this.struck[to] = false;
      this.gone[to] = Math.min(this.gone[l], t);
      this.was[to] = s;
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
      this.left[to] = this.left[l] - (this.cryAt[l][i] >= 0 ? 1 : 0);
   }

   /** Ist mein Schlag auf diesen Crystal schon voll aufgeladen? Der Crystal kommt gleich nach dem Obsidian in die Hand. */
   private boolean charged(int l, int i, int t) {
      int o = this.obsAt[l][i];
      return o >= 0 ? t - o >= 6 : l > 0 ? t - this.start[l] >= 5 : this.held ? this.full + t / 5.0F > 0.9F : t >= 6;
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

   /** Kommt mein Schlag an ihn heran, oder steht eine Wand oder ein Crystal dazwischen? */
   private boolean meets(int l, int t, Flight m, Flight e) {
      double ey = m.y + m.eye, dx = e.x - m.x, dz = e.z - m.z, q = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), w = e.half * 0.8, most = (this.reach - 0.1) * (this.reach - 0.1);

      for (double h = 0.15; h < 1.0; h += 0.35) {
         double y = e.y + e.tall * h;

         for (int i = -1; i <= 1; i++) {
            double x = e.x - dz / q * w * i, z = e.z + dx / q * w * i;
            // Es reicht, wenn der Blick bis an seinen Rand kommt
            double s = into(e, m.x, ey, m.z, x, y, z), ex = m.x + (x - m.x) * s, wy = ey + (y - ey) * s, ez = m.z + (z - m.z) * s;
            double far = (ex - m.x) * (ex - m.x) + (wy - ey) * (wy - ey) + (ez - m.z) * (ez - m.z);
            if (far <= most && !this.hidden(l, t, m.x, ey, m.z, ex, wy, ez, -1) && this.grid.looks(m.x, ey, m.z, ex, wy, ez)) {
               return true;
            }
         }
      }

      return false;
   }

   /** Nach welchem Teil der Strecke geht der Blick dorthin in ihn hinein? */
   private static double into(Flight e, double ox, double oy, double oz, double px, double py, double pz) {
      double t = 0.0, d = px - ox;
      if (Math.abs(d) > 1.0E-7) t = Math.max(t, Math.min((e.x - e.half - ox) / d, (e.x + e.half - ox) / d));
      d = pz - oz;
      if (Math.abs(d) > 1.0E-7) t = Math.max(t, Math.min((e.z - e.half - oz) / d, (e.z + e.half - oz) / d));
      d = py - oy;
      if (Math.abs(d) > 1.0E-7) t = Math.max(t, Math.min((e.y - oy) / d, (e.y + e.tall - oy) / d));
      return Math.min(1.0, t);
   }

   private static final boolean BLIND = Boolean.getBoolean("methodclient.blind");
   /** So viele Ticks bleibt der Blick nach dem Schlag in der Luft noch auf ihm. */
   private static final int LINGER = Integer.getInteger("methodclient.blick", 0);

   /** Ein Schlag in der Luft: bremst ihn, und danach zählen zwei Crystals kurz hintereinander. */
   private final StringBuilder blow = new StringBuilder();

   /** Nur zum Testen: was beim letzten Rechnen über den Schlag herauskam. */
   public String blow() {
      String t = this.blow.toString();
      this.blow.setLength(0);
      return t;
   }

   private double hits(int l, int left, double best, int want) {
      int from = Math.max(want, Math.max(this.protAt[l] - this.brave, l == 0 ? this.hitIn : this.start[l] + 1));
      int tried = 0;

      for (int t = from; t <= from + 6 && t < Math.min(this.end[l], this.down[l]) && tried < (want >= 0 ? 1 : 2); t++) {
         Flight e = this.foe(l, t), m = this.own(l, t);
         // Ob ich ihn treffe, entscheidet das, was ich sehe. Der Server hat beim Abstand viel Spielraum
         if (!this.meets(l, t, m, BLIND ? e : this.view(l, t))) {
            if (TRACE && l == 0) this.blow.append(" t").append(t).append(" zu weit");
            continue;
         }

         if (best > 0.0 && left == 2 && Math.max(0.0, this.like) + 1.96 - this.hurry * (2 * t + 1 + this.gap - this.brave) <= best) {
            if (TRACE && l == 0) this.blow.append(" t").append(t).append(" kann nicht besser werden als ").append(Math.round(best * 100.0) / 100.0);
            break;
         }

         tried++;
         int to = l + 1;
         // Zählt die Explosion davor einen Tick früher oder später, ist er schon ein Stück weiter oder noch nicht so weit: Der Schlag soll auch dann noch gehen
         double slip = FIRM <= 0.0 ? 0.0 : (t > 0 && !this.meets(l, t, m, this.view(l, t - 1)) ? FIRM : 0.0) + (this.meets(l, t, m, this.view(l, t + 1)) ? 0.0 : FIRM);
         double full = Math.min(1.0, ((l == 0 ? this.rested + t : t - this.start[l]) + 0.5) / this.charge);
         float raw = (float)(this.strike * (0.2 + 0.8 * full * full)), dmg = this.his.reduce(raw), need = this.need(l, t);
         this.foe[to][t].from(e).hit(m.x - e.x, m.z - e.z, 0.0, 0.0F, this.kbRes, true);
         this.fall(to, t, 2);
         this.ownFrom[to] = N + 1;
         this.ownUp[to] = N;
         this.protAt[to] = t + this.gap;
         this.lastRaw[to] = raw;
         boolean pop = dmg >= need;
         this.life[to] = pop ? 10.0F : Math.max(0.5F, need - dmg);
         this.popAt[to] = t;
         // Der dritte Crystal muss ohnehin auf das Ende vom Schutz warten: So lange kann der Blick beim Schlag bleiben
         int calm = this.lag < 3 ? LINGER : 0;
         this.obs0[to] = t + 1 + calm;
         this.cry0[to] = t + 1 + calm;
         // Der Obsidian kommt immer erst nach dem Schlag
         this.pre[to] = 999;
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
         this.left[to] = this.left[l];
         this.myLife[to] = this.myLife[l];
         this.mySaves[to] = this.mySaves[l];
         this.mySafe[to] = this.mySafe[l];
         this.myHurt[to] = this.myHurt[l];
         this.trail[to] = this.follow(l, true, 0L);
         double like = left == 2 && !pop && (this.popped || left < Math.min(this.goal, 3)) ? this.like : -0.02, v = (pop ? 1.0 : 0.0) + like - slip - (t < this.protAt[l] ? 0.01 + this.hasty : 0.0);
         int cut = this.split;
         this.split = l == 0 && cut == 0 ? 1 : cut;
         double more = this.search(to, pop ? left - 1 : left, l < 2 && !pop ? this.then : this.last3, Math.max(0.0, best - v));
         this.split = cut;
         // Der Schlag gehört nur dazu, wenn danach auch noch etwas kommt
         double less = like > 0.0 ? like * (1.0 - Math.min(1.0, more)) : 0.0;
         v += more - less;
         if (TRACE && l == 0) this.blow.append(String.format(java.util.Locale.ROOT, " t%d Wert %.2f (danach %.2f) gegen %.2f", t, v, more, best));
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
            q.bend = less - like;
            this.keep(l);
         }
      }

      return best;
   }

   // ---- Er ist zu weit weg: mit einer Enderperle hinterher

   /** Ein Wurf, wo und wann ich damit lande, und was danach noch geht. */
   public static final class Toss {
      public float yaw, pitch;
      /** Ab diesem Tick stehe ich dort. */
      public int at;
      public double x, y, z;
      /** So viele Totems platzen danach im Schnitt noch. */
      public double value;
      /** Ab wann ich ihn nach der Landung schlagen kann, nur bei leap(). */
      public int hit;
      /** Der erste Schritt nach der Landung. */
      public String then = "";
      double rough;
      /** Sie bleibt an ihm selbst hängen. Fliegt sie vorbei, lande ich so weit weg von hier. */
      double past;

      private boolean like(Toss o) {
         return Math.abs(this.at - o.at) < 2 && Math.abs(this.x - o.x) + Math.abs(this.y - o.y) + Math.abs(this.z - o.z) < 1.4;
      }

      @Override
      public String toString() {
         return String.format(java.util.Locale.ROOT, "Wurf %.1f %.1f, da in %d bei %.2f %.2f %.2f, Wert %.2f:%s%s", this.yaw, this.pitch, this.at, this.x, this.y, this.z, this.value, this.then, this.hit > 0 ? " Schlag in " + this.hit : "") + (this.past > 0.0 ? String.format(java.util.Locale.ROOT, " an ihm, sonst %.1f weiter", this.past) : "");
      }
   }

   /** So lange fliegt sie höchstens, und so viele Würfe werden ganz durchgerechnet. */
   private static final int AIR = 20, TOSSES = 5;
   private boolean tossing;
   /** Nur für Tests: was die Würfe gebracht hätten. */
   public String failed = "";
   private Flight mid;
   private Flight[] over;
   private final double[] low = new double[N + 1];

   /** Hier bin ich gerade gelandet, ohne Schwung. */
   private static void drop(Flight m, double x, double y, double z) {
      m.at(x, y, z);
      m.vx = m.vy = m.vz = 0.0;
      m.ground = m.run = m.stuck = false;
      m.rest = 0;
   }

   /**
    * Sucht den Wurf, nach dem noch am meisten geht. Nur gleich nach think().
    * in: ab wann ich werfen kann. aimed: nur so, wie ich gerade schaue. near: nur um diesen Wurf herum. null: Es lohnt sich keiner.
    */
   public Toss toss(int in, boolean aimed, Toss near) {
      return this.toss(in, aimed, near, WAIT ? 12 : 4);
   }

   /** ms: So lange darf die Suche höchstens dauern. */
   private Toss toss(int in, boolean aimed, Toss near, int ms) {
      if (this.jumpAt > 0 || this.enemy == null) {
         return null;
      }

      Flight[] mine = this.own[0];
      if (this.over == null) {
         this.over = new Flight[N + 1];

         for (int k = 0; k <= N; k++) {
            this.over[k] = this.body();
         }
      }

      for (double[] h : this.holes) {
         this.grid.dig(this.grid.crater(h[1], h[2], h[3]));
      }

      this.tossing = true;
      this.split = -1;
      this.until = nano() + ms * 1000000L;

      try {
         Toss[] best = new Toss[TOSSES];
         int from = Math.max(this.protAt[0] - this.brave, in + 3 + 2 * this.lag), most = Math.min(this.end[0], from + 20);

         for (int t = from; t <= most; t++) {
            Flight e = this.foe[0][t];
            this.low[t] = this.grid.floor(e.x - e.half, e.y, e.z - e.half, e.x + e.half, e.y + e.tall, e.z + e.half, 14.0);
         }

         this.sweep(best, mine, in, aimed, near, from, most, q -> this.rough(q, from, most));
         Toss top = null;
         this.failed = best[0] == null ? "kein Wurf landet nah genug, ab " + from + " bis " + most : "";

         for (Toss q : best) {
            if (q == null || top != null && nano() - this.until > 0L) {
               break;
            }

            this.tried = 0;
            this.trial(q, mine);
            if (TRACE) {
               Flight e = this.foe[0][Math.min(most, q.at + 1 + this.lag)];
               this.failed += String.format(java.util.Locale.ROOT, " %.0f/%.0f da in %d bei %.1f %.1f %.1f grob %.2f = %.2f%s;", q.yaw, q.pitch, q.at, q.x, q.y, q.z, q.rough, q.value,
                  q.value > 0.0 ? "" : String.format(java.util.Locale.ROOT, " (%s, er dann %.1f %.1f %.1f bis %d)", this.missing(), e.x, e.y, e.z, this.down[0]));
            }

            if (q.value > 0.0) {
               q.value *= this.sure(q, mine, in) * this.risk(q);
            }

            if (top == null || q.value > top.value) {
               top = q;
            }
         }

         return top != null && top.value > 0.0 ? top : null;
      } finally {
         this.own[0] = mine;
         this.tossing = false;
         this.split = 0;
         this.until = 0L;
         this.jumpAt = 0;
         this.close();
      }
   }

   /** Mein Wurf in so vielen Ticks: Er nimmt den Schwung mit, den ich dann habe. */
   private boolean soar(Toss q, Flight[] mine, int in) {
      Flight a = mine[in];
      double vx = in == 0 ? mc.player.getX() - mc.player.xo : a.x - mine[in - 1].x;
      double vy = a.ground ? 0.0 : in == 0 ? mc.player.getY() - mc.player.yo : a.y - mine[in - 1].y;
      double vz = in == 0 ? mc.player.getZ() - mc.player.zo : a.z - mine[in - 1].z;
      return this.soar(q, in, a.x, a.y + a.eye - 0.1F, a.z, vx, vy, vz);
   }

   /** Probiert alle Richtungen zu ihm hin durch und behält die Würfe, die am meisten versprechen. aimed: nur die, in die ich gerade schaue. */
   private void sweep(Toss[] best, Flight[] mine, int in, boolean aimed, Toss near, int from, int most, java.util.function.ToDoubleFunction<Toss> worth) {
      if (aimed) {
         Toss q = new Toss();
         q.yaw = mc.player.getYRot();
         q.pitch = mc.player.getXRot();
         boolean fine = this.soar(q, mine, in);
         if (fine) {
            q.rough = worth.applyAsDouble(q) * this.risk(q);
            best[0] = q.rough > 0.0 ? q : null;
         }

         return;
      }

      if (near != null) {
         for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
               this.probe(best, mine, in, near.yaw + i * 2.0F, near.pitch + j * 2.0F, worth);
            }
         }

         return;
      }

      Flight a = mine[in], f = this.foe[0][Math.min(from, most)];
      double c = Math.atan2(f.z - a.z, f.x - a.x), lo = 0.0, hi = 0.0;

      for (int t = from; t <= Math.min(most, from + 12); t += 3) {
         Flight e = this.foe[0][t];
         double w = Math.IEEEremainder(Math.atan2(e.z - a.z, e.x - a.x) - c, Math.PI * 2.0);
         lo = Math.min(lo, w);
         hi = Math.max(hi, w);
      }

      lo -= 0.21;
      hi += 0.21;
      int wide = Math.min(14, (int)Math.ceil((hi - lo) / 0.085));

      for (int i = 0; i <= wide; i++) {
         float yaw = (float)Math.toDegrees(c + lo + (hi - lo) * i / wide) - 90.0F;

         for (float pitch = -66.0F; pitch <= 42.0F; pitch += 4.0F) {
            this.probe(best, mine, in, yaw, pitch, worth);
         }
      }
   }

   private void probe(Toss[] best, Flight[] mine, int in, float yaw, float pitch, java.util.function.ToDoubleFunction<Toss> worth) {
      Toss q = new Toss();
      q.yaw = yaw;
      q.pitch = pitch;
      if (this.soar(q, mine, in)) {
         q.rough = worth.applyAsDouble(q) * this.risk(q);
         if (q.rough > 0.0) {
            rank(best, q);
         }
      }
   }

   /** Jeder Wurf streut etwas: Landet er dann ganz woanders, ist er weniger wert. */
   private double sure(Toss q, Flight[] mine, int in) {
      double off = 0.0;

      for (int i = 0; i < 4; i++) {
         Toss w = new Toss();
         w.yaw = q.yaw + (i == 0 ? 0.7F : i == 1 ? -0.7F : 0.0F);
         w.pitch = q.pitch + (i == 2 ? 0.7F : i == 3 ? -0.7F : 0.0F);
         off = Math.max(off, this.soar(w, mine, in) ? Math.sqrt((w.x - q.x) * (w.x - q.x) + (w.y - q.y) * (w.y - q.y) + (w.z - q.z) * (w.z - q.z)) + Math.abs(w.at - q.at) * 0.3 : 3.0);
      }

      return off > 2.0 ? 0.6 : off > 1.0 ? 0.88 : 0.97;
   }

   /**
    * Sucht den Wurf, nach dem ich ihn gleich wieder richtig schlagen kann: Ich lande dicht bei ihm, wenn er steht.
    * in: ab wann ich werfen kann. aimed: nur so, wie ich gerade schaue. loaded: ab wann der Schlag aufgeladen ist. Die besten zuerst, der Rest ist null.
    */
   public Toss[] leap(int in, boolean aimed, int loaded) {
      long now = Inv.now();
      this.read(now);
      this.jumpAt = 0;

      for (double[] h : this.holes) {
         this.grid.dig(this.grid.crater(h[1], h[2], h[3]));
      }

      try {
         this.base(now);
         Toss[] best = new Toss[TOSSES];
         int from = Math.max(this.prot, in + 4 + this.lag), most = N;

         while (from < most && !this.foe[0][from].ground) from++;

         this.sweep(best, this.own[0], in, aimed, null, from, most, q -> this.strikes(q, Math.max(this.prot, loaded)));

         for (Toss q : best) {
            if (q != null) {
               q.value = q.rough * this.sure(q, this.own[0], in);
            }
         }

         return best;
      } finally {
         this.close();
      }
   }

   /** Wie gut ich ihn nach dieser Landung schlagen kann, 0: gar nicht. Er muss dafür stehen, sonst hebt ihn der Schlag nicht. */
   private double strikes(Toss q, int loaded) {
      double y = this.grid.floor(q.x - 0.3, q.y, q.z - 0.3, q.x + 0.3, q.y + 1.8, q.z + 0.3, 5.0);
      if (y < q.y - 3.9 || hot(q, y)) {
         return 0.0;
      }

      // Bis der Sprint wieder da ist, dauert es nach der Landung etwa zwei Ticks
      Flight now = this.foe[0][0];
      for (int t = Math.max(q.at + 2, loaded); t <= Math.min(N, q.at + 14); t++) {
         Flight e = this.foe[0][t];
         // Steht er noch oben, läuft er vielleicht gar nicht über die Kante: nicht schon vor ihm hinunter
         if (now.ground && e.y < now.y - 1.1) {
            break;
         }

         double d = Math.hypot(e.x - q.x, e.z - q.z), go = Math.max(0.0, 0.27 * (t - q.at) - 0.35), up = e.y - y;
         if (e.ground && up < 1.1 && up > -1.6 && d < go + 2.2) {
            q.hit = t;
            return this.grid.sees(q.x, y + 1.5, q.z, e.x, e.y + 1.0, e.z) ? 1.3 - 0.02 * t - 0.2 * Math.max(0.0, 0.9 - d) - 0.1 * Math.abs(up) : 0.0;
         }
      }

      return 0.0;
   }

   /** So viel davon hat beim letzten chase nur die Zeit gekostet. */
   private double late;

   /** Zu Fuß geht von dieser Stufe aus keiner mehr: Reicht es mit einer Perle hinterher? Nur geschätzt, denn geworfen wird erst danach. */
   private double chase(int l, int left) {
      this.late = 0.0;
      int from = Math.max(this.start[l] + 1, this.tossIn), most = Math.min(this.end[l], this.down[l] + 1);
      if (this.tossIn > 900 || this.tossing || this.jumpAt > 0 || from + 4 + 2 * this.lag > most) {
         return 0.0;
      }

      Flight m = this.own(l, from);
      double best = 0.0;

      for (int t = Math.max(this.protAt[l] - this.brave, from + 4 + 2 * this.lag); t <= most; t++) {
         Flight e = this.foe(l, t);
         double up = e.y - this.grid.floor(e.x - e.half, e.y, e.z - e.half, e.x + e.half, e.y + e.tall, e.z + e.half, 8.0) - 1.0;
         double r = this.his.range(this.his.needed(this.need(l, t) + 1.0F));
         // Steht er am Boden, deckt ihn der Obsidian selbst ab
         if (up < -0.6 || r - 0.3 <= Math.abs(up)) {
            continue;
         }

         double far = Math.hypot(e.x - m.x, e.z - m.z) - Math.min(3.0, Math.sqrt(r * r - up * up) - 0.3) - 2.5;
         if (from + 1 + Math.max(3.0, Math.ceil(far / 1.4)) + 2 * this.lag <= t) {
            double v = 0.86 - (0.001 + this.hurry) * t + Math.min(0.0, up) * 0.4;
            if (v > best) {
               best = v;
               this.late = (this.hurry - 0.002) * t * (left > 1 ? 1.6 : 1.0);
            }
         }
      }

      return left > 1 ? best * 1.6 : best;
   }

   /** Behält die besten Würfe, die nicht fast gleich landen. */
   private static void rank(Toss[] best, Toss q) {
      for (int i = 0; i < best.length; i++) {
         Toss o = best[i];
         if (o == null || q.rough > o.rough) {
            int end = i;

            while (end < best.length - 1 && best[end] != null && !(best[end].like(q))) end++;

            for (int k = end; k > i; k--) {
               best[k] = best[k - 1];
            }

            best[i] = q;
            return;
         }

         if (o.like(q)) {
            return;
         }
      }
   }

   /** Fliegt sie genau wie im Spiel, bis sie anstößt. Der Server setzt mich dahin, wo sie einen Tick davor war. */
   private boolean soar(Toss q, int in, double x, double y, double z, double mx, double my, double mz) {
      float r = (float)(Math.PI / 180.0);
      double dx = -Mth.sin(q.yaw * r) * Mth.cos(q.pitch * r), dy = -Mth.sin(q.pitch * r), dz = Mth.cos(q.yaw * r) * Mth.cos(q.pitch * r), l = Math.sqrt(dx * dx + dy * dy + dz * dz);
      double vx = dx / l * 1.5 + mx, vy = dy / l * 1.5 + my, vz = dz / l * 1.5 + mz, x0 = x, z0 = z;

      for (int n = 1; n <= AIR && in + n < N - 6; n++) {
         vx *= 0.99F;
         vy = (vy - 0.03) * 0.99F;
         vz *= 0.99F;
         double nx = x + vx, ny = y + vy, nz = z + vz;
         if (this.pops(x, y, z, nx, ny, nz)) {
            return false;
         }

         boolean wall = !this.grid.sees(x, y, z, nx, ny, nz);
         if (wall || cuts(this.foe[0][in + n], Math.max(0.0, Math.min(0.3, (n - 2) / 20.0)), x, y, z, nx, ny, nz)) {
            q.x = x;
            q.y = y;
            q.z = z;
            q.past = wall ? 0.0 : this.past(x, y, z, vx, vy, vz);
            q.at = in + n - 1 + this.lag;
            // Nicht in eine Wand, und nicht dahin, wo es tief runtergeht
            return q.at < N - 4 && (x - x0) * (x - x0) + (z - z0) * (z - z0) > 6.0 && this.grid.free(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
         }

         x = nx;
         y = ny;
         z = nz;
      }

      return false;
   }

   /** Sie sollte ihn treffen, aber er ist nicht da: So viel weiter weg lande ich dann. */
   private double past(double x, double y, double z, double vx, double vy, double vz) {
      double x0 = x, y0 = y, z0 = z;

      for (int n = 0; n < 40; n++) {
         double nx = x + vx, ny = y + vy, nz = z + vz;
         if (!this.grid.sees(x, y, z, nx, ny, nz)) {
            return Math.sqrt((x - x0) * (x - x0) + (y - y0) * (y - y0) + (z - z0) * (z - z0)) + 0.01;
         }

         x = nx;
         y = ny;
         z = nz;
         vx *= 0.99F;
         vy = (vy - 0.03) * 0.99F;
         vz *= 0.99F;
      }

      return 99.0;
   }

   /** Wie sicher sie ihn trifft, wenn es darauf ankommt: Steht er, immer. Läuft er, kann er bis dahin abbiegen. */
   private double risk(Toss q) {
      if (q.past < 3.0) {
         return 1.0;
      }

      Flight a = this.foe[0][0], b = this.foe[0][Math.min(N, Math.max(0, q.at - this.lag))];
      double move = Math.hypot(b.x - a.x, b.z - a.z);
      return a.ground && b.ground ? 1.0 - Math.min(0.4, 0.25 * Math.max(0.0, move - 0.2)) : 0.9;
   }

   /** Lande ich dort in Lava, Feuer, Wasser oder einem Netz? floor: Höhe vom Boden darunter. */
   private static boolean hot(Toss q, double floor) {
      return Walker.hot(q.x - 0.3, floor, q.z - 0.3) || Walker.hot(q.x + 0.3, floor, q.z - 0.3) || Walker.hot(q.x - 0.3, floor, q.z + 0.3) || Walker.hot(q.x + 0.3, floor, q.z + 0.3);
   }

   /** Grob: Komme ich von dort bald nah genug an ihn heran? 0: nein. */
   private double rough(Toss q, int from, int most) {
      double f = this.grid.floor(q.x - 0.3, q.y, q.z - 0.3, q.x + 0.3, q.y + 1.8, q.z + 0.3, 9.0);
      if (q.y - f > 8.5 || hot(q, f)) {
         return 0.0;
      }

      double best = 0.0;

      for (int t = Math.max(from, q.at + 1 + this.lag); t <= most; t++) {
         Flight e = this.foe[0][t];
         double r = this.his.range(this.his.needed(this.need(0, t) + 1.0F) + (t >= this.protAt[0] - this.brave ? 0.0F : this.lastRaw[0]));
         double up = e.y - this.low[t] - 1.0, down = f - this.low[t];
         if (r <= Math.abs(up) || down > 4.0 || down < -3.0) {
            continue;
         }

         double d = Math.hypot(e.x - q.x, e.z - q.z), have = Math.sqrt(r * r - up * up) + 3.3 + 0.2 * Math.max(0, t - q.at - 4) - d;
         if (have > 0.0) {
            best = Math.max(best, 1.0 - 0.025 * (t - from) + 0.3 * Math.min(1.0, have) - (d < 1.3 ? 0.1 : 0.0));
         }
      }

      return best;
   }

   /** Ein Wurf ganz durchgerechnet: Ich stehe dann dort, und von da aus die normale Suche. */
   private void trial(Toss q, Flight[] mine) {
      if (this.mid == null) {
         this.mid = this.body();
      }

      this.mid.at(q.x, this.grid.floor(q.x - 0.3, q.y, q.z - 0.3, q.x + 0.3, q.y + 1.8, q.z + 0.3, 9.0), q.z);
      this.own[0] = this.over;
      this.jumpAt = q.at;
      this.face = Math.atan2(this.foe[0][q.at].z - q.z, this.foe[0][q.at].x - q.x);

      for (int k = 0; k <= N; k++) {
         if (k < q.at) {
            this.over[k].from(mine[k]);
         } else {
            Flight m = this.over[k].from(this.over[k - 1]);
            if (k == q.at) {
               drop(m, q.x, q.y, q.z);
            }

            this.steer(m, this.foe[0][Math.min(N, Math.min(this.down[0], k - 1 + LEAD))], this.stop);
            m.step();
         }
      }

      this.after.clear();
      this.missed = 0;
      java.util.Arrays.fill(this.miss, 0);
      this.open();
      this.trail[0] = -1;
      q.value = this.search(0, Math.min(this.goal, 3), this.goal > 1 ? 3 : 5, 0.0);
      if (q.value > 0.0) {
         // Wie bei worth(): nur die Totems zählen, sonst wäre es nicht mit dem Plan ohne Perle zu vergleichen
         for (int i = 0; i < this.lines[0]; i++) {
            q.value += (this.line[0][i].hit ? 0.0 : (this.hurry - 0.002) * this.line[0][i].at) + this.line[0][i].bend;
         }
      }

      if (q.value > 0.0 && TRACE) {
         StringBuilder b = new StringBuilder();

         for (int i = 0; i < this.lines[0]; i++) {
            b.append(' ').append(this.line[0][i]).append(this.line[0][i].where());
         }

         q.then = b.toString();
      }

      this.jumpAt = 0;
   }

   /** Die Perle ist schon in der Luft und jetzt hier: wie viele Ticks noch, und wo lande ich? null: gar nicht. */
   public double[] glide(Vec3 p, Vec3 v, int age) {
      double x = p.x, y = p.y, z = p.z, vx = v.x, vy = v.y, vz = v.z;

      for (int n = 1; n <= 60; n++) {
         vx *= 0.99F;
         vy = (vy - 0.03) * 0.99F;
         vz *= 0.99F;
         double nx = x + vx, ny = y + vy, nz = z + vz;
         if (!this.grid.sees(x, y, z, nx, ny, nz) || this.pops(x, y, z, nx, ny, nz) || cuts(Spots.ahead(this.enemy, Math.min(N, n - this.lag)), Math.max(0.0, Math.min(0.3, (age + n - 2) / 20.0)), x, y, z, nx, ny, nz)) {
            return new double[]{n, x, y, z};
         }

         x = nx;
         y = ny;
         z = nz;
      }

      return null;
   }

   // ---- Sieht mein Fadenkreuz die Stelle?

   private static boolean cuts(Flight e, double ox, double oy, double oz, double px, double py, double pz) {
      return cuts(e, 0.05, ox, oy, oz, px, py, pz);
   }

   private static boolean cuts(Flight e, double more, double ox, double oy, double oz, double px, double py, double pz) {
      double h = e.half + more;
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
         if (oy < e.y - more || oy > e.y + e.tall + more) return false;
      } else {
         double a = (e.y - more - oy) / d, b = (e.y + e.tall + more - oy) / d;
         t0 = Math.max(t0, Math.min(a, b));
         t1 = Math.min(t1, Math.max(a, b));
      }

      return t0 <= t1;
   }

   /**
    * Ist er beim Sprengen davor? Wo ihn der Server dabei sieht, weiß ich nur ungefähr: irgendwo zwischen der Stelle, an der er eben noch war, und
    * der letzten Meldung. Act.clear sprengt erst, wenn er auf dem ganzen Weg nicht in der Linie ist, also gilt das auch hier. Sonst steht der
    * Crystal da und geht nicht hoch, bevor er landet.
    */
   private boolean shields(int l, int k, double ox, double oy, double oz, double px, double py, double pz) {
      for (int j = k - 1; j <= k + 2; j++) {
         if (cuts(this.view(l, j), ox, oy, oz, px, py, pz)) {
            return true;
         }
      }

      return false;
   }

   /** Kann ich den Crystal in diesem Tick treffen, ohne dass er oder ein Block davor ist? */
   private boolean sight(int l, int k, Flight m, Spot s) {
      return this.sight(l, k, m, s, null) != null;
   }

   /** Wo am Crystal ich beim Sprengen hinschauen muss. Bis dahin sind er und ich ja schon wieder woanders. */
   public Vec3 peek(Shot s) {
      int k = Math.max(0, Math.min(N, s.at));
      Flight m = this.own(0, k);
      Vec3 look = Rot.look(), stay = this.stay(k, m, s.spot, look);
      return stay != null ? stay : this.sight(0, k, m, s.spot, look);
   }

   /** Liegt der Blick, so wie er ist, dann auch auf dem Crystal? Dann muss sich die Kamera gar nicht bewegen. */
   private Vec3 stay(int k, Flight m, Spot s, Vec3 look) {
      double ox = m.x, oy = m.y + m.eye, oz = m.z;
      Vec3 eye = new Vec3(ox, oy, oz);
      // Etwas kleiner, als er ist: Am Rand rutscht der Blick beim Laufen leicht ab
      net.minecraft.world.phys.AABB c = new net.minecraft.world.phys.AABB(s.cx - 0.85, s.cy + 0.05, s.cz - 0.85, s.cx + 0.85, s.cy + 1.85, s.cz + 0.85);
      Vec3 p = c.contains(eye) ? null : c.clip(eye, eye.add(look.scale(this.reach - 0.05))).orElse(null);
      if (p == null || this.shields(0, k, ox, oy, oz, p.x, p.y, p.z) || this.hidden(0, k, ox, oy, oz, p.x, p.y, p.z, s.live) || !this.grid.looks(ox, oy, oz, p.x, p.y, p.z)) {
         return null;
      }

      return p.add(look.scale(0.4));
   }

   /** Mit look: von allen freien Stellen die, zu der es am wenigsten zu drehen ist. */
   private Vec3 sight(int l, int k, Flight m, Spot s, Vec3 look) {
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
         if (far <= most && !this.shields(l, k, ox, oy, oz, ix, iy, iz) && !this.hidden(l, k, ox, oy, oz, ix, iy, iz, s.live) && this.grid.looks(ox, oy, oz, ix, iy, iz)) {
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
         boolean ok = s.tuft && this.tuft(l, o, m, e, s);

         for (int f = 0; f < 5 && !ok && !s.tuft; f++) {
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

   /** Wächst hier Gras, klickt man das Gras an und der Block ersetzt es. */
   private boolean tuft(int l, int k, Flight m, Flight e, Spot s) {
      double ox = m.x, oy = m.y + m.eye, oz = m.z, most = this.block - 0.05;
      double dx = s.tx - ox, dy = s.ty - oy, dz = s.tz - oz, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
      // Bis kurz vor das Gras muss der Blick frei sein
      double f = Math.max(0.0, d - 0.75) / d;
      return d <= most && !cuts(e, ox, oy, oz, s.tx, s.ty, s.tz) && !this.hidden(l, k, ox, oy, oz, s.tx, s.ty, s.tz, -1)
         && this.clear(s, true, ox, oy, oz, ox + dx * f, oy + dy * f, oz + dz * f);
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
      return inner && !s.lies ? this.grid.looks(ox, oy, oz, px, py, pz, s.pos()) : this.grid.looks(ox, oy, oz, px, py, pz);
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
      StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "Spur ich %.3f %.3f %.3f v %.3f %.3f %.3f %s%s%s w %.0f a %.0f s %.3f %.3f %.3f", p.x, p.y, p.z, v.x, v.y, v.z, mc.player.isSprinting() ? "s" : "", mc.player.onGround() ? "b" : "",
         mc.player.horizontalCollision ? "w" : "", mc.player.getYRot(), Math.toDegrees(this.face) - 90.0, Spots.mine().sx, Spots.mine().sy, Spots.mine().sz));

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

      return b.append(' ').append(Rot.state()).append(' ').append(Spots.timing(this.enemy)).toString();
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
