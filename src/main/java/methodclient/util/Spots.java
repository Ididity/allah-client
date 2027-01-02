package methodclient.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Spots {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Map<Integer, Trail> trails = new HashMap<>();

   private Spots() {
   }

   public static double floor(AABB var0) {
      int var1 = Mth.floor(var0.minX + 1.0E-4);
      int var2 = Mth.floor(var0.maxX - 1.0E-4);
      int var3 = Mth.floor(var0.minZ + 1.0E-4);
      int var4 = Mth.floor(var0.maxZ - 1.0E-4);
      int var5 = Mth.floor(var0.minY + 0.5);
      MutableBlockPos var6 = new MutableBlockPos();

      for (int var7 = 0; var7 < 12; var5--) {
         double var8 = Double.NEGATIVE_INFINITY;

         for (int var10 = var1; var10 <= var2; var10++) {
            for (int var11 = var3; var11 <= var4; var11++) {
               var6.set(var10, var5, var11);
               VoxelShape var12 = mc.level.getBlockState(var6).getCollisionShape(mc.level, var6);
               if (!var12.isEmpty()) {
                  double var13 = var5 + var12.max(Axis.Y);
                  if (var13 <= var0.minY + 0.51 && var13 > var8) {
                     var8 = var13;
                  }
               }
            }
         }

         if (var8 > Double.NEGATIVE_INFINITY) {
            return var8;
         }

         var7++;
      }

      return var0.minY - 12.0;
   }

   public static double floor(LivingEntity var0) {
      return floor(var0.getBoundingBox());
   }

   public static BlockPos support(AABB var0) {
      double var1 = floor(var0);
      int var3 = Mth.floor(var1 - 0.001);
      int var4 = Mth.floor(var0.minX + 1.0E-4);
      int var5 = Mth.floor(var0.maxX - 1.0E-4);
      int var6 = Mth.floor(var0.minZ + 1.0E-4);
      int var7 = Mth.floor(var0.maxZ - 1.0E-4);
      Vec3 var8 = var0.getCenter();
      BlockPos var9 = BlockPos.containing(var8.x, var3, var8.z);
      double var10 = Double.MAX_VALUE;

      for (int var12 = var4; var12 <= var5; var12++) {
         for (int var13 = var6; var13 <= var7; var13++) {
            BlockPos var14 = new BlockPos(var12, var3, var13);
            if (!mc.level.getBlockState(var14).getCollisionShape(mc.level, var14).isEmpty()) {
               double var15 = (var12 + 0.5 - var8.x) * (var12 + 0.5 - var8.x) + (var13 + 0.5 - var8.z) * (var13 + 0.5 - var8.z);
               if (var15 < var10) {
                  var10 = var15;
                  var9 = var14;
               }
            }
         }
      }

      return var9;
   }

   /** Die Stelle, die der Server zuletzt gemeldet hat. Das Bild hinkt etwas hinterher. */
   static Vec3 target(LivingEntity var0) {
      Vec3 base = var0.getPositionCodec().getBase();
      if (base != null && base.distanceToSqr(var0.position()) < 64.0) {
         return base;
      }

      InterpolationHandler var1 = var0.getInterpolation();
      return var1 != null && var1.hasActiveInterpolation() ? Compat.target(var1) : var0.position();
   }

   // ---- Verfolgen: jede Meldung vom Server landet hier

   public static void tick() {
      if (mc.level != null && mc.player != null) {
         Act.sprintTick();
         Grid.MAIN.next();
         measure();
         sent();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && l != mc.player) {
               Trail t = trails.get(l.getId());
               if (l.distanceToSqr(mc.player) > 1024.0) {
                  if (t != null) {
                     trails.remove(l.getId());
                  }
               } else {
                  if (t == null) {
                     trails.put(l.getId(), t = new Trail());
                  }

                  t.tick(l);
               }
            }
         }

         if (trails.size() > 128) {
            trails.keySet().removeIf(k -> mc.level.getEntity(k) == null);
         }
      } else {
         trails.clear();
         laid.clear();
      }
   }

   /** Gerade ist Pause: Meinen Takt so legen, dass meine Klicks nicht im selben Moment ankommen wie die Schritte von dem, der mir am nächsten steht. */
   public static void align() {
      Trail best = null;
      double far = 144.0;

      for (Player p : mc.level.players()) {
         double d = p.distanceToSqr(mc.player);
         if (p != mc.player && d < far && trails.get(p.getId()) != null) {
            far = d;
            best = trails.get(p.getId());
         }
      }

      if (best != null) {
         Beat.rests();
         best.align();
      }
   }

   /** Der Server hat seine Stelle gemeldet. ticks: so viele Server-Ticks seit der letzten Prüfung, 0 = unbekannt. */
   public static void moved(Entity e, int ticks, boolean ground) {
      Trail t = e == null ? null : trails.get(e.getId());
      if (t != null) {
         t.moved(e.getPositionCodec().getBase(), ticks, ground);
      }
   }

   /** Der Server hat seinen Schwung gemeldet. */
   public static void pushed(Entity e, Vec3 vel) {
      if (e != null && e == mc.player && !mine.expected(vel)) {
         mine.heard(vel.x, vel.y, vel.z, lag());
      }

      Trail t = e == null ? null : trails.get(e.getId());
      if (t != null) {
         t.pushed(e.getPositionCodec().getBase(), e.onGround(), vel);
      }
   }

   /** Der Server meldet, dass jemand voll getroffen wurde: von wem, und womit (bei einem Schlag dasselbe). */
   public static void felt(int id, int cause, int direct) {
      if (mc.player == null || mc.level == null || !(mc.level.getEntity(id) instanceof LivingEntity e)) {
         return;
      }

      boolean me = cause == mc.player.getId();
      // Manche Server sagen nicht dazu, von wem der Treffer war
      Dmg.felt(e, me ? direct == cause ? 1 : 2 : cause < 0 && direct < 0 ? 0 : -1);
      Trail t = me ? trails.get(id) : null;
      if (t != null) {
         t.felt(direct != cause);
      }
   }

   /** Der Server meldet, dass mein Crystal an dieser Stelle hochgegangen ist. */
   static void burst(Vec3 at) {
      trails.values().forEach(t -> t.burst(at));
   }

   /** Er wurde versetzt, die alte Bahn gilt nicht mehr. */
   public static void jumped(Entity e) {
      Trail t = e == null ? null : trails.get(e.getId());
      if (t != null) {
         t.reset();
      }
   }

   /** Mein Schlag auf ihn geht gerade raus. Vor dem Eintragen des Schadens rufen. */
   public static void hit(LivingEntity e) {
      Trail t = trails.get(e.getId());
      float raw = Dmg.meleeRaw(mc.player, e);
      if (t != null && raw > 0.0F) {
         boolean full = Dmg.full(e);
         boolean sprint = Act.sprints() && mc.player.getAttackStrengthScale(0.5F) > 0.9F;
         double extra = Inv.enchant(mc.player.getMainHandItem(), Enchantments.KNOCKBACK) * 0.5 + (sprint ? 0.5 : 0.0);
         if (sprint) {
            Act.sprintUsed();
         }

         // Mitten im Schutz bewegt ihn der Schlag nur, wenn der Server etwas anderes meldet
         struck = Inv.now();
         t.hit(mc.player.position(), extra, mc.player.getYRot(), kbRes(e), full, !full && (extra <= 0.0 || Dmg.counts(e, raw) <= 0.0F));
      }
   }

   /** Eine Explosion, die ich gerade auslöse. */
   public static void blast(LivingEntity e, Vec3 center, float seen, boolean full) {
      Trail t = trails.get(e.getId());
      if (t != null) {
         struck = Inv.now();
         t.blast(center, seen, Compat.clamp(e.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0), full);
      }
   }

   private static final Flight mine = new Flight();
   private static Object mineOf;
   private static float mineYaw;

   /** Ich selbst, mit dem Schwung, den sich der Server von mir merkt. Nur ablesen oder kopieren. */
   public static Flight mine() {
      return mine;
   }

   /** Meine Stelle ist gerade zum Server gegangen. */
   private static void sent() {
      net.minecraft.client.player.LocalPlayer p = mc.player;
      if (mineOf != p) {
         mineOf = p;
         mine.from(new Flight()).at(p.getX(), p.getY(), p.getZ());
         mine.ground = p.onGround();
         mine.human = mine.first = true;
      }

      mine.grid = Grid.MAIN;
      mine.half = p.getBbWidth() / 2.0;
      mine.tall = p.getBbHeight();
      mine.gravity = p.getAttributeValue(Attributes.GRAVITY);
      mine.floats = Dmg.level(p, net.minecraft.world.effect.MobEffects.SLOW_FALLING) > 0;
      mine.jump = p.getAttributeValue(Attributes.JUMP_STRENGTH);
      mine.delay = lag() - 1;
      mine.sent(p.getX(), p.getY(), p.getZ(), p.onGround(), Act.sprints(), mineYaw);
      mineYaw = p.getYRot();
   }

   /** Eine Explosion, die ich gerade auslöse, schiebt mich gleich weg. full: Ich nehme dabei vollen Schaden. */
   static void shove(double x, double y, double z, boolean full) {
      mine.push(x, y, z, full);
   }

   private static final Flight NONE = new Flight();

   /** Die Blöcke sind anders als gedacht: seinen Weg noch einmal rechnen. */
   static void afresh(LivingEntity e) {
      Trail t = e == null ? null : trails.get(e.getId());
      if (t != null) {
         t.afresh();
      }
   }

   /** Wie er auf dem Server ist, wenn dort etwas ankommt, das ich in k Ticks abschicke. Nur ablesen oder kopieren. */
   public static Flight ahead(LivingEntity e, int k) {
      Trail t = trails.get(e.getId());
      if (t != null) {
         return t.ahead(k);
      }

      Vec3 p = target(e), v = e.getDeltaMovement();
      NONE.at(p.x, p.y, p.z);
      NONE.vx = v.x;
      NONE.vy = v.y;
      NONE.vz = v.z;
      NONE.ground = e.onGround();
      NONE.half = e.getBbWidth() / 2.0;
      NONE.tall = e.getBbHeight();
      NONE.eye = e.getEyeHeight();
      return NONE;
   }

   /** In so vielen Ticks zeigt mein Bildschirm ihn so, wie ahead(e, 0) ihn rechnet. */
   public static int behind(LivingEntity e) {
      Trail t = trails.get(e.getId());
      return t == null ? lag() + 1 : t.behind();
   }

   /** Wo er in m Ticks auf meinem Bildschirm steht. Nur für m kleiner als behind(e). */
   public static Vec3 shown(LivingEntity e, int m) {
      Trail t = trails.get(e.getId());
      return t == null ? e.position().lerp(target(e), m / (double)behind(e)) : t.shown(m, e.position());
   }

   /** Ein Mensch, dessen eigenes Spiel ihn bewegt? */
   public static boolean human(LivingEntity e) {
      Trail t = trails.get(e.getId());
      return t != null && t.human();
   }

   /** So weit lag die Vorhersage bei ihm zuletzt daneben, in Blöcken. */
   public static double miss(LivingEntity e) {
      Trail t = trails.get(e.getId());
      return t == null ? 0.1 : t.miss();
   }

   /** So viele Ticks noch, bis feststeht, wann mein letzter Schlag angekommen ist. */
   public static int awaits(LivingEntity e) {
      Trail t = trails.get(e.getId());
      return t == null ? 0 : t.awaits();
   }

   /** Wie unklar ist gerade, wo er hinfliegt? 0: alles passt, 1: die letzte Meldung passte gar nicht. */
   public static double vague(LivingEntity e) {
      Trail t = trails.get(e.getId());
      return t == null ? 0.0 : t.vague();
   }

   public static Spots.State server(LivingEntity var0, int var1) {
      Flight g = ahead(var0, var1 - lag());
      return new Spots.State(g.pos(), g.vel());
   }

   public static Vec3 now(LivingEntity var0) {
      return server(var0, 0).pos();
   }

   public static Vec3 now(LivingEntity var0, int var1) {
      return server(var0, var1).pos();
   }

   public static AABB box(LivingEntity var0) {
      return var0.getBoundingBox().move(now(var0).subtract(var0.position()));
   }

   // ---- Ping in Ticks

   /** Die letzten drei gemessenen Zeiten auf diesem Server. Es zählt die mittlere, ein einzelner Ausreißer im Netz also nicht. */
   private static final class Times {
      private final int[] last = new int[3];
      private final long[] when = new long[3];
      private final long keep;
      private int n;
      private Object on;

      /** keep: So viele Ticks lang zählt eine Messung. */
      Times(long keep) {
         this.keep = keep;
      }

      void add(int ticks) {
         if (this.on != mc.getConnection()) {
            this.on = mc.getConnection();
            this.n = 0;
         }

         this.when[this.n % 3] = Inv.now();
         this.last[this.n++ % 3] = ticks;
      }

      /** So viele davon sind noch frisch. */
      int fresh() {
         int c = 0;

         while (c < Math.min(3, this.n) && this.on == mc.getConnection() && Inv.now() - this.when[(this.n - 1 - c) % 3] <= this.keep) {
            c++;
         }

         return c;
      }

      int middle() {
         int a = this.last[0], b = this.last[1], c = this.last[2];
         return this.fresh() < 3 ? this.last[(this.n - 1) % 3] : Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
      }

      /** Im Netz bleibt schnell mal etwas hängen, aber nichts kommt zu früh: Von zweien stimmt eher die kürzere. */
      int likely() {
         return this.fresh() == 2 ? Math.min(this.last[(this.n - 1) % 3], this.last[(this.n - 2) % 3]) : this.middle();
      }

      int most() {
         int m = 0;

         for (int i = this.fresh(); i > 0; i--) {
            m = Math.max(m, this.last[(this.n - i) % 3]);
         }

         return m;
      }
   }

   /** So viele Ticks früher als das, was man danach sieht, meldet der Server einen Treffer: null oder eins. */
   private static final Times leads = new Times(1000000L);
   private static boolean tells;
   private static Object tellsOf;

   /** Dieser Server sagt mir Bescheid, sobald ein Treffer von mir ankommt. */
   static void told() {
      tells = true;
      tellsOf = mc.getConnection();
   }

   static boolean tells() {
      return tells && tellsOf == mc.getConnection();
   }

   /** Erst jetzt sieht man es ihm an, gemeldet war es schon vor so vielen Ticks. */
   static void led(int ticks) {
      leads.add(ticks);
   }

   static int lead() {
      return Beat.good() || near() || leads.fresh() == 0 ? 0 : leads.middle();
   }

   /** So nah am Server liegt es nur daran, wie sein Takt zu meinem liegt, ob eine Meldung einen Tick früher oder später hier ist. */
   static boolean near() {
      ping();
      return usual < 2;
   }

   /** Wie ping(), aber bis man ihm einen Treffer von mir ansieht. */
   static int way() {
      return ping() + lead();
   }

   // ---- Klicks auf Blöcke bestätigt der Server alle, auch wenn er sie ablehnt

   private static int clicked = -1, answeredUpTo = -1;
   private static final int[] numbers = new int[64];
   private static final long[] clickedAt = new long[64];
   private static long answeredAt;
   private static Object clicksOf;

   /** Mein Klick auf einen Block geht mit dieser Nummer raus. */
   public static void clicked(int number) {
      if (clicksOf != mc.getConnection()) {
         clicksOf = mc.getConnection();
         answeredUpTo = -1;
      }

      clicked = number;
      numbers[number & 63] = number;
      clickedAt[number & 63] = Inv.now();
   }

   /** Der Server hat alle Klicks bis zu dieser Nummer bearbeitet. */
   public static void answered(int number) {
      if (number > answeredUpTo && number >= 0 && numbers[number & 63] == number && clicksOf == mc.getConnection()) {
         acks.add((int)Math.max(0L, Math.min(20L, Inv.now() - clickedAt[number & 63] - 1L)));
         Beat.answered(clickedAt[number & 63], Beat.beat(), Double.NaN);
         pingTick = -1L;
      }

      answeredUpTo = Math.max(answeredUpTo, number);
      answeredAt = Inv.now();
   }

   /** Die Nummer vom letzten Klick auf einen Block. Unter 0: Es gibt keine. */
   public static int click() {
      return clicked;
   }

   /** Bestätigt dieser Server Klicks überhaupt? */
   public static boolean confirms() {
      return answeredUpTo >= 0 && clicksOf == mc.getConnection();
   }

   /** Ist dieser Klick beim Server durch? Was daraus geworden ist, war dann schon da oder kommt nicht mehr. */
   public static boolean done(int number) {
      return number >= 0 && clicksOf == mc.getConnection() && (number < answeredUpTo || number == answeredUpTo && Inv.now() > answeredAt);
   }

   private static final Map<BlockPos, Long> laid = new HashMap<>();
   /** So lange zählt eine gemessene Zeit. Danach gilt wieder der Ping aus der Spielerliste. */
   private static final long FRESH = 400L;
   /** Vom Klick, bis der Crystal da ist, und vom Schlag, bis der Server ihn meldet. */
   private static final Times trips = new Times(FRESH);
   /** Vom Klick auf einen Block, bis der Server ihn bestätigt. */
   private static final Times acks = new Times(FRESH);
   private static int drift;
   private static int driftPing;
   private static long driftTick;
   /** Wie ping(), aber ohne das, was der letzte Schlag verschoben hat. */
   private static int usual;
   /** So lange bewegt ihn ein Treffer von mir ungefähr noch. */
   private static final long FLIES = 20L;
   private static long struck = -100000L;

   /** Fliegt gerade jemand durch einen Treffer von mir? */
   private static boolean flying() {
      return Inv.now() - struck < FLIES;
   }
   private static long pingTick = -1L;
   private static int ping;

   /** Ein Crystal von mir: bis er auftaucht, dauert es genau einmal hin und zurück. */
   public static void placed(BlockPos base) {
      laid.put(base.above().immutable(), Inv.now());
   }

   private static void measure() {
      if (laid.isEmpty()) {
         return;
      }

      long now = Inv.now();
      laid.values().removeIf(t -> now - t > 15L);

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal c && c.tickCount <= 1) {
            Long t = laid.remove(c.blockPosition());
            if (t != null && now - t >= 1L) {
               trips.add((int)(now - t) - 1);
               Learn.answered((int)(now - t) - 1 - (int)Math.round((latency(mc.player) + 10) / 50.0));
               pingTick = -1L;
            }
         }
      }
   }

   /** Der Server hat gemeldet, dass mein Schlag oder mein Crystal angekommen ist. Was ich danach schicke, braucht genauso lange. */
   static void landed(int ticks) {
      trips.add(ticks);
      if (!Beat.good() && ticks != usual && Math.abs(ticks - usual) < 2) {
         usual = ticks;
         drift = 0;
      }

      pingTick = -1L;
   }

   static int latency(LivingEntity e) {
      PlayerInfo i = e instanceof Player && mc.getConnection() != null ? mc.getConnection().getPlayerInfo(e.getUUID()) : null;
      return i == null ? 0 : i.getLatency();
   }

   /** Mein Schlag kam später oder früher an als gedacht. */
   static void drift(int by) {
      drift = Math.max(-2, Math.min(3, drift + by));
      driftPing = latency(mc.player);
      driftTick = Inv.now();
      pingTick = -1L;
   }

   /** So viele Ticks braucht etwas von mir zum Server und seine Antwort zurück. 0 = im nächsten Tick ist sie da. */
   public static int ping() {
      if (pingTick != Inv.now()) {
         pingTick = Inv.now();
         int real = latency(mc.player);
         int p = (int)Math.round((real + 10) / 50.0) + Learn.late();
         if (drift != 0 && (Math.abs(real - driftPing) > 35 || pingTick - driftTick > FRESH || !flying() && trips.fresh() > 0)) {
            drift = 0;
         }

         // Die Bestätigung kommt mit dem Crystal oder einen Tick danach, nie davor
         int a = acks.fresh() < 3 ? p : acks.middle();
         p = a < p ? a : Math.max(p, a - 1);
         // Eine einzige Antwort, die viel später kam als der Ping sagt, kann auch im Netz hängen geblieben sein. Ohne Ping gilt sie trotzdem
         int n = trips.fresh(), c = n == 0 ? p : trips.likely();
         if (n > 1 || c < p + 2 || real <= 0) {
            p = c;
         }

         if (Beat.good()) {
            // In Millisekunden gemessen, das springt nicht
            p = Beat.way();
            drift = 0;
         }

         // Solange er durch mich fliegt, bleibt es dabei: Mein nächster Klick braucht so lange wie der Treffer. Ein Tick mehr oder weniger liegt nur daran, wie die Takte liegen
         if (!flying() || Math.abs(p - usual) > 1) {
            usual = Math.max(0, p);
         }

         ping = Math.max(0, Math.min(10, usual + drift));
      }

      return ping;
   }

   /** Nur für Tests: womit gerade gerechnet wird und wie spät es genau ist. */
   static String timing(LivingEntity e) {
      Trail t = trails.get(e.getId());
      return String.format(java.util.Locale.ROOT, "uhr %.2f ping %d schub %d alt %d antworten %d %s", System.nanoTime() / 1.0E6, ping(), drift, t == null ? -1 : t.age(), trips.n, java.util.Arrays.toString(trips.last) + java.util.Arrays.toString(acks.last));
   }

   /** So viele Ticks länger als sonst hat zuletzt eine Antwort vom Server gebraucht. */
   public static int shaky() {
      return Math.max(0, Math.min(3, trips.most() - ping()));
   }

   /** Ticks, bis der Server etwas von mir mitbekommt. */
   public static int lag() {
      return 1 + ping();
   }

   /** Steht oder fliegt gleich jemand in diesem Platz? Dann würde der Server den Block ablehnen und er verschwindet wieder. */
   public static boolean coming(BlockPos p) {
      AABB b = new AABB(p);
      int n = lag() + 1;

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof LivingEntity l && l.isAlive() && !l.isSpectator() && l.distanceToSqr(Vec3.atCenterOf(p)) < 64.0) {
            Vec3 v = l.getDeltaMovement();

            for (int k = 0; k <= n; k++) {
               Vec3 to = l == mc.player ? v.multiply(k, 0.0, k) : now(l, k).subtract(l.position());
               if (l.getBoundingBox().inflate(0.05, 0.0, 0.05).move(to).intersects(b)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean frozen(LivingEntity var0) {
      return var0 instanceof Mob var1 && var1.isNoAi();
   }

   // ---- Flugbahn nach einem Schlag oder einer Explosion

   private static final Flight S = new Flight();

   public static Vec3 predict(LivingEntity var0, int var1, double var2, double var4) {
      return state(var0, var1, var2, var4).pos();
   }

   private static void strike(Flight g, LivingEntity e, double kb, double extra) {
      if (kb > 0.0) {
         float yaw = Inv.now() - hitTick <= 5L ? hitYaw : mc.player.getYRot();
         g.hit(mc.player.getX() - g.x, mc.player.getZ() - g.z, extra, yaw, kbRes(e), true);
      }
   }

   /** Seine Bahn für die nächsten n Ticks. Mit kb: als träfe ihn jetzt mein Schlag. */
   public static List<Spots.State> path(LivingEntity var0, int var1, double var2, double var4) {
      List<Spots.State> l = new ArrayList<>();
      int lag = lag();
      Flight g = S.from(ahead(var0, -lag));

      for (int k = 1; k <= var1; k++) {
         if (k <= lag) {
            g = S.from(ahead(var0, k - lag));
            if (k == lag) {
               strike(g, var0, var2, var4);
            }
         } else {
            g.step();
         }

         l.add(new Spots.State(g.pos(), g.vel()));
      }

      return l;
   }

   private static float hitYaw;
   private static long hitTick = -100L;

   /** Der Rückstoß geht dahin, wohin ich beim Schlag geschaut habe, auch wenn ich mich danach schon wegdrehe. */
   public static void struck() {
      hitYaw = mc.player.getYRot();
      hitTick = Inv.now();
   }

   public static Spots.State state(LivingEntity var0, int var1, double var2, double var4) {
      int lag = lag();
      Flight g = S.from(ahead(var0, Math.min(var1, lag) - lag));
      if (var1 >= lag) {
         strike(g, var0, var2, var4);

         for (int k = lag; k < var1; k++) {
            g.step();
         }
      }

      return new Spots.State(g.pos(), g.vel());
   }

   private static Flight body(AABB b, Vec3 pos, Vec3 vel) {
      Flight g = S.from(NONE);
      g.half = b.getXsize() / 2.0;
      g.tall = b.getYsize();
      g.eye = g.tall * 0.9;
      g.human = false;
      g.ix = g.iz = 0.0;
      g.at(pos.x, pos.y, pos.z);
      g.vx = vel.x;
      g.vy = vel.y;
      g.vz = vel.z;
      g.ground = Grid.MAIN.slide(1, pos.x - g.half, pos.y, pos.z - g.half, pos.x + g.half, pos.y + g.tall, pos.z + g.half, -0.001) > -0.0009;
      return g;
   }

   public static Spots.State fly(AABB var0, Vec3 var1, Vec3 var2, int var3) {
      Flight g = body(var0, var1, var2);

      for (int k = 0; k < var3; k++) {
         g.step();
      }

      return new Spots.State(g.pos(), g.vel());
   }

   public static Spots.State blast(LivingEntity var0, Vec3 var1, Vec3 var2, Vec3 var3, float var4, int var5) {
      return blast(var0, var1, var2, var3, var4, var5, null);
   }

   public static Spots.State blast(LivingEntity var0, Vec3 var1, Vec3 var2, Vec3 var3, float var4, int var5, BlockPos var6) {
      if (frozen(var0)) {
         return new Spots.State(var1, Vec3.ZERO);
      }

      double far = var1.distanceTo(var3) / (var4 * 2.0F);
      Vec3 to = new Vec3(var1.x - var3.x, var1.y + var0.getEyeHeight() - var3.y, var1.z - var3.z);
      if (far < 1.0 && to.lengthSqr() > 1.0E-6) {
         double seen = Dmg.exposure(var3, var0.getBoundingBox().move(var1.subtract(var0.position())), var6);
         double free = 1.0 - Compat.clamp(var0.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0, 1.0);
         var2 = var2.add(to.normalize().scale((1.0 - far) * seen * free));
      }

      return fly(var0.getBoundingBox(), var1, var2, var5);
   }

   /** Mit wie viel Schwung nach oben fliegt er los, wenn ihn mein Schlag in n Ticks trifft? */
   public static double lift(LivingEntity e, int n, double extra) {
      Flight g = S.from(ahead(e, n - lag()));
      if (g.ground) {
         return hop(e, extra);
      }

      return g.human ? g.sy : g.vy;
   }

   /** Der Schwung nach oben, wenn er beim Schlag am Boden steht. */
   public static double hop(LivingEntity e, double extra) {
      double free = 1.0 - kbRes(e), y = 0.4 * free;
      return extra > 0.0 ? Math.min(0.4, y / 2.0 + extra * free) : y;
   }

   public static double kbRes(LivingEntity var0) {
      double var1 = 0.0;

      for (EquipmentSlot var6 : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         var1 += Inv.attribute(var0.getItemBySlot(var6), var6, Attributes.KNOCKBACK_RESISTANCE);
      }

      return Compat.clamp(Math.max(var0.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), var1), 0.0, 1.0);
   }

   public static Vec3 knockback(Vec3 var0, double var1, double var3, double var5, boolean var7) {
      Vec3 var8 = new Vec3(var3, 0.0, var5);
      if (!(var8.lengthSqr() < 1.0E-6) && !(var1 <= 0.0)) {
         var8 = var8.normalize().scale(var1);
         return new Vec3(var0.x / 2.0 - var8.x, var7 ? Math.min(0.4, var0.y / 2.0 + var1) : var0.y, var0.z / 2.0 - var8.z);
      } else {
         return var0;
      }
   }

   public static double extraKnock() {
      if (mc.player == null) {
         return 0.0;
      }

      int var0 = (mc.player.isSprinting() ? 1 : 0) + Inv.enchant(mc.player.getMainHandItem(), Enchantments.KNOCKBACK);
      return var0 * 0.5;
   }

   public record State(Vec3 pos, Vec3 vel) {
   }
}
