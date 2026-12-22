package allahclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** Rechnet Schaden allein aus Ursache, Waffe, Rüstung, Verzauberungen und Effekten. Die Herzen vom Gegner spielen keine Rolle. */
public final class Hurt {
   private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

   private Hurt() {
   }

   /** Mein Schlag vor der Rüstung, auch mit der Mace. */
   public static float mine(LivingEntity e) {
      Player me = Minecraft.getInstance().player;
      float raw = Dmg.meleeRaw(me, e);
      ItemStack s = me.getMainHandItem();
      double f = me.fallDistance;
      if (s.is(Items.MACE) && f > 1.5) {
         raw += (float)((f <= 3.0 ? 4.0 * f : (f <= 8.0 ? 12.0 + 2.0 * (f - 3.0) : 22.0 + f - 8.0)) + 0.5 * Inv.enchant(s, Enchantments.DENSITY) * f);
      }

      return raw;
   }

   /** Schlag von jemand anderem, voll aufgeladen. */
   private static float other(LivingEntity a) {
      ItemStack s = a.getMainHandItem();
      double d = a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? a.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) : 1.0;
      d = (a instanceof Player ? 1.0 : d) + Inv.attribute(s, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
      MobEffectInstance e = a.getEffect(MobEffects.STRENGTH);
      if (e != null) {
         d += 3 * (e.getAmplifier() + 1);
      }

      if (a instanceof Player && !a.onGround() && !a.isSprinting() && a.getY() < a.yo) {
         d *= 1.5;
      }

      int n = Inv.enchant(s, Enchantments.SHARPNESS);
      return (float)(d + (n > 0 ? 0.5 * n + 0.5 : 0.0));
   }

   /** Schaden vor der Rüstung. Kleiner 0: Ursache unbekannt. */
   public static float raw(LivingEntity e, DamageSource s, double fall) {
      Entity by = s.getDirectEntity();
      if (s.is(DamageTypeTags.IS_FALL)) {
         double safe = e.getAttributes().hasAttribute(Attributes.SAFE_FALL_DISTANCE) ? e.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) : 3.0;
         return (float)Math.floor(Math.max(0.0, fall - safe));
      }

      if (by instanceof Projectile p) {
         return (float)Math.ceil(p.getDeltaMovement().length() * 2.0);
      }

      if (by instanceof LivingEntity a) {
         return other(a);
      }

      return switch (s.getMsgId()) {
         case "arrow" -> 6.0F;
         case "trident" -> 8.0F;
         case "lava" -> 4.0F;
         case "drown" -> 2.0F;
         case "outOfWorld", "genericKill" -> 4.0F;
         case "lightningBolt" -> 5.0F;
         case "inFire", "onFire", "hotFloor", "cactus", "sweetBerryBush", "starve", "wither", "magic", "inWall", "cramming", "freeze", "dryout" -> 1.0F;
         case "thorns" -> 3.0F;
         default -> -1.0F;
      };
   }

   /** Was davon nach Rüstung, Verzauberungen und Resistenz ankommt. */
   public static float real(LivingEntity e, float raw, DamageSource s, boolean mine) {
      if (raw <= 0.0F) {
         return 0.0F;
      }

      if (!s.is(DamageTypeTags.BYPASSES_ARMOR)) {
         float armor = Dmg.armor(e);
         int breach = mine ? Inv.enchant(Minecraft.getInstance().player.getMainHandItem(), Enchantments.BREACH) : 0;
         float low = CombatRules.getDamageAfterAbsorb(e, raw, s, armor, Dmg.toughness(e));
         raw = breach > 0 ? raw * (1.0F - Math.max(0.0F, 1.0F - low / raw - 0.15F * breach)) : low;
      }

      if (s.is(DamageTypeTags.BYPASSES_EFFECTS)) {
         return raw;
      }

      MobEffectInstance r = e.getEffect(MobEffects.RESISTANCE);
      if (r != null && !s.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
         raw *= Math.max(0.0F, 1.0F - 0.2F * (r.getAmplifier() + 1));
      }

      if (s.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
         return raw;
      }

      int p = 0;

      for (EquipmentSlot x : ARMOR) {
         ItemStack i = e.getItemBySlot(x);
         p += Inv.enchant(i, Enchantments.PROTECTION);
         if (s.is(DamageTypeTags.IS_EXPLOSION)) {
            p += 2 * Inv.enchant(i, Enchantments.BLAST_PROTECTION);
         }

         if (s.is(DamageTypeTags.IS_FIRE)) {
            p += 2 * Inv.enchant(i, Enchantments.FIRE_PROTECTION);
         }

         if (s.is(DamageTypeTags.IS_PROJECTILE)) {
            p += 2 * Inv.enchant(i, Enchantments.PROJECTILE_PROTECTION);
         }

         if (s.is(DamageTypeTags.IS_FALL)) {
            p += 3 * Inv.enchant(i, Enchantments.FEATHER_FALLING);
         }
      }

      return CombatRules.getDamageAfterMagicAbsorb(raw, Math.min(20, p));
   }
}
