package allahclient.util;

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
   private static final boolean SPUR = Boolean.getBoolean("allahclient.spur");
   private static final Flight A = new Flight();
   private static final Flight B = new Flight();
   private static final Flight C = new Flight();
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
      boolean first = Boolean.getBoolean("allahclient.first");
      /** Hat das schon eine Explosion gezeigt? Die ist eindeutig, die Richtung nach einem Schlag nicht ganz. */
      boolean shown;
   }

   /** Etwas, das ich ihm angetan habe. Bis der Server es bekommt, vergeht noch etwas. */
   private record Deed(long tick, boolean blast, double x, double y, double z, double extra, float yaw, double resist, double seen, boolean full) {
   }

   private record Seen(double x, double y, double z, int ticks, boolean ground, Vec3 vel, boolean moved) {
   }

   private final Flight f = new Flight();
   private long at;
   private boolean ready;
   private Habit habit = new Habit();
   private UUID id = new UUID(0L, 0L);
   private final List<Deed> deeds = new ArrayList<>();
   private final List<Seen> news = new ArrayList<>();
   private int used;
   private long landed = -100L;
   private long quiet;
   /** Um so viele Ticks ist seine Reaktion auf einen Treffer schon nach hinten gerutscht, und wie schnell er davor reagiert hat. */
   private int slipped;
   private int before;
   private int late;
   /** Um so viel lag die Rechnung zuletzt daneben, in Blöcken pro Meldung. */
   private double miss = 0.02;
   private double most = 0.13;

   private final Flight[] way = new Flight[FAR];
   private int done;
   private long wayTick = -1L;

   /** Neue Meldung vom Server, wird im nächsten Tick verarbeitet. ticks: so viele Server-Ticks seit der letzten, 0 = unbekannt. */
   void moved(Vec3 p, int ticks, boolean ground) {
      Seen last = this.news.isEmpty() ? null : this.news.get(this.news.size() - 1);
      if (last != null && !last.moved()) {
         this.news.set(this.news.size() - 1, new Seen(p.x, p.y, p.z, ticks, ground, last.vel(), true));
      } else {
         this.news.add(new Seen(p.x, p.y, p.z, ticks, ground, null, true));
      }
   }

   void pushed(Vec3 p, boolean ground, Vec3 vel) {
      Seen last = this.news.isEmpty() ? null : this.news.get(this.news.size() - 1);
      if (last != null) {
         this.news.set(this.news.size() - 1, new Seen(last.x(), last.y(), last.z(), last.ticks(), last.ground(), vel, last.moved()));
      } else {
         this.news.add(new Seen(p.x, p.y, p.z, 0, ground, vel, false));
      }
   }

   void reset() {
      this.ready = false;
      this.news.clear();
      this.deeds.clear();
      this.wayTick = -1L;
   }

   void hit(Vec3 me, double extra, float yaw, double resist, boolean full) {
      this.deeds.add(new Deed(Inv.now(), false, me.x, me.y, me.z, extra, yaw, resist, 1.0, full));
      this.wayTick = -1L;
   }

   void afresh() {
      this.wayTick = -1L;
   }

   void blast(Vec3 center, double seen, double resist, boolean full) {
      this.deeds.add(new Deed(Inv.now(), true, center.x, center.y, center.z, 0.0, 0.0F, resist, seen, full));
      this.wayTick = -1L;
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
      }

      for (int i = 0; i < this.news.size(); i++) {
         this.take(this.news.get(i), now, i == this.news.size() - 1);
      }

      this.news.clear();
      this.deeds.removeIf(d -> now - d.tick > 12L + Spots.ping());
      long still = now - this.at;
      if (still > 6L && !this.f.frozen && (Math.abs(this.f.vx) + Math.abs(this.f.vz) > 0.01 || !this.f.ground)) {
         // Lange nichts gehört: er steht still oder das Netz hängt, dann nicht ins Blaue weiterrechnen
         if (this.quiet++ > 2L) {
            this.f.vx = this.f.vz = this.f.ix = this.f.iz = 0.0;
            if (this.f.ground || still > 20L) {
               this.at = now;
            }
         }
      } else {
         this.quiet = 0L;
      }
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

   private void take(Seen s, long now, boolean last) {
      int gap = (int)Math.max(1L, now - this.at);
      Flight o = this.f;
      if (o.frozen || Math.abs(s.x - o.x) + Math.abs(s.y - o.y) + Math.abs(s.z - o.z) > 12.0) {
         o.at(s.x, s.y, s.z);
         o.vx = o.vz = 0.0;
         o.vy = s.ground ? Flight.REST : 0.0;
         o.ground = s.ground;
         o.forget();
         o.mark();
         this.at = now;
         return;
      }

      boolean still = o.ground && Math.abs(o.vx) + Math.abs(o.vz) < 0.006 && Math.abs(o.ix) + Math.abs(o.iz) < 0.006;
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
      boolean human = o.human;
      if (cost > 0.03 && !o.odd) {
         int lo = s.ticks > 0 || wait ? n : Math.max(1, rest ? 1 : n - 1);
         int hi = s.ticks > 0 || wait || rest ? n : n + 1;
         boolean open = this.habit.human == null && !o.mob;

         for (int kind = 0; kind < (busy && open ? 2 : 1); kind++) {
            boolean h = kind == 0 ? o.human : !o.human;

            for (int m = lo; m <= hi; m++) {
               for (int by = busy ? -1 : 0; by <= (busy ? 3 : 0); by++) {
                  for (int j = -1; j <= m; j++) {
                     if (kind == 0 && m == n && by == 0 && j == -1) {
                        continue;
                     }

                     double extra = (kind == 0 ? 0.0 : 0.03) + Math.abs(m - n) * 0.01 + Math.abs(by) * 0.01 + (j >= 0 ? 0.004 : 0.0);
                     if (extra >= cost) {
                        continue;
                     }

                     double c = this.run(test, m, by, h, j, now, s) + extra;
                     if (c < cost) {
                        Flight t = best;
                        best = test;
                        test = t;
                        cost = c;
                        shift = by;
                        long0 = m;
                        jump = j;
                        human = h;
                        hit = this.used;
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
      } else if (human && best.told && !this.habit.shown && !o.odd) {
         // Auch die Richtung nach einem Schlag verrät es, wenn er sich dabei bewegt hat. Zählt nur, wenn es ganz genau passt
         this.swap = true;
         double c = this.run(test, long0, shift, true, jump, now, s);
         this.swap = false;
         if (gap(test, s) < 0.003 && gap(best, s) > 0.006) {
            this.habit.first = !best.first;
            best = test;
            cost = c;
            hit = this.used;
            this.order(best, this.habit.first);
         }
      }

      if (SPUR && (busy || cost > 0.03)) {
         System.out.println(String.format(java.util.Locale.ROOT, "[BENCH] SPUR jetzt %d stand %d Meldung %d Ticks, Schwung %b: n %d genommen %d schub %d Kosten %.3f delay %d zuerst %b ruht %b offen %b Schwung daneben %.3f Stelle %.3f %.3f %.3f", now, this.at, s.ticks, s.vel != null, n, long0, shift, cost, this.habit.delay, this.habit.first, rest, best.pending(), s.vel == null ? -1.0 : best.stray(s.vel), s.x, s.y, s.z));
      }

      this.learn(best, s, shift, human, cost, hit, busy);
      this.settle(best, s, cost, hit, long0);
      if (!best.pending()) {
         this.habit.sure |= o.pending() && human && cost < 0.08;
         this.slipped = 0;
      } else if (this.slipped > 4) {
         // Er hätte längst wegfliegen müssen: Der Treffer hat ihn nicht bewegt, also nicht ewig darauf warten
         best.forget();
         this.habit.delay = Math.max(1, this.before);
         this.slipped = 0;
      }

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

   /** Wann kam mein ältester noch offener Treffer beim Server an? -1: keiner offen. */
   private long owed(long now) {
      long t = this.deeds.isEmpty() ? now + 1L : this.deeds.get(0).tick + 1L + Spots.ping();
      return t <= now ? t : -1L;
   }

   private boolean soon(long from, long to) {
      for (Deed d : this.deeds) {
         long t = d.tick + 1L + Spots.ping();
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
         Deed d = human && !this.habit.shown && this.used < this.deeds.size() ? this.deeds.get(this.used) : null;
         if (d != null && (d.blast || d.tick + 1L + Spots.ping() > k)) {
            d = null;
         }

         if (d != null) {
            C.from(g);
         }

         if (early) {
            this.apply(g, k, off);
         }

         if (j == jump) {
            g.leap();
         }

         g.step();
         if (!early) {
            this.apply(g, k, off);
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

   private void apply(Flight g, long k, int off) {
      while (this.used < this.deeds.size() && this.deeds.get(this.used).tick + 1L + Spots.ping() + off <= k) {
         act(g, this.deeds.get(this.used++));
      }
   }

   private static void act(Flight g, Deed d) {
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

      if (shift != 0) {
         if (human) {
            if (this.slipped == 0) {
               this.before = this.habit.delay;
            }

            this.slipped += shift;
            this.habit.delay = Math.max(1, this.habit.delay + shift);
            if (this.habit.human != null) {
               Learn.who(this.id, true, this.habit.delay);
            }
         } else if (hit > 0) {
            Spots.drift(shift);
         }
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
               } else if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 0.15 && hit == 0) {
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
            this.due(g, k);
         }

         g.step();
         if (!this.early()) {
            this.due(g, k);
         }

         this.done++;
      }

      return this.way[Math.max(0, n)];
   }

   private int usedWay;
   private boolean other;
   private boolean swap;

   private void due(Flight g, long k) {
      while (this.usedWay < this.deeds.size() && this.deeds.get(this.usedWay).tick + 1L + Spots.ping() <= k) {
         act(g, this.deeds.get(this.usedWay++));
      }
   }

   /** Wie er ist, wenn der Server etwas bekommt, das ich in k Ticks abschicke. */
   Flight ahead(int k) {
      return this.step((int)(Inv.now() - this.at) + Spots.ping() + k + (this.early() ? 0 : 1));
   }

   /** Der letzte bekannte Stand, plus so viele Ticks. */
   Flight known(int k) {
      return this.step(Math.max(0, (int)(Inv.now() - this.at) + k));
   }

   long age() {
      return Inv.now() - this.at;
   }

   /** So viele Ticks hinkt das Bild einer Meldung vom Server hinterher. */
   private static final int GLIDE = 2;
   //#if >=26.3
   /** Bis 26.2 gleitet er auf jede Meldung einzeln zu, seitdem läuft er den gemeldeten Weg genau nach. */
   private static final boolean OLD = Boolean.getBoolean("allahclient.altgleit");
   //#else
   private static final boolean OLD = true;
   //#endif

   /** In so vielen Ticks zeigt mein Bildschirm ihn so, wie ahead(0) ihn rechnet. */
   int behind() {
      return Spots.ping() + GLIDE + (this.early() ? 0 : 1);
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
}
