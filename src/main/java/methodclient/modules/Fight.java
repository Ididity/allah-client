package methodclient.modules;

import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Notify;
import methodclient.core.Setting;
import methodclient.mixin.MinecraftClientAccessor;
import methodclient.util.Press;
import methodclient.util.Human;
import methodclient.util.Act;
import methodclient.util.Ballistics;
import methodclient.util.Builder;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Rot;
import methodclient.util.Seq;
import methodclient.util.Planner;
import methodclient.util.Spots;
import methodclient.util.Targets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Fight {
   private static final String[] OBSIDIAN = new String[]{
      "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:ender_chest", "minecraft:netherite_block"
   };

   private Fight() {
   }

   private static int block(Setting.Listing var0) {
      return Inv.hotbar(var1 -> var1.getItem() instanceof BlockItem var2 && var0.has(var2.getBlock()));
   }

   public static class ArrowDodge extends Module {
      private final Setting.Num look = this.num("Vorausschauen", 20.0, 4.0, 60.0, 2.0, "Ticks");
      private final Setting.Num strength;
      private final Setting.Num space = this.num("Sicherheits-Abstand", 0.5, 0.0, 2.0, 0.1, "Blöcke");

      public ArrowDodge() {
         super("Pfeilen ausweichen", Category.COMBAT, false, "Geht einen Schritt zur Seite, wenn dich ein Pfeil treffen würde.");
         this.strength = this.num("Schritt-Tempo", 5.0, 2.0, 12.0, 0.5, "Blöcke/s");
      }

      @Override
      public void onTick() {
         Vec3 var1 = mc.player.getBoundingBox().getCenter();

         for (Entity var3 : mc.level.entitiesForRendering()) {
            if (var3 instanceof AbstractArrow var4 && var4.getOwner() != mc.player && !(var4.getDeltaMovement().lengthSqr() < 0.05)) {
               Vec3 var5 = var4.position();
               Vec3 var6 = var4.getDeltaMovement();

               for (int var7 = 0; var7 < this.look.i(); var7++) {
                  Vec3 var8 = var5.add(var6);
                  Vec3 var9 = var1.subtract(var5);
                  double var10 = Math.max(0.0, Math.min(1.0, var9.dot(var6) / var6.lengthSqr()));
                  Vec3 var12 = var5.add(var6.scale(var10)).subtract(var1);
                  if (Math.hypot(var12.x, var12.z) < 0.4 + this.space.get() && Math.abs(var12.y) < 1.1) {
                     Vec3 var13 = new Vec3(-var6.z, 0.0, var6.x).normalize();
                     if (var13.dot(var12) > 0.0) {
                        var13 = var13.reverse();
                     }

                     if (mc.player.onGround()) {
                        mc.player.setDeltaMovement(var13.x * this.strength.get() / 20.0, mc.player.getDeltaMovement().y, var13.z * this.strength.get() / 20.0);
                     }

                     return;
                  }

                  var5 = var8;
                  var6 = var6.scale(0.99).add(0.0, -0.05, 0.0);
               }
            }
         }
      }
   }

   public static class AutoCrossbow extends Module {
      private final Setting.Bool load = this.bool("Automatisch laden", true);
      private final Setting.Bool next = this.bool("Nach dem Schuss zur nächsten geladenen", true);
      private final Setting.Bool shoot = this.bool("Von selbst schießen, wenn ein Gegner im Fadenkreuz ist", false);
      private final Setting.Num pause = this.num("Pause", 2.0, 0.0, 20.0, 1.0, "Ticks");
      private boolean loading;
      private int wait;

      public AutoCrossbow() {
         super("Auto Crossbow", Category.COMBAT, false, "Lädt Armbrüste von alleine nach und wechselt zur nächsten geladenen.");
      }

      @Override
      public void onDisable() {
         this.stop();
      }

      private void stop() {
         if (this.loading) {
            Press.hold(mc.options.keyUse, false);
         }

         this.loading = false;
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         } else {
            ItemStack var1 = mc.player.getMainHandItem();
            if (!(var1.getItem() instanceof CrossbowItem) || mc.gui.screen() != null) {
               this.stop();
            } else if (CrossbowItem.isCharged(var1)) {
               if (this.loading) {
                  this.stop();
                  this.wait = Human.around(this.pause.i() + 2);
               } else if (this.shoot.value && mc.hitResult instanceof EntityHitResult var2 && Targets.foe(var2.getEntity())) {
                  Act.useItem(InteractionHand.MAIN_HAND);
                  this.wait = Human.around(this.pause.i());
               }
            } else {
               if (this.next.value && !this.loading) {
                  int var4 = Inv.hotbar(var0 -> var0.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(var0));
                  if (var4 >= 0) {
                     Inv.select(var4);
                     this.wait = Human.around(this.pause.i());
                     return;
                  }
               }

               if (this.load.value
                  && (Inv.anywhere(var0 -> var0.is(ItemTags.ARROWS) || var0.is(Items.FIREWORK_ROCKET)) >= 0 || !mc.player.getOffhandItem().isEmpty())) {
                  if (this.loading && mc.player.isUsingItem() && mc.player.getTicksUsingItem() >= CrossbowItem.getChargeDuration(var1, mc.player) + 1) {
                     mc.gameMode.releaseUsingItem(mc.player);
                     Press.hold(mc.options.keyUse, false);
                     this.loading = false;
                     this.wait = 3;
                  } else {
                     this.loading = true;
                     Press.hold(mc.options.keyUse, true);
                  }
               }
            }
         }
      }
   }

   public static class AutoWeb extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
      private final Setting.Num delay = this.num("Pause", 10.0, 0.0, 100.0, 1.0, "Ticks").lv(5.0, 1.0);
      private final Setting.Num speed;
      private final Setting.Num predict = this.num("Bewegung vorausahnen", 2.0, 0.0, 10.0, 1.0, "Ticks");
      private final Setting.Bool head = this.bool("Auch auf Kopfhöhe", false);
      private final Setting.Bool ground = this.bool("Nur wenn er am Boden ist", true);
      private final Setting.Bool rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
      private final Targets targets;
      private int timer;

      public AutoWeb() {
         super("Auto Web", Category.COMBAT, false, "Setzt Gegnern dauernd ein Spinnennetz an die Füße.");
         this.speed = this.num("Dreh-Tempo", 600.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1200.0, 1800.0).when(() -> this.rotate.value);
         this.targets = new Targets(this, false);
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else {
            int var1 = Inv.hotbar(Items.COBWEB);
            if (var1 >= 0 && mc.gui.screen() == null && Pvp.busy <= 0) {
               for (Entity var3 : mc.level.entitiesForRendering()) {
                  if (this.targets.ok(var3) && !(Act.distance(var3) > this.range.get()) && (!this.ground.value || var3.onGround())) {
                     Vec3 var4 = var3.position().subtract(var3.xo, var3.yo, var3.zo).scale(this.predict.get());
                     BlockPos var5 = BlockPos.containing(var3.getX() + var4.x, var3.getY() + 0.2, var3.getZ() + var4.z);

                     for (BlockPos var9 : this.head.value ? new BlockPos[]{var5, var5.above()} : new BlockPos[]{var5}) {
                        if (Act.state(var9).isAir()) {
                           BlockHitResult var10 = Act.spot(var9);
                           if (var10 != null) {
                              if (this.rotate.value) {
                                 Vec3 var11 = var10.getLocation();
                                 Rot.look(() -> var11, this.speed.get(), 0.0, 18);
                                 if (Rot.angleTo(var11) > 8.0) {
                                    return;
                                 }
                              }

                              Inv.select(var1);
                              if (Act.use(var10, InteractionHand.MAIN_HAND)) {
                                 this.timer = Human.around(this.delay.i());
                              }

                              return;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static class BowAim extends Module {
      private final Setting.Num range = this.num("Reichweite", 50.0, 5.0, 120.0, 5.0, "Blöcke");
      private final Setting.Num fov = this.num("Sichtfeld", 40.0, 5.0, 360.0, 5.0, "°").lv(120.0, 360.0);
      private final Setting.Num speed = this.num("Dreh-Tempo", 240.0, 30.0, 1800.0, 10.0, "°/s").lv(700.0, 1800.0);
      private final Setting.Num smooth = this.num("Weichheit", 0.6, 0.0, 1.0, 0.05, "").lv(0.3, 0.0);
      private final Setting.Bool lead = this.bool("Bewegung vorausrechnen", true);
      private final Setting.Bool bow;
      private final Setting.Bool cross;
      private final Setting.Bool trident;
      private final Setting.Bool throwables;
      private final Setting.Mode point = this.mode("Zielpunkt", 1, "Kopf", "Brust", "Füße");
      private final Targets targets;

      public BowAim() {
         super("Bogen-Zielhilfe", Category.COMBAT, false, "Zielt mit Bogen, Armbrust und Dreizack und rechnet Fall und Bewegung mit ein.");
         this.bow = this.bool("Bogen", true);
         this.cross = this.bool("Armbrust", true);
         this.trident = this.bool("Dreizack", true);
         this.throwables = this.bool("Schneebälle, Eier, Tränke", false);
         this.targets = new Targets(this, false);
      }

      @Override
      public void onTick() {
         ItemStack var1 = mc.player.getMainHandItem();
         Item var2 = var1.getItem();
         boolean var3 = mc.player.isUsingItem();
         if (mc.gui.screen() == null
            && (
               var2 instanceof BowItem && this.bow.value && var3
                  || var2 instanceof CrossbowItem && this.cross.value && CrossbowItem.isCharged(var1)
                  || var1.is(Items.TRIDENT) && this.trident.value && var3
                  || this.throwables.value && mc.options.keyUse.isDown()
            )) {
            Ballistics.Shot var4 = Ballistics.shot(var1, true);
            if (var4 != null) {
               Entity var5 = null;
               double var6 = this.fov.get() / 2.0;

               for (Entity var9 : mc.level.entitiesForRendering()) {
                  if (this.targets.ok(var9) && var9.distanceTo(mc.player) <= this.range.get() && mc.player.hasLineOfSight(var9)) {
                     double var10 = Rot.angleTo(var9.getBoundingBox().getCenter());
                     if (var10 < var6) {
                        var6 = var10;
                        var5 = var9;
                     }
                  }
               }

               if (var5 != null) {
                  Vec3 var15 = mc.player.getEyePosition();
                  Vec3 var16 = var5.position().subtract(var5.xo, var5.yo, var5.zo);
                  Vec3 var17 = var5.position().add(0.0, var5.getBbHeight() * (this.point.is(0) ? 0.9 : (this.point.is(1) ? 0.6 : 0.15)), 0.0);
                  double var11 = var17.distanceTo(var15) / var4.speed();
                  if (this.lead.value) {
                     var17 = var17.add(var16.x * var11, var5.onGround() ? 0.0 : var16.y * Math.min(var11, 5.0), var16.z * var11);
                  }

                  float var13 = Ballistics.pitchFor(var15, var17, var4.speed(), var4.gravity(), var4.thrown());
                  if (!Float.isNaN(var13)) {
                     float var14 = Rot.angles(var17)[0];
                     Rot.look(() -> Rot.far(var14, var13 - var4.up()), this.speed.get(), this.smooth.get(), 9);
                  }
               }
            }
         }
      }
   }

   public static class Extinguish extends Module {
      private final Setting.Num speed;
      private final Setting.Num health;
      private final Setting.Bool pick;
      private final Setting.Bool lava;
      private final Seq seq = new Seq();
      private int old;
      private int wait;
      private float yaw;
      private float pitch;

      public Extinguish() {
         super("Auto Löschen", Category.COMBAT, false, "Löscht dich mit einem Wassereimer, wenn du brennst.");
         this.health = this.num("Erst unter", 0.0, 0.0, 20.0, 0.5, "Leben").zero("Immer");
         this.lava = this.bool("Auch in Lava", false);
         this.pick = this.bool("Wasser wieder aufheben", true);
         this.speed = this.num("Dreh-Tempo", 800.0, 60.0, 1800.0, 10.0, "°/s").lv(1400.0, 1800.0);
      }

      @Override
      public void onDisable() {
         this.seq.cancel();
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         }

         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            this.seq.tick();
         } else if (mc.player.isOnFire()
            && this.wait <= 0
            && mc.gui.screen() == null
            && (this.lava.value || !mc.player.isInLava())
            && !mc.player.hasEffect(MobEffects.FIRE_RESISTANCE)
            && (this.health.off() || !(Dmg.health(mc.player) >= this.health.get()))
            && mc.level.dimension() != Level.NETHER
            && Pvp.busy <= 0) {
            int var1 = Inv.hotbar(Items.WATER_BUCKET);
            if (var1 >= 0) {
               this.old = Inv.selected();
               this.yaw = mc.player.getYRot();
               this.pitch = mc.player.getXRot();
               BlockPos var2 = mc.player.blockPosition();
               this.seq.start(40, () -> {
                  this.wait = 20;
               }).then(0, () -> {
                  Rot.look(() -> Rot.far(this.yaw, 90.0F), this.speed.get(), 0.0, 45);
                  return mc.player.getXRot() > 80.0F;
               }).run(0, () -> {
                  Inv.select(var1);
                  Act.useItem(InteractionHand.MAIN_HAND);
               });
               if (this.pick.value) {
                  this.seq.then(4, () -> {
                     Rot.look(() -> Rot.far(this.yaw, 90.0F), this.speed.get(), 0.0, 45);
                     if (mc.player.getXRot() < 80.0F) {
                        return false;
                     }

                     if (Act.state(var2).getFluidState().is(FluidTags.WATER)) {
                        Act.useItem(InteractionHand.MAIN_HAND);
                     }

                     return true;
                  });
               }

               this.seq.then(1, () -> {
                  Rot.look(() -> Rot.far(this.yaw, this.pitch), this.speed.get(), 0.0, 45);
                  return Math.abs(mc.player.getXRot() - this.pitch) < 3.0F;
               });
            }
         }
      }
   }

   public static class FastBow extends Module {
      private final Setting.Num ticks = this.num("Spannen", 4.0, 3.0, 20.0, 1.0, "Ticks")
         .<Setting>lv(3.0, 3.0)
         .tip("Unter 3 fliegt kein Pfeil, 20 = volle Kraft");
      private final Setting.Num range;
      private final Setting.Bool harm = this.bool("Pfeile des Schadens zuerst nehmen", true).tip("Legt sie in die Nebenhand, sobald dein Inventar frei ist");
      private final Setting.Bool hold;
      private final Setting.Bool auto;
      private final Setting.Bool only = this.bool("Nur mit Pfeilen des Schadens so schnell", false);
      private int cool;

      public FastBow() {
         super(
            "Schnellbogen",
            Category.COMBAT,
            false,
            "Schießt so schnell wie möglich. Am stärksten mit Pfeilen des Schadens, denn deren Wirkung hängt nicht von der Spannung ab."
         );
         this.hold = this.bool("Nur solange Rechtsklick gedrückt", true);
         this.auto = this.bool("Von selbst auf Gegner im Fadenkreuz", false);
         this.range = this.num("Bis Abstand", 20.0, 3.0, 60.0, 1.0, "Blöcke").when(() -> this.auto.value);
      }

      private static boolean harming(ItemStack var0) {
         if (!var0.is(Items.TIPPED_ARROW)) {
            return false;
         }

         PotionContents var1 = var0.get(DataComponents.POTION_CONTENTS);
         if (var1 != null) {
            for (MobEffectInstance var3 : var1.getAllEffects()) {
               if (var3.getEffect().equals(MobEffects.INSTANT_DAMAGE)) {
                  return true;
               }
            }
         }

         return false;
      }

      @Override
      public void onDisable() {
         if (this.auto.value) {
            Press.hold(mc.options.keyUse, false);
         }
      }

      @Override
      public void onTick() {
         if (this.cool > 0) {
            this.cool--;
         }

         if (mc.player.getMainHandItem().getItem() instanceof BowItem && mc.gui.screen() == null) {
            if (this.harm.value && this.cool == 0 && !harming(mc.player.getOffhandItem()) && !mc.player.isUsingItem() && Inv.ownInventory()) {
               int var1 = Inv.anywhere(Fight.FastBow::harming);
               if (var1 >= 0) {
                  Inv.toOffhand(var1);
                  this.cool = 10;
                  return;
               }
            }

            if (!this.only.value || harming(mc.player.getOffhandItem())) {
               if (this.auto.value) {
                  boolean var4 = false;

                  for (Entity var3 : mc.level.entitiesForRendering()) {
                     if (Targets.foe(var3)
                        && var3.distanceTo(mc.player) <= this.range.get()
                        && Rot.angleTo(var3.getBoundingBox().getCenter()) < 6.0
                        && mc.player.hasLineOfSight(var3)) {
                        var4 = true;
                     }
                  }

                  Press.hold(mc.options.keyUse, var4);
               }

               if ((!this.hold.value || mc.options.keyUse.isDown()) && mc.player.isUsingItem() && mc.player.getTicksUsingItem() >= this.ticks.i()) {
                  mc.gameMode.releaseUsingItem(mc.player);
                  ((MinecraftClientAccessor)mc).method$setUseCooldown(0);
               }
            }
         }
      }
   }

   public static class FullBox extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5).lv(4.5, 6.0);
      private final Setting.Num perTick;
      private final Setting.Num delay;
      private final Setting.Num speed;
      private final Setting.Bool floor;
      private final Setting.Bool head;
      private final Setting.Bool web;
      private final Setting.Bool rotate;
      private final Setting.Bool off;
      private final Setting.Bool self;
      private final Setting.Bool legit;
      private final Setting.Bool hop;
      private final Setting.Bool step;
      private int hops;
      /** So lange warte ich schon, bis der letzte Platz frei wird. */
      private int hold;
      private double ground;
      private int lastId = -1;
      private Vec3 lastPos = Vec3.ZERO;
      private int stuck;
      private int webs;
      private int closed;
      private boolean told;
      private boolean hidden;
      private final Setting.Listing blocks = this.list("Welche Blöcke benutzen", Setting.Kind.BLOCK, Fight.OBSIDIAN);
      private final Setting.Mode size;
      private final Targets targets;
      private int timer;
      private int home = -1;
      private LivingEntity target;
      /** Gesetzte Blöcke und wann. Sind sie später wieder weg, hat der Server sie nicht angenommen. */
      private final HashMap<BlockPos, Long> laid = new HashMap<>();
      /** Hier habe ich geklickt, obwohl er in meinem Bild noch im Weg stand: der Block kommt erst mit der Antwort vom Server. */
      private final HashMap<BlockPos, Long> asked = new HashMap<>();
      private int careful;
      /** Wie oft der Server denselben Block schon zurückgenommen hat, und ab wann er wieder dran ist. */
      private final HashMap<BlockPos, Integer> denied = new HashMap<>();
      private final HashMap<BlockPos, Long> pause = new HashMap<>();
      /** Wann er sich zuletzt bewegt hat. Danach kann ein Block auch nur deshalb wegkommen, weil er selbst im Weg war. */
      private long stirred = -99L;
      private boolean said;
      /** An verdeckten Seiten gesetzt. Nimmt der Server so einen Block zurück, versucht es der Client auf diesem Server nicht noch einmal. */
      private final HashSet<BlockPos> veiled = new HashSet<>();
      private int strict;
      /** Von wo aus ich ein Feld anklicken könnte, sobald sein Stützblock steht: Augen, Fläche, Stützblock. */
      private final HashMap<BlockPos, List<Ray>> views = new HashMap<>();
      /** Wohin ich gerade gehe, um einen Block zu sehen, den ich von hier nicht sehe, und welche Stelle als Nächstes geprüft wird. */
      private Vec3 goal;
      private int look;
      private int going;

      private record Ray(Vec3 eye, Vec3 to, BlockPos on) {
      }

      public FullBox() {
         super("Auto Fullbox", Category.COMBAT, false, "Baut den Gegner komplett in Obsidian ein, immer mit Decke.");
         this.header("Form");
         this.size = this.mode("Größe", 0, "Automatisch", "Immer 1x1", "Immer 2x2")
            .<Setting>main()
            .tip("Automatisch: Steht der Gegner auf einer Kante, wird alles eingebaut, worauf er steht");
         this.floor = this.bool("Boden", true);
         this.head = this.bool("Zweite Reihe auf Kopfhöhe", true);
         this.web = this.bool("Spinnennetz hinein", false);
         this.header("Ablauf");
         this.perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 8.0, 1.0, "").lv(2.0, 8.0);
         this.delay = this.num("Pause nach jedem Block", 0.0, 0.0, 10.0, 1.0, "Ticks").<Setting.Num>lv(0.0, 0.0)
            .tip("Ab und zu kommt von selbst ein Tick dazu. Nimmt der Server Blöcke wieder weg, wird kurz langsamer gebaut");
         this.legit = this.bool("Nur Blöcke, die man auch normal setzen könnte", true).<Setting.Bool>van(1.0)
            .<Setting>main()
            .<Setting>lv(1.0, 0.0)
            .tip(
               "Kein Airplace: normale Reichweite, die angeklickte Seite zeigt zu dir und nichts ist im Weg. Blöcke hinter dem Gegner kommen zuerst. Nur wenn einer anders gar nicht geht, kommt er an eine verdeckte Seite, und auch das nicht mehr, wenn der Server ihn zurücknimmt. Aus: an jeden Nachbarblock, aber auch nie in die Luft."
            );
         this.hop = this.bool("Für die Decke kurz springen", true)
            .<Setting>when(() -> this.legit.value)
            .tip("Auf gleicher Höhe sieht man die Fläche für die Decke nicht. Ein kurzer Sprung, dann geht sie ohne Airplace");
         this.step = this.bool("Selbst einen Schritt gehen, wenn nötig", true)
            .tip("Geht kurz zurück, wenn du einem Block im Weg stehst, ein Stück ran, wenn die Blöcke hinter dem Gegner zu weit weg sind, und um den Gegner herum, wenn du eine Stelle von hier nicht siehst. Hältst du selbst eine Lauftaste, passiert das nicht");
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).<Setting>lv(1.0, 0.0).when(() -> !this.legit.value);
         this.speed = this.num("Tempo beim Drehen", 1000.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1400.0, 1800.0).when(() -> this.rotate.value || this.legit.value);
         this.self = this.bool("Nicht, wenn ich selbst drin stehe", true);
         this.off = this.bool("Ausschalten, wenn die Box fertig ist", true);
         this.targets = new Targets(this, false);
      }

      @Override
      public String info() {
         return this.target == null ? "" : this.target.getName().getString();
      }

      @Override
      public void onDisable() {
         this.target = null;
         this.hops = 0;
         this.webs = 0;
         this.hold = 0;
         this.lastId = -1;
         this.stuck = 0;
         this.closed = 0;
         this.told = false;
         this.hidden = false;
         this.said = false;
         this.denied.clear();
         this.pause.clear();
         this.veiled.clear();
         this.views.clear();
         this.stay();
         this.goHome();
      }

      private void goHome() {
         this.home = -1;
      }

      /** Schaut nach, ob der Server Blöcke zurückgenommen hat. Dann eine Weile mit mehr Pause weiter. */
      private void check() {
         long now = Inv.now();
         this.asked.values().removeIf(t -> now - t > 40L);
         int lag = Spots.lag();
         int gone = 0;

         for (var it = this.laid.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            long age = now - e.getValue();
            if (age < 0L || age > 30L + lag) {
               it.remove();
            } else if (age > 1L && Act.state(e.getKey()).canBeReplaced()) {
               // Einmal kann das am Ping liegen. Beim zweiten Mal erst warten, statt immer wieder dagegen zu klicken
               if (now - this.stirred > 20L + lag) {
                  if (this.veiled.contains(e.getKey())) {
                     this.strict = System.identityHashCode(mc.getConnection());
                  }

                  int n = this.denied.merge(e.getKey(), 1, Integer::sum);
                  if (n > 1) {
                     this.pause.put(e.getKey(), now + Math.min(100L, 20L * n));
                  }
               }

               it.remove();
               gone++;
            }
         }

         if (gone > 0) {
            this.careful = Math.min(60, this.careful + 20);
         } else if (this.careful > 0) {
            this.careful--;
         }
      }

      private int rest() {
         int extra = this.careful > 0 ? 1 + (this.careful > 30 ? 1 : 0) : 0;
         return this.delay.i() + extra + (Math.random() < 0.2 ? 1 : 0);
      }

      /** Die Felder, in denen er steht. */
      private List<BlockPos> feet(LivingEntity e) {
         Vec3 at = Spots.now(e);
         AABB b = Spots.box(e);
         int y = BlockPos.containing(at.x, at.y + 0.2, at.z).getY();
         ArrayList<BlockPos> in = new ArrayList<>();
         if (this.size.is(2)) {
            int x0 = (int)Math.floor(at.x - 0.5), z0 = (int)Math.floor(at.z - 0.5);

            for (int x = x0; x <= x0 + 1; x++) {
               for (int z = z0; z <= z0 + 1; z++) {
                  in.add(new BlockPos(x, y, z));
               }
            }
         } else if (this.size.is(0)) {
            // Schon ein Haar breit zählt: dort lässt der Server keinen Block zu. Außer er lehnt an einer Wand
            int x0 = (int)Math.floor(b.minX + EDGE), x1 = (int)Math.floor(b.maxX - EDGE), z0 = (int)Math.floor(b.minZ + EDGE), z1 = (int)Math.floor(b.maxZ - EDGE);
            x0 -= b.minX - EDGE < x0 && open(x0 - 1, x0 - 1, y, z0, z1) ? 1 : 0;
            x1 += b.maxX + EDGE > x1 + 1 && open(x1 + 1, x1 + 1, y, z0, z1) ? 1 : 0;
            z0 -= b.minZ - EDGE < z0 && open(x0, x1, y, z0 - 1, z0 - 1) ? 1 : 0;
            z1 += b.maxZ + EDGE > z1 + 1 && open(x0, x1, y, z1 + 1, z1 + 1) ? 1 : 0;

            for (int x = x0; x <= x1; x++) {
               for (int z = z0; z <= z1; z++) {
                  in.add(new BlockPos(x, y, z));
               }
            }
         }

         if (in.isEmpty()) {
            in.add(BlockPos.containing(at.x, at.y + 0.2, at.z));
         }

         // Hüpft er, zählt der Boden unter ihm. Sonst käme der nächste Block unter seine Füße und er stiege immer höher
         return in.stream().anyMatch(p -> solid(p.below())) || in.stream().noneMatch(p -> solid(p.below(2))) ? in : new ArrayList<>(in.stream().map(BlockPos::below).toList());
      }

      private static final double EDGE = 2.0E-4;

      private static boolean open(int x0, int x1, int y, int z0, int z1) {
         return BlockPos.betweenClosedStream(x0, y, z0, x1, y + 1, z1).allMatch(p -> Act.state(p).canBeReplaced());
      }

      private static boolean solid(BlockPos p) {
         return !Act.state(p).getCollisionShape(mc.level, p).isEmpty();
      }

      /** Steht er diesem Block noch im Weg, wenn mein Klick beim Server ankommt? */
      private boolean busy(BlockPos p) {
         return Spots.ahead(this.target, 0).box().deflate(1.0E-6).intersects(new AABB(p));
      }

      /** Ein Schritt zu ihm hin oder von ihm weg. Nie über eine Kante. */
      private void walk(Vec3 middle, boolean near) {
         Vec3 to = middle.subtract(mc.player.position()).multiply(near ? 1.0 : -1.0, 0.0, near ? 1.0 : -1.0).normalize();
         if (this.step.value && mc.player.onGround() && !Planner.cliff(mc.player.getX() + to.x * 0.6, mc.player.getY(), mc.player.getZ() + to.z * 0.6, mc.player.getY())) {
            Movement.step(to);
         }
      }

      /** Von hier, im Sprung und von keiner Stelle in der Nähe geht es sauber: Dann darf es eine verdeckte Seite sein, solange der Server das annimmt. */
      private boolean veil() {
         return this.hidden && this.strict != System.identityHashCode(mc.getConnection());
      }

      private boolean hopping() {
         return this.hop.value && this.legit.value && this.hops < 3;
      }

      private static final double[][] SPOTS = {{0.0, 0.0}, {0.38, 0.38}, {-0.38, 0.38}, {0.38, -0.38}, {-0.38, -0.38}};

      /** Alle freien Blicke auf die Flächen, an die dieser Block käme, von hier und von oben im Sprung. Fehlende Stützblöcke zählen mit, wenn sie noch kommen. */
      private List<Ray> views(BlockPos q, Vec3 top, HashSet<BlockPos> soon) {
         return this.views.computeIfAbsent(q, k -> {
            ArrayList<Ray> all = new ArrayList<>();
            double most = mc.player.blockInteractionRange();

            for (Direction d : Direction.values()) {
               BlockPos on = q.relative(d);
               if (!soon.contains(on) && (Act.state(on).canBeReplaced() || Act.state(on).getShape(mc.level, on).isEmpty())) {
                  continue;
               }

               Vec3 mid = Vec3.atCenterOf(q).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);

               for (int i = 0; i < 2; i++) {
                  Vec3 eye = i == 0 ? mc.player.getEyePosition() : top;
                  if (eye == null || eye.subtract(mid).dot(Vec3.atLowerCornerOf(d.getOpposite().getUnitVec3i())) <= 0.01) {
                     continue;
                  }

                  for (double[] g : SPOTS) {
                     Vec3 to = switch (d.getAxis()) {
                        case X -> mid.add(0.0, g[0], g[1]);
                        case Y -> mid.add(g[0], 0.0, g[1]);
                        case Z -> mid.add(g[0], g[1], 0.0);
                     };
                     Vec3 back = eye.subtract(to).normalize().scale(0.01);
                     if (to.distanceTo(eye) <= most && mc.level.clip(new net.minecraft.world.level.ClipContext(eye, to.add(back), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                        all.add(new Ray(eye, to, on));
                     }
                  }
               }
            }

            return all;
         });
      }

      /** Stünde dieser Block, käme ich an einen dahinter, der noch fehlt, nicht mehr heran. Dann der andere zuerst. */
      private boolean covers(BlockPos p, List<BlockPos> open, Vec3 top, HashSet<BlockPos> soon) {
         Vec3 eye = mc.player.getEyePosition();
         AABB b = new AABB(p);
         double far = Vec3.atCenterOf(p).distanceToSqr(eye);

         for (BlockPos q : open) {
            if (!q.equals(p) && Vec3.atCenterOf(q).distanceToSqr(eye) > far && Inv.now() - this.asked.getOrDefault(q, -99L) > Spots.lag()
               && !mc.player.getBoundingBox().intersects(new AABB(q)) && !this.busy(q)) {
               List<Ray> all = this.views(q, top, soon);
               if (!all.isEmpty() && all.stream().allMatch(r -> !r.on.equals(p) && b.clip(r.eye, r.to).isPresent())) {
                  return true;
               }
            }
         }

         return false;
      }

      /** Nur an eine Seite klicken, die ich sehe? Auch wenn es sonst nicht geht: Was im Sprung geht, kommt im Sprung. */
      private boolean clean(BlockPos p, Vec3 top) {
         return this.legit.value && (!this.veil() || top != null && Act.legitHit(p, false, top) != null);
      }

      private void stay() {
         this.goal = null;
         this.look = 0;
         this.going = 0;
      }

      /** Sucht eine Stelle ganz in der Nähe, von der aus ich einen der offenen Blöcke anklicken kann. Pro Tick nur ein paar, damit es nicht ruckelt. */
      private boolean seek(List<BlockPos> open) {
         for (int n = 0; n < 5 && this.look < 96; n++, this.look++) {
            double r = 0.7 * (1 + this.look / 24), a = (this.look % 24 + 1) / 2 * (this.look % 2 == 0 ? 1 : -1) * Math.PI / 12.0;
            Vec3 me = mc.player.position(), him = this.target.position().subtract(me).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 to = me.add(new Vec3(-him.z, 0.0, him.x).yRot((float)a).scale(r));
            if (!this.free(me, to, open)) {
               continue;
            }

            Vec3 eye = to.add(0.0, mc.player.getEyeHeight(), 0.0), up = this.hop.value ? eye.add(0.0, 1.1, 0.0) : null;
            if (open.stream().anyMatch(q -> Act.free(q, this.target) && (Act.legitHit(q, false, eye) != null || up != null && Act.legitHit(q, false, up) != null))) {
               this.goal = to;
               this.going = 0;
               return true;
            }
         }

         return this.look < 96;
      }

      /** Kann ich geradeaus dorthin gehen, ohne anzustoßen, irgendwo herunterzufallen oder in einem Feld zu stehen, das noch zu muss? */
      private boolean free(Vec3 from, Vec3 to, List<BlockPos> open) {
         AABB me = mc.player.getBoundingBox();
         double far = to.distanceTo(from);

         for (double d = 0.3; d < far + 0.3; d += 0.3) {
            Vec3 by = to.subtract(from).scale(Math.min(1.0, d / far));
            if (!mc.level.noCollision(mc.player, me.move(by).deflate(1.0E-4)) || Planner.cliff(from.x + by.x, from.y, from.z + by.z, from.y)) {
               return false;
            }
         }

         AABB there = me.move(to.subtract(from));
         return !there.intersects(this.target.getBoundingBox()) && open.stream().noneMatch(q -> there.intersects(new AABB(q)));
      }

      /** Meine Augen oben im Sprung, oder null, wenn eine Decke über mir im Weg ist. */
      private Vec3 top() {
         double up = this.ground + 1.1 - mc.player.getY();
         if (up > 0.0 && !mc.level.noCollision(mc.player, mc.player.getBoundingBox().move(0.0, up, 0.0))) {
            return null;
         }

         return mc.player.getEyePosition().add(0.0, up, 0.0);
      }

      /** Ist dieser Block von hier oder oben im Sprung sauber zu setzen? */
      private boolean reach(BlockPos p, Vec3 top) {
         return Act.free(p, this.target) && (Act.legitHit(p) != null || top != null && Act.legitHit(p, false, top) != null);
      }

      /** Zeigt die Seite dieses Stützblocks, an die die Decke kommt, zu mir? */
      private static boolean faces(BlockPos side, BlockPos roof) {
         Vec3 to = Vec3.atCenterOf(roof).subtract(Vec3.atCenterOf(side));
         return mc.player.getEyePosition().subtract(Vec3.atCenterOf(side).add(to.scale(0.5))).multiply(1.0, 0.0, 1.0).dot(to) > 0.05;
      }

      private List<BlockPos> plan(List<BlockPos> var1) {
         ArrayList var2 = new ArrayList();
         HashSet var3 = new HashSet(var1);
         if (this.floor.value) {
            for (BlockPos var5 : var1) {
               var2.add(var5.below());
            }
         }

         for (BlockPos var14 : var1) {
            for (BlockPos var9 : Builder.around(var14)) {
               if (!var3.contains(var9) && !var2.contains(var9)) {
                  if (Act.state(var9).canBeReplaced() && Act.placeHit(var9) == null && !var2.contains(var9.below())) {
                     var2.add(var9.below());
                  }

                  var2.add(var9);
               }
            }
         }

         {
            for (BlockPos var15 : var1) {
               for (BlockPos var23 : Builder.around(var15.above())) {
                  if (!var3.contains(var23.below()) && !var2.contains(var23)) {
                     var2.add(var23);
                  }
               }
            }
         }

         // Die Decke kommt immer
         {
            for (BlockPos var16 : var1) {
               BlockPos var18 = var16.above(2);
               if (Act.state(var18).canBeReplaced() && !var2.contains(var18)) {
                  Vec3 top = this.hopping() && !this.veil() ? this.top() : null;
                  if (Act.placeHit(var18) == null || top != null && !this.reach(var18, top)) {
                     // Am besten ein Stützblock hinter ihm: dessen Seite zeigt zu mir, daran lässt sich die Decke anklicken
                     BlockPos[] sides = Builder.around(var18);
                     Arrays.sort(sides, Comparator.comparingDouble(q -> -Vec3.atCenterOf(q).distanceToSqr(mc.player.getEyePosition())));

                     for (BlockPos var10 : sides) {
                        if (Act.placeHit(var10) != null && !var3.contains(var10.below(2)) && (top == null || faces(var10, var18) && this.reach(var10, top))) {
                           if (!var2.contains(var10)) {
                              var2.add(var10);
                           }
                           break;
                        }
                     }
                  }

                  var2.add(var18);
               }
            }
         }

         return var2;
      }

      @Override
      public void onTick() {
         this.check();
         boolean rest = this.timer > 0;
         if (rest) {
            this.timer--;
         }

         if (mc.gui.screen() == null) {
            this.target = null;
            double var1 = 99.0;

            for (Entity var4 : mc.level.entitiesForRendering()) {
               if (this.targets.ok(var4) && Act.distance(var4) <= this.range.get() + 1.0 && Act.distance(var4) < var1) {
                  var1 = Act.distance(var4);
                  this.target = (LivingEntity)var4;
               }
            }

            int var22 = Fight.block(this.blocks);
            if (this.target == null || var22 < 0) {
               this.goHome();
            }

            if (this.target != null && var22 >= 0) {
               Vec3 var23 = Spots.now(this.target);
               if (mc.player.onGround()) {
                  this.ground = mc.player.getY();
               }

               if (!this.target.onGround() || this.target.position().distanceToSqr(this.target.xOld, this.target.yOld, this.target.zOld) > 1.0E-4) {
                  this.stirred = Inv.now();
               }

               if (this.target.getId() != this.lastId || var23.distanceTo(this.lastPos) > 2.0) {
                  // Neuer Gegner oder neue Stelle: wieder sauber anfangen, auch mit den Sprüngen
                  this.lastId = this.target.getId();
                  this.lastPos = var23;
                  this.hops = 0;
                  this.hold = 0;
                  this.stuck = 0;
                  this.webs = 0;
                  this.hidden = false;
                  this.stay();
               }

               BlockPos var5 = BlockPos.containing(var23.x, var23.y + 0.2, var23.z);
               List<BlockPos> var6 = this.feet(this.target);
               Vec3 middle = Vec3.ZERO;

               for (BlockPos f : var6) {
                  middle = middle.add(Vec3.atBottomCenterOf(f).scale(1.0 / var6.size()));
               }

               if (this.self.value) {
                  for (BlockPos var8 : var6) {
                     if (mc.player.getBoundingBox().intersects(new AABB(var8).expandTowards(0.0, 1.0, 0.0))) {
                        // Ich stehe mit drin: erst raus
                        this.walk(middle, false);
                        return;
                     }
                  }
               }

               int var24 = Inv.selected();
               int var25 = 0;
               boolean var9 = false;
               boolean var10 = false;
               boolean turns = this.rotate.value || this.legit.value;
               int most = this.careful > 0 ? 1 : this.perTick.i();
               if (!rest && this.web.value && Act.state(var5).isAir()) {
                  int var11 = Inv.hotbar(Items.COBWEB);
                  if (var11 >= 0) {
                     BlockHitResult var12 = this.legit.value ? Act.legitHit(var5) : Act.placeHit(var5);
                     if (var12 != null) {
                        Inv.select(var11);
                        if (!Act.use(var12, InteractionHand.MAIN_HAND) && Act.turning() && this.webs++ < 15) {
                           // Erst das Netz: Stehen die Wände, kommt man da nicht mehr hin
                           return;
                        }
                     }
                  }
               }

               ArrayList<BlockPos> var26 = new ArrayList<>();

               Foe.boxed(this.target);
               List<BlockPos> whole = this.plan(var6);
               methodclient.util.Marks.plan(this, methodclient.util.Marks.OBSIDIAN, 0, whole.stream().filter(p -> p.getY() >= var6.get(0).getY()).toList());

               int refused = 0;

               for (BlockPos var13 : whole) {
                  if (Act.state(var13).canBeReplaced() && !var26.contains(var13)) {
                     if (Inv.now() < this.pause.getOrDefault(var13, 0L)) {
                        refused++;
                     } else {
                        var26.add(var13);
                     }
                  }
               }

               if (refused > 0 && !this.said && this.denied.values().stream().anyMatch(n -> n > 2)) {
                  this.said = true;
                  Notify.warn(this.name, Lang.f("Der Server nimmt %s Blöcke hier immer wieder weg", refused));
               }

               Vec3 var28 = new Vec3(this.target.getDeltaMovement().x, 0.0, this.target.getDeltaMovement().z);
               boolean var29 = var28.lengthSqr() > 4.0E-4;
               int var14 = ((BlockPos)var6.get(0)).getY();
               Vec3 ahead = middle.subtract(mc.player.position()).multiply(1.0, 0.0, 1.0).normalize();
               HashMap<BlockPos, Double> var15 = new HashMap<>();

               for (BlockPos var17 : var26) {
                  int var18 = var17.getY() <= var14 ? 0 : (var17.getY() == var14 + 1 ? 1 : 2);
                  Vec3 var19 = Vec3.atCenterOf(var17);
                  // Erst hinter dem Gegner, dann die Seiten, dann die Decke, zuletzt vorne
                  Vec3 out = var19.subtract(middle).multiply(1.0, 0.0, 1.0);
                  double behind = out.lengthSqr() < 0.3 ? 0.0 : out.normalize().dot(ahead);
                  int group = behind > 0.5 ? 0 : (var18 == 2 ? 2 : (behind < -0.5 ? 3 : 1));
                  double var20 = group * 10000 + var18 * 1000 + Rot.angleTo(var19);

                  if (var29 && var18 == 0) {
                     var20 -= 150.0 * Math.max(0.0, var19.subtract(this.target.position()).multiply(1.0, 0.0, 1.0).normalize().dot(var28.normalize()));
                  }

                  var15.put(var17, var20);
               }

               var26.sort(Comparator.comparingDouble(var15::get));

               Vec3 top = this.hopping() ? this.top() : null;
               // Nur wenn die Decke oder ihr Stützblock von hier oder im Sprung auch wirklich geht
               boolean open = this.hopping() && var26.stream().anyMatch(q -> (q.getY() >= var14 + 2 || Act.legitHit(q) == null) && this.reach(q, top));

               BlockPos later = null;
               boolean mine = false, far = false;
               HashSet<BlockPos> soon = new HashSet<>(var26);
               this.views.clear();

               for (BlockPos var32 : var26) {
                  if (var15.get(var32) >= 28000.0 && (open || !this.hidden && var15.get(var26.get(0)) < 28000.0)) {
                     // Vorne erst zu, wenn alles andere liegt, sonst ist der Blick darauf versperrt
                     break;
                  }

                  if (mc.player.getBoundingBox().intersects(new AABB(var32))) {
                     mine = true;
                     continue;
                  }

                  if (Inv.now() - this.asked.getOrDefault(var32, -99L) <= Spots.lag()) {
                     var10 = true;
                     continue;
                  }

                  if (this.busy(var32)) {
                     later = later == null ? var32 : later;
                     continue;
                  }

                  if (this.legit.value && this.stuck < 14 && this.covers(var32, var26, top, soon)) {
                     continue;
                  }

                  boolean clean = this.clean(var32, top);
                  // Zu weit weg: ein Stück ran, solange der Blick dorthin noch frei ist
                  far |= var15.get(var32) < 28000.0 && Act.distanceTo(var32) > mc.player.blockInteractionRange() - 0.6;
                  if (rest || var25 >= most) {
                     // Die Kamera schwenkt schon zum nächsten Block, geklickt wird im nächsten Tick
                     if (turns && Builder.aim(var32, this.speed.get(), this.range.get() + 1.0, clean)) {
                        break;
                     }

                     continue;
                  }

                  boolean blind = this.legit.value && !clean && Act.handHit(var32, false) == null;
                  Builder.Result var34 = Builder.place(var32, var22, this.rotate.value, this.speed.get(), this.range.get() + 1.0, clean, 20.0, this.target);
                  if (var34 != Builder.Result.NO) {
                     var9 = true;
                     if (var34 == Builder.Result.WAIT) {
                        var10 = true;
                        break;
                     }

                     (var34 == Builder.Result.SENT ? this.asked : this.laid).put(var32.immutable(), Inv.now());
                     if (blind) {
                        this.veiled.add(var32.immutable());
                     } else {
                        this.veiled.remove(var32);
                     }

                     this.hops = 0;
                     this.stay();
                     var25++;
                  }
               }

               far &= this.step.value && Math.hypot(middle.x - mc.player.getX(), middle.z - mc.player.getZ()) > (var6.size() > 1 ? 2.4 : 1.9);
               if (far) {
                  this.walk(middle, true);
               }

               if (rest) {
                  return;
               }

               if (var25 > 0) {
                  this.timer = this.rest();
                  this.hold = 0;
               } else if (!var10 && this.hold < 60) {
                  if (later != null && turns && Builder.aim(later, this.speed.get(), this.range.get() + 1.0, this.clean(later, top))) {
                     // Nur er selbst ist noch im Weg: Block in die Hand, hinschauen und im richtigen Moment klicken
                     Inv.select(var22);
                     this.hold++;
                     var10 = true;
                  } else if (far || mine && !open && this.step.value) {
                     if (!far) {
                        // Nur ich stehe noch im Weg
                        this.walk(middle, false);
                     }

                     this.hold++;
                     var10 = true;
                  }
               }

               if ((var25 > 0 || var10) && this.home < 0 && var24 != var22) {
                  this.home = var24;
               }

               if (!var9 && !var10) {
                  this.goHome();
               }

               if (var9 || var10) {
                  this.closed = 0;
                  this.stuck = 0;
               } else if (var26.isEmpty() && refused > 0) {
                  this.closed = 0;
               } else if (var26.isEmpty()) {
                  // Erst melden, wenn alles auch stehen bleibt: der Server kann Blöcke wieder wegnehmen
                  this.stuck = 0;
                  if (++this.closed == 16 + 2 * Spots.lag()) {
                     this.hops = 0;
                     this.hidden = false;
                     if (!this.told || this.off.value) {
                        Notify.good(this.name, "Box ist zu");
                     }

                     this.told = true;
                     // Kurz stehen lassen, damit man sieht, dass sie zu ist
                     methodclient.util.Marks.closed(this, 50);
                     if (this.off.value) {
                        this.set(false, false);
                     }
                  }
               } else {
                  this.closed = 0;
                  this.stuck++;
                  if (open) {
                     if (mc.player.onGround()) {
                        // Mit der Sprungtaste wie von Hand. Einen Sprung ohne Taste nehmen manche Server sofort zurück
                        Movement.hop = true;
                        this.hops++;
                     }
                  } else if (this.legit.value && this.step.value && this.goal != null && this.going++ < 25 && this.goal.subtract(mc.player.position()).horizontalDistanceSqr() > 0.04) {
                     // Um ihn herum, bis der Block zu sehen ist
                     Movement.step(this.goal.subtract(mc.player.position()).multiply(1.0, 0.0, 1.0).normalize());
                  } else if (this.legit.value && this.step.value && this.goal == null && this.stuck > 1 && mc.player.onGround() && this.seek(var26)) {
                     // Noch keine bessere Stelle gefunden, im nächsten Tick weiter
                  } else if (this.stuck > 6 && this.legit.value) {
                     // Auf dem sauberen Weg geht es hier nicht: dann an verdeckte Seiten, aber nie in die Luft
                     this.hidden = true;
                  }

                  if (this.stuck == 60) {
                     this.told = false;
                     Notify.warn(this.name, Lang.f("Box ist noch offen, %s Blöcke gehen von hier nicht. Geh näher ran", var26.size()));
                  }
               }
            }
         }
      }
   }

   public static class KeepDistance extends Module {
      private final Setting.Num min = this.num("Näher als", 2.4, 0.5, 5.0, 0.1, "Blöcke");
      private final Setting.Bool weapon = this.bool("Nur mit Waffe", true);
      private final Targets targets = new Targets(this, false);

      public KeepDistance() {
         super("Abstand halten", Category.COMBAT, false, "Geht einen Schritt zurück, wenn dir ein Gegner zu nah kommt.");
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() == null && (!this.weapon.value || Combat.weapon(mc.player.getMainHandItem()))) {
            for (Entity var2 : mc.level.entitiesForRendering()) {
               if (this.targets.ok(var2) && Act.distance(var2) < this.min.get() && Rot.angleTo(var2.getBoundingBox().getCenter()) < 70.0) {
                  Movement.tapBack = 1;
                  return;
               }
            }
         }
      }
   }

   public static class Offhand extends Module {
      private final Setting.Mode item = this.mode(
         "Normal in der Nebenhand", 0, "Crystal", "Goldapfel", "Verzauberter Goldapfel", "Schild", "Obsidian", "Eigene Liste"
      );
      private final Setting.Listing own = this.list("Eigene Liste", Setting.Kind.ITEM).when(() -> this.item.is(5));
      private final Setting.Num health;
      private final Setting.Num delay;
      private final Setting.Bool crystals;
      private final Setting.Bool fall;
      private final Setting.Bool gap = this.bool("Goldapfel, wenn ich mit dem Schwert rechtsklicke", true);
      private int timer;

      public Offhand() {
         super(
            "Nebenhand",
            Category.COMBAT,
            false,
            "Hält dein Wunsch-Item in der Nebenhand und wechselt bei Gefahr zum Totem. Ersetzt Auto Totem, solange es an ist."
         );
         this.header("Totem");
         this.health = this.num("Totem unter", 14.0, 0.0, 36.0, 0.5, "Leben").zero("Nie");
         this.crystals = this.bool("Totem bei tödlichen Crystals", true);
         this.fall = this.bool("Totem bei tiefem Fall", true);
         this.delay = this.num("Pause", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
      }

      private boolean want(ItemStack var1) {
         return switch (this.item.value) {
            case 0 -> var1.is(Items.END_CRYSTAL);
            case 1 -> var1.is(Items.GOLDEN_APPLE);
            case 2 -> var1.is(Items.ENCHANTED_GOLDEN_APPLE);
            case 3 -> var1.is(Items.SHIELD);
            case 4 -> var1.is(Items.OBSIDIAN);
            default -> !var1.isEmpty() && this.own.has(var1.getItem());
         };
      }

      private boolean danger() {
         if ((this.health.off() || !(Dmg.health(mc.player) < this.health.get())) && (!this.fall.value || !(mc.player.fallDistance > 8.0))) {
            if (this.crystals.value) {
               for (Entity var2 : mc.level.entitiesForRendering()) {
                  if (var2 instanceof EndCrystal
                     && var2.distanceTo(mc.player) < 10.0F
                     && Dmg.explosion(mc.player, var2.position(), 6.0F) >= Dmg.health(mc.player)) {
                     return true;
                  }
               }
            }

            return false;
         } else {
            return true;
         }
      }

      @Override
      public String info() {
         return this.item.text();
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (Inv.ownInventory()) {
            Predicate<ItemStack> var1 = this.danger()
               ? var0 -> var0.is(Items.TOTEM_OF_UNDYING)
               : (
                  this.gap.value && mc.options.keyUse.isDown() && mc.player.getMainHandItem().is(ItemTags.SWORDS)
                     ? var0 -> var0.is(Items.ENCHANTED_GOLDEN_APPLE) || var0.is(Items.GOLDEN_APPLE)
                     : this::want
               );
            if (!var1.test(mc.player.getOffhandItem())
               && (!mc.player.isUsingItem() || mc.player.getUsedItemHand() != InteractionHand.OFF_HAND || this.danger())) {
               int var2 = Inv.anywhere(var1);
               if (var2 >= 0) {
                  Inv.toOffhand(var2);
                  this.timer = Human.around(this.delay.i());
               }
            }
         }
      }
   }

   public static class Reflect extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Num range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(3.0).lv(3.0, 6.0);
      private final Setting.Bool fire = this.bool("Feuerbälle", true);
      private final Setting.Bool bullets = this.bool("Shulker-Geschosse", true);
      private final Setting.Bool rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);

      public Reflect() {
         super("Geschosse abwehren", Category.COMBAT, false, "Schlägt Feuerbälle von Ghasts und Shulker-Geschosse zurück.");
      }

      @Override
      public void onTick() {
         for (Entity var2 : mc.level.entitiesForRendering()) {
            if ((this.fire.value && var2 instanceof Fireball || this.bullets.value && var2 instanceof ShulkerBullet)
               && !(var2.distanceTo(mc.player) > this.range.get() + 4.0)) {
               if (this.rotate.value) {
                  double come = (Act.distance(var2) - this.range.get()) / Math.max(0.05, var2.getDeltaMovement().length());
                  Rot.look(() -> Rot.body(var2), 900.0, 0.0, 30, Math.min(20.0, come - 1.0));
               }

               if (Act.distance(var2) <= this.range.get() && (!this.rotate.value || Rot.angleTo(Rot.body(var2)) < 15.0)) {
                  int left = (int)(Act.distance(var2) / Math.max(0.05, var2.getDeltaMovement().length())) - 2;
                  if (this.gate.go(Math.min(left, Human.reachSlack(var2, this.range.get())))) {
                     Act.attack(var2);
                  }

                  return;
               }
            }
         }
      }
   }

   public static class SelfTrap extends Module {
      private final Setting.Num perTick;
      private final Setting.Num speed;
      private final Setting.Bool head;
      private final Setting.Bool rotate;
      private final Setting.Bool off;
      private final Setting.Bool legit;
      private final Setting.Bool hop;
      private final Setting.Listing blocks = this.list("Welche Blöcke benutzen", Setting.Kind.BLOCK, Fight.OBSIDIAN);
      /** Der Boden, auf dem ich zuletzt stand, und wie hoch genau. Im Sprung bleibt beides gleich. */
      private BlockPos ground;
      private double floor;
      private int hops, stuck, press;
      private static final boolean TRACE = Boolean.getBoolean("methodclient.deckel");

      public SelfTrap() {
         super("Selbst-Box", Category.COMBAT, false, "Setzt einen Deckel über deinen Kopf, damit kein Crystal von oben kommt.");
         this.head = this.bool("Auch neben dem Kopf zumachen", false);
         this.perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 8.0, 1.0, "").lv(2.0, 8.0);
         this.legit = this.bool("Nur Blöcke, die man auch normal setzen könnte", true).<Setting.Bool>van(1.0)
            .<Setting>lv(1.0, 0.0)
            .tip("Normale Reichweite, die angeklickte Seite zeigt zu dir und nichts ist im Weg. Die Kamera dreht sich dann immer mit.");
         this.hop = this.bool("Für den Deckel kurz springen", true)
            .<Setting>when(() -> this.legit.value)
            .tip("Woran der Deckel hält, lässt sich oft nur aus dem Sprung setzen. Aus = nur, was im Stehen geht");
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).<Setting>lv(1.0, 0.0).when(() -> !this.legit.value);
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1300.0, 1800.0).when(() -> this.rotate.value || this.legit.value);
         this.off = this.bool("Danach ausschalten", true);
      }

      @Override
      public void onDisable() {
         this.ground = null;
         this.hops = this.stuck = 0;
         this.free();
      }

      private void free() {
         if (this.press > 0) {
            this.press = 0;
            Press.free(mc.options.keyJump);
         }
      }

      /** Die Felder über mir: Stehe ich auf einer Kante, sind es zwei oder vier. */
      private List<BlockPos> roofs() {
         AABB b = mc.player.getBoundingBox();
         ArrayList<BlockPos> l = new ArrayList<>();

         for (int x = (int)Math.floor(b.minX + 0.01); x <= (int)Math.floor(b.maxX - 0.01); x++) {
            for (int z = (int)Math.floor(b.minZ + 0.01); z <= (int)Math.floor(b.maxZ - 0.01); z++) {
               l.add(new BlockPos(x, this.ground.getY() + 2, z));
            }
         }

         // Das Feld über meinen Augen zuletzt: An die anderen kann ich es von hier aus anklicken, umgekehrt nicht
         Vec3 eye = mc.player.getEyePosition();
         l.sort(java.util.Comparator.comparingDouble(p -> -Math.hypot(p.getX() + 0.5 - eye.x, p.getZ() + 0.5 - eye.z)));
         return l;
      }

      /** Meine Augen oben im Sprung, oder null, wenn ich dafür nicht springen soll oder kann. */
      private Vec3 top() {
         double up = this.floor + 1.1 - mc.player.getY();
         if (!this.legit.value || !this.hop.value || this.hops > 4 || up > 0.0 && !mc.level.noCollision(mc.player, mc.player.getBoundingBox().move(0.0, up, 0.0))) {
            return null;
         }

         return mc.player.getEyePosition().add(0.0, up, 0.0);
      }

      /** Wo ich für diesen Block klicken müsste: von hier, oder oben im Sprung. null: gar nicht. */
      private BlockHitResult click(BlockPos p, Vec3 top) {
         BlockHitResult h = this.legit.value ? Act.legitHit(p) : Act.placeHit(p);
         return h != null || top == null ? h : Act.legitHit(p, false, top);
      }

      /**
       * Kommt dieser Deckel jetzt schon drauf, kann ich nicht mehr springen. Bleibt dann einer der anderen für immer offen?
       * An einen Deckel daneben kann ich ihn nur klicken, wenn meine Augen auf seiner Seite sind. Genau auf der Kante sind sie das nicht.
       */
      private boolean shuts(BlockPos first, List<BlockPos> roofs) {
         Vec3 eye = mc.player.getEyePosition();
         LinkedHashSet<BlockPos> done = new LinkedHashSet<>();

         for (BlockPos r : roofs) {
            if (r.equals(first) || !Act.state(r).canBeReplaced() || this.click(r, null) != null) {
               done.add(r);
            }
         }

         for (boolean more = true; more; ) {
            more = false;

            for (BlockPos r : roofs) {
               if (!done.contains(r)) {
                  for (BlockPos o : Builder.around(r)) {
                     double over = (eye.x - (r.getX() + o.getX() + 1) / 2.0) * (r.getX() - o.getX()) + (eye.z - (r.getZ() + o.getZ() + 1) / 2.0) * (r.getZ() - o.getZ());
                     if (done.contains(o) && over > 0.02) {
                        more = done.add(r);
                        break;
                     }
                  }
               }
            }
         }

         return done.size() < roofs.size();
      }

      /** Was für diesen Deckel der Reihe nach fehlt, der Deckel selbst zuletzt. null: Hier hält keiner. */
      private List<BlockPos> plan(BlockPos roof, List<BlockPos> roofs, Vec3 top) {
         if (this.click(roof, null) != null) {
            return new ArrayList<>(List.of(roof));
         }

         ArrayList<BlockPos> best = null;
         double least = Double.MAX_VALUE;

         for (BlockPos side : Builder.around(roof)) {
            if (roofs.contains(side)) {
               continue;
            }

            // Von oben nach unten, bis etwas da ist, woran der unterste hält
            ArrayList<BlockPos> need = new ArrayList<>();
            boolean ok = !Act.state(side).canBeReplaced();

            for (int k = 0; k < 4 && !ok; k++) {
               BlockPos p = side.below(k);
               if (!Act.state(p).canBeReplaced()) {
                  break;
               }

               need.add(0, p);
               if (!Act.free(p, mc.player)) {
                  break;
               }

               ok = this.click(p, top) != null;
            }

            double cost = need.size() * 1000.0 + Rot.angleTo(Vec3.atCenterOf(need.isEmpty() ? side : need.get(0)));
            if (ok && cost < least) {
               least = cost;
               best = need;
               best.add(roof);
            }
         }

         return best;
      }

      @Override
      public void onTick() {
         if (this.press > 0 && (!mc.player.onGround() || --this.press == 0)) {
            this.free();
         }

         int slot = Fight.block(this.blocks);
         if (slot < 0 || mc.gui.screen() != null) {
            return;
         }

         if (mc.player.onGround()) {
            this.floor = mc.player.getY();
            this.ground = BlockPos.containing(mc.player.getX(), this.floor + 0.2, mc.player.getZ());
         }

         if (this.ground == null) {
            return;
         }

         List<BlockPos> roofs = this.roofs();
         Vec3 top = this.top();
         LinkedHashSet<BlockPos> todo = new LinkedHashSet<>(), last = new LinkedHashSet<>();
         boolean open = false, never = false;

         for (BlockPos r : roofs) {
            if (Act.state(r).canBeReplaced()) {
               open = true;
               List<BlockPos> need = this.plan(r, roofs, top);
               if (need == null) {
                  never = true;
               } else if (need.size() == 1 && top != null && this.shuts(r, roofs)) {
                  last.add(r);
               } else {
                  todo.addAll(need);
                  if (need.size() > 1) {
                     // Die übrigen Felder halten gleich an diesem
                     break;
                  }
               }
            }
         }

         if (todo.isEmpty()) {
            todo.addAll(last);
         }

         if (this.head.value) {
            for (BlockPos r : roofs) {
               for (BlockPos p : Builder.around(r.below())) {
                  if (!roofs.contains(p.above()) && Act.state(p).canBeReplaced()) {
                     if (this.click(p, null) == null && this.click(p.below(), null) != null) {
                        todo.add(p.below());
                     }

                     todo.add(p);
                  }
               }
            }
         }

         methodclient.util.Marks.plan(this, methodclient.util.Marks.OBSIDIAN, 0, todo);
         if (TRACE) {
            System.out.println(String.format(java.util.Locale.ROOT, "[BENCH] DECKEL ich %.2f %.2f %.2f boden %b oben %s, Deckel %s, zu tun %s, nie %b, haengt %d", mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.onGround(), top == null ? "nein" : "ja", roofs, todo, never, this.stuck));
         }

         if (!open && todo.isEmpty()) {
            if (this.off.value) {
               this.set(false, true);
            }

            return;
         }

         int n = 0;
         boolean busy = false;

         for (BlockPos p : todo) {
            if (!Act.state(p).canBeReplaced()) {
               continue;
            }

            Builder.Result got = Builder.place(p, slot, this.rotate.value, this.speed.get(), 5.0, this.legit.value);
            if (got == Builder.Result.PLACED) {
               busy = true;
               if (++n >= this.perTick.i()) {
                  break;
               }
            } else if (got == Builder.Result.WAIT) {
               busy = true;
               break;
            } else if (roofs.contains(p) && !mc.player.onGround()) {
               // Im Sprung bin ich selbst noch im Weg: schon hinschauen, gesetzt wird nach der Landung
               busy = Builder.aim(p, this.speed.get(), 5.0, this.legit.value);
               break;
            } else if (top != null && this.click(p, null) == null && this.click(p, top) != null) {
               // Geht nur aus dem Sprung: schon hinschauen, Block in die Hand und los
               Vec3 to = this.click(p, top).getLocation();
               Rot.look(() -> to, this.speed.get(), 0.0, 20);
               Inv.select(slot);
               if (mc.player.onGround() && this.press == 0) {
                  this.press = 3;
                  this.hops++;
                  Press.hold(mc.options.keyJump, true);
               }

               busy = true;
               break;
            }
         }

         this.stuck = busy || !mc.player.onGround() ? 0 : this.stuck + 1;
         if (this.stuck == 30 || never && todo.isEmpty() && this.stuck == 5) {
            Notify.warn(this.name, "Hier hält kein Deckel, neben dir ist nirgends Platz dafür");
            this.stuck = 31;
            if (this.off.value) {
               this.set(false, true);
            }
         }
      }
   }

   public static class ShieldBreak extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Num range;
      private final Setting.Num delay;
      private final Setting.Num pause;
      private final Setting.Num fov;
      private final Setting.Bool aimed;
      private final Setting.Bool swing;
      private final Setting.Bool rotate;
      private final Setting.Num speed;
      private final Targets targets;
      private int wait;
      private int cool;
      private int timer;
      private int old = -1;

      public ShieldBreak() {
         super("Auto Shield Break", Category.COMBAT, false, "Nimmt die Axt und schlägt zu, sobald ein Gegner mit dem Schild blockt.");
         this.range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.05, "Blöcke").<Setting.Num>van(3.0).lv(3.0, 6.0);
         this.aimed = this.bool("Nur wenn mein Fadenkreuz auf ihm liegt", true).lv(1.0, 0.0);
         this.fov = this.num("Sichtfeld", 120.0, 10.0, 360.0, 5.0, "°").when(() -> !this.aimed.value);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).when(() -> !this.aimed.value);
         this.speed = this.num("Dreh-Tempo", 600.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1200.0, 1800.0).when(() -> !this.aimed.value && this.rotate.value);
         this.delay = this.num("Reaktionszeit", 1.0, 0.0, 1.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.swing = this.bool("Von selbst zuschlagen", true).tip("Aus = nimmt nur die Axt in die Hand");
         this.pause = this.num("Pause bis zum nächsten", 10.0, 0.0, 100.0, 1.0, "Ticks").lv(6.0, 4.0);
         this.targets = new Targets(this, false);
      }

      @Override
      public void onDisable() {
         this.old = -1;
         this.wait = 0;
      }

      @Override
      public void onTick() {
         if (this.cool > 0) {
            this.cool--;
         }

         if (this.old >= 0 && --this.timer <= 0) {
            this.old = -1;
         }

         if (mc.gui.screen() == null && this.cool <= 0 && Pvp.busy <= 0) {
            LivingEntity var1 = null;
            if (this.aimed.value) {
               if (Pvp.HitThrough.aimAuto() instanceof EntityHitResult var5
                  && var5.getEntity() instanceof LivingEntity var7
                  && this.targets.ok(var7)
                  && Act.distance(var7) <= this.range.get()) {
                  var1 = var7;
               }
            } else {
               for (Entity var3 : mc.level.entitiesForRendering()) {
                  if (this.targets.ok(var3)
                     && ((LivingEntity)var3).isBlocking()
                     && Act.distance(var3) <= this.range.get()
                     && Rot.angleTo(var3.getBoundingBox().getCenter()) <= this.fov.get() / 2.0
                     && mc.player.hasLineOfSight(var3)) {
                     var1 = (LivingEntity)var3;
                  }
               }
            }

            if (var1 != null && var1.isBlocking()) {
               int var6 = Inv.hotbar(var0 -> var0.is(ItemTags.AXES));
               if (var6 >= 0 && this.wait++ >= this.delay.i()) {
                  LivingEntity var8 = var1;
                  if (!this.aimed.value && this.rotate.value) {
                     Rot.look(() -> Rot.body(var8), this.speed.get(), 0.0, 15);
                     if (!Act.aimsAt(var1, this.range.get() + 0.3, false)) {
                        return;
                     }
                  }

                  if (!this.gate.aimed(var1, Human.reachSlack(var1, this.range.get()))) {
                     return;
                  }

                  if (this.old < 0 && Inv.selected() != var6) {
                     this.old = Inv.selected();
                  }

                  Inv.select(var6);
                  this.timer = 2;
                  this.wait = 0;
                  if (this.swing.value) {
                     Act.attack(var1);
                     this.cool = Human.around(this.pause.i());
                  }
               }
            } else {
               this.wait = 0;
            }
         }
      }
   }
}
