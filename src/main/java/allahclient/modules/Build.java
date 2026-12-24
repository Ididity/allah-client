package allahclient.modules;

import allahclient.util.Human;
import allahclient.util.Press;
import allahclient.util.Compat;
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
import allahclient.util.Path;
import allahclient.util.Placement;
import allahclient.util.Rot;
import allahclient.util.Walker;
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
      private static final int MOST = 4000000;
      private final Setting.Mode mode;
      private final Setting.Key k1;
      private final Setting.Key k2;
      private final Setting.Num width;
      private final Setting.Num depth;
      private final Setting.Num height;
      private final Setting.Num down;
      private final Setting.Mode order;
      private final Setting.Bool walk;
      private final Setting.Bool floor;
      private final Setting.Bool fluids;
      private final Setting.Bool off;
      private final Setting.Listing keep;
      private final Setting.Listing only;
      private final Setting.Num range;
      private final Setting.Num perTick;
      private final Setting.Bool rotate;
      private final Setting.Num speed;
      private final Setting.Bool tool;
      private final Setting.Bool showArea;
      private final Setting.Color cArea;
      private final Setting.Bool showNow;
      private final Setting.Color cNow;
      private final Setting.Bool progress;
      private final Walker walker = new Walker();
      private final Map<BlockPos, Long> skip = new HashMap<>();
      private List<BlockPos> next = new ArrayList<>();
      private List<BlockPos> open = List.of();
      private BlockPos a;
      private BlockPos b;
      private BlockPos now;
      private boolean w1;
      private boolean w2;
      private int at;
      private int seen;
      private int top;
      /** Die oberste Schicht, in der noch etwas ist. */
      private int high;
      private int left;
      /** So viele Blöcke bleiben wegen Wasser oder Lava daneben stehen. */
      private int leave;
      private int spared;
      private int total;
      private boolean ready;
      private int stuck;
      private int idle;

      public AreaMiner() {
         super("Area Miner", Category.WORLD, false, "Baut einen ganzen Bereich Block für Block ab.");
         this.words = "Baritone Bereich Abbauen Graben";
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
         this.walk = this.bool("Von alleine zum nächsten Block laufen", true);
         this.floor = this.bool("Boden unter mir stehen lassen", true).tip("Baut den Block, auf dem du stehst, erst ab, wenn du daneben stehst");
         this.fluids = this.bool("Blöcke neben Lava und Wasser auslassen", true);
         this.off = this.bool("Ausschalten, wenn alles fertig ist", true);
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
         this.header("Genauer");
         this.range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5).more();
         this.perTick = this.num("Sofort-Blöcke pro Tick", 2.0, 1.0, 20.0, 1.0, "").<Setting.Num>lv(4.0, 12.0).more();
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).<Setting.Bool>lv(1.0, 0.0).more();
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").<Setting.Num>lv(1300.0, 1800.0).<Setting.Num>more().when(() -> this.rotate.value);
         this.tool = this.bool("Bestes Werkzeug nehmen", true).more();
         this.header("Anzeige");
         this.showArea = this.bool("Bereich zeigen", true);
         this.cArea = this.color("Farbe Bereich", -1855413).when(() -> this.showArea.value);
         this.showNow = this.bool("Aktuellen Block zeigen", true);
         this.cNow = this.color("Farbe aktueller Block", -892868).when(() -> this.showNow.value);
         this.progress = this.bool("Fortschritt anzeigen", true);
      }

      private void corner(boolean first) {
         if (mc.player != null && mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK) {
            if (first) {
               this.a = h.getBlockPos();
            } else {
               this.b = h.getBlockPos();
            }

            this.fresh();
            Notify.good(this.name, Lang.f(first ? "Ecke 1: %s" : "Ecke 2: %s", h.getBlockPos().toShortString()));
         } else {
            Notify.warn(this.name, "Schau zuerst einen Block an");
         }
      }

      /** Für Tests: der Bereich ohne Anschauen. */
      public void area(BlockPos a, BlockPos b) {
         this.a = a;
         this.b = b;
         this.fresh();
      }

      private void fresh() {
         this.next = new ArrayList<>();
         this.open = List.of();
         this.skip.clear();
         this.at = this.seen = this.left = this.total = this.stuck = 0;
         this.ready = false;
         this.now = null;
      }

      @Override
      public void onEnable() {
         if (this.mode.is(1)) {
            BlockPos p = mc.player.blockPosition();
            int w = this.width.i() / 2, d = this.depth.i() / 2;
            this.a = p.offset(-w, -this.down.i(), -d);
            this.b = p.offset(this.width.i() - 1 - w, this.height.i(), this.depth.i() - 1 - d);
         }

         this.fresh();
      }

      @Override
      public void onDisable() {
         this.now = null;
         this.walker.stop();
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

      /** Soll der Block weg? */
      private boolean ok(BlockPos p) {
         return this.wanted(p) && !this.damp(p);
      }

      private boolean wanted(BlockPos p) {
         BlockState s = Act.state(p);
         if (s.isAir()
            || !s.getFluidState().isEmpty() && s.canBeReplaced()
            || s.getDestroySpeed(mc.level, p) < 0.0F && !mc.player.isCreative()
            || this.keep.has(s.getBlock())
            || !this.only.ids.isEmpty() && !this.only.has(s.getBlock())) {
            return false;
         }

         return true;
      }

      /** Liegt Wasser oder Lava daneben? Dann bleibt er stehen, sonst läuft alles voll. */
      private boolean damp(BlockPos p) {
         if (this.fluids.value) {
            for (Direction d : Direction.values()) {
               if (!Act.state(p.relative(d)).getFluidState().isEmpty()) {
                  return true;
               }
            }
         }

         return false;
      }

      private boolean under(BlockPos p) {
         return this.floor.value && p.equals(Walker.feet().below());
      }

      private static int count(AABB b) {
         double n = b.getXsize() * b.getYsize() * b.getZsize();
         return n > MOST ? MOST + 1 : (int)n;
      }

      /** Zählt über mehrere Ticks verteilt, was noch da ist, und merkt sich die nächsten Blöcke der obersten Schicht. */
      private void sweep(AABB box, long nanos) {
         int w = (int)box.getXsize(), d = (int)box.getZsize(), all = count(box);
         long end = System.nanoTime() + nanos;
         BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

         while (this.at < all) {
            int i = this.at++;
            p.set((int)box.minX + i % w, (int)box.maxY - 1 - i / (w * d), (int)box.minZ + i / w % d);
            boolean any = this.wanted(p);
            if (any && this.damp(p)) {
               this.leave++;
            } else if (any) {
               if (this.seen++ == 0) {
                  this.top = p.getY();
               }

               if (this.next.size() < 4096 && (this.order.is(1) || p.getY() > this.top - 3)) {
                  this.next.add(p.immutable());
               }
            }

            if ((i & 63) == 0 && System.nanoTime() > end) {
               return;
            }
         }

         Vec3 e = mc.player.getEyePosition();
         this.next.sort(Comparator.comparingDouble(q -> Vec3.atCenterOf(q).distanceToSqr(e)));
         this.open = this.next;
         this.next = new ArrayList<>();
         this.left = this.seen;
         this.high = this.top;
         this.total = Math.max(this.total, this.seen);
         this.spared = this.leave;
         this.at = this.seen = this.leave = 0;
         this.ready = true;
      }

      @Override
      public void onTick() {
         boolean d1 = this.k1.down(), d2 = this.k2.down();
         if (d1 && !this.w1) {
            this.corner(true);
         }

         if (d2 && !this.w2) {
            this.corner(false);
         }

         this.w1 = d1;
         this.w2 = d2;
         AABB box = this.box();
         if (box == null || mc.gui.screen() != null) {
            this.walker.release();
            return;
         }

         if (count(box) > MOST) {
            Notify.warn(this.name, "Der Bereich ist zu groß");
            this.set(false, true);
            return;
         }

         this.sweep(box, 1000000L);
         if (!this.ready) {
            return;
         }

         if (this.walk.value && this.walker.flee()) {
            this.now = null;
            return;
         }

         if (this.left == 0) {
            this.walker.release();
            if (this.off.value && this.total > 0) {
               Notify.good(this.name, this.spared > 0 ? Lang.f("Fertig, %s Blöcke neben Wasser oder Lava stehen noch", this.spared) : "Der Bereich ist leer");
               this.set(false, false);
            }

            return;
         }

         Vec3 eye = mc.player.getEyePosition();
         BlockPos near = this.nearest(box, eye);
         if (near == null) {
            this.now = null;
            if (this.walk.value) {
               this.go(box);
            }

            return;
         }

         this.walker.release();
         this.stuck = 0;

         for (int n = 0; n < this.perTick.i(); n++) {
            if (this.now == null || !this.ok(this.now) || this.under(this.now) || Vec3.atCenterOf(this.now).distanceTo(eye) > this.range.get()) {
               this.now = n == 0 ? near : this.nearest(box, eye);
            }

            if (this.now == null) {
               return;
            }

            if (this.tool.value) {
               pick(Act.state(this.now));
            }

            Vec3 c = Act.core(this.now);
            if (this.rotate.value) {
               Rot.look(() -> c, this.speed.get(), 0.0, 6);
               if (Rot.angleTo(c) > 12.0) {
                  return;
               }
            }

            mc.gameMode.continueDestroyBlock(this.now, Direction.getApproximateNearest(eye.subtract(c)));
            Compat.punch();
            if (!Act.state(this.now).isAir()) {
               return;
            }
         }
      }

      private static void pick(BlockState s) {
         int t = World.AutoTool.best(s);
         if (t >= 0) {
            Inv.select(t);
         }
      }

      /** Der beste Block, an den ich von hier aus drankomme. */
      private BlockPos nearest(AABB box, Vec3 eye) {
         int r = (int)Math.ceil(this.range.get());
         BlockPos m = BlockPos.containing(eye), best = null;
         double low = 1.0E18;

         for (BlockPos p : BlockPos.betweenClosed(m.offset(-r, -r, -r), m.offset(r, r, r))) {
            // Von oben nach unten: höchstens drei Schichten auf einmal
            if (box.contains(Vec3.atCenterOf(p)) && (this.order.is(1) || !this.walk.value || p.getY() > this.high - 3)) {
               double d = Vec3.atCenterOf(p).distanceToSqr(eye), w = d + (this.order.is(0) ? (box.maxY - p.getY()) * 1000.0 : 0.0);
               if (d <= this.range.get() * this.range.get() && w < low && this.ok(p) && !this.under(p)) {
                  low = w;
                  best = p.immutable();
               }
            }
         }

         return best;
      }

      /** Läuft dorthin, wo es weitergeht. */
      private void go(AABB box) {
         long now = Inv.now();
         this.skip.values().removeIf(t -> t < now);
         List<BlockPos> l = this.open.stream().filter(p -> !this.skip.containsKey(p) && this.ok(p)).limit(48L).toList();
         if (l.isEmpty()) {
            this.walker.release();
            if (!this.skip.isEmpty() && ++this.stuck > 60) {
               Notify.warn(this.name, "Ich komme nicht weiter");
               this.set(false, false);
            }

            return;
         }

         this.walker.dig = true;
         this.walker.turn = Math.min(500.0, this.speed.get());
         this.walker.prio = 6;
         this.walker.keep = s -> this.keep.has(s.getBlock());
         this.walker.only = p -> box.contains(Vec3.atCenterOf(p)) && this.ok(p);
         // Auch wenn ich am Rand vom Feld stehe, muss der Block noch in Reichweite sein
         double r = Math.max(this.range.get() - 0.8, Math.min(this.range.get(), 2.2));
         boolean floor = this.floor.value;
         Walker.State s = this.walker.go(l.get(0).asLong() + l.size() * 31L, new Path.Goal() {
            @Override
            public boolean done(int x, int y, int z) {
               for (BlockPos p : l) {
                  double dx = x - p.getX(), dy = y + 1.12 - p.getY(), dz = z - p.getZ();
                  if (dx * dx + dy * dy + dz * dz <= r * r && !(floor && dx == 0.0 && dz == 0.0 && y == p.getY() + 1)) {
                     return true;
                  }
               }

               return false;
            }

            @Override
            public double left(int x, int y, int z) {
               double best = Double.MAX_VALUE;

               for (BlockPos p : l) {
                  double dx = Math.abs(x - p.getX()), dz = Math.abs(z - p.getZ()), dy = Math.abs(y + 1.12 - p.getY());
                  best = Math.min(best, Math.max(0.0, Math.max(dx, dz) + 0.414 * Math.min(dx, dz) - r) * 3.56 + Math.max(0.0, dy - r) * 1.2);
               }

               return best;
            }
         });
         if (s == Walker.State.STUCK) {
            for (BlockPos p : l) {
               this.skip.put(p, now + 600L);
            }
         } else if (s == Walker.State.WALKS) {
            this.idle = 0;
         } else if (++this.idle > 8) {
            // Angekommen und trotzdem nichts zu tun: erst einmal woanders weiter
            this.idle = 0;
            Vec3 eye = mc.player.getEyePosition();

            for (BlockPos p : l) {
               if (Vec3.atCenterOf(p).distanceTo(eye) < this.range.get() + 1.0) {
                  this.skip.put(p, now + 200L);
               }
            }
         }
      }

      public String wayForTest() {
         return this.walker.text() + " offen " + this.left + " jetzt " + this.now;
      }

      @Override
      public void onWorldDraw(Draw d) {
         AABB box = this.box();
         if (this.showArea.value) {
            if (box != null) {
               d.box3d(box.inflate(0.01), 1.6F, this.cArea.get(), Draw.fade(this.cArea.get(), 0.05F));
            } else if (this.a != null || this.b != null) {
               d.box3d(new AABB(this.a == null ? this.b : this.a).inflate(0.01), 1.6F, this.cArea.get(), Draw.fade(this.cArea.get(), 0.2F));
            }
         }

         if (this.showNow.value && this.now != null) {
            d.box3d(new AABB(this.now).inflate(0.005), 1.5F, this.cNow.get(), Draw.fade(this.cNow.get(), 0.2F));
         }

         if (this.progress.value && box != null && this.total > 0) {
            float[] at = d.project(box.getCenter());
            if (at != null) {
               d.shadow(Lang.f("%s Blöcke übrig", this.left), at[0], at[1], Draw.Font.NAME, Theme.head(), 0.5F);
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
         this.range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.5, "Blöcke").<Setting.Num>van(3.0);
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
                  if (var6 >= 0) {
                     Inv.select(var6);
                     Act.interact(var4, InteractionHand.MAIN_HAND);
                     this.fed.put(var4.getId(), var1);
                     this.timer = Human.around(this.delay.i());
                     return;
                  }
               }
            }
         }
      }
   }

   public static class AutoFarm extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.5, "Blöcke").<Setting.Num>van(4.5);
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
            BlockPos var4 = BlockPos.containing(mc.player.getEyePosition());

            for (BlockPos var6 : BlockPos.withinManhattan(var4, var1, var1, var1)) {
               BlockPos var7 = var6.immutable();
               if (!(Vec3.atCenterOf(var7).distanceTo(mc.player.getEyePosition()) > this.range.get())) {
                  BlockState var8 = Act.state(var7);
                  if (!var8.isAir()) {
                     boolean var9 = false;
                     if (this.ripe(var7, var8)) {
                        if (!this.look(Act.near(var7, 0.0))) {
                           return;
                        }

                        mc.gameMode.continueDestroyBlock(var7, Direction.UP);
                        Compat.punch();
                        var9 = true;
                     } else if (this.berry.value && var8.getBlock() instanceof SweetBerryBushBlock && var8.getValue(SweetBerryBushBlock.AGE) >= 2) {
                        if (!this.look(Act.near(var7, 0.0))) {
                           return;
                        }

                        var9 = Act.use(new BlockHitResult(Act.near(var7, 0.0), Direction.UP, var7, false), InteractionHand.MAIN_HAND);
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
                           if (!this.look(Act.near(var7, 0.0))) {
                              return;
                           }

                           Inv.select(var12);
                           var9 = Act.use(new BlockHitResult(Act.near(var7, 0.0), Direction.UP, var7, false), InteractionHand.MAIN_HAND);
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

            if (var2 > 0) {
               this.timer = Human.around(this.delay.i());
            }
         }
      }
   }

   public static class AutoShear extends Module {
      private final Setting.Num range = this.num("Reichweite", 3.0, 1.0, 6.0, 0.5, "Blöcke").<Setting.Num>van(3.0);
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
                  if (var4 < 0) {
                     return;
                  }

                  Inv.select(var4);
                  Act.interact(var2, InteractionHand.MAIN_HAND);
                  this.timer = Human.around(this.delay.i());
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
               if (var2 >= 0) {
                  Inv.select(var2);
                  Act.use(Act.top(var1.below()), InteractionHand.MAIN_HAND);
                  this.timer = Human.around(this.pause.i());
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
         this.range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.5, "Blöcke").<Setting.Num>van(4.5);
         this.perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 8.0, 1.0, "");
      }

      @Override
      public void onTick() {
         int var1 = Inv.hotbar(var1x -> var1x.getItem() instanceof BlockItem var2x && this.blocks.has(var2x.getBlock()));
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
         this.range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5).lv(4.5, 6.0);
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
            Press.hold(mc.options.keyShift, var1);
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

                              Inv.select(var15);
                              boolean var25 = Act.use(var16.hit(), InteractionHand.MAIN_HAND);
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
                  this.timer = Human.around(this.delay.i());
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
