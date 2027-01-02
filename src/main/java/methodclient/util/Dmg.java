package methodclient.util;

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
   private static final Map<Integer, java.util.List<Strike>> strikes = new HashMap<>();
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
   public static float soak(float var16, LivingEntity var1, ItemStack var2) {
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

   /** Ein Schlag von mir geht raus, mit so viel Schaden vor der Rüstung. */
   public static void dealt(LivingEntity e, float raw) {
      strike(e, raw, null);
   }

   private static void strike(LivingEntity e, float raw, Vec3 at) {
      if (mc.level != null && raw > 0.0F) {
         strikes(e).add(new Strike(Inv.now(), Rot.clock.getAsLong(), at, raw));
      }
   }

   private static java.util.List<Strike> strikes(LivingEntity e) {
      long n = Inv.now();
      if (strikes.size() > 64) {
         strikes.values().removeIf(l -> l.isEmpty() || n - l.get(l.size() - 1).tick > 40L);
      }

      java.util.List<Strike> l = strikes.computeIfAbsent(e.getId(), k -> new java.util.ArrayList<>());
      l.removeIf(s -> n - s.tick > 40L || s.tick > n);
      return l;
   }

   private static long feltAt = -1L;
   private static int feltWho;

   /** Der Server meldet einen vollen Treffer an ihm, ab da schützt der ihn. by: 1 mein Schlag, 2 mein Crystal, 0 unbekannt, -1 von jemand anderem. */
   public static void felt(LivingEntity e, int by) {
      long n = Inv.now(), off = 5L + (long)Math.ceil(Pace.slow());
      if (by == 0 && feltAt == n && feltWho == e.getId()) {
         // Dasselbe noch einmal, nur für das rote Bild
         return;
      }

      feltAt = n;
      feltWho = e.getId();
      java.util.List<Strike> l = strikes(e);
      Strike s = null;

      for (Strike k : l) {
         long o = Math.abs(n - k.tick - Spots.lag());
         if (by >= 0 && (k.told == 0 || k.told == -2) && n > k.tick && o < off && (by == 0 || k.at != null == (by == 2))) {
            s = k;
            off = o;
         }
      }

      if (s == null) {
         // Den hat ihm jemand anders verpasst. Wie stark, weiß ich nicht
         long t = n - Spots.lag();
         s = new Strike(t, Rot.clock.getAsLong() - (n - t) * 50000000L, null, 1000000.0F);
         s.heard = n;
         int i = l.size();
         while (i > 0 && l.get(i - 1).tick > t) {
            i--;
         }

         l.add(i, s);
      }

      s.told = 1;
      for (Strike k : l) {
         if (k == s) {
            break;
         }

         if (k.told == 0) {
            // Alles kommt der Reihe nach an: Der davor hat nicht voll gezählt
            k.told = -1;
         }
      }
   }

   /** Der stärkste Treffer, seit ihn der letzte volle schützt. Gilt nach guard. */
   private static float top;

   /** Was ihn gerade schützt: der letzte Treffer, den der Server als voll gemeldet hat, oder der eben rausging und voll zählen müsste. */
   private static Strike guard(LivingEntity e) {
      java.util.List<Strike> l = strikes.get(e.getId());
      Strike g = null;
      top = 0.0F;
      if (l != null) {
         long n = Inv.now(), late = Spots.lag() + 2L + (long)Math.ceil(Pace.slow());

         for (Strike s : l) {
            if (s.told == 0 && n - s.tick > late) {
               // Es kam nie etwas zurück: Der Server hat ihn nicht gezählt, also schützt er ihn auch nicht
               s.told = -2;
            }

            if (s.told == 1 || s.told == 0 && (g == null || apart(g, s.tick, s.nano) >= Pace.likely())) {
               g = s;
               top = s.raw;
            } else if (s.told != -2) {
               top = Math.max(top, s.raw);
            }
         }
      }

      return g;
   }

   /** So viele Ticks liegt der Treffer davor. Hängt mein Spiel, holt es Ticks auf einmal nach: Für den Server ist dann noch nicht so viel Zeit vergangen. */
   private static long apart(Strike s, long tick, long nano) {
      return Math.min(tick - s.tick, Math.round((nano - s.nano) / 5.0E7));
   }

   private static long passed(Strike s) {
      return apart(s, Inv.now(), Rot.clock.getAsLong());
   }

   /** Hat der Server meinen letzten Treffer schon gezeigt (er wurde rot)? */
   public static boolean landed(LivingEntity e) {
      Strike g = guard(e);
      return e.hurtTime > 0 || g != null && g.told == 1;
   }

   /** Zählt ein Treffer, der jetzt rausgeht, voll? Der letzte Tick Schutz ist nur Vorsicht, solange der Server gleichmäßig läuft. */
   public static boolean open(LivingEntity e) {
      return protectedFor(e) <= Pace.brave();
   }

   /** Zählt er wahrscheinlich voll? Kurz vor dem sicheren Ende vom Schutz meistens schon. */
   public static boolean full(LivingEntity e) {
      Strike g = guard(e);
      return g == null ? e.hurtTime <= 0 : passed(g) >= Pace.likely();
   }

   public static int protectedFor(LivingEntity e) {
      Strike g = guard(e);
      return g == null || mc.level == null ? e.hurtTime : (int)Math.max(0L, Pace.gap() - passed(g));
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
               methodclient.modules.Explosive.TapText.hit(l);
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
      if (own) {
         quiet(at);
         Spots.burst(at);
      }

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

   /** Eine Explosion von jemand anderem. Zählte sie voll, hat der Server das gerade schon gemeldet, nur nicht, wie stark sie war. */
   private static void foreign(LivingEntity l, float raw, long n) {
      Strike g = guard(l);
      if (g != null && g.heard == n) {
         g.raw = raw;
      } else if (g != null && protectedFor(l) > 0) {
         g.raw = Math.max(g.raw, raw);
      }
   }

   /** Mein Crystal ist hochgegangen. Hätte er voll gezählt, wäre die Meldung davor gekommen. */
   private static void quiet(Vec3 at) {
      for (java.util.List<Strike> l : strikes.values()) {
         for (Strike s : l) {
            if (s.told == 0 && s.at != null && s.at.distanceToSqr(at) < 0.25) {
               s.told = -1;
               break;
            }
         }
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
                  Spots.blast(var4, var0, seen, full(var4));
               }

               strike(var4, raw, var0);
            }
         }
      }
   }

   public static float counts(LivingEntity var0, float var1) {
      if (open(var0)) {
         return var1;
      }

      Strike g = guard(var0);
      return g != null && Inv.now() - g.tick < 20L ? Math.max(0.0F, var1 - top) : 0.0F;
   }

   /** So viele Ticks schützt ihn sein Schild schon, wenn mein Schlag ankommt, der in k Ticks rausgeht. Unter 0: noch nicht oder gar nicht. */
   public static int raised(LivingEntity e, int k) {
      net.minecraft.world.item.component.BlocksAttacks b = e.isUsingItem() ? e.getUseItem().get(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS) : null;
      // Ich schlage am Anfang vom Tick, seine Uhr steht da noch auf dem letzten
      return b == null || k <= 0 && !front(e) ? -99 : e.getTicksUsingItem() + Spots.lag() + k - b.blockDelayTicks();
   }

   /** Stehe ich vor ihm? Von hinten hält ein Schild nichts ab. Was auf der Kippe ist, zählt als vorne: Bin ich fast genau über ihm, dreht er sich in einem Tick ganz herum. */
   public static boolean front(LivingEntity e) {
      Flight f = Spots.ahead(e, 0);
      double r = e.getYHeadRot() * Math.PI / 180.0, x = mc.player.getX() - f.x, z = mc.player.getZ() - f.z, far = Math.hypot(x, z);
      return far < 0.8 || z * Math.cos(r) - x * Math.sin(r) >= -0.15 - 0.3 * far;
   }

   /** Der stärkste Treffer, der ihn gerade schützt, vor der Rüstung. */
   public static float shield(LivingEntity e) {
      Strike g = guard(e);
      return g != null && Inv.now() - g.tick < 20L ? top : 1000.0F;
   }

   public static float health(LivingEntity var0) {
      return Life.of(var0);
   }

   public static boolean holdsTotem(LivingEntity var0) {
      return var0.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || var0.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
   }

   private record Blast(float raw, long tick) {
   }

   /** Ein Treffer, der ihn schützt, sobald er beim Server voll zählt. */
   private static final class Strike {
      /** Wann er bei mir rausging. Bei Treffern von anderen: wann er dafür hätte rausgehen müssen. */
      final long tick, nano;
      /** Wo es geknallt hat, null bei einem Schlag. */
      final Vec3 at;
      /** Schaden vor der Rüstung. */
      float raw;
      /** 1: als voller Treffer gemeldet, -1: kam an, zählte aber nicht voll, -2: es kam nie etwas zurück, 0: noch unterwegs. */
      int told;
      /** In diesem Tick wurde er gemeldet, wenn er von jemand anderem war. */
      long heard = -1L;

      Strike(long tick, long nano, Vec3 at, float raw) {
         this.tick = tick;
         this.nano = nano;
         this.at = at;
         this.raw = raw;
      }
   }
}
