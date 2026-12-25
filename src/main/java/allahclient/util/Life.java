package allahclient.util;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Das Leben anderer Spieler. Schickt der Server erfundene Werte, wird es aus Treffern, Heilung und Totems ausgerechnet. */
public final class Life {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Map<UUID, Life> ALL = new HashMap<>();
   /** Wie oft der Server etwas gemeldet hat, das nicht sein kann, und wie oft es gepasst hat. */
   private static float lies, truths;
   private static Object server;
   /** Ab so vielen Widersprüchen gilt das Leben vom Server als erfunden. */
   private static final float ENOUGH = 3.0F;

   private float told = -1.0F;
   private float hearts = 20.0F, gold;
   private int hurtTime;
   private long hurtAt = -100L, popAt = -100L, goldEnd, regenEnd, seen;
   private float silent, saved = 10.0F;

   private Life() {
   }

   private static Life get(LivingEntity e) {
      return ALL.computeIfAbsent(e.getUUID(), k -> new Life());
   }

   /** Herzen und gelbe Herzen zusammen, so gut man es wissen kann. */
   public static float of(LivingEntity e) {
      return counted(e) ? get(e).hearts + get(e).gold : e.getHealth() + e.getAbsorptionAmount();
   }

   /** Nur die roten Herzen. */
   public static float red(LivingEntity e) {
      return counted(e) ? get(e).hearts : e.getHealth();
   }

   /** Stimmt das Leben vom Server nicht, ist es ausgerechnet. */
   public static boolean counted(LivingEntity e) {
      return e instanceof Player && e != mc.player && lies >= ENOUGH && lies > truths * 0.5F;
   }

   static void hurt(LivingEntity e, float amount) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         l.silent += amount;
         float first = Math.min(l.gold, amount);
         l.gold -= first;
         // Solange er steht, hat er noch etwas
         l.hearts = Math.max(0.5F, l.hearts - (amount - first));
      }
   }

   static void pop(LivingEntity e) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         long now = Inv.now();
         l.popAt = now;
         l.hearts = 1.0F;
         l.gold = 8.0F;
         l.goldEnd = now + 100L;
         l.regenEnd = now + 900L;
      }
   }

   static void ate(LivingEntity e, float worth) {
      if (e instanceof Player && e != mc.player) {
         Life l = get(e);
         long now = Inv.now();
         l.saved = 10.0F;
         if (worth > 0.0F) {
            boolean big = worth > 10.0F;
            l.gold = Math.max(l.gold, big ? 16.0F : 4.0F);
            l.goldEnd = now + 2400L;
            l.regenEnd = Math.max(l.regenEnd, now + (big ? 400L : 100L));
         }
      }
   }

   public static void tick() {
      if (mc.level == null || mc.player == null) {
         ALL.clear();
         return;
      }

      if (server != mc.getConnection()) {
         server = mc.getConnection();
         ALL.clear();
         lies = truths = 0.0F;
      }

      long now = Inv.now();

      for (Player p : mc.level.players()) {
         if (p != mc.player) {
            Life l = get(p);
            if (now - l.seen > 3L) {
               l.told = -1.0F;
            }

            l.tick(p, now);
            l.seen = now;
         }
      }

      ALL.values().removeIf(l -> now - l.seen > 1200L || now < l.seen);
   }

   private void tick(Player p, long now) {
      float h = p.getHealth();
      if (!p.isAlive() || h <= 0.0F) {
         this.told = -1.0F;
         this.hearts = p.getMaxHealth();
         this.gold = this.silent = 0.0F;
         return;
      }

      if (p.hurtTime > this.hurtTime) {
         this.hurtAt = now;
      }

      this.hurtTime = p.hurtTime;
      if (this.told >= 0.0F && now - this.popAt > 3L) {
         float d = h - this.told;
         if (d < -0.01F) {
            // Schaden in der Schutzzeit kommt ohne neues Zucken, darum etwas Spielraum
            if (now - this.hurtAt > 12L) {
               lies++;
            } else {
               truths++;
            }

            this.silent = 0.0F;
         } else if (d > 2.5F) {
            // Von selbst heilt man nur in kleinen Schritten
            lies++;
         } else if (this.silent > 2.5F && p.getAbsorptionAmount() <= 0.0F && now - this.hurtAt > 6L) {
            // Ein sicherer Treffer, und das Leben hat sich nicht gerührt
            lies++;
            this.silent = 0.0F;
         }
      }

      if (h > p.getMaxHealth() + 0.01F) {
         lies += 0.05F;
      }

      this.told = h;
      if (!counted(p)) {
         this.hearts = h;
         this.gold = p.getAbsorptionAmount();
         return;
      }

      // Ausrechnen: Heilung durch Effekt und durch Sattsein
      if (now >= this.goldEnd) {
         this.gold = 0.0F;
      }

      if (now < this.regenEnd && now % 25L == 0L) {
         this.hearts++;
      }

      if (this.hearts < p.getMaxHealth() && now % (this.saved > 0.0F ? 10L : 80L) == 0L) {
         this.hearts++;
         this.saved--;
      }

      this.hearts = Math.min(this.hearts, p.getMaxHealth());
   }
}
