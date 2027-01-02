package methodclient.util;

import methodclient.modules.Client;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class Stats {
   private static final Minecraft mc = Minecraft.getInstance();
   public static int hits;
   public static int combo;
   public static int bestCombo;
   public static int kills;
   public static int deaths;
   public static int streak;
   public static double reach;
   public static long start = System.currentTimeMillis();
   public static long lastHit;
   public static LivingEntity target;
   private static float targetHp;
   private static float myHp;
   private static boolean dead;
   private static final Deque<Long> LEFT = new ArrayDeque<>();
   private static final Deque<Long> RIGHT = new ArrayDeque<>();
   public static final List<Stats.Event> LOG = new ArrayList<>();

   private Stats() {
   }

   public static void click(int button) {
      if (button == 0) {
         LEFT.add(System.currentTimeMillis());
      } else if (button == 1) {
         RIGHT.add(System.currentTimeMillis());
      }
   }

   public static int cps(int button) {
      Deque<Long> d = button == 0 ? LEFT : RIGHT;
      long now = System.currentTimeMillis();

      while (!d.isEmpty() && now - d.peek() > 1000L) {
         d.poll();
      }

      return d.size();
   }

   public static void attack(Entity e) {
      if (e instanceof LivingEntity l && l.isAlive()) {
         if (l != target) {
            target = l;
            targetHp = Dmg.health(l);
            combo = 0;
         }

         hits++;
         combo++;
         bestCombo = Math.max(bestCombo, combo);
         reach = Act.distance(l);
         lastHit = System.currentTimeMillis();
      }
   }

   private static void log(Stats.Event e) {
      LOG.add(e);

      while (LOG.size() > 30) {
         LOG.removeFirst();
      }
   }

   public static boolean fighting(double seconds) {
      return System.currentTimeMillis() - lastHit < seconds * 1000.0 || mc.player != null && mc.player.hurtTime > 0;
   }

   public static void tick() {
      long now = System.currentTimeMillis();
      if (mc.player == null) {
         target = null;
      } else {
         float me = Dmg.health(mc.player);
         if (myHp > 0.0F && me < myHp - 0.05F) {
            log(new Stats.Event(now, me - myHp, true, ""));
            if (mc.player.hurtTime > 0 && mc.player.getLastHurtByMob() != null) {
               combo = 0;
            }
         } else if (me > myHp + 0.9F && myHp > 0.0F) {
            log(new Stats.Event(now, me - myHp, true, ""));
         }

         myHp = me;
         if (mc.player.hurtTime == mc.player.hurtDuration - 1 && mc.player.hurtDuration > 0) {
            combo = 0;
         }

         if (mc.player.isDeadOrDying() && !dead) {
            deaths++;
            streak = 0;
            combo = 0;
         }

         dead = mc.player.isDeadOrDying();
         if (target != null) {
            float hp = target.isAlive() ? Dmg.health(target) : 0.0F;
            if (hp < targetHp - 0.05F) {
               log(new Stats.Event(now, hp - targetHp, false, target.getName().getString()));
            }

            targetHp = hp;
            if (target.isAlive() && (!target.isRemoved() || !(target.getHealth() <= 0.0F))) {
               if (now - lastHit > 15000L || target.isRemoved()) {
                  target = null;
               }
            } else {
               if (now - lastHit < 8000L && target.getHealth() <= 0.0F) {
                  if (target instanceof Player) {
                     kills++;
                     streak++;
                  }

                  Client.AutoMessage.killed(target);
               }

               target = null;
               combo = 0;
            }
         }
      }
   }

   public static void reset() {
      streak = 0;
      deaths = 0;
      kills = 0;
      bestCombo = 0;
      combo = 0;
      hits = 0;
      reach = 0.0;
      start = System.currentTimeMillis();
      LOG.clear();
   }

   public record Event(long time, float amount, boolean me, String who) {
   }
}
