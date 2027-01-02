package methodclient.modules;

import methodclient.util.Press;
import methodclient.util.Human;
import methodclient.util.Compat;
import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Notify;
import methodclient.core.Setting;
import methodclient.gui.HiddenInventory;
import methodclient.render.Draw;
import methodclient.util.Act;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Rot;
import methodclient.util.Targets;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Combat {
   private Combat() {
   }

   public static boolean weapon(ItemStack var0) {
      return var0.is(ItemTags.SWORDS) || var0.is(ItemTags.AXES) || var0.is(Items.MACE) || var0.is(Items.TRIDENT) || var0.is(ItemTags.SPEARS);
   }

   public static boolean critNow() {
      LocalPlayer var0 = Minecraft.getInstance().player;
      return var0 != null
         && var0.fallDistance > 0.0
         && !var0.onGround()
         && !var0.onClimbable()
         && !var0.isInWater()
         && !var0.hasEffect(MobEffects.BLINDNESS)
         && !var0.isPassenger();
   }

   static Vec3 nearLook(AABB var0) {
      Vec3 var1 = Minecraft.getInstance().player.getEyePosition();
      Vec3 var2 = Rot.look();
      double var3 = Math.max(0.5, var0.getCenter().subtract(var1).dot(var2));
      Vec3 var5 = var1.add(var2.scale(var3));
      return new Vec3(Compat.clamp(var5.x, var0.minX, var0.maxX), Compat.clamp(var5.y, var0.minY, var0.maxY), Compat.clamp(var5.z, var0.minZ, var0.maxZ));
   }

   static Vec3 aimPoint(Entity var0, int var1, float var2) {
      Vec3 var3 = var0.getPosition(var2).subtract(var0.position());
      AABB var4 = Combat.Hitboxes.grow(var0, var0.getBoundingBox()).move(var3);
      double var5 = var4.maxY - var4.minY;

      Vec3 any = Rot.body(var0, var4);

      return switch (var1) {
         case 0 -> nearLook(var4.inflate(-Math.min(0.15, var5 / 6.0)));
         case 1 -> new Vec3(any.x, var4.minY + var5 * 0.88, any.z);
         case 2 -> new Vec3(any.x, var4.minY + var5 * 0.6, any.z);
         default -> new Vec3(any.x, var4.minY + var5 * 0.15, any.z);
      };
   }

   public static class AimAssist extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.5, 1.0, 12.0, 0.1, "Blöcke");
      private final Setting.Num fov = this.num("Sichtfeld", 60.0, 5.0, 360.0, 5.0, "°").lv(120.0, 360.0);
      private final Setting.Num speed = this.num("Tempo", 120.0, 10.0, 1000.0, 10.0, "°/s").lv(300.0, 1000.0);
      private final Setting.Num smooth = this.num("Weichheit", 0.8, 0.0, 1.0, 0.05, "").lv(0.5, 0.0);
      private final Setting.Mode point = this.mode("Zielpunkt", 0, "Nächster Punkt", "Kopf", "Brust", "Füße");
      private final Setting.Bool click = this.bool("Nur bei gedrückter Maustaste", true);
      private final Setting.Bool weaponOnly = this.bool("Nur mit Waffe", true);
      private final Setting.Bool stop = this.bool("Aufhören wenn schon getroffen", true);
      private final Targets targets = new Targets(this, false);

      public AimAssist() {
         super("Aim Assist", Category.COMBAT, false, "Zieht dein Fadenkreuz sanft zum Gegner.");
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() == null
            && (!this.click.value || mc.options.keyAttack.isDown())
            && (!this.weaponOnly.value || Combat.weapon(mc.player.getMainHandItem()))) {
            Entity var1 = null;
            double var2 = this.fov.get() / 2.0;

            for (Entity var5 : mc.level.entitiesForRendering()) {
               if (this.targets.ok(var5) && !(Act.distance(var5) > this.range.get()) && mc.player.hasLineOfSight(var5)) {
                  double var6 = Rot.angleTo(var5.getBoundingBox().getCenter());
                  if (var6 <= var2) {
                     var2 = var6;
                     var1 = var5;
                  }
               }
            }

            if (var1 != null && (!this.stop.value || !Act.aimsAt(var1, this.range.get(), false))) {
               Entity var8 = var1;
               Rot.look(
                  () -> var8.isAlive() ? Combat.aimPoint(var8, this.point.value, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)) : null,
                  this.speed.get(),
                  this.smooth.get(),
                  1
               );
            }
         }
      }
   }

   public static class AutoArmor extends Module {
      private final Setting.Num delay = this.num("Pause pro Teil", 4.0, 0.0, 40.0, 1.0, "Ticks").lv(2.0, 0.0);
      private final Setting.Num minDurability;
      private final Setting.Bool onlyOpen = this.bool("Nur bei offenem Inventar", true).lv(1.0, 0.0);
      private final Setting.Bool keepElytra = this.bool("Elytra anlassen", true);
      private final Setting.Bool blast = this.bool("Explosionsschutz bevorzugen", false);
      private int timer;
      private static final EquipmentSlot[] SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

      public AutoArmor() {
         super("Auto Armor", Category.COMBAT, false, "Zieht immer die beste Rüstung an.");
         this.minDurability = this.num("Teile tauschen unter", 0.0, 0.0, 50.0, 1.0, "% Haltbarkeit").tip("0 = nie wegen Haltbarkeit tauschen");
      }

      private double score(ItemStack var1, EquipmentSlot var2) {
         Equippable var3 = var1.get(DataComponents.EQUIPPABLE);
         if (!var1.isEmpty() && var3 != null && var3.slot() == var2) {
            return this.minDurability.get() > 0.0 && Inv.durability(var1) * 100.0 < this.minDurability.get()
               ? 0.0
               : 1.0
                  + Inv.attribute(var1, var2, Attributes.ARMOR) * 10.0
                  + Inv.attribute(var1, var2, Attributes.ARMOR_TOUGHNESS) * 5.0
                  + Inv.enchant(var1, Enchantments.PROTECTION) * 4
                  + Inv.enchant(var1, Enchantments.BLAST_PROTECTION) * (this.blast.value ? 8 : 3);
         } else {
            return -1.0;
         }
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (Inv.ownInventory() && (!this.onlyOpen.value || mc.gui.screen() instanceof InventoryScreen)) {
            for (int var1 = 0; var1 < 4; var1++) {
               EquipmentSlot var2 = SLOTS[var1];
               ItemStack var3 = mc.player.getItemBySlot(var2);
               if ((!this.keepElytra.value || !var3.is(Items.ELYTRA)) && Inv.enchant(var3, Enchantments.BINDING_CURSE) <= 0) {
                  double var4 = this.score(var3, var2);
                  int var6 = -1;

                  for (int var7 = 0; var7 < 36; var7++) {
                     if (!Inv.get(var7).is(Items.ELYTRA) && Inv.enchant(Inv.get(var7), Enchantments.BINDING_CURSE) <= 0) {
                        double var8 = this.score(Inv.get(var7), var2);
                        if (var8 > var4 + 0.01 && Inv.attribute(Inv.get(var7), var2, Attributes.ARMOR) > 0.0) {
                           var4 = var8;
                           var6 = var7;
                        }
                     }
                  }

                  if (var6 >= 0) {
                     if (var3.isEmpty()) {
                        Inv.quickMove(var6);
                     } else {
                        Inv.swap(var6, 5 + var1);
                     }

                     this.timer = Human.around(this.delay.i());
                     return;
                  }
               }
            }
         }
      }
   }

   public static class AutoBow extends Module {
      private final Setting.Num charge = this.num("Ladezeit", 20.0, 3.0, 40.0, 1.0, "Ticks").tip("20 = volle Kraft");
      private final Setting.Bool again = this.bool("Nur solange Maustaste gedrückt", true);

      public AutoBow() {
         super("Auto Bow", Category.COMBAT, false, "Lässt den Bogen bei voller Ladung automatisch los.");
      }

      @Override
      public void onTick() {
         if (mc.player.isUsingItem()
            && mc.player.getUseItem().getItem() instanceof BowItem
            && mc.player.getTicksUsingItem() >= this.charge.i()
            && (!this.again.value || mc.options.keyUse.isDown())) {
            mc.gameMode.releaseUsingItem(mc.player);
         }
      }
   }

   public static class AutoHeal extends Module {
      private final Setting.Num health;
      private final Setting.Num hunger;
      private final Setting.Bool gapple;
      private final Setting.Bool egap;
      private final Setting.Bool food;
      private final Setting.Bool noFight;
      private boolean eating;
      private int old = -1;

      public AutoHeal() {
         super("Auto Heal", Category.COMBAT, false, "Isst Goldäpfel bei wenig Leben und normales Essen bei Hunger.");
         this.gapple = this.bool("Goldäpfel", true);
         this.egap = this.bool("Verzauberte Goldäpfel", true);
         this.health = this.num("Goldapfel unter", 12.0, 1.0, 36.0, 0.5, "Leben");
         this.food = this.bool("Normales Essen", true);
         this.hunger = this.num("Essen unter", 14.0, 1.0, 19.0, 1.0, "Hunger").when(() -> this.food.value);
         this.noFight = this.bool("Normales Essen nicht im Kampf", true).when(() -> this.food.value);
      }

      private int find() {
         if (Dmg.health(mc.player) < this.health.get()) {
            int var1 = this.egap.value ? Inv.hotbar(Items.ENCHANTED_GOLDEN_APPLE) : -1;
            if (var1 < 0 && this.gapple.value) {
               var1 = Inv.hotbar(Items.GOLDEN_APPLE);
            }

            if (var1 >= 0) {
               return var1;
            }
         }

         return this.food.value
               && mc.player.getFoodData().getFoodLevel() < this.hunger.get()
               && (!this.noFight.value || Modules.get(Combat.KillAura.class).target == null)
            ? Inv.hotbar(
               var0 -> var0.has(DataComponents.FOOD)
                  && !var0.is(Items.GOLDEN_APPLE)
                  && !var0.is(Items.ENCHANTED_GOLDEN_APPLE)
                  && !var0.is(Items.CHORUS_FRUIT)
                  && !var0.is(Items.ROTTEN_FLESH)
                  && !var0.is(Items.SPIDER_EYE)
                  && !var0.is(Items.POISONOUS_POTATO)
                  && !var0.is(Items.PUFFERFISH)
                  && !var0.is(Items.SUSPICIOUS_STEW)
            )
            : -1;
      }

      private void stop() {
         if (this.eating && mc.player != null) {
            methodclient.util.Eat.own = false;
            Press.hold(mc.options.keyUse, false);
            this.eating = false;
            this.old = -1;
         }
      }

      @Override
      public void onDisable() {
         this.stop();
      }

      @Override
      public void onTick() {
         int var1 = mc.gui.screen() == null ? this.find() : -1;
         if (var1 < 0) {
            // Den angefangenen Bissen noch fertig essen
            if (mc.gui.screen() != null || !methodclient.util.Eat.on()) {
               this.stop();
            }
         } else if (this.eating || !methodclient.util.Eat.on()) {
            if (!this.eating) {
               this.old = Inv.selected();
               this.eating = true;
            }

            Inv.select(var1);
            methodclient.util.Eat.own = true;
            Press.hold(mc.options.keyUse, true);
         }
      }
   }

   public static class AutoTotem extends Module {
      private final Setting.Mode mode = this.mode("Art", 1, "Sofort, ohne Inventar", "Inventar kurz öffnen").lv(1.0, 0.0);
      private final Setting.Mode when;
      private final Setting.Num health;
      private final Setting.Num openDelay = this.num("Pause vor dem Öffnen", 2.0, 0.0, 20.0, 1.0, "Ticks").<Setting>lv(0.0, 0.0).when(() -> this.mode.is(1));
      private final Setting.Num swapDelay = this.num("Pause vor dem Tauschen", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
      private final Setting.Num closeDelay = this.num("Pause vor dem Schließen", 1.0, 0.0, 20.0, 1.0, "Ticks")
         .<Setting>lv(0.0, 0.0)
         .when(() -> this.mode.is(1));
      private final Setting.Num hotbarSlot;
      private final Setting.Num crystalRange;
      private final Setting.Num pause;
      private final Setting.Bool freeze = this.bool("Dabei stehen bleiben", true)
         .<Setting>when(() -> this.mode.is(1))
         .tip("Wie beim echten Inventar: keine Bewegung solange es offen ist");
      private final Setting.Bool fall;
      private final Setting.Bool crystals;
      private final Setting.Bool anchors;
      private final Setting.Bool restore;
      private final Setting.Bool elytra;
      private final Setting.Bool openedOnly = this.bool("Nur wenn ich das Inventar selbst öffne", false).when(() -> this.mode.is(1));
      private final Setting.Bool popMsg;
      private int phase;
      private int timer;
      private int cool;
      private boolean openedByUs;
      private Item before;

      public AutoTotem() {
         super("Auto Totem", Category.COMBAT, false, "Hält immer ein Totem in der Nebenhand.");
         this.pause = this.num("Pause nach jedem Tausch", 2.0, 0.0, 40.0, 1.0, "Ticks");
         this.header("Wann");
         this.when = this.mode("Totem halten", 0, "Immer", "Nur bei Gefahr");
         this.health = this.num("Gefahr unter", 12.0, 1.0, 36.0, 0.5, "Leben").when(() -> this.when.is(1));
         this.fall = this.bool("Gefahr: tiefer Fall", true).when(() -> this.when.is(1));
         this.crystals = this.bool("Gefahr: Crystals in der Nähe", true).when(() -> this.when.is(1));
         this.anchors = this.bool("Tödliche Crystals erkennen", true).when(() -> this.when.is(1));
         this.crystalRange = this.num("Crystal-Abstand", 6.0, 1.0, 12.0, 0.5, "Blöcke").when(() -> this.when.is(1) && this.crystals.value);
         this.elytra = this.bool("Gefahr: Elytra-Flug", true).when(() -> this.when.is(1));
         this.restore = this.bool("Danach altes Item zurück", true).when(() -> this.when.is(1));
         this.header("Extra");
         this.hotbarSlot = this.num("Zweites Totem in Hotbar-Platz", 0.0, 0.0, 9.0, 1.0, "").zero("Aus");
         this.popMsg = this.bool("Restliche Totems melden", true);
      }

      @Override
      public String info() {
         return mc.player == null ? "" : String.valueOf(Inv.count(Items.TOTEM_OF_UNDYING));
      }

      @Override
      public void onTotemPop(LivingEntity var1) {
         if (this.popMsg.value && var1 == mc.player) {
            Notify.warn("Totem verbraucht", Lang.f("Noch %s übrig", Inv.count(Items.TOTEM_OF_UNDYING)));
         }
      }

      private boolean danger() {
         if (!this.when.is(0) && !(Dmg.health(mc.player) <= this.health.get())) {
            if (this.fall.value && mc.player.fallDistance > 4.0 && mc.player.fallDistance - 3.0 >= Dmg.health(mc.player) - 4.0F) {
               return true;
            }

            if (this.elytra.value && mc.player.isFallFlying()) {
               return true;
            }

            for (Entity var2 : mc.level.entitiesForRendering()) {
               if (var2 instanceof EndCrystal && !(mc.player.distanceTo(var2) > 12.0F)) {
                  if (this.crystals.value && mc.player.distanceTo(var2) <= this.crystalRange.get()) {
                     return true;
                  }

                  if (this.anchors.value && Dmg.explosion(mc.player, var2.position(), 6.0F) >= Dmg.health(mc.player)) {
                     return true;
                  }
               }
            }

            return false;
         } else {
            return true;
         }
      }

      private int[] wanted() {
         ItemStack var1 = mc.player.getOffhandItem();
         boolean var2 = this.danger();
         if (var2 && !var1.is(Items.TOTEM_OF_UNDYING)) {
            int var3 = Inv.anywhere(var0 -> var0.is(Items.TOTEM_OF_UNDYING));
            if (var3 >= 0) {
               return new int[]{var3, -1};
            }
         }

         if (!var2 && this.restore.value && this.before != null && var1.is(Items.TOTEM_OF_UNDYING)) {
            int var5 = Inv.anywhere(var1x -> var1x.is(this.before));
            if (var5 >= 0) {
               return new int[]{var5, -1};
            }

            this.before = null;
         }

         int var6 = this.hotbarSlot.i() - 1;
         if (var6 >= 0 && !Inv.get(var6).is(Items.TOTEM_OF_UNDYING)) {
            for (int var4 = 9; var4 < 36; var4++) {
               if (Inv.get(var4).is(Items.TOTEM_OF_UNDYING)) {
                  return new int[]{var4, var6};
               }
            }
         }

         return null;
      }

      private void doSwap(int[] var1) {
         if (var1[1] < 0) {
            ItemStack var2 = mc.player.getOffhandItem();
            boolean var3 = Inv.get(var1[0]).is(Items.TOTEM_OF_UNDYING);
            if (this.when.is(1)) {
               this.before = var3 ? (var2.isEmpty() ? null : var2.getItem()) : null;
            }

            Inv.toOffhand(var1[0]);
         } else {
            Inv.toHotbar(var1[0], var1[1]);
         }

         this.cool = Human.around(this.pause.i());
      }

      private void drop() {
         if (this.openedByUs && mc.gui.screen() instanceof HiddenInventory) {
            mc.player.closeContainer();
         }

         this.openedByUs = false;
         this.phase = 0;
         this.timer = 0;
      }

      public static boolean locked() {
         Combat.AutoTotem var0 = Modules.get(Combat.AutoTotem.class);
         return var0 != null && var0.active() && var0.mode.is(1) && var0.phase > 0;
      }

      @Override
      public void onDisable() {
         this.drop();
      }

      @Override
      public void onTick() {
         if (Modules.active(Fight.Offhand.class)) {
            if (this.phase > 0) {
               this.drop();
            }
         } else {
            if (this.cool > 0) {
               this.cool--;
               if (this.phase == 0) {
                  return;
               }
            }

            // Mitten in einer Kombo oder beim Essen kein Inventar öffnen, das würde beides abbrechen
            boolean combo = Pvp.busy > 0 && !this.openedOnly.value;
            if (combo && this.phase > 0) {
               this.drop();
            }

            if (this.phase > 0 && this.freeze.value) {
               Movement.freeze = 2;
            }

            if (this.mode.is(0) || combo || this.phase == 0 && !this.openedOnly.value && methodclient.util.Eat.on()) {
               int[] var1 = this.wanted();
               if (var1 != null && Inv.ownInventory()) {
                  if (this.timer++ >= this.swapDelay.i()) {
                     this.timer = 0;
                     this.doSwap(var1);
                  }
               } else {
                  this.timer = 0;
               }
            } else {
               switch (this.phase) {
                  case 0:
                     if (this.wanted() == null || !Inv.ownInventory()) {
                        this.timer = 0;
                        return;
                     }

                     if (mc.gui.screen() instanceof InventoryScreen) {
                        this.phase = 2;
                        this.timer = 0;
                        return;
                     }

                     if (this.openedOnly.value) {
                        return;
                     }

                     if (this.timer++ < this.openDelay.i()) {
                        return;
                     }

                     mc.gui.setScreen(new HiddenInventory(mc.player));
                     this.openedByUs = true;
                     this.phase = 2;
                     this.timer = 0;
                     break;
                  case 2:
                     if (!(mc.gui.screen() instanceof InventoryScreen) || !Inv.ownInventory()) {
                        this.openedByUs = false;
                        this.phase = 0;
                        return;
                     }

                     if (this.timer++ < this.swapDelay.i()) {
                        return;
                     }

                     int[] var2 = this.wanted();
                     this.timer = 0;
                     if (var2 != null) {
                        this.doSwap(var2);
                     } else {
                        this.phase = 3;
                     }
                     break;
                  default:
                     if (this.timer++ < this.closeDelay.i()) {
                        return;
                     }

                     this.drop();
               }
            }
         }
      }
   }

   public static class AutoWeapon extends Module {
      private final Setting.Bool pick;
      private final Setting.Bool sharp;
      private final Setting.Bool shield;
      private final Setting.Bool mace;
      private final Setting.Bool onlyPlayers;
      private final Setting.Num maceFall;
      private final Setting.Mode prefer;
      private int old = -1;
      private int timer;

      public AutoWeapon() {
         super("Auto Weapon", Category.COMBAT, false, "Wechselt beim Schlagen automatisch zur besten Waffe.");
         this.pick = this.bool("Beste Waffe nehmen", true);
         this.prefer = this.mode("Waffe", 0, "Meister Schaden", "Immer Schwert", "Immer Axt").when(() -> this.pick.value);
         this.sharp = this.bool("Schärfe mitrechnen", true);
         this.shield = this.bool("Axt gegen Schilde", true);
         this.mace = this.bool("Streitkolben beim Fallen", true);
         this.maceFall = this.num("Ab Fallhöhe", 2.0, 1.5, 20.0, 0.5, "Blöcke").when(() -> this.mace.value);
         this.onlyPlayers = this.bool("Nur gegen Spieler", false);
      }

      private double score(ItemStack var1) {
         if (!Combat.weapon(var1)) {
            return -1.0;
         } else if ((!this.prefer.is(1) || var1.is(ItemTags.SWORDS)) && (!this.prefer.is(2) || var1.is(ItemTags.AXES))) {
            int var2 = Inv.enchant(var1, Enchantments.SHARPNESS);
            return 1.0 + Inv.attribute(var1, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE) + (this.sharp.value && var2 > 0 ? 0.5 + 0.5 * var2 : 0.0);
         } else {
            return 0.0;
         }
      }

      @Override
      public void onAttack(Entity var1) {
         if (Pvp.busy <= 0 && var1 instanceof LivingEntity var2 && (!this.onlyPlayers.value || var1 instanceof Player)) {
            int var3 = -1;
            if (this.mace.value && mc.player.fallDistance >= this.maceFall.get() && !mc.player.onGround() && !Pvp.wings()) {
               var3 = Inv.hotbar(Items.MACE);
            }

            if (var3 < 0 && this.shield.value && var2.isBlocking()) {
               var3 = Inv.hotbar(var0 -> var0.is(ItemTags.AXES));
            }

            if (var3 < 0 && this.pick.value) {
               double var4 = this.score(Inv.get(Inv.selected()));

               for (int var6 = 0; var6 < 9; var6++) {
                  double var7 = Pvp.mace(Inv.get(var6)) && Pvp.wings() ? -1.0 : this.score(Inv.get(var6));
                  if (var7 > var4 && var7 >= 0.0) {
                     var4 = var7;
                     var3 = var6;
                  }
               }
            }

            if (var3 >= 0 && var3 != Inv.selected()) {
               if (this.old < 0) {
                  this.old = Inv.selected();
               }

               this.timer = 1;
               Inv.select(var3);
            } else {
               this.timer = 1;
            }
         }
      }

      @Override
      public void onTick() {
         if (this.old >= 0 && --this.timer <= 0) {
            this.old = -1;
         }
      }

      @Override
      public void onDisable() {
         this.old = -1;
      }
   }

   public static class CritJump extends Module {
      private final Setting.Num range = this.num("Reichweite", 3.5, 1.0, 6.0, 0.1, "Blöcke");
      private final Setting.Bool weaponOnly = this.bool("Nur mit Waffe", true);
      private final Targets targets = new Targets(this, true);
      private final Human.Gate gate = new Human.Gate();

      public CritJump() {
         super("Auto Crit", Category.COMBAT, false, "Springt beim Angreifen automatisch, damit Schläge kritisch werden.");
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() == null && mc.player.onGround() && (!this.weaponOnly.value || Combat.weapon(mc.player.getMainHandItem()))) {
            Combat.KillAura var1 = Modules.get(Combat.KillAura.class);
            Entity var2 = var1.active()
               ? var1.target
               : (mc.options.keyAttack.isDown() && mc.hitResult instanceof EntityHitResult var3 ? var3.getEntity() : null);
            if (var2 != null && this.targets.ok(var2) && Act.distance(var2) <= this.range.get() && (Human.chain(var2) || this.gate.go(Human.FREE))) {
               mc.player.jumpFromGround();
            }
         }
      }
   }

   public static class Hitboxes extends Module {
      private final Setting.Num width;
      private final Setting.Num up;
      private final Setting.Num down;
      private final Setting.Num mobs;
      private final Setting.Num crystal;
      private final Setting.Num far;
      private final Setting.Num line;
      private final Setting.Num fill;
      private final Setting.Bool weapon;
      private final Setting.Bool crystals;
      private final Setting.Bool projectiles;
      private final Setting.Bool show;
      private final Setting.Color color;
      private final Targets targets;

      public Hitboxes() {
         super("Hitboxes", Category.COMBAT, false, "Größere Hitboxen: du triffst Gegner auch, wenn du knapp daneben zielst.");
         this.words = "Große Hitbox Expand";
         this.width = this.num("Breiter um", 0.2, 0.0, 1.0, 0.05, "Blöcke").<Setting.Num>van(0.0)
            .<Setting>lv(0.4, 1.0)
            .tip("Auf jeder Seite. Normal ist ein Spieler 0,6 Blöcke breit");
         this.up = this.num("Höher um", 0.1, 0.0, 1.0, 0.05, "Blöcke").<Setting.Num>van(0.0).lv(0.3, 1.0);
         this.down = this.num("Nach unten um", 0.0, 0.0, 1.0, 0.05, "Blöcke").<Setting.Num>van(0.0).lv(0.2, 1.0);
         this.mobs = this.num("Bei Mobs", 100.0, 0.0, 200.0, 5.0, "% davon");
         this.crystals = this.bool("Auch Crystals", false);
         this.crystal = this.num("Crystals größer um", 0.3, 0.0, 1.0, 0.05, "Blöcke").when(() -> this.crystals.value);
         this.projectiles = this.bool("Auch Feuerbälle und Shulker-Geschosse", true);
         this.header("Wann");
         this.weapon = this.bool("Nur mit einer Waffe in der Hand", true).lv(1.0, 0.0);
         this.far = this.num("Nur bis Abstand", 8.0, 1.0, 12.0, 0.5, "Blöcke").tip("Wird zusätzlich auf deine echte Angriffsreichweite begrenzt, weiter kannst du eh nicht treffen");
         this.header("Anzeige");
         this.show = this.bool("Größere Hitbox zeigen", false);
         this.color = this.color("Farbe", -1458590).when(() -> this.show.value);
         this.line = this.num("Linienbreite", 1.2, 0.5, 5.0, 0.1, "").when(() -> this.show.value);
         this.fill = this.num("Füllung", 8.0, 0.0, 100.0, 1.0, "%").when(() -> this.show.value);
         this.targets = new Targets(this, true);
      }

      @Override
      public String info() {
         return this.width.text().replaceAll(" .*", "");
      }

      /** So weit greift der Hitbox-Ausbau wirklich: höchstens so weit, wie du angreifen kannst. */
      private double reach() {
         double r = mc.player.entityInteractionRange();
         return Math.min(this.far.get(), r + this.width.get());
      }

      private AABB bigger(Entity var1, AABB var2) {
         if (mc.player == null
            || var1 == null
            || var1 == mc.player
            || this.weapon.value && !Combat.weapon(mc.player.getMainHandItem())
            || var1.distanceTo(mc.player) > this.reach() + 1.0) {
            return var2;
         }

         if (var1 instanceof EndCrystal) {
            return this.crystals.value ? var2.inflate(this.crystal.get()) : var2;
         }

         if (var1 instanceof Fireball || var1 instanceof ShulkerBullet) {
            return this.projectiles.value ? var2.inflate(this.width.get()) : var2;
         }

         if (!this.targets.ok(var1)) {
            return var2;
         }

         double var3 = var1 instanceof Player ? 1.0 : this.mobs.get() / 100.0;
         double var5 = this.width.get() * var3;
         return new AABB(
            var2.minX - var5, var2.minY - this.down.get() * var3, var2.minZ - var5, var2.maxX + var5, var2.maxY + this.up.get() * var3, var2.maxZ + var5
         );
      }

      public static AABB grow(Entity var0, AABB var1) {
         Combat.Hitboxes var2 = Modules.get(Combat.Hitboxes.class);
         return var2 != null && var2.active() ? var2.bigger(var0, var1) : var1;
      }

      public static boolean isOn() {
         Combat.Hitboxes var0 = Modules.get(Combat.Hitboxes.class);
         return var0 != null && var0.active();
      }

      @Override
      public void onWorldDraw(Draw var1) {
         if (this.show.value) {
            for (Entity var3 : mc.level.entitiesForRendering()) {
               AABB var4 = var3.getBoundingBox();
               AABB var5 = this.bigger(var3, var4);
               if (var5 != var4) {
                  var1.box3d(
                     var5.move(var3.getPosition(var1.partial).subtract(var3.position())),
                     this.line.f(),
                     this.color.get(),
                     Draw.fade(this.color.get(), this.fill.f() / 100.0F)
                  );
               }
            }
         }
      }
   }

   public static class KillAura extends Module {
      private final Setting.Num range;
      private final Setting.Num aimRange;
      private final Setting.Num fov;
      private final Setting.Num speed;
      private final Setting.Num smooth;
      private final Setting.Num cooldown;
      private final Setting.Num extraDelay;
      private final Setting.Num switchDelay;
      private final Setting.Mode priority;
      private final Setting.Mode point;
      private final Setting.Mode crit;
      private final Setting.Mode rotate;
      private final Setting.Bool walls;
      private final Setting.Bool sticky;
      private final Setting.Bool onlyWeapon;
      private final Setting.Bool onlyClick;
      private final Setting.Bool pauseEat;
      private final Setting.Bool inGui;
      private final Setting.Bool sprint;
      private final Setting.Bool mustAim;
      private final Setting.Bool draw;
      private final Setting.Bool multi;
      private final Setting.Color color;
      private final Targets targets;
      public LivingEntity target;
      private int wait;
      private final Human.Gate gate = new Human.Gate();

      public KillAura() {
         super("Kill Aura", Category.COMBAT, false, "Greift Gegner in Reichweite automatisch an.");
         this.header("Reichweite");
         this.range = this.num("Schlag-Reichweite", 3.0, 1.0, 6.0, 0.05, "Blöcke").<Setting.Num>van(3.0).<Setting>lv(3.0, 6.0).tip("Vanilla sind 3 Blöcke");
         this.aimRange = this.num("Ziel-Reichweite", 3.5, 1.0, 10.0, 0.1, "Blöcke").<Setting>lv(4.5, 7.0).tip("Ab hier dreht sich die Kamera schon mit");
         this.fov = this.num("Sichtfeld", 90.0, 10.0, 360.0, 5.0, "°").lv(180.0, 360.0);
         this.walls = this.bool("Durch Wände", false).<Setting.Bool>van(0.0).lv(0.0, 1.0);
         this.header("Drehen");
         this.rotate = this.mode("Kamera", 0, "Dreht weich mit", "Dreht nicht");
         this.speed = this.num("Dreh-Tempo", 240.0, 30.0, 1800.0, 10.0, "°/s")
            .<Setting>lv(720.0, 1800.0)
            .when(() -> this.rotate.is(0));
         this.smooth = this.num("Weichheit", 0.7, 0.0, 1.0, 0.05, "")
            .<Setting>lv(0.35, 0.0)
            .<Setting>when(() -> this.rotate.is(0))
            .tip("Bremst kurz vor dem Ziel weich ab");
         this.point = this.mode("Zielpunkt", 0, "Nächster Punkt", "Kopf", "Brust", "Füße").when(() -> this.rotate.is(0));
         this.mustAim = this.bool("Nur wenn Fadenkreuz trifft", true).lv(1.0, 0.0);
         this.header("Schlagen");
         this.cooldown = this.num("Angriffs-Ladung", 100.0, 0.0, 100.0, 1.0, "%").<Setting>lv(95.0, 90.0).tip("100 = immer voller Schaden");
         this.extraDelay = this.num("Zusatz-Pause", 1.0, 0.0, 20.0, 1.0, "Ticks").<Setting>lv(0.0, 0.0).tip("20 Ticks sind eine Sekunde");
         this.crit = this.mode("Crits", 0, "Egal", "Bevorzugen", "Nur Crits");
         this.multi = this.bool("Alle Ziele gleichzeitig", false).<Setting.Bool>van(0.0).lv(0.0, 1.0);
         this.sprint = this.bool("Sprint stoppen für Crits", false).tip("Sprint-Schläge können nie kritisch sein");
         this.header("Auswahl");
         this.priority = this.mode("Zuerst", 0, "Nächster", "Wenigste Leben", "Kleinster Winkel");
         this.sticky = this.bool("Beim Ziel bleiben", true);
         this.switchDelay = this.num("Pause beim Zielwechsel", 0.0, 0.0, 20.0, 1.0, "Ticks");
         this.header("Bedingungen");
         this.onlyWeapon = this.bool("Nur mit Waffe", true);
         this.onlyClick = this.bool("Nur bei gedrückter Maustaste", false);
         this.pauseEat = this.bool("Pause beim Essen/Blocken", true);
         this.inGui = this.bool("Auch in Menüs", false);
         this.header("Anzeige");
         this.draw = this.bool("Ziel markieren", true);
         this.color = this.color("Farbe", -892868).when(() -> this.draw.value);
         this.targets = new Targets(this, true);
      }

      private boolean inView(Entity var1) {
         return this.fov.get() >= 360.0 || Rot.angleTo(var1.getBoundingBox().getCenter()) <= this.fov.get() / 2.0;
      }

      private boolean candidate(Entity var1, double var2) {
         return this.targets.ok(var1) && Act.distance(var1) <= var2 && this.inView(var1) && (this.walls.value || mc.player.hasLineOfSight(var1));
      }

      private LivingEntity pick() {
         double var1 = Math.max(methodclient.util.Spear.range(this.range.get()), this.aimRange.get());
         if (this.sticky.value && this.target != null && this.candidate(this.target, var1)) {
            return this.target;
         }

         Comparator<LivingEntity> var3 = switch (this.priority.value) {
            case 1 -> Comparator.comparingDouble(Dmg::health);
            case 2 -> Comparator.comparingDouble(var0 -> Rot.angleTo(var0.getBoundingBox().getCenter()));
            default -> Comparator.comparingDouble(Act::distance);
         };
         LivingEntity var4 = null;

         for (Entity var6 : mc.level.entitiesForRendering()) {
            if (this.candidate(var6, var1) && (var4 == null || var3.compare((LivingEntity)var6, var4) < 0)) {
               var4 = (LivingEntity)var6;
            }
         }

         return var4;
      }

      @Override
      public void onDisable() {
         this.target = null;
      }

      @Override
      public String info() {
         return this.target == null ? "" : this.target.getName().getString();
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         }

         if ((mc.gui.screen() == null || this.inGui.value)
            && (!this.onlyWeapon.value || Combat.weapon(mc.player.getMainHandItem()))
            && !Pvp.rests()
            && (!this.onlyClick.value || mc.options.keyAttack.isDown())
            && (!this.pauseEat.value || !mc.player.isUsingItem())) {
            LivingEntity var1 = this.target;
            this.target = this.pick();
            if (this.target != null) {
               if (this.target != var1 && var1 != null) {
                  this.wait = Math.max(this.wait, this.switchDelay.i());
               }

               LivingEntity var2 = this.target;
               double var3 = Math.max(
                     0.0, (this.cooldown.get() / 100.0 - methodclient.util.Pace.charge(false)) * mc.player.getCurrentItemAttackStrengthDelay()
                  )
                  + this.wait;
               if (this.rotate.is(0)) {
                  Rot.look(
                     () -> var2.isAlive() ? Combat.aimPoint(var2, this.point.value, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)) : null,
                     this.speed.get(),
                     this.smooth.get(),
                     10,
                     var3
                  );
               }

               if (this.wait <= 0
                  && !(methodclient.util.Pace.charge(false) < this.cooldown.get() / 100.0)
                  && (!this.crit.is(2) || Combat.critNow())
                  && (!this.crit.is(1) || Combat.critNow() || mc.player.onGround() || !(mc.player.getDeltaMovement().y > -0.1) || mc.player.isInWater())) {
                  boolean var5 = false;
                  // In einer Crit-Kette sofort, sonst schwankt es
                  int slack = Combat.critNow() && Human.chain(var2) ? 0 : Act.distance(var2) <= methodclient.util.Spear.range(this.range.get()) ? Human.slack(var2, methodclient.util.Spear.range(this.range.get()), Combat.critNow()) : Human.FREE;
                  if (this.multi.value) {
                     if (!this.gate.go(slack)) {
                        return;
                     }

                     for (Entity var7 : mc.level.entitiesForRendering()) {
                        if (this.candidate(var7, methodclient.util.Spear.range(this.range.get()))) {
                           this.strike(var7);
                           var5 = true;
                        }
                     }
                  } else if (Act.distance(var2) <= methodclient.util.Spear.range(this.range.get()) && (!this.mustAim.value || Act.aimsAt(var2, methodclient.util.Spear.range(this.range.get()) + 0.2, this.walls.value)) && this.gate.go(slack)) {
                     this.strike(var2);
                     var5 = true;
                  }

                  if (var5) {
                     this.wait = Human.around(this.extraDelay.i());
                  }
               }
            }
         } else {
            this.target = null;
         }
      }

      private void strike(Entity var1) {
         if (this.sprint.value && Combat.critNow()) {
            mc.player.setSprinting(false);
         }

         Act.attack(var1);
      }

      @Override
      public void onWorldDraw(Draw var1) {
         if (this.draw.value && this.target != null && this.target.isAlive()) {
            Vec3 var2 = this.target.getPosition(var1.partial);
            double var3 = this.target.getBbWidth() * 0.75 + 0.1;
            double var5 = System.currentTimeMillis() % 2000L / 2000.0;
            double var7 = var2.y + this.target.getBbHeight() * (0.5 - 0.5 * Math.cos(var5 * Math.PI * 2.0));
            Vec3 var9 = null;

            for (int var10 = 0; var10 <= 32; var10++) {
               double var11 = var10 * Math.PI * 2.0 / 32.0;
               Vec3 var13 = new Vec3(var2.x + Math.cos(var11) * var3, var7, var2.z + Math.sin(var11) * var3);
               if (var9 != null) {
                  var1.line3d(var9, var13, 1.6F, this.color.get());
               }

               var9 = var13;
            }
         }
      }
   }

   public static class ShieldGuard extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.0, 1.0, 10.0, 0.5, "Blöcke");
      private final Setting.Num holdTicks = this.num("Mindestens halten", 6.0, 1.0, 40.0, 1.0, "Ticks");
      private final Setting.Bool weapons = this.bool("Nur wenn Gegner eine Waffe hält", true);
      private final Setting.Bool looks = this.bool("Nur wenn er mich anschaut", true);
      private final Targets targets = new Targets(this, false);
      private int timer;
      private int rest;
      private boolean held;

      public ShieldGuard() {
         super("Auto Block", Category.COMBAT, false, "Hebt den Schild, wenn ein Gegner nah ist und du gerade nicht schlägst.");
      }

      private static ShieldGuard on() {
         Combat.ShieldGuard g = Modules.get(Combat.ShieldGuard.class);
         return g != null && g.held && mc.player != null && mc.gui.screen() == null ? g : null;
      }

      /** Ein Klick soll nicht im Schild untergehen: erst runter damit, dann schlägt das Spiel ganz normal zu. */
      public static void clicks() {
         Combat.ShieldGuard g = on();
         if (g != null && (mc.options.keyAttack.isDown() || ((methodclient.mixin.KeyBindingAccessor)mc.options.keyAttack).method$clicks() > 0)) {
            g.drop();
            g.rest = 1;
         }
      }

      private void drop() {
         this.timer = 0;
         if (this.held) {
            this.held = false;
            Press.free(mc.options.keyUse);
            if (mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().is(Items.SHIELD) && !mc.options.keyUse.isDown()) {
               mc.gameMode.releaseUsingItem(mc.player);
            }
         }
      }

      @Override
      public void onDisable() {
         this.drop();
      }

      @Override
      public void onAttack(Entity var1) {
         this.drop();
      }

      /** Geht das, ohne dass die Haupthand etwas anderes macht? */
      private boolean ready() {
         ItemStack h = mc.player.getMainHandItem(), o = mc.player.getOffhandItem();
         return mc.gui.screen() == null
            && this.rest == 0
            && Pvp.busy <= 0
            && o.is(Items.SHIELD)
            && !mc.player.getCooldowns().isOnCooldown(o)
            && (h.isEmpty() || h.is(ItemTags.SWORDS) || h.is(ItemTags.AXES) || h.is(Items.MACE) || h.is(Items.TOTEM_OF_UNDYING))
            && (!mc.player.isUsingItem() || mc.player.getUseItem().is(Items.SHIELD))
            && !methodclient.util.Eat.keepsHand()
            && !mc.options.keyAttack.isDown();
      }

      private boolean threat() {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (this.targets.ok(e)
               && Act.distance(e) <= this.range.get()
               && (!this.weapons.value || Combat.weapon(((LivingEntity)e).getMainHandItem()))) {
               Vec3 to = mc.player.position().subtract(e.position()).multiply(1.0, 0.0, 1.0).normalize();
               Vec3 his = Vec3.directionFromRotation(0.0F, e.getYHeadRot()), mine = Vec3.directionFromRotation(0.0F, mc.player.getYRot());
               // Von hinten hilft kein Schild, und wer mit voller Kraft auf ihn zuläuft, will gleich schlagen
               double front = -mine.dot(to);
               boolean goes = mc.options.keyUp.isDown() && front > 0.5 && mc.player.getAttackStrengthScale(0.5F) >= 1.0F;
               if (front > 0.0 && !goes && (!this.looks.value || his.dot(to) > 0.2)) {
                  return true;
               }
            }
         }

         return false;
      }

      @Override
      public void onTick() {
         if (this.rest > 0) {
            this.rest--;
         }

         boolean ready = this.ready();
         if (ready && this.threat()) {
            this.timer = this.holdTicks.i();
         } else if (this.timer > 0) {
            this.timer--;
         }

         if (!ready || this.timer <= 0) {
            this.drop();
            return;
         }

         if (!mc.player.isUsingItem() && !Inv.changed()) {
            Act.useItem(InteractionHand.OFF_HAND);
         }

         if (mc.player.isUsingItem()) {
            this.held = true;
            Press.hold(mc.options.keyUse, true);
         } else {
            this.drop();
         }
      }
   }

   public static class Surround extends Module {
      private final Setting.Num perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 8.0, 1.0, "").lv(2.0, 8.0);
      private final Setting.Num delay = this.num("Pause", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
      private final Setting.Num speed;
      private final Setting.Bool floor = this.bool("Auch Boden", true);
      private final Setting.Bool ender = this.bool("Auch Endertruhen", true);
      private final Setting.Bool center = this.bool("In Blockmitte rücken", true);
      private final Setting.Bool rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
      private final Setting.Bool offJump;
      private int timer;
      private double startY;

      public Surround() {
         super("Surround", Category.COMBAT, false, "Baut Obsidian um deine Füße gegen Crystals.");
         this.speed = this.num("Dreh-Tempo", 600.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1200.0, 1800.0).when(() -> this.rotate.value);
         this.offJump = this.bool("Aus beim Springen", true);
      }

      @Override
      public void onEnable() {
         this.startY = mc.player.getY();
         if (this.center.value) {
            BlockPos var1 = mc.player.blockPosition();
            mc.player
               .setDeltaMovement((var1.getX() + 0.5 - mc.player.getX()) * 0.5, mc.player.getDeltaMovement().y, (var1.getZ() + 0.5 - mc.player.getZ()) * 0.5);
         }
      }

      @Override
      public void onTick() {
         if (this.offJump.value && mc.player.getY() > this.startY + 0.3) {
            this.set(false, true);
         } else if (this.timer > 0) {
            this.timer--;
         } else {
            int var1 = Inv.hotbar(var1x -> var1x.is(Items.OBSIDIAN) || this.ender.value && var1x.is(Items.ENDER_CHEST));
            if (var1 >= 0) {
               BlockPos var2 = BlockPos.containing(mc.player.getX(), mc.player.getY() + 0.2, mc.player.getZ());
               int var3 = 0;

               for (int var5 = this.floor.value ? 0 : 1; var5 < 2; var5++) {
                  for (Direction var7 : Plane.HORIZONTAL) {
                     if (var3 >= this.perTick.i()) {
                        break;
                     }

                     BlockPos var8 = var2.relative(var7);
                     if (var5 == 0) {
                        if (!Act.state(var8).canBeReplaced() || Act.placeHit(var8) != null) {
                           continue;
                        }

                        var8 = var8.below();
                     }

                     BlockHitResult var9 = Act.spot(var8);
                     if (var9 != null && Act.free(var8)) {
                        if (this.rotate.value) {
                           Vec3 var10 = var9.getLocation();
                           Rot.look(() -> var10, this.speed.get(), 0.0, 20);
                           if (Rot.angleTo(var10) > 8.0) {
                              return;
                           }
                        }

                        Inv.select(var1);
                        if (Act.use(var9, InteractionHand.MAIN_HAND)) {
                           var3++;
                        } else if (Act.turning()) {
                           return;
                        }
                     }
                  }
               }

               if (var3 > 0) {
                  this.timer = Human.around(this.delay.i());
               }

            }
         }
      }
   }

   public static class TriggerBot extends Module {
      private final Setting.Num cooldown;
      private final Setting.Num delay;
      private final Setting.Num range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.05, "Blöcke").<Setting.Num>van(3.0)
         .<Setting>lv(3.0, 6.0)
         .tip("Über 3 nur zusammen mit dem Modul Reach");
      private final Setting.Bool onlyWeapon;
      private final Setting.Bool onlyCrit;
      private final Setting.Bool pauseEat;
      private final Setting.Bool onlyClick;
      private final Targets targets;
      private int onTarget;

      public TriggerBot() {
         super("Trigger Bot", Category.COMBAT, false, "Schlägt zu, sobald dein Fadenkreuz auf einem Gegner liegt.");
         this.cooldown = this.num("Angriffs-Ladung", 100.0, 0.0, 100.0, 1.0, "%").lv(95.0, 90.0);
         this.delay = this.num("Reaktionszeit", 1.0, 0.0, 1.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).tip("So lange muss das Fadenkreuz schon draufliegen. Bleibst du auf dem Gegner, kommt jeder weitere Schlag perfekt");
         this.onlyCrit = this.bool("Nur Crits", false);
         this.onlyWeapon = this.bool("Nur mit Waffe", true);
         this.onlyClick = this.bool("Nur bei gedrückter Maustaste", false);
         this.pauseEat = this.bool("Pause beim Essen/Blocken", true);
         this.targets = new Targets(this, true);
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() != null
            || !(
               Pvp.HitThrough.aimAuto() instanceof EntityHitResult var1
                  && this.targets.ok(var1.getEntity())
                  && !(Act.distance(var1.getEntity()) > methodclient.util.Spear.range(this.range.get()))
            )) {
            this.onTarget = 0;
         } else if (this.onTarget++ >= this.delay.i()
            && (!this.onlyWeapon.value || Combat.weapon(mc.player.getMainHandItem()))
            && !Pvp.rests()
            && (!this.pauseEat.value || !mc.player.isUsingItem())
            && (!this.onlyClick.value || mc.options.keyAttack.isDown())
            && (!this.onlyCrit.value || Combat.critNow())
            && methodclient.util.Pace.charge(false) >= this.cooldown.get() / 100.0) {
            Act.attack(var1.getEntity());
         }
      }
   }
}
