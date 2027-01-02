package methodclient.util;

import methodclient.modules.Render;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Rechnet aus, wie viel Schaden jeder Treffer gemacht hat. Das Leben, das der Server schickt, spielt keine Rolle. */
public final class Hits {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Map<Integer, Track> tracks = new HashMap<>();

   private Hits() {
   }

   /** at: seit wann der Treffer da ist. */
   private static void show(LivingEntity e, float amount, boolean sure, long at) {
      if (amount > 0.04F) {
         Tally.hurt(e, amount, sure, at);
         Render.DamageNumbers.hurt(e, amount);
      }
   }

   /** Eigener Schlag: jetzt ausrechnen, denn danach ist die Waffe nicht mehr aufgeladen. */
   public static void attack(Entity e) {
      if (e instanceof LivingEntity l && mc.level != null) {
         Track t = tracks.computeIfAbsent(e.getId(), k -> new Track());
         t.mine = Hurt.mine(l);
         t.real = Hurt.real(l, t.mine, mc.level.damageSources().playerAttack(mc.player), true);
         t.at = Inv.now();
         t.open = true;
      }
   }

   /** Der Treffer kam in der Schutzzeit an: dann zählt nur, was über dem letzten liegt. */
   private static void extra(LivingEntity l, Track t, float raw, DamageSource s, boolean mine, long n, long at) {
      // War schon der Treffer davor unbekannt, ist auch der Rest nicht sicher
      if (n - t.tick <= 10L && t.raw > 0.0F && raw > t.raw + 0.01F) {
         show(l, Hurt.real(l, raw - t.raw, s, mine), true, at);
         t.raw = raw;
      }
   }

   public static void tick() {
      if (mc.level == null || mc.player == null) {
         tracks.clear();
         return;
      }

      long n = Inv.now();
      int lag = Spots.lag();

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof LivingEntity l && l.distanceToSqr(mc.player) < 16384.0) {
            Track t = tracks.computeIfAbsent(e.getId(), k -> new Track());
            t.seen = n;
            boolean hit = l.hurtTime > t.hurt;
            t.hurt = l.hurtTime;
            // Echte Höhe vom Server, das Bild hinkt etwas hinterher
            double y = l == mc.player ? l.getY() : Spots.now(l).y;
            if (l.onGround()) {
               t.ground++;
            } else {
               // Gefallen wird ab der Kante, nicht erst ab dem ersten Tick in der Luft
               t.top = t.ground > 0 ? Math.max(t.y, y) : Math.max(t.top, y);
               t.ground = 0;
            }

            t.y = y;
            float blast = Dmg.lastBlast(l);
            long boom = Dmg.blastTick(l);
            DamageSource s = l.getLastDamageSource();
            if (hit && s != null) {
               float raw;
               float real;
               boolean sure = true;
               if (s.is(DamageTypeTags.IS_EXPLOSION)) {
                  raw = blast;
                  real = Hurt.real(l, raw, s, false);
                  t.boom = boom;
               } else if (s.getDirectEntity() == mc.player && t.at >= n - 40L && !s.is(DamageTypeTags.IS_PROJECTILE)) {
                  raw = t.mine;
                  real = t.real;
                  t.open = false;
               } else {
                  raw = Hurt.raw(l, s, t.top - Math.min(y, Spots.floor(l.getBoundingBox())));
                  real = Hurt.real(l, raw, s, false);
                  sure = false;
               }

               t.raw = raw;
               t.tick = n;
               show(l, real, sure, n);
            } else if (blast > 0.0F && boom != t.boom && Inv.now() - boom >= 1L) {
               t.boom = boom;
               extra(l, t, blast, mc.level.damageSources().explosion(null), false, n, boom);
            } else if (t.open && n - t.at > lag + 2) {
               t.open = false;
               extra(l, t, t.mine, mc.level.damageSources().playerAttack(mc.player), true, n, t.at);
            }
         }
      }

      tracks.values().removeIf(t -> n - Math.max(t.seen, t.at) > 100L);
   }

   private static final class Track {
      int hurt = 10;
      int ground;
      double top;
      double y;
      float raw;
      long tick = -100L;
      float mine;
      float real;
      long at = -100L;
      boolean open;
      long boom = -1L;
      long seen;
   }
}
