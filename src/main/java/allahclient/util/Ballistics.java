package allahclient.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Ballistics {
   private static final Minecraft mc = Minecraft.getInstance();

   private Ballistics() {
   }

   public static Ballistics.Shot shot(ItemStack s, boolean full) {
      Item i = s.getItem();
      boolean using = mc.player.isUsingItem();
      if (i instanceof BowItem) {
         if (!using && !full) {
            return null;
         }

         double v = (full ? 1.0F : BowItem.getPowerForTime(mc.player.getTicksUsingItem())) * 3.0F;
         return v < 0.05 ? null : new Ballistics.Shot(v, 0.05, 0.0F);
      } else {
         if (i instanceof CrossbowItem) {
            return !full && !CrossbowItem.isCharged(s) ? null : new Ballistics.Shot(3.15, 0.05, 0.0F);
         }

         if (!s.is(Items.TRIDENT)) {
            if (s.is(Items.ENDER_PEARL) || s.is(Items.SNOWBALL) || s.is(Items.EGG) || s.is(Items.BROWN_EGG) || s.is(Items.BLUE_EGG)) {
               return new Ballistics.Shot(1.5, 0.03, 0.0F);
            } else if (s.is(Items.WIND_CHARGE)) {
               return new Ballistics.Shot(1.5, 0.0, 0.0F);
            } else if (i instanceof ThrowablePotionItem) {
               return new Ballistics.Shot(0.5, 0.05, -20.0F);
            } else {
               return s.is(Items.EXPERIENCE_BOTTLE) ? new Ballistics.Shot(0.7, 0.07, -20.0F) : null;
            }
         } else {
            return !using && !full ? null : new Ballistics.Shot(2.5, 0.05, 0.0F);
         }
      }
   }

   public static Vec3 velocity(Ballistics.Shot s, float yaw, float pitch, boolean own) {
      double ry = Math.toRadians(yaw);
      double rp = Math.toRadians(pitch);
      Vec3 v = new Vec3(-Math.sin(ry) * Math.cos(rp), -Math.sin(Math.toRadians(pitch + s.up)), Math.cos(ry) * Math.cos(rp)).normalize().scale(s.speed);
      if (!own) {
         return v;
      }

      Vec3 m = mc.player.getKnownMovement();
      return v.add(m.x, mc.player.onGround() ? 0.0 : m.y, m.z);
   }

   public static Ballistics.Flight fly(Vec3 p, Vec3 v, double gravity, double drag, Entity owner, int max) {
      return fly(p, v, gravity, drag, owner, max, 0.0F);
   }

   /** slack: So viel dicker zählt jeder, weil kein Wurf ganz genau ist. */
   private static Ballistics.Flight fly(Vec3 p, Vec3 v, double gravity, double drag, Entity owner, int max, float slack) {
      List<Vec3> pts = new ArrayList<>();
      pts.add(p);

      for (int t = 1; t <= max; t++) {
         Vec3 n = p.add(v);
         HitResult h = mc.level.clip(new ClipContext(p, n, Block.COLLIDER, Fluid.NONE, mc.player));
         boolean land = h.getType() != Type.MISS;
         if (land) {
            n = h.getLocation();
         }

         EntityHitResult eh = ProjectileUtil.getEntityHitResult(
            mc.level,
            owner == null ? mc.player : owner,
            p,
            n,
            new AABB(p, n).inflate(1.0),
            e -> e.isAlive() && e.isPickable() && !e.isSpectator() && e != owner,
            // Je länger etwas fliegt, desto leichter trifft es, genau wie im Spiel
            Math.max(0.0F, Math.min(0.3F, (t - 2) / 20.0F)) + slack
         );
         pts.add(eh != null ? eh.getLocation() : n);
         if (eh != null) {
            return new Ballistics.Flight(pts, eh.getEntity(), true, t);
         }

         if (land) {
            return new Ballistics.Flight(pts, null, true, t);
         }

         p = n;
         v = v.scale(drag).add(0.0, -gravity, 0.0);
         if (p.y < mc.level.getMinY() - 64) {
            break;
         }
      }

      return new Ballistics.Flight(pts, null, false, max);
   }

   /** Blick für einen Wurf dorthin: der flachste, der wirklich hinkommt. Ein hoher Bogen braucht viel länger und zählt nur, wenn flach etwas im Weg ist. */
   public static float[] aim(Vec3 target, double speed, double gravity, double drag, double tolerance) {
      Vec3 eye = new Vec3(mc.player.getX(), mc.player.getEyeY() - 0.1, mc.player.getZ());
      float yaw = (float)Math.toDegrees(Math.atan2(-(target.x - eye.x), target.z - eye.z));
      Ballistics.Shot sh = new Ballistics.Shot(speed, gravity, 0.0F);
      float[] best = null;
      double bestErr = tolerance, before = 1.0E9, here = landError(eye, sh, yaw, 60.0F, target, drag);

      for (float pitch = 60.0F; pitch >= -85.0F; pitch -= 1.5F) {
         double after = landError(eye, sh, yaw, pitch - 1.5F, target, drag);
         if (here < 1.0E8 && here <= before && here < after) {
            // Hier landet er näher am Ziel als etwas flacher oder steiler: genau hinsehen
            float p = pitch, w = yaw;
            double err = here;

            for (float q = pitch - 1.4F; q < pitch + 1.45F; q += 0.1F) {
               double d = landError(eye, sh, yaw, q, target, drag);
               if (d < err) {
                  err = d;
                  p = q;
               }
            }

            for (float dy = -3.0F; dy <= 3.0F && err > 0.05; dy += 0.25F) {
               double d = landError(eye, sh, yaw + dy, p, target, drag);
               if (d < err) {
                  err = d;
                  w = yaw + dy;
               }
            }

            if (err <= bestErr) {
               bestErr = err;
               best = new float[]{w, p};
               if (err <= Math.min(0.35, tolerance)) {
                  return best;
               }
            }
         }

         before = here;
         here = after;
      }

      return best;
   }

   private static double landError(Vec3 eye, Ballistics.Shot sh, float yaw, float pitch, Vec3 target, double drag) {
      Ballistics.Flight f = fly(eye, velocity(sh, yaw, pitch, true), sh.gravity, drag, mc.player, 160, 0.25F);
      if (!f.landed()) {
         return 1.0E9;
      }

      Vec3 e = f.end();
      return Math.hypot(e.x - target.x, e.z - target.z) + Math.abs(e.y - target.y) * 0.5;
   }

   public static float pitchFor(Vec3 from, Vec3 to, double speed, double gravity) {
      double dx = Math.hypot(to.x - from.x, to.z - from.z);
      double best = 1.0E9;
      float res = Float.NaN;

      for (float a = -60.0F; a <= 60.0F; a += 0.5F) {
         double vx = Math.cos(Math.toRadians(a)) * speed;
         double vy = Math.sin(Math.toRadians(a)) * speed;
         double x = 0.0;
         double y = 0.0;

         for (int t = 0; t < 100 && x < dx; t++) {
            if (x + vx >= dx) {
               y += vy * (dx - x) / vx;
               x = dx;
               break;
            }

            x += vx;
            y += vy;
            vx *= 0.99;
            vy = vy * 0.99 - gravity;
         }

         double err = Math.abs(y - (to.y - from.y));
         if (x >= dx && err < best - 0.001) {
            best = err;
            res = -a;
         }
      }

      return best < 0.6 ? res : Float.NaN;
   }

   public record Flight(List<Vec3> points, Entity hit, boolean landed, int ticks) {
      public Vec3 end() {
         return this.points.getLast();
      }
   }

   public record Shot(double speed, double gravity, float up) {
   }
}
