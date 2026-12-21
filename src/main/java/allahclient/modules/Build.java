package allahclient.modules;

import allahclient.core.Category;
import allahclient.core.Lang;
import allahclient.core.Module;
import allahclient.core.Notify;
import allahclient.core.Setting;
import allahclient.render.Draw;
import allahclient.render.Theme;
import allahclient.util.Act;
import allahclient.util.Inv;
import allahclient.util.LitematicaLink;
import allahclient.util.Placement;
import allahclient.util.Rot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Build {
   private Build() {
   }

   public static class AirPlace extends Module {
      private final Setting.Num dist = this.num("Abstand", 3.5, 1.0, 5.0, 0.1, "Blöcke");
      private final Setting.Bool show = this.bool("Vorschau", true);
      private final Setting.Color color = this.color("Farbe", -1458590).when(() -> this.show.value);
      private boolean was;
      private int wait;

      public AirPlace() {
         super("Air Place", Category.WORLD, false, "Setzt Blöcke frei in die Luft.");
      }

      private BlockPos spot() {
         if (mc.player.getMainHandItem().getItem() instanceof BlockItem && mc.hitResult != null && mc.hitResult.getType() == Type.MISS) {
            BlockPos var1 = BlockPos.containing(mc.player.getEyePosition().add(Rot.look().scale(this.dist.get())));
            return Act.state(var1).canBeReplaced() && Act.free(var1) ? var1 : null;
         } else {
            return null;
         }
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         }

         boolean var1 = mc.gui.screen() == null && mc.options.keyUse.isDown();
         BlockPos var2 = var1 && (!this.was || this.wait == 0) ? this.spot() : null;
         if (var2 != null) {
            Act.use(new BlockHitResult(Vec3.atCenterOf(var2), Direction.UP, var2, false), InteractionHand.MAIN_HAND);
            this.wait = 4;
         }

         this.was = var1;
      }

      @Override
      public void onWorldDraw(Draw var1) {
         BlockPos var2 = this.show.value ? this.spot() : null;
         if (var2 != null) {
            var1.box3d(new AABB(var2), 1.4F, this.color.get(), Draw.fade(this.color.get(), 0.12F));
         }
      }
   }

   public static class AreaMiner extends Module {
      private final Setting.Mode mode;
      private final Setting.Mode order;
      private final Setting.Key k1;
      private final Setting.Key k2;
      private final Setting.Num width;
      private final Setting.Num depth;
      private final Setting.Num height;
      private final Setting.Num down;
      private final Setting.Num range;
      private final Setting.Num speed;
      private final Setting.Num perTick;
      private final Setting.Num stuck;
      private final Setting.Bool rotate;
      private final Setting.Bool tool;
      private final Setting.Bool walk;
      private final Setting.Bool floor;
      private final Setting.Bool fluids;
      private final Setting.Bool off;
      private final Setting.Bool showArea;
      private final Setting.Bool showNow;
      private final Setting.Bool progress;
      private final Setting.Listing keep;
      private final Setting.Listing only;
      private final Setting.Color cArea;
      private final Setting.Color cNow;
      private BlockPos a;
      private BlockPos b;
      private BlockPos now;
      private boolean w1;
      private boolean w2;
      private int left;
      private int total;
      private int still;
      private Vec3 lastPos = Vec3.ZERO;

      public AreaMiner() {
         super("Area Miner", Category.WORLD, false, "Baut einen ganzen Bereich Block für Block ab.");
         this.header("Bereich");
         this.mode = this.mode("Bereich festlegen", 0, "Zwei Ecken markieren", "Rund um mich beim Einschalten");
         this.k1 = this.bind("Taste für Ecke 1", -1).when(() -> this.mode.is(0));
         this.k2 = this.bind("Taste für Ecke 2", -1).when(() -> this.mode.is(0));
         this.action("Ecke 1", "Auf angeschauten Block setzen", () -> this.corner(true)).when(() -> this.mode.is(0));
         this.action("Ecke 2", "Auf angeschauten Block setzen", () -> this.corner(false)).when(() -> this.mode.is(0));
         this.width = this.num("Breite (Ost/West)", 9.0, 1.0, 65.0, 1.0, "Blöcke").when(() -> this.mode.is(1));
         this.depth = this.num("Länge (Nord/Süd)", 9.0, 1.0, 65.0, 1.0, "Blöcke").when(() -> this.mode.is(1));
         this.height = this.num("Nach oben", 4.0, 0.0, 64.0, 1.0, "Blöcke").when(() -> this.mode.is(1));
         this.down = this.num("Nach unten", 0.0, 0.0, 64.0, 1.0, "Blöcke").when(() -> this.mode.is(1));
         this.header("Abbauen");
         this.order = this.mode("Reihenfolge", 0, "Von oben nach unten", "Nächster zuerst");
         this.range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke");
         this.perTick = this.num("Sofort-Blöcke pro Tick", 2.0, 1.0, 20.0, 1.0, "").lv(4.0, 12.0);
         this.rotate = this.bool("Kamera drehen", true).lv(1.0, 0.0);
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1300.0, 1800.0).when(() -> this.rotate.value);
         this.tool = this.bool("Bestes Werkzeug nehmen", true);
         this.floor = this.bool("Boden unter mir stehen lassen", true);
         this.fluids = this.bool("Blöcke neben Lava und Wasser auslassen", true);
         this.keep = this.list(
            "Diese Blöcke stehen lassen",
            Setting.Kind.BLOCK,
            "minecraft:chest",
            "minecraft:barrel",
            "minecraft:shulker_box",
            "minecraft:spawner",
            "minecraft:ender_chest"
         );
         this.only = this.list("Nur diese Blöcke (leer = alle)", Setting.Kind.BLOCK);
         this.header("Laufen");
         this.walk = this.bool("Von alleine zum nächsten Block laufen", false);
         this.stuck = this.num("Aufgeben, wenn ich feststecke nach", 10.0, 2.0, 60.0, 1.0, "Sekunden").when(() -> this.walk.value);
         this.off = this.bool("Ausschalten, wenn alles fertig ist", true);
         this.header("Anzeige");
         this.showArea = this.bool("Bereich zeigen", true);
         this.cArea = this.color("Farbe Bereich", -1855413).when(() -> this.showArea.value);
         this.showNow = this.bool("Aktuellen Block zeigen", true);
         this.cNow = this.color("Farbe aktueller Block", -892868).when(() -> this.showNow.value);
         this.progress = this.bool("Fortschritt anzeigen", true);
      }

      private void corner(boolean var1) {
         if (mc.player != null && mc.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK) {
            if (var1) {
               this.a = var2.getBlockPos();
            } else {
               this.b = var2.getBlockPos();
            }

            Notify.good(this.name, Lang.f(var1 ? "Ecke 1: %s" : "Ecke 2: %s", var2.getBlockPos().toShortString()));
         } else {
            Notify.warn(this.name, "Schau zuerst einen Block an");
         }
      }

      @Override
      public void onEnable() {
         this.now = null;
         this.still = 0;
         this.total = 0;
         if (this.mode.is(1)) {
            BlockPos var1 = mc.player.blockPosition();
            int var2 = this.width.i() / 2;
            int var3 = this.depth.i() / 2;
            this.a = var1.offset(-var2, -this.down.i(), -var3);
            this.b = var1.offset(this.width.i() - 1 - var2, this.height.i(), this.depth.i() - 1 - var3);
         }
      }

      @Override
      public void onDisable() {
         this.now = null;
         mc.options.keyUp.setDown(false);
         mc.gameMode.stopDestroyBlock();
      }

      @Override
      public String info() {
         return this.total == 0 ? "" : Math.round(100.0F * (this.total - this.left) / this.total) + "%";
      }

      private AABB box() {
         return this.a != null && this.b != null
            ? new AABB(
               Math.min(this.a.getX(), this.b.getX()),
               Math.min(this.a.getY(), this.b.getY()),
               Math.min(this.a.getZ(), this.b.getZ()),
               Math.max(this.a.getX(), this.b.getX()) + 1,
               Math.max(this.a.getY(), this.b.getY()) + 1,
               Math.max(this.a.getZ(), this.b.getZ()) + 1
            )
            : null;
      }

      private boolean ok(BlockPos var1) {
         BlockState var2 = Act.state(var1);
         if (!var2.isAir()
            && (var2.getFluidState().isEmpty() || !var2.canBeReplaced())
            && (!(var2.getDestroySpeed(mc.level, var1) < 0.0F) || mc.player.isCreative())
            && !this.keep.has(var2.getBlock())
            && (this.only.ids.isEmpty() || this.only.has(var2.getBlock()))) {
            if (this.floor.value && var1.equals(mc.player.blockPosition().below())) {
               return false;
            }

            if (this.fluids.value) {
               for (Direction var6 : Direction.values()) {
                  if (!Act.state(var1.relative(var6)).getFluidState().isEmpty()) {
                     return false;
                  }
               }
            }

            return true;
         } else {
            return false;
         }
      }

      private static int count(AABB var0) {
         return (int)(var0.getXsize() * var0.getYsize() * var0.getZsize());
      }

      @Override
      public void onTick() {
         boolean var1 = this.k1.down();
         boolean var2 = this.k2.down();
         if (var1 && !this.w1) {
            this.corner(true);
         }

         if (var2 && !this.w2) {
            this.corner(false);
         }

         this.w1 = var1;
         this.w2 = var2;
         AABB var3 = this.box();
         if (var3 != null && mc.gui.screen() == null && count(var3) <= 300000) {
            BlockPos var4 = null;
            double var5 = 1.0E18;
            double var7 = 1.0E18;
            int var9 = 0;
            BlockPos var10 = null;
            Vec3 var11 = mc.player.getEyePosition();

            for (BlockPos var13 : BlockPos.betweenClosed(
               (int)var3.minX, (int)var3.minY, (int)var3.minZ, (int)var3.maxX - 1, (int)var3.maxY - 1, (int)var3.maxZ - 1
            )) {
               if (this.ok(var13)) {
                  var9++;
                  double var14 = Vec3.atCenterOf(var13).distanceToSqr(var11);
                  double var16 = var14 + (this.order.is(0) ? (var3.maxY - var13.getY()) * 1000.0 : 0.0);
                  if (var14 <= this.range.get() * this.range.get()) {
                     if (var16 < var5) {
                        var5 = var16;
                        var10 = var13.immutable();
                     }
                  } else if (var16 < var7) {
                     var7 = var16;
                     var4 = var13.immutable();
                  }
               }
            }

            this.left = var9;
            this.total = Math.max(this.total, var9);
            if (var9 == 0) {
               if (this.off.value && this.total > 0) {
                  Notify.good(this.name, "Der Bereich ist leer");
                  this.set(false, false);
               }
            } else if (var10 == null) {
               this.now = null;
               if (this.walk.value) {
                  this.go(var4);
               }
            } else {
               if (this.walk.value) {
                  mc.options.keyUp.setDown(false);
               }

               this.still = 0;

               for (int var18 = 0; var18 < this.perTick.i(); var18++) {
                  if (this.now == null || !this.ok(this.now) || Vec3.atCenterOf(this.now).distanceTo(var11) > this.range.get()) {
                     this.now = var18 == 0 ? var10 : this.nearest(var3, var11);
                  }

                  if (this.now == null) {
                     return;
                  }

                  if (this.tool.value) {
                     pick(Act.state(this.now));
                  }

                  Vec3 var19 = Vec3.atCenterOf(this.now);
                  if (this.rotate.value) {
                     Rot.look(() -> var19, this.speed.get(), 0.0, 6);
                     if (Rot.angleTo(var19) > 12.0) {
                        return;
                     }
                  }

                  mc.gameMode.continueDestroyBlock(this.now, Direction.getApproximateNearest(var11.subtract(var19)));
                  mc.player.swing(InteractionHand.MAIN_HAND);
                  if (!Act.state(this.now).isAir()) {
                     return;
                  }
               }
            }
         }
      }

      private static void pick(BlockState var0) {
         int var1 = World.AutoTool.best(var0);
         if (var1 >= 0) {
            Inv.select(var1);
         }
      }

      private BlockPos nearest(AABB var1, Vec3 var2) {
         int var3 = (int)Math.ceil(this.range.get());
         BlockPos var4 = BlockPos.containing(var2);
         BlockPos var5 = null;
         double var6 = 1.0E18;

         for (BlockPos var9 : BlockPos.betweenClosed(var4.offset(-var3, -var3, -var3), var4.offset(var3, var3, var3))) {
            if (var1.contains(Vec3.atCenterOf(var9)) && this.ok(var9)) {
               double var10 = Vec3.atCenterOf(var9).distanceToSqr(var2);
               double var12 = var10 + (this.order.is(0) ? (var1.maxY - var9.getY()) * 1000.0 : 0.0);
               if (var10 <= this.range.get() * this.range.get() && var12 < var6) {
                  var6 = var12;
                  var5 = var9.immutable();
               }
            }
         }

         return var5;
      }

      private void go(BlockPos var1) {
         if (var1 != null) {
            Vec3 var2 = Vec3.atCenterOf(var1);
            Vec3 var3 = mc.player.position();
            Rot.look(() -> new Vec3(var2.x, mc.player.getEyeY(), var2.z), Math.min(600.0, this.speed.get()), 0.4, 6);
            mc.options.keyUp.setDown(Rot.angleTo(new Vec3(var2.x, mc.player.getEyeY(), var2.z)) < 30.0);
            if (mc.player.horizontalCollision && mc.player.onGround()) {
               mc.player.jumpFromGround();
            }

            if (var3.distanceTo(this.lastPos) < 0.05) {
               if (++this.still > this.stuck.get() * 20.0) {
                  Notify.warn(this.name, "Ich komme nicht weiter");
                  this.set(false, false);
               }
            } else {
               this.still = 0;
            }

            this.lastPos = var3;
         }
      }

      @Override
      public void onWorldDraw(Draw var1) {
         AABB var2 = this.box();
         if (this.showArea.value) {
            if (var2 != null) {
               var1.box3d(var2.inflate(0.01), 1.6F, this.cArea.get(), Draw.fade(this.cArea.get(), 0.05F));
            } else if (this.a != null || this.b != null) {
               var1.box3d(new AABB(this.a == null ? this.b : this.a).inflate(0.01), 1.6F, this.cArea.get(), Draw.fade(this.cArea.get(), 0.2F));
            }
         }

         if (this.showNow.value && this.now != null) {
            var1.box3d(new AABB(this.now).inflate(0.005), 1.5F, this.cNow.get(), Draw.fade(this.cNow.get(), 0.2F));
         }

         if (this.progress.value && var2 != null && this.total > 0) {
            float[] var3 = var1.project(var2.getCenter());
            if (var3 != null) {
               var1.shadow(Lang.f("%s Blöcke übrig", this.left), var3[0], var3[1], Draw.Font.NAME, Theme.head(), 0.5F);
            }
         }
      }
   }

   public static class AutoBreed extends Module {
      private final Setting.Num range;
      private final Setting.Num delay;
      private final Setting.Listing only;
      private final Map<Integer, Long> fed = new HashMap<>();
      private int timer;

      public AutoBreed() {
         super("Auto Zucht", Category.WORLD, false, "Füttert Tiere in der Nähe, damit sie sich vermehren.");
         this.range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.5, "Blöcke");
         this.delay = this.num("Pause", 4.0, 0.0, 40.0, 1.0, "Ticks");
         this.only = this.list("Nur diese Tiere (leer = alle)", Setting.Kind.ENTITY);
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else {
            long var1 = System.currentTimeMillis();
            this.fed.values().removeIf(var2 -> var1 - var2 > 310000L);

            for (Entity var4 : mc.level.entitiesForRendering()) {
               if (var4 instanceof Animal var5
                  && !var5.isBaby()
                  && !this.fed.containsKey(var4.getId())
                  && !(Act.distance(var4) > this.range.get())
                  && (this.only.ids.isEmpty() || this.only.has(var4.getType()))) {
                  int var6 = Inv.hotbar(var5::isFood);
                  int var7 = Inv.selected();
                  if (var6 >= 0) {
                     Inv.select(var6);
                     Act.interact(var4, InteractionHand.MAIN_HAND);
                     Inv.select(var7);
                     this.fed.put(var4.getId(), var1);
                     this.timer = this.delay.i();
                     return;
                  }
               }
            }
         }
      }
   }

   public static class AutoFarm extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.5, "Blöcke");
      private final Setting.Num perTick;
      private final Setting.Num delay;
      private final Setting.Num speed;
      private final Setting.Bool wheat;
      private final Setting.Bool wart;
      private final Setting.Bool cocoa;
      private final Setting.Bool cane;
      private final Setting.Bool melon;
      private final Setting.Bool berry;
      private final Setting.Bool replant;
      private final Setting.Bool meal;
      private final Setting.Bool rotate;
      private final Setting.Bool inventory;
      private int timer;

      public AutoFarm() {
         super("Auto Farm", Category.WORLD, false, "Erntet reife Felder und pflanzt sofort neu.");
         this.header("Welche Pflanzen");
         this.wheat = this.bool("Weizen, Karotten, Kartoffeln, Rote Bete", true);
         this.wart = this.bool("Netherwarzen", true);
         this.cocoa = this.bool("Kakao", true);
         this.cane = this.bool("Zuckerrohr, Kaktus, Bambus", true);
         this.melon = this.bool("Melonen und Kürbisse", true);
         this.berry = this.bool("Süßbeeren", true);
         this.header("Ablauf");
         this.replant = this.bool("Neu pflanzen", true);
         this.meal = this.bool("Knochenmehl benutzen", false);
         this.inventory = this.bool("Samen aus dem Inventar nachlegen", true);
         this.perTick = this.num("Aktionen pro Tick", 1.0, 1.0, 10.0, 1.0, "").lv(3.0, 10.0);
         this.delay = this.num("Pause", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.rotate = this.bool("Kamera drehen", false);
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").when(() -> this.rotate.value);
      }

      private boolean ripe(BlockPos var1, BlockState var2) {
         Block var3 = var2.getBlock();
         if (var3 instanceof CropBlock var4) {
            return this.wheat.value && var4.isMaxAge(var2);
         } else if (var3 instanceof NetherWartBlock) {
            return this.wart.value && var2.getValue(NetherWartBlock.AGE) >= 3;
         } else if (var3 instanceof CocoaBlock) {
            return this.cocoa.value && var2.getValue(CocoaBlock.AGE) >= 2;
         } else {
            return var3 != Blocks.MELON && var3 != Blocks.PUMPKIN
               ? this.cane.value
                  && (var3 == Blocks.SUGAR_CANE || var3 == Blocks.CACTUS || var3 == Blocks.BAMBOO)
                  && Act.state(var1.below()).getBlock() == var3
                  && Act.state(var1.below(2)).getBlock() != var3
               : this.melon.value;
         }
      }

      private int seed(BlockPos var1) {
         BlockState var2 = Act.state(var1);
         BlockState var3 = Act.state(var1.above());
         if (!var3.isAir()) {
            return -1;
         }

         Predicate<ItemStack> var4 = var2.getBlock() instanceof FarmlandBlock
            ? var0 -> var0.is(Items.WHEAT_SEEDS) || var0.is(Items.CARROT) || var0.is(Items.POTATO) || var0.is(Items.BEETROOT_SEEDS)
            : (var2.is(Blocks.SOUL_SAND) ? var0 -> var0.is(Items.NETHER_WART) : null);
         if (var4 == null) {
            return -1;
         }

         int var5 = Inv.hotbar(var4);
         if (var5 < 0 && this.inventory.value && Inv.ownInventory()) {
            for (int var6 = 9; var6 < 36; var6++) {
               if (var4.test(Inv.get(var6))) {
                  Inv.toHotbar(var6, 8);
                  return 8;
               }
            }
         }

         return var5;
      }

      private boolean look(Vec3 var1) {
         if (!this.rotate.value) {
            return true;
         }

         Rot.look(() -> var1, this.speed.get(), 0.0, 6);
         return Rot.angleTo(var1) < 12.0;
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (mc.gui.screen() == null) {
            int var1 = (int)Math.ceil(this.range.get());
            int var2 = 0;
            int var3 = Inv.selected();
            BlockPos var4 = BlockPos.containing(mc.player.getEyePosition());

            for (BlockPos var6 : BlockPos.withinManhattan(var4, var1, var1, var1)) {
               BlockPos var7 = var6.immutable();
               if (!(Vec3.atCenterOf(var7).distanceTo(mc.player.getEyePosition()) > this.range.get())) {
                  BlockState var8 = Act.state(var7);
                  if (!var8.isAir()) {
                     boolean var9 = false;
                     if (this.ripe(var7, var8)) {
                        if (!this.look(Vec3.atCenterOf(var7))) {
                           return;
                        }

                        mc.gameMode.continueDestroyBlock(var7, Direction.UP);
                        mc.player.swing(InteractionHand.MAIN_HAND);
                        var9 = true;
                     } else if (this.berry.value && var8.getBlock() instanceof SweetBerryBushBlock && var8.getValue(SweetBerryBushBlock.AGE) >= 2) {
                        if (!this.look(Vec3.atCenterOf(var7))) {
                           return;
                        }

                        var9 = Act.use(new BlockHitResult(Vec3.atCenterOf(var7), Direction.UP, var7, false), InteractionHand.MAIN_HAND);
                     } else if (this.replant.value && (var8.getBlock() instanceof FarmlandBlock || var8.is(Blocks.SOUL_SAND))) {
                        int var13 = this.seed(var7);
                        if (var13 >= 0) {
                           if (!this.look(Act.top(var7).getLocation())) {
                              return;
                           }

                           Inv.select(var13);
                           var9 = Act.use(Act.top(var7), InteractionHand.MAIN_HAND);
                        }
                     } else if (this.meal.value && var8.getBlock() instanceof CropBlock var10 && !var10.isMaxAge(var8)) {
                        int var12 = Inv.hotbar(Items.BONE_MEAL);
                        if (var12 >= 0) {
                           if (!this.look(Vec3.atCenterOf(var7))) {
                              return;
                           }

                           Inv.select(var12);
                           var9 = Act.use(new BlockHitResult(Vec3.atCenterOf(var7), Direction.UP, var7, false), InteractionHand.MAIN_HAND);
                        }
                     }

                     if (var9) {
                        if (++var2 >= this.perTick.i()) {
                           break;
                        }
                     }
                  }
               }
            }

            Inv.select(var3);
            if (var2 > 0) {
               this.timer = this.delay.i();
            }
         }
      }
   }

   public static class AutoShear extends Module {
      private final Setting.Num range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.5, "Blöcke");
      private final Setting.Num delay = this.num("Pause", 4.0, 0.0, 40.0, 1.0, "Ticks");
      private int timer;

      public AutoShear() {
         super("Auto Schere", Category.WORLD, false, "Schert Schafe in der Nähe.");
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else {
            for (Entity var2 : mc.level.entitiesForRendering()) {
               if (var2 instanceof Sheep var3 && !var3.isBaby() && !var3.isSheared() && !(Act.distance(var2) > this.range.get())) {
                  int var4 = Inv.hotbar(Items.SHEARS);
                  int var5 = Inv.selected();
                  if (var4 < 0) {
                     return;
                  }

                  Inv.select(var4);
                  Act.interact(var2, InteractionHand.MAIN_HAND);
                  Inv.select(var5);
                  this.timer = this.delay.i();
                  return;
               }
            }
         }
      }
   }

   public static class AutoTorch extends Module {
      private final Setting.Num light = this.num("Wenn das Licht höchstens so hell ist", 0.0, 0.0, 14.0, 1.0, "");
      private final Setting.Num pause;
      private final Setting.Bool still;
      private final Setting.Listing items = this.list("Womit", Setting.Kind.ITEM, "minecraft:torch", "minecraft:soul_torch", "minecraft:lantern");
      private int timer;

      public AutoTorch() {
         super("Auto Fackel", Category.WORLD, false, "Setzt Fackeln, wo es zu dunkel ist.");
         this.pause = this.num("Pause", 10.0, 0.0, 100.0, 1.0, "Ticks");
         this.still = this.bool("Nur am Boden", true);
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (mc.gui.screen() == null && (!this.still.value || mc.player.onGround())) {
            BlockPos var1 = mc.player.blockPosition();
            if (Act.state(var1).isAir()
               && !(mc.level.getBrightness(LightLayer.BLOCK, var1) > this.light.get())
               && Act.state(var1.below()).isFaceSturdy(mc.level, var1.below(), Direction.UP)) {
               int var2 = Inv.hotbar(var1x -> !var1x.isEmpty() && this.items.has(var1x.getItem()));
               int var3 = Inv.selected();
               if (var2 >= 0) {
                  Inv.select(var2);
                  Act.use(Act.top(var1.below()), InteractionHand.MAIN_HAND);
                  Inv.select(var3);
                  this.timer = this.pause.i();
               }
            }
         }
      }
   }

   public static class LiquidFill extends Module {
      private final Setting.Num range;
      private final Setting.Num perTick;
      private final Setting.Bool lava = this.bool("Lava", true);
      private final Setting.Bool water = this.bool("Wasser", false);
      private final Setting.Bool source = this.bool("Nur Quellen", true);
      private final Setting.Listing blocks = this.list(
         "Womit füllen",
         Setting.Kind.BLOCK,
         "minecraft:cobblestone",
         "minecraft:netherrack",
         "minecraft:dirt",
         "minecraft:stone",
         "minecraft:cobbled_deepslate"
      );

      public LiquidFill() {
         super("Lava zumachen", Category.WORLD, false, "Füllt Lava und Wasser in der Nähe mit Blöcken auf.");
         this.range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.5, "Blöcke");
         this.perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 8.0, 1.0, "");
      }

      @Override
      public void onTick() {
         int var1 = Inv.hotbar(var1x -> var1x.getItem() instanceof BlockItem var2x && this.blocks.has(var2x.getBlock()));
         int var2 = Inv.selected();
         int var3 = 0;
         int var4 = (int)Math.ceil(this.range.get());
         if (var1 >= 0 && mc.gui.screen() == null) {
            for (BlockPos var6 : BlockPos.withinManhattan(BlockPos.containing(mc.player.getEyePosition()), var4, var4, var4)) {
               FluidState var7 = Act.state(var6).getFluidState();
               if (!var7.isEmpty()
                  && (!this.source.value || var7.isSource())
                  && Act.state(var6).canBeReplaced()
                  && !(Vec3.atCenterOf(var6).distanceTo(mc.player.getEyePosition()) > this.range.get())
                  && (var7.is(FluidTags.LAVA) ? this.lava.value : this.water.value)) {
                  BlockHitResult var8 = Act.placeHit(var6.immutable());
                  if (var8 != null && Act.free(var6)) {
                     Inv.select(var1);
                     if (Act.use(var8, InteractionHand.MAIN_HAND)) {
                        if (++var3 >= this.perTick.i()) {
                           break;
                        }
                     }
                  }
               }
            }

            Inv.select(var2);
         }
      }
   }

   public static class LitematicaPlacer extends Module {
      private final Setting.Num range;
      private final Setting.Num perTick;
      private final Setting.Num delay;
      private final Setting.Num speed;
      private final Setting.Num slot;
      private final Setting.Bool layer;
      private final Setting.Bool rotate;
      private final Setting.Bool click;
      private final Setting.Bool inventory;
      private final Setting.Bool wrong;
      private final Setting.Bool air;
      private final Setting.Bool creative;
      private final Setting.Bool ghost;
      private final Setting.Bool count;
      private final Setting.Mode order;
      private final Setting.Listing skip;
      private final Setting.Color color;
      private final Setting.Color bad;
      private int timer;
      private int missing;
      private BlockPos next;
      private final Map<BlockPos, Long> tried = new HashMap<>();
      private final List<BlockPos> errors = new ArrayList<>();
      private long told;
      private boolean sneaking;

      public LitematicaPlacer() {
         super(
            "Litematica Placer",
            Category.WORLD,
            false,
            "Baut die geladene Schematic nach, mit richtig gedrehten Kolben, Treppen und Stufen. Braucht die Mod Litematica."
         );
         this.range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").lv(4.5, 6.0);
         this.perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 10.0, 1.0, "").lv(2.0, 8.0);
         this.delay = this.num("Pause", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.order = this.mode("Reihenfolge", 0, "Von unten nach oben", "Nächster zuerst", "Von oben nach unten");
         this.layer = this.bool("Nur die sichtbare Ebene von Litematica", true);
         this.header("Richtig drehen");
         this.rotate = this.bool("Kolben, Beobachter, Treppen und andere richtig drehen", true).tip("Aus = setzt auch falsch gedreht");
         this.speed = this.num("Dreh-Tempo", 900.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1400.0, 1800.0).when(() -> this.rotate.value);
         this.click = this.bool("Verstärker, Komparatoren, Türen danach einstellen", true);
         this.header("Material");
         this.inventory = this.bool("Items aus dem Inventar holen", true);
         this.slot = this.num("Dafür diesen Hotbar-Platz benutzen", 9.0, 1.0, 9.0, 1.0, "").when(() -> this.inventory.value);
         this.creative = this.bool("Im Kreativmodus Items selbst nehmen", true);
         this.skip = this.list("Diese Blöcke auslassen", Setting.Kind.BLOCK, "minecraft:water", "minecraft:lava");
         this.header("Anzeige");
         this.ghost = this.bool("Nächsten Block anzeigen", true);
         this.color = this.color("Farbe nächster Block", -1458590).when(() -> this.ghost.value);
         this.wrong = this.bool("Falsche Blöcke markieren", true);
         this.bad = this.color("Farbe falsche Blöcke", -892868).when(() -> this.wrong.value);
         this.air = this.bool("Auch Blöcke markieren, die zu viel sind", false).when(() -> this.wrong.value);
         this.count = this.bool("Melden, wenn Material fehlt", true);
      }

      @Override
      public String info() {
         return this.missing > 0 ? Lang.f("%s übrig", this.missing) : "";
      }

      @Override
      public void onEnable() {
         if (!LitematicaLink.installed()) {
            Notify.warn(this.name, "Litematica ist nicht installiert");
            this.set(false, false);
         }
      }

      @Override
      public void onDisable() {
         this.sneak(false);
         this.next = null;
         this.errors.clear();
         this.tried.clear();
      }

      private void sneak(boolean var1) {
         if (var1 || this.sneaking) {
            mc.options.keyShift.setDown(var1);
         }

         this.sneaking = var1;
      }

      private int find(Item var1) {
         int var2 = Inv.hotbar(var1);
         if (var2 >= 0) {
            return var2;
         }

         int var3 = this.slot.i() - 1;
         if (mc.player.isCreative() && this.creative.value) {
            mc.gameMode.handleCreativeModeItemAdd(new ItemStack(var1), 36 + var3);
            mc.player.getInventory().setItem(var3, new ItemStack(var1));
            return var3;
         }

         if (this.inventory.value && Inv.ownInventory()) {
            for (int var4 = 9; var4 < 36; var4++) {
               if (Inv.get(var4).is(var1)) {
                  Inv.toHotbar(var4, var3);
                  return var3;
               }
            }
         }

         return -1;
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (mc.gui.screen() == null && Pvp.busy <= 0) {
            Level var1 = LitematicaLink.world();
            if (var1 != null) {
               int var2 = (int)Math.ceil(this.range.get());
               BlockPos var3 = BlockPos.containing(mc.player.getEyePosition());
               ArrayList<BlockPos> var4 = new ArrayList<>();
               this.errors.clear();

               for (BlockPos var6 : BlockPos.betweenClosed(var3.offset(-var2, -var2, -var2), var3.offset(var2, var2, var2))) {
                  if (!(Vec3.atCenterOf(var6).distanceTo(mc.player.getEyePosition()) > this.range.get() + 0.5)
                     && (!this.layer.value || LitematicaLink.inLayer(var6))) {
                     BlockState var7 = var1.getBlockState(var6);
                     BlockState var8 = Act.state(var6);
                     if (var7.isAir()) {
                        if (this.air.value && this.wrong.value && !var8.isAir() && var1.hasChunk(var6.getX() >> 4, var6.getZ() >> 4)) {
                           this.errors.add(var6.immutable());
                        }
                     } else if (!Placement.done(var8, var7) && !this.skip.has(var7.getBlock())) {
                        boolean var9 = var8.getBlock() == var7.getBlock();
                        if (!var8.canBeReplaced() && !var9) {
                           if (this.wrong.value) {
                              this.errors.add(var6.immutable());
                           }
                        } else if (!Placement.secondHalf(var7)) {
                           var4.add(var6.immutable());
                        }
                     }
                  }
               }

               this.missing = var4.size();
               Vec3 var19 = mc.player.getEyePosition();
               Comparator<BlockPos> var20 = Comparator.comparingDouble(var1x -> Vec3.atCenterOf(var1x).distanceToSqr(var19));
               var4.sort(
                  this.order.is(1) ? var20 : Comparator.<BlockPos>comparingInt(var1x -> this.order.is(0) ? var1x.getY() : -var1x.getY()).thenComparing(var20)
               );
               long var21 = System.currentTimeMillis();
               this.tried.values().removeIf(var2x -> var21 - var2x > 900L);
               int var22 = 0;
               this.next = null;

               for (BlockPos var11 : var4) {
                  if (!this.tried.containsKey(var11)) {
                     BlockState var12 = var1.getBlockState(var11);
                     BlockState var13 = Act.state(var11);
                     if (this.click.value && Placement.needsClick(var13, var12)) {
                        this.sneak(false);
                        if (mc.player.isShiftKeyDown()) {
                           return;
                        }

                        Act.use(new BlockHitResult(Vec3.atCenterOf(var11), Direction.UP, var11, false), InteractionHand.MAIN_HAND);
                        this.timer = Math.max(1, this.delay.i());
                        return;
                     }

                     if (var13.getBlock() != var12.getBlock() || !Placement.needsClick(var13, var12)) {
                        Item var14 = var12.getBlock().asItem();
                        if (var14 != Items.AIR && (Act.free(var11) || var12.getCollisionShape(mc.level, var11).isEmpty())) {
                           int var15 = this.find(var14);
                           if (var15 < 0) {
                              if (this.count.value && var21 - this.told > 6000L) {
                                 this.told = var21;
                                 Notify.warn(this.name, Lang.f("%s fehlt", var14.getDefaultInstance().getHoverName().getString()));
                              }
                           } else {
                              Placement.Plan var16 = Placement.find(var11, var12, Inv.get(var15), this.range.get() + 0.5);
                              if (var16 == null) {
                                 if (this.rotate.value) {
                                    continue;
                                 }

                                 BlockHitResult var17 = Act.placeHit(var11);
                                 if (var17 == null) {
                                    continue;
                                 }

                                 var16 = new Placement.Plan(var17, 0.0F, 0.0F, false, false);
                              }

                              this.next = var11;
                              if (var16.sneak() != this.sneaking) {
                                 this.sneak(var16.sneak());
                                 return;
                              }

                              if (this.rotate.value && var16.turn()) {
                                 float var23 = var16.yaw();
                                 float var18 = var16.pitch();
                                 Rot.look(() -> Rot.far(var23, var18), this.speed.get(), 0.0, 22);
                                 if (Math.abs(Mth.wrapDegrees(mc.player.getYRot() - var23)) > 2.0F || Math.abs(mc.player.getXRot() - var18) > 2.0F) {
                                    return;
                                 }
                              }

                              if (this.rotate.value) {
                                 mc.getConnection()
                                    .send(
                                       new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(
                                          mc.player.getYRot(), mc.player.getXRot(), mc.player.onGround(), mc.player.horizontalCollision
                                       )
                                    );
                              }

                              int var24 = Inv.selected();
                              Inv.select(var15);
                              boolean var25 = Act.use(var16.hit(), InteractionHand.MAIN_HAND);
                              Inv.select(var24);
                              this.tried.put(var11, var21);
                              if (var25 && ++var22 >= this.perTick.i()) {
                                 break;
                              }
                           }
                        }
                     }
                  }
               }

               if (this.next == null) {
                  this.sneak(false);
               }

               if (var22 > 0) {
                  this.timer = this.delay.i();
               }

               return;
            }

            this.next = null;
         }
      }

      @Override
      public void onWorldDraw(Draw var1) {
         if (this.ghost.value && this.next != null) {
            var1.box3d(new AABB(this.next), 1.5F, this.color.get(), Draw.fade(this.color.get(), 0.18F));
         }

         if (this.wrong.value) {
            for (BlockPos var3 : this.errors) {
               var1.box3d(new AABB(var3).inflate(0.003), 1.2F, this.bad.get(), Draw.fade(this.bad.get(), 0.14F));
            }
         }
      }
   }
}
