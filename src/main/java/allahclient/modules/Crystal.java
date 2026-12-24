package allahclient.modules;

import allahclient.util.Human;
import allahclient.util.Compat;
import allahclient.AllahClient;
import allahclient.core.Category;
import allahclient.core.Lang;
import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Notify;
import allahclient.core.ServerGate;
import allahclient.core.Setting;
import allahclient.render.Draw;
import allahclient.util.Act;
import allahclient.util.Builder;
import allahclient.util.Dmg;
import allahclient.util.Inv;
import allahclient.util.Flight;
import allahclient.util.Grid;
import allahclient.util.Planner;
import allahclient.util.Rot;
import allahclient.util.Spots;
import allahclient.util.Targets;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Crystal {
   private Crystal() {
   }

   /** So viele davon sind in Hotbar und Nebenhand, im Kreativmodus genügt eines. */
   private static int count(Item item) {
      LocalPlayer p = Minecraft.getInstance().player;
      int n = p.getOffhandItem().is(item) ? p.getOffhandItem().getCount() : 0;

      for (int i = 0; i < 9; i++) {
         n += Inv.get(i).is(item) ? Inv.get(i).getCount() : 0;
      }

      return n > 0 && p.getAbilities().instabuild ? 64 : n;
   }

   private static InteractionHand hold(Item var0) {
      LocalPlayer var1 = Minecraft.getInstance().player;
      if (var1.getMainHandItem().is(var0)) {
         return InteractionHand.MAIN_HAND;
      }

      if (var1.getOffhandItem().is(var0)) {
         return InteractionHand.OFF_HAND;
      }

      int var2 = Inv.hotbar(var0);
      if (var2 < 0) {
         return null;
      }

      Inv.select(var2);
      return InteractionHand.MAIN_HAND;
   }

   static int hole(BlockPos var0) {
      if (Act.state(var0).isAir() && Act.state(var0.above()).isAir() && Act.state(var0.above(2)).isAir()) {
         Crystal.HoleEsp var1 = Modules.get(Crystal.HoleEsp.class);
         boolean var2 = true;

         for (Direction var6 : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockState var7 = Act.state(var0.relative(var6));
            boolean var8 = var7.is(Blocks.BEDROCK);
            var2 &= var8;
            if (!var8 && !var1.blocks.has(var7.getBlock())) {
               return 0;
            }
         }

         return var2 ? 2 : 1;
      } else {
         return 0;
      }
   }

   public static class AnchorMacro extends Module {
      private final Setting.Key macro = this.bind("Makro-Taste", 71);
      private final Setting.Num charges;
      private final Setting.Num placeDelay;
      private final Setting.Num chargeDelay;
      private final Setting.Num boomDelay;
      private final Setting.Num slot;
      private final Setting.Num repeat;
      private final Setting.Mode explodeWith;
      private final Setting.Bool holdKey = this.bool("Wiederholen solange gehalten", false);
      private final Setting.Bool guard;
      private final Setting.Bool shield;
      private final Setting.Listing cover;
      private final Setting.Bool fast;
      private final Setting.Bool airplace;
      private final Setting.Bool safe;
      private final Setting.Num safeDmg;
      private BlockPos pos;
      private int step;
      private int timer;
      private int life;
      private int old;
      private int left;
      private boolean was;

      public AnchorMacro() {
         super("Anchor Makro", Category.CRYSTAL, false, "Ein Tastendruck: Seelenanker setzen, aufladen und sprengen.");
         this.charges = this.num("Ladungen", 1.0, 1.0, 4.0, 1.0, "");
         this.repeat = this.num("Anker nacheinander", 1.0, 1.0, 5.0, 1.0, "");
         this.header("Zeiten");
         this.placeDelay = this.num("Nach dem Setzen", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.chargeDelay = this.num("Nach jedem Laden", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.boomDelay = this.num("Vor dem Sprengen", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.header("Sprengen");
         this.fast = this.bool("Schnell laden", false)
            .tip("Glowstone rein und Totem-Klick so schnell wie möglich, mit leicht ungleichmäßigem Timing (menschlicher)");
         this.airplace = this.bool("In die Luft setzen", false)
            .tip("Setzt den Anker auch ohne Block daneben dorthin, wo du hinschaust. Zusammen mit \"Wiederholen solange gehalten\" kommt nach dem Sprengen gleich ein neuer");
         this.explodeWith = this.mode("Sprengen mit", 0, "Totem in der Hand", "Fester Hotbar-Platz", "Beliebiges anderes Item");
         this.slot = this.num("Hotbar-Platz", 9.0, 1.0, 9.0, 1.0, "").when(() -> this.explodeWith.is(1));
         this.safe = this.bool("Sicher sprengen", false)
            .tip("Legt vorher einen Schutzblock und sprengt erst, wenn du dabei fast keinen Schaden bekommst");
         this.safeDmg = this.num("Dabei höchstens", 2.0, 0.0, 10.0, 0.5, "Schaden").when(() -> this.safe.value);
         this.guard = this.bool("Nicht sprengen, wenn es mich tötet", true).tip("Totems werden nicht mitgerechnet");
         this.shield = this.bool("Vorher einen Schutzblock zwischen mich und den Anker", false);
         this.cover = this.list("Schutzblock", Setting.Kind.BLOCK, "minecraft:obsidian", "minecraft:glowstone", "minecraft:crying_obsidian")
            .when(() -> this.shield.value);
      }

      /** Wartezeit: normal mit menschlichem Zufall, im Schnell-Modus fast null mit leichtem Wackeln. */
      private int delay(int base) {
         if (this.fast.value) {
            return java.util.concurrent.ThreadLocalRandom.current().nextInt(4) == 0 ? 1 : 0;
         }

         return Human.pause(base);
      }

      private void cover() {
         Direction var1 = Direction.getApproximateNearest(mc.player.getX() - this.pos.getX() - 0.5, 0.0, mc.player.getZ() - this.pos.getZ() - 0.5);
         BlockPos var2 = this.pos.relative(var1);
         int var3 = Inv.hotbar(var1x -> var1x.getItem() instanceof BlockItem var2x && this.cover.has(var2x.getBlock()));
         BlockHitResult var4 = var3 >= 0 && Act.free(var2) ? Act.placeHit(var2) : null;
         if (var4 != null && !var4.getBlockPos().equals(this.pos)) {
            Inv.select(var3);
            Act.use(var4, InteractionHand.MAIN_HAND);
         }
      }

      public void fireForTest() {
         this.left = this.repeat.i();
         this.old = Inv.selected();
         this.start();
      }

      public boolean busyForTest() {
         return this.pos != null;
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public void onDisable() {
         this.pos = null;
      }

      private void finish() {
         this.pos = null;
      }

      private BlockHitResult hit() {
         if (mc.hitResult instanceof BlockHitResult var1 && var1.getBlockPos().equals(this.pos)) {
            return var1;
         } else {
            Direction var4 = Direction.getApproximateNearest(mc.player.getEyePosition().subtract(Vec3.atCenterOf(this.pos)));
            Vec3 var3 = Vec3.atCenterOf(this.pos).add(var4.getStepX() * 0.5, var4.getStepY() * 0.5, var4.getStepZ() * 0.5);
            return new BlockHitResult(var3, var4, this.pos, false);
         }
      }

      private int boomSlot() {
         if (this.explodeWith.is(1)) {
            return this.slot.i() - 1;
         }

         int var1 = this.explodeWith.is(0) ? Inv.hotbar(Items.TOTEM_OF_UNDYING) : -1;
         return var1 >= 0 ? var1 : Inv.hotbar(var0 -> !var0.is(Items.GLOWSTONE) && !(var0.getItem() instanceof BlockItem));
      }

      @Override
      public void onTick() {
         boolean var1 = this.macro.down();
         if (var1 && this.pos == null && (!this.was || this.holdKey.value)) {
            this.left = this.repeat.i();
            this.old = Inv.selected();
            this.start();
         }

         this.was = var1;
         if (this.pos != null) {
            if (++this.life > 40 || mc.gui.screen() != null) {
               this.finish();
            } else if (this.timer > 0) {
               this.timer--;
            } else {
               BlockState var2 = Act.state(this.pos);
               if (var2.is(Blocks.RESPAWN_ANCHOR)) {
                  int var3 = var2.getValue(RespawnAnchorBlock.CHARGE);
                  if (this.step < 2 && var3 < this.charges.i()) {
                     InteractionHand var5 = Crystal.hold(Items.GLOWSTONE);
                     if (var5 == null) {
                        Notify.bad(this.name, "Kein Glowstone in der Hotbar");
                        this.finish();
                     } else if (Act.use(this.hit(), var5)) {
                        this.timer = this.delay(this.chargeDelay.i());
                     }
                  } else {
                     if (this.step < 2) {
                        this.step = 2;
                        this.timer = this.delay(this.boomDelay.i());
                        if (this.shield.value || this.safe.value) {
                           this.cover();
                           this.timer = Math.max(1, this.timer);
                        }

                        if (this.timer > 0) {
                           return;
                        }
                     }

                     if (this.step == 2) {
                        float self = Dmg.explosion(mc.player, Vec3.atCenterOf(this.pos), 5.0F);
                        if (this.guard.value && self >= Dmg.health(mc.player)) {
                           Notify.warn(this.name, "Abgebrochen: würde dich töten");
                           this.finish();
                           return;
                        }

                        if (this.safe.value && self > this.safeDmg.get()) {
                           // Noch nicht sicher: auf den Schutzblock warten, sonst abbrechen
                           this.cover();
                           if (++this.life > 20) {
                              Notify.warn(this.name, "Abgebrochen: nicht sicher genug");
                              this.finish();
                           }

                           return;
                        }

                        int var4 = this.boomSlot();
                        if (var4 < 0) {
                           Notify.bad(this.name, "Kein Item zum Sprengen");
                           this.finish();
                           return;
                        }

                        Inv.select(var4);
                        Act.use(this.hit(), InteractionHand.MAIN_HAND);
                        this.step = 3;
                     }
                  }
               } else if (this.step >= 2) {
                  if (--this.left > 0) {
                     this.start();
                  } else {
                     this.finish();
                  }
               }
            }
         }
      }

      private void start() {
         this.pos = null;
         this.life = 0;
         this.timer = 0;
         this.step = 0;
         if (mc.level.dimension() == Level.NETHER) {
            Notify.warn(this.name, "Im Nether explodieren Anker nicht");
            return;
         }

         // Schon ein Anker im Fadenkreuz? Dann nur laden und sprengen
         if (mc.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK && Act.state(var1.getBlockPos()).is(Blocks.RESPAWN_ANCHOR)) {
            this.pos = var1.getBlockPos();
            return;
         }

         // Wohin der Anker kommt: auf einen Block (normal) oder frei in die Luft, wohin ich schaue
         BlockPos target = null;
         BlockHitResult where = null;
         if (mc.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK) {
            target = Act.state(var2.getBlockPos()).canBeReplaced() ? var2.getBlockPos() : var2.getBlockPos().relative(var2.getDirection());
            where = var2;
         } else if (this.airplace.value) {
            target = this.airTarget();
            where = target == null ? null : this.airHit(target);
         }

         if (where != null && target != null && Act.state(target).canBeReplaced()) {
            InteractionHand var3 = Crystal.hold(Items.RESPAWN_ANCHOR);
            if (var3 == null) {
               Notify.bad(this.name, "Kein Seelenanker in der Hotbar");
            } else if (Act.use(where, var3)) {
               this.pos = target;
               this.timer = this.delay(this.placeDelay.i());
            }
         }
      }

      /** Der freie Platz, auf den ich gerade schaue, in Reichweite. */
      private BlockPos airTarget() {
         Vec3 eye = mc.player.getEyePosition();
         double reach = mc.player.blockInteractionRange();

         for (double d = 1.0; d <= reach; d += 0.25) {
            BlockPos p = BlockPos.containing(eye.add(Rot.look().scale(d)));
            if (Act.state(p).canBeReplaced()) {
               return p;
            }
         }

         return null;
      }

      /** Ein Klick-Ziel, das auf diesen Platz zeigt, auch ohne Block daneben (Airplace). */
      private BlockHitResult airHit(BlockPos p) {
         Direction face = Direction.getApproximateNearest(mc.player.getEyePosition().subtract(Vec3.atCenterOf(p)));
         Vec3 at = Vec3.atCenterOf(p).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
         return new BlockHitResult(at, face, p, false);
      }
   }

   /** Merkt sich, ob der Gegner nach dem Hochschlagen in der Luft war, und meldet, wenn er wieder steht. */
   private static final class Landing {
      private boolean air;

      void reset() {
         this.air = false;
      }

      boolean landed(LivingEntity e) {
         AABB b = Spots.box(e);
         boolean ground = e.onGround() || b.minY - Spots.floor(b) < 0.02;
         if (!ground) {
            this.air = true;
         }

         return ground && this.air;
      }
   }

   public static class AutoDtap extends Module {
      private final Landing landing = new Landing();
      private Setting.Bool land;
      private final Human.Gate gate = new Human.Gate();
      private Setting.Num reachDmg;
      private Setting.Mode art;
      private Setting.Bool smart;
      private int eta;
      private boolean secondHit;
      private int brokenId = -1;
      private final Setting.Key macro;
      private final Setting.Num obsDelay;
      private final Setting.Num crystalDelay;
      private final Setting.Num hitDelay;
      private final Setting.Num betweenDelay;
      private final Setting.Num upDelay;
      private final Setting.Num timeout;
      private final Setting.Num speed;
      private final Setting.Num margin;
      private final Setting.Bool obsidian;
      private final Setting.Bool waitHurt;
      private final Setting.Bool rotate;
      private final Setting.Bool knockUp;
      private final Setting.Bool weapon;
      private final Setting.Bool safe;
      private BlockPos base;
      private LivingEntity enemy;
      private int step;
      private int left;
      private int timer;
      private int life;
      private int old;
      private int held;
      private boolean was;
      private boolean hitDone;
      private static final String[] STEPS = new String[]{
         "Obsidian setzen", "Crystal setzen", "Crystal sprengen", "Hochschlagen", "Nochmal schlagen", "Obsidian unter ihn"
      };

      public AutoDtap() {
         super("Auto Dtap", Category.CRYSTAL, false, "Ein Tastendruck: Gegner hochschlagen, dann zwei Crystals setzen und zerschlagen.");
         this.words = "Double Tap Doppel Hit Crystal";
         this.macro = this.bind("Makro-Taste", 86);
         this.art = this.mode("Art", 0, "Dtap", "T-Tap")
            .tip(
               "T-Tap: Sprint-Schlag mit Totem, Obsidian und Crystal, Schlag in der Luft, dann Obsidian und zwei Crystals. Die Einstellungen dafür stehen bei Auto T-Tap"
            );
         this.smart = this.bool("Flugbahn vorausberechnen", true)
            .<Setting>when(() -> this.art.is(0))
            .tip(
               "Schlägt immer mit dem Schwert, am liebsten ohne Rückstoß, rechnet aus, wo er hinfliegt, setzt dort Obsidian und sprengt zwei Crystals. Aus: der alte Ablauf mit Obsidian vorher"
            );
         this.knockUp = this.bool("Gegner zuerst hochschlagen", true)
            .tip("Schlägt den Gegner im Fadenkreuz oder in Reichweite, damit er hochfliegt. Danach kommen die zwei Crystals.");
         this.weapon = this.bool("Dafür Schwert, Axt oder Streitkolben nehmen", true)
            .<Setting>tip("Schwert zuerst, mit Rückstoß am liebsten. Enchant Swap tauscht dabei nicht dazwischen")
            .when(() -> this.knockUp.value);
         this.obsidian = this.bool("Obsidian selbst setzen", true);
         this.header("Sicherheit");
         this.safe = this.bool("Nicht, wenn ich davon sterben würde", true)
            .tip("Rechnet vor jedem Crystal aus, wie viel Schaden er dir macht, und bricht sonst ab");
         this.margin = this.num("Sicherheits-Abstand", 1.0, 0.0, 10.0, 0.5, "Herzen").when(() -> this.safe.value);
         this.reachDmg = this.num("Nur wenn jeder Crystal mindestens", 4.0, 0.0, 20.0, 0.5, "Schaden")
            .tip("Schon vor dem ersten Crystal wird geschätzt, ob auch der zweite den Gegner noch erreicht. Sonst kommt kein Crystal");
         this.header("Zeiten");
         this.obsDelay = this.num("Nach Obsidian", 2.0, 0.0, 20.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).when(() -> this.obsidian.value);
         this.upDelay = this.num("Nach dem Hochschlagen", 1.0, 0.0, 20.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).when(() -> this.knockUp.value);
         this.crystalDelay = this.num("Nach Crystal setzen", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.hitDelay = this.num("Nach dem Schlag auf den Crystal", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.betweenDelay = this.num("Extra zwischen den Taps", 0.0, 0.0, 20.0, 1.0, "Ticks");
         this.waitHurt = this.bool("Warten bis Gegner wieder Schaden nimmt", true).tip("Der zweite Crystal wirkt erst, wenn der Treffer-Schutz vorbei ist");
         this.land = this.bool("Abbrechen, wenn er wieder am Boden ist", true)
            .<Setting>when(() -> this.art.is(0) && !this.smart.value)
            .tip("Sobald er nach dem Hochschlagen landet, kommt kein Crystal mehr");
         this.timeout = this.num("Abbruch nach", 40.0, 10.0, 100.0, 5.0, "Ticks").tip("Ohne Fortschritt. Jeder geschaffte Schritt fängt neu an zu zählen");
         this.header("Sonstiges");
         this.rotate = this.bool("Kamera mitdrehen", true).<Setting.Bool>van(1.0);
         this.speed = this.num("Dreh-Tempo", 600.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1200.0, 1800.0).when(() -> this.rotate.value);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public String info() {
         return this.base == null ? "" : (this.step == 3 ? Lang.t("Schlag") : 3 - this.left + "/2");
      }

      @Override
      public void onTotemPop(LivingEntity var1) {
         Crystal.AutoTTap var2 = Modules.get(Crystal.AutoTTap.class);
         if ((this.art.is(1) || this.smart.value) && var2 != null && !var2.active()) {
            var2.onTotemPop(var1);
         }
      }

      @Override
      public void onDisable() {
         this.base = null;
         this.enemy = null;
      }

      private void finish() {
         this.base = null;
         this.enemy = null;
         this.step = 0;
         this.timer = 0;
         this.life = 0;
         this.left = 0;
         this.secondHit = false;
         this.brokenId = -1;
         this.held = 0;
      }

      private boolean aimed(Vec3 var1) {
         if (!this.rotate.value) {
            return true;
         }

         Rot.look(() -> var1, this.speed.get(), 0.0, 25, this.eta);
         return Rot.angleTo(var1) < 12.0;
      }

      private static Vec3 spot(BlockPos var0) {
         return Vec3.atBottomCenterOf(var0.above());
      }

      private boolean wouldPop(BlockPos var1) {
         return this.safe.value && Dmg.explosion(mc.player, spot(var1), 6.0F) >= Dmg.health(mc.player) - this.margin.get() * 2.0 && !Dmg.holdsTotem(mc.player);
      }

      private boolean enemyImmune() {
         for (Entity var2 : mc.level.entitiesForRendering()) {
            if (Targets.enemy(var2) && var2.distanceToSqr(spot(this.base)) < 36.0 && var2 instanceof LivingEntity var3 && Dmg.protectedFor(var3) > 1) {
               return true;
            }
         }

         return false;
      }

      private LivingEntity nearestEnemy() {
         LivingEntity var1 = null;

         for (Entity var3 : mc.level.entitiesForRendering()) {
            if (var3 instanceof LivingEntity var4
               && var3 != mc.player
               && Targets.enemy(var3)
               && var4.isAlive()
               && Act.distance(var3) <= Math.max(mc.player.entityInteractionRange(), mc.player.blockInteractionRange() + 1.5)
               && (var1 == null || Act.distance(var3) < Act.distance(var1))) {
               var1 = var4;
            }
         }

         return var1;
      }

      private BlockPos baseNear(LivingEntity var1) {
         return this.baseNear(var1, var1.blockPosition());
      }

      private BlockPos baseNear(LivingEntity var1, BlockPos var2) {
         BlockPos var3 = null;
         float var4 = 0.0F;
         double var5 = mc.player.blockInteractionRange();

         for (int var7 = -2; var7 <= 2; var7++) {
            for (int var8 = -2; var8 <= 2; var8++) {
               for (int var9 = -2; var9 <= 0; var9++) {
                  BlockPos var10 = var2.offset(var7, var9, var8);
                  if (Act.crystalBase(var10)
                     && Act.state(var10.above()).isAir()
                     && !(Act.top(var10).getLocation().distanceTo(mc.player.getEyePosition()) > var5)
                     && !this.wouldPop(var10)
                     && Act.canPlaceCrystal(var10)
                     && Act.breakable(var10)) {
                     float var11 = Dmg.explosion(var1, spot(var10), 6.0F);
                     if (this.both(var1, var10, var11)) {
                        float var12 = var11 * this.side(var1, var10);
                        if (var12 > var4) {
                           var4 = var12;
                           var3 = var10.immutable();
                        }
                     }
                  }
               }
            }
         }

         return var3;
      }

      @Override
      public void onTick() {
         boolean var1 = this.macro.down();
         if (!this.art.is(1) && !this.smart.value) {
            if (var1 && !this.was) {
               if (this.base != null) {
                  this.finish();
               }

               this.start();
            }

            this.was = var1;
            if (this.base != null) {
               this.eta = this.timer
                  + (!this.waitHurt.value || this.enemy == null || this.step != 4 && (this.step != 2 || this.left >= 2) ? 0 : Dmg.protectedFor(this.enemy));
               Pvp.busy = Math.max(Pvp.busy, 2);
               if (this.land.value && this.hitDone && this.enemy != null && this.enemy.isAlive() && this.landing.landed(this.enemy)) {
                  Notify.warn(this.name, "Er ist wieder am Boden");
                  this.finish();
               } else if (++this.life > this.timeout.i() || mc.gui.screen() != null) {
                  if (this.life > this.timeout.i()) {
                     Notify.warn(this.name, Lang.f("Abgebrochen bei: %s", Lang.t(STEPS[Math.max(0, Math.min(STEPS.length - 1, this.step))])));
                  }

                  this.finish();
               } else if (this.timer > 0) {
                  this.timer--;
                  this.preAim();
               } else if (Inv.fresh()) {
                  this.preAim();
               } else if (this.step == 0) {
                  if (Act.crystalBase(this.base)) {
                     this.step = this.next();
                     this.onStep();
                  }
               } else {
                  this.onStep();
               }
            }
         } else {
            Crystal.AutoTTap var2 = Modules.get(Crystal.AutoTTap.class);
            if (this.base != null) {
               this.finish();
            }

            if (var1 && !this.was && var2 != null) {
               var2.trigger(this.art.is(0), true);
            }

            this.was = var1;
            if (var2 != null && !var2.active()) {
               var2.run();
            }
         }
      }

      private int next() {
         return this.knockUp.value && !this.hitDone && this.enemy != null ? 3 : 1;
      }

      private void onStep() {
         EndCrystal var1 = Act.crystalOn(this.base);
         if (var1 != null && var1.getId() == this.brokenId) {
            var1 = null;
         }

         if (this.step == 3) {
            if (this.enemy == null || !this.enemy.isAlive() || Act.distance(this.enemy) > mc.player.entityInteractionRange()) {
               this.hitDone = true;
               this.step = 1;
               return;
            }

            if (this.weapon.value) {
               int var8 = this.knockWeapon();
               if (var8 >= 0 && var8 != Inv.selected()) {
                  Inv.select(var8);
                  return;
               }
            }

            if (!this.aimed(Rot.body(this.enemy))) {
               return;
            }

            if (!this.gate.go(Human.reachSlack(this.enemy, mc.player.entityInteractionRange()))) {
               return;
            }

            Act.attack(this.enemy);
            this.hitDone = true;
            this.step = 1;
            this.timer = this.upDelay.i();
            this.life = 0;
         } else if (this.step == 1) {
            if (var1 != null) {
               this.step = 2;
               return;
            }

            if (!Act.crystalBase(this.base) || !this.aimed(Act.top(this.base).getLocation())) {
               return;
            }

            if (this.enemy != null && this.enemy.isAlive() && Dmg.explosion(this.enemy, spot(this.base), 6.0F) < this.reachDmg.get()) {
               Notify.warn(this.name, "Gegner ist weg, kein Crystal mehr");
               this.finish();
               return;
            }

            if (this.wouldPop(this.base)) {
               Notify.warn(this.name, "Abgebrochen, du würdest selbst poppen");
               this.finish();
               return;
            }

            if (!Act.canPlaceCrystal(this.base) && ++this.held > 4) {
               BlockPos var6 = this.baseNear(this.enemy != null ? this.enemy : mc.player);
               this.held = 0;
               if (var6 != null && !var6.equals(this.base)) {
                  this.base = var6;
                  return;
               }
            }

            InteractionHand var7 = Crystal.hold(Items.END_CRYSTAL);
            if (var7 == null) {
               Notify.bad(this.name, "Keine Crystals in der Hotbar");
               this.finish();
               return;
            }

            if (Act.canPlaceCrystal(this.base) && Act.use(Act.top(this.base), var7)) {
               this.step = 2;
               this.timer = this.crystalDelay.i();
               this.life = 0;
               this.held = 0;
            }
         } else if (this.step == 2) {
            if (var1 == null) {
               return;
            }

            if (this.left < 2 && this.waitHurt.value && this.enemyImmune()) {
               return;
            }

            this.held = 0;
            if (this.wouldPop(this.base)) {
               Notify.warn(this.name, "Abgebrochen, du würdest selbst poppen");
               this.finish();
               return;
            }

            if (!this.aimed(Rot.body(var1))) {
               return;
            }

            if (!this.gate.combo(this.sameNext(var1))) {
               return;
            }

            Act.attack(var1);
            this.brokenId = var1.getId();
            this.life = 0;
            this.timer = this.hitDelay.i() + this.betweenDelay.i();
            this.step = 1;
            if (--this.left <= 0) {
               this.finish();
            }
         } else if (this.step == 4) {
            if (this.enemy == null || !this.enemy.isAlive()) {
               this.finish();
               return;
            }

            if (Act.distance(this.enemy) > mc.player.entityInteractionRange() + 0.5) {
               this.secondHit = true;
               this.step = 5;
               return;
            }

            if (this.enemyImmune()) {
               return;
            }

            int var4 = -1;
            if (var4 < 0) {
               var4 = Inv.hotbar(var0 -> var0.is(ItemTags.SWORDS) || var0.is(ItemTags.AXES) || var0.is(Items.MACE));
            }

            if (var4 >= 0 && var4 != Inv.selected()) {
               Inv.select(var4);
               return;
            }

            if (!this.aimed(Rot.body(this.enemy))) {
               return;
            }

            Act.attack(this.enemy);
            this.secondHit = true;
            this.step = 5;
            this.timer = this.upDelay.i();
            this.life = 0;
         } else if (this.step == 5) {
            if (this.enemy == null || !this.enemy.isAlive()) {
               this.finish();
               return;
            }

            BlockPos var5 = this.baseNear(this.enemy, this.ground(this.enemy));
            if (var5 != null) {
               this.base = var5;
               this.step = 1;
               return;
            }

            if (!this.obsidian.value || this.placeObsidian(this.enemy) != 1) {
               this.finish();
            }
         }
      }

      /** Trifft der Crystal in den nächsten Ticks noch genauso gut? */
      private boolean sameNext(EndCrystal var1) {
         if (this.enemy == null || !this.enemy.isAlive()) {
            return true;
         }

         float var2 = Dmg.explosionRawAt(this.enemy, Spots.now(this.enemy, 1), var1.position(), 6.0F, null);
         return Human.reachSlack(var1, mc.player.entityInteractionRange()) > 1
            && Dmg.explosionRawAt(this.enemy, Spots.now(this.enemy, 2), var1.position(), 6.0F, null) >= var2 * 0.98F
            && Dmg.explosionRawAt(this.enemy, Spots.now(this.enemy, 3), var1.position(), 6.0F, null) >= var2 * 0.98F;
      }

      private void preAim() {
         if (this.rotate.value && this.base != null) {
            EndCrystal var1 = Act.crystalOn(this.base);
            if (var1 != null && var1.getId() == this.brokenId) {
               var1 = null;
            }

            Vec3 var2 = this.step != 3 && this.step != 4
               ? (this.step == 2 && var1 != null ? var1.getBoundingBox().getCenter() : Act.top(this.base).getLocation())
               : (this.enemy != null && this.enemy.isAlive() ? Rot.body(this.enemy) : null);
            if (var2 != null) {
               Rot.look(() -> var2, this.speed.get(), 0.0, 25, this.eta);
            }
         }
      }

      private float side(LivingEntity var1, BlockPos var2) {
         Vec3 var3 = var1.position().subtract(mc.player.position()).multiply(1.0, 0.0, 1.0);
         Vec3 var4 = Vec3.atCenterOf(var2).subtract(var1.position()).multiply(1.0, 0.0, 1.0);
         if (!(var3.lengthSqr() < 1.0E-4) && !(var4.lengthSqr() < 1.0E-4)) {
            double var5 = var3.normalize().dot(var4.normalize());
            return var5 > 0.35 ? 0.35F : (var5 < -0.35 ? 0.85F : 1.0F);
         } else {
            return 1.0F;
         }
      }

      private boolean both(LivingEntity var1, BlockPos var2, float var3) {
         double var4 = this.reachDmg.get();
         if (var3 < var4) {
            return false;
         }

         double var6 = var1.position().add(0.0, var1.getBbHeight() / 2.0F, 0.0).distanceTo(spot(var2));
         int var8 = 0;

         for (EquipmentSlot var12 : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var8 = Math.max(var8, Inv.enchant(var1.getItemBySlot(var12), Enchantments.BLAST_PROTECTION));
         }

         double var17 = Math.max(0.0, 1.0 - var6 / 12.0) * Math.max(0.0, 1.0 - 0.15 * var8);
         double var18 = var6 + var17 * 2.0;
         double var13 = Math.max(0.0, 1.0 - var6 / 12.0);
         double var15 = Math.max(0.0, 1.0 - var18 / 12.0);
         return var13 > 0.0 && var3 * (var15 * var15 + var15) / (var13 * var13 + var13) >= var4;
      }

      private int knockWeapon() {
         int var1 = -1;
         int var2 = -1;

         for (int var3 = 0; var3 < 9; var3++) {
            ItemStack var4 = Inv.get(var3);
            int var5 = var4.is(ItemTags.SWORDS)
               ? 100 + 10 * Inv.enchant(var4, Enchantments.KNOCKBACK)
               : (var4.is(ItemTags.AXES) ? 50 : (var4.is(Items.MACE) ? 10 : -1));
            if (var5 > var2) {
               var2 = var5;
               var1 = var3;
            }
         }

         return var1;
      }

      private static int blast(LivingEntity var0) {
         int var1 = 0;

         for (EquipmentSlot var5 : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var1 += Inv.enchant(var0.getItemBySlot(var5), Enchantments.BLAST_PROTECTION);
         }

         return var1;
      }

      private BlockPos ground(LivingEntity var1) {
         return Spots.support(var1.getBoundingBox()).above();
      }

      private void start() {
         this.old = Inv.selected();
         this.left = 2;
         this.life = 0;
         this.timer = 0;
         this.hitDone = false;
         this.landing.reset();
         this.base = null;
         HitResult var1 = mc.hitResult;
         this.enemy = var1 instanceof EntityHitResult var3 && var3.getEntity() instanceof LivingEntity var2 && Targets.enemy(var2) ? var2 : this.nearestEnemy();
         this.secondHit = false;
         this.left = 2;
         this.brokenId = -1;
         if (this.enemy != null) {
            this.base = this.baseNear(this.enemy);
            if (this.base != null) {
               this.step = this.next();
            } else if (!this.obsidian.value) {
               Notify.warn(this.name, "Kein Obsidian neben dem Gegner");
            } else if (this.placeObsidian(this.enemy) == 0) {
               Notify.warn(this.name, "Kein Platz für einen Crystal");
            }
         } else if (!(var1 instanceof BlockHitResult var5 && var5.getType() == Type.BLOCK)) {
            Notify.warn(this.name, "Schau auf einen Block oder einen Gegner");
         } else if (Act.crystalBase(var5.getBlockPos())) {
            if (this.wouldPop(var5.getBlockPos())) {
               Notify.warn(this.name, "Zu nah, du würdest sterben");
            } else {
               this.base = var5.getBlockPos();
               this.step = this.next();
            }
         } else if (!this.obsidian.value) {
            Notify.warn(this.name, "Kein Obsidian dort, und selbst setzen ist aus");
         } else {
            BlockPos var6 = Act.state(var5.getBlockPos()).canBeReplaced() ? var5.getBlockPos() : var5.getBlockPos().relative(var5.getDirection());
            if (this.wouldPop(var6)) {
               Notify.warn(this.name, "Zu nah, du würdest sterben");
            } else {
               InteractionHand var7 = Crystal.hold(Items.OBSIDIAN);
               if (var7 == null) {
                  Notify.bad(this.name, "Kein Obsidian in der Hotbar");
               } else if (!Act.use(var5, var7)) {
                  Notify.warn(this.name, "Obsidian ließ sich dort nicht setzen");
               } else {
                  this.base = var6;
                  this.step = 0;
                  this.timer = this.obsDelay.i();
               }
            }
         }
      }

      private int placeObsidian(LivingEntity var1) {
         BlockPos var2 = this.ground(var1);
         double var3 = mc.player.blockInteractionRange();

         record Spot(BlockPos p, BlockHitResult hit, float d) {
         }
         ArrayList<Spot> var5 = new ArrayList<>();
         boolean var6 = false;
         boolean var7 = false;

         for (int var8 = -1; var8 <= 0; var8++) {
            for (int var9 = -2; var9 <= 2; var9++) {
               for (int var10 = -2; var10 <= 2; var10++) {
                  if (var9 != 0 || var10 != 0) {
                     BlockPos var11 = var2.offset(var9, var8, var10);
                     if (Act.state(var11).canBeReplaced()
                        && Act.state(var11.above()).isAir()
                        && Act.free(var11)
                        && Act.free(var11.above())
                        && Act.free(var11.above(2))
                        && !Spots.coming(var11)) {
                        BlockHitResult var12 = Act.placeHit(var11);
                        if (var12 != null && !(var12.getLocation().distanceTo(mc.player.getEyePosition()) > var3) && Act.breakable(var11)) {
                           if (this.wouldPop(var11)) {
                              var6 = true;
                           } else {
                              float var13 = Dmg.explosionAt(var1, var1.position(), spot(var11), 6.0F, var11);
                              if (!this.both(var1, var11, var13)) {
                                 var7 = true;
                              } else {
                                 var5.add(new Spot(var11.immutable(), var12, var13 * this.side(var1, var11)));
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         if (var5.isEmpty()) {
            if (var6) {
               Notify.warn(this.name, "Zu nah, du würdest sterben");
            } else if (var7) {
               Notify.warn(this.name, "Zu weit weg, beide Crystals würden ihn nicht erreichen");
            }

            return !var6 && !var7 ? 0 : -1;
         } else {
            var5.sort((var0, var1x) -> Float.compare(var1x.d(), var0.d()));
            InteractionHand var14 = Crystal.hold(Items.OBSIDIAN);
            if (var14 == null) {
               Notify.bad(this.name, "Kein Obsidian in der Hotbar");
               return -1;
            }

            for (Spot var16 : var5.subList(0, Math.min(5, var5.size()))) {
               if (Act.use(var16.hit(), var14)) {
                  this.base = var16.p();
                  this.step = 0;
                  this.timer = this.obsDelay.i();
                  this.life = 0;
                  return 1;
               }
            }

            return 0;
         }
      }
   }

   public static class AutoTTap extends Module {
      /** Strafe pro Grad Schwenk bis dorthin, wo er nach dem ersten Crystal hinfliegt. */
      private static final float W1 = 0.4F;
      /** Wie stark der Schwenk von Obsidian 1 zu Obsidian 2 zählt. */
      private static final float W2 = 0.5F;
      /** So viel Schaden soll der dritte Crystal laut Vorhersage noch machen. */
      private static final float K = 12.5F;
      /** So lange wartet der letzte Crystal höchstens, bis der Gegner wieder herunterkommt. */
      private static final int FALL = 40;
      /** So lange nach der Landung lohnt sich der letzte Crystal noch. Später ist er weg oder hat ein neues Totem. */
      private static final int GROUND = 8;
      /** So viele Blöcke müssen über seinem Kopf frei sein. Bei nur einem kommt er nicht hoch genug, kein Totem platzt. */
      private static final double AIR = 2.0;
      private final Landing landing = new Landing();
      private final Setting.Bool land;
      private final Human.Gate gate = new Human.Gate();
      private static final int HIT1 = 0;
      private static final int OBS1 = 1;
      private static final int CRY1 = 2;
      private static final int BRK1 = 3;
      private static final int HIT2 = 4;
      private static final int OBS2 = 5;
      private static final int CRY2 = 6;
      private static final int BRK2 = 7;
      private static final String[] STEPS = new String[]{
         "Erster Schlag", "Obsidian 1", "Crystal 1", "Crystal 1 sprengen", "Schlag in der Luft", "Obsidian 2", "Letzte Crystals", "Letzte Crystals sprengen"
      };
      private final Setting.Mode start;
      private final Setting.Mode hit1;
      private final Setting.Mode hit2;
      private final Setting.Key key;
      private final Setting.Num range;
      private final Setting.Num afterHit;
      private final Setting.Num obs1;
      private final Setting.Num place1;
      private final Setting.Num break1;
      private final Setting.Num afterHit2;
      private final Setting.Num obs2;
      private final Setting.Num place2;
      private final Setting.Num break2;
      private final Setting.Num minDmg;
      private final Setting.Num speed;
      private final Setting.Num timeout;
      private final Setting.Bool waitHurt;
      private final Setting.Bool safe;
      private final Setting.Bool lastNoTotem;
      private final Setting.Bool rotate;
      private final Setting.Bool follow;
      private Setting.Bool lightNoSprint;
      private boolean dtap;
      private boolean dtSword;
      private int held;
      private final Setting.Bool sprint;
      private final Setting.Bool noPop;
      private final Setting.Bool refill;
      private final Setting.Bool hopeless;
      private final Setting.Bool debug;
      private final Setting.Bool after;
      private final Setting.Bool redo;
      private final Setting.Bool around;
      private final Setting.Bool learn;
      private int sinceBlow;
      private boolean walking;
      private boolean sprintKey;
      private int eta;
      private int charging;
      private int airborne;
      private int extra;
      private boolean weak;
      private boolean sprintNoKb;
      private int noSprint;
      private int dtSlot = -1;
      private LivingEntity enemy;
      private BlockPos base;
      private Vec3 velAtHit = Vec3.ZERO;
      private boolean noHit;
      private boolean firstChecked;
      private double hitExtra;
      private int step = -1;
      private int timer;
      private int life;
      private int crystals;
      private int old = -1;
      private int brokenId = -1;
      private int waited;
      private int pops;
      private int repick;
      private BlockPos wanted;
      private long struck;
      private int sinceSecond;
      private boolean planning;
      private float best;
      private float firstHit;
      private boolean was;
      private boolean ours;
      private String why = "";
      private List<Spots.State> flight;
      private int soonest;

      public AutoTTap() {
         super(
            "Auto T-Tap",
            Category.CRYSTAL,
            false,
            "Nach deinem Schlag: Obsidian und Crystal (erstes Totem), Schlag in der Luft mit Totem oder Axt, dann Obsidian und zwei Crystals (zweites Totem, dann tot). Nur gegen Gegner ohne Explosionsschutz."
         );
         this.words = "T-Tap TTap Triple Tap Doppel Pop";
         this.start = this.mode("Start", 0, "Nach deinem Schlag", "Mit Taste").main();
         this.key = this.bind("Taste", 66).main();
         this.key.when(() -> this.start.is(1));
         this.hit1 = this.mode("Erster Schlag", 1, "Automatisch", "Schwert", "Totem", "Axt")
            .<Setting>main()
            .<Setting>when(() -> this.start.is(1))
            .tip(
               "Automatisch: gegen starke Rüstung (Netherite mit Schutz) mit dem Totem, sonst mit dem Schwert. Nach einem schwachen Schlag zählt der erste Crystal fast ganz"
            );
         this.sprint = this.bool("Erster Schlag mit Sprint", true)
            .<Setting>main()
            .<Setting>when(() -> this.start.is(1))
            .tip("Läuft kurz an und schlägt erst, wenn der Schlag voll aufgeladen ist. Nur dann gibt es den Sprint-Rückstoß");
         this.lightNoSprint = this.bool("Ohne Sprint gegen leichte Rüstung", false)
            .<Setting>main()
            .<Setting>when(() -> this.start.is(1) && this.sprint.value)
            .tip("Ohne Netherite fliegt er mit Sprint zu weit weg. Dann schlägt es normal");
         this.hit2 = this.mode("Schlag in der Luft mit", 1, "Totem, sonst Axt", "Axt, sonst Totem", "Schwert").main();
         this.range = this.num("Gegner bis", 4.5, 2.0, 6.0, 0.5, "Blöcke").main();
         this.header("Sicherheit").more();
         this.safe = this.bool("Nicht, wenn ich davon sterben würde", true)
            .<Setting>more()
            .tip("Mit Totem in der Hand ist ein eigener Pop erlaubt, nur Sterben nicht");
         this.lastNoTotem = this.bool("Letzter Crystal nur, wenn er kein Totem mehr hält", false)
            .<Setting>more()
            .tip("Ist er tot oder hält er noch ein Totem, hört es auf");
         this.minDmg = this.num("Jeder Crystal mindestens", 3.0, 0.0, 20.0, 0.5, "Schaden").more();
         this.noPop = this.bool("Abbrechen, wenn der erste Crystal kein Totem platzen lässt", true).more();
         this.hopeless = this.bool("Nach dem Dtap aufhören, wenn der letzte Crystal nicht reicht", true)
            .<Setting>more()
            .tip("Rechnet nach dem zweiten Crystal nach, ob der letzte ihn noch besiegt, bevor er landet");
         this.refill = this.bool("Abbrechen, wenn er Totems nachlegt", false)
            .<Setting>more()
            .tip("Übungs-Bots legen endlos Totems nach. Ist das an, hört es bei ihnen nach dem ersten Pop auf");
         this.land = this.bool("Abbrechen, wenn er wieder am Boden ist", true)
            .<Setting>more()
            .tip("Sobald er nach dem Hochschlagen landet, kommt kein Crystal mehr. Gilt für Dtap und T-Tap");
         this.header("Zeiten").more();
         this.waitHurt = this.bool("Auf die Schutzzeit achten", true)
            .<Setting>more()
            .tip("Nach jedem Treffer ist der Gegner einen halben Moment geschützt. Schläge und Crystals kommen dann so, dass ihr Schaden auch zählt");
         this.afterHit = this.num("Nach dem ersten Schlag", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.obs1 = this.num("Nach Obsidian 1", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.place1 = this.num("Nach Crystal 1", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.break1 = this.num("Nach dem Sprengen", 1.0, 0.0, 20.0, 1.0, "Ticks").more();
         this.afterHit2 = this.num("Nach dem Schlag in der Luft", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.obs2 = this.num("Nach Obsidian 2", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.place2 = this.num("Nach jedem letzten Crystal", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.break2 = this.num("Zwischen den letzten zwei", 1.0, 0.0, 20.0, 1.0, "Ticks").more();
         this.timeout = this.num("Abbruch ohne Fortschritt nach", 40.0, 10.0, 100.0, 5.0, "Ticks").more();
         this.follow = this.bool("Hinterherlaufen", true)
            .<Setting>more()
            .tip("Fliegt er nach dem Schlag weg, läufst du kurz hinterher. So bleiben Obsidian, Crystals und der Schlag in der Luft in Reichweite");
         this.around = this.bool("Beste Seite zum Schlagen suchen", true)
            .<Setting>more()
            .tip("Rechnet vor dem Schlag aus, von welcher Seite der ganze Ablauf klappt, zum Beispiel weg von einem Loch, und läuft dafür kurz um ihn herum. Nur wenn der Client selbst schlägt");
         this.redo = this.bool("Klappt es nicht, noch einmal zuschlagen", true)
            .<Setting>more()
            .tip("Reicht von der Stelle aus kein Crystal oder steht er zu früh wieder, läufst du ran und schlägst ihn neu hoch. Höchstens zweimal");
         this.after = this.bool("Danach Totem in die Hand", true).<Setting>more().tip("Sobald der letzte Crystal gesprengt ist, nimmst du ein Totem aus der Hotbar in die Hand");
         this.header("Lernen").more();
         this.learn = this.bool("Beim Zocken dazulernen", true)
            .<Setting>more()
            .tip("Merkt sich je Server, ob die Crystals wie ausgerechnet gepoppt haben und wie lange der Server braucht, und je Spieler, wie er sich bewegt. Danach wird genauer gerechnet. Bleibt nur auf deinem PC");
         this.action("Gelerntes", "Vergessen", () -> {
            allahclient.util.Learn.forget();
            Notify.good(this.name, "Alles Gelernte ist gelöscht");
         }).more();
         this.header("Drehen").more();
         this.rotate = this.bool("Kamera mitdrehen", true).<Setting.Bool>van(1.0).more();
         this.speed = this.num("Drehtempo", 720.0, 90.0, 1800.0, 10.0, "°/s").<Setting>more().when(() -> this.rotate.value);
         this.debug = this.bool("Ablauf ins Log schreiben", false).<Setting>more().tip("Nur für die Fehlersuche. Steht nur in deiner eigenen latest.log");
      }

      @Override
      public String info() {
         return this.step >= 0 ? Lang.t(STEPS[this.step]) : "";
      }

      @Override
      public void onDisable() {
         this.finish();
      }

      @Override
      public void onTotemPop(LivingEntity var1) {
         if (this.step >= 0 && var1 == this.enemy) {
            this.pops++;
            if (!this.proofs.isEmpty()) {
               allahclient.util.Learn.shot(this.proofs.remove(0)[1], true);
            }

            if (!this.hopes.isEmpty()) {
               this.hopes.remove(0);
            }

            // Das geplatzte Totem verschwindet bei mir erst etwas später aus seiner Hand
            this.extra = 0;
            log("Totem " + this.pops + " geplatzt");
         }
      }

      @Override
      public void onAttack(Entity var1) {
         if (!this.ours && this.step < 0) {
            this.sprintNoKb = mc.player.isSprinting() && Inv.enchant(mc.player.getMainHandItem(), Enchantments.KNOCKBACK) == 0;
            // Den Sprint-Rückstoß gibt es nur bei vollem Schlag
            this.hitExtra = mc.player.getAttackStrengthScale(0.5F) > 0.9F ? Spots.extraKnock() : 0.0;
            this.weak = var1 instanceof LivingEntity e && Spots.lift(e, 0, this.hitExtra) < this.liftNeeded(e);
            this.firstHit = var1 instanceof LivingEntity var2 ? Dmg.meleeRaw(mc.player, var2) : 0.0F;
            this.hurt = var1 instanceof LivingEntity e && Dmg.protectedFor(e) <= 0 ? Dmg.melee(mc.player, e) : 0.0F;
            this.hurtTick = Inv.now();
         }
      }

      @Override
      public void afterAttack(Entity var1) {
         if (!this.ours && this.step < 0 && this.start.is(0) && this.sprintNoKb && var1 instanceof LivingEntity var2 && this.fresh(var2)) {
            this.begin(var2);
            log(
               String.format(
                  Locale.ROOT,
                  "Start nach deinem Schlag. Gegner: Rüstung %.0f, Härte %.0f, Rückstoß-Schutz %.1f%s",
                  Dmg.armor(var2),
                  Dmg.toughness(var2),
                  Spots.kbRes(var2),
                  Dmg.strongArmor(var2) ? ", starke Rüstung" : ""
               )
            );
            this.step = 1;
            this.timer = this.afterHit.i();
            if (this.weak && (OLD || !this.noPop.value)) {
               // So käme er nicht hoch genug: den ersten Schlag gleich noch einmal richtig machen
               log("Dein Schlag hebt ihn zu wenig, ich schlage noch einmal mit Sprint");
               this.step = 0;
               this.timer = 0;
            }
         }
      }

      private static void log(String var0) {
         Crystal.AutoTTap var1 = Modules.get(Crystal.AutoTTap.class);
         if (var1 != null && (var1.debug.value || Boolean.getBoolean("allahclient.ttapdebug"))) {
            AllahClient.LOG.info("[Auto T-Tap] t{} {}", Inv.now(), var0);
         }
      }

      /** Kommt er auf, bevor Obsidian, Crystal und Sprengen in Ruhe fertig wären? Dann ohne Pausen. */
      /** Solange er noch lange genug fliegt, kann beim Hinterherlaufen ein Platz frei werden. */
      private boolean tooLate() {
         if (this.sinceSecond > FALL || this.enemy.onGround()) {
            return true;
         }

         for (int k = 1; k <= 5 + Spots.lag(); k++) {
            if (this.stands(Spots.server(this.enemy, k))) {
               return true;
            }
         }

         return false;
      }

      private boolean landsSoon() {
         if (this.enemy == null || this.enemy.onGround()) {
            return false;
         }

         for (int k = 1; k <= 9; k++) {
            if (this.stands(Spots.server(this.enemy, k))) {
               return true;
            }
         }

         return false;
      }

      private void go(int var1, int var2) {
         if (var1 == 1) {
            this.struck = Inv.now();
         } else if (!this.dtap && (var1 == 2 || var1 == 3)) {
            // Der erste Crystal muss ihn treffen, solange er noch oben ist. Verlorene Ticks wieder aufholen
            var2 = (int)Math.min(var2, Math.max(0L, this.struck + (var1 == 2 ? 4 : 6) - Inv.now()));
         }

         if (!this.dtap && var1 >= 5 && var2 > 0 && this.landsSoon()) {
            var2 = 0;
         }

         log(STEPS[this.step] + " -> " + STEPS[var1]);
         this.step = var1;
         this.timer = var2;
         this.life = 0;
         this.waited = 0;
         this.best = 0.0F;
         this.noSprint = 0;
         if (mc.player != null && this.enemy != null) {
            this.preselect();
         }
      }

      /** Hier hätte er schon poppen müssen: Die Rechnung war zu knapp. */
      private void prove(long until) {
         while (!this.proofs.isEmpty() && this.proofs.get(0)[0] <= until) {
            allahclient.util.Learn.shot(this.proofs.remove(0)[1], false);
         }
      }

      public boolean learns() {
         return this.learn.value;
      }

      private void finish() {
         this.releaseSprint();
         if (this.blown > 0 && this.enemy != null) {
            this.prove(Inv.now() - Spots.lag() - 1L);
            this.proofs.clear();
            allahclient.util.Learn.done(this.pops >= (this.dtap ? 2 : 3) || !this.enemy.isAlive());
            this.blown = 0;
         }

         this.step = -1;
         this.enemy = null;
         this.base = null;
         this.timer = 0;
         this.life = 0;
         this.crystals = 0;
         this.old = -1;
         this.brokenId = -1;
         this.waited = 0;
      }

      private void abort(String var1) {
         Notify.warn(this.name, var1);
         log("Abbruch bei " + STEPS[Math.max(0, this.step)] + ": " + var1);
         if (this.enemy != null && this.enemy.isAlive() && this.pops == 0 && this.start.is(0) && this.firstHit >= 4.0F && Dmg.strongArmor(this.enemy)) {
            Notify.warn(this.name, "Tipp: Gegen starke Rüstung zuerst mit dem Totem schlagen, dann zählt der erste Crystal fast ganz");
         }

         this.finish();
      }

      private void done() {
         boolean var1 = this.enemy != null && !this.enemy.isAlive();
         if (var1) {
            Notify.good(this.name, this.pops > 0 ? Lang.f("%s Totems geplatzt, dann besiegt", this.pops) : "Besiegt");
         }

         log("Fertig: " + this.pops + " Totems, " + (var1 ? "besiegt" : "lebt noch"));
         if (!var1 && !this.dtap && this.pops == 0 && this.enemy != null && this.start.is(0) && this.firstHit >= 4.0F && Dmg.strongArmor(this.enemy)) {
            Notify.warn(this.name, "Tipp: Gegen starke Rüstung zuerst mit dem Totem schlagen, dann zählt der erste Crystal fast ganz");
         }

         this.finish();
      }

      private boolean ready(LivingEntity var1) {
         if (!ServerGate.allowed()) {
            return false;
         }

         if (var1 == mc.player || !var1.isAlive() || !Targets.enemy(var1) || Act.distance(var1) > this.range.get()) {
            return false;
         }

         int obsidian = Crystal.count(Items.OBSIDIAN);
         int crystals = Crystal.count(Items.END_CRYSTAL);
         boolean enough = obsidian >= 1 && crystals >= 2;
         if (!this.dtap && enough && (obsidian < 2 || crystals < 3)) {
            Notify.warn(this.name, "T-Tap braucht 3 Crystals und 2 Obsidian, mache Dtap");
            log("Zu wenig für T-Tap (" + crystals + " Crystals, " + obsidian + " Obsidian), mache Dtap");
            this.dtap = true;
            this.dtSword = true;
         }

         // Ob es bei dieser Rüstung und an dieser Stelle geht, rechnet der Plan selbst aus
         if (enough && !OLD && this.noPop.value) {
            return true;
         }

         if (!this.dtap && Spots.kbRes(var1) < 0.25) {
            Notify.warn(this.name, "Kein Netherite, T-Tap nur gegen Netherite. Nimm Dtap");
            log("Gegner ohne Netherite, kein T-Tap");
            return false;
         }

         if (!this.dtap && Crystal.AutoDtap.blast(var1) > 0) {
            Notify.warn(this.name, "Gegner hat Explosionsschutz, T-Tap geht nicht");
            log("Gegner hat Explosionsschutz, kein T-Tap");
            return false;
         }

         if (enough) {
            return airAbove(var1, AIR) || this.low();
         }

         StringBuilder var2 = new StringBuilder();

         for (int var3 = 0; var3 < 9; var3++) {
            var2.append(var3).append('=').append(Inv.get(var3).getItem()).append(' ');
         }

         log("Hotbar: " + var2 + "Nebenhand=" + mc.player.getOffhandItem().getItem());
         Notify.bad(this.name, "Mindestens 2 Crystals und 1 Obsidian in die Hotbar");
         return false;
      }

      /** Start nach dem eigenen Schlag: immer erst als T-Tap prüfen, auch wenn der letzte Ablauf ein Dtap war. */
      private boolean fresh(LivingEntity e) {
         this.dtap = false;
         return this.ready(e);
      }

      private boolean low() {
         Notify.warn(this.name, "Über ihm ist kein Platz, er kann nicht hochfliegen");
         log("Über ihm ist kein Platz");
         return false;
      }

      /** Sind über seinem Kopf so viele Blöcke frei? */
      private static boolean airAbove(LivingEntity e, double blocks) {
         AABB b = e.getBoundingBox().deflate(0.01);
         return mc.level.noCollision(new AABB(b.minX, b.maxY, b.minZ, b.maxX, b.maxY + blocks, b.maxZ));
      }

      private void begin(LivingEntity var1) {
         this.landing.reset();
         this.held = 0;
         this.enemy = var1;
         this.poor = 0;
         this.old = Inv.selected();
         this.life = 0;
         this.crystals = 0;
         this.brokenId = -1;
         this.base = null;
         this.dtSlot = -1;
         this.timer = 0;
         this.waited = 0;
         this.pops = 0;
         this.repick = 0;
         this.wanted = null;
         this.charging = 0;
         this.airborne = 0;
         this.velAtHit = var1.getDeltaMovement();
         this.noHit = false;
         this.firstChecked = false;
         this.brain.reset();
         this.classic = false;
         this.lame = 0;
         this.stall = 0;
         this.swings = 0;
         this.chase = 0;
         this.noSwing = 0L;
         this.misses = 0;
         this.tries = 0;
         this.hitAt = Inv.now();
         this.circling = 0;
         this.side = -1;
         java.util.Arrays.fill(this.worthAt, -100L);
         this.hopes.clear();
         this.proofs.clear();
         this.blown = 0;
         this.placed.clear();
         this.lastAttack = Inv.now();
         this.idle = 0;
         this.standing = 0;
         this.flown = false;
      }

      private boolean onBox(EndCrystal var1) {
         Vec3 var2 = mc.player.getEyePosition();
         Vec3 var3 = var2.add(Rot.look().scale(mc.player.entityInteractionRange()));
         AABB var4 = var1.getBoundingBox();
         return var4.contains(var2) || var4.clip(var2, var3).isPresent();
      }

      private boolean aimedBox(EndCrystal var1) {
         if (!this.rotate.value) {
            return true;
         }

         Vec3 var2 = Act.point(var1);
         if (var2 == null) {
            return false;
         }

         Rot.look(() -> var2, this.turn(), 0.0, 26, 0.0);
         return Act.looksAt(var1);
      }

      private float bestFirst(boolean var1) {
         double var2 = var1 ? 0.4 : 0.0;
         double var4 = var1 ? (this.sprints() && this.sprint.value ? Math.max(0.5, Spots.extraKnock()) : Spots.extraKnock()) : 0.0;
         int var6 = this.obs1.i() + this.place1.i() + 3;
         Spots.State var7 = Spots.state(this.enemy, var6, var2, var4);
         this.flight = Spots.path(this.enemy, var6 + 8, var2, var4);
         this.soonest = var6 - 1;
         // Jetzt steht er noch im Weg, nach dem Schlag nicht mehr
         this.planning = true;
         List<Crystal.AutoTTap.Pick> var8 = this.picks(this.enemy, var7.pos(), var7.vel(), false, null);
         this.planning = false;
         float var9 = 0.0F;

         for (Crystal.AutoTTap.Pick var11 : var8) {
            var9 = Math.max(var9, var11.dmg());
         }

         return var9;
      }

      public boolean running() {
         return this.step >= 0;
      }

      public void trigger() {
         this.trigger(false);
      }

      public void trigger(boolean var1) {
         this.trigger(var1, true);
      }

      public void trigger(boolean var1, boolean var2) {
         if (this.step < 0) {
            this.dtap = var1;
            this.dtSword = var2;
            LivingEntity var3 = mc.hitResult instanceof EntityHitResult var5 && var5.getEntity() instanceof LivingEntity var4 && Targets.enemy(var4)
               ? var4
               : this.nearest();
            if (var3 == null) {
               Notify.warn(this.name, "Kein Gegner in der Nähe");
            } else if (this.ready(var3)) {
               this.begin(var3);
               this.step = 0;
               this.timer = Human.extra(Human.reachSlack(var3, Math.min(this.range.get(), mc.player.entityInteractionRange())));
               log("Start mit der Taste");
            }
         }
      }

      @Override
      public void onTick() {
         boolean var1 = this.start.is(1) && this.key.down();
         if (var1 && !this.was && this.step < 0) {
            this.trigger();
         }

         this.was = var1;
         this.run();
      }

      // ---- Neuer Ablauf: jeden Tick alles vorausrechnen, dann genau den nächsten Schritt machen

      private static final boolean OLD = Boolean.getBoolean("allahclient.oldttap");
      private final Planner brain = new Planner();
      /** Gesprengte Crystals, bei denen ein Pop zu erwarten ist, der noch nicht angekommen ist. */
      private final List<Long> hopes = new ArrayList<>();
      /** Dasselbe zum Lernen: wann gesprengt und wie viel Schaden laut Rechnung übrig war. */
      private final List<double[]> proofs = new ArrayList<>();
      private int blown;
      /** Crystals, die ich gesetzt habe und noch nicht sehe. */
      private final java.util.Map<BlockPos, Long> placed = new java.util.HashMap<>();
      private long lastBlast;
      private long lastAttack;
      private float hurt;
      private long hurtTick;
      private int idle;
      private int standing;
      private boolean flown;
      private boolean classic;
      private int lame;
      /** So viel Luft war beim letzten Crystal zwischen ihm und dem Platz. */
      private double gapAt;
      /** So oft hintereinander nichts getan, obwohl gleich etwas dran war. */
      private int stall;
      /** Schläge in der Luft seit dem letzten Crystal. */
      private int swings;
      /** So lange laufe ich ihm vor dem Schlag schon hinterher. */
      private int chase;
      private long noSwing;
      /** Wie oft ich nach einem Fehlschlag schon noch einmal zugeschlagen habe. */
      private int tries;
      /** Wann mein letzter Schlag war, der ihn hochheben soll. */
      private long hitAt;
      private float drift;
      private static final boolean TRACE = Boolean.getBoolean("allahclient.ttaptrace");
      private int misses;

      private void smart() {
         Pvp.busy = Math.max(Pvp.busy, 2);
         long now = Inv.now();
         if (this.enemy == null || mc.gui.screen() != null) {
            this.finish();
            return;
         }

         if (!this.enemy.isAlive()) {
            this.done();
            return;
         }

         if (this.refill.value && this.pops > 0 && this.pops + this.held(this.enemy) > 2 && ++this.extra > 4) {
            this.abort("Er hat Totems nachgelegt und würde überleben");
            return;
         }

         int lag = Spots.lag();
         this.hopes.removeIf(t -> now - t > lag + 1);
         this.prove(now - lag - 4L);
         int goal = 3 - this.pops - this.hopes.size();
         // Beim Dtap ist der dritte nur eine Zugabe, wenn er sicher noch einmal poppt
         boolean bonus = this.dtap && goal == 1;
         if (this.dtap && goal > 1) {
            goal--;
         }

         Flight him = Spots.ahead(this.enemy, 0);
         if (!him.ground) {
            this.flown = true;
            this.standing = 0;
         } else if (this.flown) {
            this.standing++;
         }

         if (goal <= 0) {
            this.stopWalk();
            this.guard();
            if (this.pops >= 3 || this.hopes.isEmpty()) {
               this.done();
            }

            return;
         }

         if (this.hitAt == this.lastAttack && now - this.lastAttack == lag + 4L && !Dmg.landed(this.enemy)) {
            // Der Server hat den Schlag nicht gezählt
            if (++this.misses > 2) {
               this.abort("Dein Schlag kam nicht an");
            } else {
               log("Schlag kam nicht an, noch einmal");
               this.brain.reset();
               this.step = HIT1;
               this.timer = 0;
            }

            return;
         }

         if (++this.life > 130 || this.blown >= 5) {
            this.abort(this.blown > 1 ? "Der letzte Crystal würde nicht reichen, nach dem Dtap aufgehört" : "Er ist wieder am Boden");
            return;
         }

         Planner b = this.brain;
         b.enemy = this.enemy;
         b.goal = goal;
         float life = this.effHealth(this.enemy);
         if (!this.hopes.isEmpty()) {
            life = 10.0F;
         } else if (now - this.hurtTick < lag) {
            life -= this.hurt;
         }

         b.health = life;
         b.prot = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
         b.last = Dmg.shield(this.enemy);
         int wait = this.blown > 0 ? 0 : Math.max(0, (int)(this.afterHit.get() - (now - this.lastAttack)));
         b.obsIn = Math.max(wait, this.ready(Items.OBSIDIAN) ? 0 : 1);
         b.cryIn = Math.max(wait, this.ready(Items.END_CRYSTAL) ? 0 : 1);
         this.feed(b, now, lag);
         int left = count(Items.END_CRYSTAL) + b.alive();
         if (left <= 0) {
            this.abort("Keine Crystals mehr in der Hotbar");
            return;
         }

         b.goal = Math.min(goal, left);
         b.block = mc.player.blockInteractionRange();
         b.reach = mc.player.entityInteractionRange();
         long t0 = System.nanoTime();
         boolean ok;

         try {
            ok = this.blown > 0 ? b.weigh() : b.think();
         } catch (RuntimeException e) {
            // Darf den Ablauf nie abbrechen: dann eben im nächsten Tick neu
            AllahClient.LOG.error("T-Tap rechnet falsch", e);
            b.reset();
            ok = false;
         }

         log(String.format(Locale.ROOT, "Ziel %d Leben %.1f Schutz %d/%.1f %.1f ms %s", goal, life, b.prot, b.last, (System.nanoTime() - t0) / 1.0E6, b.text()));
         if (TRACE) {
            log(b.trace());
            if (!ok) {
               log("Nichts: " + b.missing());
            }

            if (!b.broken().isEmpty()) {
               log("Alter Plan:" + b.broken());
            }
         }

         if (this.weak && this.blown == 0) {
            // Der Schlag hat ihn kaum gehoben. Nur wenn es so nicht für alle reicht, gleich noch einmal richtig
            this.weak = false;
            // Läuft er weg, kommt der zweite Schlag meistens nicht mehr hin: dann lieber mit dem arbeiten, was geht
            if ((!ok || b.value < (Math.hypot(him.ix, him.iz) > 0.05 ? 0.8 : goal - 0.3)) && this.stays()) {
               log("Dein Schlag hebt ihn zu wenig, ich schlage noch einmal mit Sprint");
               b.reset();
               this.step = HIT1;
               this.timer = 0;
               return;
            }
         }

         Planner.Shot s = b.plan[0];
         // Er steht schon länger wieder: nur noch weitermachen, wenn gleich sicher noch einer poppt
         if (this.land.value && this.flown && this.standing > Planner.GROUND && this.blown > 0 && (!ok || s.hit || s.soft || s.sure < 0.75 || s.at > 12)) {
            if (!this.retry("Er ist wieder am Boden")) {
               this.abort("Er ist wieder am Boden");
            }

            return;
         }

         if (!ok && this.flown && this.standing > 2 && this.hopes.isEmpty() && this.retry("Kein Plan mehr")) {
            return;
         }

         if (bonus && (!ok || s.hit || s.soft || s.sure < 0.6)) {
            this.stopWalk();
            this.guard();
            if (this.pops >= 2 || this.hopes.isEmpty()) {
               this.done();
            }

            return;
         }

         if (!ok || this.blown == 0 && (s.soft ? b.value < 0.8 : s.sure < 0.55)) {
            this.walkTo(b.goalX, b.goalZ, b.stop, true);
            if (this.blown == 0 && ++this.idle > 12) {
               if (this.retry("Der erste Crystal reicht so nicht")) {
                  return;
               }

               if (this.noPop.value) {
                  this.abort("Der erste Crystal würde ihn nicht poppen, darum gar nicht erst gesetzt");
               } else {
                  this.classic = true;
                  this.step = OBS1;
               }
            } else if (this.rotate.value) {
               this.track();
            }

            return;
         }

         this.idle = 0;
         if (b.prot > 0 || s.at > 4) {
            this.stall = 0;
         } else if (++this.stall > 7) {
            // Der Plan schiebt sich von Tick zu Tick weiter: dann ohne das, was gerade nicht geht
            this.stall = 0;
            Planner.Shot n = b.shots > 1 ? b.plan[1] : null;
            log("Es geht nicht voran, plane um");
            if (s.hit) {
               this.noSwing = now + 15L;
            } else if (this.fresh(s.spot.pos()) == null) {
               b.avoid(s.spot.pos(), 10);
            } else if (n != null && !n.hit) {
               b.avoid(n.spot.pos(), 10);
            }

            return;
         }

         int before = this.blown;
         this.play(b, s);
         if (this.step >= 0) {
            // Gerade gesprengt: gleich dahin, wo er jetzt hinfliegt
            boolean on = this.blown > before && s.go;
            this.walkTo(on ? s.gx : b.goalX, on ? s.gz : b.goalZ, b.stop, !(s.hit && s.at < 4));
         }
      }

      /** Hole ich ihn bald ein, wenn er so weiterläuft? Fällt er tief hinunter oder rennt er mir davon, gibt es keinen zweiten Anlauf. */
      private boolean stays() {
         // Auf längeren Strecken springe ich mit, das ist schneller
         double run = (mc.player.distanceTo(this.enemy) > 5.0F ? 0.33 : 0.27) * mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / (mc.player.isSprinting() ? 0.13 : 0.1);

         for (int k = 0; k <= 44; k++) {
            Flight f = Spots.ahead(this.enemy, k);
            if (f.ground) {
               if (Math.abs(f.y - mc.player.getY()) >= 2.0) {
                  return false;
               }

               if (Math.hypot(f.x - mc.player.getX(), f.z - mc.player.getZ()) < 2.8 + run * Math.max(0, k - 3)) {
                  return true;
               }
            }
         }

         return false;
      }

      /** Von hier geht es nicht: noch einmal ran und richtig schlagen, höchstens zweimal. */
      private boolean retry(String why) {
         if (!this.redo.value || this.dtap || this.tries >= 2 || !this.noPop.value || mc.player.distanceTo(this.enemy) > 13.0F || Math.abs(this.enemy.getY() - mc.player.getY()) > 2.0 || count(Items.END_CRYSTAL) < 1 || !this.stays()) {
            return false;
         }

         this.tries++;
         this.circling = 0;
         this.side = -1;
         java.util.Arrays.fill(this.worthAt, -100L);
         log(why + ", ich laufe noch einmal ran und schlage neu");
         this.stopWalk();
         this.brain.reset();
         this.step = HIT1;
         this.timer = 0;
         this.life = 0;
         this.idle = 0;
         this.standing = 0;
         this.flown = false;
         this.weak = false;
         this.charging = 0;
         this.airborne = 0;
         this.waited = 0;
         this.chase = 0;
         this.swings = 0;
         this.stall = 0;
         this.misses = 0;
         return true;
      }

      /** Alles, was für den Plan sonst noch zählt: Einstellungen, mein Leben, meine Waffe, was schon liegt. */
      private void feed(Planner b, long now, int lag) {
         b.first = this.blown == 0;
         b.gapObs[0] = (int)this.obs1.get();
         b.gapObs[1] = (int)this.obs2.get();
         b.gapCry[0] = (int)this.place1.get();
         b.gapCry[1] = (int)this.place2.get();
         b.gapBlow[0] = (int)this.break1.get();
         b.gapBlow[1] = (int)this.break2.get();
         b.mine0 = this.safe.value ? Dmg.health(mc.player) : -1.0F;
         b.saves = !Dmg.holdsTotem(mc.player) ? 0 : Modules.get(Combat.AutoTotem.class).enabled() ? 1 + Inv.count(Items.TOTEM_OF_UNDYING) : 1;
         b.myProt = Dmg.protectedFor(mc.player);
         float shield = Dmg.shield(mc.player);
         b.myLast = shield >= 1000.0F ? 0.0F : shield;
         int w = this.weapon(new int[]{3, 4, 0}[this.hit2.value]);
         b.hitIn = w < 0 ? 99 : w == Inv.selected() && !Inv.changed() ? 0 : 1;
         // Zwischen zwei Crystals reicht ein Schlag. Jeder weitere kostet nur wieder eine halbe Sekunde
         b.strike = w < 0 || now < this.noSwing || this.swings > 0 ? 0.0F : rawHit(w);
         b.charge = w < 0 ? 5.0 : 20.0 / Math.max(0.5, 4.0 + Inv.attribute(Inv.get(w), EquipmentSlot.MAINHAND, Attributes.ATTACK_SPEED));
         b.rested = (int)Math.min(99L, now - this.lastAttack);
         this.crystals(b, now, lag);
         b.walk = this.follow.value;
         b.land = this.land.value;
         b.blocks = count(Items.OBSIDIAN);
      }

      // ---- Vor dem ersten Schlag: die beste Seite

      private static final int SIDES = 16;
      private static final boolean NOSIDE = Boolean.getBoolean("allahclient.noside");
      private final Planner scout = new Planner();
      private final double[] worth = new double[SIDES];
      private final long[] worthAt = new long[SIDES];
      private int circling;
      private int side;

      private static double angle(int i) {
         return i * Math.PI * 2.0 / SIDES;
      }

      /** Höhe, auf der ich dort stehen kann, höchstens ein Block Unterschied. NaN: kein Boden oder kein Platz. */
      private static double floor(double x, double y, double z) {
         for (double d : new double[]{0.0, 1.0, -1.0}) {
            AABB box = new AABB(x - 0.3, y + d, z - 0.3, x + 0.3, y + d + 1.8, z + 0.3).deflate(1.0E-3);
            if (mc.level.noCollision(mc.player, box) && !mc.level.noCollision(mc.player, box.move(0.0, -0.6, 0.0))) {
               return y + d;
            }
         }

         return Double.NaN;
      }

      /** Komme ich außen herum bis zu dieser Seite? So viele Schritte, unter 0: nein. */
      private int around(Flight him, int from, int to) {
         int d = Math.floorMod(to - from, SIDES);
         d = d > SIDES / 2 ? d - SIDES : d;

         for (int k = 1; k <= Math.abs(d); k++) {
            double a = angle(from + k * Integer.signum(d));
            if (Double.isNaN(floor(him.x + Math.cos(a) * 2.9, mc.player.getY(), him.z + Math.sin(a) * 2.9))) {
               return -1;
            }
         }

         return Math.abs(d);
      }

      /**
       * Rechnet jeden Tick für eine Seite aus, wie weit es nach einem Schlag von dort geht. Klappt es von woanders klar besser,
       * zum Beispiel weg vom Loch, laufe ich dahin. Wahr, solange ich noch unterwegs bin.
       */
      private boolean circle(int weapon) {
         if (OLD || NOSIDE || !this.noPop.value || !this.around.value || !this.follow.value || this.circling > 45 || !mc.player.onGround()) {
            return false;
         }

         int k = 1;
         while (k < 14 && !Spots.ahead(this.enemy, k).ground) k++;

         Flight him = new Flight().from(Spots.ahead(this.enemy, k));
         double dx = mc.player.getX() - him.x, dz = mc.player.getZ() - him.z, far = Math.sqrt(dx * dx + dz * dz);
         if (!him.ground || far > 6.0 || far < 0.2 || Math.abs(him.y - mc.player.getY()) > 2.0) {
            return false;
         }

         long now = Inv.now();
         int here = Math.floorMod((int)Math.round(Math.atan2(dz, dx) / angle(1)), SIDES), next = -1;
         // Läuft er weg, kostet jeder Umweg den Anschluss
         Flight soon = Spots.ahead(this.enemy, 0), then = Spots.ahead(this.enemy, 3);
         double run = ((then.x - soon.x) * -dx + (then.z - soon.z) * -dz) / far / 3.0;
         boolean leaves = run > 0.1;

         for (int i = 0; i < SIDES && next < 0; i++) {
            int j = Math.floorMod(here + (i % 2 == 0 ? i / 2 : -(i + 1) / 2), SIDES);
            if (now - this.worthAt[j] > (j == here ? 3L : 15L)) {
               next = j;
            }
         }

         if (next >= 0) {
            this.worth[next] = this.dream(him, next, weapon);
            this.worthAt[next] = now;
         }

         int goal = this.dtap ? 2 : 3 - this.pops, best = here;
         double top = now - this.worthAt[here] > 15L ? 0.0 : this.worth[here] + 0.4;
         if (top - 0.4 > goal - 0.4 || leaves && this.worth[here] > 0.9 && now - this.worthAt[here] <= 15L) {
            return false;
         }

         for (int j = 0; j < SIDES; j++) {
            if (j != here && now - this.worthAt[j] <= 15L && this.worth[j] > top) {
               int d = this.around(him, here, j);
               double v = d < 0 ? 0.0 : this.worth[j] - 0.08 * d + (j == this.side ? 0.15 : 0.0);
               if (v > top) {
                  top = v;
                  best = j;
               }
            }
         }

         if (best == here) {
            // Noch nicht alles gerechnet: kurz stehen bleiben und weiterrechnen
            boolean all = next < 0;
            this.circling++;
            return !all && !leaves && this.circling < 18 && this.worth[here] < goal - 1.0;
         }

         if (best != this.side) {
            log(String.format(Locale.ROOT, "Von hier %.2f, von Seite %d aus %.2f: laufe herum", this.worth[here], best - here, this.worth[best]));
         }

         this.side = best;
         this.circling++;
         int d = Math.floorMod(best - here, SIDES);
         // Immer nur zwei Seiten weiter, sonst liefe ich durch ihn durch
         int step = d > SIDES / 2 ? Math.max(d - SIDES, -2) : Math.min(d, 2);
         double a = angle(here + step);
         this.releaseSprint();
         this.walkTo(him.x + Math.cos(a) * 3.1, him.z + Math.sin(a) * 3.1, 0.3, false);
         return true;
      }

      /** So viele Pops sind nach einem Schlag von dieser Seite zu erwarten. */
      private double dream(Flight him, int from, int weapon) {
         double a = angle(from), x = him.x + Math.cos(a) * 2.7, z = him.z + Math.sin(a) * 2.7, y = floor(x, mc.player.getY(), z);
         if (Double.isNaN(y)) {
            return 0.0;
         }

         Planner b = this.scout;
         b.width = 3;
         b.then = 3;
         b.last3 = 2;
         b.enemy = this.enemy;
         this.feed(b, Inv.now(), Spots.lag());
         float raw = weapon < 0 ? 1.0F : rawHit(weapon);
         b.health = this.effHealth(this.enemy) - Dmg.reduce(this.enemy, raw);
         b.prot = this.waitHurt.value ? 11 : 0;
         b.last = raw;
         b.obsIn = b.cryIn = 1;
         b.first = true;
         b.rested = 0;
         b.goal = Math.min(this.dtap ? 2 : Math.max(1, 3 - this.pops), count(Items.END_CRYSTAL));

         try {
            return b.goal <= 0 ? 0.0 : b.imagine(him, new Vec3(x, y, z), this.sprints() ? Math.max(0.5, Spots.extraKnock()) : Spots.extraKnock());
         } catch (RuntimeException e) {
            AllahClient.LOG.error("T-Tap rechnet falsch", e);
            return 0.0;
         }
      }

      /** Dem Plan alle Crystals melden, die stehen oder gleich auftauchen. Gerade gesprengte reißen die anderen mit, das Bild weiß es nur noch nicht. */
      private void crystals(Planner b, long now, int lag) {
         b.clearCrystals();
         boolean late = this.blown > 0 && now - this.lastBlast < lag;

         for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EndCrystal && e.isAlive() && e.getId() != this.brokenId && !late && e.distanceToSqr(mc.player) < 100.0) {
               b.crystal(e.getX(), e.getY(), e.getZ(), 0);
               this.placed.remove(e.blockPosition().below());
            }
         }

         // Taucht er nicht auf, hat der Server ihn abgelehnt: gleich noch einmal
         if (this.placed.values().removeIf(t -> now - t > lag + 1)) {
            log(String.format(Locale.ROOT, "Der Crystal kam nicht, Luft war %.2f", this.gapAt));
         }

         this.placed.forEach((p, t) -> b.crystal(p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, (int)Math.max(1L, t + lag - now)));
      }

      private boolean ready(Item i) {
         return !Inv.changed() && (mc.player.getMainHandItem().is(i) || mc.player.getOffhandItem().is(i));
      }

      /** Mein Crystal auf diesem Obsidian, aber nicht der, den ich gerade schon gesprengt habe. */
      private EndCrystal fresh(BlockPos p) {
         EndCrystal c = Act.crystalOn(p);
         return c == null || c.getId() == this.brokenId ? null : c;
      }

      /** Den nächsten Schritt machen, oder wenn er noch nicht dran ist, schon hinschauen und das Richtige in die Hand nehmen. */
      private void play(Planner b, Planner.Shot s) {
         if (s.hit) {
            this.step = HIT2;
            this.swing(b, s.at);
            return;
         }

         BlockPos p = s.spot.pos();
         if (!Act.crystalBase(p)) {
            this.step = this.blown == 0 ? OBS1 : OBS2;
            this.lay(b, p, s.obs);
         } else if (this.fresh(p) == null && !this.placed.containsKey(p)) {
            this.step = this.blown == 0 ? CRY1 : CRY2;
            this.put(b, p, s.cry);
         } else {
            this.step = this.blown == 0 ? BRK1 : BRK2;
            Planner.Shot n = b.shots > 1 ? b.plan[1] : null;
            // Bis es knallt, ist noch Zeit: den nächsten Obsidian schon hinlegen
            if (n != null && !n.hit && n.obs >= 0 && n.obs < s.at && !Act.crystalBase(n.spot.pos())) {
               this.lay(b, n.spot.pos(), n.obs);
            } else {
               this.burst(b, s, p);
            }
         }
      }

      /** Schon auf die nächste Stelle schauen und das Richtige in die Hand nehmen. */
      private void ahead(Planner b, int i) {
         if (b.shots <= i) {
            return;
         }

         Planner.Shot n = b.plan[i];
         if (n.hit) {
            int w = this.weapon(new int[]{3, 4, 0}[this.hit2.value]);
            if (w >= 0 && w != Inv.selected()) {
               Inv.select(w);
            }

            this.track();
            return;
         }

         boolean there = Act.crystalBase(n.spot.pos());
         this.preselect(there ? Items.END_CRYSTAL : Items.OBSIDIAN);
         this.look(this.where(b, n.spot.pos(), there, there ? n.cry : n.obs));
      }

      /** Wohin ich gleich klicke. Geht es von hier noch nicht, dann so, wie es von der Stelle aus passt, an der ich dann bin. */
      private Vec3 where(Planner b, BlockPos p, boolean there, int in) {
         Vec3 eye = b.eyes(in);
         BlockHitResult h = there ? Act.face(p, eye, false) : Act.legitHit(p, false, eye);
         if (h == null) {
            h = there ? Act.face(p) : Act.legitHit(p, false, mc.player.getEyePosition(), 7.0);
         }

         return h != null ? h.getLocation() : there ? Act.top(p).getLocation() : Vec3.atCenterOf(p);
      }

      private void look(Vec3 to) {
         if (this.rotate.value) {
            Rot.look(() -> to, this.turn(), 0.0, 26);
            Rot.lead(this.brain.stride());
         }
      }

      private void lay(Planner b, BlockPos p, int in) {
         InteractionHand hand = Crystal.hold(Items.OBSIDIAN);
         if (hand == null) {
            this.abort("Kein Obsidian in der Hotbar");
            return;
         }

         BlockHitResult h = Act.legitHit(p, true);
         if (h == null) {
            if (in <= 0) {
               log("Hier geht gerade kein Klick: " + p.toShortString());
               b.avoid(p, 3);
            }

            this.look(this.where(b, p, false, in));
            return;
         }

         this.look(h.getLocation());
         BlockHitResult on = this.rotate.value ? Act.aimed(p) : h;
         if (in <= 0 && !Inv.changed() && on != null) {
            if (Act.use(on, hand)) {
               log("Obsidian gesetzt bei " + p.toShortString());
               this.base = p;
               this.stall = 0;
               this.preselect(Items.END_CRYSTAL);
            } else {
               log("Obsidian abgelehnt bei " + p.toShortString());
               b.avoid(p, 4);
            }
         } else if (in <= 0) {
            log("Obsidian: " + (Inv.changed() ? "Hand" : "Blick") + " noch nicht da");
         } else if (TRACE) {
            Vec3 l = Rot.look(), w = h.getLocation().subtract(mc.player.getEyePosition()).normalize();
            log(String.format(Locale.ROOT, "Obsidian %s in %d: Hand %s, Klick %s %s, Blick %.2f %.2f %.2f soll %.2f %.2f %.2f, trifft %s", p.toShortString(), in, this.ready(Items.OBSIDIAN),
               h.getBlockPos().toShortString(), h.getDirection(), l.x, l.y, l.z, w.x, w.y, w.z, on != null));
         }
      }

      private void put(Planner b, BlockPos p, int in) {
         InteractionHand hand = Crystal.hold(Items.END_CRYSTAL);
         if (hand == null) {
            this.abort("Keine Crystals in der Hotbar");
            return;
         }

         BlockHitResult h = Act.face(p);
         if (h == null) {
            if (in <= 0) {
               log("Oben geht gerade kein Klick: " + p.toShortString());
               b.avoid(p, 3);
            }

            this.look(this.where(b, p, true, in));
            return;
         }

         this.look(h.getLocation());
         BlockHitResult on = this.rotate.value ? Act.under(p) : h;
         if (in <= 0 && !Inv.changed() && on != null) {
            if (Act.use(on, hand)) {
               log("Crystal gesetzt bei " + p.toShortString());
               this.base = p;
               this.placed.put(p, Inv.now());
               this.gapAt = b.gap(p);
               this.stall = 0;
               Planner.Shot n = b.shots > 1 ? b.plan[1] : null;
               if (n != null && !n.hit && n.obs >= 0 && n.obs < b.plan[0].at) {
                  this.ahead(b, 1);
               } else {
                  this.look(Act.top(p).getLocation().add(0.0, 0.8, 0.0));
               }
            } else {
               log("Crystal abgelehnt bei " + p.toShortString());
               b.avoid(p, 2);
            }
         } else if (in <= 0) {
            log("Crystal: " + (Inv.changed() ? "Hand" : "Blick") + " noch nicht da");
         }
      }

      private void burst(Planner b, Planner.Shot s, BlockPos p) {
         EndCrystal c = this.fresh(p);
         Vec3 to = c == null ? null : Act.point(c);
         this.look(to != null ? to : Act.top(p).getLocation().add(0.0, 0.8, 0.0));
         if (c == null || s.at > 0) {
            return;
         }

         if (this.rotate.value && !Act.looksAt(c)) {
            log("Sprengen: Blick noch nicht da");
            return;
         }

         Flight f = Spots.ahead(this.enemy, 0);
         this.ours = true;

         try {
            Act.attack(c);
         } finally {
            this.ours = false;
         }

         log(String.format(Locale.ROOT, "Crystal gesprengt bei %s, Gegner %.2f %.2f %.2f, ich %.2f %.2f %.2f: %.1f von %.1f, roh %.1f", p.toShortString(), f.x, f.y, f.z, mc.player.getX(), mc.player.getY(), mc.player.getZ(), s.dmg, s.need, s.raw));
         this.brokenId = c.getId();
         this.lastAttack = Inv.now();
         this.hitAt = -1L;
         b.blown(c.position());
         b.next();
         this.stall = 0;
         this.swings = 0;
         mc.level.removeEntity(c.getId(), net.minecraft.world.entity.Entity.RemovalReason.KILLED);
         this.blown++;
         this.lastBlast = Inv.now();
         this.placed.clear();
         if (s.soft) {
            this.hurt = s.dmg;
            this.hurtTick = Inv.now();
         } else if (s.sure > 0.4) {
            this.hopes.add(Inv.now());
            this.proofs.add(new double[]{Inv.now(), s.dmg - s.need});
         }

         if (b.shots > 1) {
            this.ahead(b, 1);
         } else if (3 - this.pops - this.hopes.size() <= 0) {
            this.guard();
         }
      }

      /** Alles gesprengt: sofort ein Totem in die Hand. */
      private void guard() {
         int t = Inv.hotbar(Items.TOTEM_OF_UNDYING);
         if (this.after.value && t >= 0 && !mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
            Inv.select(t);
         }
      }

      private void swing(Planner b, int in) {
         int w = this.weapon(new int[]{3, 4, 0}[this.hit2.value]);
         if (w >= 0 && w != Inv.selected()) {
            Inv.select(w);
         }

         this.track();
         Rot.lead(b.stride());
         if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
         }

         if (in > 0 || Inv.changed() || Act.distance(this.enemy) > mc.player.entityInteractionRange() || this.rotate.value && !Act.looksAt(this.enemy)) {
            if (in <= 0 && ++this.lame > 3) {
               // Der Schlag kommt nicht zustande: eine Weile ohne ihn planen
               this.lame = 0;
               this.noSwing = Inv.now() + 15L;
            }

            return;
         }

         this.lame = 0;
         this.stall = 0;
         this.swings++;
         this.hurt = Dmg.melee(mc.player, this.enemy);
         this.hurtTick = Inv.now();
         this.ours = true;

         try {
            Act.attack(this.enemy);
         } finally {
            this.ours = false;
         }

         this.lastAttack = Inv.now();
         this.hitAt = -1L;
         log("Schlag in der Luft mit " + mc.player.getMainHandItem().getItem());
         b.next();
         this.ahead(b, 1);
      }

      /** Läuft zu dieser Stelle, egal wohin ich gerade schaue. */
      private void walkTo(double x, double z, double stop, boolean run) {
         if (!this.follow.value) {
            this.stopWalk();
            return;
         }

         Vec3 to = new Vec3(x - mc.player.getX(), 0.0, z - mc.player.getZ());
         // Nicht über eine tiefe Kante laufen, auch wenn er dahinter fliegt
         boolean go = to.length() > stop && !(mc.player.onGround() && Planner.cliff(mc.player.getX() + to.x / to.length() * 0.6, mc.player.getY(), mc.player.getZ() + to.z / to.length() * 0.6));
         // Die Tasten wirken erst im nächsten Tick, mit dem Blick von dann
         float turn = Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-to.x, to.z)) - Rot.soon());
         // Es gibt nur acht Richtungen: was eine zu weit links liegt, gleicht die nächste rechts wieder aus
         float a = 45.0F * Math.round(turn / 45.0F), other = a + (turn > a ? 45.0F : -45.0F), miss = go ? this.drift + turn : 0.0F;
         if (Math.abs(miss - other) < Math.abs(miss - a)) {
            a = other;
         }

         this.drift = go ? Compat.clamp(miss - a, -45.0F, 45.0F) : 0.0F;
         a = Mth.wrapDegrees(a);
         float b = Math.abs(a);
         this.press(mc.options.keyUp, go && b < 67.5F);
         this.press(mc.options.keyDown, go && b > 112.5F);
         this.press(mc.options.keyRight, go && a > 22.5F && a < 157.5F);
         this.press(mc.options.keyLeft, go && a < -22.5F && a > -157.5F);
         this.press(mc.options.keyJump, go && mc.player.onGround() && (mc.player.horizontalCollision || run && mc.player.isSprinting() && Math.abs(turn) < 34.0F && this.brain.bounds(to.length(), stop)));
         this.chasing = true;
         if (run && go && b < 67.5F && to.length() > stop + 1.0 && mc.player.getFoodData().getFoodLevel() > 6 && !mc.player.isUsingItem()) {
            mc.player.setSprinting(true);
         }
      }

      public void run() {
         if (this.step >= 1 && !OLD && !this.classic) {
            this.smart();
         } else if (this.step >= 0) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            if (this.enemy != null && mc.gui.screen() == null) {
               if (++this.life > this.timeout.i()) {
                  this.abort(Lang.f("Abgebrochen bei: %s", Lang.t(STEPS[this.step])));
               } else if (!this.enemy.isAlive()) {
                  this.done();
               } else if (!this.dtap && Crystal.AutoDtap.blast(this.enemy) > 0) {
                  this.abort("Gegner hat Explosionsschutz, T-Tap geht nicht");
               } else if (this.land.value && this.step > 0 && this.landing.landed(this.enemy) && !this.afterLanding()) {
                  if (this.step >= 5) {
                     log("Kein Platz für den nächsten Crystal: " + this.noThird);
                  }

                  this.abort("Er ist wieder am Boden");
               } else if (this.refill.value && this.pops > 0 && this.pops + this.held(this.enemy) > 2 && ++this.extra > 4) {
                  this.abort("Er hat Totems nachgelegt und würde überleben");
               } else if (!this.dtap && this.hopeless.value && this.step >= 6 && this.crystals == 1 && ++this.sinceSecond > 3 && !this.lastKills() && this.third() == null && this.tooLate()) {
                  log("Kein Platz für den letzten Crystal: " + this.noThird);
                  this.abort("Der letzte Crystal würde nicht reichen, nach dem Dtap aufgehört");
               } else if (!this.dtap && this.noPop.value && this.step == 4 && this.pops == 0 && ++this.sinceBlow > 4) {
                  this.abort("Der erste Crystal hat kein Totem platzen lassen");
               } else {
                  this.eta = this.eta();
                  this.follow();
                  int before = this.step;
                  if (this.timer > 0) {
                     this.timer--;
                     this.preselect();
                     this.aim();
                  } else if (Inv.fresh()) {
                     this.aim();
                  } else {
                     switch (this.step) {
                        case 0:
                           if (this.circle(this.weapon(this.dtap ? this.dtSword ? 5 : 1 : this.hit1.value == 0 ? (Dmg.strongArmor(this.enemy) ? 1 : 0) : this.hit1.value - 1))) {
                              this.life = Math.max(0, this.life - 1);
                              this.aim();
                              break;
                           }

                           if (this.dtap) {
                              this.hit(this.dtSword ? 5 : 1, 1, this.afterHit.i());
                           } else {
                              if (!this.firstChecked && (OLD || !this.noPop.value)) {
                                 this.firstChecked = true;
                                 float var1 = this.effHealth(this.enemy);
                                 if (this.enemy.onGround()) {
                                    float var2 = this.bestFirst(true) * 1.24F;
                                    log(String.format(Locale.ROOT, "Vorhersage Crystal 1: %.1f, Leben %.1f", var2, var1));
                                    if (var2 < var1 - 0.5F) {
                                       this.abort("T-Tap geht hier nicht, der erste Crystal reicht nicht. Nimm Dtap");
                                       break;
                                    }
                                 }
                              }

                              this.hit(this.hit1.value == 0 ? (Dmg.strongArmor(this.enemy) ? 1 : 0) : this.hit1.value - 1, 1, this.afterHit.i());
                           }
                           break;
                        case 1:
                           this.obsidian(true);
                           if (this.step == 2) {
                              this.eta = this.eta();
                              this.aim();
                           }
                           break;
                        case 2:
                        case 6:
                           this.crystal();
                           if (this.step == 3 || this.step == 7) {
                              this.eta = this.eta();
                              this.aim();
                           }
                           break;
                        case 3:
                        case 7:
                           this.blow();
                           if (this.step >= 0 && this.step != before) {
                              this.eta = this.eta();
                              this.aim();
                           }
                           break;
                        case 4:
                           if (!this.enemy.isAlive()) {
                              this.done();
                              return;
                           }

                           if (this.dtap) {
                              if (this.base != null
                                 && Act.crystalBase(this.base)
                                 && this.clear(this.base.above())
                                 && Dmg.reduce(
                                       this.enemy,
                                       Dmg.explosionRawAt(
                                          this.enemy,
                                          Spots.predict(this.enemy, Math.max(4, Dmg.protectedFor(this.enemy)), 0.0, 0.0),
                                          Crystal.AutoDtap.spot(this.base),
                                          6.0F,
                                          null
                                       )
                                    )
                                    >= Math.max(this.minDmg.get(), this.effHealth(this.enemy) + 1.5F)) {
                                 // Nur wenn er dort wirklich noch poppt, sonst einen näheren Platz suchen
                                 this.crystals = 0;
                                 log("Zweiter Crystal auf denselben Obsidian");
                                 this.go(6, 0);
                              } else {
                                 this.go(5, 0);
                              }

                              return;
                           }

                           if (this.noPop.value && this.pops == 0) {
                              this.aim();
                              return;
                           }

                           if (this.waitHurt.value && Dmg.protectedFor(this.enemy) > 0) {
                              if (this.outOfHit()) {
                                 // Der Schlag in der Luft käme nicht hin: die Zeit lieber für Obsidian und Crystal nutzen
                                 log("Der Schlag käme nicht hin, gleich Obsidian");
                                 this.go(5, 0);
                                 return;
                              }

                              this.waited++;
                              this.aim();
                              return;
                           }

                           if (Act.distance(this.enemy) > mc.player.entityInteractionRange() && this.follow.value && ++this.waited < 8) {
                              this.aim();
                              return;
                           }

                           if (Act.distance(this.enemy) > mc.player.entityInteractionRange()) {
                              log(
                                 String.format(
                                    Locale.ROOT,
                                    "Zu weit für den Schlag (%.1f, Reichweite %.1f), gleich Obsidian",
                                    Act.distance(this.enemy),
                                    mc.player.entityInteractionRange()
                                 )
                              );
                              this.go(5, 0);
                              return;
                           }

                           this.hit(new int[]{3, 4, 0}[this.hit2.value], 5, this.afterHit2.i());
                           break;
                        case 5:
                           this.obsidian(false);
                           break;
                        default:
                           this.finish();
                     }
                  }
               }
            } else {
               this.finish();
            }
         }
      }

      /** Ist er auch dann noch zu weit weg, wenn sein Schutz vorbei ist und ich ihm bis dahin hinterherlaufe? */
      private boolean outOfHit() {
         int prot = Dmg.protectedFor(this.enemy);
         AABB b = Spots.box(this.enemy);
         Vec3 from = Spots.now(this.enemy);

         // Er landet, bevor nach dem Schlag noch Obsidian und Crystal fertig wären
         if (this.stands(Spots.server(this.enemy, prot + 1)) || this.stands(Spots.server(this.enemy, prot + 8))) {
            return true;
         }

         for (int k = prot; k <= prot + 4; k++) {
            Vec3 at = Spots.now(this.enemy, k);
            if (this.gap(this.eyeAt(at, k), b.move(at.subtract(from))) <= mc.player.entityInteractionRange() + 0.2) {
               return false;
            }
         }

         return true;
      }

      private boolean sprints() {
         if (this.dtap) {
            // Nur mit Sprint hebt Netherite weit genug ab. Leichte Rüstung oder ein Rückstoß-Schwert brauchen das nicht
            int slot = this.weapon(this.dtSword ? 5 : 1);
            return this.enemy != null && Spots.kbRes(this.enemy) >= 0.25 && (slot < 0 || Inv.enchant(Inv.get(slot), Enchantments.KNOCKBACK) == 0);
         }

         return this.sprint.value && (this.lightNoSprint == null || !this.lightNoSprint.value || this.enemy == null || Spots.kbRes(this.enemy) >= 0.25);
      }

      /** Nach dem zweiten Crystal: dorthin laufen, wo der letzte hinkommt, egal wohin ich gerade schaue. */
      /** Dort kommt er wieder auf. */
      private Vec3 landing() {
         for (int k = 1; k <= FALL; k++) {
            Spots.State st = Spots.server(this.enemy, k);
            if (this.stands(st)) {
               return st.pos();
            }
         }

         return Spots.now(this.enemy);
      }

      private boolean chase() {
         boolean second = this.step == 5 || this.crystals != 1;
         if (this.dtap || this.step < 5 || second && this.pops < 1 || !this.follow.value || !this.enemy.isAlive() || mc.gui.screen() != null) {
            return false;
         }

         Third t = (this.step == 5 || this.step == 6 && !this.lastKills()) && !this.base.equals(this.moved) ? this.third() : null;
         Vec3 to = (t != null ? Crystal.AutoDtap.spot(t.pos()) : this.base.equals(this.moved) || this.step == 7 || this.step == 6 && (second || this.lastKills()) ? Crystal.AutoDtap.spot(this.base) : this.landing())
            .subtract(mc.player.position())
            .multiply(1.0, 0.0, 1.0);
         boolean go = to.length() > (second ? 2.6 : 2.0);
         float a = Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-to.x, to.z)) - mc.player.getYRot());
         float b = Math.abs(a);
         this.press(mc.options.keyUp, go && b < 67.5F);
         this.press(mc.options.keyDown, go && b > 112.5F);
         this.press(mc.options.keyRight, go && a > 22.5F && a < 157.5F);
         this.press(mc.options.keyLeft, go && a < -22.5F && a > -157.5F);
         // Oft steht der Block im Weg, auf dem er stand: drüberspringen
         this.press(mc.options.keyJump, go && !second && mc.player.onGround() && (mc.player.horizontalCollision || this.blockAhead(to)));
         this.chasing = true;
         if (go && b < 45.0F && to.length() > 3.0 && mc.player.onGround() && mc.player.getFoodData().getFoodLevel() > 6 && mc.player.input.hasForwardImpulse()) {
            mc.player.setSprinting(true);
         }

         return true;
      }

      private boolean chasing;
      private int poor;

      /** Liegt in Laufrichtung gleich ein Block, über den ich springen kann? */
      private boolean blockAhead(Vec3 to) {
         AABB b = mc.player.getBoundingBox().deflate(0.01).move(to.normalize().scale(0.6)).move(0.0, 0.02, 0.0);
         return !mc.level.noCollision(mc.player, b) && mc.level.noCollision(mc.player, b.move(0.0, 1.05, 0.0)) && mc.level.noCollision(mc.player, mc.player.getBoundingBox().deflate(0.01).move(0.0, 1.05, 0.0));
      }

      private void press(net.minecraft.client.KeyMapping k, boolean on) {
         if (on) {
            k.setDown(true);
         } else {
            Key real = InputConstants.getKey(k.saveString());
            k.setDown(real.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM && Compat.keyDown(Compat.keyIn(real.getValue())));
         }
      }

      private void follow() {
         if (this.chase()) {
            return;
         }

         if (this.follow.value && this.enemy != null && this.enemy.isAlive() && mc.gui.screen() == null) {
            Vec3 var1 = Spots.now(this.enemy);
            double var2 = var1.x - mc.player.getX();
            double var4 = var1.z - mc.player.getZ();
            float var6 = (float)Math.toDegrees(Math.atan2(-var2, var4));
            float var7 = Math.abs(Mth.wrapDegrees(var6 - mc.player.getYRot()));
            boolean var8 = Math.sqrt(var2 * var2 + var4 * var4) > (!this.dtap && this.step <= 4 ? 1.7 : 2.6) && var7 < 75.0F;
            if (this.sprintKey && this.step == 0) {
               return;
            }

            if (this.step == 4 && mc.player.isSprinting() && this.noSprint < 4) {
               this.stopWalk();
               return;
            }

            if (var8) {
               mc.options.keyUp.setDown(true);
               this.walking = true;
            } else {
               this.stopWalk();
            }
         } else {
            this.stopWalk();
         }
      }

      private void stopWalk() {
         if (this.detour) {
            this.detour = false;
            this.walker.stop();
         }

         this.stopKeys();
      }

      private void stopKeys() {
         if (this.chasing) {
            this.chasing = false;
            this.press(mc.options.keyUp, false);
            this.press(mc.options.keyDown, false);
            this.press(mc.options.keyLeft, false);
            this.press(mc.options.keyRight, false);
            this.press(mc.options.keyJump, false);
         }

         if (this.walking) {
            this.walking = false;
            Key var1 = InputConstants.getKey(mc.options.keyUp.saveString());
            mc.options
               .keyUp
               .setDown(var1.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM && Compat.keyDown(Compat.keyIn(var1.getValue())));
         }
      }

      private void preselect(Item i) {
         int s = mc.player.getOffhandItem().is(i) ? -1 : Inv.hotbar(i);
         if (s >= 0 && s != Inv.selected()) {
            Inv.select(s);
         }
      }

      private void preselect() {
         int var1 = switch (this.step) {
            case 1, 5 -> mc.player.getOffhandItem().is(Items.OBSIDIAN) ? -1 : Inv.hotbar(Items.OBSIDIAN);
            case 2, 6 -> mc.player.getOffhandItem().is(Items.END_CRYSTAL) ? -1 : Inv.hotbar(Items.END_CRYSTAL);
            default -> -1;
            case 4 -> this.weapon(new int[]{3, 4, 0}[this.hit2.value]);
         };
         if (var1 >= 0 && var1 != Inv.selected()) {
            Inv.select(var1);
         }
      }

      private int held(LivingEntity var1) {
         return (var1.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (var1.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0);
      }

      private int chargeTicks(float var1) {
         float var2 = mc.player.getAttackStrengthScale(0.5F);
         return var2 >= var1 ? 0 : (int)Math.ceil((var1 - var2) * mc.player.getCurrentItemAttackStrengthDelay());
      }

      /** So viel Schwung nach oben braucht er. Ohne Sprint ist bei Netherite nicht mehr drin als der normale Schlag. */
      private double liftNeeded(LivingEntity e) {
         return this.sprint.value || this.dtap ? 0.3 : Math.min(0.3, 0.36 * (1.0 - Spots.kbRes(e)));
      }

      /** Hebt ihn ein Schlag, der in so vielen Ticks losgeht, richtig hoch? In der Luft gibt es keinen Schub. */
      private boolean lifts(int in) {
         double extra = this.sprints() ? Math.max(0.5, Spots.extraKnock()) : Spots.extraKnock();
         return Spots.frozen(this.enemy) || Spots.lift(this.enemy, Spots.lag() + in, extra) >= Math.min(this.liftNeeded(this.enemy), 0.9 * Spots.hop(this.enemy, extra));
      }

      private boolean sprintReady() {
         if (++this.charging > 30) {
            if (this.charging == 31) {
               log("Sprint oder Aufladen klappt nicht, schlage trotzdem");
            }

            return true;
         }

         double wx = this.enemy.getX() - mc.player.getX();
         double wz = this.enemy.getZ() - mc.player.getZ();
         if (wx * wx + wz * wz < 4.0 && !this.lifts(0) && !this.lifts(1) && !this.lifts(2) && !this.lifts(3)) {
            // Er ist noch in der Luft. Nicht in ihn hineinlaufen, erst kurz vor der Landung wieder los
            this.releaseSprint();
            return false;
         }

         this.approach();
         boolean var1 = mc.player.isSprinting() || mc.player.getFoodData().getFoodLevel() <= 6;
         double dx = this.enemy.getX() - mc.player.getX();
         double dz = this.enemy.getZ() - mc.player.getZ();
         // Nah genug ran, damit der Platz hinter ihm und der Schlag in der Luft in Reichweite sind
         return var1 && this.chargeTicks(0.95F) == 0 && (this.charging > 14 || dx * dx + dz * dz < 4.0);
      }

      private final allahclient.util.Walker walker = new allahclient.util.Walker();
      private boolean detour;

      /** Steht eine Wand oder ein Loch zwischen uns? Dann außen herum, der Blick folgt solange dem Weg. */
      private boolean around(double wx, double wz, double far) {
         if (!this.detour) {
            if (far <= 1.2 || !mc.player.onGround() || this.passes(wx, wz, far)) {
               return false;
            }

            this.detour = true;
            this.stopKeys();
            this.walker.prio = 26;
            this.walker.turn = 900.0;
            this.walker.budget = 3000000L;
            log("Kein gerader Weg zu ihm, laufe außen herum");
         } else if (mc.player.onGround() && (!this.walker.busy() && this.walker.ahead().isEmpty() || this.passes(wx, wz, far))) {
            this.detour = false;
            this.walker.stop();
            return false;
         }

         Flight f = Spots.ahead(this.enemy, 6);
         String key = Mth.floor(f.x / 2.0) + " " + Mth.floor(f.z / 2.0);
         if (this.walker.go(key, allahclient.util.Path.near(f.x, f.y, f.z, 1.6, true)) == allahclient.util.Walker.State.WALKS) {
            return true;
         }

         this.detour = false;
         this.walker.stop();
         return false;
      }

      /** Komme ich geradeaus bis zu ihm, höchstens mit einem Sprung über einzelne Blöcke? */
      private boolean passes(double wx, double wz, double far) {
         double y = mc.player.getY(), dx = wx / far, dz = wz / far;

         for (double d = 0.4; d < far - 0.5; d += 0.4) {
            double x = mc.player.getX() + dx * d, z = mc.player.getZ() + dz * d, up = 0.0;
            while (up < 1.01 && !Grid.free(x - 0.28, y + up + 0.02, z - 0.28, x + 0.28, y + up + 1.8, z + 0.28)) up += 0.25;

            if (up > 1.01) {
               return false;
            }

            double f = Grid.floor(x - 0.28, y + up + 0.03, z - 0.28, x + 0.28, y + up + 0.5, z + 0.28, 3.6);
            if (f <= y + up - 3.5) {
               return false;
            }

            y = f;
         }

         return true;
      }

      /** Läuft mit Sprint auf ihn zu. Über Stufen und das eigene Obsidian geht es mit einem Sprung. Wahr: der Blick folgt gerade dem Weg außen herum. */
      private boolean approach() {
         double wx = this.enemy.getX() - mc.player.getX(), wz = this.enemy.getZ() - mc.player.getZ(), far = Math.sqrt(wx * wx + wz * wz);
         if (this.around(wx, wz, far)) {
            return true;
         }

         if (far > 0.1 && mc.player.onGround() && Planner.cliff(mc.player.getX() + wx / far * 0.6, mc.player.getY(), mc.player.getZ() + wz / far * 0.6)) {
            this.releaseSprint();
         } else if (!mc.player.isUsingItem()) {
            mc.options.keyUp.setDown(true);
            this.walking = true;
            if (mc.player.getFoodData().getFoodLevel() > 6) {
               mc.options.keySprint.setDown(true);
               this.sprintKey = true;
               if (!mc.player.isSprinting() && mc.player.input.hasForwardImpulse()) {
                  mc.player.setSprinting(true);
               }
            }

            // Rennt er weg, bin ich nur mit Sprüngen schneller als er
            Flight f = Spots.ahead(this.enemy, 0);
            boolean flees = far > 2.6 && (f.ix * wx + f.iz * wz) / far > 0.05 && mc.player.isSprinting() && this.straight(wx / far, wz / far);
            this.press(mc.options.keyJump, far > 1.0 && mc.player.onGround() && (flees || mc.player.horizontalCollision || this.blockAhead(new Vec3(wx, 0.0, wz))));
            this.chasing = true;
         }

         return false;
      }

      /** Kann ich in diese Richtung ein paar Blöcke weit springen, ohne in ein Loch zu fallen? */
      private boolean straight(double dx, double dz) {
         for (double d = 1.0; d <= 4.5; d += 0.7) {
            if (Planner.cliff(mc.player.getX() + dx * d, mc.player.getY(), mc.player.getZ() + dz * d)) {
               return false;
            }
         }

         return true;
      }

      private void releaseSprint() {
         if (this.sprintKey) {
            this.sprintKey = false;
            Key var1 = InputConstants.getKey(mc.options.keySprint.saveString());
            mc.options
               .keySprint
               .setDown(var1.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM && Compat.keyDown(Compat.keyIn(var1.getValue())));
         }

         this.stopWalk();
      }

      private int eta() {
         int var1 = this.timer;
         if (this.enemy == null) {
            return var1;
         }

         int var2 = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
         switch (this.step) {
            case 0:
               return var1 + (this.sprints() ? this.chargeTicks(0.95F) : 0);
            case 1:
            case 2:
            case 5:
            case 6:
            default:
               return var1;
            case 3:
            case 7:
               return var1 + var2;
            case 4:
               return var1 + Math.max(var2, 0);
         }
      }

      private LivingEntity nearest() {
         LivingEntity var1 = null;

         for (Entity var3 : mc.level.entitiesForRendering()) {
            if (var3 instanceof LivingEntity var4
               && var4 != mc.player
               && var4.isAlive()
               && Targets.enemy(var4)
               && Act.distance(var4) <= this.range.get()
               && (var1 == null || Act.distance(var4) < Act.distance(var1))) {
               var1 = var4;
            }
         }

         return var1;
      }

      private void hit(int var1, int var2, int var3) {
         if (!this.enemy.isAlive()) {
            this.done();
         } else if (this.waitHurt.value && this.step == 4 && Dmg.protectedFor(this.enemy) > 0) {
            this.waited++;
            this.aim();
         } else {
            int var4 = this.weapon(var1);
            if (var4 >= 0 && var4 != Inv.selected()) {
               Inv.select(var4);
            } else if (this.step == 0 && this.sprints() && !this.sprintReady()) {
               if (!this.detour) {
                  this.aim();
               }
            } else if (this.step == 0 && this.dtap && !this.sprints() && mc.player.isSprinting()) {
               mc.player.setSprinting(false);
               this.aim();
            } else if (this.step == 0 && !this.dtap && this.sprint.value && !this.sprints() && mc.player.isSprinting()) {
               mc.player.setSprinting(false);
               this.aim();
            } else if (this.step == 4 && mc.player.isSprinting() && ++this.noSprint < 4) {
               // Der Schlag in der Luft darf nicht sprinten, sonst fliegt der Gegner zu weit weg.
               // Sprint und Vorwärtslaufen kurz stoppen, bis der Sprint sicher abgefallen ist.
               mc.player.setSprinting(false);
               this.releaseSprint();
               this.stopWalk();
               this.aim();
            } else {
               if (this.step == 0 && this.airborne < 30 && (!this.lifts(0) || Dmg.protectedFor(this.enemy) > 0)) {
                  this.airborne++;
                  this.life = Math.max(0, this.life - 1);
                  this.charging = Math.max(0, this.charging - 1);
                  if (TRACE) {
                     Flight f = Spots.ahead(this.enemy, 0);
                     log(String.format(Locale.ROOT, "Warte mit dem Schlag: hebt %.2f, Schutz %d, er %.2f %.2f %.2f v %.2f %s, Abstand %.2f", Spots.lift(this.enemy, Spots.lag(), this.sprints() ? 0.5 : 0.0), Dmg.protectedFor(this.enemy), f.x, f.y, f.z, f.vy, f.ground ? "Boden" : "Luft", Act.distance(this.enemy)));
                  }

                  // Dabei weiter rangehen, sonst ist er gleich zu weit weg
                  if (Act.distance(this.enemy) <= 2.2 || !this.approach()) {
                     this.aim();
                  }

                  return;
               }

               if (Act.distance(this.enemy) > mc.player.entityInteractionRange() - 0.02 || this.step == 0 && (this.detour || Act.point(this.enemy) == null)) {
                  // Noch nicht nah genug, oder eine Wand ist dazwischen. Läuft er schneller weg als ich, bringt es nichts
                  if (!this.approach()) {
                     this.aim();
                  }

                  if (++this.chase > 50 || this.chase > 10 && mc.player.distanceTo(this.enemy) > 9.0F) {
                     this.abort("Er ist dir weggelaufen");
                  } else {
                     this.life = Math.max(0, this.life - 1);
                  }

                  return;
               }

               if (this.onEnemy() && (!this.rotate.value || Act.looksAt(this.enemy))) {
                  if (this.step != 0 && this.dtap && !this.gate.combo(this.airNext())) {
                     return;
                  }

                  this.hitExtra = Spots.extraKnock();
                  this.velAtHit = this.enemy.getDeltaMovement();
                  this.hurt = Dmg.protectedFor(this.enemy) <= 0 ? Dmg.melee(mc.player, this.enemy) : 0.0F;
                  this.hurtTick = this.lastAttack = this.hitAt = Inv.now();
                  this.ours = true;

                  try {
                     Act.attack(this.enemy);
                  } finally {
                     this.ours = false;
                  }

                  log(
                     "Schlag mit "
                        + mc.player.getMainHandItem().getItem()
                        + (this.enemy.onGround() ? " am Boden" : " in der Luft")
                        + (this.hitExtra > 0.0 ? ", Sprint" : "")
                        + String.format(Locale.ROOT, ", Rückstoß-Schutz %.1f", Spots.kbRes(this.enemy))
                  );
                  this.releaseSprint();
                  this.go(var2, var3);
                  if (!this.dtap && this.timer == 0) {
                     // Schon in diesem Tick zum nächsten Platz losdrehen
                     this.obsidian(this.step == 1);
                  }
               }
            }
         }
      }

      /** Roher Schaden von einem vollen Schlag mit diesem Platz der Hotbar. */
      private static float rawHit(int slot) {
         ItemStack s = Inv.get(slot);
         int sharp = Inv.enchant(s, Enchantments.SHARPNESS);
         double strength = mc.player.hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH)
            ? 3.0 * (mc.player.getEffect(net.minecraft.world.effect.MobEffects.STRENGTH).getAmplifier() + 1)
            : 0.0;
         return (float)(1.0 + Inv.attribute(s, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE) + strength + (sharp > 0 ? 0.5 * sharp + 0.5 : 0.0));
      }

      /** So viel fehlt dem ersten Crystal nach diesem Schlag zum Pop. Unter 0: er poppt. Der Schlag zieht seinen Schaden vom Crystal ab. */
      private float missing(int slot, float crystal) {
         float hit = rawHit(slot);
         return Dmg.health(this.enemy) - Dmg.reduce(this.enemy, hit) - Dmg.reduce(this.enemy, Math.max(0.0F, crystal - hit));
      }

      /** Dtap: das Schwert, solange der erste Crystal danach noch poppt. Sonst etwas Leichteres. Nie der Speer, der trifft so nah gar nicht. */
      private int dtapSlot(int sword) {
         Vec3 up = Spots.now(this.enemy).add(0.0, 1.0, 0.0);
         float crystal = Dmg.explosionRawAt(this.enemy, up, up.add(1.0, 0.0, 0.6), 6.0F, null);
         int best = sword;

         if (sword < 0 || this.missing(sword, crystal) > -0.5F) {
            for (int i = 0; i < 9; i++) {
               ItemStack s = Inv.get(i);
               if (!s.isEmpty()
                  && !Pvp.spear(s)
                  && !Pvp.mace(s)
                  && Inv.enchant(s, Enchantments.KNOCKBACK) == 0
                  && (best < 0 || this.missing(i, crystal) < this.missing(best, crystal) - 0.2F)) {
                  best = i;
               }
            }
         }

         best = best < 0 ? Inv.selected() : best;
         log(String.format(Locale.ROOT, "Dtap schlägt mit %s, bis zum Pop fehlen %.1f (Schwert %.1f)", Inv.get(best).getItem(), this.missing(best, crystal), sword < 0 ? 99.0F : this.missing(sword, crystal)));
         return best;
      }

      private int weapon(int var1) {
         if (var1 == 5) {
            // Dtap: Schwert mit möglichst wenig Rückstoß, sonst fliegt er am zweiten Crystal vorbei
            int best = -1;

            for (int i = 0; i < 9; i++) {
               if (Inv.get(i).is(ItemTags.SWORDS)
                  && (best < 0 || Inv.enchant(Inv.get(i), Enchantments.KNOCKBACK) < Inv.enchant(Inv.get(best), Enchantments.KNOCKBACK))) {
                  best = i;
               }
            }

            if (this.dtSlot < 0) {
               this.dtSlot = this.dtapSlot(best);
            }

            return this.dtSlot;
         }

         int var2 = Inv.hotbar(Items.TOTEM_OF_UNDYING);
         int var3 = Inv.hotbar(var0 -> var0.is(ItemTags.AXES));

         int[] var4 = switch (var1) {
            case 1 -> new int[]{var2};
            case 2 -> new int[]{var3};
            case 3 -> new int[]{var2, var3};
            case 4 -> new int[]{var3, var2};
            default -> new int[0];
         };

         for (int var8 : var4) {
            if (var8 >= 0) {
               return var8;
            }
         }

         int var10 = -1;
         int var11 = -1;

         for (int var12 = 0; var12 < 9; var12++) {
            ItemStack var13 = Inv.get(var12);
            int var9 = var13.is(ItemTags.SWORDS) ? 100 + 10 * Inv.enchant(var13, Enchantments.KNOCKBACK) : (var13.is(ItemTags.AXES) ? 50 : -1);
            if (var9 > var11) {
               var11 = var9;
               var10 = var12;
            }
         }

         return var10;
      }

      private void obsidian(boolean var1) {
         if (!this.enemy.isAlive()) {
            this.done();
         } else {
            int var2 = (var1 ? this.obs1.i() + this.place1.i() : this.obs2.i() + this.place2.i()) + 3;
            boolean var3 = !this.noHit && this.enemy.getDeltaMovement().distanceToSqr(this.velAtHit) < 1.0E-6;
            // Obsidian 2: der Gegner fliegt nach dem Luftschlag noch weiter, bis der Crystal zündet. So weit vorausschauen
            if (!var1 && !this.dtap) {
               var2 = Math.max(var2 + this.break2.i() + 2, Dmg.protectedFor(this.enemy) + 1);
            }
            if (this.dtap && !var1) {
               // Dtap: hier kommt nur noch ein Crystal. Er zählt, sobald die Schutzzeit vorbei ist, dort muss er ihn treffen
               var2 = Math.max(var2 + 1, Dmg.protectedFor(this.enemy) + 1);
            }

            Spots.State var14 = Spots.state(this.enemy, var2, var3 ? 0.4 : 0.0, var3 ? this.hitExtra : 0.0);
            int var15 = Dmg.protectedFor(this.enemy);
            Vec3 var6 = var1 && var15 + 1 > var2 ? Spots.predict(this.enemy, var15 + 1, var3 ? 0.4 : 0.0, var3 ? this.hitExtra : 0.0) : null;
            this.flight = var1 ? Spots.path(this.enemy, var2 + 8, var3 ? 0.4 : 0.0, var3 ? this.hitExtra : 0.0) : null;
            this.soonest = var2 - 1;
            List<Crystal.AutoTTap.Pick> var7 = this.picks(this.enemy, var14.pos(), var14.vel(), !var1, var6);
            BlockPos first = var1 ? null : this.base;
            if (first != null && this.rotate.value) {
               // Nicht erst links, dann rechts: die andere Seite nur, wenn auf dieser gar nichts geht
               List<Crystal.AutoTTap.Pick> same = var7.stream().filter(p -> !this.across(first, p.pos())).toList();
               if (same.isEmpty() || same.stream().noneMatch(Crystal.AutoTTap.Pick::kills)) {
                  same = var7;
               }

               List<Crystal.AutoTTap.Pick> all = new ArrayList<>();

               for (Crystal.AutoTTap.Pick p : same) {
                  float less = 1.0F - W2 * Math.min(1.0F, Math.abs(yaw(first, p.pos())) / 120.0F);
                  all.add(new Crystal.AutoTTap.Pick(p.pos(), p.hit(), p.dmg(), p.score() * less, p.kills()));
               }

               all.sort((a, b) -> Float.compare(b.score(), a.score()));
               var7 = all;
            }

            boolean pop = var7.stream().anyMatch(p -> p.dmg() >= this.effHealth(this.enemy) + 0.5F);
            boolean lasts = pop && (var7.getFirst().kills() || this.comesDown(this.enemy, var14.pos(), var14.vel(), Crystal.AutoDtap.spot(var7.getFirst().pos())));
            if (!var1 && !this.dtap && this.noPop.value && !lasts) {
               // Oben ist er zu weit weg. Dort hinsetzen, wo er wieder herunterkommt, und so lange warten
               Third t = this.third();
               if (t != null && (!pop || this.foundGood)) {
                  this.crystals = 0;
                  this.move(t);
                  if (this.wanted == null) {
                     this.go(6, 0);
                  }

                  return;
               }
            }

            if (var7.isEmpty()) {
               if (++this.waited > (!this.dtap || this.enemy.onGround() && this.waited >= 4 ? 10 : 30)) {
                  log(
                     String.format(
                        Locale.ROOT,
                        "Kein Platz: Abstand %.1f, Leben %.1f, Schutzzeit %d, Gründe %s",
                        Act.distance(this.enemy),
                        this.effHealth(this.enemy),
                        Dmg.protectedFor(this.enemy),
                        this.why
                     )
                  );
                  if (Act.distance(this.enemy) > mc.player.blockInteractionRange()) {
                     this.abort("Er ist zu weit weggeflogen. Hinterherlaufen anschalten oder näher ran");
                  } else {
                     this.abort("Kein Platz für Obsidian mit genug Schaden");
                  }
               }
            } else {
               int var8 = var1 ? 2 : 6;
               if (var1) {
                  log(String.format(Locale.ROOT, "Platz gewählt mit Wertung %.0f bei %s, Schaden %.1f von %.1f, gewartet %d", var7.getFirst().score(), var7.getFirst().pos().toShortString(), var7.getFirst().dmg(), this.effHealth(this.enemy), this.held));
                  this.held = 0;
               }

               this.crystals = 0;
               this.brokenId = -1;
               Crystal.AutoTTap.Pick var9 = (Crystal.AutoTTap.Pick)var7.getFirst();
               if (var9.hit() == null) {
                  if (first != null) {
                     log(String.format(Locale.ROOT, "Seite %s, Schwenk %.0f", this.across(first, var9.pos()) ? "anders" : "gleich", Math.abs(yaw(first, var9.pos()))));
                  }

                  this.base = var9.pos();
                  log("Obsidian liegt schon da, Schaden etwa " + Math.round(var9.dmg()));
                  this.go(var8, 0);
               } else {
                  InteractionHand var10 = Crystal.hold(Items.OBSIDIAN);
                  if (var10 == null) {
                     this.abort("Kein Obsidian in der Hotbar");
                  } else {
                     // Nach dem Wechsel erst im nächsten Tick setzen, aber schon hindrehen
                     boolean ready = !Inv.changed();
                     // Beim einmal angepeilten Platz bleiben, solange er fast so gut ist wie der beste
                     Crystal.AutoTTap.Pick var13 = var9;

                     for (Crystal.AutoTTap.Pick p : var7) {
                        if (p.score() >= var9.score() * (p.pos().equals(this.wanted) ? (var1 ? 0.85F : 0.7F) : var1 && !this.dtap ? 0.96F : 0.9F)) {
                           // Liegt das Fadenkreuz schon auf einem fast gleich guten Platz, dann gleich dort
                           if (p.hit() != null && Act.looksAt(p.hit())) {
                              var13 = p;
                              break;
                           }

                           if (p.pos().equals(this.wanted)) {
                              var13 = p;
                           }
                        }
                     }

                     // Fliegt er laut Server noch gar nicht, wäre der Platz nur geraten
                     boolean pops = var9.dmg() >= this.effHealth(this.enemy) + 0.2F;
                     if (!this.dtap && this.step == 1 && (!pops && this.noPop.value || var9.score() < 100.0F && ++this.poor < 3)) {
                        // Er fliegt gerade erst los, ein paar Ticks später sieht es oft besser aus
                        if (!pops && ++this.poor > 7) {
                           this.abort("Der erste Crystal würde ihn nicht poppen, darum gar nicht erst gesetzt");
                        }

                        if (var9.hit() != null && this.rotate.value && this.step == 1) {
                           Vec3 to = var9.hit().getLocation();
                           Rot.look(() -> to, this.turn(), 0.0, 26);
                        }

                        return;
                     }

                     this.wanted = var13.pos();
                     if (var13.hit() == null) {
                        this.base = var13.pos();
                        this.go(var8, 0);
                        return;
                     }

                     Vec3 to = var13.hit().getLocation();
                     if (this.rotate.value) {
                        Rot.look(() -> to, this.turn(), 0.0, 26);
                        if (!ready || !Act.looksAt(var13.hit())) {
                           if (++this.waited > 12) {
                              this.abort("Obsidian ließ sich nicht setzen");
                           }

                           return;
                        }
                     }

                     if (ready) {
                        if (Act.use(var13.hit(), var10)) {
                           this.wanted = null;
                           if (first != null) {
                              log(String.format(Locale.ROOT, "Seite %s, Schwenk %.0f", this.across(first, var13.pos()) ? "anders" : "gleich", Math.abs(yaw(first, var13.pos()))));
                           }

                           this.base = var13.pos();
                           log(
                              String.format(
                                 Locale.ROOT,
                                 "Obsidian gesetzt bei %s, Schaden etwa %d, Gegner jetzt %.2f %.2f %.2f v %.2f %.2f %.2f",
                                 var13.pos().toShortString(),
                                 Math.round(var13.dmg()),
                                 Spots.now(this.enemy).x,
                                 Spots.now(this.enemy).y,
                                 Spots.now(this.enemy).z,
                                 this.enemy.getDeltaMovement().x,
                                 this.enemy.getDeltaMovement().y,
                                 this.enemy.getDeltaMovement().z
                              )
                           );
                           this.go(var8, var1 ? this.obs1.i() : this.obs2.i());
                           this.step = var8;
                           this.preselect();
                           return;
                        }
                     }

                     this.abort("Obsidian ließ sich nicht setzen");
                  }
               }
            }
         }
      }

      /** Erst nah suchen, das reicht fast immer. Weit nur, wenn nah nichts geht: das kostet mehr Zeit. */
      private List<Crystal.AutoTTap.Pick> picks(LivingEntity var1, Vec3 var2, Vec3 var3, boolean var4, Vec3 var5) {
         List<Crystal.AutoTTap.Pick> near = this.picks(var1, var2, var3, var4, var5, false);
         return near.isEmpty() && !this.planning ? this.picks(var1, var2, var3, var4, var5, true) : near;
      }

      private List<Crystal.AutoTTap.Pick> picks(LivingEntity var1, Vec3 var2, Vec3 var3, boolean var4, Vec3 var5, boolean wide) {
         int rh = wide ? 2 : 1;
         int rw = wide ? 4 : 2;
         int[] var6 = new int[6];
         AABB var7 = Spots.box(var1);
         AABB var8 = var7.move(var2.subtract(Spots.now(var1)));
         AABB var9 = !var4 && this.flight != null && this.flight.size() > 1 ? var7.move(this.flight.get(1).pos().subtract(Spots.now(var1))) : var8;
         double var10 = mc.player.blockInteractionRange();
         ArrayList<Crystal.AutoTTap.Pick> var12 = new ArrayList<>();
         LinkedHashSet<BlockPos> var13 = new LinkedHashSet<>();

         for (AABB var17 : new AABB[]{var8, var7, var7.move(var2.subtract(Spots.now(var1)).scale(0.5))}) {
            BlockPos var18 = Spots.support(var17);

            for (int var19 = -rh; var19 <= rh; var19++) {
               for (int var20 = -rw; var20 <= rw; var20++) {
                  for (int var21 = -rw; var21 <= rw; var21++) {
                     var13.add(var18.offset(var20, var19, var21));
                  }
               }
            }
         }

         // Fliegt der Gegner hoch, liegt der Boden-Platz zu tief. Darum auch Plätze direkt beim Gegner
         // (auf schon liegenden Obsidianen), damit der Crystal ihn in der Luft erreicht.
         BlockPos feet = BlockPos.containing(var2.x, var2.y, var2.z);
         for (int fy = -rh - 1; fy <= rh; fy++) {
            for (int fx = 1 - rw; fx <= rw - 1; fx++) {
               for (int fz = 1 - rw; fz <= rw - 1; fz++) {
                  var13.add(feet.offset(fx, fy, fz));
               }
            }
         }

         for (BlockPos var38 : var13) {
            boolean var39 = Act.crystalBase(var38);
            if (!var39 && !Act.state(var38).canBeReplaced() || !Act.state(var38.above()).isAir()) {
               var6[0]++;
            } else {
               AABB var40 = new AABB(var38.above()).expandTowards(0.0, 1.0, 0.0);
               boolean var41 = false;
               if (!var4 && this.flight != null) {
                  for (int var42 = 0; var42 < Math.min(this.flight.size(), Math.max(1, this.soonest)); var42++) {
                     if (var40.intersects(var7.move(this.flight.get(var42).pos().subtract(Spots.now(var1))))) {
                        var41 = true;
                        break;
                     }
                  }
               }

               if (!var41 && !var40.intersects(var9) && !var40.intersects(var7)) {
                  if (Act.top(var38).getLocation().distanceTo(mc.player.getEyePosition()) > var10 || !Act.breakable(var38)) {
                     var6[1]++;
                  } else if (this.behind(var38, var7, var4 ? var8 : null) || var39 && !this.planning && Act.face(var38) == null) {
                     var6[3]++;
                  } else if (!this.clear(var38.above())) {
                     var6[2]++;
                  } else {
                     BlockHitResult var43 = null;
                     List var44 = this.flight;
                     if (!var39) {
                        AABB var45 = new AABB(var38);
                        if (!Act.free(var38) || Spots.coming(var38) || this.flies(var45) || var45.intersects(var9) || var45.intersects(var7) || var4 && var45.intersects(var8)) {
                           var6[2]++;
                           continue;
                        }

                        if (!var4 && this.flight != null) {
                           AABB var22 = var45.deflate(0.02);
                           double var23 = var7.getXsize() / 2.0;
                           boolean var25 = false;
                           boolean var26 = false;
                           int var27 = 0;
                           int var28 = 0;
                           ArrayList var29 = new ArrayList(this.flight.size());

                           for (int var30 = 0; var30 < this.flight.size(); var30++) {
                              Spots.State var31 = this.flight.get(var30);
                              Vec3 var32 = var31.pos();
                              if (var30 > 0 && !var25 && !var26 && var22.intersects(var7.move(var32.subtract(Spots.now(var1))))) {
                                 Vec3 var33 = ((Spots.State)var29.get(var30 - 1)).pos();
                                 if (var33.y < var38.getY() + 1.0 - 0.01) {
                                    if (var33.x + var23 <= var38.getX() + 0.02) {
                                       var25 = true;
                                       var27 = -1;
                                    } else if (var33.x - var23 >= var38.getX() + 1 - 0.02) {
                                       var25 = true;
                                       var27 = 1;
                                    }

                                    if (var33.z + var23 <= var38.getZ() + 0.02) {
                                       var26 = true;
                                       var28 = -1;
                                    } else if (var33.z - var23 >= var38.getZ() + 1 - 0.02) {
                                       var26 = true;
                                       var28 = 1;
                                    }
                                 }
                              }

                              double var59 = var25
                                 ? (var27 < 0 ? Math.min(var32.x, var38.getX() - var23) : Math.max(var32.x, var38.getX() + 1 + var23))
                                 : var32.x;
                              double var35 = var26
                                 ? (var28 < 0 ? Math.min(var32.z, var38.getZ() - var23) : Math.max(var32.z, var38.getZ() + 1 + var23))
                                 : var32.z;
                              Vec3 var10003 = new Vec3(var59, var32.y, var35);
                              double var10006 = var25 ? 0.0 : var31.vel().x;
                              double var10008 = var26 ? 0.0 : var31.vel().z;
                              var29.add(new Spots.State(var10003, new Vec3(var10006, var31.vel().y, var10008)));
                           }

                           var44 = var29;
                        }

                        var43 = this.planning ? Act.placeHit(var38) : Act.legitHit(var38, true);
                        if (var43 == null || var43.getLocation().distanceTo(mc.player.getEyePosition()) > var10) {
                           var6[3]++;
                           continue;
                        }
                     }

                     Vec3 var46 = Crystal.AutoDtap.spot(var38);
                     if (this.dies(var46)) {
                        var6[4]++;
                     } else {
                        BlockPos var47 = var39 ? null : var38;
                        float var48 = Dmg.explosionRawAt(var1, var2, var46, 6.0F, var47);
                        float var24 = Dmg.reduce(var1, var4 ? var48 : Dmg.counts(var1, var48));
                        if (var5 != null) {
                           var24 = Math.max(var24, Dmg.explosionAt(var1, var5, var46, 6.0F, var47));
                        }

                        Spots.State var49 = new Spots.State(var2, var3);
                        boolean plan = !var4 && !this.dtap && var44 != null;
                        double near = 99.0;
                        float swing = 0.0F;
                        if (plan) {
                           int prot = Dmg.protectedFor(var1);

                           for (int t = Math.max(0, this.soonest); t < var44.size(); t++) {
                              Spots.State st = (Spots.State)var44.get(t);
                              if (this.stands(st)) {
                                 break;
                              }

                              float raw = Dmg.explosionRawAt(var1, st.pos(), var46, 6.0F, var47);
                              float real = Dmg.reduce(var1, t + 1 < prot ? Dmg.counts(var1, raw) : raw);
                              if (real >= this.effHealth(var1) + 0.2F) {
                                 int wait = Math.max(2, prot - t);
                                 double d = this.hitDist(st, var46, wait, var47);
                                 // Nach dem Luftschlag braucht es noch Obsidian, Crystal und Sprengen, so lange muss er oben bleiben
                                 Spots.State later = Spots.blast(var1, st.pos(), st.vel(), var46, 6.0F, wait + 9, var47);
                                 double up = later.pos().y - Spots.floor(var7.move(later.pos().subtract(Spots.now(var1))));
                                 d += Math.max(0.0, 3.0 - up) * 1.0;
                                 // Einen Tick daneben muss es auch noch reichen, sonst ist der Platz Glückssache
                                 if (t + 1 < var44.size()) {
                                    float next = Dmg.explosionRawAt(var1, ((Spots.State)var44.get(t + 1)).pos(), var46, 6.0F, var47);
                                    if (Dmg.reduce(var1, t + 2 < prot ? Dmg.counts(var1, next) : next) < this.effHealth(var1) + 0.5F) {
                                       d += 1.5;
                                    }
                                 }

                                 if (d < near) {
                                    near = d;
                                    // Danach fliegt er dorthin, dort in der Nähe kommt die zweite Obsidian hin
                                    swing = Math.abs(Mth.wrapDegrees(Rot.angles(later.pos())[0] - Rot.angles(Act.top(var38).getLocation())[0]));
                                    var24 = real;
                                    var49 = st;
                                 }
                              }
                           }
                        }

                        if (!var4 && var44 != null && near > 90.0) {
                           int var50 = Dmg.protectedFor(var1);

                           for (int var52 = Math.max(0, this.soonest); var52 < var44.size(); var52++) {
                              float var54 = Dmg.explosionRawAt(var1, ((Spots.State)var44.get(var52)).pos(), var46, 6.0F, var47);
                              float var56 = Dmg.reduce(var1, var52 + 1 < var50 ? Dmg.counts(var1, var54) : var54);
                              if (var56 > var24) {
                                 var24 = var56;
                                 var49 = (Spots.State)var44.get(var52);
                              }
                           }
                        }

                        float var51 = var4 ? Dmg.explosionAt(var1, Spots.blast(var1, var2, var3, var46, 6.0F, 10, var47).pos(), var46, 6.0F, null) : var24;
                        // T-Tap: Ein Platz, der ihn sicher poppt, reicht immer. Ob dort auch der dritte Crystal gut wäre, entscheidet nur die Wertung
                        boolean sure = this.dtap || var24 >= this.effHealth(var1) + 0.5F;
                        if (var24 < this.minDmg.get() || var4 && !sure && var51 < this.minDmg.get()) {
                           var6[5]++;
                           if (System.getProperty("allahclient.ttapwhy") != null) {
                              log(
                                 String.format(
                                    Locale.ROOT,
                                    "  zu schwach %s d=%.1f d3=%.1f at=%.2f %.2f %.2f",
                                    var38.toShortString(),
                                    var24,
                                    var51,
                                    var2.x,
                                    var2.y,
                                    var2.z
                                 )
                              );
                           }
                        } else {
                           float var53;
                           boolean kills = false;
                           if (var4) {
                              var53 = (this.dtap ? var24 : Math.min(var24, var51)) * this.side(var1, var38);
                              if (this.dtap) {
                                 // Der letzte Crystal muss poppen. Das zählt mehr als die bequeme Seite
                                 kills = var24 >= this.effHealth(var1) + 1.0F;
                                 var53 *= kills ? 6.0F : 1.0F;
                              }

                              if (!this.dtap) {
                                 // Der dritte Crystal kommt vom selben Platz: ohne genug Schaden dort lohnt sich der Platz weniger
                                 float last = this.last(var1, var2, var3, var46);
                                 kills = last >= K;
                                 // Oder er kommt danach dort herunter, wo ich mit einem neuen Obsidian noch hinkomme
                                 float share = kills ? 2.0F : Math.max(0.05F, Math.min(1.0F, last / K));
                                 if (!kills && sure && share < 0.9F && this.comesDown(var1, var2, var3, var46)) {
                                    share = 0.9F;
                                 }

                                 var53 = Math.min(var24, 14.0F) * share * this.side(var1, var38);
                              }

                              if (this.rotate.value && !this.dtap) {
                                 // Wenig drehen müssen spart Ticks
                                 var53 *= 1.0F - 0.5F * (float)Rot.angleTo(Act.top(var38).getLocation()) / 180.0F;
                              }
                           } else {
                              Spots.State var55 = Spots.blast(var1, var49.pos(), var49.vel(), var46, 6.0F, 6, var47);
                              AABB var57 = var7.move(var55.pos().subtract(Spots.now(var1)));
                              boolean var58 = Act.closest(var57).distanceTo(mc.player.getEyePosition()) <= mc.player.entityInteractionRange() - 0.2;
                              var53 = var24 * (var24 >= this.effHealth(var1) ? 2 : 1) * (var58 ? 2.5F : 0.4F);
                              if (this.dtap && this.landsOn(var38)) {
                                 var53 *= 0.1F;
                              }

                              if (plan) {
                                 // Triple: am wichtigsten ist, dass der Schlag in der Luft danach trifft
                                 var53 = near > 90.0 ? var24 * 0.1F : 1000.0F - 100.0F * (float)Math.max(near, mc.player.entityInteractionRange() - 0.8) + var24 - (this.rotate.value ? W1 * swing : 0.0F);
                              }
                           }

                           if (this.rotate.value && this.past(var38, var4 ? var8 : var7)) {
                              // An ihm vorbei zielen geht, ist aber wackliger als ein freier Platz daneben
                              var53 *= plan ? 0.93F : 0.8F;
                           }

                           var12.add(new Crystal.AutoTTap.Pick(var38.immutable(), var43, var24, var53 * (var39 ? 1.03F : 1.0F), kills));
                        }
                     }
                  }
               } else {
                  var6[2]++;
               }
            }
         }

         var12.sort((var0, var1x) -> Float.compare(var1x.score(), var0.score()));
         this.why = Arrays.toString(var6);
         return var12;
      }

      /** Verdeckt er den Platz oder den Crystal ganz? Dahinter ist erlaubt, solange das Fadenkreuz an seiner Hitbox vorbeikommt. */
      private boolean behind(BlockPos p, AABB now, AABB then) {
         if (then != null) {
            return this.hidden(p, then);
         }

         if (this.flight != null && !this.flight.isEmpty()) {
            int blow = Math.min(this.flight.size() - 1, this.soonest);

            for (int i : new int[]{Math.min(blow, 2), blow}) {
               if (this.hidden(p, now.move(this.flight.get(i).pos().subtract(Spots.now(this.enemy))))) {
                  return true;
               }
            }

            return false;
         }

         return this.hidden(p, now);
      }

      /** Steht er vor der Mitte des Platzes, jetzt oder wenn es ans Sprengen geht? */
      private boolean past(BlockPos p, AABB him) {
         Vec3 eye = mc.player.getEyePosition();
         Vec3 top = Vec3.atBottomCenterOf(p.above());
         AABB b = him.inflate(0.1);
         if (b.clip(eye, top).isPresent() || b.clip(eye, top.add(0.0, 1.0, 0.0)).isPresent()) {
            return true;
         }

         if (this.flight != null) {
            for (int i = 0; i < Math.min(this.flight.size(), this.soonest + 1); i++) {
               AABB at = b.move(this.flight.get(i).pos().subtract(Spots.now(this.enemy)));
               if (at.clip(eye, top).isPresent() || at.clip(eye, top.add(0.0, 1.0, 0.0)).isPresent()) {
                  return true;
               }
            }
         }

         return false;
      }

      private boolean hidden(BlockPos p, AABB him) {
         Vec3 eye = mc.player.getEyePosition();
         AABB b = him.inflate(0.05);
         if (b.contains(eye)) {
            return true;
         }

         Vec3 top = Vec3.atBottomCenterOf(p.above());
         boolean block = false;
         boolean crystal = false;

         for (double x = -0.8; x <= 0.81; x += 0.4) {
            for (double z = -0.8; z <= 0.81; z += 0.4) {
               block |= Math.abs(x) < 0.5 && Math.abs(z) < 0.5 && b.clip(eye, top.add(x, 0.0, z)).isEmpty();

               for (double y = 0.2; y < 2.0 && !crystal; y += 0.4) {
                  crystal = b.clip(eye, top.add(x, y, z)).isEmpty();
               }
            }
         }

         return !block || !crystal;
      }

      /** Wie weit die Kamera zur Seite muss, um von a nach b zu kommen. */
      private static float yaw(BlockPos a, BlockPos b) {
         return Mth.wrapDegrees(Rot.angles(Act.top(b).getLocation())[0] - Rot.angles(Act.top(a).getLocation())[0]);
      }

      /** Liegen die zwei Plätze von mir aus gesehen auf verschiedenen Seiten vom Gegner? */
      private boolean across(BlockPos a, BlockPos b) {
         float him = Rot.angles(Spots.box(this.enemy).getCenter())[0];
         float l = Mth.wrapDegrees(Rot.angles(Act.top(a).getLocation())[0] - him);
         float r = Mth.wrapDegrees(Rot.angles(Act.top(b).getLocation())[0] - him);
         return l * r < 0.0F && Math.min(Math.abs(l), Math.abs(r)) > 3.0F && Math.abs(yaw(a, b)) > 12.0F;
      }

      private boolean clear(BlockPos var1) {
         return mc.level
            .getEntities(
               (Entity)null,
               new AABB(var1).expandTowards(0.0, 1.0, 0.0),
               var1x -> !var1x.isSpectator() && !(var1x instanceof ItemEntity) && var1x.getId() != this.brokenId
            )
            .isEmpty();
      }

      /** Landet er nach diesem Crystal so nah, dass ich beim Hinterherlaufen noch einen Platz neben ihm erreiche? */
      private boolean comesDown(LivingEntity e, Vec3 at, Vec3 vel, Vec3 crystal) {
         Spots.State st = Spots.blast(e, at, vel, crystal, 6.0F, 1, null);
         AABB b = Spots.box(e);
         Vec3 from = Spots.now(e);

         for (int k = 1; k < FALL; k++) {
            if (this.stands(st)) {
               Vec3 to = st.pos().subtract(mc.player.position());
               double way = Math.sqrt(to.x * to.x + to.z * to.z);
               return Math.abs(to.y) < 2.5 && way - (this.follow.value ? 0.2 * (k + 3) : 0.0) < 3.8;
            }

            st = Spots.fly(b.move(st.pos().subtract(from)), st.pos(), st.vel(), 1);
         }

         return false;
      }

      /** Schaden vom dritten Crystal, nachdem der zweite ihn weggeschleudert hat und sein Schutz vorbei ist. Am Boden zählt es nicht mehr. */
      private float last(LivingEntity e, Vec3 at, Vec3 vel, Vec3 crystal) {
         float best = 0.0F;

         for (int k = 11; k <= 15; k += 2) {
            Spots.State st = Spots.blast(e, at, vel, crystal, 6.0F, k, null);
            if (this.stands(st)) {
               break;
            }

            best = Math.max(best, Dmg.explosionAt(e, st.pos(), crystal, 6.0F, null));
         }

         return best;
      }

      private float side(LivingEntity var1, BlockPos var2) {
         Vec3 var3 = var1.position().subtract(mc.player.position()).multiply(1.0, 0.0, 1.0);
         Vec3 var4 = Vec3.atCenterOf(var2).subtract(var1.position()).multiply(1.0, 0.0, 1.0);
         if (!(var3.lengthSqr() < 1.0E-4) && !(var4.lengthSqr() < 1.0E-4)) {
            double var5 = var3.normalize().dot(var4.normalize());
            return var5 > 0.35 ? 0.35F : (var5 < -0.35 ? 0.85F : 1.0F);
         } else {
            return 1.0F;
         }
      }

      private boolean dies(Vec3 var1) {
         return this.safe.value && Dmg.explosion(mc.player, var1, 6.0F) >= Dmg.health(mc.player) && !Dmg.holdsTotem(mc.player);
      }

      private void crystal() {
         if (!this.enemy.isAlive()) {
            this.done();
         } else {
            boolean var1 = this.step == 6 && this.crystals == 1;
            if (var1 && this.lastNoTotem.value && Dmg.holdsTotem(this.enemy)) {
               this.abort("Er hält noch ein Totem, Abbruch");
            } else if (var1 && !this.dtap && this.hopeless.value && !this.lastKills()) {
               // Hier trifft der dritte ihn nicht oder reicht nicht. Dann auf einen neuen Obsidian näher an seine Landestelle
               Third t = this.third();
               if (t == null) {
                  this.aim();
               } else {
                  this.move(t);
               }
            } else if (var1 && !this.dtap && this.hopeless.value && !this.base.equals(this.moved) && this.tight()) {
               // Reicht hier nur ganz knapp, auf dem anderen Platz sicher
               this.move(this.third());
            } else {
               int var2 = this.step == 2 ? 3 : 7;
               EndCrystal var3 = Act.crystalOn(this.base);
               if (var3 != null && var3.getId() != this.brokenId) {
                  this.go(var2, 0);
               } else if (!Act.crystalBase(this.base)) {
                  if (++this.waited > 3) {
                     if (++this.repick > 2) {
                        this.abort("Obsidian fehlt");
                        return;
                     }

                     log("Obsidian kam nicht an, neuer Platz");
                     this.go(this.step == 2 ? 1 : 5, 0);
                  }
               } else {
                  Vec3 var4 = Crystal.AutoDtap.spot(this.base);
                  float var5 = Dmg.explosion(this.enemy, var4, 6.0F);
                  boolean var6 = !this.noHit && this.enemy.getDeltaMovement().distanceToSqr(this.velAtHit) < 1.0E-6;

                  for (int var7 = 1; var7 <= 8 && this.step == 2; var7++) {
                     var5 = Math.max(
                        var5, Dmg.explosionAt(this.enemy, Spots.predict(this.enemy, var7, var6 ? 0.4 : 0.0, var6 ? this.hitExtra : 0.0), var4, 6.0F, null)
                     );
                  }

                  if (var5 < this.minDmg.get() * 0.6F && !this.base.equals(this.moved) && !(!this.dtap && this.step == 6 && this.lastKills())) {
                     this.abort("Gegner ist zu weit weg");
                  } else if (this.dies(var4)) {
                     this.abort("Zu nah, du würdest sterben");
                  } else if (!this.clear(this.base.above())) {
                     if (++this.waited > 8) {
                        this.abort("Etwas steht auf dem Obsidian");
                     }

                     this.aim();
                  } else if (!Act.breakable(this.base) && !this.base.equals(this.moved)) {
                     // Beim Hinterherlaufen kommt er gleich wieder in Reichweite
                     Vec3 to = Vec3.atCenterOf(this.base).subtract(mc.player.position()).multiply(1.0, 0.0, 1.0).normalize();
                     if (this.step == 2 && this.follow.value && mc.player.onGround() && mc.player.getDeltaMovement().dot(to) > 0.02 && ++this.waited < 4) {
                        this.aim();
                        return;
                     }

                     log("Obsidian ist jetzt zu weit zum Zerschlagen, neuer Platz");
                     if (++this.repick > 2) {
                        this.abort("Zu weit weg");
                     } else {
                        this.go(this.step == 2 ? 1 : 5, 0);
                     }
                  } else {
                     InteractionHand var8 = Crystal.hold(Items.END_CRYSTAL);
                     if (var8 == null) {
                        this.abort("Keine Crystals in der Hotbar");
                     } else if (Inv.changed()) {
                        this.aim();
                     } else if (this.face(this.base)) {
                        if (this.spare() && !this.gate.combo(this.freeNext())) {
                           return;
                        }

                        if (Act.use(this.click, var8)) {
                           log("Crystal gesetzt, Schaden etwa " + Math.round(var5));
                           this.go(var2, var2 == 3 ? this.place1.i() : this.place2.i());
                        } else if (++this.waited > 8) {
                           this.abort("Crystal ließ sich nicht setzen");
                        }
                     }
                  }
               }
            }
         }
      }

      /** Kann der letzte Crystal ihn noch besiegen, bevor er landet? Braucht den zweiten Pop und genug Schaden. */
      private boolean lastKills() {
         return this.lastBest() >= this.effHealth(this.enemy) * 0.95F;
      }

      private boolean tight() {
         if (this.lastBest() >= this.effHealth(this.enemy) + 1.0F) {
            return false;
         }

         Third t = this.third();
         return t != null && t.dmg() >= this.effHealth(this.enemy) + 1.0F;
      }

      /** So viel macht der Crystal auf diesem Obsidian höchstens, bis er landet. */
      private float lastBest() {
         if (this.pops < this.before()) {
            return -1.0F;
         }

         float best = 0.0F;
         Vec3 at = Crystal.AutoDtap.spot(this.base);
         int prot = Dmg.protectedFor(this.enemy);

         // Bis er landet: oben ist er oft zu weit weg, beim Herunterfallen kommt er dem Crystal wieder nah
         int down = 0;

         for (int k = 1; k <= FALL; k += k < 12 ? 1 : 2) {
            Spots.State st = Spots.server(this.enemy, k);
            float raw = Dmg.explosionRawAt(this.enemy, st.pos(), at, 6.0F, null);
            best = Math.max(best, Dmg.reduce(this.enemy, k > prot ? raw : Dmg.counts(this.enemy, raw)));
            if (this.stands(st) && ++down > GROUND) {
               break;
            }
         }

         return best;
      }

      /** Zwei Totems sind weg und der letzte Crystal reicht auch noch kurz nach der Landung. */
      private boolean afterLanding() {
         return !this.dtap && (this.step >= 6 && this.lastKills() || this.step >= 5 && this.third() != null);
      }

      /** So viele Totems müssen vor diesem Crystal schon weg sein. */
      private int before() {
         return this.step >= 6 && this.crystals == 1 ? 2 : 1;
      }

      /** Zweiter oder dritter Crystal vom T-Tap: auf den darf man warten, bis er wieder herunterkommt. */
      private boolean patient() {
         return !this.dtap && this.step == 7 && this.pops > 0;
      }

      private record Third(BlockPos pos, BlockHitResult hit, float dmg, int in) {
      }

      private BlockPos moved;
      private Third found;
      /** Nach diesem Platz käme auch der dritte Crystal noch hin. */
      private boolean foundGood;
      private String noThird = "";
      private long foundAt = -1L;

      /** Ein anderer Platz für den letzten Crystal: Er fliegt nach dem zweiten in hohem Bogen, dort wo er herunterkommt reicht es fast immer. */
      private Third third() {
         if (this.foundAt == Inv.now()) {
            return this.found;
         }

         this.foundAt = Inv.now();
         this.found = null;
         this.foundGood = false;
         if (this.pops < this.before() || !this.enemy.isAlive()) {
            return null;
         }

         // So lange dauern Drehen, Obsidian, Crystal und der Schlag darauf
         int soon = 5 + Spots.lag();
         AABB box = Spots.box(this.enemy);
         Vec3 from = Spots.now(this.enemy);
         List<Vec3> path = new ArrayList<>();
         List<Spots.State> states = new ArrayList<>();
         int down = 0;

         for (int k = 0; k <= FALL; k++) {
            Spots.State st = Spots.server(this.enemy, k);
            path.add(st.pos());
            states.add(st);
            if (k > 0 && this.stands(st) && ++down > GROUND) {
               break;
            }
         }

         if (path.size() <= soon) {
            return null;
         }

         LinkedHashSet<BlockPos> around = new LinkedHashSet<>();

         for (int k = path.size() - 1; k >= soon; k -= 5) {
            BlockPos under = Spots.support(box.move(path.get(k).subtract(from)));

            for (int y = 0; y <= 1; y++) {
               for (int x = -2; x <= 2; x++) {
                  for (int z = -2; z <= 2; z++) {
                     around.add(under.offset(x, y, z));
                  }
               }
            }
         }

         Vec3 eye = mc.player.getEyePosition();
         float need = this.effHealth(this.enemy);
         int prot = Dmg.protectedFor(this.enemy);
         List<Third> near = new ArrayList<>();

         for (BlockPos p : around) {
            boolean lies = Act.crystalBase(p);
            if (!lies && !Act.state(p).canBeReplaced()
               || !Act.state(p.above()).isAir()) {
               continue;
            }

            AABB block = new AABB(p);
            Vec3 at = Crystal.AutoDtap.spot(p);
            double best = 3.5;
            int when = -1;

            for (int k = 1; k < path.size(); k++) {
               if (!lies && block.intersects(box.move(path.get(k).subtract(from)))) {
                  break;
               }

               double d = path.get(k).distanceTo(at);
               if (k >= soon && d < best && this.reaches(p, at, k)) {
                  best = d;
                  when = k;
               }
            }

            if (when > 0) {
               near.add(new Third(p.immutable(), null, (float)best, when));
            }
         }

         near.sort((a, b) -> Float.compare(a.dmg(), b.dmg()));
         float top = 0.0F;
         float strong = 0.0F;
         Third strongest = null;
         int tries = 0;

         for (Third t : near) {
            BlockPos p = t.pos();
            boolean lies = Act.crystalBase(p);
            Vec3 at = Crystal.AutoDtap.spot(p);
            BlockHitResult hit = lies ? null : Act.legitHit(p, true);
            boolean now = Act.top(p).getLocation().distanceTo(eye) <= mc.player.blockInteractionRange();
            // Noch zu weit: hinlaufen und dann setzen
            if (now && (lies ? Act.face(p) == null : hit == null) || !lies && (!Act.free(p) || Spots.coming(p)) || !now && !lies && Act.state(p.below()).canBeReplaced()) {
               continue;
            }

            if (!this.clear(p.above()) || this.dies(at)) {
               continue;
            }

            if (++tries > 24) {
               break;
            }

            float raw = Dmg.explosionRawAt(this.enemy, path.get(t.in()), at, 6.0F, lies ? null : p);
            float dmg = Dmg.reduce(this.enemy, t.in() > prot ? raw : Dmg.counts(this.enemy, raw));
            if (dmg > strong) {
               strong = dmg;
               strongest = t;
            }

            if (dmg >= need + 0.5F) {
               float score = Math.min(dmg, need + 5.0F)
                  - (this.rotate.value ? 0.03F * (float)Rot.angleTo(Act.top(p).getLocation()) : 0.0F)
                  + (p.equals(this.wanted) ? 2.0F : 0.0F)
                  + (now ? 3.0F : 0.0F)
                  + 100.0F;
               boolean good = false;
               if (this.before() == 1) {
                  // Danach kommt noch einer: er soll so wegfliegen, dass ich an die Landestelle noch hinkomme
                  for (int k = Math.max(soon, t.in() - 4); k <= Math.min(path.size() - 1, t.in() + 4); k += 2) {
                     Spots.State st = states.get(k);
                     if (this.stands(st)) {
                        break;
                     }

                     float power = Dmg.explosionRawAt(this.enemy, st.pos(), at, 6.0F, lies ? null : p);
                     if (Dmg.reduce(this.enemy, k > prot ? power : Dmg.counts(this.enemy, power)) >= need + 0.5F && this.comesDown(this.enemy, st.pos(), st.vel(), at)) {
                        score += 30.0F;
                        good = true;
                        break;
                     }
                  }
               }
               if (score > top) {
                  top = score;
                  this.found = new Third(p, now ? hit : null, dmg, t.in());
                  this.foundGood = good;
               }
            }
         }

         if (this.found == null) {
            Vec3 end = path.get(path.size() - 1);
            this.noThird = String.format(Locale.ROOT, "unten nach %d Ticks bei %.1f %.1f %.1f, ich %.1f %.1f, %d Plätze nah genug, %d geprüft, höchstens %.1f (Abstand %.1f, in %d Ticks), brauche %.1f",
               path.size() - 1, end.x, end.y, end.z, mc.player.getX(), mc.player.getZ(), near.size(), tries, strong, strongest == null ? 0.0F : strongest.dmg(), strongest == null ? 0 : strongest.in(), need);
         }

         return this.found;
      }

      /** Komme ich rechtzeitig nah genug an den Platz und an den Crystal darauf? Ich laufe dabei hin. */
      private boolean reaches(BlockPos p, Vec3 crystal, int k) {
         return this.eyeAt(crystal, k - 3).distanceTo(Act.top(p).getLocation()) <= mc.player.blockInteractionRange() - 0.2
            && this.gap(this.eyeAt(crystal, k), new AABB(crystal.x - 1.0, crystal.y, crystal.z - 1.0, crystal.x + 1.0, crystal.y + 2.0, crystal.z + 1.0))
               <= mc.player.entityInteractionRange() - 0.15;
      }

      private double gap(Vec3 eye, AABB b) {
         return new Vec3(Compat.clamp(eye.x, b.minX, b.maxX), Compat.clamp(eye.y, b.minY, b.maxY), Compat.clamp(eye.z, b.minZ, b.maxZ)).distanceTo(eye);
      }

      private Vec3 eyeAt(Vec3 goal, int ticks) {
         Vec3 me = mc.player.position();
         Vec3 to = goal.subtract(me).multiply(1.0, 0.0, 1.0);
         double way = to.length();
         if (this.follow.value && way > 2.0 && ticks > 1) {
            me = me.add(to.scale(Math.min(way - 2.0, 0.2 * (ticks - 1)) / way));
         }

         return me.add(0.0, mc.player.getEyeHeight(), 0.0);
      }

      private void move(Third t) {
         if (t.hit() == null && (!Act.crystalBase(t.pos()) || Act.top(t.pos()).getLocation().distanceTo(mc.player.getEyePosition()) > mc.player.blockInteractionRange())) {
            this.wanted = t.pos();
            this.preselect(Items.OBSIDIAN);
            if (this.rotate.value) {
               Vec3 to = Act.top(t.pos()).getLocation();
               Rot.look(() -> to, this.turn(), 0.0, 26);
            }

            return;
         }

         if (t.hit() != null) {
            InteractionHand hand = Crystal.hold(Items.OBSIDIAN);
            if (hand == null) {
               this.aim();
               return;
            }

            this.wanted = t.pos();
            Vec3 to = t.hit().getLocation();
            if (this.rotate.value) {
               Rot.look(() -> to, this.turn(), 0.0, 26);
               if (!Act.looksAt(t.hit())) {
                  return;
               }
            }

            if (Inv.changed() || !Act.use(t.hit(), hand)) {
               return;
            }
         }

         this.wanted = null;
         this.base = t.pos();
         this.moved = t.pos();
         this.brokenId = -1;
         this.waited = 0;
         log(String.format(Locale.ROOT, "Neuer Platz für den letzten Crystal bei %s, Schaden etwa %.0f in %d Ticks", t.pos().toShortString(), t.dmg(), t.in()));
         this.preselect();
      }

      private void blow() {
         EndCrystal var1 = Act.crystalOn(this.base);
         if (var1 != null && var1.getId() == this.brokenId) {
            var1 = null;
         }

         if (var1 == null) {
            if (++this.waited > 10) {
               log("Crystal kam nicht an, neu setzen");
               this.go(this.step == 3 ? 2 : 6, 0);
            } else {
               this.aim();
            }
         } else {
            boolean var2 = this.step == 7 && this.crystals == 1 || this.patient();
            if (Act.distance(var1) > mc.player.entityInteractionRange()) {
               if (++this.waited > (var2 ? FALL : 10)) {
                  this.abort("Crystal ist zu weit weg zum Zerschlagen");
               }
            } else if (!this.blowNow(var1, var2)) {
               this.waited++;
               this.aim();
            } else if (!this.aimedBox(var1)) {
               if (++this.waited > 20) {
                  this.abort("Er steht im Weg");
               }
            } else {
               if (this.spare() && !this.gate.combo(this.sameNext(var1))) {
                  return;
               }

               float var3 = this.enemy.isAlive() ? Dmg.explosionRawAt(this.enemy, Spots.now(this.enemy, 1), var1.position(), 6.0F, null) : 0.0F;
               float var4 = this.enemy.isAlive() ? Dmg.reduce(this.enemy, Dmg.counts(this.enemy, var3)) : 0.0F;
               this.ours = true;

               try {
                  Act.attack(var1);
               } finally {
                  this.ours = false;
               }

               this.brokenId = var1.getId();
               Vec3 var5 = Spots.now(this.enemy, 1);
               log(
                  String.format(
                     Locale.ROOT,
                     "Crystal gesprengt (Abstand Füße %.2f, Gegner %.2f %.2f %.2f, Crystal %.2f %.2f %.2f): zählt etwa %.1f von %.1f, Leben %.1f, Schutzzeit %d",
                     var5.distanceTo(var1.position()),
                     var5.x,
                     var5.y,
                     var5.z,
                     var1.getX(),
                     var1.getY(),
                     var1.getZ(),
                     var4,
                     Dmg.reduce(this.enemy, var3),
                     this.effHealth(this.enemy),
                     Dmg.protectedFor(this.enemy)
                  )
               );
               if (this.step == 3) {
                  this.sinceBlow = 0;
                  this.go(4, this.break1.i());
               } else if (++this.crystals >= (this.dtap ? 1 : 2)) {
                  // Dtap sind genau zwei Crystals, T-Tap drei
                  this.done();
               } else {
                  this.sinceSecond = 0;
                  this.moved = null;
                  this.go(6, this.break2.i());
               }
            }
         }
      }

      /** Bis zum Schlag in der Luft zählt beim T-Tap jeder Tick, dort wird nie verzögert. */
      private boolean spare() {
         return this.dtap || this.step >= 6 && !this.landsSoon();
      }

      private boolean stands(Spots.State st) {
         AABB b = Spots.box(this.enemy);
         return st.vel().y <= 0.0 && st.pos().y - Spots.floor(b.move(st.pos().subtract(Spots.now(this.enemy)))) < 0.05;
      }

      /** Käme er beim Herunterfallen auf diesem Obsidian auf? Dann wäre er zu früh gelandet und die Kombo vorbei. */
      private boolean landsOn(BlockPos p) {
         if (this.flight == null) {
            return false;
         }

         AABB b = Spots.box(this.enemy).inflate(0.08);
         AABB top = new AABB(p).expandTowards(0.0, 0.15, 0.0);

         for (Spots.State st : this.flight) {
            if (st.vel().y < 0.0 && top.intersects(b.move(st.pos().subtract(Spots.now(this.enemy))))) {
               return true;
            }
         }

         return false;
      }

      /** Fliegt er in den nächsten Ticks durch diesen Platz? */
      private boolean flies(AABB var1) {
         if (this.flight == null) {
            return false;
         }

         AABB b = Spots.box(this.enemy).inflate(0.08);

         for (int i = 0; i < Math.min(this.flight.size(), Spots.lag() + 2); i++) {
            if (var1.intersects(b.move(this.flight.get(i).pos().subtract(Spots.now(this.enemy))))) {
               return true;
            }
         }

         return false;
      }

      /** Abstand zum Gegner, wenn der Crystal ihn aus diesem Zustand wegschleudert und dann so viele Ticks vergehen. */
      private double hitDist(Spots.State st, Vec3 crystal, int ticks, BlockPos extra) {
         Vec3 p = Spots.blast(this.enemy, st.pos(), st.vel(), crystal, 6.0F, ticks, extra).pos();
         // Der Crystal schleudert auch mich zurück
         Vec3 me = Spots.blast(mc.player, mc.player.position(), mc.player.getDeltaMovement(), crystal, 6.0F, ticks, extra).pos();
         Vec3 to = p.subtract(me).multiply(1.0, 0.0, 1.0);
         if (this.follow.value && to.length() > 1.7) {
            me = me.add(to.normalize().scale(Math.min(to.length() - 1.7, 0.012 * ticks * ticks)));
         }

         AABB b = Spots.box(this.enemy).move(p.subtract(Spots.now(this.enemy)));
         Vec3 eye = me.add(0.0, mc.player.getEyeHeight(), 0.0);
         return new Vec3(Compat.clamp(eye.x, b.minX, b.maxX), Compat.clamp(eye.y, b.minY, b.maxY), Compat.clamp(eye.z, b.minZ, b.maxZ)).distanceTo(eye);
      }

      private double hitDist(EndCrystal var1, int k) {
         Spots.State st = Spots.server(this.enemy, k);
         return this.stands(st) || this.counted(var1, k) < this.effHealth(this.enemy) + 0.05F
            ? 99.0
            : this.hitDist(st, var1.position(), Math.max(2, Dmg.protectedFor(this.enemy) - k + 1), null);
      }

      private boolean blowNow(EndCrystal var1, boolean var2) {
         if (!this.enemy.isAlive()) {
            return true;
         }

         if (this.step == 3 && !this.dtap && this.counted(var1, 1) >= this.effHealth(this.enemy) + 0.05F) {
            double reach = mc.player.entityInteractionRange() - 0.05;
            double now = this.hitDist(Spots.server(this.enemy, 1), var1.position(), Math.max(2, Dmg.protectedFor(this.enemy)), null);
            // Warten nur, wenn der Schlag danach sonst nicht hinkommt, höchstens 3 Ticks und nie bis kurz vor der Landung
            if (now > reach + 0.25 && this.held < 3) {
               for (int k = 2; k <= 5 && !this.stands(Spots.server(this.enemy, k + 1)); k++) {
                  double d = this.hitDist(var1, k);
                  if (d <= reach) {
                     this.held++;
                     log(String.format(Locale.ROOT, "Warte mit dem Crystal, Schlag danach jetzt %.1f, in %d Ticks %.1f", now, k - 1, d));
                     return false;
                  }
               }
            }

            log(String.format(Locale.ROOT, "Schlag danach auf etwa %.1f Blöcke, ich %.2f %.2f %.2f", now, mc.player.getX(), mc.player.getY(), mc.player.getZ()));
            return true;
         }

         // Kurz vor der Landung sofort sprengen: das hebt ihn wieder hoch, sonst wäre die Kombo vorbei
         if (this.land.value
            && !this.enemy.onGround()
            && (this.stands(Spots.server(this.enemy, 2)) || this.stands(Spots.server(this.enemy, 3)))
            && this.counted(var1, 1) > 0.5F
            && !(this.counted(var1, 1) < this.effHealth(this.enemy) && this.counted(var1, 2) >= this.effHealth(this.enemy) + 0.3F)
            && !(var2 && this.lastKills())) {
            log("Er landet gleich, jetzt sprengen");
            return true;
         }

         float var3 = this.effHealth(this.enemy);
         double var4 = this.rotate.value && !this.onBox(var1) ? Rot.angleTo(var1.getBoundingBox().getCenter()) : 0.0;
         int var6 = var4 < 12.0 ? 0 : (var4 < 30.0 ? 1 : 2);
         float var7 = this.counted(var1, 1 + var6);
         int edge = this.lastChance(var1, var3);
         if (edge > 0) {
            return edge == 1;
         }

         if (!(var7 >= var3 + 0.05F) && this.waited <= (var2 ? FALL : 16) && (var2 || !(var7 >= var3 * 0.9F) || !(this.enemy.getDeltaMovement().y < -0.05) || Math.max(this.counted(var1, 2 + var6), this.counted(var1, 3 + var6)) >= var3)) {
            float var8 = 0.0F;
            int down = 0;
            int var9 = var2 ? FALL - Math.min(this.waited, FALL - 4) : Math.min(14, Math.max(this.dtap && this.crystals == 0 ? 12 : 4, Dmg.protectedFor(this.enemy) + 2));

            for (int var10 = 2 + var6; var10 <= var9 + var6; var10 += var10 < 14 ? 1 : 2) {
               if (var2 && this.stands(Spots.server(this.enemy, var10)) && ++down > GROUND) {
                  break;
               }

               var8 = Math.max(var8, this.counted(var1, var10));
            }

            if (var7 < var3 && var8 >= var3) {
               return false;
            }

            if (this.patient() && this.crystals == 0 && this.noPop.value && var8 < var3) {
               // Hier poppt der zweite ihn nie. Lieber einen Platz suchen, an dem er herunterkommt
               Third t = this.third();
               if (t != null && !t.pos().equals(this.base)) {
                  log("Der zweite Crystal poppt hier nicht, neuer Platz");
                  this.wanted = t.pos();
                  this.go(5, 0);
                  return false;
               }
            }

            boolean var13 = !(var8 > var7 + 0.4F);
            if (var13 && var7 < var3) {
               StringBuilder var11 = new StringBuilder();

               for (int var12 = 1; var12 <= Math.min(var9, 14); var12++) {
                  var11.append(String.format(Locale.ROOT, " %d:%.1f/%.2f", var12, this.counted(var1, var12), Spots.now(this.enemy, var12).y));
               }

               log(
                  String.format(Locale.ROOT, "Sprenge ohne Pop: jetzt %.1f, Leben %.1f, Schutz %d, Vorschau%s", var7, var3, Dmg.protectedFor(this.enemy), var11)
               );
            }

            return var13;
         } else {
            return !this.betterLater(var1, var7);
         }
      }

      /**
       * Der Server schützt ihn 10 Ticks, ich rechne sonst mit einem mehr als Reserve. Ist er danach schon zu tief,
       * dann genau im letzten Tick sprengen. So viele Ticks sind es bis dahin, 0 wenn es das nicht braucht.
       */
      private int lastChance(EndCrystal c, float need) {
         int prot = Dmg.protectedFor(this.enemy);
         if (this.dtap || !this.waitHurt.value || prot < 1 || prot > 8) {
            return 0;
         }

         for (int k = 1; k <= prot + 6; k++) {
            if (this.counted(c, k) >= need + 0.05F) {
               return 0;
            }
         }

         Vec3 at = Spots.now(this.enemy, prot);
         return Dmg.reduce(this.enemy, Dmg.explosionRawAt(this.enemy, at, c.position(), 6.0F, null)) >= need + 0.3F ? prot : 0;
      }

      /** Poppt der zweite jetzt schon, aber der Gegner flöge dann außer Reichweite? Dann auf den Moment warten, nach dem auch der dritte noch geht. */
      private boolean betterLater(EndCrystal c, float now) {
         if (!this.patient() || this.crystals != 0 || !this.hopeless.value || now < this.effHealth(this.enemy)) {
            return false;
         }

         Spots.State first = Spots.server(this.enemy, 1);
         if (this.comesDown(this.enemy, first.pos(), first.vel(), c.position())) {
            return false;
         }

         for (int k = 2; k <= 24; k++) {
            Spots.State st = Spots.server(this.enemy, k);
            if (this.stands(st)) {
               return false;
            }

            if (this.counted(c, k) >= this.effHealth(this.enemy) + 0.4F && this.comesDown(this.enemy, st.pos(), st.vel(), c.position())) {
               if (this.held++ == 0) {
                  log("Zweiter Crystal wartet " + (k - 1) + " Ticks, damit der dritte noch hinkommt");
               }

               return true;
            }
         }

         return false;
      }

      /** Einen Tick später sprengen nur, wenn der Schaden in den nächsten Ticks sicher auch noch reicht. */
      private boolean sameNext(EndCrystal var1) {
         float var2 = this.counted(var1, 1);
         float var3 = Math.min(this.counted(var1, 2), this.counted(var1, 3));
         float var4 = this.effHealth(this.enemy);
         return Human.reachSlack(var1, mc.player.entityInteractionRange()) > 1 && (var2 >= var4 ? var3 >= var4 + 1.0F : var3 >= var2 * 0.98F);
      }

      /** Einen Tick später in der Luft schlagen nur, wenn er noch in Reichweite und hoch genug ist. */
      private boolean airNext() {
         return Human.reachSlack(this.enemy, mc.player.entityInteractionRange()) > 2
            && (this.enemy.onGround() || Spots.now(this.enemy, 3).y > Spots.floor(Spots.box(this.enemy)) + 0.4);
      }

      /** Einen Tick später setzen nur, wenn er bis zum Sprengen sowieso noch geschützt ist und nicht in den Platz fliegt. */
      private boolean freeNext() {
         if (Dmg.protectedFor(this.enemy) < 5) {
            return false;
         }

         AABB var1 = new AABB(this.base.above()).expandTowards(0.0, 1.0, 0.0).inflate(0.1);

         for (int var2 = 0; var2 <= 4; var2++) {
            if (var1.intersects(this.enemy.getBoundingBox().move(Spots.now(this.enemy, var2).subtract(this.enemy.position())))) {
               return false;
            }
         }

         return Act.breakable(this.base);
      }

      private float counted(EndCrystal var1, int var2) {
         Vec3 var3 = Spots.now(this.enemy, var2);
         float var4 = Dmg.explosionRawAt(this.enemy, var3, var1.position(), 6.0F, null);
         if (this.waitHurt.value) {
            int var5 = Dmg.protectedFor(this.enemy) - (var2 - 1);
            if (var5 > 0) {
               var4 = Dmg.counts(this.enemy, var4);
            }
         }

         return Dmg.reduce(this.enemy, var4);
      }

      private float effHealth(LivingEntity var1) {
         float var2 = Dmg.health(var1);
         if (!(var1 instanceof Player) && this.pops > 0 && var1.getAbsorptionAmount() <= 0.0F) {
            var2 += 8.0F;
         }

         return var2;
      }

      /** Nach dem Schlag in der Luft muss der Blick schnell von oben auf den Boden, sonst landet er vorher. */
      private double turn() {
         return this.step >= 1 ? Math.max(1400.0, this.speed.get()) : this.speed.get();
      }

      private void aim() {
         if (this.rotate.value && this.enemy != null) {
            Vec3 var1 = null;
            if (this.step != 0 && this.step != 4) {
               if (this.base == null || this.step != 2 && this.step != 6) {
                  if (this.base != null && (this.step == 3 || this.step == 7)) {
                     EndCrystal var2 = Act.crystalOn(this.base);
                     Vec3 free = var2 != null && var2.getId() != this.brokenId ? Act.point(var2) : null;
                     var1 = free != null ? free : Act.top(this.base).getLocation().add(0.0, 1.0, 0.0);
                  }
               } else {
                  BlockHitResult free = Act.face(this.base);
                  var1 = free != null ? free.getLocation() : Act.top(this.base).getLocation();
               }
            } else {
               if (this.enemy.isAlive()) {
                  this.track();
               }

               return;
            }

            if (var1 != null) {
               Vec3 var3 = var1;
               Rot.look(() -> var3, this.turn(), 0.0, 26, this.eta);
            }
         }
      }

      /** Bleibt weich am Gegner dran und schaut dorthin, wo er im nächsten Tick ist. */
      private void track() {
         LivingEntity e = this.enemy;
         Vec3 near = Act.closest(e.getBoundingBox().deflate(0.15));
         // Ist die nächste Stelle verdeckt, auf eine freie schauen
         Vec3 free = near.distanceToSqr(mc.player.getEyePosition()) > 0.01 && Act.blocked(near) ? Act.point(e) : null, off = free == null ? null : free.subtract(e.position());
         double wide = off != null ? 0.0 : this.roam(e, near);
         Rot.look(() -> {
            double k = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            if (off != null) {
               return e.position().add(off).add((e.getX() - e.xo) * k, (e.getY() - e.yo) * k, (e.getZ() - e.zo) * k);
            }

            AABB b = e.getBoundingBox().deflate(0.15).move((e.getX() - e.xo) * k, (e.getY() - e.yo) * k, (e.getZ() - e.zo) * k);
            Vec3 p = Act.closest(b);
            return p.distanceToSqr(mc.player.getEyePosition()) < 0.01 ? b.getCenter() : wide > 0.0 ? p.lerp(Rot.body(e, b), wide) : p;
         }, this.turn(), 0.0, 26, this.eta);
      }

      /** Nicht immer die nächste Stelle treffen: So weit darf der Blick zu einer anderen Stelle wandern, dass der Schlag sicher noch sitzt. */
      private double roam(LivingEntity e, Vec3 near) {
         Vec3 eye = mc.player.getEyePosition();
         AABB b = e.getBoundingBox();
         double most = mc.player.entityInteractionRange() - 0.08;
         if (b.contains(eye)) {
            return 0.0;
         }

         if (near.distanceTo(eye) > most) {
            return near.distanceTo(eye) > most + 1.0 ? 0.8 : 0.0;
         }

         Vec3 to = Rot.body(e, b.deflate(0.15));

         for (double f = 0.9; f > 0.1; f -= 0.2) {
            Vec3 p = near.lerp(to, f), in = b.clip(eye, eye.add(p.subtract(eye).scale(1.2))).orElse(null);
            if (in != null && in.distanceTo(eye) <= most && !Act.blockedLook(in)) {
               return f;
            }
         }

         return 0.0;
      }

      private boolean onEnemy() {
         if (!this.rotate.value) {
            return true;
         }

         this.track();
         // Steht er in mir drin, zählt jede Richtung
         return Act.distance(this.enemy) < 0.05 || Rot.angleTo(Act.closest(this.enemy.getBoundingBox())) < 12.0;
      }

      private BlockHitResult click;

      /** Dreht auf eine freie Stelle des Obsidians. Erst wahr, wenn das Fadenkreuz wirklich darauf liegt. */
      private boolean face(BlockPos p) {
         this.click = Act.face(p);
         if (this.click == null) {
            if (++this.waited > 10) {
               this.abort("Er steht im Weg");
            }

            return false;
         }

         Vec3 to = this.click.getLocation();
         if (this.rotate.value) {
            Rot.look(() -> to, this.turn(), 0.0, 26, 0.0);
         }

         BlockHitResult now = Act.under(p);
         if (now != null) {
            this.click = now;
         }

         if (!this.rotate.value || now != null) {
            return true;
         }

         return false;
      }

      private boolean aimed(Vec3 var1) {
         if (!this.rotate.value) {
            return true;
         }

         Rot.look(() -> var1, this.turn(), 0.0, 26, this.eta);
         return Rot.angleTo(var1) < 12.0;
      }

      private record Pick(BlockPos pos, BlockHitResult hit, float dmg, float score, boolean kills) {
      }
   }

   public static class AutoXp extends Module {
      private final Setting.Key macro;
      private final Setting.Num perTick;
      private final Setting.Num until;
      private final Setting.Num speed;
      private final Setting.Bool down;
      private int old = -1;

      public AutoXp() {
         super("Auto XP", Category.CRYSTAL, false, "Taste halten: wirft XP-Flaschen nach unten und repariert die Rüstung.");
         this.macro = this.bind("Makro-Taste", 88);
         this.perTick = this.num("Flaschen pro Tick", 1.0, 1.0, 5.0, 1.0, "").lv(1.0, 5.0);
         this.until = this.num("Reparieren bis", 100.0, 10.0, 100.0, 5.0, "%");
         this.down = this.bool("Nach unten schauen", true);
         this.speed = this.num("Dreh-Tempo", 500.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1000.0, 1800.0).when(() -> this.down.value);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public void onTick() {
         boolean var1 = false;

         for (EquipmentSlot var5 : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack var6 = mc.player.getItemBySlot(var5);
            var1 |= var6.isDamaged() && Inv.durability(var6) * 100.0 < this.until.get();
         }

         int var7 = this.macro.down() && var1 ? Inv.hotbar(Items.EXPERIENCE_BOTTLE) : -1;
         if (var7 < 0) {
            this.old = -1;
         } else {
            if (this.old < 0) {
               this.old = Inv.selected();
            }

            Inv.select(var7);
            if (this.down.value) {
               Rot.look(() -> mc.player.getEyePosition().add(0.0, -3.0, 0.0), this.speed.get(), 0.3, 30);
               if (mc.player.getXRot() < 70.0F) {
                  return;
               }
            }

            for (int var8 = 0; var8 < this.perTick.i(); var8++) {
               Act.useItem(InteractionHand.MAIN_HAND);
            }
         }
      }

      @Override
      public void onDisable() {
         this.old = -1;
      }
   }

   public static class CrystalAura extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Num targetRange;
      private final Setting.Num placeRange;
      private final Setting.Num breakRange;
      private final Setting.Num minDmg;
      private final Setting.Num maxSelf;
      private final Setting.Num placeDelay;
      private final Setting.Num breakDelay;
      private final Setting.Num speed;
      private final Setting.Num facePlace;
      private final Setting.Num minRatio;
      private final Setting.Bool place;
      private final Setting.Bool brk;
      private final Setting.Bool autoSwitch;
      private final Setting.Bool suicide;
      private final Setting.Bool rotate;
      private final Setting.Bool walls;
      private final Setting.Bool pauseEat;
      private final Setting.Bool draw;
      private final Setting.Bool showDmg;
      private final Setting.Bool onlySword;
      private final Setting.Bool support;
      private final Setting.Bool legitObs;
      private final Setting.Bool instant;
      private final Setting.Color color;
      private final Targets targets;
      private final When when = new When(this);
      private int pt;
      private int bt;
      private LivingEntity target;
      private BlockPos shown;
      private float shownDmg;
      private long shownAt;

      public CrystalAura() {
         super("Crystal Aura", Category.CRYSTAL, false, "Setzt und sprengt Crystals automatisch beim Gegner.");
         this.header("Ziel suchen");
         this.targetRange = this.num("Gegner-Reichweite", 10.0, 2.0, 16.0, 0.5, "Blöcke");
         this.header("Setzen");
         this.place = this.bool("Crystals setzen", true);
         this.placeRange = this.num("Setz-Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5).<Setting>lv(4.5, 6.0).when(() -> this.place.value);
         this.placeDelay = this.num("Setz-Pause", 3.0, 0.0, 20.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).when(() -> this.place.value);
         this.autoSwitch = this.bool("Automatisch zu Crystals wechseln", true).when(() -> this.place.value);
         this.support = this.bool("Obsidian setzen, wenn keins da ist", true)
            .<Setting>when(() -> this.place.value)
            .tip("Setzt Obsidian dorthin, wo der Crystal am meisten Schaden macht");
         this.legitObs = this.bool("Obsidian nur so setzen, wie man es normal könnte", true).when(() -> this.place.value && this.support.value);
         this.header("Sprengen");
         this.brk = this.bool("Crystals sprengen", true);
         this.breakRange = this.num("Spreng-Reichweite", 3.0, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(3.0).<Setting>lv(3.0, 6.0).when(() -> this.brk.value);
         this.breakDelay = this.num("Spreng-Pause", 3.0, 0.0, 20.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).when(() -> this.brk.value);
         this.instant = this.bool("Sofort sprengen, wenn ein Crystal erscheint", true)
            .<Setting>when(() -> this.brk.value)
            .tip("Wartet nicht bis zum nächsten Tick");
         this.walls = this.bool("Durch Wände", false).<Setting.Bool>van(0.0).lv(0.0, 1.0);
         this.header("Schaden");
         this.minDmg = this.num("Mindest-Schaden am Gegner", 6.0, 0.0, 36.0, 0.5, "");
         this.facePlace = this.num("Unter diesem Leben immer", 8.0, 0.0, 36.0, 0.5, "Leben").tip("Dann reicht auch wenig Schaden");
         this.maxSelf = this.num("Höchst-Schaden an mir", 8.0, 0.0, 36.0, 0.5, "");
         this.minRatio = this.num("Gegner- zu Eigenschaden", 1.0, 0.0, 5.0, 0.1, "x");
         this.suicide = this.bool("Nie mich selbst töten", true);
         this.header("Drehen");
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
         this.speed = this.num("Dreh-Tempo", 360.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(900.0, 1800.0).when(() -> this.rotate.value);
         this.header("Sonstiges");
         this.pauseEat = this.bool("Pause beim Essen", true);
         this.onlySword = this.bool("Nur mit Crystal/Waffe in der Hand", false);
         this.draw = this.bool("Stelle anzeigen", true);
         this.showDmg = this.bool("Schaden anzeigen", true).when(() -> this.draw.value);
         this.color = this.color("Farbe", -2512912).when(() -> this.draw.value);
         this.targets = new Targets(this, false);
      }

      @Override
      public String info() {
         return this.target == null ? "" : this.target.getName().getString();
      }

      @Override
      public void onDisable() {
         this.target = null;
      }

      private boolean good(float var1, float var2) {
         if ((!this.suicide.value || !(var2 >= Dmg.health(mc.player) - 0.5F) || Dmg.holdsTotem(mc.player)) && !(var2 > this.maxSelf.get())) {
            if (var1 >= Dmg.health(this.target)) {
               return true;
            }

            double var3 = Dmg.health(this.target) <= this.facePlace.get() ? Math.min(1.5, this.minDmg.get()) : this.minDmg.get();
            return var1 >= var3 && var1 >= var2 * this.minRatio.get();
         } else {
            return false;
         }
      }

      private boolean aimed(Vec3 var1) {
         if (!this.rotate.value) {
            return true;
         }

         Rot.look(() -> var1, this.speed.get(), 0.0, 15);
         return Rot.angleTo(var1) < 6.0;
      }

      @Override
      public void onTick() {
         if (this.pt > 0) {
            this.pt--;
         }

         if (this.bt > 0) {
            this.bt--;
         }

         this.target = null;
         if (mc.gui.screen() == null
            && (!this.pauseEat.value || !mc.player.isUsingItem())
            && (
               !this.onlySword.value
                  || Combat.weapon(mc.player.getMainHandItem())
                  || mc.player.getMainHandItem().is(Items.END_CRYSTAL)
                  || mc.player.getOffhandItem().is(Items.END_CRYSTAL)
            )) {
            double var1 = this.targetRange.get();

            for (Entity var4 : mc.level.entitiesForRendering()) {
               if (this.targets.ok(var4) && mc.player.distanceTo(var4) < var1) {
                  var1 = mc.player.distanceTo(var4);
                  this.target = (LivingEntity)var4;
               }
            }

            if (this.target != null && this.when.now(this.target) && (!this.brk.value || !this.tryBreak()) && this.place.value && this.pt == 0) {
               this.tryPlace();
            }
         }
      }

      private boolean tryBreak() {
         EndCrystal var1 = null;
         float var2 = 0.0F;

         for (Entity var4 : mc.level.entitiesForRendering()) {
            if (var4 instanceof EndCrystal var5
               && var5.isAlive()
               && !(Act.distance(var5) > this.breakRange.get())
               && (this.walls.value || mc.player.hasLineOfSight(var5))) {
               float var6 = Dmg.explosion(this.target, var5.position(), 6.0F);
               if (var6 > var2 && this.good(var6, Dmg.explosion(mc.player, var5.position(), 6.0F))) {
                  var2 = var6;
                  var1 = var5;
               }
            }
         }

         if (var1 == null) {
            return false;
         } else if (this.aimed(var1.getBoundingBox().getCenter()) && this.bt <= 0 && this.when.hurts(this.target) && this.gate.go(Human.reachSlack(var1, this.breakRange.get()))) {
            Act.attack(var1);
            this.bt = Human.pause(this.breakDelay.i());
            return false;
         } else {
            return true;
         }
      }

      private void tryPlace() {
         int var1 = Inv.hotbar(Items.END_CRYSTAL);
         boolean var2 = mc.player.getOffhandItem().is(Items.END_CRYSTAL);
         boolean var3 = mc.player.getMainHandItem().is(Items.END_CRYSTAL);
         if (var2 || var3 || this.autoSwitch.value && var1 >= 0) {
            int var4 = (int)Math.ceil(this.placeRange.get());
            BlockPos var5 = BlockPos.containing(mc.player.getEyePosition());
            BlockPos var6 = null;
            float var7 = 0.0F;

            for (BlockPos var9 : BlockPos.betweenClosed(var5.offset(-var4, -var4, -var4), var5.offset(var4, var4, var4))) {
               if (Act.crystalBase(var9) && !(var9.distToCenterSqr(this.target.position()) > 64.0)) {
                  Vec3 var10 = Vec3.atCenterOf(var9).add(0.0, 0.5, 0.0);
                  if (!(var10.distanceTo(mc.player.getEyePosition()) > this.placeRange.get())
                     && Act.canPlaceCrystal(var9)
                     && (this.walls.value || !Act.blocked(var10.add(0.0, 0.05, 0.0)))) {
                     float var11 = Dmg.explosion(this.target, var10, 6.0F);
                     if (var11 > var7 && this.good(var11, Dmg.explosion(mc.player, var10, 6.0F))) {
                        var7 = var11;
                        var6 = var9.immutable();
                     }
                  }
               }
            }

            if (var6 == null) {
               if (this.support.value) {
                  this.support();
               }
            } else {
               this.shown = var6;
               this.shownDmg = var7;
               this.shownAt = System.currentTimeMillis();
               if (this.aimed(Vec3.atCenterOf(var6).add(0.0, 0.5, 0.0))) {
                  InteractionHand var13 = var2 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                  if (!var2 && !var3) {
                     Inv.select(var1);
                  }

                  Act.use(Act.top(var6), var13);
                  this.pt = Human.pause(this.placeDelay.i());
               }
            }
         }
      }

      private void support() {
         int var1 = Inv.hotbar(Items.OBSIDIAN);
         if (var1 >= 0) {
            BlockPos var2 = this.target.blockPosition();
            ArrayList<Crystal.CrystalAura.Spot> var3 = new ArrayList<>();

            for (int var4 = -1; var4 <= 0; var4++) {
               for (int var5 = -2; var5 <= 2; var5++) {
                  for (int var6 = -2; var6 <= 2; var6++) {
                     if (var5 != 0 || var6 != 0) {
                        BlockPos var7 = var2.offset(var5, var4, var6);
                        if (Act.state(var7).canBeReplaced() && Act.state(var7.above()).isAir() && Act.free(var7) && !Spots.coming(var7) && Act.free(var7.above())) {
                           Vec3 var8 = Vec3.atCenterOf(var7).add(0.0, 0.5, 0.0);
                           if (!(var8.distanceTo(mc.player.getEyePosition()) > this.placeRange.get())) {
                              float var9 = Dmg.explosion(this.target, var8, 6.0F);
                              if (this.good(var9, Dmg.explosion(mc.player, var8, 6.0F))) {
                                 var3.add(new Crystal.CrystalAura.Spot(var7.immutable(), var9));
                              }
                           }
                        }
                     }
                  }
               }
            }

            var3.sort((var0, var1x) -> Float.compare(var1x.d(), var0.d()));

            for (Crystal.CrystalAura.Spot var12 : var3) {
               Builder.Result var13 = Builder.place(var12.p(), var1, this.rotate.value, this.speed.get(), this.placeRange.get(), this.legitObs.value);
               if (var13 != Builder.Result.NO) {
                  if (var13 != Builder.Result.WAIT) {
                     this.shown = var12.p();
                     this.shownDmg = var12.d();
                     this.shownAt = System.currentTimeMillis();
                     this.pt = Human.pause(Math.max(1, this.placeDelay.i()));
                  }
                  break;
               }
            }

         }
      }

      public void spawned(Entity var1) {
         if (this.active()
            && this.brk.value
            && this.instant.value
            && this.target != null
            && this.bt <= 0
            && var1 instanceof EndCrystal var2
            && mc.player != null
            && !(Act.distance(var2) > this.breakRange.get())
            && (this.walls.value || mc.player.hasLineOfSight(var2))
            && this.when.hurts(this.target)
            && this.good(Dmg.explosion(this.target, var2.position(), 6.0F), Dmg.explosion(mc.player, var2.position(), 6.0F))
            && (!this.rotate.value || !(Rot.angleTo(var2.getBoundingBox().getCenter()) > 10.0))
            && Human.extra(Human.FREE) == 0) {
            Act.attack(var2);
            this.bt = Human.pause(this.breakDelay.i());
         }
      }

      @Override
      public void onWorldDraw(Draw var1) {
         float var2 = 1.0F - (float)(System.currentTimeMillis() - this.shownAt) / 600.0F;
         if (this.draw.value && this.shown != null && !(var2 <= 0.0F)) {
            int var3 = Draw.fade(this.color.get(), var2);
            var1.box3d(new AABB(this.shown), 1.4F, var3, Draw.fade(var3, 0.25F));
            float[] var4 = this.showDmg.value ? var1.project(Vec3.atCenterOf(this.shown)) : null;
            if (var4 != null) {
               var1.shadow(Lang.num(this.shownDmg, 1), var4[0], var4[1], Draw.Font.BOLD, Draw.fade(-1, var2), 0.5F);
            }
         }
      }

      private record Spot(BlockPos p, float d) {
      }
   }

   public static class CrystalMacro extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Key macro;
      private final Setting.Num placeDelay;
      private final Setting.Num breakDelay;
      private final Setting.Bool obsidian;
      private final Setting.Bool breakIt;
      private int pt;
      private int bt;
      private int old = -1;

      public CrystalMacro() {
         super("Crystal Makro", Category.CRYSTAL, false, "Taste halten: setzt und sprengt Crystals auf dem Block im Fadenkreuz.");
         this.macro = this.bind("Makro-Taste", -103);
         this.placeDelay = this.num("Setz-Pause", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.breakDelay = this.num("Spreng-Pause", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.breakIt = this.bool("Crystals sprengen", true);
         this.obsidian = this.bool("Obsidian selbst setzen", true);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public void onTick() {
         if (this.pt > 0) {
            this.pt--;
         }

         if (this.bt > 0) {
            this.bt--;
         }

         if (this.macro.down() && Pvp.busy <= 0) {
            if (this.old < 0) {
               this.old = Inv.selected();
            }

            HitResult var1 = mc.hitResult;
            if (var1 instanceof EntityHitResult var2 && var2.getEntity() instanceof EndCrystal) {
               if (this.breakIt.value && this.bt == 0 && this.gate.go(Human.aimSlack(var2.getEntity(), mc.player.entityInteractionRange()))) {
                  Act.attack(var2.getEntity());
                  this.bt = Human.pause(this.breakDelay.i());
               }
            } else if (var1 instanceof BlockHitResult var3 && var3.getType() == Type.BLOCK && this.pt == 0) {
               if (Act.crystalBase(var3.getBlockPos())) {
                  InteractionHand var4 = Crystal.hold(Items.END_CRYSTAL);
                  if (var4 != null && Act.use(var3, var4)) {
                     this.pt = Human.pause(this.placeDelay.i());
                  }
               } else if (this.obsidian.value) {
                  InteractionHand var5 = Crystal.hold(Items.OBSIDIAN);
                  if (var5 != null && Act.use(var3, var5)) {
                     this.pt = Human.pause(Math.max(1, this.placeDelay.i()));
                  }
               }
            }
         } else {
            this.old = -1;
         }
      }

      @Override
      public void onDisable() {
         this.old = -1;
      }
   }

   /** Sprengt Crystals, die schon liegen, zum Beispiel wenn der Gegner mitten in der Kombo wieder am Boden steht. */
   public static class CrystalBreaker extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Bool harmless;
      private final Setting.Bool trade;
      private final Setting.Num least;
      private final Setting.Num wait;
      private final Setting.Num speed;
      private int id = -1;
      private int hit = -1;
      private int age;
      private int pause;

      public CrystalBreaker() {
         super("Crystal Breaker", Category.CRYSTAL, false, "Sprengt liegengebliebene Crystals neben Gegnern, auch wenn sie am Boden stehen. Nie, wenn du dabei stirbst.");
         this.words = "Rest sprengen explodieren liegen Boden";
         this.harmless = this.bool("Sprengen, wenn er mich nicht poppt", true);
         this.trade = this.bool("Auch wenn er mich poppt, aber den Gegner auch", true)
            .tip("Poppt oder tötet er den Gegner, darf er dich höchstens ein Totem kosten. Ohne Totem in der Hand wird dann nicht gesprengt");
         this.least = this.num("Schaden am Gegner mindestens", 2.0, 0.5, 20.0, 0.5, "");
         this.wait = this.num("Liegt mindestens", 2.0, 0.0, 20.0, 1.0, "Ticks").tip("So lange haben andere Module und du selbst Vorrang");
         this.speed = this.num("Dreh-Tempo", 900.0, 60.0, 1800.0, 10.0, "°/s");
      }

      @Override
      public void onDisable() {
         this.id = -1;
      }

      /** Darf dieser Crystal hoch? 0: nein, sonst der Schaden am Gegner. */
      public float worth(Vec3 at) {
         float self = Dmg.explosion(mc.player, at, 6.0F);
         boolean pops = self >= Dmg.health(mc.player) - 0.5F;
         if (pops && !Dmg.holdsTotem(mc.player)) {
            return 0.0F;
         }

         float best = 0.0F;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && l != mc.player && l.isAlive() && l.distanceToSqr(at) < 144.0 && Targets.enemy(l)) {
               float d = Dmg.explosion(l, at, 6.0F);
               boolean breaks = d >= Dmg.health(l) + 0.05F;
               if (d >= this.least.get() && (pops ? this.trade.value && breaks : this.harmless.value || this.trade.value && breaks)) {
                  best = Math.max(best, d);
               }
            }
         }

         return best;
      }

      @Override
      public void onTick() {
         if (this.pause > 0) {
            this.pause--;
         }

         // Läuft gerade eine Kombo, bestimmt die über ihre Crystals
         if (Pvp.busy > 0 || Modules.get(Crystal.AutoTTap.class).running() || mc.gui.screen() != null || mc.player.isUsingItem() || this.pause > 0) {
            this.age = 0;
            return;
         }

         EndCrystal pick = null;
         float best = 0.0F;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EndCrystal c && c.isAlive() && c.getId() != this.hit && Act.distance(c) <= mc.player.entityInteractionRange() - 0.05 && mc.player.hasLineOfSight(c)) {
               float w = this.worth(c.position());
               if (w > best) {
                  best = w;
                  pick = c;
               }
            }
         }

         if (pick == null) {
            this.id = -1;
            this.age = 0;
            return;
         }

         if (pick.getId() != this.id) {
            this.id = pick.getId();
            this.age = 0;
         }

         if (++this.age > this.wait.i()) {
            EndCrystal c = pick;
            if (!Act.looksAt(c)) {
               Rot.look(() -> Act.point(c), this.speed.get(), 0.2, 20);
            } else if (this.gate.go(Human.aimSlack(c, mc.player.entityInteractionRange()))) {
               Act.attack(c);
               this.hit = c.getId();
               this.pause = 3 + Spots.lag();
            }
         }
      }
   }

   public static class CrystalOptimizer extends Module {
      public CrystalOptimizer() {
         super("Crystal Optimizer", Category.CRYSTAL, false, "Geschlagene Crystals verschwinden sofort, ohne auf den Server zu warten.");
      }

      @Override
      public void afterAttack(Entity var1) {
         if (var1 instanceof EndCrystal && (!mc.hasSingleplayerServer() || !mc.player.isCreative())) {
            MobEffectInstance var2 = mc.player.getEffect(MobEffects.WEAKNESS);
            if (var2 == null || !(Inv.attribute(mc.player.getMainHandItem(), EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE) <= 4.0)) {
               mc.level.removeEntity(var1.getId(), RemovalReason.KILLED);
            }
         }
      }
   }

   public static class HoleEsp extends Module {
      final Setting.Listing blocks;
      private final Setting.Num radius;
      private final Setting.Num depth;
      private final Setting.Num height;
      private final Setting.Num width;
      private final Setting.Num fill;
      private final Setting.Color bedrock;
      private final Setting.Color obsidian;
      private final Setting.Color two;
      private final Setting.Bool self;
      private final Setting.Bool doubles;
      private final Setting.Bool grid;
      private final List<Crystal.HoleEsp.Hole> holes = new ArrayList<>();
      private int timer;

      public HoleEsp() {
         super("Hole ESP", Category.CRYSTAL, false, "Zeigt sichere Löcher aus Bedrock und Obsidian.");
         this.blocks = this.list(
            "Welche Blöcke zählen als sicher",
            Setting.Kind.BLOCK,
            "minecraft:bedrock",
            "minecraft:obsidian",
            "minecraft:crying_obsidian",
            "minecraft:ender_chest",
            "minecraft:netherite_block",
            "minecraft:respawn_anchor"
         );
         this.radius = this.num("Umkreis", 10.0, 3.0, 32.0, 1.0, "Blöcke");
         this.depth = this.num("Höhe absuchen", 6.0, 1.0, 16.0, 1.0, "Blöcke");
         this.doubles = this.bool("Auch doppelte Löcher", true);
         this.self = this.bool("Eigenes Loch ausblenden", true);
         this.header("Farben");
         this.bedrock = this.color("Bedrock-Loch", -6501489);
         this.obsidian = this.color("Obsidian-Loch", -1458590);
         this.two = this.color("Doppeltes Loch", -10499656).when(() -> this.doubles.value);
         this.header("Aussehen");
         this.height = this.num("Höhe der Anzeige", 0.2, 0.05, 2.0, 0.05, "Blöcke");
         this.width = this.num("Linienbreite", 1.2, 0.5, 4.0, 0.1, "");
         this.fill = this.num("Füllung", 20.0, 0.0, 100.0, 1.0, "%");
         this.grid = this.bool("Kreuz auf dem Boden", false);
      }

      private boolean safe(BlockPos var1) {
         return Act.state(var1).is(Blocks.BEDROCK) || this.blocks.has(Act.state(var1).getBlock());
      }

      private boolean open(BlockPos var1) {
         return Act.state(var1).isAir() && Act.state(var1.above()).isAir() && Act.state(var1.above(2)).isAir() && this.safe(var1.below());
      }

      private boolean pair(BlockPos var1, Direction var2) {
         BlockPos var3 = var1.relative(var2);
         if (this.open(var1) && this.open(var3)) {
            for (Direction var5 : Plane.HORIZONTAL) {
               if (var5 != var2 && !this.safe(var1.relative(var5))) {
                  return false;
               }

               if (var5 != var2.getOpposite() && !this.safe(var3.relative(var5))) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      }

      @Override
      public String info() {
         return String.valueOf(this.holes.size());
      }

      @Override
      public void onDisable() {
         this.holes.clear();
      }

      @Override
      public void onTick() {
         if (this.timer-- <= 0) {
            this.timer = 8;
            this.holes.clear();
            int var1 = this.radius.i();
            int var2 = this.depth.i();
            BlockPos var3 = mc.player.blockPosition();

            for (BlockPos var5 : BlockPos.betweenClosed(var3.offset(-var1, -var2, -var1), var3.offset(var1, var2, var1))) {
               int var6 = Crystal.hole(var5);
               if (var6 > 0) {
                  this.holes
                     .add(new Crystal.HoleEsp.Hole(new AABB(var5.getX(), var5.getY(), var5.getZ(), var5.getX() + 1, var5.getY() + 1, var5.getZ() + 1), var6));
               } else if (this.doubles.value) {
                  for (Direction var10 : new Direction[]{Direction.EAST, Direction.SOUTH}) {
                     if (this.pair(var5, var10)) {
                        this.holes
                           .add(
                              new Crystal.HoleEsp.Hole(
                                 new AABB(
                                    var5.getX(),
                                    var5.getY(),
                                    var5.getZ(),
                                    var5.getX() + 1 + var10.getStepX(),
                                    var5.getY() + 1,
                                    var5.getZ() + 1 + var10.getStepZ()
                                 ),
                                 3
                              )
                           );
                     }
                  }
               }
            }
         }
      }

      @Override
      public void onWorldDraw(Draw var1) {
         for (Crystal.HoleEsp.Hole var3 : this.holes) {
            if (!this.self.value || !var3.box.contains(mc.player.getX(), mc.player.getY() + 0.1, mc.player.getZ())) {
               int var4 = var3.kind == 2 ? this.bedrock.get() : (var3.kind == 1 ? this.obsidian.get() : this.two.get());
               AABB var5 = new AABB(var3.box.minX, var3.box.minY, var3.box.minZ, var3.box.maxX, var3.box.minY + this.height.get(), var3.box.maxZ);
               var1.box3d(var5, this.width.f(), var4, Draw.fade(var4, this.fill.f() / 100.0F));
               if (this.grid.value) {
                  var1.line3d(var5.minX, var5.minY + 0.02, var5.minZ, var5.maxX, var5.minY + 0.02, var5.maxZ, this.width.f(), var4);
                  var1.line3d(var5.maxX, var5.minY + 0.02, var5.minZ, var5.minX, var5.minY + 0.02, var5.maxZ, this.width.f(), var4);
               }
            }
         }
      }

      private record Hole(AABB box, int kind) {
      }
   }
}
