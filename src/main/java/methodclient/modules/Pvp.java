package methodclient.modules;

import methodclient.util.Press;
import methodclient.util.Human;
import methodclient.util.Compat;
import methodclient.core.Category;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Notify;
import methodclient.core.Setting;
import methodclient.mixin.InteractionManagerAccessor;
import methodclient.mixin.LivingEntityAccessor;
import methodclient.mixin.MinecraftClientAccessor;
import methodclient.render.Draw;
import methodclient.util.Act;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Rot;
import methodclient.util.Seen;
import methodclient.util.Spots;
import methodclient.util.Seq;
import methodclient.util.Spear;
import methodclient.util.Targets;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class Pvp {
   private static final Minecraft MC = Minecraft.getInstance();
   public static int busy;

   private Pvp() {
   }

   static boolean mace(ItemStack var0) {
      return var0.is(Items.MACE);
   }

   static boolean spear(ItemStack var0) {
      return var0.is(ItemTags.SPEARS);
   }

   private static float charge() {
      return methodclient.util.Pace.charge(false) * 100.0F;
   }

   private static boolean onGcd(ItemStack var0) {
      return MC.player.getCooldowns().isOnCooldown(var0);
   }

   private static void sync() {
      ((InteractionManagerAccessor)MC.gameMode).method$sync();
   }

   private static LivingEntity nearest(Targets var0, double var1, double var3, int var5, boolean var6) {
      Comparator<LivingEntity> var7 = switch (var5) {
         case 1 -> Comparator.comparingDouble(Act::distance);
         case 2 -> Comparator.comparingDouble(Dmg::health);
         default -> Comparator.comparingDouble(var0x -> Rot.angleTo(var0x.getBoundingBox().getCenter()));
      };
      LivingEntity var8 = null;

      for (Entity var10 : MC.level.entitiesForRendering()) {
         if (var0.ok(var10)
            && !(Act.distance(var10) > var1)
            && (!(var3 < 360.0) || !(Rot.angleTo(var10.getBoundingBox().getCenter()) > var3 / 2.0))
            && (var6 || MC.player.hasLineOfSight(var10))
            && (var8 == null || var7.compare((LivingEntity)var10, var8) < 0)) {
            var8 = (LivingEntity)var10;
         }
      }

      return var8;
   }

   static double maceDamage(ItemStack var0, double var1, LivingEntity var3) {
      return Dmg.weapon(MC.player, var3, var0, var1, var1 > 0.0 && !MC.player.onGround());
   }

   /** Mit angelegter Elytra holt der Client den Streitkolben nicht von selbst heraus und schlägt auch nicht von selbst damit zu. */
   public static boolean wings() {
      return MC.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
   }

   /** Halte ich gerade selbst einen Streitkolben, mit dem der Client wegen der Elytra nicht zuschlägt? */
   public static boolean rests() {
      return mace(MC.player.getMainHandItem()) && wings();
   }

   static int bestMace(LivingEntity var0, int var1) {
      if (wings()) {
         return -1;
      }

      int var2 = -1;
      double var3 = -1.0;

      for (int var5 = 0; var5 < 9; var5++) {
         ItemStack var6 = Inv.get(var5);
         if (mace(var6)) {
            double var7 = switch (var1) {
               case 1 -> 10 + Inv.enchant(var6, Enchantments.BREACH);
               case 2 -> 10 + Inv.enchant(var6, Enchantments.DENSITY);
               case 3 -> 10 - var5;
               default -> maceDamage(var6, MC.player.fallDistance, var0);
            };
            if (var7 > var3) {
               var3 = var7;
               var2 = var5;
            }
         }
      }

      return var2;
   }

   public static class AutoClutch extends Module {
      private final Setting.Num fall;
      private final Setting.Num speed;
      private final Setting.Num start;
      private final Setting.Num pickDelay;
      private final Setting.Bool water;
      private final Setting.Bool web;
      private final Setting.Bool snow;
      private final Setting.Bool soft;
      private final Setting.Bool pick;
      private int old = -1;
      private int timer;
      private BlockPos placed;

      public AutoClutch() {
         super("Auto Clutch", Category.MACRO, false, "Rettet dich bei tiefen Stürzen mit Wasser, Netz oder Heuballen.");
         this.fall = this.num("Ab Fallhöhe", 5.0, 3.0, 50.0, 1.0, "Blöcke");
         this.start = this.num("Nach unten schauen ab", 14.0, 4.0, 60.0, 1.0, "Blöcke").tip("Abstand zum Boden");
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").lv(1300.0, 1800.0);
         this.header("Womit");
         this.water = this.bool("Wassereimer", true);
         this.web = this.bool("Spinnennetz", true);
         this.snow = this.bool("Pulverschnee-Eimer", true);
         this.soft = this.bool("Heuballen und Schleimblock", true);
         this.header("Danach");
         this.pick = this.bool("Wasser wieder aufheben", true);
         this.pickDelay = this.num("Aufheben nach", 5.0, 1.0, 40.0, 1.0, "Ticks").<Setting>lv(3.0, 2.0).when(() -> this.pick.value);
      }

      private int find() {
         boolean var1 = mc.level.dimension() == Level.NETHER;
         int var2 = this.water.value && !var1 ? Inv.hotbar(Items.WATER_BUCKET) : -1;
         if (var2 < 0 && this.snow.value) {
            var2 = Inv.hotbar(Items.POWDER_SNOW_BUCKET);
         }

         if (var2 < 0 && this.web.value) {
            var2 = Inv.hotbar(Items.COBWEB);
         }

         if (var2 < 0 && this.soft.value) {
            var2 = Inv.hotbar(var0 -> var0.is(Items.HAY_BLOCK) || var0.is(Items.SLIME_BLOCK));
         }

         return var2;
      }

      private void down() {
         float var1 = mc.player.getYRot();
         Rot.look(() -> Rot.far(var1, 90.0F), this.speed.get(), 0.0, 45);
      }

      @Override
      public void onTick() {
         if (this.placed == null) {
            if (!(mc.player.fallDistance < this.fall.get())
               && !mc.player.isFallFlying()
               && !mc.player.getAbilities().flying
               && !mc.player.isInWater()
               && mc.gui.screen() == null) {
               Vec3 var1 = mc.player.position();
               BlockHitResult var2 = mc.level.clip(new ClipContext(var1, var1.add(0.0, -this.start.get(), 0.0), Block.COLLIDER, Fluid.ANY, mc.player));
               if (var2.getType() == Type.BLOCK && Act.state(var2.getBlockPos()).getFluidState().isEmpty()) {
                  int var3 = this.find();
                  if (var3 >= 0) {
                     this.down();
                     Pvp.busy = 2;
                     if (this.old < 0) {
                        this.old = Inv.selected();
                     }

                     Inv.select(var3);
                     if (!(var1.y - var2.getLocation().y > mc.player.blockInteractionRange() - mc.player.getEyeHeight()) && !(mc.player.getXRot() < 80.0F)) {
                        ItemStack var4 = Inv.get(var3);
                        if (var4.is(Items.WATER_BUCKET)) {
                           Act.useItem(InteractionHand.MAIN_HAND);
                        } else if (!Act.use(Act.top(var2.getBlockPos()), InteractionHand.MAIN_HAND) && Act.turning()) {
                           return;
                        }

                        this.placed = var2.getBlockPos().above();
                        this.timer = Human.around(this.pickDelay.i());
                     }
                  }
               }
            }
         } else if ((mc.player.onGround() || mc.player.isInWater()) && this.timer-- <= 0) {
            if (this.pick.value && mc.player.getMainHandItem().is(Items.BUCKET) && Act.state(this.placed).getFluidState().is(FluidTags.WATER)) {
               this.down();
               if (mc.player.getXRot() < 80.0F && this.timer > -20) {
                  return;
               }

               Act.useItem(InteractionHand.MAIN_HAND);
            }

            this.placed = null;
            this.old = -1;
         }
      }

      @Override
      public void onDisable() {
         this.old = -1;
      }
   }

   public static class AutoPot extends Module {
      private final Setting.Num health;
      private final Setting.Num pause;
      private final Setting.Num speed;
      private final Setting.Num count;
      private final Setting.Bool buffs;
      private final Setting.Bool refill;
      private final Setting.Bool view;
      private final Seq seq = new Seq();
      private int wait;
      private int old;
      private float yaw;
      private float pitch;
      private Supplier<Vec3> to;

      public AutoPot() {
         super("Auto Pot", Category.MACRO, false, "Wirft Heiltränke unter deine Füße, wenn du wenig Leben hast.");
         this.health = this.num("Heilen unter", 10.0, 1.0, 30.0, 0.5, "Leben");
         this.count = this.num("Tränke auf einmal", 1.0, 1.0, 4.0, 1.0, "").lv(2.0, 2.0);
         this.buffs = this.bool("Auch Stärke und Tempo erneuern", true);
         this.refill = this.bool("Aus dem Inventar nachfüllen", false);
         this.header("Ablauf");
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").lv(1300.0, 1800.0);
         this.view = this.bool("Blick zurückdrehen", true);
         this.pause = this.num("Pause danach", 12.0, 0.0, 60.0, 1.0, "Ticks").lv(6.0, 2.0);
      }

      private static boolean has(ItemStack var0, Holder<MobEffect> var1) {
         PotionContents var2 = var0.is(Items.SPLASH_POTION) ? var0.get(DataComponents.POTION_CONTENTS) : null;
         if (var2 != null) {
            for (MobEffectInstance var4 : var2.getAllEffects()) {
               if (var4.getEffect().equals(var1)) {
                  return true;
               }
            }
         }

         return false;
      }

      private Holder<MobEffect> need() {
         if (Dmg.health(mc.player) < this.health.get()) {
            return MobEffects.INSTANT_HEALTH;
         } else if (this.buffs.value && !mc.player.hasEffect(MobEffects.STRENGTH) && Inv.hotbar(var0 -> has(var0, MobEffects.STRENGTH)) >= 0) {
            return MobEffects.STRENGTH;
         } else {
            return this.buffs.value && !mc.player.hasEffect(MobEffects.SPEED) && Inv.hotbar(var0 -> has(var0, MobEffects.SPEED)) >= 0 ? MobEffects.SPEED : null;
         }
      }

      @Override
      public void onDisable() {
         this.seq.cancel();
      }

      @Override
      public void onTick() {
         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            if (this.to != null) {
               Rot.look(this.to, this.speed.get(), 0.0, 34);
            }

            this.seq.tick();
         } else if (this.wait > 0) {
            this.wait--;
         } else if (mc.gui.screen() == null && mc.player.onGround() && Pvp.busy <= 0) {
            Holder var1 = this.need();
            if (var1 != null) {
               if (Inv.hotbar(var1x -> has(var1x, var1)) >= 0) {
                  this.old = Inv.selected();
                  this.yaw = mc.player.getYRot();
                  this.pitch = mc.player.getXRot();
                  this.to = () -> Rot.far(this.yaw, 88.0F);
                  this.seq.start(50, () -> {
                     this.to = null;
                     this.wait = Human.around(this.pause.i());
                  }).then(0, () -> mc.player.getXRot() > 80.0F);

                  for (int var2 = 0; var2 < (var1 == MobEffects.INSTANT_HEALTH ? this.count.i() : 1); var2++) {
                     this.seq.run(1, () -> {
                        int var1x = Inv.hotbar(var1xx -> has(var1xx, var1));
                        if (var1x >= 0) {
                           Inv.select(var1x);
                           Act.useItem(InteractionHand.MAIN_HAND);
                        }
                     });
                  }

                  this.seq.run(1, () -> {
                     if (this.view.value) {
                        this.to = () -> Rot.far(this.yaw, this.pitch);
                     }
                  }).then(0, () -> !this.view.value || Math.abs(mc.player.getXRot() - this.pitch) < 3.0F);
               } else if (this.refill.value && Inv.ownInventory()) {
                  for (int var3 = 9; var3 < 36; var3++) {
                     if (has(Inv.get(var3), var1)) {
                        Inv.toHotbar(var3, 8);
                        this.wait = 4;
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   public static class DoubleHand extends Module {
      private final Setting.Bool pop;
      private final Setting.Bool low;
      private final Setting.Bool crystal;
      private final Setting.Bool anchor;
      private final Setting.Bool fall;
      private final Setting.Bool busyOff;
      private final Setting.Bool onlyOff;
      private final Setting.Bool refill;
      private final Setting.Num delay;
      private final Setting.Num health;
      private final Setting.Num slot;
      private final Setting.Num range;
      private int timer = -1;
      private int old = -1;
      private int hold;
      private int wait;

      public DoubleHand() {
         super(
            "Auto D-Hand",
            Category.COMBAT,
            false,
            "Doppeltes Totem: hält bei Gefahr auch in der Haupthand ein Totem, zum Beispiel direkt nach einem verbrauchten."
         );
         this.words = "Double Hand Doppel Totem DHand";
         this.delay = this.num("Pause", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
         this.header("Wann");
         this.pop = this.bool("Nach verbrauchtem Totem", true);
         this.crystal = this.bool("Bei tödlichen Crystals", true);
         this.range = this.num("Crystals bis Abstand", 8.0, 2.0, 14.0, 0.5, "Blöcke").when(() -> this.crystal.value);
         this.anchor = this.bool("Bei geladenen Ankern neben mir", true);
         this.fall = this.bool("Bei tödlichem Fall", true);
         this.low = this.bool("Bei wenig Leben", false);
         this.health = this.num("Unter", 6.0, 1.0, 20.0, 0.5, "Leben").when(() -> this.low.value);
         this.onlyOff = this.bool("Nur wenn die Nebenhand kein Totem hat", true).tip("Füllt die Haupthand erst, wenn auch das Totem in der Nebenhand weg ist");
         this.busyOff = this.bool("Nicht während ein Makro läuft", true);
         this.header("Nachschub");
         this.refill = this.bool("Totem in der Hotbar nachlegen", true).tip("Holt ein neues Totem aus dem Inventar");
         this.slot = this.num("In Hotbar-Platz", 8.0, 1.0, 9.0, 1.0, "").when(() -> this.refill.value);
      }

      @Override
      public void onDisable() {
         this.old = -1;
         this.timer = -1;
      }

      @Override
      public void onTotemPop(LivingEntity var1) {
         if (this.pop.value && var1 == mc.player) {
            this.timer = Human.around(this.delay.i());
         }
      }

      private boolean danger() {
         float var1 = Dmg.health(mc.player);
         if (this.low.value && var1 < this.health.get()) {
            return true;
         }

         if (this.fall.value && mc.player.fallDistance > 4.0 && mc.player.fallDistance - 3.0 >= var1) {
            return true;
         }

         if (this.crystal.value) {
            for (Entity var3 : mc.level.entitiesForRendering()) {
               if (var3 instanceof EndCrystal && mc.player.distanceTo(var3) < this.range.get() && Dmg.explosion(mc.player, var3.position(), 6.0F) >= var1) {
                  return true;
               }
            }
         }

         if (this.anchor.value && mc.level.dimension() != Level.NETHER) {
            for (BlockPos var6 : BlockPos.betweenClosed(mc.player.blockPosition().offset(-4, -3, -4), mc.player.blockPosition().offset(4, 4, 4))) {
               BlockState var4 = Act.state(var6);
               if (var4.is(Blocks.RESPAWN_ANCHOR) && var4.getValue(RespawnAnchorBlock.CHARGE) > 0) {
                  return true;
               }
            }
         }

         return false;
      }

      @Override
      public void onTick() {
         if (!this.busyOff.value || Pvp.busy <= 0 || this.old >= 0) {
            boolean var1 = mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
            boolean var2 = (!this.onlyOff.value || !var1) && this.danger();
            if (this.onlyOff.value && var1) {
               this.timer = -1;
            }

            if (var2 && this.timer < 0 && !mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
               this.timer = Human.around(this.delay.i());
            }

            if (var2 && this.old >= 0) {
               this.hold = 20;
            }

            if (this.timer >= 0 && this.timer-- == 0) {
               int var3 = Inv.hotbar(Items.TOTEM_OF_UNDYING);
               if (var3 >= 0 && var3 != Inv.selected()) {
                  if (this.old < 0) {
                     this.old = Inv.selected();
                  }

                  Inv.select(var3);
               }

               this.hold = 20;
            }

            if (this.old >= 0 && this.timer < 0 && this.hold-- <= 0) {
               this.old = -1;
            }

            if (this.refill.value && this.wait-- <= 0 && Inv.hotbar(Items.TOTEM_OF_UNDYING) < 0 && Inv.ownInventory()) {
               for (int var4 = 9; var4 < 36; var4++) {
                  if (Inv.get(var4).is(Items.TOTEM_OF_UNDYING)) {
                     Inv.toHotbar(var4, this.slot.i() - 1);
                     this.wait = 5;
                     break;
                  }
               }
            }
         }
      }
   }

   public static class ElytraSwap extends Pvp.Macro {
      private final Setting.Num delay = this.num("Pause vor dem Tauschen", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
      private final Setting.Num rocketDelay;
      private final Setting.Num smashDist;
      private final Setting.Bool rocket;
      private final Setting.Bool land;
      private final Setting.Bool smash;
      private final Setting.Bool takeoff = this.bool("Gleich abheben", false).tip("Springt und öffnet die Elytra");
      private boolean flew;
      private int wait;

      public ElytraSwap() {
         super("Elytra Swap", -1, "Tauscht mit einer Taste zwischen Brustplatte und Elytra.");
         this.rocket = this.bool("Danach Rakete zünden", false);
         this.rocketDelay = this.num("Rakete nach", 4.0, 0.0, 20.0, 1.0, "Ticks").when(() -> this.rocket.value);
         this.header("Automatisch zurück zur Brustplatte");
         this.land = this.bool("Beim Landen", true);
         this.smash = this.bool("Über einem Gegner mit Streitkolben", true).tip("Ein Smash geht nur ohne Elytra-Flug");
         this.smashDist = this.num("Höhe über dem Gegner", 10.0, 3.0, 30.0, 1.0, "Blöcke").when(() -> this.smash.value);
      }

      private static boolean chest(ItemStack var0) {
         Equippable var1 = var0.get(DataComponents.EQUIPPABLE);
         return var1 != null
            && var1.slot() == EquipmentSlot.CHEST
            && !var0.is(Items.ELYTRA)
            && Inv.attribute(var0, EquipmentSlot.CHEST, Attributes.ARMOR) > 0.0;
      }

      private boolean wearing() {
         return mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
      }

      private boolean swap(boolean var1) {
         Predicate<ItemStack> var2 = var1 ? var0 -> var0.is(Items.ELYTRA) && var0.getDamageValue() < var0.getMaxDamage() - 1 : Pvp.ElytraSwap::chest;
         int var3 = Inv.hotbar(var2);
         if (var3 >= 0) {
            Inv.select(var3);
            Act.useItem(InteractionHand.MAIN_HAND);
            return true;
         }

         int var4 = Inv.anywhere(var2);
         if (var4 < 0) {
            return this.fail(var1 ? "Keine Elytra dabei" : "Keine Brustplatte dabei");
         }

         if (!Inv.ownInventory()) {
            return false;
         }

         Inv.swap(var4, 6);
         return true;
      }

      @Override
      protected void fire() {
         if (mc.gui.screen() == null) {
            this.go(!this.wearing());
         }
      }

      private void go(boolean var1) {
         this.old = Inv.selected();
         this.seq.start(60, () -> {}).run(this.delay.i(), () -> this.swap(var1));
         if (var1 && this.takeoff.value) {
            this.seq.run(1, () -> {
               if (mc.player.onGround()) {
                  mc.player.jumpFromGround();
               }
            }).run(3, () -> mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING)));
         }

         if (var1 && this.rocket.value) {
            this.seq.run(this.rocketDelay.i(), () -> {
               int var0 = Inv.hotbar(Items.FIREWORK_ROCKET);
               if (var0 >= 0) {
                  Inv.select(var0);
                  Act.useItem(InteractionHand.MAIN_HAND);
               }
            });
         }

         this.seq.run(2, () -> {});
      }

      @Override
      protected void idle() {
         if (this.wait > 0) {
            this.wait--;
         }

         boolean var1 = mc.player.isFallFlying();
         if (!this.seq.running() && this.wait == 0 && this.wearing() && Inv.anywhere(Pvp.ElytraSwap::chest) >= 0) {
            if (this.land.value && this.flew && !var1 && mc.player.onGround()) {
               this.go(false);
               this.wait = 20;
            } else if (this.smash.value && var1 && mc.player.getDeltaMovement().y < -0.2 && Inv.hotbar(Items.MACE) >= 0) {
               for (Entity var3 : mc.level.entitiesForRendering()) {
                  if (Targets.type(var3) == Targets.Type.PLAYER
                     && var3 != mc.player
                     && !Targets.friend(var3)
                     && Seen.real(var3)
                     && var3.getY() < mc.player.getY()
                     && mc.player.getY() - var3.getY() <= this.smashDist.get()
                     && Math.hypot(var3.getX() - mc.player.getX(), var3.getZ() - mc.player.getZ()) < 5.0) {
                     this.go(false);
                     this.wait = 20;
                     break;
                  }
               }
            }
         }

         this.flew = var1 || this.flew && !mc.player.onGround();
      }
   }

   public static class HitThrough extends Module {
      private final Setting.Mode what = this.mode("Durch welche Blöcke", 0, "Nur aus der Liste", "Alles ohne Kollision", "Alles, auch Wände").<Setting.Mode>van(0.0).lv(1.0, 2.0);
      private final Setting.Listing blocks = this.list(
            "Blöcke",
            Setting.Kind.BLOCK,
            "minecraft:cobweb",
            "minecraft:short_grass",
            "minecraft:tall_grass",
            "minecraft:fern",
            "minecraft:large_fern",
            "minecraft:vine",
            "minecraft:sweet_berry_bush",
            "minecraft:sugar_cane",
            "minecraft:fire",
            "minecraft:snow"
         )
         .when(() -> this.what.is(0));
      private final Setting.Num range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.05, "Blöcke").<Setting.Num>van(3.0).lv(3.0, 6.0);
      private final Setting.Num extra = this.num("Treffer-Toleranz", 0.0, 0.0, 0.6, 0.05, "Blöcke").<Setting.Num>van(0.0)
         .<Setting>lv(0.1, 0.4)
         .tip("So weit darf das Fadenkreuz daneben liegen");
      private final Setting.Bool crystals = this.bool("Auch Crystals treffen", true);
      private final Setting.Bool noBreak = this.bool("Block dabei nicht abbauen", true);
      private final Setting.Bool use = this.bool("Rechtsklick geht auch durch", false).tip("Zum Beispiel Crystals auf Obsidian hinter einem Netz setzen");
      private final Setting.Bool mark;
      private final Setting.Color color;
      private final Targets targets;
      private static HitResult saved;

      public HitThrough() {
         super("Hit Through", Category.MACRO, false, "Schlägt durch Spinnweben, Gras und andere Blöcke hindurch.");
         this.header("Anzeige");
         this.mark = this.bool("Ziel dahinter markieren", true);
         this.color = this.color("Farbe", -28859).when(() -> this.mark.value);
         this.targets = new Targets(this, true);
      }

      private boolean soft(BlockState var1, BlockPos var2) {
         if (this.what.is(2)) {
            return true;
         } else {
            return this.what.is(0) ? this.blocks.has(var1.getBlock()) : var1.getCollisionShape(mc.level, var2).isEmpty();
         }
      }

      private BlockHitResult solid(double var1) {
         Vec3 var3 = mc.player.getEyePosition();
         Vec3 var4 = var3.add(Rot.look().scale(var1));
         return BlockGetter.traverseBlocks(var3, var4, var3, (var3x, var4x) -> {
            BlockState var5 = mc.level.getBlockState(var4x);
            return this.soft(var5, var4x) ? null : var5.getShape(mc.level, var4x, CollisionContext.of(mc.player)).clip(var3, var4, var4x);
         }, var0 -> null);
      }

      private EntityHitResult behind() {
         if (mc.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK && this.soft(Act.state(var1.getBlockPos()), var1.getBlockPos())) {
            Vec3 var12 = mc.player.getEyePosition();
            Vec3 var3 = Rot.look();
            BlockHitResult var4 = this.solid(this.range.get());
            double var5 = var4 == null ? this.range.get() : var4.getLocation().distanceTo(var12);
            Vec3 var7 = var12.add(var3.scale(var5));
            EntityHitResult var8 = null;

            for (Entity var10 : mc.level
               .getEntities(
                  mc.player, new AABB(var12, var7).inflate(1.2), var1x -> this.targets.ok(var1x) || this.crystals.value && var1x instanceof EndCrystal
               )) {
               Optional var11 = Combat.Hitboxes.grow(var10, var10.getBoundingBox().inflate(var10.getPickRadius() + this.extra.get())).clip(var12, var7);
               if (var11.isPresent() && ((Vec3)var11.get()).distanceTo(var12) < var5) {
                  var5 = ((Vec3)var11.get()).distanceTo(var12);
                  var8 = new EntityHitResult(var10, (Vec3)var11.get());
               }
            }

            return var8;
         } else {
            return null;
         }
      }

      private static Pvp.HitThrough on() {
         Pvp.HitThrough var0 = Modules.get(Pvp.HitThrough.class);
         return var0 != null && Pvp.MC.player != null && Pvp.MC.level != null && var0.active() ? var0 : null;
      }

      public static HitResult aim() {
         Pvp.HitThrough var0 = on();
         EntityHitResult var1 = var0 == null ? null : var0.behind();
         return var1 != null ? var1 : Pvp.MC.hitResult;
      }

      public static HitResult aimAuto() {
         return Combat.Hitboxes.isOn() ? aim() : Pvp.MC.hitResult;
      }

      public static void beforeAttack() {
         saved = Pvp.MC.hitResult;
         Pvp.MC.hitResult = aim();
      }

      public static void beforeUse() {
         saved = Pvp.MC.hitResult;
         Pvp.HitThrough var0 = on();
         if (var0 != null
            && var0.use.value
            && saved instanceof BlockHitResult var1
            && var1.getType() == Type.BLOCK
            && var0.soft(Act.state(var1.getBlockPos()), var1.getBlockPos())) {
            BlockHitResult var3 = var0.solid(Pvp.MC.player.blockInteractionRange());
            if (var3 != null) {
               Pvp.MC.hitResult = var3;
            }
         }
      }

      public static void restore() {
         if (saved != null) {
            Pvp.MC.hitResult = saved;
         }

         saved = null;
      }

      public static boolean stopBreaking() {
         Pvp.HitThrough var0 = on();
         return var0 != null && var0.noBreak.value && var0.behind() != null;
      }

      @Override
      public void onWorldDraw(Draw var1) {
         if (this.mark.value) {
            EntityHitResult var2 = this.behind();
            if (var2 != null) {
               var1.box3d(Render.lerped(var2.getEntity(), var1.partial).inflate(0.06), 1.6F, this.color.get(), Draw.fade(this.color.get(), 0.16F));
            }
         }
      }
   }

   public static class JumpReset extends Module {
      private final Setting.Num range;
      private final Setting.Bool near;
      private final Targets targets;

      public JumpReset() {
         super("Jump Reset", Category.MACRO, false, "Springt genau beim Treffer und nimmt dadurch weniger Rückstoß.");
         this.near = this.bool("Nur mit Gegner in der Nähe", true).tip("Hilft nur, während du nach vorne sprintest. Sonst springt es nicht");
         this.range = this.num("Abstand", 5.0, 1.0, 12.0, 0.5, "Blöcke").when(() -> this.near.value);
         this.targets = new Targets(this, false);
      }

      /** Gerade kommt der Rückstoß an. Nur ein Absprung in genau diesem Tick hilft: der Sprint gibt dann Schwung dagegen. */
      public static void knocked(Vec3 v) {
         Pvp.JumpReset j = Modules.get(Pvp.JumpReset.class);
         if (j != null
            && j.active()
            && mc.gui.screen() == null
            && mc.player.onGround()
            && mc.player.hurtTime > 0
            && mc.player.hurtTime >= mc.player.hurtDuration - 1
            && mc.options.keyUp.isDown()
            && (mc.player.isSprinting() || mc.options.keySprint.isDown())
            && v.dot(Rot.look()) < 0.0
            && (!j.near.value || Pvp.nearest(j.targets, j.range.get(), 360.0, 1, true) != null)) {
            ((LivingEntityAccessor)mc.player).method$setJumpCooldown(0);
            Movement.hop = true;
         }
      }
   }

   /** Du schaust dorthin, wohin er fliegen soll. Der Server kennt diese Richtung schon, erst im Schlag-Tick geht der Blick auf den Gegner. */
   public static class KbReplace extends Module {
      private final Setting.Num range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.05, "Blöcke").<Setting.Num>van(3.0).lv(3.0, 6.0);
      private final Setting.Num fov = this.num("Sichtfeld", 360.0, 10.0, 360.0, 5.0, "°").tip("Wie weit der Gegner neben deinem Blick sein darf");
      private final Setting.Mode priority = this.mode("Zuerst", 0, "Am Fadenkreuz", "Nächster", "Wenigste Leben");
      private final Setting.Bool sprint = this.bool("Sprint-Schlag erzwingen", true)
         .tip("Nur der Rückstoß vom Sprinten und von der Verzauberung geht in deine Blickrichtung. Aus: nur, wenn du sowieso sprintest");
      private final Setting.Num stay = this.num("Blick bleibt auf ihm", 2.0, 0.0, 10.0, 1.0, "Ticks").tip("So lange siehst du den Gegner, danach dreht der Blick zurück. 0 = man sieht es nicht");
      private final Setting.Num speed = this.num("Tempo zurück", 900.0, 60.0, 1800.0, 10.0, "°/s").when(() -> this.stay.get() > 0.0);
      private final Setting.Bool blocks = this.bool("Auch wenn ein Block im Fadenkreuz ist", true);
      private final Targets targets = new Targets(this, false);
      private HitResult saved;
      private boolean turned;
      private float yaw;
      private float pitch;
      private int left;
      private int home;

      public KbReplace() {
         super("KB Replace", Category.MACRO, false, "Schau dorthin, wohin der Gegner fliegen soll, und schlag zu. Genau im Schlag-Tick geht der Blick auf ihn.");
         this.words = "Knockback Displace Replace Rückstoß";
      }

      private static Pvp.KbReplace on() {
         Pvp.KbReplace m = Modules.get(Pvp.KbReplace.class);
         return m != null && MC.player != null && MC.level != null ? m : null;
      }

      /** Dieser Schlag kommt gleich, sobald der Server weiß, dass ich sprinte. Vorher flöge der Gegner nur von mir weg und nicht in meine Blickrichtung. */
      private LivingEntity due;
      private int wait;

      public static boolean waits() {
         Pvp.KbReplace m = on();
         if (m == null || !m.active() || m.turned || !m.sprint.value || !m.may() || Act.sprints() || MC.player.getFoodData().getFoodLevel() <= 6) {
            return false;
         }

         LivingEntity t = m.pick();
         if (t == null) {
            return false;
         }

         if (m.due == null) {
            m.due = t;
            m.wait = 4;
            m.run();
         }

         return true;
      }

      /** Ein, zwei Schritte mit Sprint nach vorne, wie bei einem W-Tap. Wahr: Der Server weiß es jetzt. */
      private boolean run() {
         if (Act.dash()) {
            return true;
         }

         methodclient.util.Press.go(true, false, mc.options.keyLeft.isDown(), mc.options.keyRight.isDown());
         return false;
      }

      /** Am Anfang jedes normalen Schlags. */
      public static void before() {
         Pvp.KbReplace m = on();
         if (m != null && m.active() && !m.turned && m.may()) {
            LivingEntity t = m.pick();
            if (t != null) {
               m.aim(t);
            }
         }
      }

      public static void after() {
         Pvp.KbReplace m = on();
         if (m != null && m.saved != null) {
            MC.hitResult = m.saved;
            m.saved = null;
         }
      }

      private boolean may() {
         return mc.gui.screen() == null
            && mc.hitResult != null
            && mc.hitResult.getType() != Type.ENTITY
            && (this.blocks.value || mc.hitResult.getType() != Type.BLOCK)
            && ((MinecraftClientAccessor)mc).method$attackCooldown() <= 0
            && !mc.player.isUsingItem();
      }

      private LivingEntity pick() {
         return Pvp.nearest(this.targets, this.range.get(), this.fov.get(), this.priority.value, false);
      }

      private void aim(LivingEntity t) {
         this.saved = mc.hitResult;
         this.yaw = mc.player.getYRot();
         this.pitch = mc.player.getXRot();
         this.turned = true;
         if (this.sprint.value) {
            Act.dashNow();
         }

         Vec3 p = Act.closest(t.getBoundingBox().deflate(0.1));
         float[] a = Rot.angles(p);
         mc.player.setYRot(this.yaw + Rot.notched(Mth.wrapDegrees(a[0] - this.yaw)));
         mc.player.setXRot(Compat.clamp(this.pitch + Rot.notched(a[1] - this.pitch), -90.0F, 90.0F));
         if (this.stay.get() > 0.0) {
            Rot.glide(this.yaw, this.pitch);
         }

         mc.hitResult = new EntityHitResult(t, p);
         this.left = this.stay.i();
         this.home = 0;
      }

      private void back() {
         this.turned = false;
         if (mc.player != null) {
            float y = mc.player.getYRot();
            float p = mc.player.getXRot();
            mc.player.setYRot(this.yaw);
            mc.player.setXRot(this.pitch);
            if (this.stay.get() > 0.0) {
               Rot.glide(y, p);
            }

            mc.player.yRotO = this.yaw;
            mc.player.xRotO = this.pitch;
         }
      }

      /** Der Schlag-Tick ist vorbei, der Server hat den Blick auf den Gegner bekommen: kurz bleiben, dann zurückdrehen. */
      @Override
      public void onTick() {
         if (this.due != null) {
            this.strike();
            return;
         }

         if (!this.turned) {
            return;
         }

         if (this.stay.i() == 0) {
            this.back();
         } else if (this.left-- <= 0) {
            if (++this.home > 12 || Math.abs(Mth.wrapDegrees(this.yaw - mc.player.getYRot())) < 1.0F) {
               this.turned = false;
            } else {
               Rot.look(() -> Rot.far(this.yaw, this.pitch), this.speed.get(), 0.0, 40, Math.max(1, 5 - this.home));
            }
         }
      }

      private void strike() {
         LivingEntity t = this.due;
         if (!t.isAlive() || Act.distance(t) > this.range.get() || mc.gui.screen() != null) {
            this.due = null;
         } else if (this.run() || --this.wait <= 0) {
            this.due = null;
            this.aim(t);
            Act.attack(t);
            after();
         }
      }

      @Override
      public void onDisable() {
         this.due = null;
         if (this.turned) {
            this.back();
         }
      }
   }

   public static class LungeSwap extends Pvp.Macro {
      private final Setting.Mode after;
      private final Setting.Num backDelay;
      private final Setting.Num jumpDelay;
      private final Setting.Num cooldown;
      private final Setting.Num food;
      private final Setting.Num pause;
      private final Setting.Num autoMin;
      private final Setting.Num autoMax;
      private final Setting.Num autoFov;
      private final Setting.Num autoPause;
      private final Setting.Num speed;
      private final Setting.Bool jump;
      private final Setting.Bool needLunge;
      private final Setting.Bool air;
      private final Setting.Bool auto;
      private final Setting.Bool aim;
      private final Targets targets;
      private final Setting.Key toEnemy;
      private final Setting.Num toMax;
      private boolean toWas;
      private LivingEntity goal;
      private int wait;

      public LungeSwap() {
         super("Lunge Swap", 82, "Nimmt kurz den Speer, springt mit Lunge nach vorne und wechselt zurück.");
         this.toEnemy = this.bind("Taste: Lunge zum Gegner", -1).tip("Dreht dich zum Gegner und macht den Lunge genau zu ihm hin");
         this.toMax = this.num("Gegner höchstens entfernt", 12.0, 3.0, 20.0, 0.5, "Blöcke").when(() -> !this.toEnemy.none());
         this.header("Ablauf");
         this.cooldown = this.num("Vorher laden bis", 100.0, 0.0, 100.0, 1.0, "%").tip("Die Ladung deiner jetzigen Waffe gilt auch für den Speer");
         this.jump = this.bool("Dabei springen", true);
         this.jumpDelay = this.num("Speer nach dem Absprung", 1.0, 0.0, 10.0, 1.0, "Ticks").when(() -> this.jump.value);
         this.after = this.mode("Danach in die Hand", 0, "Vorheriges Item", "Streitkolben", "Schwert", "Speer behalten");
         this.backDelay = this.num("Zurück nach", 2.0, 0.0, 20.0, 1.0, "Ticks")
            .<Setting>lv(1.0, 0.0)
            .<Setting>tip("0 = noch im selben Tick")
            .when(() -> !this.after.is(3));
         this.pause = this.num("Pause bis zum nächsten", 10.0, 0.0, 100.0, 1.0, "Ticks").lv(4.0, 0.0);
         this.header("Bedingungen");
         this.needLunge = this.bool("Nur Speere mit Lunge", true);
         this.food = this.num("Mindestens", 7.0, 0.0, 20.0, 1.0, "Hunger").tip("Lunge kostet Hunger");
         this.air = this.bool("Auch in der Luft", true);
         this.header("Automatisch");
         this.auto = this.bool("Von selbst zum Gegner", false);
         this.autoMin = this.num("Ab Abstand", 4.0, 1.0, 20.0, 0.5, "Blöcke").when(() -> this.auto.value);
         this.autoMax = this.num("Bis Abstand", 9.0, 2.0, 30.0, 0.5, "Blöcke").when(() -> this.auto.value);
         this.autoFov = this.num("Sichtfeld", 40.0, 5.0, 360.0, 5.0, "°").when(() -> this.auto.value);
         this.autoPause = this.num("Pause dazwischen", 40.0, 5.0, 200.0, 5.0, "Ticks").when(() -> this.auto.value);
         this.aim = this.bool("Gegner anvisieren", false);
         this.speed = this.num("Dreh-Tempo", 400.0, 30.0, 1800.0, 10.0, "°/s").<Setting>lv(900.0, 1800.0).when(() -> this.aim.value);
         this.targets = new Targets(this, false);
      }

      private int find() {
         int var1 = -1;
         int var2 = -1;

         for (int var3 = 0; var3 < 9; var3++) {
            ItemStack var4 = Inv.get(var3);
            int var5 = Inv.enchant(var4, Enchantments.LUNGE);
            if (Pvp.spear(var4) && (var5 > 0 || !this.needLunge.value) && var5 > var2) {
               var2 = var5;
               var1 = var3;
            }
         }

         return var1;
      }

      @Override
      public boolean needsKey() {
         return super.needsKey() && this.toEnemy.none();
      }

      /** Dorthin schauen, damit der Lunge beim Gegner endet: wo er gleich ist, und gegen meinen eigenen Schwung zur Seite. */
      private Vec3 aimAt(LivingEntity e) {
         Vec3 eye = mc.player.getEyePosition();
         int level = Math.max(1, Inv.enchant(Inv.get(Math.max(0, this.find())), Enchantments.LUNGE));
         double push = 0.458 * level;
         Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
         double far = Math.sqrt(to.x * to.x + to.z * to.z);
         double ticks = Math.min(10.0, far / Math.max(0.4, push * 0.8));
         to = to.add((e.getX() - e.xo) * ticks, 0.0, (e.getZ() - e.zo) * ticks);
         far = Math.sqrt(to.x * to.x + to.z * to.z);
         if (far < 0.5) {
            return eye.add(to);
         }

         double ux = to.x / far;
         double uz = to.z / far;
         Vec3 v = mc.player.getDeltaMovement();
         double side = Math.max(-0.5, Math.min(0.5, (v.x * -uz + v.z * ux) / push));
         double ahead = Math.sqrt(1.0 - side * side);
         return eye.add((ux * ahead + uz * side) * far, to.y, (uz * ahead - ux * side) * far);
      }

      @Override
      protected void idle() {
         if (this.wait > 0) {
            this.wait--;
         }

         boolean down = this.toEnemy.down();
         if (down && !this.toWas && !this.seq.running() && mc.gui.screen() == null) {
            LivingEntity e = Pvp.nearest(this.targets, this.toMax.get(), 360.0, 0, false);
            if (e == null) {
               this.fail("Kein Gegner in Lunge-Reichweite");
            } else {
               this.goal = e;
               this.fire();
            }
         }

         this.toWas = down;
         if (this.auto.value && this.wait <= 0 && !this.seq.running() && mc.gui.screen() == null) {
            LivingEntity var1 = Pvp.nearest(this.targets, this.autoMax.get(), this.autoFov.get(), 0, false);
            if (var1 != null && Act.distance(var1) >= this.autoMin.get()) {
               this.fire();
               if (this.seq.running()) {
                  this.wait = Math.max(this.wait, this.autoPause.i());
               }
            }
         }
      }

      @Override
      protected void fire() {
         LivingEntity to = this.goal;
         this.goal = null;
         if (this.wait <= 0 && mc.gui.screen() == null && (this.air.value || mc.player.onGround())) {
            int var1 = this.find();
            if (var1 < 0) {
               this.fail(this.needLunge.value ? "Kein Speer mit Lunge in der Hotbar" : "Kein Speer in der Hotbar");
            } else if (mc.player.getFoodData().getFoodLevel() < this.food.get()) {
               this.fail("Zu wenig Hunger für Lunge");
            } else {
               this.old = Inv.selected();
               boolean var2 = this.jump.value && mc.player.onGround();
               this.wait = Human.around(this.pause.i());
               this.seq
                  .start(40, () -> {
                     if (!this.after.is(3)) {
                        int var1x = this.after.is(1) ? Inv.hotbar(Items.MACE) : (this.after.is(2) ? Inv.hotbar(var0 -> var0.is(ItemTags.SWORDS)) : this.old);
                        Inv.select(var1x < 0 ? this.old : var1x);
                     }
                  })
                  .then(
                     0,
                     () -> {
                        if (to != null) {
                           if (!to.isAlive()) {
                              this.seq.cancel();
                              return false;
                           }

                           Rot.look(() -> this.aimAt(to), Math.max(900.0, this.speed.get()), 0.0, 24);
                           if (Rot.angleTo(this.aimAt(to)) > 3.0) {
                              return false;
                           }
                        } else if (this.aim.value) {
                           LivingEntity var1x = Pvp.nearest(this.targets, this.autoMax.get(), 360.0, 0, false);
                           if (var1x != null) {
                              Rot.look(
                                 () -> Rot.body(var1x),
                                 this.speed.get(),
                                 0.0,
                                 20,
                                 Math.max(
                                    0.0, (this.cooldown.get() / 100.0 - methodclient.util.Pace.charge(false)) * mc.player.getCurrentItemAttackStrengthDelay()
                                 )
                              );
                              if (Rot.angleTo(Rot.body(var1x)) > 6.0) {
                                 return false;
                              }
                           }
                        }

                        return Pvp.charge() >= this.cooldown.get();
                     }
                  )
                  .run(0, () -> {
                     if (var2) {
                        mc.player.jumpFromGround();
                     }
                  })
                  .then(var2 ? this.jumpDelay.i() : 0, () -> {
                     int var1x = this.find();
                     if (var1x < 0) {
                        this.seq.cancel();
                        return false;
                     }

                     Inv.select(var1x);
                     // Sofort im selben Tick: einen Tick später wäre die Ladung durch den Wechsel weg und der Speer gesperrt
                     if (Inv.selected() == var1x && !Inv.clicked()) {
                        ItemStack var2x = Inv.get(var1x);
                        PiercingWeapon var3 = var2x.get(DataComponents.PIERCING_WEAPON);
                        if (var3 == null) {
                           this.seq.cancel();
                           return false;
                        }

                        if (mc.player.cannotAttackWithItem(var2x, 0)) {
                           return false;
                        }

                        Pvp.sync();
//#if >=26.3
                        mc.gameMode.piercingAttack(var2x.getAttackAnimation(), var3);
//#else
                        mc.gameMode.piercingAttack(var3);
                        mc.player.swing(InteractionHand.MAIN_HAND);
//#endif
                        Movement.Velocity.boost = 12;
                        return true;
                     } else {
                        return false;
                     }
                  })
                  .run(this.after.is(3) ? 0 : this.backDelay.i(), () -> {});
            }
         }
      }
   }

   public static class MaceDamage extends Module {
      private final Setting.Num height = this.num("Fallhöhe", 5.0, 1.6, 22.0, 0.1, "Blöcke")
         .<Setting>lv(12.0, 22.0)
         .tip("Geht der Schlag daneben, bekommst du selbst diesen Fallschaden");
      private final Setting.Num cooldown = this.num("Angriffs-Ladung", 0.0, 0.0, 100.0, 1.0, "%")
         .tip("Der Fall-Schaden vom Streitkolben hängt nicht von der Ladung ab");
      private final Setting.Bool players;
      private final Setting.Bool free = this.bool("Platz über mir prüfen", true).tip("Senkt die Höhe, wenn über dir Blöcke sind");
      private final Setting.Bool real = this.bool("Nur wenn ich nicht selbst falle", true);
      /** Wie weit über mir ich in den nächsten Ticks angeblich bin. */
      private final java.util.ArrayDeque<Double> hops = new java.util.ArrayDeque<>();
      private Entity prey;
      private double up;

      public MaceDamage() {
         super("Mace Damage", Category.MACRO, false, "Streitkolben macht Schaden, als wärst du aus großer Höhe gefallen.");
         this.players = this.bool("Nur gegen Spieler", false);
      }

      @Override
      public String info() {
         return this.height.text();
      }

      @Override
      public void onDisable() {
         this.hops.clear();
         this.prey = null;
      }

      private boolean fits(Entity e) {
         return e instanceof LivingEntity l
            && (!this.players.value || e instanceof Player)
            && Pvp.mace(Inv.get(Inv.selected()))
            && !l.isBlocking()
            && !(Pvp.charge() < this.cooldown.get())
            && (!this.real.value || !(mc.player.fallDistance > 1.5))
            && !mc.player.isFallFlying()
            && !mc.player.isPassenger();
      }

      private double room() {
         double h = this.height.get();

         while (this.free.value && h > 1.6 && !mc.level.noCollision(mc.player, mc.player.getBoundingBox().expandTowards(0.0, h, 0.0))) {
            h -= 0.5;
         }

         return h < 1.6 ? 0.0 : h;
      }

//#if >=26.3
      private static Pvp.MaceDamage on() {
         Pvp.MaceDamage m = Modules.get(Pvp.MaceDamage.class);
         return m != null && !m.hops.isEmpty() ? m : null;
      }

      /** Der Server nimmt nur noch eine Position pro Tick und wirft einen sonst raus. Darum geht es hier Tick für Tick hoch und wieder runter. */
      public static double lift() {
         Pvp.MaceDamage m = on();
         return m == null ? 0.0 : m.hops.peek();
      }

      public static boolean flying() {
         return on() != null;
      }

      /** Die Position für diesen Tick ist raus. */
      public static void sent() {
         Pvp.MaceDamage m = on();
         if (m != null) {
            m.up = m.hops.poll();
         }
      }

      /** true: Dieser Schlag kommt erst gleich, wenn ich für den Server gefallen bin. */
      public static boolean later(Entity e) {
         Pvp.MaceDamage m = Modules.get(Pvp.MaceDamage.class);
         if (m == null || !m.active()) {
            return false;
         }

         if (m.prey != null) {
            return true;
         }

         double h = m.fits(e) ? m.room() : 0.0;
         if (h <= 0.0) {
            return false;
         }

         // Mehr als zehn Blöcke auf einmal nimmt er auch nicht
         int n = (int)Math.ceil(h / 9.8);

         for (int i = 1; i <= n; i++) {
            m.hops.add(h * i / n);
         }

         for (int i = n - 1; i >= 0; i--) {
            m.hops.add(h * i / n);
         }

         m.prey = e;
         return true;
      }

      @Override
      public void onTick() {
         if (this.prey != null && this.hops.isEmpty()) {
            Entity e = this.prey;
            this.prey = null;
            if (e.isAlive() && !e.isRemoved() && e.level() == mc.level && Act.distance(e) <= mc.player.entityInteractionRange() + 1.0) {
               Act.attackNow(e);
            }
         }
      }
//#else
      private void send(double var1) {
         mc.getConnection().send(new Pos(mc.player.getX(), mc.player.getY() + var1, mc.player.getZ(), false, mc.player.horizontalCollision));
      }

      @Override
      public void onAttack(Entity var1) {
         double h = this.fits(var1) ? this.room() : 0.0;
         if (h > 0.0) {
            for (int var5 = 1; var5 < Math.ceil(h * h / 100.0); var5++) {
               this.send(0.0);
            }

            this.send(h);
            this.send(0.0);
         }
      }
//#endif
   }

   public static class MaceSwap extends Module {
      private final Setting.Mode when;
      private final Setting.Mode pick;
      private final Setting.Mode from;
      private final Setting.Num fall;
      private final Setting.Num armor;
      private final Setting.Bool shield;
      private final Setting.Bool players;
      private final Setting.Bool early;
      private int old = -1;
      private int timer;

      public MaceSwap() {
         super("Mace Swap", Category.MACRO, false, "Nimmt genau beim Schlagen den Streitkolben.");
         this.when = this.mode("Wann", 0, "Nur beim Fallen", "Bei jedem Schlag");
         this.fall = this.num("Ab Fallhöhe", 1.6, 1.5, 30.0, 0.1, "Blöcke").when(() -> this.when.is(0));
         this.armor = this.num("Nur ab Rüstung", 0.0, 0.0, 20.0, 1.0, "Punkte").<Setting>when(() -> this.when.is(1)).tip("Breach lohnt sich nur gegen Rüstung");
         this.pick = this.mode("Welcher Streitkolben", 0, "Meister Schaden", "Breach zuerst", "Dichte zuerst", "Erster in der Hotbar");
         this.from = this.mode("Nur wenn ich halte", 0, "Egal", "Schwert", "Axt", "Schwert oder Axt");
         this.shield = this.bool("Nicht gegen Schilde", true);
         this.players = this.bool("Nur gegen Spieler", false);
         this.early = this.bool("Beim Fallen schon vorher nehmen", true)
            .<Setting>when(() -> this.when.is(0))
            .tip("Sonst wartet der Schlag einen Tick auf den Wechsel und du bist vielleicht schon gelandet");
      }

      @Override
      public String info() {
         return this.when.is(0) ? "Fallen" : "";
      }

      private void early() {
         if (this.early.value
            && this.when.is(0)
            && Pvp.busy <= 0
            && !mc.player.onGround()
            && !mc.player.isFallFlying()
            && mc.player.getDeltaMovement().y < 0.0
            && !(mc.player.fallDistance < this.fall.get())
            && mc.gui.screen() == null) {
            double var1 = mc.player.entityInteractionRange() + mc.player.getDeltaMovement().length() * 2.0 + 0.3;

            for (Entity var4 : mc.level.entitiesForRendering()) {
               if (var4 instanceof LivingEntity var5
                  && var4 != mc.player
                  && var5.isAlive()
                  && (!this.players.value || var4 instanceof Player)
                  && Seen.real(var4)
                  && (!this.shield.value || !var5.isBlocking())
                  && Act.distance(var4) <= var1
                  && Rot.angleTo(Rot.body(var4)) < 25.0) {
                  int var6 = Pvp.bestMace(var5, this.pick.value);
                  if (var6 >= 0 && var6 != Inv.selected()) {
                     if (this.old < 0) {
                        this.old = Inv.selected();
                     }

                     Inv.select(var6);
                  }

                  if (this.old >= 0) {
                     this.timer = Math.max(this.timer, 4);
                  }
                  break;
               }
            }
         }
      }

      @Override
      public void onAttack(Entity var1) {
         if (Pvp.busy <= 0
            && var1 instanceof LivingEntity var2
            && (!this.players.value || var1 instanceof Player)
            && (!this.shield.value || !var2.isBlocking())
            && (this.when.is(0) ? !(mc.player.fallDistance < this.fall.get()) && !mc.player.onGround() : !(var2.getArmorValue() < this.armor.get()))) {
            ItemStack var3 = mc.player.getMainHandItem();
            boolean var4 = var3.is(ItemTags.SWORDS);
            boolean var5 = var3.is(ItemTags.AXES);
            if ((!this.from.is(1) || var4) && (!this.from.is(2) || var5) && (!this.from.is(3) || var4 || var5)) {
               int var6 = Pvp.bestMace(var2, this.pick.value);
               if (var6 >= 0 && var6 != Inv.selected()) {
                  if (this.old < 0) {
                     this.old = Inv.selected();
                  }

                  Inv.select(var6);
                  this.timer = 2;
               }
            }
         }
      }

      private void restore() {
         this.old = -1;
      }

      @Override
      public void afterAttack(Entity var1) {
         if (this.old >= 0 && this.timer == 0) {
            this.restore();
         }
      }

      @Override
      public void onTick() {
         if (this.old >= 0 && --this.timer <= 0) {
            this.restore();
         }

         this.early();
      }

      @Override
      public void onDisable() {
         if (this.old >= 0) {
            this.restore();
         }
      }
   }

   private abstract static class Macro extends Module {
      protected final Setting.Key macro;
      protected final Setting.Bool repeat;
      protected final Seq seq = new Seq();
      protected int old = -1;
      private boolean was;

      protected Macro(String var1, int var2, String var3) {
         super(var1, Category.MACRO, false, var3);
         this.macro = this.bind("Makro-Taste", var2);
         this.repeat = this.bool("Wiederholen solange gehalten", false);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      protected abstract void fire();

      protected void idle() {
      }

      @Override
      public void onDisable() {
         this.seq.cancel();
      }

      @Override
      public void onTick() {
         boolean var1 = this.macro.down();
         if (var1 && !this.seq.running() && (!this.was || this.repeat.value)) {
            this.fire();
         }

         this.was = var1;
         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            this.seq.tick();
         }

         this.idle();
      }

      protected boolean fail(String var1) {
         Notify.push(this.name, var1, -998308);
         return false;
      }
   }

   public static class NoDelay extends Module {
      private final Setting.Bool miss = this.bool("Keine Pause nach Fehlschlag", true);
      private final Setting.Bool jump;
      private final Setting.Num missTicks = this.num("Restliche Pause", 4.0, 0.0, 10.0, 1.0, "Ticks")
         .<Setting>lv(1.0, 0.0)
         .<Setting>when(() -> this.miss.value)
         .tip("Vanilla sind 10 Ticks");

      public NoDelay() {
         super("No Delay", Category.MACRO, false, "Keine Zwangspause nach Schlägen ins Leere und zwischen Sprüngen.");
         this.jump = this.bool("Keine Sprung-Pause", true);
      }

      @Override
      public void onTick() {
         MinecraftClientAccessor var1 = (MinecraftClientAccessor)mc;
         if (this.miss.value && var1.method$attackCooldown() > this.missTicks.i()) {
            var1.method$setAttackCooldown(this.missTicks.i());
         }

         if (this.jump.value) {
            ((LivingEntityAccessor)mc.player).method$setJumpCooldown(0);
         }
      }
   }

   public static class QuickItems extends Module {
      private final Setting.Key pearl;
      private final Setting.Key wind;
      private final Setting.Key rocket;
      private final Setting.Key own;
      private final Setting.Listing items;
      private final Setting.Num before;
      private final Setting.Num lift;
      private final Setting.Bool inventory;
      private final Seq seq = new Seq();
      private final boolean[] was = new boolean[4];
      private int old;
      private int taken = -1;

      public QuickItems() {
         super("Quick Items", Category.MACRO, false, "Benutzt Perlen, Windkugeln und mehr mit einer eigenen Taste.");
         this.pearl = this.bind("Enderperle", -1);
         this.wind = this.bind("Windkugel", -1);
         this.rocket = this.bind("Feuerwerksrakete", -1);
         this.own = this.bind("Eigene Items", -1);
         this.items = this.list("Eigene Items", Setting.Kind.ITEM, "minecraft:experience_bottle");
         this.header("Ablauf");
         this.before = this.num("Pause vor dem Benutzen", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
         this.inventory = this.bool("Auch aus dem Inventar holen", false);
         this.lift = this.num("Perle höher werfen", 0.0, 0.0, 45.0, 1.0, "°");
      }

      @Override
      public boolean needsKey() {
         return this.pearl.none() && this.wind.none() && this.rocket.none() && this.own.none();
      }

      @Override
      public void onTick() {
         Setting.Key[] var1 = new Setting.Key[]{this.pearl, this.wind, this.rocket, this.own};

         for (int var2 = 0; var2 < 4; var2++) {
            boolean var3 = var1[var2].down();
            if (var3 && !this.was[var2] && !this.seq.running()) {
               this.use(
                  var2 == 0
                     ? var0 -> var0.is(Items.ENDER_PEARL)
                     : (
                        var2 == 1
                           ? var0 -> var0.is(Items.WIND_CHARGE)
                           : (var2 == 2 ? var0 -> var0.is(Items.FIREWORK_ROCKET) : var1x -> !var1x.isEmpty() && this.items.has(var1x.getItem()))
                     ),
                  var2 == 0 ? this.lift.f() : 0.0F
               );
            }

            this.was[var2] = var3;
         }

         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            this.seq.tick();
         }
      }

      private void use(Predicate<ItemStack> var1, float var2) {
         this.old = Inv.selected();
         this.taken = -1;
         int var3 = Inv.hotbar(var1);
         if (var3 < 0 && this.inventory.value && Inv.ownInventory()) {
            for (int var4 = 9; var4 < 36; var4++) {
               if (var1.test(Inv.get(var4))) {
                  this.taken = var4;
                  var3 = this.old;
                  Inv.toHotbar(var4, this.old);
                  break;
               }
            }
         }

         if (var3 < 0) {
            Notify.push(this.name, "Item nicht in der Hotbar", -998308);
         } else {
            int var7 = var3;
            if (!Pvp.onGcd(Inv.get(var7))) {
               float var5 = mc.player.getYRot();
               float var6 = mc.player.getXRot();
               this.seq.start(40, () -> {
                  if (this.taken >= 0 && Inv.ownInventory()) {
                     Inv.toHotbar(this.taken, this.old);
                  }

               }).run(0, () -> Inv.select(var7)).then(0, () -> {
                  if (var2 <= 0.0F) {
                     return true;
                  }

                  Rot.look(() -> Rot.far(var5, var6 - var2), 1500.0, 0.0, 20);
                  return Math.abs(mc.player.getXRot() - (var6 - var2)) < 3.0F || var6 - var2 < -89.0F;
               }).run(this.before.i(), () -> Act.useItem(InteractionHand.MAIN_HAND)).run(2, () -> {});
            }
         }
      }

      @Override
      public void onDisable() {
         this.seq.cancel();
      }
   }

   public static class Reach extends Module {
      private final Setting.Num entity;
      private final Setting.Num block;

      public Reach() {
         super("Reach", Category.COMBAT, false, "Vergrößert deine Reichweite beim Schlagen und Bauen.");
         this.words = "Range Reichweite";
         this.entity = this.num("Schlagen", 3.0, 3.0, 6.0, 0.05, "Blöcke").<Setting.Num>van(3.0).<Setting>lv(3.5, 6.0).tip("Vanilla sind 3 Blöcke");
         this.block = this.num("Bauen und abbauen", 4.5, 4.5, 6.0, 0.05, "Blöcke").<Setting.Num>van(4.5).<Setting>lv(5.0, 6.0).tip("Vanilla sind 4,5 Blöcke");
      }

      @Override
      public String info() {
         return this.entity.text();
      }

      public static double entity(double var0) {
         Pvp.Reach var2 = Modules.get(Pvp.Reach.class);
         return var2 != null && var2.active() ? Math.max(var0, var2.entity.get()) : var0;
      }

      public static double block(double var0) {
         Pvp.Reach var2 = Modules.get(Pvp.Reach.class);
         return var2 != null && var2.active() ? Math.max(var0, var2.block.get()) : var0;
      }
   }

   public static class StunSlam extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Num fall;
      private final Setting.Num delay;
      private final Setting.Num range;
      private final Setting.Mode then;
      private final Setting.Bool falling;
      private final Setting.Bool players;
      private final Setting.Bool auto;
      private final Setting.Bool turn;
      private final Setting.Bool steer;
      private boolean steering;
      /** Diese Richtung ist gedrückt, seit wann, und so lange bleibt sie es mindestens. */
      private float pressing;
      private long pressed0;
      private int hold;
      private static final double FLICK = 45.0;
      private static final int AHEAD = 14;
      private static final int BRACE = 22;
      /** So viele Ticks Fallen rechnet das Hinlenken voraus. */
      private static final int DEEP = 80;
      private static final int IDLE = 0;
      private static final int AXE = 1;
      private static final int SLAM = 2;
      /** Nach einem Totem hat er noch ein halbes Herz und vier gelbe. */
      private static final float POPPED = 9.0F;
      /** Um so viel muss der Schaden mindestens reichen, damit ein Totem sicher platzt. */
      private static final float SURE = 0.4F;
      private static final int BACK = 3;
      private LivingEntity target;
      private int state;
      private int timer;
      private int old = -1;
      private int armed;
      private int stabs;
      private boolean stabbed;
      /** Schaden vom Speer vor der Rüstung. Vom Streitkolben zählt danach nur, was er mehr macht. 0: kein Speer vorher. */
      private float first;
      /** Schreibt zum Testen jeden Tick mit, was für und gegen den Speer spricht. */
      private static final boolean LOG = Boolean.getBoolean("methodclient.slamtrace");
      /** So viel muss der Streitkolben danach nach der Rüstung noch schaffen, damit ein Totem platzt. */
      private float need;
      private boolean pressed;
      private double vy;
      private double peak = Double.NaN;
      private final Setting.Bool spear;
      private final Setting.Bool back;
      private final Setting.Num backWait;
      private int toSpear;

      public StunSlam() {
         super("Stun Slam", Category.MACRO, false, "Schlägt im Fallen mit dem Streitkolben zu. Hält der Gegner einen Schild hoch, kommt vorher die Axt.");
         this.words = "Auto Smash Mace Streitkolben Axt Schild";
         this.auto = this.bool("Von selbst zuschlagen", true).tip("Beim Fallen schlägt es von selbst zu, du musst nicht klicken");
         this.turn = this.bool("Zum Gegner drehen", true).when(() -> this.auto.value);
         this.steer = this.bool("Im Fallen zu ihm lenken", true).when(() -> this.auto.value)
            .tip("Läuft er unter dir weg, drückt der Client im Fallen die Tasten zu ihm hin. Sobald du selbst eine Bewegungstaste drückst, lenkst nur du");
         this.falling = this.bool("Nur beim Fallen", true);
         this.fall = this.num("Ab Fallhöhe", 1.6, 0.0, 30.0, 0.1, "Blöcke").when(() -> this.falling.value);
         this.delay = this.num("Pause dazwischen", 1.0, 1.0, 10.0, 1.0, "Ticks")
            .tip("Aus großer Höhe automatisch kürzer, wenn der zweite Schlag sonst zu spät käme");
         this.then = this.mode("Zweiter Schlag mit", 0, "Streitkolben", "Schwert", "Vorherige Waffe");
         this.range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(3.0).lv(3.0, 6.0);
         this.spear = this.bool("Speer in der Hand: erst Speer, dann Streitkolben", true)
            .tip("Nur wenn beide ein Totem kosten, also ein echter D-Tap. Reicht dein Tempo für den Speer noch nicht, schlägt gleich der Streitkolben zu, sonst nähme ihm der Speer nur Schaden weg");
         this.back = this.bool("Danach zurück auf den Speer", false).tip("Nach dem Schlag mit dem Streitkolben kommt der Speer wieder in die Hand");
         this.backWait = this.num("Zurück auf den Speer nach", 4.0, 1.0, 40.0, 1.0, "Ticks").when(() -> this.back.value);
         this.players = this.bool("Nur gegen Spieler", false);
      }

      @Override
      public void onDisable() {
         this.toSpear = 0;
         if (mc.player != null) {
            this.end();
            this.drift(0.0, 0.0, true);
         }
      }

      /**
       * Lenkt im Fallen so, dass ich dicht neben ihm herunterkomme. Nicht genau über ihm: Fliege ich über seinen Kopf hinweg, dreht er sich
       * in einem Tick ganz herum. Dann trifft die Axt von hinten, der Schild bleibt oben und fängt den Streitkolben ab.
       */
      private void steer() {
         double x = 0.0, z = 0.0;
         boolean own = Press.held(mc.options.keyUp) || Press.held(mc.options.keyDown) || Press.held(mc.options.keyLeft) || Press.held(mc.options.keyRight);
         if (this.auto.value && this.steer.value && !own && !Pvp.wings() && mc.gui.screen() == null && !mc.player.onGround() && !mc.player.isFallFlying() && mc.player.getDeltaMovement().y < 0.0) {
            // Mein Weg ohne Tasten, bis ich irgendwo aufkomme
            Vec3 v = mc.player.getDeltaMovement();
            AABB box = mc.player.getBoundingBox();
            Vec3[] way = new Vec3[DEEP];
            int n = 0;

            for (Vec3 p = mc.player.position(); n < DEEP; box = box.move(v), v = new Vec3(v.x * 0.91, (v.y - 0.08) * 0.98, v.z * 0.91)) {
               way[n++] = p;
               p = p.add(v);
               if (!mc.level.noCollision(mc.player, box.expandTowards(v))) {
                  break;
               }
            }

            double best = Double.MAX_VALUE;

            for (Entity o : mc.level.entitiesForRendering()) {
               if (!(o instanceof LivingEntity e) || !this.ok(e) || e.getY() > mc.player.getY() || Math.hypot(e.getX() - way[n - 1].x, e.getZ() - way[n - 1].z) > 12.0) {
                  continue;
               }

               int k = 0;

               while (k < n - 1 && way[k].y > e.getY() + 2.0) k++;

               if (way[k].y > e.getY() + 4.0 || this.fallen() + mc.player.getY() - way[k].y < this.fall.get() || this.weapon(e) < 0) {
                  continue;
               }

               Vec3 at = Spots.now(e, k);
               double a = at.x - way[k].x, b = at.z - way[k].z, off = Math.hypot(a, b);
               // So weit kann ich bis dahin noch zur Seite kommen
               double most = 0.218 * Math.max(0.0, k - 10.1 * (1.0 - Math.pow(0.91, k))) + this.range.get() - 0.5;
               if (off < best && off <= most) {
                  best = off;
                  // Zu weit weg: hin. Zu nah an der Mitte: weiter nach außen, auf der Seite, auf der ich ohnehin ankomme
                  int go = off > (this.steering ? 1.2 : 1.6) ? 1 : off < (this.steering ? 1.0 : 0.7) ? -1 : 0;
                  if (off < 0.08) {
                     // Genau in der Mitte: vor ihn
                     a = Math.sin(Math.toRadians(e.getYHeadRot()));
                     b = -Math.cos(Math.toRadians(e.getYHeadRot()));
                     off = 1.0;
                  }

                  x = go * a / off;
                  z = go * b / off;
               }
            }
         }

         this.drift(x, z, own || mc.player.onGround() || mc.gui.screen() != null);
      }

      /** Drückt die Bewegungstasten in diese Richtung. 0, 0 lässt sie los. */
      private void drift(double x, double z, boolean calm) {
         boolean on = x != 0.0 || z != 0.0;
         if (!on && !this.steering) {
            return;
         }

         float want = on ? Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-x, z)) - Rot.soon()) : 0.0F;
         if (!calm && mc.player != null) {
            // Eine Hand tippt nicht jeden Tick andere Tasten: Was gedrückt ist, bleibt ein paar Ticks und bei kleinen Abweichungen auch länger
            boolean same = on && this.steering && Math.abs(Mth.wrapDegrees(want - this.pressing)) < 36.0F;
            if (same || on == this.steering && !on || Inv.now() - this.pressed0 < this.hold) {
               return;
            }
         }

         if (on != this.steering || on) {
            this.pressed0 = Inv.now();
            this.hold = 3 + java.util.concurrent.ThreadLocalRandom.current().nextInt(3);
         }

         this.steering = on;
         float a = on ? 45.0F * Math.round(want / 45.0F) : 0.0F, b = Math.abs(a);
         this.pressing = a;
         Press.set(mc.options.keyUp, on && b < 67.5F);
         Press.set(mc.options.keyDown, on && b > 112.5F);
         Press.set(mc.options.keyRight, on && a > 22.5F && a < 157.5F);
         Press.set(mc.options.keyLeft, on && a < -22.5F && a > -157.5F);
      }

      /** Zählt nach dem Schlag mit dem Streitkolben herunter, dann kommt der Speer zurück. Wer selbst wechselt, behält sein Item. */
      private void spearBack() {
         if (this.toSpear > 0 && --this.toSpear == 0 && this.back.value && Pvp.mace(Inv.get(Inv.selected()))) {
            int slot = Inv.hotbar(Pvp::spear);
            if (slot >= 0) {
               Inv.select(slot);
            }
         }
      }

      private void maced() {
         if (this.back.value && Pvp.mace(Inv.get(Inv.selected()))) {
            this.toSpear = this.backWait.i() + 1;
         }
      }

      private static int axe() {
         return Inv.hotbar(x -> x.is(ItemTags.AXES));
      }

      /** Der Streitkolben, der nach dem Speer noch am meisten macht. least: So viel muss es mindestens sein. -1: keiner. */
      private int second(LivingEntity e, float stab, double fallen, float least) {
         int slot = -1;

         for (int i = 0; i < 9; i++) {
            if (Pvp.mace(Inv.get(i))) {
               float d = Dmg.soak((float)Spear.mace(Inv.get(i), fallen) - stab, e, Inv.get(i));
               if (d >= least) {
                  least = d + 0.01F;
                  slot = i;
               }
            }
         }

         return slot;
      }

      private int weapon(LivingEntity e) {
         int mace = this.first > 0.0F ? this.second(e, this.first, this.fallen(), 0.01F) : -1;
         return mace >= 0 ? mace : this.then.is(0) ? Pvp.bestMace(e, 0) : (this.then.is(1) ? Inv.hotbar(x -> x.is(ItemTags.SWORDS)) : (this.old >= 0 ? this.old : Inv.selected()));
      }

      private void remember() {
         if (this.old < 0) {
            this.old = Inv.selected();
         }
      }

      /** Rechnet den Fall voraus: {in wie vielen Ticks der erste Schlag geht, in wie vielen der letzte}. Beides -1: gar nicht. */
      private int[] plan(LivingEntity e) {
         Fall f = this.slam(e, this.falling.value ? this.least() : -1.0);
         return new int[]{f.first(), f.last()};
      }

      /** So tief muss ich gefallen sein. Nach einem Treffer mit dem Streitkolben mindestens so weit, dass er wieder richtig zuschlägt. */
      private double least() {
         return Double.isNaN(this.peak) ? this.fall.get() : Math.max(1.5, this.fall.get());
      }

      /** So tief bin ich gefallen. Ein Treffer mit dem Streitkolben fängt den Fall auf, danach zählt nur noch, was ich neu falle. */
      private double fallen() {
         return Double.isNaN(this.peak) ? mc.player.fallDistance : Math.min(mc.player.fallDistance, this.peak - mc.player.getY());
      }

      /** Wann er in der Luft in Reichweite ist, egal wie tief ich bis dahin gefallen bin. */
      private Fall reach(LivingEntity e) {
         return this.slam(e, this.falling.value ? 0.0 : -1.0);
      }

      /** least: nötige Fallhöhe, unter 0 auch am Boden. */
      private Fall slam(LivingEntity e, double least) {
         boolean ground = mc.player.onGround();
         return this.fall(e, (k, eye, step, his, move, fallen) -> Human.dist(eye, his) <= this.range.get() && (least < 0.0 || !ground && fallen >= least) ? 1.0 : 0.0);
      }

      /** Der angelegte Speer trifft von selbst, sobald der Gegner genau vor mir ist. from: Davor macht er noch keinen Schaden. */
      private Fall stab(LivingEntity e, ItemStack s, int from) {
         return this.fall(e, (k, eye, step, his, move, fallen) -> {
            if (k < from) {
               return 0.0;
            }

            // Den Blick von jetzt kennt der Server schon, und im nächsten Tick gilt für links und rechts noch der von jetzt
            AABB b = both(e, k);
            Vec3 look = k == 0 ? Rot.head() : dip(e, k, eye, b, k == 1 ? Rot.sent() : yaw(eye, b)), way = walk(e, k);
            return look != null && Spear.reaches(eye, look, step, b, s) ? Spear.charge(s, step.subtract(way).dot(k == 0 ? Rot.look() : look) - (k == 0 || way.lengthSqr() < 1.0E-4 ? 0.005 : 0.03)) : 0.0;
         });
      }

      /** Sein Weg in diesem Tick, so wie ihn der Server kennt. Von einem Bot ohne eigenes Spiel weiß er nichts und rechnet, als stünde er. */
      private static Vec3 walk(LivingEntity e, int k) {
         return e instanceof Player && !Spots.human(e) ? Vec3.ZERO : there(e, k).getCenter().subtract(there(e, k - 1).getCenter());
      }

      /** Hoch und runter für diesen Tick: am liebsten so, dass es auch trifft, wenn er jetzt stehen bleibt oder umdreht. Der Speer trifft auch noch knapp neben ihm. */
      private static Vec3 dip(LivingEntity e, int k, Vec3 eye, AABB his, float yaw) {
         AABB now = there(e, 0);
         Vec3 v = k > 0 && k < 4 && now.inflate(-0.06).intersects(his) ? tilt(eye, now.intersect(his), yaw) : null;
         v = v == null ? tilt(eye, his, yaw) : v;
         return v == null ? tilt(eye, his.inflate(0.1), yaw) : v;
      }

      /** Der Speer trifft erst am Ende vom Server-Tick. Bis dahin ist ein Bot sicher einen Schritt weiter und ein Spieler vielleicht: hier ist er so oder so. */
      private static AABB both(LivingEntity e, int k) {
         AABB a = there(e, k), b = there(e, k + 1);
         return a.intersects(b) ? a.intersect(b) : b;
      }

      /** Wo ihn der Server hat, wenn dort ankommt, was ich in k Ticks abschicke. Mein Bildschirm zeigt ihn etwas später. */
      private static AABB there(LivingEntity e, int k) {
         methodclient.util.Flight f = Spots.ahead(e, k);
         return new AABB(f.x - f.half, f.y, f.z - f.half, f.x + f.half, f.y + f.tall, f.z + f.half);
      }

      private static int left(ItemStack s) {
         boolean using = mc.player.isUsingItem() && mc.player.getUseItem() == s;
         return Math.max(0, Spear.delay(s) + 1 - (using ? mc.player.getTicksUsingItem() : 0));
      }

      /** Ein Stück innen auf der Seite, die mir am nächsten ist: Dann trifft der Blick auch, wenn er oder ich ein wenig woanders ist. */
      private static Vec3 spot(Vec3 eye, AABB his) {
         AABB b = his.inflate(-0.18);
         return b.contains(eye) ? b.getCenter() : new Vec3(Compat.clamp(eye.x, b.minX, b.maxX), Compat.clamp(eye.y, b.minY, b.maxY), Compat.clamp(eye.z, b.minZ, b.maxZ));
      }

      private static float yaw(Vec3 eye, AABB his) {
         Vec3 d = spot(eye, his).subtract(eye);
         // Fast genau über ihm dreht jeder kleine Schritt den Blick weit herum, dabei schaue ich nur nach unten
         return Math.hypot(d.x, d.z) < 0.05 ? mc.player.getYRot() : (float)Math.toDegrees(Math.atan2(-d.x, d.z));
      }

      /** Links und rechts steht fest: Wie weit muss ich nach unten schauen, damit er genau davor ist? null: so geht der Blick an ihm vorbei. */
      private static Vec3 tilt(Vec3 eye, AABB his, float yaw) {
         AABB b = his.inflate(-0.02);
         double a = Math.toRadians(yaw), x = -Math.sin(a), z = Math.cos(a), from = 0.0, to = 9.0;

         for (int i = 0; i < 2; i++) {
            double d = i == 0 ? x : z, o = i == 0 ? eye.x : eye.z, lo = i == 0 ? b.minX : b.minZ, hi = i == 0 ? b.maxX : b.maxZ;
            if (Math.abs(d) < 1.0E-6) {
               if (o < lo || o > hi) {
                  return null;
               }
            } else {
               from = Math.max(from, Math.min((lo - o) / d, (hi - o) / d));
               to = Math.min(to, Math.max((lo - o) / d, (hi - o) / d));
            }
         }

         if (from > to) {
            return null;
         }

         double off = Math.min((from + to) / 2.0, from + 0.18), down = Compat.clamp(eye.y, b.minY + 0.16, b.maxY - 0.16) - eye.y;
         return new Vec3(x * off, down, z * off).normalize();
      }

      /** first/last: Ticks bis zum ersten und letzten möglichen Schlag. fallen: Fallhöhe beim letzten. raw: was reach beim ersten ergab. */
      private record Fall(int first, int last, double fallen, double raw) {
      }

      private interface Reach {
         /** Was der Schlag in k Ticks macht. 0: geht da nicht. step und move: mein Weg und seiner in diesem Tick. */
         double at(int k, Vec3 eye, Vec3 step, AABB his, Vec3 move, double fallen);
      }

      /** Der Speer muss schon eine Weile angelegt sein, darum schaut er weiter voraus. */
      private int ahead() {
         return this.spear.value && Pvp.spear(mc.player.getMainHandItem()) ? BRACE : AHEAD;
      }

      private Fall fall(LivingEntity e, Reach reach) {
         Vec3 v = mc.player.getDeltaMovement();
         Vec3 eye = mc.player.getEyePosition();
         AABB box = mc.player.getBoundingBox();
         boolean ground = mc.player.onGround();
         double fallen = this.fallen();
         double pull = mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING) ? 0.01 : 0.08;
         int first = -1;
         int last = -1;
         double deep = 0.0;
         double raw = 0.0;
         Vec3 step = Spear.step();
         Vec3 was = Human.box(e, 0).getCenter().scale(2.0).subtract(Human.box(e, 1).getCenter());

         for (int k = 0, most = this.ahead(); k <= most; k++) {
            AABB his = Human.box(e, k);
            double d = reach.at(k, eye, step, his, his.getCenter().subtract(was), fallen);
            if (d > 0.0) {
               raw = first < 0 ? d : raw;
               first = first < 0 ? k : first;
               last = k;
               deep = fallen;
            } else if (first >= 0) {
               break;
            }

            if (!ground) {
               if (!mc.level.noCollision(mc.player, box.expandTowards(v))) {
                  break;
               }

               box = box.move(v);
               eye = eye.add(v);
               fallen += Math.max(0.0, -v.y);
               step = v;
               v = new Vec3(v.x * 0.91, (v.y - pull) * 0.98, v.z * 0.91);
            }

            was = his.getCenter();
         }

         return new Fall(first, last, deep, raw);
      }

      /**
       * Speer in der Hand, kein Schild oben: erst der angelegte Speer, dann der Streitkolben. Der Speer nimmt dem Streitkolben Schaden weg,
       * darum nur, wenn so ein Totem mehr platzt als mit dem Streitkolben allein. false: tut es nicht oder passt nicht mehr.
       */
      private boolean spear(LivingEntity e) {
         ItemStack s = mc.player.getMainHandItem();
         if (!this.spear.value || !this.falling.value || !this.then.is(0) || !Pvp.spear(s) || Dmg.raised(e, 2) >= 0 || methodclient.util.Eat.on()) {
            return false;
         }

         boolean using = mc.player.isUsingItem() && mc.player.getUseItem() == s;
         Fall stab = this.stab(e, s, left(s));
         Fall slam = this.slam(e, this.least());
         // Weit weg stimmt der Schaden nur ungefähr. Anlegen kostet nichts, entschieden wird erst kurz vorher
         boolean far = stab.first() > 1;
         float raw = (float)stab.raw(), hp = Dmg.health(e), poke = Dmg.soak(raw + (far ? 3.0F : 0.0F), e, s), sure = far ? 0.0F : SURE;
         int alone = this.second(e, 0.0F, slam.fallen(), hp) >= 0 ? 1 : 0, both = 0;
         if (stab.first() >= 0 && slam.last() > stab.first()) {
            if (poke >= hp + sure * 0.1F) {
               both = Dmg.holdsTotem(e) && this.second(e, raw, slam.fallen(), POPPED + sure) >= 0 ? 2 : 1;
            } else if (this.second(e, raw, slam.fallen(), hp - poke + sure) >= 0) {
               both = 1;
            }
         }

         if (LOG) {
            System.out.println(String.format(java.util.Locale.ROOT, "[SLAM] Speer in %d bis %d, Streitkolben in %d bis %d, roh %.1f, macht %.1f von %.1f, danach %.1f, angelegt seit %d: allein %d, beide %d, sicher %d, er %.2f %.2f dann %.2f %.2f", stab.first(), stab.last(), slam.first(), slam.last(), raw, poke, hp,
               slam.fallen(), using ? mc.player.getTicksUsingItem() : -1, alone, both, this.stabs, there(e, 0).getCenter().x, there(e, 0).getCenter().z, there(e, 1).getCenter().x, there(e, 1).getCenter().z));
         }

         // Einmal angelegt bleibt er es bis kurz vorher, auch wenn es zwischendurch knapp aussieht: Neu anlegen dauert zu lange
         if (both <= alone && !(using && this.pressed && slam.first() > (stab.first() >= 0 ? 3 : 5) && stab.first() != 0 && stab.first() != 1)) {
            this.stabs = 0;
            return false;
         }

         this.remember();
         this.armed = 3;
         Pvp.busy = Math.max(Pvp.busy, 2);
         if (!using) {
            this.pressed |= !mc.options.keyUse.isDown();
            Press.hold(mc.options.keyUse, true);
            Act.useItem(InteractionHand.MAIN_HAND);
         }

         // Jetzt sticht der Server im nächsten Tick zu. Bleibt genug Zeit, einen Tick länger warten, damit es sicher ist
         this.stabs = stab.first() == 0 ? this.stabs + 1 : 0;
         if (this.stabs >= (slam.last() >= 2 && stab.last() > 0 ? 2 : 1)) {
            this.stabs = 0;
            this.target = e;
            this.state = SLAM;
            this.timer = Math.max(1, slam.first());
            this.stabbed = true;
            this.first = raw;
            this.need = SURE + (both == 2 ? POPPED : hp - poke);
         } else if (stab.first() > 2 || !this.face(e)) {
            this.look(e, Math.max(1, stab.first() - 3));
         }

         return true;
      }

      /** Der Speer trifft nur, was im selben Tick genau vor mir ist: Liegt der Blick für den nächsten Tick daneben, springt er hin. false: Drehen ist aus. */
      private boolean face(LivingEntity e) {
         if (!this.auto.value || !this.turn.value) {
            return false;
         }

         Vec3 v = mc.player.getDeltaMovement(), one = mc.player.getEyePosition().add(v), two = one.add(v.x * 0.91, (v.y - 0.08) * 0.98, v.z * 0.91);
         AABB his = both(e, 1);
         Vec3 d = dip(e, 1, one, his, Rot.sent());
         if (d == null) {
            // In diese Richtung geht es an ihm vorbei: so nah wie möglich
            Vec3 to = spot(one, his).subtract(one), way = Vec3.directionFromRotation(0.0F, Rot.sent());
            d = way.scale(Math.max(0.0, to.x * way.x + to.z * way.z)).add(0.0, to.y, 0.0);
         }

         // Hoch und runter gilt schon im nächsten Tick, links und rechts erst im übernächsten
         Rot.snap(yaw(two, both(e, 2)), (float)-Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
         return true;
      }

      private void letGo() {
         if (this.pressed) {
            Press.hold(mc.options.keyUse, false);
         }

         this.pressed = false;
      }

      /** Wohin der Blick jetzt schon muss, damit das Fadenkreuz in k Ticks auf dem Gegner liegt. */
      private Vec3 aim(LivingEntity e, int k) {
         AABB b = Human.box(e, k).inflate(-0.12).move(way(k).scale(-1.0));
         return b.contains(mc.player.getEyePosition()) ? b.getCenter() : Act.closest(b);
      }

      /** So weit komme ich in den nächsten k Ticks, im Fallen höchstens bis zum Boden. */
      private static Vec3 way(int k) {
         if (mc.player.onGround()) {
            Vec3 s = Act.step();
            return new Vec3(s.x * k, 0.0, s.z * k);
         }

         Vec3 v = mc.player.getDeltaMovement(), all = Vec3.ZERO;
         AABB box = mc.player.getBoundingBox();
         double pull = mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING) ? 0.01 : 0.08;

         for (int i = 0; i < k; i++) {
            Vec3 s = Entity.collideBoundingBox(mc.player, v, box, mc.level, java.util.List.of());
            all = all.add(s);
            if (s.y != v.y) {
               break;
            }

            box = box.move(s);
            v = new Vec3(v.x * 0.91, (v.y - pull) * 0.98, v.z * 0.91);
         }

         return all;
      }

      private void look(LivingEntity e, int k) {
         if (this.auto.value && this.turn.value) {
            // Gedreht wird erst nach dem Schritt aus diesem Tick, also schon von dort aus
            Vec3 to = this.aim(e, k).add(way(1));
            Rot.look(() -> e.isAlive() ? to : null, 1100.0, 0.3, 14, k);
         }
      }

      /** Sitzt das Fadenkreuz? Beim letzten möglichen Tick geht der Blick notfalls sofort hin, das Bild gleitet nach. */
      private boolean aimed(LivingEntity e, boolean now) {
         if (Act.aimsAt(e, this.range.get() + 0.2, false)) {
            return true;
         }

         Vec3 to = this.aim(e, 0);
         if (!now || !this.auto.value || !this.turn.value || Act.blockedLook(to)) {
            return false;
         }

         float[] a = Rot.angles(to);
         if (Rot.angleTo(to) > FLICK) {
            // So weit dreht keine Hand in einem Tick
            return false;
         }

         Rot.snap(a[0], a[1]);
         return true;
      }

      @Override
      public void onAttack(Entity var1) {
         if (this.state == IDLE
            && var1 instanceof LivingEntity e
            && (!this.players.value || var1 instanceof Player)
            && !Pvp.wings()
            && Dmg.raised(e, 0) >= 0
            && (!this.falling.value || !mc.player.onGround() && !(this.fallen() < this.least()))) {
            int axe = axe();
            if (axe >= 0 && this.weapon(e) >= 0) {
               this.remember();
               Inv.select(axe);
               this.target = e;
               this.state = AXE;
               this.timer = 4;
               Pvp.busy = 3;
            }
         }
      }

      @Override
      public void afterAttack(Entity e) {
         if (this.state == AXE && e == this.target) {
            int left = this.plan(this.target)[1];
            this.state = SLAM;
            this.timer = Math.min(this.delay.i() + Human.extra(left - this.delay.i() - 1), Math.max(0, left));
            Pvp.busy = Math.max(Pvp.busy, this.timer + 2);
            if (this.timer > 0) {
               // Schon jetzt wechseln, dann geht der zweite Schlag gleich im nächsten Tick
               Inv.select(this.weapon(this.target));
               this.look(this.target, 1);
            } else {
               this.slam(true);
            }
         }
      }

      private void slam(boolean now) {
         LivingEntity e = this.target;
         this.stabbed = false;
         this.letGo();
         int slot = this.weapon(e);
         this.first = 0.0F;
         this.target = null;
         this.state = BACK;
         this.timer = 3;
         if (slot >= 0 && e.isAlive() && Act.distance(e) <= this.range.get()) {
            this.aimed(e, true);
            if (now) {
               Inv.selectNow(slot);
               Act.attackNow(e);
            } else {
               Inv.select(slot);
               Act.attack(e);
            }

            this.maced();
         }
      }

      private void end() {
         this.letGo();
         this.old = -1;
         this.armed = 0;
         this.stabs = 0;
         this.stabbed = false;
         this.first = 0.0F;
         this.target = null;
         this.state = IDLE;
      }

      /** Merkt sich, wo mich ein Treffer mit dem Streitkolben aufgefangen hat und wie hoch es danach wieder ging. */
      private void watch() {
         double y = mc.player.getY();
         double v = mc.player.getDeltaMovement().y;
         if (mc.player.onGround()) {
            this.peak = Double.NaN;
         } else if (this.vy < -0.3 && v > -0.15) {
            this.peak = y;
         }

         this.vy = v;
         this.peak = Math.max(this.peak, y);
      }

      @Override
      public void onTick() {
         this.watch();
         this.spearBack();
         this.steer();
         if (Pvp.wings()) {
            if (this.state != IDLE || this.armed > 0) {
               this.end();
            }
         } else if (this.state == AXE || this.state == BACK) {
            if (--this.timer <= 0) {
               this.end();
            }
         } else if (this.state == SLAM) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            int[] p = this.plan(this.target);
            boolean end = p[1] <= 0;
            if (this.stabbed && p[0] > 0) {
               // Erst jetzt wechseln: der Speer hat schon getroffen, der Streitkolben ist gleich in Reichweite
               this.letGo();
               Inv.select(this.weapon(this.target));
               this.timer = p[0];
               this.look(this.target, p[0]);
            } else if (end || --this.timer <= 0 && (this.first <= 0.0F || this.second(this.target, this.first, this.fallen(), this.need) >= 0)) {
               this.slam(end || Inv.changed() || Inv.selected() != this.weapon(this.target));
            } else {
               this.look(this.target, 1);
            }
         } else if (!this.auto.value || mc.gui.screen() != null || this.falling.value && (mc.player.onGround() || mc.player.getDeltaMovement().y >= 0.0) || !this.fly()) {
            if (this.armed > 0 && --this.armed == 0) {
               this.end();
            }
         }
      }

      /** Vor dem ersten Schlag: zielen, Waffe bereithalten, zuschlagen. false: niemand in Aussicht. */
      private boolean fly() {
         LivingEntity e = this.pick();
         if (e == null) {
            return false;
         }

         int[] p = this.plan(e);
         if (p[0] < 0) {
            return false;
         }

         if (this.spear(e)) {
            return true;
         }

         this.letGo();
         if (p[0] > AHEAD) {
            return false;
         }

         int up = Dmg.raised(e, p[0]);
         int axe = up >= 0 ? axe() : -1;
         int slot = axe >= 0 && this.weapon(e) >= 0 ? axe : Pvp.bestMace(e, 0);
         boolean stun = slot >= 0 && slot == axe;
         if (stun) {
            // Die Axt braucht keine Fallhöhe, nur der Streitkolben danach. So bleibt für ihn auch bei einem kurzen Fall noch ein Tick
            p[0] = Math.max(this.reach(e).first(), p[0] - this.delay.i());
         }

         this.look(e, Math.max(1, p[0]));
         if (slot < 0) {
            return true;
         }

         // Hältst du den Speer selbst angelegt, muss er weg sein, bevor er trifft
         ItemStack s = mc.player.getMainHandItem();
         int poke = Pvp.spear(s) && mc.player.isUsingItem() && this.spear.value ? this.stab(e, s, left(s)).first() : -1;
         if ((p[0] <= 3 || poke >= 0 && poke <= 2) && slot != Inv.selected()) {
            this.remember();
            Inv.select(slot);
         }

         if (this.old >= 0) {
            this.armed = 3;
            Pvp.busy = Math.max(Pvp.busy, 2);
         }

         if (LOG && p[0] <= 3) {
            System.out.println(String.format(java.util.Locale.ROOT, "[SLAM] %d Schlag in %d bis %d, gefallen %.2f, Schild seit %d (benutzt %s %d, Verzögerung %d, vor ihm %s), %s, trifft %s, fehlt %.0f Grad", methodclient.util.Inv.now(), p[0], p[1], mc.player.fallDistance, up, e.isUsingItem(), e.getTicksUsingItem(),
               Spots.lag(), Dmg.front(e), stun ? "Axt" : "Streitkolben", Act.aimsAt(e, this.range.get() + 0.2, false), Rot.angleTo(this.aim(e, 0))));
         }

         if (p[0] == 0 && (up == -1 || up == 0) && p[1] > this.delay.i() && axe() >= 0) {
            // Er hebt den Schild gerade hoch, genau jetzt ist es auf der Kippe. Einen Tick später nimmt ihm die Axt den Schild sicher ab
            return true;
         }

         if (p[0] == 0) {
            // Mit Schild braucht es danach noch einen Tick für den zweiten Schlag
            boolean late = p[1] <= (stun ? this.delay.i() : 0);
            boolean ready = stun || this.falling.value || methodclient.util.Pace.charge(true) >= 0.9F;
            int slack = p[1] - (stun ? this.delay.i() : 0);
            // Gleich ist sein Schild oben: jetzt oder gar nicht
            if (ready && this.aimed(e, late) && this.gate.go(!stun && up > -99 ? Math.min(slack, -up - 1) : slack)) {
               this.remember();
               this.target = e;
               if (stun) {
                  this.state = AXE;
                  this.timer = 4;
                  if (p[1] <= 1) {
                     Inv.selectNow(slot);
                     Act.attackNow(e);
                  } else {
                     Act.attack(e);
                  }
               } else {
                  this.target = null;
                  this.state = BACK;
                  this.timer = 3;
                  if (p[1] == 0) {
                     Inv.selectNow(slot);
                     Act.attackNow(e);
                  } else {
                     Act.attack(e);
                  }

                  this.maced();
               }
            }
         }

         return true;
      }

      private LivingEntity pick() {
         if (mc.hitResult instanceof EntityHitResult var1 && var1.getEntity() instanceof LivingEntity var2 && this.ok(var2)) {
            return var2;
         }

         LivingEntity best = null;
         double near = Double.MAX_VALUE;
         double far = this.range.get() + 1.0 + (this.falling.value ? mc.player.getDeltaMovement().length() * this.ahead() + 8.0 : 0.0);

         for (Entity x : mc.level.entitiesForRendering()) {
            if (x instanceof LivingEntity e && this.ok(e) && Act.distance(e) < far) {
               int k = this.plan(e)[0];
               double w = k < 0 ? Double.MAX_VALUE : k * 100.0 + Act.distance(e);
               if (w < near) {
                  near = w;
                  best = e;
               }
            }
         }

         return best;
      }

      private boolean ok(LivingEntity var1) {
         return var1 != mc.player && var1.isAlive() && Targets.foe(var1) && (!this.players.value || var1 instanceof Player);
      }
   }

   public static class TntCart extends Pvp.Macro {
      private final Setting.Mode trigger = this.mode("Auslöser", 2, "Makro-Taste", "Beim Loslassen des Bogens", "Beides");
      private final Setting.Mode weapon = this.mode("Zünden mit", 0, "Bogen mit Flamme", "Armbrust und Feuerzeug");
      private final Setting.Mode where;
      private final Setting.Num charge;
      private final Setting.Num minCharge;
      private final Setting.Num carts;
      private final Setting.Num railDelay;
      private final Setting.Num cartDelay;
      private final Setting.Num fireDelay;
      private final Setting.Num shootDelay;
      private final Setting.Num maxSelf;
      private final Setting.Num range;
      private final Setting.Num speed;
      private final Setting.Bool guard;
      private final Setting.Bool flame = this.bool("Nur mit Flamme auf dem Bogen", true).when(() -> this.weapon.is(0));
      private final Targets targets;
      private BlockPos base;
      private boolean charging;
      private Supplier<Vec3> aim;

      public TntCart() {
         super("TNT Cart", 66, "Schiene, TNT-Lore und Brandpfeil in einem Zug: die Lore explodiert sofort.");
         this.where = this.mode("Wohin", 0, "Block im Fadenkreuz", "Unter den Gegner").when(() -> !this.trigger.is(1));
         this.range = this.num("Gegner-Reichweite", 4.5, 1.0, 8.0, 0.5, "Blöcke").<Setting.Num>van(4.5).when(() -> this.where.is(1));
         this.carts = this.num("Loren auf einmal", 1.0, 1.0, 5.0, 1.0, "").lv(2.0, 5.0);
         this.header("Zeiten");
         this.charge = this.num("Bogen spannen", 10.0, 3.0, 20.0, 1.0, "Ticks")
            .<Setting>lv(6.0, 4.0)
            .<Setting>when(() -> this.weapon.is(0))
            .tip("20 = volle Kraft, mehr Tempo macht mehr Schaden");
         this.minCharge = this.num("Auslösen ab Spannung", 5.0, 3.0, 20.0, 1.0, "Ticks").when(() -> this.weapon.is(0) && !this.trigger.is(0));
         this.railDelay = this.num("Schiene setzen nach", 0.0, 0.0, 10.0, 1.0, "Ticks");
         this.cartDelay = this.num("Lore setzen nach", 0.0, 0.0, 10.0, 1.0, "Ticks");
         this.fireDelay = this.num("Feuer legen nach", 1.0, 0.0, 10.0, 1.0, "Ticks").<Setting>lv(0.0, 0.0).when(() -> this.weapon.is(1));
         this.shootDelay = this.num("Schießen nach", 1.0, 0.0, 10.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).when(() -> this.weapon.is(1));
         this.speed = this.num("Dreh-Tempo", 600.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1200.0, 1800.0).when(() -> this.where.is(1) || this.weapon.is(1));
         this.header("Sicherheit");
         this.guard = this.bool("Eigenen Schaden begrenzen", true);
         this.maxSelf = this.num("Höchst-Schaden an mir", 14.0, 1.0, 40.0, 1.0, "").when(() -> this.guard.value);
         this.targets = new Targets(this, true);
      }

      @Override
      public boolean needsKey() {
         return super.needsKey() && this.trigger.is(0);
      }

      private boolean bow(ItemStack var1) {
         return var1.is(Items.BOW) && (!this.flame.value || Inv.enchant(var1, Enchantments.FLAME) > 0);
      }

      private int rail() {
         return Inv.hotbar(var0 -> var0.is(ItemTags.RAILS));
      }

      private Vec3 spot() {
         return Vec3.atCenterOf(this.base).add(0.0, 0.7, 0.0);
      }

      private boolean choose(boolean var1) {
         this.base = null;
         if (var1) {
            LivingEntity var2 = Pvp.nearest(this.targets, this.range.get(), 360.0, 1, false);
            if (var2 == null) {
               return false;
            }

            BlockPos var3 = var2.blockPosition().below();

            for (int var4 = 0; var4 < 3 && Act.state(var3).getCollisionShape(mc.level, var3).isEmpty(); var4++) {
               var3 = var3.below();
            }

            this.base = var3;
         } else {
            if (!(mc.hitResult instanceof BlockHitResult var5) || var5.getType() != Type.BLOCK) {
               return false;
            }

            this.base = var5.getBlockPos();
            if (!Act.state(this.base).is(BlockTags.RAILS) && !Act.state(this.base).canBeReplaced()) {
               if (var5.getDirection() != Direction.UP) {
                  return false;
               }
            } else {
               this.base = this.base.below();
            }
         }

         BlockState var6 = Act.state(this.base.above());
         if (!var6.is(BlockTags.RAILS) && !var6.canBeReplaced() || this.spot().distanceTo(mc.player.getEyePosition()) > 5.0) {
            this.base = null;
            return false;
         } else if (this.guard.value && Dmg.explosion(mc.player, this.spot(), 5.5F) > this.maxSelf.get()) {
            this.base = null;
            return this.fail("Zu nah, würde dich zu stark treffen");
         } else if (this.rail() < 0 && !var6.is(BlockTags.RAILS)) {
            this.base = null;
            return this.fail("Keine Schiene in der Hotbar");
         } else if (Inv.hotbar(Items.TNT_MINECART) < 0) {
            this.base = null;
            return this.fail("Keine TNT-Lore in der Hotbar");
         } else {
            return true;
         }
      }

      private boolean placeRail() {
         if (Act.state(this.base.above()).is(BlockTags.RAILS)) {
            return true;
         } else {
            int var1 = this.rail();
            if (var1 < 0) {
               this.seq.cancel();
               return false;
            } else {
               Inv.select(var1);
               return this.click(Act.top(this.base));
            }
         }
      }

      /** Passt der Blick für diesen Klick noch nicht, schaut er kurz genau dorthin und danach wieder auf die Lore. */
      private boolean click(BlockHitResult h) {
         boolean did = Act.use(h, InteractionHand.MAIN_HAND);
         if (this.aim != null) {
            this.aim = !did && Act.turning() ? h::getLocation : this::spot;
         }

         return did;
      }

      private boolean placeCart() {
         int var1 = Inv.hotbar(Items.TNT_MINECART);
         if (var1 < 0) {
            return true;
         }

         Inv.select(var1);
         BlockPos var2 = this.base.above();
         return this.click(new BlockHitResult(Vec3.atCenterOf(var2).add(0.0, -0.4, 0.0), Direction.UP, var2, false));
      }

      private void end() {
         this.aim = null;
         if (this.charging) {
            this.charging = false;
            Press.hold(mc.options.keyUse, false);
         }

      }

      private void placing(Seq var1) {
         var1.then(this.railDelay.i(), this::placeRail);

         for (int var2 = 0; var2 < this.carts.i(); var2++) {
            var1.then(var2 == 0 ? this.cartDelay.i() : 0, this::placeCart);
         }
      }

      @Override
      public void onRelease(ItemStack var1, int var2) {
         if (!this.trigger.is(0)
            && !this.seq.running()
            && this.weapon.is(0)
            && this.bow(var1)
            && !(var2 < this.minCharge.get())
            && !(mc.player.getXRot() < 15.0F)
            && this.choose(false)) {
            this.old = Inv.selected();
            this.placing(this.seq.start(30, this::end));
            Pvp.busy = 3;
            this.seq.tick();
         }
      }

      @Override
      protected void fire() {
         if (!this.trigger.is(1) && mc.gui.screen() == null && this.choose(this.where.is(1))) {
            this.old = Inv.selected();
            boolean var1 = this.where.is(1) || this.weapon.is(1);
            if (var1) {
               this.aim = this::spot;
            }

            if (this.weapon.is(0)) {
               int var2 = Inv.hotbar(this::bow);
               if (var2 < 0) {
                  this.base = null;
                  this.fail(this.flame.value ? "Kein Bogen mit Flamme in der Hotbar" : "Kein Bogen in der Hotbar");
               } else {
                  this.seq.start(90, this::end).then(0, () -> !var1 || Rot.angleTo(this.spot()) < 5.0).run(0, () -> {
                     Inv.select(var2);
                     this.charging = true;
                     Press.hold(mc.options.keyUse, true);
                     Act.useItem(InteractionHand.MAIN_HAND);
                  }).then(this.charge.i(), () -> {
                     this.charging = false;
                     Press.hold(mc.options.keyUse, false);
                     mc.gameMode.releaseUsingItem(mc.player);
                     return true;
                  });
                  this.placing(this.seq);
               }
            } else {
               int var3 = Inv.hotbar(var0 -> var0.is(Items.CROSSBOW) && CrossbowItem.isCharged(var0));
               if (var3 < 0) {
                  this.base = null;
                  this.fail("Keine geladene Armbrust in der Hotbar");
               } else if (Inv.hotbar(Items.FLINT_AND_STEEL) < 0) {
                  this.base = null;
                  this.fail("Kein Feuerzeug in der Hotbar");
               } else {
                  this.placing(this.seq.start(60, this::end));
                  this.seq.then(this.fireDelay.i(), () -> {
                     Direction var1x = Direction.getApproximateNearest(mc.player.getX() - this.spot().x, 0.0, mc.player.getZ() - this.spot().z);
                     BlockPos var2x = this.base.relative(var1x);
                     if (Act.state(var2x.above()).isAir() && !Act.state(var2x).getCollisionShape(mc.level, var2x).isEmpty()) {
                        Inv.select(Inv.hotbar(Items.FLINT_AND_STEEL));
                        return this.click(Act.top(var2x)) || !Act.turning();
                     }

                     return true;
                  }).then(0, () -> Rot.angleTo(this.spot()) < 4.0).run(this.shootDelay.i(), () -> {
                     Inv.select(var3);
                     Act.useItem(InteractionHand.MAIN_HAND);
                  });
               }
            }
         }
      }

      @Override
      protected void idle() {
         if (this.seq.running()) {
            if (this.charging) {
               Press.hold(mc.options.keyUse, true);
            }

            if (this.aim != null && this.base != null) {
               Rot.look(this.aim, this.speed.get(), 0.0, 30);
            }
         }
      }

      @Override
      public void onWorldDraw(Draw var1) {
         if (this.seq.running() && this.base != null) {
            var1.box3d(new AABB(this.base.above()), 1.5F, -38339, 822045245);
         }
      }
   }

   public static class TrapMacro extends Pvp.Macro {
      private final Setting.Mode what = this.mode("Womit", 0, "Spinnennetz", "Lavaeimer", "Feuerzeug", "Pulverschnee");
      private final Setting.Mode where = this.mode("Wohin", 0, "Füße", "Kopf", "Füße und Kopf").when(() -> this.what.is(0));
      private final Setting.Num range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
      private final Setting.Num predict = this.num("Bewegung vorausahnen", 2.0, 0.0, 10.0, 1.0, "Ticks");
      private final Setting.Num delay;
      private final Setting.Num speed;
      private final Setting.Num pickDelay;
      private final Setting.Bool rotate;
      private final Setting.Bool pick;
      private final Setting.Bool skip = this.bool("Nicht wenn schon im Netz", true).when(() -> this.what.is(0));
      private final Targets targets;
      private Vec3 look;

      public TrapMacro() {
         super("Trap Makro", -1, "Setzt Spinnennetz, Lava oder Feuer direkt auf den Gegner.");
         this.header("Ablauf");
         this.delay = this.num("Pause vor dem Setzen", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).<Setting>lv(1.0, 0.0).tip("Eimer brauchen das immer");
         this.speed = this.num("Dreh-Tempo", 500.0, 60.0, 1800.0, 10.0, "°/s").lv(1100.0, 1800.0);
         this.pick = this.bool("Lava wieder aufheben", true).when(() -> this.what.is(1));
         this.pickDelay = this.num("Aufheben nach", 12.0, 2.0, 60.0, 1.0, "Ticks").when(() -> this.what.is(1) && this.pick.value);
         this.targets = new Targets(this, true);
      }

      private Item item() {
         return this.what.is(0) ? Items.COBWEB : (this.what.is(1) ? Items.LAVA_BUCKET : (this.what.is(2) ? Items.FLINT_AND_STEEL : Items.POWDER_SNOW_BUCKET));
      }

      @Override
      protected void fire() {
         if (mc.gui.screen() == null) {
            LivingEntity var1 = Pvp.nearest(this.targets, this.range.get(), 360.0, 0, false);
            if (var1 != null) {
               if (Inv.hotbar(this.item()) < 0) {
                  this.fail(this.what.text() + " fehlt in der Hotbar");
               } else {
                  Vec3 var2 = var1.position().subtract(var1.xo, var1.yo, var1.zo).scale(this.predict.get());
                  BlockPos var3 = BlockPos.containing(var1.getX() + var2.x, var1.getY() + 0.2, var1.getZ() + var2.z);
                  if (!this.what.is(0) || !this.skip.value || !Act.state(var3).is(Blocks.COBWEB)) {
                     boolean var4 = this.what.is(0) && this.where.is(1);
                     BlockPos var5 = var4 ? var3.above() : var3;
                     boolean var6 = this.rotate.value || this.what.is(1) || this.what.is(3);
                     this.old = Inv.selected();
                     this.look = var6 ? Act.near(var3, this.what.is(0) ? (var4 ? 0.6 : -0.4) : -0.5) : null;
                     this.seq.start(this.pickDelay.i() + 40, () -> {
                        this.look = null;
                     }).then(0, () -> this.look == null || Rot.angleTo(this.look) < 6.0).then(this.delay.i(), () -> this.put(var5));
                     if (this.what.is(0) && this.where.is(2)) {
                        this.seq.then(0, () -> this.put(var3.above()));
                     }

                     if (this.what.is(1) && this.pick.value) {
                        this.seq.then(this.pickDelay.i(), () -> {
                           if (!Act.state(var3).getFluidState().is(FluidTags.LAVA)) {
                              return true;
                           }

                           if (Rot.angleTo(this.look) > 6.0) {
                              return false;
                           }

                           Act.useItem(InteractionHand.MAIN_HAND);
                           return true;
                        });
                     }
                  }
               }
            }
         }
      }

      private boolean put(BlockPos var1) {
         int var2 = Inv.hotbar(this.item());
         if (var2 < 0) {
            this.seq.cancel();
            return false;
         }

         Inv.select(var2);
         if (this.what.is(1)) {
            Act.useItem(InteractionHand.MAIN_HAND);
            return true;
         }

         // Liegt das Fadenkreuz schon so, dass es passt, dann genau da. Sonst dorthin, wo ich es von Hand anklicken würde
         BlockHitResult h = !this.what.is(0) ? Act.top(var1.below()) : Act.aimed(var1, false) != null ? Act.aimed(var1, false) : Act.spot(var1);
         if (h == null || Act.use(h, InteractionHand.MAIN_HAND) || !Act.turning()) {
            return true;
         }

         if (this.look != null) {
            this.look = h.getLocation();
         }

         return false;
      }

      @Override
      protected void idle() {
         if (this.seq.running() && this.look != null) {
            Vec3 var1 = this.look;
            Rot.look(() -> var1, this.speed.get(), 0.0, 30);
         }
      }
   }

   public static class WTap extends Module {
      private final Setting.Mode how;
      private final Setting.Num delay;
      private final Setting.Num time;
      private final Setting.Bool players;
      private final Setting.Bool ground;
      private final Setting.Bool moving;
      private final Setting.Bool again;
      private int timer = -1;
      private int sprint;

      public WTap() {
         super("W-Tap", Category.MACRO, false, "Setzt den Sprint nach jedem Treffer zurück, damit jeder Schlag vollen Rückstoß hat.");
         this.how = this.mode("Art", 0, "W kurz loslassen", "S kurz antippen", "Nur Sprint neu starten");
         this.delay = this.num("Pause nach dem Treffer", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
         this.time = this.num("Dauer", 2.0, 1.0, 10.0, 1.0, "Ticks").<Setting>lv(1.0, 1.0).when(() -> !this.how.is(2));
         this.again = this.bool("Danach wieder sprinten", true);
         this.players = this.bool("Nur gegen Spieler", false);
         this.ground = this.bool("Nur am Boden", false);
         this.moving = this.bool("Nur beim Vorwärtslaufen", true);
      }

      @Override
      public void afterAttack(Entity var1) {
         if (var1 instanceof LivingEntity
            && (!this.players.value || var1 instanceof Player)
            && (!this.ground.value || mc.player.onGround())
            && (!this.moving.value || mc.options.keyUp.isDown())) {
            this.timer = this.delay.i() + Human.extra(1);
         }
      }

      @Override
      public void onTick() {
         if (this.sprint > 0 && this.again.value) {
            Press.hold(mc.options.keySprint, --this.sprint > 0);
         }

         if (this.timer >= 0 && this.timer-- <= 0) {
            switch (this.how.value) {
               case 0:
                  Movement.noForward = this.time.i();
                  break;
               case 1:
                  Movement.tapBack = this.time.i();
                  break;
               default:
                  // Aufhören meldet dieser Schritt, wieder loslaufen der übernächste. Beides auf einmal geht von Hand nicht
                  Act.jog();
            }

            this.sprint = this.time.i() + 4;
         }
      }
   }

   public static class WindJump extends Pvp.Macro {
      private final Setting.Num angle;
      private final Setting.Num throwDelay;
      private final Setting.Num backDelay;
      private final Setting.Num speed;
      private final Setting.Bool jump = this.bool("Dabei springen", true);
      private final Setting.Bool view;
      private final Setting.Mode after;
      private float oldPitch;
      private float oldYaw;
      private Supplier<Vec3> to;

      public WindJump() {
         super("Wind Jump", -1, "Springt mit einer Windkugel unter den Füßen hoch in die Luft.");
         this.angle = this.num("Blick nach unten", 88.0, 45.0, 90.0, 1.0, "°");
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").lv(1300.0, 1800.0);
         this.throwDelay = this.num("Werfen nach dem Absprung", 1.0, 0.0, 10.0, 1.0, "Ticks");
         this.backDelay = this.num("Blick zurückdrehen nach", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.view = this.bool("Blick zurückdrehen", true);
         this.after = this.mode("Danach in die Hand", 0, "Windkugel behalten", "Streitkolben");
      }

      @Override
      protected void fire() {
         if (mc.gui.screen() == null) {
            int var1 = Inv.hotbar(Items.WIND_CHARGE);
            if (var1 < 0) {
               this.fail("Keine Windkugel in der Hotbar");
            } else if (!Pvp.onGcd(Inv.get(var1))) {
               this.old = Inv.selected();
               this.oldYaw = mc.player.getYRot();
               this.oldPitch = mc.player.getXRot();
               this.to = () -> Rot.far(this.oldYaw, this.angle.f());
               this.seq.start(40, () -> {
                  this.to = null;
                  int var1x = this.after.is(1) ? Inv.hotbar(Items.MACE) : -1;
                  if (var1x >= 0) {
                     Inv.select(var1x);
                  }
               }).then(0, () -> {
                  Rot.look(this.to, this.speed.get(), 0.0, 35);
                  return mc.player.getXRot() > this.angle.get() - 4.0;
               }).run(0, () -> {
                  if (this.jump.value && mc.player.onGround()) {
                     mc.player.jumpFromGround();
                  }
               }).run(this.throwDelay.i(), () -> {
                  Inv.select(Inv.hotbar(Items.WIND_CHARGE));
                  Act.useItem(InteractionHand.MAIN_HAND);
                  Movement.Velocity.boost = 20;
               }).run(this.backDelay.i(), () -> {
                  if (this.view.value) {
                     this.to = () -> Rot.far(this.oldYaw, this.oldPitch);
                  }
               }).then(0, () -> !this.view.value || Math.abs(mc.player.getXRot() - this.oldPitch) < 3.0F);
            }
         }
      }

      @Override
      protected void idle() {
         if (this.seq.running() && this.to != null) {
            Rot.look(this.to, this.speed.get(), 0.0, 35);
         }
      }
   }
}
