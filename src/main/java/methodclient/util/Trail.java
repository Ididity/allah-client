package methodclient.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Verfolgt einen Gegner: rechnet ihn Tick für Tick mit und gleicht das mit jeder Meldung vom Server ab.
 * Passt eine Meldung nicht, wird gesucht, was dazu passt: er lenkt anders, ist gesprungen oder mein Schlag kam etwas früher oder später an.
 */
public final class Trail {
   private static final Minecraft mc = Minecraft.getInstance();
   //#if >=26.4
   /** Ab 26.4 schickt der Server die Stelle erst nach der Bewegung des Ticks, davor war es die von vorher. */
   private static final boolean AFTER = true;
   //#else
   private static final boolean AFTER = false;
   //#endif
   private static final int FAR = 48;
   private static final boolean SPUR = Boolean.getBoolean("methodclient.spur");
   private static final Flight A = new Flight();
   private static final Flight B = new Flight();
   private static final Flight C = new Flight();
   /** So viele Millisekunden mehr als sein Ping vergehen, bis sein Spiel auf etwas reagiert hat. */
   private static final double OWN = 5.0;
   private static final Map<UUID, Habit> habits = new HashMap<>();

   /** Was über einen Spieler schon bekannt ist, auch wenn er kurz weg war. */
   private static final class Habit {
      Boolean human;
      /** Vom letzten Mal, nur als erster Verdacht. */
      Boolean guess;
      /** So viele Ticks, bis zu sehen ist, dass ihn etwas getroffen hat. */
      int delay;
      /** Selbst gemessen, nicht nur aus seinem Ping geschätzt? */
      boolean sure;
      /** Kommt seine Bewegung beim Server vor meinen Paketen vom selben Tick an? */
      boolean first = Boolean.getBoolean("methodclient.first");
      /** Hat das schon eine Explosion gezeigt? Die ist eindeutig, die Richtung nach einem Schlag nicht ganz. */
      boolean shown;
      /** So lange hat er bei den letzten Treffern gebraucht, bis man es gesehen hat. */
      final int[] past = new int[5];
      int count;
      /** Wann seine Schritte beim Server ankommen (Beat.lead): Jede Explosion zeigt, wie viele davon der Server schon hatte, und jede Meldung auch. */
      final Beat.Votes leads = new Beat.Votes();
      /** Und ab wann ihn bewegt, was ihn getroffen hat (Beat.sum). */
      final Beat.Votes sums = new Beat.Votes();
      private int epoch;

      /** Auf einem anderen Server liegt alles anders. */
      private void fresh() {
         if (this.epoch != Beat.epoch()) {
            this.epoch = Beat.epoch();
            this.leads.clear();
            this.sums.clear();
         }
      }

      /** ping: seiner, damit lässt sich das eine aus dem anderen schätzen, solange noch wenig gemessen ist. */
      double lead(int ping) {
         this.fresh();
         double d = ping > 0 ? this.sums.value(Double.NaN) - ping - OWN : Double.NaN;
         return this.leads.any() ? this.leads.value(d) : d;
      }

      double sum(int ping) {
         this.fresh();
         double d = ping > 0 ? this.leads.value(Double.NaN) + ping + OWN : Double.NaN;
         return this.sums.any() ? this.sums.value(d) : d;
      }

      /** Ein einzelner Ausreißer im Netz soll nicht alles verschieben: Es zählt der mittlere Wert. */
      void note(int ticks) {
         this.past[this.count++ % this.past.length] = ticks;
         int n = Math.min(this.count, this.past.length);
         int[] s = java.util.Arrays.copyOf(this.past, n);
         java.util.Arrays.sort(s);
         this.delay = Math.max(1, n < 3 ? ticks : s[n / 2]);
         this.sure = true;
      }
   }

   /** Etwas, das ich ihm angetan habe. Bis der Server es bekommt, vergeht noch etwas. */
   private static final class Deed {
      final long tick;
      final boolean blast;
      final double x, y, z, extra, resist, seen;
      final float yaw;
      boolean full;
      /** Zählt wohl gar nicht, außer der Server meldet es doch. */
      boolean idle;
      /** In diesem Tick hat der Server gemeldet, dass es angekommen ist. Unter 0: noch nicht. */
      long came = -1L;
      /** Und ab dieser Meldung sieht man es ihm an. Unter 0: noch nicht. */
      long shown = -1L;
      /** Nach der Uhr: Es ist gemeldet, und damit steht fest, wann es ankam. So, als hätte ich es dann abgeschickt, und in diesem Tick vom Server. */
      boolean exact;
      double sent;
      long beat;
      /** Der Schwung danach hat sogar gezeigt, wie viele Schritte von ihm der Server da schon hatte. */
      boolean placed;
      long after;

      Deed(boolean blast, double x, double y, double z, double extra, float yaw, double resist, double seen, boolean full) {
         this.tick = Inv.now();
         this.blast = blast;
         this.x = x;
         this.y = y;
         this.z = z;
         this.extra = extra;
         this.yaw = yaw;
         this.resist = resist;
         this.seen = seen;
         this.full = full;
      }

      /** Meldet der Server das, wenn es ankommt? Einen Treffer mitten im Schutz nicht. */
      boolean tells() {
         return Spots.tells() && (this.blast || this.full);
      }
   }

   /** Das hat der Server über einen Treffer von mir gemeldet. */
   private record Sign(boolean blast, Vec3 at, long beat, double time) {
   }

   private record Seen(double x, double y, double z, int ticks, boolean ground, Vec3 vel, boolean moved, long beat) {
   }

   private final Flight f = new Flight();
   private long at;
   private boolean ready;
   private Habit habit = new Habit();
   private UUID id = new UUID(0L, 0L);
   private final List<Deed> deeds = new ArrayList<>();
   private final List<Seen> news = new ArrayList<>();
   private final List<Sign> signs = new ArrayList<>();
   /** Zuletzt hat ihn in diesem Tick eine Explosion von mir voll getroffen. */
   private long burnt = -100L;
   /** So wenig passte die letzte Meldung: 0 genau wie gerechnet, 1 gar nicht. */
   private double vague;
   private int used;
   private long landed = -100L;
   private long quiet;
   private int late;
   /** Um so viel lag die Rechnung zuletzt daneben, in Blöcken pro Meldung. */
   private double miss = 0.02;
   private double most = 0.13;

   private final Flight[] way = new Flight[FAR];
   private int done;
   private long wayTick = -1L;

   /** Neue Meldung vom Server, wird im nächsten Tick verarbeitet. ticks: so viele Server-Ticks seit der letzten, 0 = unbekannt. */
   void moved(Vec3 p, int ticks, boolean ground) {
      Seen last = this.last();
      if (last != null && !last.moved()) {
         this.news.set(this.news.size() - 1, new Seen(p.x, p.y, p.z, ticks, ground, last.vel(), true, last.beat()));
      } else {
         this.news.add(new Seen(p.x, p.y, p.z, ticks, ground, null, true, Beat.beat()));
      }
   }

   void pushed(Vec3 p, boolean ground, Vec3 vel) {
      Seen last = this.last();
      if (last != null) {
         this.news.set(this.news.size() - 1, new Seen(last.x(), last.y(), last.z(), last.ticks(), last.ground(), vel, last.moved(), last.beat()));
      } else {
         this.news.add(new Seen(p.x, p.y, p.z, 0, ground, vel, false, Beat.beat()));
      }
   }

   /** Die letzte Meldung, wenn das hier noch dazu gehört. */
   private Seen last() {
      Seen s = this.news.isEmpty() ? null : this.news.get(this.news.size() - 1);
      return s != null && Beat.good() && s.beat() != Beat.beat() ? null : s;
   }

   void reset() {
      this.ready = false;
      this.news.clear();
      this.signs.clear();
      this.deeds.clear();
      this.vague = 0.0;
      this.wayTick = -1L;
   }

   void hit(Vec3 me, double extra, float yaw, double resist, boolean full, boolean idle) {
      Deed d = new Deed(false, me.x, me.y, me.z, extra, yaw, resist, 1.0, full);
      d.idle = idle;
      this.deeds.add(d);
      this.wayTick = -1L;
   }

   void afresh() {
      this.wayTick = -1L;
   }

   void blast(Vec3 center, double seen, double resist, boolean full) {
      this.deeds.add(new Deed(true, center.x, center.y, center.z, 0.0, 0.0F, resist, seen, full));
      this.wayTick = -1L;
   }

   /** Der Server meldet einen vollen Treffer von mir an ihm. blast: mit einer Explosion. */
   void felt(boolean blast) {
      this.signs.add(new Sign(blast, null, Beat.beat(), Beat.time()));
   }

   /** Der Server meldet, dass mein Crystal an dieser Stelle hochgegangen ist. */
   void burst(Vec3 at) {
      this.signs.add(new Sign(true, at, Beat.beat(), Beat.time()));
   }

   /** Wie unklar ist gerade, wo er hinfliegt? 0: alles passt, 1: die letzte Meldung passte gar nicht. */
   double vague() {
      return Math.max(this.vague, this.f.human && this.f.split() ? 0.5 : 0.0);
   }

   /** So viele Ticks noch, bis der Server meinen Schlag gemeldet haben müsste. 0: Er ist schon angekommen, oder dieser Server sagt nichts. */
   int awaits() {
      long most = 0L;

      for (Deed d : this.deeds) {
         if (!d.blast && !d.idle && d.came < 0L && d.tells()) {
            most = Math.max(most, Math.max(Spots.near() ? 0L : 1L, d.tick + 1L + Spots.ping() - Inv.now()));
         }
      }

      return (int)most;
   }

   /** Ist er ein Mensch mit eigenem Spiel oder bewegt ihn der Server selbst? */
   boolean human() {
      return this.f.human;
   }

   double miss() {
      return this.miss;
   }

   private boolean early() {
      return this.f.human ? !this.f.first : AFTER;
   }

   /** Einmal pro Tick, bevor die Module laufen. */
   void tick(LivingEntity e) {
      long now = Inv.now();
      this.body(e);
      if (!this.ready) {
         this.news.clear();
         Vec3 p = Spots.target(e), v = e.getDeltaMovement();
         this.f.at(p.x, p.y, p.z);
         this.f.vx = v.x;
         this.f.vy = e.onGround() ? Flight.REST : v.y;
         this.f.vz = v.z;
         this.f.ground = e.onGround();
         this.f.forget();
         this.f.mark();
         this.at = now;
         this.ready = true;
         this.clock = false;
      }

      this.sync();
      this.hear(now);

      for (int i = 0; i < this.news.size(); i++) {
         if (this.clock) {
            this.meet(this.news.get(i));
            this.sync();
         } else {
            this.take(this.news.get(i), now);
         }
      }

      this.news.clear();
      this.deeds.removeIf(d -> now - d.tick > 12L + Spots.ping() || d.came < 0L && d.tells() && now > d.tick + 3L + Spots.ping() + (long)Math.ceil(Pace.slow()));
      long still = now - this.at;
      if (still > 6L && !this.f.frozen && (Math.abs(this.f.vx) + Math.abs(this.f.vz) > 0.01 || !this.f.ground)) {
         // Lange nichts gehört: er steht still oder das Netz hängt, dann nicht ins Blaue weiterrechnen
         if (this.quiet++ > 2L) {
            this.f.vx = this.f.vz = this.f.ix = this.f.iz = 0.0;
            if (this.f.ground || still > 20L) {
               this.at = now;
               if (this.clock) {
                  this.anchor(Beat.last());
               }
            }
         }
      } else {
         this.quiet = 0L;
         if (this.clock && still > 3L && stands(this.f) && !this.f.pending() && this.deeds.isEmpty()) {
            // Solange er steht, meldet der Server nichts
            this.at = now;
            this.anchor(Beat.last());
         }
      }
   }

   /** Der Server hat gemeldet, was von mir angekommen ist. Das ist genauer als jede Schätzung aus dem Ping. */
   private void hear(long now) {
      for (Sign s : this.signs) {
         if (s.blast && s.at == null) {
            this.burnt = now;
         }
      }

      for (Sign s : this.signs) {
         if (s.blast && s.at == null) {
            continue;
         }

         int best = -1;
         long off = 99L;

         for (int i = 0; i < this.deeds.size(); i++) {
            Deed d = this.deeds.get(i);
            long o = Math.abs(now - d.tick - 1L - Spots.ping());
            if (d.idle) {
               // Der sollte gar nicht zählen: nur, wenn sonst nichts passt
               o += 3L;
            }

            if (d.came < 0L && d.blast == s.blast && now > d.tick && o < off && (s.at == null || s.at.distanceToSqr(d.x, d.y, d.z) < 0.25)) {
               best = i;
               off = o;
            }
         }

         if (best >= 0) {
            Deed d = this.deeds.get(best);
            d.came = now;
            d.idle = false;
            Beat.answered(d.tick, s.beat, s.time);
            Spots.landed((int)Math.max(0L, now - d.tick - 1L));
            d.full = !d.blast || now - this.burnt <= 1L;
            Spots.told();

            // Alles kommt der Reihe nach an: Was davor nicht gemeldet wurde, hat der Server nicht gezählt
            for (int i = best - 1; i >= 0; i--) {
               if (this.deeds.get(i).came < 0L && this.deeds.get(i).tells()) {
                  this.deeds.remove(i);
               }
            }

            this.sync();
            if (this.clock) {
               d.exact = true;
               d.sent = Beat.sent(d.tick, s.time);
               d.beat = Double.isNaN(s.time) ? s.beat : Beat.lands(d.sent);
            }

            this.wayTick = -1L;
         }
      }

      this.signs.clear();
   }

   /** Ab welcher Meldung man es ihm ansieht. Gibt der Server Bescheid und hat es noch nicht getan, ist es noch unterwegs. */
   private static long lands(Deed d, long now) {
      long t = d.tick + 1L + Spots.way();
      if (Spots.near()) {
         // Hier verschiebt sich höchstens, wann ich etwas sehe. Zwischen dem Schlag und meinem nächsten Klick liegt beim Server gleich viel Zeit wie bei mir
         return t;
      }

      if (d.came >= 0L) {
         return d.shown >= 0L ? d.shown : d.came + Spots.lead();
      }

      return d.tells() ? Math.max(t, now + 1L + Spots.lead()) : t;
   }

   /** Was sich an ihm selbst ändert: Größe, Tempo, Zustand. */
   private void body(LivingEntity e) {
      Flight g = this.f;
      boolean player = e instanceof Player;
      g.half = e.getBbWidth() / 2.0;
      g.tall = e.getBbHeight();
      g.eye = e.getEyeHeight();
      g.mob = !player;
      g.frozen = Spots.frozen(e);
      g.gravity = e.getAttributeValue(Attributes.GRAVITY);
      g.up = e.getAttributeValue(Attributes.STEP_HEIGHT);
      g.jump = e.getAttributeValue(Attributes.JUMP_STRENGTH);
      g.floats = Dmg.level(e, MobEffects.SLOW_FALLING) > 0;
      // Im tiefen Wasser schwimmt er, wohin er will. Im flachen läuft er nur langsamer, das wird mitgerechnet
      g.odd = e.isInWater() && !g.ground && g.grid.floor(g.x - g.half, g.y, g.z - g.half, g.x + g.half, g.y + g.tall, g.z + g.half, 1.6) < g.y - 1.5
         || e.isInLava() || e.onClimbable() || e.isFallFlying() || e.isPassenger() || e.isNoGravity() || Dmg.level(e, MobEffects.LEVITATION) > 0
         || player && ((Player)e).getAbilities().flying;
      double speed = e.getAttributeValue(Attributes.MOVEMENT_SPEED);
      this.most = player ? Math.max(0.13, speed * (e.isSprinting() ? 1.0 : 1.3)) * 1.02 : Math.max(0.15, speed * 1.5);
      if (e.isSprinting()) {
         double r = e.getYRot() * Math.PI / 180.0;
         g.jx = -Math.sin(r) * 0.2;
         g.jz = Math.cos(r) * 0.2;
      } else {
         g.jx = g.jz = 0.0;
      }

      if (player && this.habit.human == null) {
         this.id = e.getUUID();
         Habit known = habits.computeIfAbsent(this.id, k -> {
            Habit h = new Habit();
            int[] w = Learn.who(k);
            if (w != null) {
               h.guess = w[0] > 0;
            }

            return h;
         });
         this.habit = known;
         int ping = Spots.latency(e);
         if (known.human == null) {
            g.human = known.guess != null ? known.guess : ping > 0;
         } else {
            g.human = known.human;
         }

      } else if (this.habit.human != null) {
         g.human = player && this.habit.human;
      }

      if (player && !this.habit.sure && !g.pending()) {
         // Der Ping kommt oft erst nach ihm selbst an
         int[] w = Learn.who(this.id);
         int d = 1 + (int)Math.round(Spots.latency(e) / 50.0);
         this.habit.delay = w != null && Math.abs(w[1] - d) <= 2 ? w[1] : d;
      }

      this.hisPing = player ? Spots.latency(e) : 0;
      this.order(g, this.habit.first);
      if (habits.size() > 200) {
         habits.clear();
      }
   }

   private void order(Flight g, boolean first) {
      g.first = g.human && first;
      g.delay = g.first ? Math.max(0, this.habit.delay - 1) : Math.max(1, this.habit.delay);
   }

   // ---- Meldungen auswerten

   /** Eingefroren oder plötzlich ganz woanders: Da lässt sich nichts weiterrechnen. */
   private boolean lost(Seen s) {
      Flight o = this.f;
      if (!o.frozen && Math.abs(s.x - o.x) + Math.abs(s.y - o.y) + Math.abs(s.z - o.z) <= 12.0) {
         return false;
      }

      o.at(s.x, s.y, s.z);
      o.vx = o.vz = 0.0;
      o.vy = s.ground ? Flight.REST : 0.0;
      o.ground = s.ground;
      o.forget();
      o.mark();
      this.vague = 0.0;
      return true;
   }

   private static boolean stands(Flight o) {
      return o.ground && Math.abs(o.vx) + Math.abs(o.vz) < 0.006 && Math.abs(o.ix) + Math.abs(o.iz) < 0.006;
   }

   private void take(Seen s, long now) {
      int gap = (int)Math.max(1L, now - this.at);
      Flight o = this.f;
      if (this.lost(s)) {
         this.at = now;
         return;
      }

      if (s.vel != null) {
         // Nach einem vollen Treffer schickt der Server auch seinen Schwung: Das ist die erste Meldung, der man ihn ansieht
         for (Deed d : this.deeds) {
            if (d.came >= 0L && d.shown < 0L && d.full && now - d.came <= 1L) {
               d.shown = now;
               Spots.led((int)(now - d.came));
            }
         }
      }

      boolean still = stands(o);
      long owed = o.pending() ? this.at : this.owed(now);
      boolean rest = still && owed < 0L;
      // Solange er steht, meldet der Server nichts. Wartet er auf einen Treffer von mir, zählt die Zeit seitdem
      boolean wait = still && !rest;
      int n = wait ? (int)Math.min(gap, now - owed + 2L) : s.ticks > 0 ? s.ticks : gap;
      if (rest && s.ticks <= 0) {
         n = Math.min(gap, o.mob ? 3 : 2);
      }

      n = Math.min(n, 20);
      boolean busy = o.pending() || this.soon(now - n - 1L, now + 1L);
      Flight best = A, test = B;
      double cost = this.run(best, n, 0, o.human, -1, now, s);
      int shift = 0, long0 = n, hit = this.used;
      int jump = -1;
      boolean human = o.human, turned = false;
      if (cost > 0.03 && !o.odd) {
         int lo = s.ticks > 0 || wait ? n : Math.max(1, rest ? 1 : n - 1);
         int hi = s.ticks > 0 || wait || rest ? n : n + 1;
         boolean open = this.habit.human == null && !o.mob;

         for (int kind = 0; kind < (busy && open ? 2 : 1); kind++) {
            boolean h = kind == 0 ? o.human : !o.human;

            for (int m = lo; m <= hi; m++) {
               for (int by = busy ? h ? -2 : -1 : 0; by <= (busy ? 3 : 0); by++) {
                  for (int j = -1; j <= m; j++) {
                     for (int w = 0; w < (h && busy ? 2 : 1); w++) {
                        if (kind == 0 && m == n && by == 0 && j == -1 && w == 0) {
                           continue;
                        }

                        double extra = (kind == 0 ? 0.0 : 0.03) + Math.abs(m - n) * 0.01 + Math.abs(by) * 0.01 + (j >= 0 ? 0.004 : 0.0) + w * 0.006;
                        if (extra >= cost) {
                           continue;
                        }

                        this.swap = w == 1;
                        double c = this.run(test, m, by, h, j, now, s) + extra;
                        this.swap = false;
                        if (w == 1 && !test.told) {
                           // Hier gibt es keine zweite Rechnung
                           continue;
                        }

                        if (c < cost) {
                           Flight t = best;
                           best = test;
                           test = t;
                           cost = c;
                           shift = by;
                           long0 = m;
                           jump = j;
                           human = h;
                           turned = w == 1;
                           hit = this.used;
                        }
                     }
                  }
               }
            }
         }
      }

      if (human && s.vel != null && hit > 0 && this.deeds.get(hit - 1).blast) {
         // Der Schwung nach einer Explosion verrät, wo er dabei war: vor oder nach seiner Bewegung in diesem Tick
         double a = best.stray(s.vel);
         if (a > 0.02) {
            this.other = true;
            double c = this.run(test, long0, shift, true, jump, now, s);
            this.other = false;
            if (test.stray(s.vel) < a * 0.5) {
               this.habit.first = test.first;
               this.habit.shown = true;
               best = test;
               cost = c;
               hit = this.used;
            }
         } else {
            this.habit.shown = true;
         }
      } else if (human && best.told && !turned && !o.odd) {
         // Auch die Richtung nach einem Schlag verrät es, wenn er sich dabei bewegt hat. Zählt nur, wenn es ganz genau passt
         this.swap = true;
         double c = this.run(test, long0, shift, true, jump, now, s);
         this.swap = false;
         if (gap(test, s) < 0.003 && gap(best, s) > 0.006) {
            best = test;
            cost = c;
            hit = this.used;
            turned = true;
         }
      }

      if (turned && !this.habit.shown) {
         this.habit.first = !best.first;
         this.order(best, this.habit.first);
      }

      if (SPUR && (busy || cost > 0.03)) {
         System.out.println(String.format(java.util.Locale.ROOT, "[BENCH] SPUR jetzt %d stand %d Meldung %d Ticks, Schwung %b: n %d genommen %d schub %d Kosten %.3f delay %d zuerst %b ruht %b offen %b Schwung daneben %.3f Stelle %.3f %.3f %.3f", now, this.at, s.ticks, s.vel != null, n, long0, shift, cost, this.habit.delay, this.habit.first, rest, best.pending(), s.vel == null ? -1.0 : best.stray(s.vel), s.x, s.y, s.z));
      }

      this.learn(best, s, shift, human, cost, hit, busy);
      this.keep(best, s, cost, hit, long0, busy, now);

      // Kommt eine Meldung nur durch das Netz verspätet an, zählt trotzdem ihre eigentliche Zeit
      long due = this.at + long0;
      if (!still && due < now && now - due <= 2L && this.late < 4) {
         this.late++;
         this.at = due;
      } else {
         this.late = 0;
         this.at = now;
      }

      this.wayTick = -1L;
   }

   /** So war es also: Das ist jetzt der Stand, und was davon von mir kam, ist erledigt. */
   private void keep(Flight best, Seen s, double cost, int hit, int n, boolean busy, long now) {
      Flight o = this.f;
      this.settle(best, s, cost, hit, n);
      // Er hätte längst wegfliegen müssen: Der Treffer hat ihn nicht bewegt, also nicht ewig darauf warten
      best.stale(4);
      // Passte es gar nicht, weiß ich erst nach der nächsten Meldung wieder sicher, wo er hinfliegt
      this.vague = Math.max(Math.min(1.0, Math.max(0.0, cost - 0.15) * 2.5), this.vague * 0.35 - 0.05);

      boolean was = o.ground;
      boolean leapt = best.leapt;
      o.from(best);
      o.mark();
      // Vom Boden weg und gleich wieder: er hält Springen gedrückt. Direkt nach meinem Schlag kann es auch nur der Rückstoß sein
      if (leapt) {
         o.hops = now - this.landed <= 3L && (o.hops || !busy);
      } else if (was && s.ground && now - this.landed > 4L) {
         o.hops = false;
      }

      if (!was && s.ground) {
         this.landed = now;
      }

      for (int i = 0; i < hit && !this.deeds.isEmpty(); i++) {
         this.deeds.remove(0);
      }
   }

   /** Wann kam mein ältester noch offener Treffer beim Server an? -1: keiner offen. */
   private long owed(long now) {
      long t = this.deeds.isEmpty() ? now + 1L : lands(this.deeds.get(0), now);
      return t <= now ? t : -1L;
   }

   private boolean soon(long from, long to) {
      for (Deed d : this.deeds) {
         long t = lands(d, Inv.now());
         if (t >= from - 3L && t <= to) {
            return true;
         }
      }

      return false;
   }

   /** Rechnet n Ticks bis zu dieser Meldung und sagt, wie schlecht das Ergebnis passt. */
   private double run(Flight g, int n, int shift, boolean human, int jump, long now, Seen s) {
      g.from(this.f);
      g.human = human;
      if (human != this.f.human || this.other) {
         this.order(g, this.habit.first != this.other);
      }

      g.mark();
      g.swap = this.swap;
      if (human && shift != 0) {
         g.shift(shift);
      }

      this.used = 0;
      boolean hops = g.hops;
      if (jump == 0) {
         g.hops = false;
      }

      int off = human ? 0 : shift;
      boolean early = human ? !g.first : AFTER;

      for (int j = 1; j <= n; j++) {
         long k = now - n + j;
         Deed d = human && this.used < this.deeds.size() ? this.deeds.get(this.used) : null;
         if (d != null && (d.blast || d.idle || lands(d, now) > k)) {
            d = null;
         }

         if (d != null) {
            C.from(g);
         }

         if (early) {
            this.apply(g, k, off, now);
         }

         if (j == jump) {
            g.leap();
         }

         g.step();
         if (!early) {
            this.apply(g, k, off, now);
         }

         if (d != null) {
            // Derselbe Schlag, wenn seine und meine Pakete andersherum ankommen
            this.order(C, !g.first);
            if (C.first) {
               C.step();
            }

            act(C, d);
            g.also(C);
         }
      }

      g.hops = hops;
      return this.cost(g, s, n);
   }

   private static double gap(Flight g, Seen s) {
      return Math.abs(s.x - g.x) + Math.abs(s.y - g.y) + Math.abs(s.z - g.z);
   }

   private void apply(Flight g, long k, int off, long now) {
      while (this.used < this.deeds.size() && lands(this.deeds.get(this.used), now) + off <= k) {
         act(g, this.deeds.get(this.used++));
      }
   }

   private static void act(Flight g, Deed d) {
      if (d.idle) {
         return;
      }

      if (d.blast) {
         g.blast(d.x, d.y, d.z, d.seen, 1.0 - d.resist, d.full);
      } else {
         g.hit(d.x - g.x, d.z - g.z, d.extra, d.yaw, d.resist, d.full);
      }
   }

   /** Ist er in der Zeit nur so weit gekommen, wie man am Boden rennen kann? */
   private boolean ran(Flight g, Seen s, int n) {
      Flight o = this.f;
      double dx = s.x - o.x, dz = s.z - o.z, far = this.most * 2.35 * n;
      return o.ground && g.ground && s.ground && !g.odd && !g.pending() && dx * dx + dz * dz <= far * far;
   }

   private double cost(Flight g, Seen s, int n) {
      double rx = s.x - g.x, ry = s.y - g.y, rz = s.z - g.z;
      double c = Math.abs(ry) > 0.004 ? Math.abs(ry) * 5.0 : 0.0;
      if (g.ground != s.ground && s.moved) {
         c += 0.02;
      }

      if (rx * rx + rz * rz > 2.0E-5) {
         if (g.pi > 0.01) {
            double nx = g.ix + rx / g.pi, nz = g.iz + rz / g.pi;
            double l = Math.sqrt(nx * nx + nz * nz);
            c += l <= this.most ? 0.004 + 0.02 * Math.sqrt(rx * rx + rz * rz) / g.pi / this.most : this.ran(g, s, n) ? 0.024 + 0.02 * (l / this.most - 1.0) : 0.05 + (l - this.most) * g.pi * 5.0;
         } else {
            c += 0.05 + Math.sqrt(rx * rx + rz * rz) * 5.0;
         }
      }

      if (s.vel != null) {
         double d = g.stray(s.vel);
         c += d > 0.03 ? Math.min(0.4, d) * 0.3 : 0.0;
      }

      return c;
   }

   /** Merkt sich, was besser gepasst hat: später oder früher angekommen, Mensch oder Bot. */
   private void learn(Flight g, Seen s, int shift, boolean human, double cost, int hit, boolean busy) {
      if (!busy || cost > 0.08) {
         return;
      }

      if (!g.mob && hit > 0 && this.habit.human == null) {
         // Eindeutig nur, wenn die andere Art deutlich schlechter passt
         double other = this.run(g == A ? B : A, 1, 0, !human, -1, Inv.now(), s);
         if (other > cost + 0.1) {
            this.habit.human = human;
            Learn.who(this.id, human, this.habit.delay);
         }

         this.used = hit;
      }

      if (human) {
         // Erst wenn man es ihm wirklich ansieht, steht fest, wie lange es gedauert hat
         if (g.took >= 0) {
            this.habit.note(g.took);
            if (this.habit.human != null) {
               Learn.who(this.id, true, this.habit.delay);
            }
         }
      } else if (shift != 0 && hit > 0 && (Spots.near() || this.deeds.get(hit - 1).came < 0L)) {
         Spots.drift(shift);
      }
   }

   /** Übernimmt die gemeldete Stelle und rechnet den kleinen Rest dem Lenken oder dem Schwung zu. */
   private void settle(Flight g, Seen s, double cost, int hit, int n) {
      double rx = s.x - g.x, ry = s.y - g.y, rz = s.z - g.z;
      double flat = Math.sqrt(rx * rx + rz * rz);
      this.miss += (Math.min(1.0, flat + Math.abs(ry)) - this.miss) * 0.25;
      if (g.odd) {
         if (g.pv > 0.5) {
            g.vx += rx / g.pv;
            g.vz += rz / g.pv;
            g.vy += ry / g.ph;
         }
      } else {
         if (flat > 0.0005 && g.pi > 0.01) {
            double dx = rx / g.pi, dz = rz / g.pi;
            double l = Math.sqrt((g.ix + dx) * (g.ix + dx) + (g.iz + dz) * (g.iz + dz));
            if (l <= this.most) {
               g.ix += dx;
               g.iz += dz;
               g.vx += g.vi * dx;
               g.vz += g.vi * dz;
               if (Math.abs(g.ix) + Math.abs(g.iz) < 0.004) {
                  g.ix = g.iz = 0.0;
               }
            } else if (g.pv > 0.5) {
               // Rennt er am Boden, lenkt er voll in die Richtung und war vorher schon schneller als gedacht. Sonst hat ihn etwas geschubst
               double t = 0.0;
               if (this.ran(g, s, n)) {
                  double a = dx * dx + dz * dz, b = g.ix * dx + g.iz * dz, c = this.most * this.most - g.ix * g.ix - g.iz * g.iz;
                  t = c <= 0.0 ? 0.0 : Math.min(1.0, (Math.sqrt(b * b + a * c) - b) / a);
               }

               g.ix += t * dx;
               g.iz += t * dz;
               g.vx += t * g.vi * dx + (1.0 - t) * g.vv * rx / g.pv;
               g.vz += t * g.vi * dz + (1.0 - t) * g.vv * rz / g.pv;
            }
         }

         if (Math.abs(ry) > 0.004 && !s.ground && g.ph > 0.5 && g.vh > 0.0) {
            g.vy += g.vh * ry / g.ph;
         }

         if (s.ground) {
            g.vy = g.vy > 0.0 && !s.moved ? g.vy : Flight.REST;
         } else if (g.ground && s.moved) {
            // Er ist schon in der Luft: vom Rand gelaufen
            g.vy = Math.min(g.vy, Flight.REST);
         }
      }

      g.at(s.x, s.y, s.z);
      if (s.moved) {
         g.ground = s.ground;
      }

      if (s.vel != null) {
         if (g.human) {
            double dx = s.vel.x - g.qx, dy = s.vel.y - g.qy, dz = s.vel.z - g.qz;
            if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 0.002) {
               if (hit > 0 && this.deeds.get(hit - 1).blast) {
                  g.fix(dx, dy, dz);
               } else if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 0.15 && hit == 0 && (Math.abs(dy) > 0.05 || !this.crowded(g))) {
                  g.nudge(dx, dy, dz);
               }

               g.sx = s.vel.x;
               g.sy = s.vel.y;
               g.sz = s.vel.z;
               g.remember();
            }
         } else {
            g.vx = s.vel.x;
            g.vy = s.vel.y;
            g.vz = s.vel.z;
         }
      }
   }

   /** Steht jemand in ihm? Dann schieben sich beide auseinander: Das merkt sich nur der Server, sein Spiel erfährt davon nichts. */
   private boolean crowded(Flight g) {
      net.minecraft.world.phys.AABB b = g.box().inflate(0.6, 0.2, 0.6);

      for (Player p : mc.level.players()) {
         if (!p.getUUID().equals(this.id) && p.getBoundingBox().intersects(b)) {
            return true;
         }
      }

      return false;
   }

   // ---- Vorhersage

   /** Wie er auf dem Server ist, so viele Ticks nach der letzten Meldung. Nicht verändern, nur ablesen oder kopieren. */
   private Flight step(int n) {
      long now = Inv.now();
      if (this.wayTick != now) {
         this.wayTick = now;
         this.done = 0;
         if (this.way[0] == null) {
            this.way[0] = new Flight();
         }

         this.way[0].from(this.f);
         this.used = 0;
         this.usedWay = 0;
      }

      n = Math.min(n, FAR - 1);

      while (this.done < n) {
         Flight g = this.way[this.done + 1];
         if (g == null) {
            g = this.way[this.done + 1] = new Flight();
         }

         g.from(this.way[this.done]);
         long k = this.at + this.done + 1;
         if (this.early()) {
            this.due(g, k, now);
         }

         g.step();
         if (!this.early()) {
            this.due(g, k, now);
         }

         this.done++;
      }

      return this.way[Math.max(0, n)];
   }

   private int usedWay;
   private boolean other;
   private boolean swap;

   private void due(Flight g, long k, long now) {
      while (this.usedWay < this.deeds.size() && lands(this.deeds.get(this.usedWay), now) <= k) {
         act(g, this.deeds.get(this.usedWay++));
      }
   }

   /** Wie er ist, wenn der Server etwas bekommt, das ich in k Ticks abschicke. */
   Flight ahead(int k) {
      return this.clock ? this.click(k) : this.step((int)(Inv.now() - this.at) + Spots.way() + k + (this.early() ? 0 : 1));
   }

   /** Der letzte bekannte Stand, plus so viele Ticks. */
   Flight known(int k) {
      int n = (int)Math.max(0L, Inv.now() - this.at + k);
      return this.clock ? this.told(n) : this.step(n);
   }

   long age() {
      return Inv.now() - this.at;
   }

   /** So viele Ticks hinkt das Bild einer Meldung vom Server hinterher. */
   private static final int GLIDE = 2;
   //#if >=26.3
   /** Bis 26.2 gleitet er auf jede Meldung einzeln zu, seitdem läuft er den gemeldeten Weg genau nach. */
   private static final boolean OLD = Boolean.getBoolean("methodclient.altgleit");
   //#else
   private static final boolean OLD = true;
   //#endif

   /** In so vielen Ticks zeigt mein Bildschirm ihn so, wie ahead(0) ihn rechnet. */
   int behind() {
      if (this.clock) {
         long a = this.had(Beat.sent(Inv.now()), this.f.human), t = Beat.last();

         while (this.come(t, this.f.human) < a && t < Beat.last() + 20L) {
            t++;
         }

         return GLIDE + (int)(t - Beat.last());
      }

      return Spots.way() + GLIDE + (this.early() ? 0 : 1);
   }

   /** Wo er in m Ticks auf meinem Bildschirm steht, solange dafür noch reicht, was schon gemeldet ist. from: wo er jetzt gerade steht. */
   Vec3 shown(int m, Vec3 from) {
      int gone = (int)Math.min(FAR, Inv.now() - this.at);
      if (OLD) {
         // Jede Meldung ist ein neues Ziel, und zu dem geht es in drei Schritten
         int every = this.f.mob ? 3 : 2, steps = Math.max(0, 2 - gone);
         Vec3 p = from, to = this.known(-gone).pos();

         for (int i = 1; i <= m; i++) {
            if ((gone + i) % every == 0) {
               to = this.known(i).pos();
               steps = 3;
            }

            if (steps > 0) {
               p = p.lerp(to, 1.0 / steps--);
            }
         }

         return p;
      }

      int left = GLIDE - Math.min(GLIDE, gone);
      return m >= left ? this.known(m - GLIDE).pos() : from.lerp(this.known(-gone).pos(), m / (double)left);
   }

   // ---- Nach der Uhr (Beat): Die Ticks vom Server und die Schritte vom Gegner zählen getrennt. Meistens kommt pro Tick einer an, manchmal keiner oder zwei

   private boolean clock;
   private int epoch;
   /** So viele Schritte von ihm stecken im Stand f, und bis zum Ende von diesem Tick hat der Server da gerechnet. */
   private long seen, tock;
   /** Ob ein Schritt mehr oder weniger in seen steckt, zeigt erst die nächste Meldung aus der Luft. */
   private boolean loose;
   private double lead, sum;
   private int hisPing;
   /** Ab diesem Schritt hat er auf das reagiert, was dann bei mir rausging. Zählt erst, wenn seen sicher ist. */
   private long heldWhen;
   private double heldLeft = Double.NaN;

   /** Eine Annahme, was seit der letzten Meldung war, und wie schlecht sie passt. */
   private static final class Guess {
      final Flight g = new Flight();
      int steps, by, jump, hit;
      boolean human, turned;
      double cost;
   }

   private static Guess best = new Guess(), test = new Guess();
   /** Der Stand vor seinem letzten Schritt. */
   private static final Flight P = new Flight();
   private boolean back;
   /** So weit ist flow. */
   private long k, t;
   /** Zur Probe: So viele Schritte später als gedacht merkt er, was ihn jetzt trifft. Und wen der Server selbst bewegt, den trifft es so viele Ticks später. */
   private int by, slip;

   private void sync() {
      boolean on = Beat.good();
      if (on) {
         double l = this.habit.lead(this.hisPing), s = this.habit.sum(this.hisPing);
         this.lead = Double.isNaN(l) ? this.guess() : l;
         this.sum = Double.isNaN(s) ? this.lead + (this.hisPing > 0 ? this.hisPing + OWN : Math.max(5.0, this.habit.delay * 50.0 - 25.0)) : s;
         if (!this.clock || this.epoch != Beat.epoch()) {
            this.epoch = Beat.epoch();
            this.anchor(Beat.last() - (Inv.now() - this.at));
         }
      }

      if (on != this.clock) {
         this.clock = on;
         this.wayTick = -1L;
      }
   }

   /** Noch ist nichts gemessen: Dann kommen seine Schritte wohl mitten zwischen zwei Ticks vom Server an. */
   private double guess() {
      double x = Beat.sent(Inv.now());
      long b = Beat.lands(x);
      double from = Beat.until(b - 1L), to = Beat.until(b);
      return Beat.lead(b, (!this.habit.shown ? from + to : this.habit.first ? from + x : x + to) / 2.0);
   }

   /** Der Stand in f gilt für das Ende von diesem Tick, und er hat so viele Schritte gemacht, wie die Uhr sagt. */
   private void anchor(long tick) {
      this.tock = tick;
      this.seen = this.come(tick, this.f.human);
      this.loose = true;
   }

   /** So viele Schritte von ihm stecken in der Meldung aus diesem Tick. Bewegt ihn der Server selbst, ist es immer einer pro Tick. */
   private long come(long tick, boolean human) {
      return human ? Beat.steps(Beat.until(tick), this.lead) : tick;
   }

   /** Und so viele hat der Server schon, wenn ankommt, was ich zu dieser Zeit abschicke. */
   private long had(double sent, boolean human) {
      return human ? Beat.steps(sent, this.lead) : Beat.lands(sent) - (AFTER ? 1L : 0L);
   }

   /** Dann ging dieser Treffer raus. Müsste er schon gemeldet sein, hängt er unterwegs, dann zählt er so, als wäre es später gewesen. */
   private static double went(Deed d) {
      return d.exact ? d.sent : d.came < 0L && d.tells() ? Beat.due(d.tick) : Beat.sent(d.tick);
   }

   private static long beat(Deed d) {
      return d.exact ? d.beat : Beat.lands(went(d));
   }

   private long after(Deed d, boolean human) {
      return d.placed ? d.after : this.had(went(d), human);
   }

   /** So viele Schritte macht er noch, ohne etwas von dem zu merken, was ich zu dieser Zeit abschicke. after: So viele hat der Server dann schon. */
   private int wait(double sent, long after) {
      return (int)Math.max(0L, Math.min(12L, Beat.shown(Beat.leaves(sent), this.sum) - 1L - after));
   }

   /** So unwahrscheinlich ist es, dass so viele Schritte mehr oder weniger in der Meldung stecken, als die Uhr sagt. Kommen sie fast gleichzeitig mit dem Tick an, passiert das oft. */
   private double odds(int off, long tick, boolean human) {
      if (off == 0) {
         return 0.0;
      }

      double gone = human ? Beat.rest(Beat.until(tick) + this.lead) : 25.0;
      return 0.002 + 0.018 * Math.min(1.0, (off < 0 ? gone : 50.0 - gone) / 20.0) + 0.03 * (Math.abs(off) - 1);
   }

   /** Fängt beim Stand f an. */
   private Flight start(Flight g) {
      g.from(this.f);
      g.first = false;
      this.k = this.seen;
      this.t = this.tock;
      this.used = 0;
      this.by = this.slip = 0;
      this.back = false;
      return g;
   }

   /** Rechnet bis zu so vielen Schritten von ihm und bis zum Ende von diesem Tick vom Server. whole falsch: Der letzte Tick läuft noch. jump: Vor diesem Schritt springt er ab. */
   private void flow(Flight g, long steps, long last, boolean whole, int jump) {
      int j = 0;

      while (this.t < last) {
         long w = this.t + 1L, to = w == last ? steps : Math.min(steps, this.come(w, g.human));

         while (this.k < to) {
            this.meets(g, w, this.k);
            if (g.human && !this.deeds.isEmpty()) {
               P.from(g);
               this.back = true;
            }

            if (++j == jump) {
               g.leap();
            }

            int took = g.took;
            g.took = -1;
            g.walk();
            this.k++;
            if (g.took < 0) {
               g.took = took;
            } else {
               g.when = this.k;
            }
         }

         this.meets(g, w, Long.MAX_VALUE);
         if (w == last && !whole) {
            return;
         }

         g.tick();
         this.t = w;
      }
   }

   /** Alles, was bis zu diesem Tick und vor seinem nächsten Schritt bei ihm ankommt. */
   private void meets(Flight g, long tick, long steps) {
      while (this.used < this.deeds.size()) {
         Deed d = this.deeds.get(this.used);
         if (beat(d) + this.slip > tick || this.after(d, g.human) + this.slip > steps) {
            return;
         }

         this.used++;
         if (!d.idle) {
            this.strike(g, d);
         }
      }
   }

   private void strike(Flight g, Deed d) {
      double x = went(d);
      if (!g.human) {
         act(g, d);
         return;
      }

      boolean two = false;
      if (!d.blast) {
         // Derselbe Schlag, wenn er und ein Schritt von ihm andersherum ankommen
         boolean less = Beat.rest(x + this.lead) < 25.0;
         if (two = !less || this.back) {
            C.from(less ? P : g);
            if (!less) {
               C.walk();
            }

            this.brace(C, x, this.k + (less ? -1L : 1L));
            act(C, d);
         }
      }

      this.brace(g, x, this.k);
      act(g, d);
      g.sent = Double.NaN;
      if (two) {
         g.also(C);
      }
   }

   private void brace(Flight g, double sent, long after) {
      g.first = false;
      g.sent = sent;
      g.after = after;
      g.delay = Math.max(0, this.wait(sent, after) + this.by);
   }

   /** Rechnet ihn so viele Schritte weiter bis zu dieser Meldung und sagt, wie schlecht das Ergebnis passt. */
   private double trace(Flight g, int steps, int by, boolean human, int jump, long to, Seen s) {
      this.start(g);
      g.human = human;
      g.mark();
      g.swap = this.swap;
      if (!human) {
         this.slip = by;
      } else if (!g.pending()) {
         this.by = by;
      } else if (by != 0) {
         g.shift(by);
      }

      boolean hops = g.hops;
      if (jump == 0) {
         g.hops = false;
      }

      this.flow(g, this.seen + steps, to, true, jump);
      g.hops = hops;
      return this.cost(g, s, Math.max(1, steps));
   }

   /** Passt das besser als alles bisher? */
   private void attempt(int steps, int by, boolean human, int jump, boolean turned, double extra, long to, Seen s) {
      if (extra >= best.cost) {
         return;
      }

      this.swap = turned;
      double c = this.trace(test.g, steps, by, human, jump, to, s) + extra;
      this.swap = false;
      // Ohne told gibt es hier keine zweite Rechnung
      if (c < best.cost && (!turned || test.g.told)) {
         this.choose(steps, by, human, jump, turned, c);
      }
   }

   private void choose(int steps, int by, boolean human, int jump, boolean turned, double cost) {
      Guess b = test;
      test = best;
      best = b;
      b.steps = steps;
      b.by = by;
      b.human = human;
      b.jump = jump;
      b.turned = turned;
      b.cost = cost;
      b.hit = this.used;
   }

   private void meet(Seen s) {
      long now = Inv.now(), to = s.beat == Long.MIN_VALUE || Math.abs(s.beat - Beat.last()) > 6L ? Beat.last() : s.beat;
      Flight o = this.f;
      if (this.lost(s)) {
         this.at = now;
         this.anchor(to);
         return;
      }

      to = Math.max(to, s.moved ? this.tock + 1L : this.tock);
      boolean still = stands(o), due = o.pending() || !this.deeds.isEmpty() && beat(this.deeds.get(0)) <= to, rest = still && !due;
      // Solange er steht, meldet der Server nichts: Bewegt hat er sich erst seit der letzten Meldung, oder seit ihn etwas von mir getroffen hat
      long from = rest ? to - (o.mob ? 3L : 2L) : still && !o.pending() ? beat(this.deeds.get(0)) - 1L : to - 20L;
      if (from > this.tock) {
         this.anchor(from);
      }

      boolean busy = o.pending();

      for (Deed d : this.deeds) {
         long b = beat(d);
         busy |= b >= this.tock - 2L && b <= to + 1L;
      }

      // Kommt nur noch sein Schwung aus demselben Tick nach, hat er sich nicht bewegt
      int e = to == this.tock ? 0 : (int)Math.max(0L, this.come(to, o.human) - this.seen);
      best.cost = Double.MAX_VALUE;
      int m = o.human && s.vel != null && !o.odd ? this.place(e, to, s) : e;
      this.attempt(m, 0, o.human, -1, false, this.odds(m - e, to, o.human), to, s);
      if (!o.odd) {
         int lo = rest ? Math.min(1, e) : Math.max(0, e - 2), hi = rest || to == this.tock ? e : e + 2;

         for (int i = lo; i <= hi && best.cost > 0.008; i++) {
            this.attempt(i, 0, o.human, -1, false, this.odds(i - e, to, o.human), to, s);
         }

         if (best.cost > 0.03) {
            for (int kind = 0; kind < (busy && this.habit.human == null && !o.mob ? 2 : 1); kind++) {
               boolean h = kind == 0 ? o.human : !o.human;

               for (int i = lo; i <= hi; i++) {
                  for (int by = busy ? h ? -2 : -1 : 0; by <= (busy ? 3 : 0); by++) {
                     for (int j = -1; j <= i; j++) {
                        for (int w = 0; w < (h && busy ? 2 : 1); w++) {
                           this.attempt(i, by, h, j, w == 1, kind * 0.03 + this.odds(i - e, to, h) + Math.abs(by) * 0.01 + (j >= 0 ? 0.004 : 0.0) + w * 0.006, to, s);
                        }
                     }
                  }
               }
            }
         }
      }

      if (best.human && best.g.told && !o.odd) {
         this.weigh(to, s, e);
      }

      Guess b = best;
      boolean human = b.human, air = human && !o.ground && !s.ground && !o.odd;
      if (SPUR && (busy || b.cost > 0.03)) {
         Deed d = b.hit > 0 ? this.deeds.get(b.hit - 1) : null;
         System.out.println(String.format(java.util.Locale.ROOT, "[BENCH] SPUR jetzt %d Tick %d+%d Schritt %d+%d (Uhr %+d, %.0f nach ihm) schub %d Kosten %.3f ruht %b lose %b offen %b Schwung daneben %.3f vor %.0f nach %.0f Stelle %.3f %.3f %.3f",
            now, this.tock, to - this.tock, this.seen, b.steps, b.steps - e, Beat.rest(Beat.until(to) + this.lead), b.by, b.cost, rest, this.loose, b.g.pending(), s.vel == null ? -1.0 : b.g.stray(s.vel),
            Beat.rest(Beat.sent(now) + this.lead), this.sum - this.lead, s.x, s.y, s.z)
            + (d == null ? "" : " Treffer aus " + d.tick + " in " + beat(d) + " nach " + this.after(d, human) + (d.placed ? " sicher" : "")) + (b.g.took < 0 ? "" : " wirkt ab " + b.g.when));
      }

      int took = b.g.took;
      double left = b.g.left;
      long when = b.g.when;
      if (busy && b.cost <= 0.08) {
         if (!o.mob && b.hit > 0 && this.habit.human == null && this.trace(test.g, b.steps, 0, !human, -1, to, s) > b.cost + 0.1) {
            // Eindeutig nur, wenn die andere Art deutlich schlechter passt
            this.habit.human = human;
            Learn.who(this.id, human, this.habit.delay);
         }

         if (human && took >= 0) {
            this.habit.note(took + (this.habit.first ? 1 : 0));
            if (this.habit.human != null) {
               Learn.who(this.id, true, this.habit.delay);
            }
         }
      }

      long count = rest ? this.come(to, human) : this.seen + b.steps;
      b.g.delay = this.wait(Beat.until(to), count) + 1;
      boolean clear = b.cost < 0.02 && took < 0 && Math.abs(b.g.vy) > 0.04;
      this.keep(b.g, s, b.cost, b.hit, Math.max(1, b.steps), busy, now);
      this.at = now;
      this.tock = to;
      this.seen = count;
      this.wayTick = -1L;
      if (air) {
         long off = count - this.come(to, true);
         double gone = Beat.rest(Beat.until(to) + this.lead);
         if (off != 0L && (Math.abs(off) > 1L || this.loose && (off < 0L ? gone : 50.0 - gone) > 10.0)) {
            this.renumber(-off);
         }

         this.loose = false;
         if (clear) {
            this.habit.leads.hint(Beat.lead(this.seen, Beat.until(to)));
         }
      } else {
         this.loose = true;
         if (!human) {
            this.seen = to;
         }
      }

      if (!Double.isNaN(this.heldLeft)) {
         this.habit.sums.add(Beat.sum(this.heldWhen, Beat.leaves(this.heldLeft)));
         this.heldLeft = Double.NaN;
      }

      if (human && took >= 0 && b.cost <= 0.08 && !Double.isNaN(left)) {
         if (this.loose) {
            this.heldWhen = when;
            this.heldLeft = left;
         } else {
            this.habit.sums.add(Beat.sum(when, Beat.leaves(left)));
         }
      }
   }

   /** So viele Schritte mehr waren es in Wirklichkeit schon, als er abgehoben hat. */
   private void renumber(long by) {
      this.seen += by;
      this.heldWhen += by;
      this.f.renumber(by);

      for (Deed d : this.deeds) {
         d.after += by;
      }
   }

   /**
    * Der Schwung nach einer Explosion verrät, wo genau er dabei war, und damit, wie viele Schritte von ihm der Server da schon hatte. Die Uhr allein kann einen
    * daneben liegen, wenn beides fast gleichzeitig ankommt. Gibt zurück, wie viele Schritte es seit der letzten Meldung sind. e: So viele wären es nach der Uhr.
    */
   private int place(int e, long to, Seen s) {
      Deed d = null;

      for (Deed x : this.deeds) {
         if (x.blast && x.exact && !x.placed && x.beat >= this.tock && x.beat <= to + 1L) {
            d = x;
         }
      }

      if (d == null) {
         return e;
      }

      long a0 = this.after(d, true), b0 = d.beat, a1 = a0;
      int m = e;
      double low = Double.MAX_VALUE, stray = Double.MAX_VALUE;
      double[] each = {9.0, 9.0, 9.0, 9.0, 9.0};
      d.placed = true;
      if (b0 >= to - 1L) {
         // Seinen Schwung verschickt der Server am Ende vom selben Tick
         d.beat = to;
      }

      for (int i = Math.max(0, e - 2); i <= (to == this.tock ? 0 : e + 2); i++) {
         for (int j = -2; j <= 2; j++) {
            if (a0 + j < this.seen || a0 + j > this.seen + i) {
               continue;
            }

            d.after = a0 + j;
            double c = this.trace(test.g, i, 0, true, -1, to, s) + this.odds(i - e, to, true) + Math.abs(j) * 0.002;
            double x = test.g.stray(s.vel);
            c += Math.min(0.4, x);
            each[j + 2] = Math.min(each[j + 2], c);
            if (c < low) {
               low = c;
               stray = x;
               a1 = d.after;
               m = i;
            }
         }
      }

      d.after = a1;
      d.placed = stray < 0.02;
      if (!d.placed) {
         d.beat = b0;
         return m;
      }

      double other = 9.0;

      for (int j = 0; j < 5; j++) {
         other = a0 + j - 2L == a1 ? other : Math.min(other, each[j]);
      }

      if (other > low + 0.01 && (!this.loose || m == e)) {
         // Mit einem Schritt mehr oder weniger passt es nicht
         this.habit.leads.add(Beat.lead(a1, d.sent));
         this.habit.first = a1 >= this.come(d.beat, true);
         this.habit.shown = true;
      }

      return m;
   }

   /** Ein Schlag hat gewirkt, und je nachdem, ob er vor oder nach einem Schritt von ihm ankam, fliegt er anders. Passt nur eins davon ganz genau, war es das. */
   private void weigh(long to, Seen s, int e) {
      Guess b = best;
      this.swap = !b.turned;
      double c = this.trace(test.g, b.steps, b.by, true, b.jump, to, s);
      this.swap = false;
      double a = gap(b.g, s), other = gap(test.g, s);
      if (other < 0.003 && a > 0.006) {
         this.choose(b.steps, b.by, true, b.jump, !b.turned, c);
      } else if (a > 0.003 || other < 0.006) {
         return;
      }

      if (!Double.isNaN(best.g.left) && (!this.loose || best.steps == e)) {
         this.habit.leads.add(Beat.lead(best.turned ? best.g.alt : best.g.had, best.g.left));
      }
   }

   /**
    * Kommt, was ich abschicke, fast gleichzeitig mit seinen Schritten an, entscheidet der Zufall, was zuerst da ist, und er fliegt dann anders als geplant. Mit dem
    * Tick vom Server ist es genauso. Dann rückt mein Takt weiter, bis beides weit genug weg ist.
    */
   void align() {
      Beat.Votes v = this.habit.leads;
      if (!this.clock || !this.f.human || this.f.pending() || !this.deeds.isEmpty() || !v.any() || v.wide() > 16.0 || Beat.shifting()) {
         return;
      }

      double x = Beat.sent(Inv.now() + 1L), a = x + this.lead, b = x - Beat.until(0L), off = v.wide() / 2.0, now = room(a, b, off), best = now;
      int by = 0;

      for (int i = 1; i < 50; i++) {
         double r = room(a + i, b + i, off);
         if (r > best + 0.5) {
            best = r;
            by = i;
         }
      }

      if (now < 6.0 && best > now + 5.0) {
         Beat.later(by);
         if (SPUR) {
            System.out.println(String.format(java.util.Locale.ROOT, "[BENCH] TAKT %d ms später: %.0f nach ihm, %.0f nach dem Tick, auf %.0f genau, Platz %.0f statt %.0f", by, Beat.rest(a), Beat.rest(b), v.wide(), best, now));
         }
      }
   }

   private static double room(double a, double b, double off) {
      double x = Beat.rest(a), y = Beat.rest(b);
      return Math.min(Math.min(x, 50.0 - x) - off, Math.min(y, 50.0 - y));
   }

   private static final int BACK = 16;
   private final Flight[] clicks = new Flight[BACK + FAR];
   private final Flight[] tolds = new Flight[FAR];
   private final boolean[] clicked = new boolean[BACK + FAR], known = new boolean[FAR];

   private void renew() {
      if (this.wayTick != Inv.now()) {
         this.wayTick = Inv.now();
         java.util.Arrays.fill(this.clicked, false);
         java.util.Arrays.fill(this.known, false);
      }
   }

   /** Wie er ist, wenn der Server bekommt, was ich in n Ticks abschicke (unter 0: vor so vielen abgeschickt habe). */
   private Flight click(int n) {
      this.renew();
      int i = Math.max(0, Math.min(this.clicks.length - 1, n + BACK));
      if (this.clicks[i] == null) {
         this.clicks[i] = new Flight();
      }

      Flight g = this.clicks[i];
      if (this.clicked[i]) {
         return g;
      }

      this.clicked[i] = true;
      if (i > BACK + 1) {
         // Ab dann ist jeder Tick gleich lang
         return this.walked(g, this.click(i - 1 - BACK));
      }

      double x = Beat.sent(Inv.now() + i - BACK);
      long b = Beat.lands(x), a = Math.max(this.seen, this.had(x, this.f.human));
      this.start(g);
      this.flow(g, a, b, false, -1);
      if (g.human) {
         // Rechnet der Server den Tick, bevor er noch einen Schritt von ihm bekommt?
         boolean first = this.come(b, true) <= a;
         if (first && b > this.tock) {
            g.tick();
         }

         g.first = first;
         g.delay = this.wait(x, a);
      }

      return g;
   }

   private Flight walked(Flight g, Flight o) {
      g.from(o).step();
      return g;
   }

   /** Was mir der Server n Ticks nach der letzten Meldung von ihm meldet. */
   private Flight told(int n) {
      if (n == 0) {
         return this.f;
      }

      this.renew();
      n = Math.min(n, FAR - 1);
      if (this.tolds[n] == null) {
         this.tolds[n] = new Flight();
      }

      Flight g = this.tolds[n];
      if (!this.known[n]) {
         this.known[n] = true;
         this.start(g);
         this.flow(g, Math.max(this.seen, this.come(this.tock + n, g.human)), this.tock + n, true, -1);
      }

      return g;
   }
}
