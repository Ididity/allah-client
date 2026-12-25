package allahclient.util;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Dmg {
   private static final Minecraft mc = Minecraft.getInstance();
   public static final float CRYSTAL = 6.0F;
   public static final float ANCHOR = 5.0F;
   private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final Map<Integer, Dmg.Frame> frames = new HashMap<>();
   private static final int WINDOW = 11;
   private static final Map<Integer, Blast> blasts = new HashMap<>();

   private Dmg() {
   }

   public static float explosion(LivingEntity var0, Vec3 var1, float var2) {
      return reduce(var0, explosionRaw(var0, var1, var2));
   }

   public static float explosionRaw(LivingEntity var0, Vec3 var1, float var2) {
      double far = Math.sqrt(var0.distanceToSqr(var1));
      return far > var2 * 2.0F ? 0.0F : raw(var0, far, ServerExplosion.getSeenPercent(var1, var0), var2);
   }

   /** Schaden einer Explosion vor der Rüstung. far: Abstand zu den Füßen, seen: Anteil, der bei ihm ankommt. */
   public static float raw(LivingEntity e, double far, float seen, float power) {
      if (far > power * 2.0F || e instanceof Player p && p.isCreative()) {
         return 0.0F;
      }

      double i = (1.0 - far / (power * 2.0F)) * seen;
      float d = (float)((i * i + i) / 2.0 * 7.0 * power * 2.0 + 1.0);
      if (e instanceof Player) {
         switch (mc.level.getDifficulty()) {
            case PEACEFUL:
               return 0.0F;
            case EASY:
               return Math.min(d / 2.0F + 1.0F, d);
            case HARD:
               return d * 1.5F;
         }
      }

      return d;
   }

   public static float explosionRawAt(LivingEntity var0, Vec3 var1, Vec3 var2, float var3, BlockPos var4) {
      double far = var1.distanceTo(var2);
      return far > var3 * 2.0F ? 0.0F : raw(var0, far, exposure(var2, var0.getBoundingBox().move(var1.subtract(var0.position())), var4), var3);
   }

   public static float explosionAt(LivingEntity var0, Vec3 var1, Vec3 var2, float var3, BlockPos var4) {
      return reduce(var0, explosionRawAt(var0, var1, var2, var3, var4));
   }

   public static float exposure(Vec3 var0, AABB var1, BlockPos var2) {
      double var3 = 1.0 / ((var1.maxX - var1.minX) * 2.0 + 1.0);
      double var5 = 1.0 / ((var1.maxY - var1.minY) * 2.0 + 1.0);
      double var7 = 1.0 / ((var1.maxZ - var1.minZ) * 2.0 + 1.0);
      double var9 = (1.0 - Math.floor(1.0 / var3) * var3) / 2.0;
      double var11 = (1.0 - Math.floor(1.0 / var7) * var7) / 2.0;
      int var13 = 0;
      int var14 = 0;

      for (double var15 = 0.0; var15 <= 1.0; var15 += var3) {
         for (double var17 = 0.0; var17 <= 1.0; var17 += var5) {
            for (double var19 = 0.0; var19 <= 1.0; var19 += var7) {
               Vec3 var21 = new Vec3(
                  Mth.lerp(var15, var1.minX, var1.maxX) + var9, Mth.lerp(var17, var1.minY, var1.maxY), Mth.lerp(var19, var1.minZ, var1.maxZ) + var11
               );
               Boolean var22 = BlockGetter.traverseBlocks(var21, var0, var2, (var2x, var3x) -> {
                  VoxelShape var4 = var3x.equals(var2x) ? Shapes.block() : mc.level.getBlockState(var3x).getCollisionShape(mc.level, var3x);
                  return var4.clip(var21, var0, var3x) != null ? Boolean.TRUE : null;
               }, var0x -> Boolean.FALSE);
               if (!var22) {
                  var13++;
               }

               var14++;
            }
         }
      }

      return var14 == 0 ? 0.0F : (float)var13 / var14;
   }

   /** Die Farben der Effekt-Teilchen an ihm, je Lebewesen für einen Tick gemerkt. */
   private static final java.util.Map<Integer, int[]> GLOW = new java.util.HashMap<>();
   private static long glowAt;

   private static int[] glow(LivingEntity e) {
      if (glowAt != Inv.now()) {
         glowAt = Inv.now();
         GLOW.clear();
      }

      return GLOW.computeIfAbsent(e.getId(), k -> {
         java.util.List<net.minecraft.network.syncher.SynchedEntityData.DataValue<?>> all = e.getEntityData().getNonDefaultValues();
         if (all != null) {
            for (net.minecraft.network.syncher.SynchedEntityData.DataValue<?> v : all) {
               if (v.value() instanceof java.util.List<?> l && !l.isEmpty() && l.get(0) instanceof net.minecraft.core.particles.ParticleOptions) {
                  int[] c = new int[l.size()];

                  for (int i = 0; i < c.length; i++) {
                     c[i] = l.get(i) instanceof net.minecraft.core.particles.ColorParticleOption p
                        ? Math.round(p.getRed() * 255.0F) << 16 | Math.round(p.getGreen() * 255.0F) << 8 | Math.round(p.getBlue() * 255.0F) : -1;
                  }

                  return c;
               }
            }
         }

         return new int[0];
      });
   }

   /** Wie stark dieser Effekt bei ihm ist, 0: gar nicht. Bei anderen Spielern verrät ihn nur die Farbe der Teilchen, die Stärke ist dann geschätzt. */
   public static int level(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what) {
      MobEffectInstance i = e.getEffect(what);
      if (i != null || e == mc.player) {
         return i == null ? 0 : i.getAmplifier() + 1;
      }

      for (int c : glow(e)) {
         if (c == (what.value().getColor() & 0xFFFFFF)) {
            return 1;
         }
      }

      return 0;
   }

   /** Was Resistenz vom Schaden übrig lässt. Kommt sie mit Langsamkeit zusammen, ist es der Trank der Schildkrötenmeister, und der ist viel stärker. */
   public static float resist(LivingEntity e) {
      int n = level(e, MobEffects.RESISTANCE);
      if (n == 1 && e != mc.player && e.getEffect(MobEffects.RESISTANCE) == null && level(e, MobEffects.SLOWNESS) > 0) {
         n = e.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.02 ? 4 : 3;
      }

      return Math.max(0.0F, 1.0F - 0.2F * n);
   }

   public static float reduce(LivingEntity var0, float var1) {
      if (var1 <= 0.0F) {
         return 0.0F;
      }

      DamageSource var2 = mc.level.damageSources().explosion(null);
      var1 = CombatRules.getDamageAfterAbsorb(var0, var1, var2, armor(var0), toughness(var0));
      var1 *= resist(var0);

      int var4 = 0;

      for (EquipmentSlot var8 : ARMOR) {
         ItemStack var9 = var0.getItemBySlot(var8);
         var4 += Inv.enchant(var9, Enchantments.PROTECTION) + 2 * Inv.enchant(var9, Enchantments.BLAST_PROTECTION);
      }

      return CombatRules.getDamageAfterMagicAbsorb(var1, var4);
   }

   public static float armor(LivingEntity var0) {
      double var1 = 0.0;

      for (EquipmentSlot var6 : ARMOR) {
         var1 += Inv.attribute(var0.getItemBySlot(var6), var6, Attributes.ARMOR);
      }

      return (float)Math.max(var0.getArmorValue(), var1);
   }

   public static float toughness(LivingEntity var0) {
      double var1 = 0.0;

      for (EquipmentSlot var6 : ARMOR) {
         var1 += Inv.attribute(var0.getItemBySlot(var6), var6, Attributes.ARMOR_TOUGHNESS);
      }

      return (float)Math.max(var0.getAttributeValue(Attributes.ARMOR_TOUGHNESS), var1);
   }

   public static boolean strongArmor(LivingEntity var0) {
      int var1 = 0;

      for (EquipmentSlot var5 : ARMOR) {
         var1 += Inv.enchant(var0.getItemBySlot(var5), Enchantments.PROTECTION);
      }

      return toughness(var0) >= 8.0F && var1 >= 8 || toughness(var0) >= 12.0F;
   }

   public static float melee(Player var0, LivingEntity var1) {
      if (var1 instanceof Player var2 && var2.isCreative()) {
         return 0.0F;
      } else {
         float var3 = meleeRaw(var0, var1);
         if (var3 <= 0.0F) {
            return 0.0F;
         }

         DamageSource var4 = mc.level.damageSources().playerAttack(var0);
         var3 = CombatRules.getDamageAfterAbsorb(var1, var3, var4, armor(var1), toughness(var1));
         var3 *= resist(var1);

         int var6 = 0;

         for (EquipmentSlot var10 : ARMOR) {
            var6 += Inv.enchant(var1.getItemBySlot(var10), Enchantments.PROTECTION);
         }

         return CombatRules.getDamageAfterMagicAbsorb(var3, var6);
      }
   }

   public static float meleeWith(Player var0, LivingEntity var1, ItemStack var2) {
      return weapon(var0, var1, var2, 0.0, false);
   }

   public static float weapon(Player var0, LivingEntity var1, ItemStack var2, double var3, boolean var5) {
      if (var1 instanceof Player var6 && var6.isCreative()) {
         return 0.0F;
      } else {
         double var7 = 1.0 + Inv.attribute(var2, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
         MobEffectInstance var9 = var0.getEffect(MobEffects.STRENGTH);
         if (var9 != null) {
            var7 += 3 * (var9.getAmplifier() + 1);
         }

         MobEffectInstance var10 = var0.getEffect(MobEffects.WEAKNESS);
         if (var10 != null) {
            var7 -= 4 * (var10.getAmplifier() + 1);
         }

         var7 = Math.max(0.0, var7);
         double var11 = 0.0;
         int var13 = Inv.enchant(var2, Enchantments.SHARPNESS);
         if (var13 > 0) {
            var11 += 0.5 * var13 + 0.5;
         }

         double var14 = 0.0;
         if (var2.is(Items.MACE) && var3 > 1.5) {
            var14 = (var3 <= 3.0 ? 4.0 * var3 : (var3 <= 8.0 ? 12.0 + 2.0 * (var3 - 3.0) : 22.0 + var3 - 8.0))
               + 0.5 * Inv.enchant(var2, Enchantments.DENSITY) * var3;
         }

         // Der Crit zählt auch auf den Bonus vom Fallen, aber nicht auf Schärfe
         return soak((float)((var7 + var14) * (var5 ? 1.5 : 1.0) + var11), var1, var2);
      }
   }

   /** Speer so, wie er jetzt gerade träfe: angelegt nur der Anlauf, sonst das Stärkere aus Stich und Anlauf mit dem jetzigen Tempo. */
   public static float spear(Player p, LivingEntity e, ItemStack stack) {
      boolean using = p.isUsingItem() && p.getUseItem().is(net.minecraft.tags.ItemTags.SPEARS);
      float run = charge(p, e, stack);
      return using ? run : Math.max(run, meleeWith(p, e, stack));
   }

   /** Schaden vom angelegten Speer im Anlauf: Tempo relativ zum Gegner in Blöcken pro Sekunde. 0 = zu langsam oder zu kurz/lang gehalten. */
   public static float charge(Player p, LivingEntity e, ItemStack stack) {
      net.minecraft.world.item.component.KineticWeapon k = stack.get(net.minecraft.core.component.DataComponents.KINETIC_WEAPON);
      if (k == null || k.damageConditions().isEmpty() || e instanceof Player o && o.isCreative()) {
         return 0.0F;
      }

      Vec3 look = p.getLookAngle();
      double mine = look.dot(new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo).scale(20.0));
      double his = look.dot(new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo).scale(20.0));
      double rel = Math.max(0.0, mine - his);
      int used = p.isUsingItem() ? p.getTicksUsingItem() - k.delayTicks() : 0;
      if (used < 0 || !k.damageConditions().get().test(used, mine, rel, 1.0)) {
         return 0.0F;
      }

      int sharp = Inv.enchant(stack, Enchantments.SHARPNESS);
      return soak(1.0F + (float)Math.floor(rel * k.damageMultiplier()) + (sharp > 0 ? 0.5F * sharp + 0.5F : 0.0F), e, stack);
   }

   /** Was nach Rüstung, Härte, Breach, Resistenz und Schutz übrig bleibt. */
   private static float soak(float var16, LivingEntity var1, ItemStack var2) {
      {
         if (var16 <= 0.0F) {
            return 0.0F;
         }

         float var17 = armor(var1);
         float var18 = toughness(var1);
         float var19 = Compat.clamp(var17 - var16 / (2.0F + var18 / 4.0F), var17 * 0.2F, 20.0F) / 25.0F;
         var19 = Compat.clamp(var19 - 0.15F * Inv.enchant(var2, Enchantments.BREACH), 0.0F, 1.0F);
         var16 *= 1.0F - var19;
         var16 *= resist(var1);

         int var21 = 0;

         for (EquipmentSlot var25 : ARMOR) {
            var21 += Inv.enchant(var1.getItemBySlot(var25), Enchantments.PROTECTION);
         }

         return CombatRules.getDamageAfterMagicAbsorb(var16, var21);
      }
   }

   public static float crystalAtFeet(LivingEntity var0) {
      Vec3 var1 = var0.position().add(0.0, 0.0, 0.0);
      BlockPos var2 = BlockPos.containing(var0.getX(), var0.getY() - 0.5, var0.getZ());
      Vec3 var3 = new Vec3(var2.getX() + 0.5, var2.getY() + 1.0, var2.getZ() + 0.5);
      return explosion(var0, var3.distanceTo(var1) < 3.0 ? var3 : var1, 6.0F);
   }

   public static float meleeRaw(Player var0, LivingEntity var1) {
      float var2 = weapon(var0);
      float var3 = var0.getAttackStrengthScale(0.5F);
      var2 *= 0.2F + var3 * var3 * 0.8F;
      if (var3 > 0.9F
         && var0.fallDistance > 0.0
         && !var0.onGround()
         && !var0.onClimbable()
         && !var0.isInWater()
         && !var0.isPassenger()
         && !var0.isSprinting()
         && !var0.hasEffect(MobEffects.BLINDNESS)) {
         var2 *= 1.5F;
      }

      int var4 = Inv.enchant(var0.getMainHandItem(), Enchantments.SHARPNESS);
      if (var4 > 0) {
         var2 += (0.5F * var4 + 0.5F) * var3;
      }

      return var2;
   }

   public static float weapon(Player var0) {
      double var1 = 1.0 + Inv.attribute(var0.getMainHandItem(), EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
      MobEffectInstance var3 = var0.getEffect(MobEffects.STRENGTH);
      if (var3 != null) {
         var1 += 3 * (var3.getAmplifier() + 1);
      }

      MobEffectInstance var4 = var0.getEffect(MobEffects.WEAKNESS);
      if (var4 != null) {
         var1 -= 4 * (var4.getAmplifier() + 1);
      }

      return (float)Math.max(0.0, var1);
   }

   public static void dealt(LivingEntity var0, float var1) {
      if (mc.level != null && !(var1 <= 0.0F)) {
         long var2 = Inv.now();
         Dmg.Frame var4 = frame(var0);
         long far = var4 == null ? 99L : passed(var4);
         if (far >= Pace.gap() - Pace.brave() && (var4 == null || var4.seen || var2 - var4.start >= 20L)) {
            // Ist er noch vom vorigen, bekannten Treffer rot, stört das nicht
            if (var0.hurtTime > 0 && !(var4 != null && var4.seen && var0.hurtTime <= 14L + Spots.lag() - var2 + var4.start)) {
               frames.put(var0.getId(), new Dmg.Frame(1000000.0F, var2 - (10 - var0.hurtTime), true));
            } else {
               frames.put(var0.getId(), new Dmg.Frame(var1, var2, false));
            }
         } else {
            Dmg.Frame f = new Dmg.Frame(Math.max(var4.raw, var1), var4.start, var4.nano, var4.seen);
            // Vielleicht ist der Schutz auf dem Server schon vorbei. Wird er danach rot, hat dieser Treffer voll gezählt
            f.next = far >= 7L ? new Dmg.Frame(var1, var2, true) : var4.next;
            frames.put(var0.getId(), f);
         }

         if (frames.size() > 64) {
            frames.values().removeIf(var2x -> var2 - var2x.start > 40L);
         }
      }
   }

   /** Was ihn gerade schützt. Wurde er nach einem Treffer, den ich für zu früh hielt, noch einmal rot, gilt ab da der. */
   private static Dmg.Frame frame(LivingEntity e) {
      Dmg.Frame f = frames.get(e.getId());
      if (f != null && f.next != null && red(e, f.next.start)) {
         f = f.next;
         frames.put(e.getId(), f);
      }

      return f;
   }

   /** Ist er wegen eines Treffers aus diesem Tick rot, oder noch von einem davor? */
   private static boolean red(LivingEntity e, long hit) {
      return e.hurtTime > 0 && Inv.now() - 10L + e.hurtTime >= hit + Math.max(0, Spots.lag() - 3);
   }

   /** So viele Ticks ist der Treffer her. Hängt mein Spiel, holt es Ticks auf einmal nach: Für den Server ist dann noch nicht so viel Zeit vergangen. */
   private static long passed(Dmg.Frame f) {
      return Math.min(Inv.now() - f.start, Math.round((Rot.clock.getAsLong() - f.nano) / 5.0E7));
   }

   /** Hat der Server meinen letzten Treffer schon gezeigt (er wurde rot)? */
   public static boolean landed(LivingEntity e) {
      Dmg.Frame f = frame(e);
      return e.hurtTime > 0 || f != null && f.seen;
   }

   /** Zählt ein Treffer, der jetzt rausgeht, voll? Der letzte Tick Schutz ist nur Vorsicht, solange der Server gleichmäßig läuft. */
   public static boolean open(LivingEntity e) {
      return protectedFor(e) <= Pace.brave();
   }

   public static int protectedFor(LivingEntity var0) {
      Dmg.Frame var1 = frame(var0);
      if (var1 != null && mc.level != null) {
         long var2 = Inv.now() - var1.start;
         if (!var1.seen && red(var0, var1.start)) {
            var1.seen = true;
         }

         if (!var1.seen && var2 > Spots.lag() + 2 + (int)Math.ceil(Pace.slow())) {
            // Er wurde nicht rot: Der Server hat den Treffer nicht gezählt, also schützt er ihn auch nicht
            frames.remove(var0.getId());
            return var0.hurtTime;
         }

         int var4 = (int)Math.max(0L, Pace.gap() - passed(var1));

         // Das Rotwerden gehört zu genau diesem Treffer: dann ist die eigene Rechnung genauer
         return var1.seen && var0.hurtTime <= 14L + Spots.lag() - var2 ? var4 : Math.max(var4, var0.hurtTime);
      } else {
         return var0.hurtTime;
      }
   }

   /** Letzte Explosion an ihm vor der Rüstung, 0 wenn keine frisch ist. */
   public static float lastBlast(LivingEntity e) {
      Blast b = blasts.get(e.getId());
      return b != null && Inv.now() - b.tick <= 4L ? b.raw : 0.0F;
   }

   public static long blastTick(LivingEntity e) {
      Blast b = blasts.get(e.getId());
      return b == null ? -1L : b.tick;
   }

   /** Ein Crystal, den ich gerade gesprengt habe. Vor exploded rufen, solange der alte Treffer-Schutz noch bekannt ist. */
   public static void mine(Vec3 at) {
      if (mc.level == null) {
         return;
      }

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof LivingEntity l && l != mc.player && l.isAlive() && l.distanceToSqr(at) < 144.0 && Targets.enemy(l)) {
            Flight f = Spots.ahead(l, 0);
            float d = reduce(l, counts(l, raw(l, f.far(at.x, at.y, at.z), f.seen(at.x, at.y, at.z), 6.0F)));
            if (d >= 1.0F) {
               allahclient.modules.Explosive.TapText.hit(l);
            }
         }
      }
   }

   /** Meine Explosionen, die der Server noch nicht gemeldet hat. */
   private static final java.util.List<Boom> mine = new java.util.ArrayList<>();
   /** Für den Test: so viele Explosionen waren nicht von mir. */
   public static int others;

   private record Boom(Vec3 at, long tick) {
   }

   /**
    * Der Server meldet eine Explosion: jetzt ausrechnen, wie viel jeder davon abbekommt. Auch bei denen, die andere
    * ausgelöst haben, die schützen genauso vor dem nächsten Treffer.
    */
   public static void heard(Vec3 at, float power) {
      if (mc.level == null) {
         return;
      }

      long n = Inv.now();
      boolean own = false;

      for (Iterator<Boom> it = mine.iterator(); it.hasNext();) {
         Boom b = it.next();
         if (n - b.tick > 40L) {
            it.remove();
         } else if (!own && b.at.distanceToSqr(at) < 0.25) {
            own = true;
            it.remove();
         }
      }

      others += own ? 0 : 1;
      blasts.values().removeIf(b -> n - b.tick > 10L);

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof LivingEntity l && l.isAlive() && l.distanceToSqr(at) < power * power * 4.0F + 16.0F) {
            float raw;
            if (l == mc.player) {
               raw = explosionRaw(l, at, power);
            } else {
               Flight f = Spots.ahead(l, -Spots.lag());
               raw = raw(l, f.far(at.x, at.y, at.z), f.seen(at.x, at.y, at.z), power);
            }

            if (raw > 0.0F) {
               blasts.put(l.getId(), new Blast(raw, n));
               if (!own) {
                  foreign(l, raw, n);
               }
            }
         }
      }
   }

   private static void foreign(LivingEntity l, float raw, long n) {
      Dmg.Frame f = frames.get(l.getId());
      if (l.hurtTime >= 9) {
         frames.put(l.getId(), new Dmg.Frame(raw, n - Spots.lag(), true));
      } else if (f != null && raw > f.raw && protectedFor(l) > 0) {
         frames.put(l.getId(), new Dmg.Frame(raw, f.start, f.nano, f.seen));
      }
   }

   public static void exploded(Vec3 var0, float var1) {
      if (mc.level != null) {
         mine.add(new Boom(var0, Inv.now()));

         for (Entity var3 : mc.level.entitiesForRendering()) {
            if (var3 instanceof LivingEntity var4 && var4.isAlive() && var4.distanceToSqr(var0) < var1 * var1 * 4.0F) {
               float raw;
               if (var4 == mc.player) {
                  raw = explosionRaw(var4, var0, var1);
               } else {
                  Flight f = Spots.ahead(var4, 0);
                  float seen = f.seen(var0.x, var0.y, var0.z);
                  raw = raw(var4, f.far(var0.x, var0.y, var0.z), seen, var1);
                  Spots.blast(var4, var0, seen, open(var4));
               }

               dealt(var4, raw);
            }
         }
      }
   }

   public static float counts(LivingEntity var0, float var1) {
      if (open(var0)) {
         return var1;
      }

      Dmg.Frame var2 = frame(var0);
      return var2 != null && Inv.now() - var2.start < 20L ? Math.max(0.0F, var1 - var2.raw) : 0.0F;
   }

   /** So viele Ticks schützt ihn sein Schild schon, wenn mein Schlag ankommt, der in k Ticks rausgeht. Unter 0: noch nicht oder gar nicht. */
   public static int raised(LivingEntity e, int k) {
      net.minecraft.world.item.component.BlocksAttacks b = e.isUsingItem() ? e.getUseItem().get(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS) : null;
      return b == null || k <= 0 && !front(e) ? -99 : e.getTicksUsingItem() + Spots.lag() - 1 + k - b.blockDelayTicks();
   }

   /** Stehe ich vor ihm? Von hinten hält ein Schild nichts ab. Was auf der Kippe ist, zählt als vorne: Bin ich fast genau über ihm, dreht er sich in einem Tick ganz herum. */
   public static boolean front(LivingEntity e) {
      Flight f = Spots.ahead(e, 0);
      double r = e.getYHeadRot() * Math.PI / 180.0, x = mc.player.getX() - f.x, z = mc.player.getZ() - f.z, far = Math.hypot(x, z);
      return far < 0.8 || z * Math.cos(r) - x * Math.sin(r) >= -0.15 - 0.3 * far;
   }

   /** Der stärkste Treffer, der ihn gerade schützt, vor der Rüstung. */
   public static float shield(LivingEntity e) {
      Dmg.Frame f = frame(e);
      return f != null && Inv.now() - f.start < 20L ? f.raw : 1000.0F;
   }

   public static float health(LivingEntity var0) {
      return Life.of(var0);
   }

   public static boolean holdsTotem(LivingEntity var0) {
      return var0.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || var0.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
   }

   private record Blast(float raw, long tick) {
   }

   private static final class Frame {
      final float raw;
      final long start, nano;
      boolean seen;
      /** Kam knapp vor dem Ende des Schutzes: gilt, sobald er deswegen rot wird. */
      Dmg.Frame next;

      Frame(float var1, long var2, boolean var4) {
         this(var1, var2, Rot.clock.getAsLong() - (Inv.now() - var2) * 50000000L, var4);
      }

      Frame(float var1, long var2, long nano, boolean var4) {
         this.raw = var1;
         this.start = var2;
         this.nano = nano;
         this.seen = var4;
      }
   }
}
