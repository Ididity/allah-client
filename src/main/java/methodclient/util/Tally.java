package methodclient.util;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Zählt bei jedem Spieler mit: ausgerechneter Schaden, Heilung durch Goldäpfel, Gegessenes und Totems. */
public final class Tally {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Map<UUID, Tally> ALL = new HashMap<>();
   private static final Tally NONE = new Tally();
   /** So viele Ticks ohne Schaden, dann fängt die Zählung neu an. 0: nie. */
   public static int fresh = 600;
   public float damage;
   public float heal;
   public int food;
   public int pops;
   /** Alle Totems seit er zuletzt gestorben ist, und wie viele es beim Sterben waren. */
   public int total, fell;
   private int chewed;
   private ItemStack meal = ItemStack.EMPTY;
   private int left;
   private int wait;
   private long hurt;
   private long seen;

   private Tally() {
   }

   public static Tally of(LivingEntity e) {
      return ALL.getOrDefault(e.getUUID(), NONE);
   }

   public boolean empty() {
      return this.damage < 0.05F && this.heal < 0.05F && this.food == 0 && this.pops == 0;
   }

   public static void clear() {
      ALL.clear();
   }

   public static void pop(LivingEntity e) {
      if (e instanceof Player) {
         Tally t = ALL.computeIfAbsent(e.getUUID(), k -> new Tally());
         t.pops++;
         t.total++;
         Life.pop(e);
         Totems.pop((Player)e);
         t.hurt = Inv.now();
      }
   }

   /** Ausgerechneter Schaden, siehe Hits. */
   static void hurt(LivingEntity e, float amount, boolean sure, long at) {
      if (e instanceof Player) {
         Tally t = ALL.computeIfAbsent(e.getUUID(), k -> new Tally());
         t.damage += amount;
         Life.hurt(e, amount, sure, at);
         t.hurt = Inv.now();
      }
   }

   /** So viel bringt ein Goldapfel: gelbe Herzen und Regeneration zusammen. */
   private static float worth(ItemStack s) {
      return s.is(Items.GOLDEN_APPLE) ? 8.0F : s.is(Items.ENCHANTED_GOLDEN_APPLE) ? 32.0F : 0.0F;
   }

   /** So viel Leben macht dieser Trank sofort. */
   private static float cures(ItemStack s) {
      float n = 0.0F;
      if (s.is(Items.POTION) && s.has(DataComponents.POTION_CONTENTS)) {
         for (MobEffectInstance m : s.get(DataComponents.POTION_CONTENTS).getAllEffects()) {
            n += m.getEffect().is(MobEffects.INSTANT_HEALTH) ? 4 << m.getAmplifier() : 0;
         }
      }

      return n;
   }

   public static void tick() {
      if (mc.level == null || mc.player == null) {
         ALL.clear();
         return;
      }

      long now = Inv.now();

      for (Player p : mc.level.players()) {
         Tally t = ALL.computeIfAbsent(p.getUUID(), k -> new Tally());
         t.seen = now;
         if (!p.isAlive() || p.getHealth() <= 0.0F) {
            t.reset();
            if (t.total > 0) {
               t.fell = t.total;
               t.total = 0;
            }

            continue;
         }

         t.fell = 0;

         ItemStack s = p.isUsingItem() ? p.getUseItem() : ItemStack.EMPTY;
         if (s.has(DataComponents.FOOD) && s.has(DataComponents.CONSUMABLE) || cures(s) > 0.0F) {
            if (t.chewed++ == 0) {
               t.meal = s.copy();
               t.left = count(p, s);
            }

            t.wait = 6;
         } else if (t.chewed > 0) {
            // Gegessen erst, wenn wirklich eins weniger da ist. Abgebrochen zählt nicht
            if (count(p, t.meal) < t.left && t.chewed >= t.meal.getUseDuration(p) - 6) {
               float cure = cures(t.meal);
               if (cure > 0.0F) {
                  Life.healed(p, cure);
                  t.chewed = 0;
                  continue;
               }

               t.food++;
               float w = worth(t.meal);
               Life.ate(p, w);
               if (w > 0.0F) {
                  t.heal += w;
                  methodclient.modules.Render.DamageNumbers.healed(p, w);
               }

               if (t.hurt < now) {
                  t.hurt = now;
               }

               t.chewed = 0;
            } else if (--t.wait <= 0) {
               t.chewed = 0;
            }
         }

         if (fresh > 0 && !t.empty() && now - t.hurt > fresh) {
            t.reset();
         }
      }

      ALL.values().removeIf(t -> now - t.seen > 1200L || now < t.seen);
   }

   private static int count(Player p, ItemStack of) {
      int n = 0;

      for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
         n += s.is(of.getItem()) ? s.getCount() : 0;
      }

      return n;
   }

   private void reset() {
      this.damage = this.heal = 0.0F;
      this.food = this.pops = this.chewed = 0;
      this.hurt = this.seen;
   }
}
