package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Speer: größere Reichweite als andere Waffen, sticht entlang vom Blick statt auf ein angeklicktes Ziel. */
public final class Spear {
   private static final Minecraft mc = Minecraft.getInstance();

   private Spear() {
   }

   public static boolean held() {
      return mc.player != null && is(mc.player.getMainHandItem());
   }

   public static boolean is(ItemStack s) {
      return s.has(DataComponents.PIERCING_WEAPON) && s.has(DataComponents.ATTACK_RANGE);
   }

   public static double max(ItemStack s) {
      AttackRange r = s.get(DataComponents.ATTACK_RANGE);
      return r == null ? 3.0 : r.effectiveMaxRange(mc.player);
   }

   /** Eingestellte Reichweite, mit dem Speer in der Hand mindestens seine eigene. */
   public static double range(double set) {
      return held() ? Math.max(set, max(mc.player.getMainHandItem())) : set;
   }

   /** Trifft der Speer mit dem jetzigen Blick? */
   public static boolean reaches(Entity e, ItemStack s) {
      return reaches(mc.player.getEyePosition(), Rot.head(), step(), e.getBoundingBox(), s);
   }

   /** Dasselbe, aber großzügig: Mein Bildschirm zeigt ihn etwas später, als ihn der Server hat. */
   public static boolean passes(Entity e, ItemStack s) {
      return reaches(mc.player.getEyePosition(), Rot.head(), step(), e.getBoundingBox().inflate(0.5, 0.2, 0.5), s);
   }

   /** Mein Weg im letzten Tick. */
   public static Vec3 step() {
      return new Vec3(mc.player.getX() - mc.player.xo, mc.player.getY() - mc.player.yo, mc.player.getZ() - mc.player.zo);
   }

   /** Rechnet wie der Server: ab 2 Blöcken, dazu der Weg, den ich in einem Tick mache. Blöcke dazwischen halten den Speer auf. */
   public static boolean reaches(Vec3 eye, Vec3 look, Vec3 step, AABB his, ItemStack s) {
      AttackRange r = s.get(DataComponents.ATTACK_RANGE);
      if (r == null) {
         return false;
      }

      Vec3 from = eye.add(look.scale(r.effectiveMinRange(mc.player)));
      Vec3 to = eye.add(look.scale(r.effectiveMaxRange(mc.player) + Math.max(0.0, look.dot(step))));
      AABB b = his.inflate(r.hitboxMargin());
      Vec3 at = b.contains(from) ? from : b.clip(from, to).orElse(null);
      return at != null && mc.level.clip(new ClipContext(eye, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.BLOCK;
   }

   /** Ein Stich, wie ein Klick mit dem Speer. Normale Schläge ignoriert der Server beim Speer. */
   static boolean stab(Entity e) {
      ItemStack s = mc.player.getMainHandItem();
      PiercingWeapon p = s.get(DataComponents.PIERCING_WEAPON);
      if (p == null || mc.player.cannotAttackWithItem(s, 0) || !reaches(e, s)) {
         return false;
      }

//#if >=26.3
      mc.gameMode.piercingAttack(s.getAttackAnimation(), p);
//#else
      mc.gameMode.piercingAttack(p);
//#endif
      return true;
   }

   /** Merkt sich, wen der Stich gerade trifft. Der Server meldet das erst einen Ping später. */
   public static void stabbed() {
      if (mc.player == null || mc.level == null) {
         return;
      }

      ItemStack s = mc.player.getMainHandItem();

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof net.minecraft.world.entity.LivingEntity l && l != mc.player && l.isAlive() && l.distanceToSqr(mc.player) < 100.0 && reaches(l, s)) {
            Dmg.dealt(l, Dmg.meleeRaw(mc.player, l));
         }
      }
   }

   /** Ab wie vielen Ticks Anlegen der Anlauf Schaden macht. */
   public static int delay(ItemStack s) {
      KineticWeapon k = s.get(DataComponents.KINETIC_WEAPON);
      return k == null ? 1000 : k.delayTicks();
   }

   /** Schaden vor der Rüstung beim Anlauf mit diesem Tempo (Blöcke pro Tick). 0: zu langsam. */
   public static double charge(ItemStack s, double speed) {
      KineticWeapon k = s.get(DataComponents.KINETIC_WEAPON);
      double v = speed * 20.0;
      if (k == null || k.damageConditions().isEmpty() || !k.damageConditions().get().test(0, v, v, 1.0)) {
         return 0.0;
      }

      int sharp = Inv.enchant(s, Enchantments.SHARPNESS);
      return 1.0 + Math.floor(v * k.damageMultiplier()) + (sharp > 0 ? 0.5 * sharp + 0.5 : 0.0);
   }

   /** Schaden vom Streitkolben vor der Rüstung, direkt nach dem Wechsel (kaum geladen, der Fall zählt trotzdem voll). */
   public static double mace(ItemStack s, double fall) {
      return fall <= 1.5 ? 1.2 : 1.2 + (fall <= 3.0 ? 4.0 * fall : (fall <= 8.0 ? 12.0 + 2.0 * (fall - 3.0) : 22.0 + fall - 8.0)) + 0.5 * Inv.enchant(s, Enchantments.DENSITY) * fall;
   }
}
