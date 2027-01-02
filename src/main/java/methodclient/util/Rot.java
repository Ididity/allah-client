package methodclient.util;

import methodclient.core.Module;
import methodclient.core.Modules;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class Rot {
   private static final Minecraft mc = Minecraft.getInstance();
   /** Die Uhr für alle Drehungen. Nur die Testanlage tauscht sie aus, damit sie im Zeitraffer laufen kann. */
   public static java.util.function.LongSupplier clock = System::nanoTime;
   /** Wie weit der Tick gerade ist, von 0 bis 1. Auch das tauscht nur die Testanlage aus. */
   public static java.util.function.DoubleSupplier part = () -> mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
   private static Supplier<Vec3> target;
   private static Vec3 lead = Vec3.ZERO, way = Vec3.ZERO;
   /** Ich laufe am Ziel vorbei: Es wandert gleichmäßig durchs Bild, und der Blick wandert mit, statt jeden Tick neu anzufahren und zu bremsen. */
   private static boolean along;
   /** So viel von diesem Schritt ist der Blick schon mitgegangen, von 0 bis 1. */
   private static double gone;
   private static Module owner;
   private static double speed;
   private static double smooth;
   private static long due;
   private static long soonest;
   private static float aimYaw;
   private static float aimPitch;
   private static double curve;
   /** Mal etwas schneller, mal etwas langsamer: jede Drehung hat ihr eigenes Tempo. */
   private static double mood = 1.0;
   private static double ay;
   private static double ap;
   private static float glideYaw;
   private static float glidePitch;
   private static long glideFrom;
   private static double glideTime;
   private static double vy;
   private static double vp;
   private static int prio;
   private static int ttl;
   private static long last;

   /** Wo auf der Hitbox gerade hingeschaut wird, je Gegner. Wandert langsam und ist fast nie genau die Mitte. */
   private static final java.util.Map<Integer, float[]> BODY = new java.util.HashMap<>();

   private Rot() {
   }

   /** Ein Punkt sicher innerhalb der Hitbox. Welcher, ist für den Treffer egal, darum nicht immer die Mitte. */
   public static Vec3 body(net.minecraft.world.entity.Entity e) {
      return body(e, e.getBoundingBox());
   }

   public static Vec3 body(net.minecraft.world.entity.Entity e, net.minecraft.world.phys.AABB b) {
      long now = Inv.now();
      if (BODY.size() > 64) {
         BODY.clear();
      }

      float[] o = BODY.computeIfAbsent(e.getId(), k -> {
         float[] n = new float[8];
         goal(n);
         System.arraycopy(n, 3, n, 0, 3);
         n[6] = now % 100000L;
         n[7] = 8.0F;
         return n;
      });
      long gone = Math.min(20L, Math.floorMod(now % 100000L - (long)o[6], 100000L));
      if (gone > 0L) {
         o[6] = now % 100000L;
         float k = 1.0F - (float)Math.pow(0.82, gone);

         for (int i = 0; i < 3; i++) {
            o[i] += (o[i + 3] - o[i]) * k;
         }

         o[7] -= gone;
         if (o[7] <= 0.0F) {
            goal(o);
            o[7] = 7.0F + (float)Math.random() * 14.0F;
         }
      }

      return new Vec3(
         b.minX + b.getXsize() * (0.5 + o[0]), b.minY + b.getYsize() * o[1], b.minZ + b.getZsize() * (0.5 + o[2])
      );
   }

   private static void goal(float[] o) {
      o[3] = (float)((Math.random() + Math.random() - 1.0) * 0.32);
      o[4] = 0.38F + (float)((Math.random() + Math.random()) * 0.21);
      o[5] = (float)((Math.random() + Math.random() - 1.0) * 0.32);
   }

   public static void look(Supplier<Vec3> to, double speed, double smooth, int prio) {
      look(to, speed, smooth, prio, 0.0);
   }

   /**
    * Gleitet wie eine Handbewegung zum Ziel: weich an, schnell durch, weich aus. Nie ein Sprung.
    * speed ist die Obergrenze, arriveTicks der Moment, in dem der Blick dort sein muss. Ohne Angabe so zügig wie eine schnelle Hand.
    */
   public static void look(Supplier<Vec3> to, double speed, double smooth, int prio, double arriveTicks) {
      if (Modules.current != null && !helping) {
         TURNS.put(Modules.current, Inv.now());
      }

      if ((ttl <= 0 || Rot.prio <= prio) && !rests(to, prio)) {
         long now = clock.getAsLong();
         Vec3 t = to.get();
         boolean fresh = ttl <= 0;
         target = to;
         lead = Vec3.ZERO;
         way = Vec3.ZERO;
         along = false;
         owner = Modules.current;
         Rot.speed = speed;
         Rot.smooth = Compat.clamp(smooth, 0.0, 1.0);
         Rot.prio = prio;
         ttl = 2;
         if (fresh) {
            restYaw = restPitch = 0.0;
         }

         if (t != null && mc.player != null) {
            float[] a = angles(t);
            if (fresh || Math.hypot(Mth.wrapDegrees(a[0] - aimYaw), a[1] - aimPitch) > 15.0) {
               begin(now, Math.hypot(Mth.wrapDegrees(a[0] - mc.player.getYRot()), a[1] - mc.player.getXRot()));
            }

            aimYaw = a[0];
            aimPitch = a[1];
         }

         due = Math.max(soonest, now + (long)(Math.max(0.0, arriveTicks) * 5.0E7));
      }
   }

   /** Wann welches Modul zuletzt selbst gedreht hat. */
   private static final java.util.Map<Module, Long> TURNS = new java.util.IdentityHashMap<>();
   private static boolean helping;

   /** Dreht dieses Modul die Kamera gerade selbst? Sonst hat es die Einstellung dafür aus, oder es gibt keine. */
   static boolean self() {
      return Modules.current == null || Inv.now() - TURNS.getOrDefault(Modules.current, -100L) <= 1L;
   }

   /** Für einen Klick, zu dem der Blick noch nicht passt. Dreht das Modul schon selbst, dann so schnell, wie es dort eingestellt ist. */
   static void help(Supplier<Vec3> to) {
      help(to, pace(), 0.2, 0.0);
   }

   /** Dreht das Modul schon selbst, dann das Tempo, das dort eingestellt ist. */
   static double pace() {
      return self() && owner == Modules.current && ttl > 0 ? speed : 900.0;
   }

   static void help(Supplier<Vec3> to, double pace, double smooth, double arriveTicks) {
      helping = true;

      try {
         look(to, pace, smooth, 20, arriveTicks);
      } finally {
         helping = false;
      }
   }

   /** Von wann bis wann dieses Modul nicht dreht, und ab wann neu gewürfelt wird. */
   private static long quits, wakes, rolls;
   private static Module idle;

   /** Bei diesen Modulen muss jede Drehung sitzen: Taps, Laufen von selbst und alles, was mich rettet, auch der Streitkolben im Fallen. Und wer um seinen Gegner kreist, verlöre ihn sonst. */
   private static boolean must(Module m) {
      return m == null || m instanceof methodclient.modules.Crystal.AutoTTap || m instanceof methodclient.modules.Crystal.AutoDtap
         || m instanceof methodclient.modules.Pvp.AutoClutch || m instanceof methodclient.modules.Pvp.StunSlam
         || m instanceof methodclient.modules.Fight.Extinguish || m instanceof methodclient.modules.World.Scaffold || m.getClass().getEnclosingClass() == methodclient.modules.Baritone.class
         || m instanceof methodclient.modules.Combat.KillAura && methodclient.core.Modules.get(methodclient.modules.Movement.TargetStrafe.class).active();
   }

   /** Manchmal lässt die Hand eine Drehung bleiben oder hört mittendrin auf. Der Blick läuft dann weich aus, und der Spieler schaut selbst hin. */
   private static boolean rests(Supplier<Vec3> to, int prio) {
      Module m = Modules.current;
      double p = Human.lazy();
      if (p <= 0.0 || must(m) || mc.player == null) {
         return false;
      }

      long now = clock.getAsLong();
      if (idle != m || now >= rolls) {
         Vec3 t = to.get();
         float[] a = t == null ? null : angles(t);
         if (a == null || Math.hypot(Mth.wrapDegrees(a[0] - mc.player.getYRot()), a[1] - mc.player.getXRot()) < 12.0) {
            // Kleine Korrekturen macht jeder
            return false;
         }

         idle = m;
         rolls = now + (long)((2.5 + Math.random() * 2.5) * 1.0E9);
         boolean skip = Math.random() < p;
         // Jedes dritte Mal gar nicht erst angefangen, sonst irgendwo unterwegs
         quits = !skip ? Long.MAX_VALUE : now + (Math.random() < 0.33 ? 0L : (long)((0.03 + Math.random() * 0.12) * 1.0E9));
         wakes = skip ? now + (long)((0.6 + Math.random() * 0.9) * 1.0E9) : 0L;
      }

      return now >= quits && now < wakes;
   }

   /**
    * Bis zum Klick gehe ich nach dem Schritt von diesem Tick noch so viel weiter: Der Blick soll von dort aus stimmen. Der Schritt selbst zählt
    * nicht mit, denn gedreht wird erst danach. Gilt nur für das eben gesetzte Ziel.
    */
   public static void lead(Vec3 more) {
      lead = more;
   }

   /** Ich laufe am Ziel vorbei, der Blick geht jeden Schritt Bild für Bild mit. step: So weit komme ich in diesem Tick ungefähr. */
   public static void stride(Vec3 step) {
      way = step;
      along = true;
      gone = 0.0;
   }

   private static void begin(long now, double dist) {
      double r = Math.random() + Math.random() - 1.0;
      mood = speed >= 1400.0 ? 1.0 + r * 0.05 : 1.08 + r * 0.24;
      soonest = now + (long)(duration(dist) * mood * 1.0E9);
      curve = dist > 8.0 ? (Math.random() - 0.5) * 0.16 : 0.0;
   }

   /** So lange braucht eine schnelle Hand für diesen Winkel, in Sekunden. */
   private static double duration(double dist) {
      double hand = speed >= 1400.0 ? 0.044 + 0.0005 * Math.max(0.0, dist - 60.0) : 0.05 + 0.001 * dist;
      return speed >= 1400.0 ? hand : Math.max(hand, dist * 1.3 * (1.0 + smooth) / speed);
   }

   /** Der Blick selbst ist schon umgesprungen (ein Schlag braucht das im selben Tick), das Bild gleitet hinterher. */
   public static void glide(float yaw, float pitch) {
      float[] o = offset();
      glideYaw = Mth.wrapDegrees(yaw - mc.player.getYRot()) + o[0];
      glidePitch = pitch - mc.player.getXRot() + o[1];
      glideFrom = clock.getAsLong();
      glideTime = 0.05 + 0.0009 * Math.hypot(glideYaw, glidePitch);
   }

   /** Der Blick springt sofort dorthin und bleibt da, das Bild gleitet hinterher. Für Schläge, bei denen es auf genau diesen Tick ankommt. */
   public static void snap(float yaw, float pitch) {
      float y = mc.player.getYRot(), p = mc.player.getXRot();
      mc.player.setYRot(y + notched(Mth.wrapDegrees(yaw - y)));
      mc.player.setXRot(Compat.clamp(p + notched(pitch - p), -90.0F, 90.0F));
      restYaw = restPitch = 0.0;
      glide(y, p);
      ttl = 0;
      vy = vp = ay = ap = 0.0;
   }

   public static float[] offset() {
      double x = glideTime <= 0.0 ? 1.0 : (clock.getAsLong() - glideFrom) / 1.0E9 / glideTime;
      if (x >= 1.0) {
         glideTime = 0.0;
         return new float[]{0.0F, 0.0F};
      }

      float k = (float)(1.0 - x * x * x * (10.0 - 15.0 * x + 6.0 * x * x));
      return new float[]{glideYaw * k, glidePitch * k};
   }

   /** Wohin ich nach links und rechts schaue: so, wie es in diesem und im letzten Tick zum Server ging. */
   private static float sent, before, sentPitch;

   public static void tick() {
      if (ttl > 0) {
         ttl--;
      }

      gone = 0.0;
   }

   /** Mein Schritt geht raus, und mit ihm dieser Blick. */
   static void went() {
      if (mc.player != null) {
         before = sent;
         sent = mc.player.getYRot();
         sentPitch = mc.player.getXRot();
      }
   }

   public static float sentPitch() {
      return sentPitch;
   }

   public static float sent() {
      return sent;
   }

   /** Dahin schaue ich für den Server: der Blick aus dem letzten Bewegungs-Paket. */
   public static Vec3 told() {
      return Vec3.directionFromRotation(sentPitch, sent);
   }

   /** So schaut mein Kopf gerade auf dem Server: hoch und runter sofort, nach links und rechts erst einen Tick später. Danach richtet sich der Speer. */
   public static Vec3 head() {
      return Vec3.directionFromRotation(sentPitch, before);
   }

   public static void stop() {
      ttl = 0;
   }

   /** Dieses Modul ist aus: seine Drehung hält sofort an. */
   public static void drop(Module m) {
      if (owner == m) {
         owner = null;
         ttl = 0;
         vy = 0.0;
         vp = 0.0;
         ay = 0.0;
         ap = 0.0;
      }
   }

   public static void frame() {
      long now = clock.getAsLong();
      double dt = Math.min(0.05, (now - last) / 1.0E9);
      last = now;
      if (mc.player != null && mc.gui.screen() == null) {
         if (ttl > 0) {
            apply(now, dt);
         } else {
            brake(dt);
         }
      } else {
         vp = 0.0;
         vy = 0.0;
         ay = 0.0;
         ap = 0.0;
      }
   }

   private static double accel() {
      return Math.max(600.0, speed * (14.0 - 11.0 * smooth));
   }

   private static void brake(double dt) {
      ay = 0.0;
      ap = 0.0;
      double v = Math.hypot(vy, vp);
      if (v < 0.5) {
         vp = 0.0;
         vy = 0.0;
      } else {
         double nv = Math.max(0.0, v - accel() * 4.0 * dt);
         vy *= nv / v;
         vp *= nv / v;
         turn(vy * dt, vp * dt);
      }
   }

   /** So lange hatte der Blick im letzten Bild noch bis zum Ziel. */
   private static double planned;

   private static void apply(long now, double dt) {
      LocalPlayer p = mc.player;
      Vec3 t = target == null ? null : target.get();
      if (p != null && t != null && dt > 0.0) {
         t = t.subtract(lead);
         float[] a = angles(t);
         // So weit wandert das Ziel bis zum nächsten Bild, weil ich daran vorbeilaufe. Fast unter mir dreht jeder kleine Schritt den Blick weit herum, da nicht
         double wy = 0.0, wp = 0.0;
         Vec3 step = along ? new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo) : Vec3.ZERO;
         if (step.lengthSqr() > 1.0E-6 && step.lengthSqr() < 4.0) {
            float[] b = angles(t.add(step));
            if (Math.abs(Mth.wrapDegrees(a[0] - b[0])) < 25.0F && Math.abs(a[1] - b[1]) < 25.0F) {
               // Von da, wo ich eben noch war, in gleich großen Stücken bis zum nächsten Tick. Beim letzten Bild davor muss es ganz stimmen, darum etwas Vorsprung
               double to = gone + (1.0 - gone) * Math.min(1.0, dt * 25.0 / Math.max(1.0E-3, 1.0 - part.getAsDouble()));
               a = angles(t.add(step.scale(1.0 - gone)));
               b = angles(t.add(step.scale(1.0 - to)));
               wy = Mth.wrapDegrees(b[0] - a[0]);
               wp = b[1] - a[1];
               gone = to;
            }
         }

         double dy = Mth.wrapDegrees(a[0] - p.getYRot()) - restYaw;
         double dp = a[1] - p.getXRot() - restPitch;
         double dist = Math.hypot(dy, dp);
         double left = (due - now) / 1.0E9;
         if (left <= 0.0 && dist > 4.0) {
            begin(now, dist);
            due = soonest;
            left = (due - now) / 1.0E9;
         }

         // Bei einer schnellen Drehung zählt der Moment, in dem sie da sein soll. Danach holt der Blick kleine Fehler weich auf
         left = Math.max(left, speed >= 1400.0 && left > 0.0 ? dt : Math.max(0.03, dist < 4.0 ? dist * 1.3 * (1.0 + smooth) / speed : 0.0));
         if (speed >= 1400.0 && left < dt * 1.3 && (1.0 - part.getAsDouble()) * 0.05 < dt * 1.2) {
            // Das letzte Bild vor dem Tick, und ein Bild später wäre er sowieso da
            left = dt;
         }

         // Ist der Blick schon unterwegs und hat auf einmal viel mehr Zeit, kommt eine Hand trotzdem gleich an, statt daran vorbei oder erst in die falsche Richtung zu schwingen
         double fast = dist < 1.0E-6 ? 0.0 : ((vy - wy / dt) * dy + (vp - wp / dt) * dp) / dist;
         if (fast > 1.0) {
            left = Math.min(left, Math.max(0.05, 2.2 * dist / fast));
         } else if (fast < -20.0) {
            left = Math.min(left, Math.max(0.1, 1.5 * duration(dist)));
         }

         if (left > planned) {
            double k = planned / left;
            ay *= k * k;
            ap *= k * k;
         }

         planned = Math.max(dt, left - dt);
         // Leichter Bogen, der zum Ziel hin verschwindet
         double by = dy - dp * curve;
         double bp = dp + dy * curve;
         double[] y = step(by, vy - wy / dt, ay, left, dt);
         double[] x = step(bp, vp - wp / dt, ap, left, dt);
         vy = y[1] + wy / dt;
         ay = y[2];
         vp = x[1] + wp / dt;
         ap = x[2];
         // Bei wenig FPS lieber im näheren Bild ankommen als eins zu spät
         if (dt >= left) {
            vy = wy / dt;
            vp = wp / dt;
            ay = 0.0;
            ap = 0.0;
            y[0] = dy;
            x[0] = dp;
         }

         turn(y[0] + wy, x[0] + wp);
      }
   }

   /** Nur für Tests: wie weit der Blick noch weg ist und wie lange er noch braucht. */
   public static String state() {
      Vec3 t = ttl > 0 && target != null ? target.get() : null;
      if (t == null || mc.player == null) {
         return "ohne Ziel";
      }

      float[] a = angles(t.subtract(lead)), b = angles(t);
      return String.format(java.util.Locale.ROOT, "Blick %.1f %.1f fehlt %.1f %.1f (ohne Schritt %.1f %.1f) in %.0f ms", mc.player.getYRot(), mc.player.getXRot(), Mth.wrapDegrees(a[0] - mc.player.getYRot()), a[1] - mc.player.getXRot(),
         Mth.wrapDegrees(b[0] - mc.player.getYRot()), b[1] - mc.player.getXRot(), (due - clock.getAsLong()) / 1.0E6);
   }

   /** Wohin ich im nächsten Tick schaue, wenn die Drehung so weiterläuft. */
   public static float soon() {
      return soon(1);
   }

   public static float soon(int ticks) {
      LocalPlayer p = mc.player;
      // Der nächste Schritt geht noch in diesem Tick raus, bis dahin dreht sich nichts mehr
      Vec3 t = ticks > 1 && ttl > 0 && target != null ? target.get() : null;
      if (t == null) {
         return p.getYRot();
      }

      float[] a = angles(t.subtract(lead).subtract(way));
      double dy = Mth.wrapDegrees(a[0] - p.getYRot()), dist = Math.hypot(dy, a[1] - p.getXRot());
      double left = Math.max((due - clock.getAsLong()) / 1.0E9, Math.max(0.03, dist < 4.0 ? dist * 1.3 * (1.0 + smooth) / speed : 0.0));
      return p.getYRot() + (float)step(dy, vy, ay, left, 0.05 * (ticks - 1))[0];
   }

   /** Ein Stück der ruckärmsten Bahn, die nach left Sekunden genau d weiter und dort in Ruhe ist: {Weg, Tempo, Beschleunigung}. */
   private static double[] step(double d, double v, double a, double left, double dt) {
      if (dt >= left) {
         return new double[]{d, 0.0, 0.0};
      }

      double c = left;
      double c3 = (20.0 * d - 12.0 * v * c - 3.0 * a * c * c) / (2.0 * c * c * c);
      double c4 = (-30.0 * d + 16.0 * v * c + 3.0 * a * c * c) / (2.0 * c * c * c * c);
      double c5 = (12.0 * d - 6.0 * v * c - a * c * c) / (2.0 * c * c * c * c * c);
      double h = dt;
      return new double[]{
         v * h + a * h * h / 2.0 + c3 * h * h * h + c4 * h * h * h * h + c5 * h * h * h * h * h,
         v + a * h + 3.0 * c3 * h * h + 4.0 * c4 * h * h * h + 5.0 * c5 * h * h * h * h,
         a + 6.0 * c3 * h + 12.0 * c4 * h * h + 20.0 * c5 * h * h * h
      };
   }

   /** So viel vom Weg fehlt noch, weil die Maus nur ganze Schritte kennt. */
   private static double restYaw, restPitch;

   /** Eine Maus dreht nur in ganzen Schritten, wie groß die sind, sagt die Empfindlichkeit. Dazwischen bleibt auch hier kein Blick stehen. */
   public static float notched(double way) {
      double s = mc.options.sensitivity().get() * 0.6F + 0.2F, n = s * s * s * 8.0;
      return (float)(Math.rint(way / (n * 0.15F)) * n) * 0.15F;
   }

   private static void turn(double yaw, double pitch) {
      LocalPlayer p = mc.player;
      restYaw += yaw;
      restPitch += pitch;
      float y = notched(restYaw), x = notched(restPitch);
      restYaw -= y;
      restPitch -= x;
      float np = Compat.clamp(p.getXRot() + x, -90.0F, 90.0F);
      p.setYRot(p.getYRot() + y);
      p.yRotO += y;
      p.xRotO = p.xRotO + (np - p.getXRot());
      p.setXRot(np);
   }

   public static float[] angles(Vec3 to) {
      Vec3 d = to.subtract(mc.player.getEyePosition());
      double h = Math.sqrt(d.x * d.x + d.z * d.z);
      return new float[]{(float)Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0F, (float)(-Math.toDegrees(Math.atan2(d.y, h)))};
   }

   public static double angleTo(Vec3 to) {
      Vec3 d = to.subtract(mc.player.getEyePosition()).normalize();
      return Math.toDegrees(Math.acos(Compat.clamp(d.dot(look()), -1.0, 1.0)));
   }

   public static Vec3 look() {
      return Vec3.directionFromRotation(mc.player.getXRot(), mc.player.getYRot());
   }

   public static Vec3 far(float yaw, float pitch) {
      return mc.player.getEyePosition().add(Vec3.directionFromRotation(pitch, yaw).scale(64.0));
   }
}
