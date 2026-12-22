package allahclient.util;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class Rot {
   private static final Minecraft mc = Minecraft.getInstance();
   private static Supplier<Vec3> target;
   private static double speed;
   private static double smooth;
   private static long due;
   private static double vy;
   private static double vp;
   private static int prio;
   private static int ttl;
   private static long last;

   private Rot() {
   }

   public static void look(Supplier<Vec3> to, double speed, double smooth, int prio) {
      look(to, speed, smooth, prio, 0.0);
   }

   /** speed ist nur die Obergrenze. Gedreht wird so langsam, dass der Blick in arriveTicks ankommt, ohne Angabe bis zum nächsten Tick. */
   public static void look(Supplier<Vec3> to, double speed, double smooth, int prio, double arriveTicks) {
      if (ttl <= 0 || Rot.prio <= prio) {
         target = to;
         Rot.speed = speed;
         Rot.smooth = Compat.clamp(smooth, 0.0, 1.0);
         Rot.prio = prio;
         due = System.nanoTime() + (long)(Math.max(1.0, arriveTicks) * 5.0E7);
         ttl = 2;
         if (speed >= 1800.0 && arriveTicks < 1.0) {
            apply(0.0, true);
            vp = 0.0;
            vy = 0.0;
         }
      }
   }

   public static void tick() {
      if (ttl > 0) {
         ttl--;
      }
   }

   public static void stop() {
      ttl = 0;
   }

   public static void frame() {
      long now = System.nanoTime();
      double dt = Math.min(0.05, (now - last) / 1.0E9);
      last = now;
      if (mc.player != null && mc.gui.screen() == null) {
         if (ttl > 0) {
            apply(dt, false);
         } else {
            brake(dt);
         }
      } else {
         vp = 0.0;
         vy = 0.0;
      }
   }

   private static double accel() {
      return Math.max(600.0, speed * (14.0 - 11.0 * smooth));
   }

   private static void brake(double dt) {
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

   private static void apply(double dt, boolean instant) {
      LocalPlayer p = mc.player;
      Vec3 t = target == null ? null : target.get();
      if (p != null && t != null) {
         float[] a = angles(t);
         double dy = Mth.wrapDegrees(a[0] - p.getYRot());
         double dp = a[1] - p.getXRot();
         double dist = Math.hypot(dy, dp);
         if (instant) {
            turn(dy, dp);
         } else if (dist < 0.05 && Math.hypot(vy, vp) < 2.0) {
            vp = 0.0;
            vy = 0.0;
         } else {
            double acc = accel();
            double time = Math.max(0.012, (due - System.nanoTime()) / 1.0E9);
            double max = Math.min(speed, Math.max(dist / time * 1.15, 25.0));

            double want = Math.min(max, Math.sqrt(2.0 * acc * dist));
            double wy = dist < 1.0E-6 ? 0.0 : dy / dist * want;
            double wp = dist < 1.0E-6 ? 0.0 : dp / dist * want;
            double ey = wy - vy;
            double ep = wp - vp;
            double e = Math.hypot(ey, ep);
            double m = acc * dt;
            if (e > m) {
               ey *= m / e;
               ep *= m / e;
            }

            vy += ey;
            vp += ep;
            double sy = vy * dt;
            double sp = vp * dt;
            double s = Math.hypot(sy, sp);
            if (s > dist && s > 0.0) {
               double k = dist / s;
               sy *= k;
               sp *= k;
               vy *= k;
               vp *= k;
            }

            turn(sy, sp);
         }
      }
   }

   private static void turn(double yaw, double pitch) {
      LocalPlayer p = mc.player;
      float y = (float)yaw;
      float np = Compat.clamp((float)(p.getXRot() + pitch), -90.0F, 90.0F);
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
