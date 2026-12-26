package allahclient.modules;

import allahclient.core.Category;
import allahclient.core.Lang;
import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Notify;
import allahclient.core.Setting;
import allahclient.render.Draw;
import allahclient.render.Theme;
import allahclient.util.Human;
import allahclient.util.Act;
import allahclient.util.Builder;
import allahclient.util.Dmg;
import allahclient.util.Inv;
import allahclient.util.Rot;
import allahclient.util.Spear;
import allahclient.util.Spots;
import allahclient.util.Targets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Explosive {
   private Explosive() {
   }

   private static LivingEntity nearest(Targets t, double range) {
      Minecraft mc = Minecraft.getInstance();
      LivingEntity b = null;

      for (Entity e : mc.level.entitiesForRendering()) {
         if (t.ok(e) && e.distanceTo(mc.player) < range) {
            range = e.distanceTo(mc.player);
            b = (LivingEntity)e;
         }
      }

      return b;
   }

   public static class AnchorAura extends Explosive.Aura {
      private final Setting.Num charges;
      private final Setting.Num charge;
      private final Setting.Bool use;

      public AnchorAura() {
         super("Anchor Aura", "Setzt, lädt und sprengt Seelenanker automatisch beim Gegner.", 5.0F);
         this.header("Anker");
         this.charges = this.num("Ladungen", 1.0, 1.0, 4.0, 1.0, "");
         this.charge = this.num("Pause nach jedem Laden", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.use = this.bool("Auch Anker vom Gegner sprengen", true);
      }

      private int trigger() {
         int t = Inv.hotbar(Items.TOTEM_OF_UNDYING);
         return t >= 0 ? t : Inv.hotbar(s -> !s.is(Items.GLOWSTONE) && !(s.getItem() instanceof BlockItem));
      }

      private BlockPos existing() {
         int r = (int)Math.ceil(this.range.get());
         BlockPos eye = BlockPos.containing(mc.player.getEyePosition());

         for (BlockPos p : BlockPos.betweenClosed(eye.offset(-r, -r, -r), eye.offset(r, r, r))) {
            if (Act.state(p).is(Blocks.RESPAWN_ANCHOR)
               && Dmg.explosion(this.target, Vec3.atCenterOf(p), this.power) >= this.minDmg.get()
               && this.good(Vec3.atCenterOf(p))) {
               return p.immutable();
            }
         }

         return null;
      }

      @Override
      protected void step() {
         if (mc.level.dimension() == Level.NETHER) {
            Notify.warn(this.name, "Im Nether explodieren Anker nicht");
            this.set(false, false);
         } else if (this.pos == null) {
            BlockPos e = this.use.value ? this.existing() : null;
            int a = Inv.hotbar(Items.RESPAWN_ANCHOR);
            int g = Inv.hotbar(Items.GLOWSTONE);
            if (g >= 0 && (e != null || a >= 0)) {
               if (e != null) {
                  this.pos = e;
                  this.life = 0;
               } else {
                  BlockPos b = this.best();
                  if (b != null) {
                     BlockHitResult h = Act.placeHit(b);
                     if (h != null && this.aimed(h.getLocation())) {
                        this.hold(a);
                        if (Act.use(h, InteractionHand.MAIN_HAND)) {
                           this.pos = b;
                           this.life = 0;
                           this.timer = this.place.i();
                        } else {
                           this.drop();
                        }
                     }
                  }
               }
            }
         } else {
            BlockState s = Act.state(this.pos);
            if (!s.is(Blocks.RESPAWN_ANCHOR)) {
               if (this.life > 8) {
                  this.drop();
               }
            } else if (this.aimed(this.hit(this.pos).getLocation())) {
               if (s.getValue(RespawnAnchorBlock.CHARGE) < this.charges.i()) {
                  int g = Inv.hotbar(Items.GLOWSTONE);
                  if (g < 0) {
                     this.drop();
                  } else {
                     this.hold(g);
                     Act.use(this.hit(this.pos), InteractionHand.MAIN_HAND);
                     this.timer = s.getValue(RespawnAnchorBlock.CHARGE) + 1 >= this.charges.i() ? Math.max(this.charge.i(), this.boom.i()) : this.charge.i();
                  }
               } else if (this.when.hurts(this.target) && this.good(Vec3.atCenterOf(this.pos))) {
                  int t = this.trigger();
                  if (t < 0) {
                     this.drop();
                  } else {
                     this.hold(t);
                     Act.use(this.hit(this.pos), InteractionHand.MAIN_HAND);
                     this.drop();
                     this.timer = this.place.i();
                  }
               }
            }
         }
      }
   }

   private abstract static class Aura extends Module {
      protected final When when;
      protected final Setting.Num targetRange;
      protected final Setting.Num range;
      protected final Setting.Num place;
      protected final Setting.Num boom;
      protected final Setting.Num minDmg;
      protected final Setting.Num maxSelf;
      protected final Setting.Num speed;
      protected final Setting.Bool rotate;
      protected final Setting.Bool suicide;
      protected final Setting.Bool draw;
      protected final Setting.Bool eat;
      protected final Setting.Color color;
      protected final Targets targets;
      protected final float power;
      protected LivingEntity target;
      protected BlockPos pos;
      protected int timer;
      protected int life;
      protected int old = -1;

      protected Aura(String name, String desc, float power) {
         super(name, Category.CRYSTAL, false, desc);
         this.targets = new Targets(this, false);
         this.power = power;
         this.when = new When(this);
         this.header("Ablauf");
         this.targetRange = this.num("Gegner-Reichweite", 8.0, 2.0, 16.0, 0.5, "Blöcke");
         this.range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5).lv(4.5, 6.0);
         this.place = this.num("Pause nach dem Setzen", 3.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.boom = this.num("Pause vor dem Sprengen", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
         this.speed = this.num("Dreh-Tempo", 500.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1100.0, 1800.0).when(() -> this.rotate.value);
         this.eat = this.bool("Pause beim Essen", true);
         this.header("Schaden");
         this.minDmg = this.num("Mindest-Schaden am Gegner", 6.0, 0.0, 36.0, 0.5, "");
         this.maxSelf = this.num("Höchst-Schaden an mir", 8.0, 0.0, 36.0, 0.5, "");
         this.suicide = this.bool("Nie mich selbst töten", true);
         this.header("Anzeige");
         this.draw = this.bool("Stelle anzeigen", true);
         this.color = this.color("Farbe", -1458590).when(() -> this.draw.value);
      }

      @Override
      public String info() {
         return this.target == null ? "" : this.target.getName().getString();
      }

      @Override
      public void onDisable() {
         this.drop();
         this.target = null;
      }

      protected void drop() {
         this.old = -1;
         this.pos = null;
         this.life = 0;
      }

      protected boolean good(Vec3 v) {
         float me = Dmg.explosion(mc.player, v, this.power);
         return me <= this.maxSelf.get() && (!this.suicide.value || !(me >= Dmg.health(mc.player) - 0.5F));
      }

      protected boolean aimed(Vec3 v) {
         if (!this.rotate.value) {
            return true;
         }

         Rot.look(() -> v, this.speed.get(), 0.0, 15);
         return Rot.angleTo(v) < 7.0;
      }

      protected BlockPos best() {
         int r = (int)Math.ceil(this.range.get());
         BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
         BlockPos b = null;
         float top = this.minDmg.f();

         for (BlockPos p : BlockPos.betweenClosed(eye.offset(-r, -r, -r), eye.offset(r, r, r))) {
            if (!(p.distToCenterSqr(this.target.position()) > 25.0)
               && Act.state(p).canBeReplaced()
               && !(Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition()) > this.range.get())) {
               Vec3 c = Vec3.atCenterOf(p);
               float d = Dmg.explosion(this.target, c, this.power);
               if (d > top && Act.placeHit(p) != null && Act.free(p) && this.good(c) && this.fits(p)) {
                  top = d;
                  b = p.immutable();
               }
            }
         }

         return b;
      }

      protected boolean fits(BlockPos p) {
         return true;
      }

      protected abstract void step();

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         }

         if (mc.gui.screen() == null && (!this.eat.value || !mc.player.isUsingItem()) && Pvp.busy <= 0) {
            this.target = Explosive.nearest(this.targets, this.targetRange.get());
            if (this.target == null || !this.when.now(this.target) && this.pos == null) {
               if (this.pos != null) {
                  this.drop();
               }
            } else if (this.pos != null && ++this.life > 60) {
               this.drop();
            } else {
               if (this.timer == 0) {
                  this.step();
               }
            }
         }
      }

      protected void hold(int slot) {
         if (this.old < 0) {
            this.old = Inv.selected();
         }

         Inv.select(slot);
      }

      protected BlockHitResult hit(BlockPos p) {
         Direction side = Direction.getApproximateNearest(mc.player.getEyePosition().subtract(Vec3.atCenterOf(p)));
         return new BlockHitResult(Vec3.atCenterOf(p).add(side.getStepX() * 0.5, side.getStepY() * 0.5, side.getStepZ() * 0.5), side, p, false);
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (this.draw.value && this.pos != null) {
            // Mit der Platzier-Anzeige leuchtet dieselbe Stelle weich
            allahclient.util.Marks.plan(this, allahclient.util.Marks.BLOCK, 0, this.pos);
            if (!allahclient.util.Marks.on) {
               d.box3d(new AABB(this.pos), 1.5F, this.color.get(), Draw.fade(this.color.get(), 0.2F));
            }
         }
      }
   }

   public static class BedAura extends Explosive.Aura {
      private Direction dir;

      public BedAura() {
         super("Bett Aura", "Setzt und sprengt Betten im Nether und im Ende automatisch beim Gegner.", 5.0F);
      }

      private int bed() {
         return Inv.hotbar(s -> s.is(ItemTags.BEDS));
      }

      @Override
      protected boolean fits(BlockPos p) {
         if (Act.state(p.below()).getCollisionShape(mc.level, p.below()).isEmpty()) {
            return false;
         }

         for (Direction d : Plane.HORIZONTAL) {
            if (Act.state(p.relative(d)).canBeReplaced()) {
               this.dir = d;
               return true;
            }
         }

         return false;
      }

      @Override
      protected void step() {
         if (mc.level.dimension() == Level.OVERWORLD) {
            Notify.warn(this.name, "Betten explodieren nur im Nether und im Ende");
            this.set(false, false);
         } else if (this.pos == null) {
            int b = this.bed();
            if (b >= 0) {
               BlockPos p = this.best();
               if (p != null && this.fits(p)) {
                  float yaw = Direction.getYRot(this.dir);
                  Rot.look(() -> Rot.far(yaw, 60.0F), this.speed.get(), 0.0, 16);
                  if (!(Math.abs(Mth.wrapDegrees(mc.player.getYRot() - yaw)) > 20.0F)) {
                     this.hold(b);
                     if (Act.use(Act.top(p.below()), InteractionHand.MAIN_HAND)) {
                        this.pos = p;
                        this.life = 0;
                        this.timer = Human.pause(Math.max(this.place.i(), this.boom.i()));
                     } else {
                        this.drop();
                     }
                  }
               }
            }
         } else if (!(Act.state(this.pos).getBlock() instanceof BedBlock)) {
            if (this.life > 8) {
               this.drop();
            }
         } else if (this.when.hurts(this.target) && this.good(Vec3.atCenterOf(this.pos))) {
            Act.use(this.hit(this.pos), InteractionHand.MAIN_HAND);
            this.drop();
            this.timer = Human.pause(this.place.i());
         }
      }
   }

   public static class CityEsp extends Module {
      private final Setting.Num range;
      private final Setting.Num width;
      private final Setting.Color color;
      private final Setting.Bool self;
      private final Setting.Bool reach;
      private final Setting.Color mine;
      private final Setting.Listing blocks = this.list(
         "Welche Blöcke zählen",
         Setting.Kind.BLOCK,
         "minecraft:obsidian",
         "minecraft:ender_chest",
         "minecraft:crying_obsidian",
         "minecraft:netherite_block",
         "minecraft:respawn_anchor",
         "minecraft:anvil"
      );

      public CityEsp() {
         super("Schwachstellen", Category.CRYSTAL, false, "Markiert die Blöcke um einen Gegner im Loch, die du abbauen kannst.");
         this.range = this.num("Reichweite", 12.0, 3.0, 32.0, 1.0, "Blöcke");
         this.reach = this.bool("Nur Blöcke, an die ich herankomme", false);
         this.color = this.color("Farbe beim Gegner", -892868);
         this.self = this.bool("Auch meine eigenen Schwachstellen", true);
         this.mine = this.color("Farbe bei mir", -998308).when(() -> this.self.value);
         this.width = this.num("Linienbreite", 1.5, 0.5, 5.0, 0.1, "");
      }

      private void show(Draw d, Entity e, int c) {
         BlockPos f = BlockPos.containing(e.getX(), e.getY() + 0.2, e.getZ());

         for (BlockPos p : Builder.around(f)) {
            if (this.blocks.has(Act.state(p).getBlock()) && (!this.reach.value || !(Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition()) > 5.0))) {
               d.box3d(new AABB(p), this.width.f(), c, Draw.fade(c, 0.16F));
            }
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (Targets.enemy(e) && e.distanceTo(mc.player) < this.range.get()) {
               this.show(d, e, this.color.get());
            }
         }

         if (this.self.value && Crystal.hole(mc.player.blockPosition()) > 0) {
            this.show(d, mc.player, this.mine.get());
         }
      }
   }

   public static class DamagePreview extends Module {
      /** Volles Leben plus 2 Absorptions-Herzen. Erst ab hier steht One-Hit da, egal wie viele Herzen er gerade hat. */
      private static final float FULL = 24.0F;
      /** Steht gerade One-Hit da? */
      public boolean ready;
      private final Setting.Bool smash = this.bool("Mace-Smash beim Fallen", true)
         .tip("Rechnet mit Fallhöhe, Verzauberungen und der Rüstung vom Gegner in der Nähe. Ohne Gegner: gegen volle Netherite-Rüstung mit Schutz 4");
      private final Setting.Bool old = this.bool("Auch Zahlen für Crystals und Anker", false);
      private final Setting.Mode style = this.mode("Stil", 0, "Dunkel", "Wie der Client");
      private final Setting.Num range = this.num("Gegner suchen bis", 12.0, 3.0, 24.0, 1.0, "Blöcke");
      public DamagePreview() {
         super("Schadens-Vorschau", Category.CRYSTAL, false, "Zeigt unter dem Fadenkreuz, wie viel Schaden dein Mace-Smash macht und ob es ein One-Shot ist.");
         this.words = "Damage Indicator Mace Smash One Shot Hit Preview";
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (mc.player == null || mc.level == null) {
            return;
         }

         ItemStack held = mc.player.getMainHandItem();
         LivingEntity e = this.near(Pvp.mace(held) ? 80.0 : 12.0);
         double fall = mc.player.fallDistance;
         this.ready = false;
         if (this.smash.value && Pvp.mace(held)) {
            // Auch im Sturzflug mit der Elytra: die Fallhöhe bleibt, sobald man sie auszieht
            if (fall > 1.5 && !mc.player.onGround()) {
               float dmg = e == null ? armored(held, fall) : Dmg.weapon(mc.player, e, held, fall, !mc.player.isSprinting());
               this.ready = dmg >= FULL;
               this.pill(d, dmg >= FULL ? this.kill(e, "ONE-HIT SMASH!") : Lang.f("Mace-Smash: %s Schaden (%sm)", Lang.num(dmg, 1), Lang.num(fall, 1)), dmg >= FULL);
            }
         }

         // Alte Zahlen am Fadenkreuz für Crystals und Anker, nur wenn eingeschaltet
         if (this.old.value && mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK) {
            BlockState s = Act.state(h.getBlockPos());
            boolean c = Act.crystalBase(h.getBlockPos());
            if (c || s.is(Blocks.RESPAWN_ANCHOR)) {
               Vec3 v = c ? Vec3.atCenterOf(h.getBlockPos()).add(0.0, 0.5, 0.0) : Vec3.atCenterOf(h.getBlockPos());
               float p = c ? 6.0F : 5.0F;
               float best = 0.0F;

               for (Entity o : mc.level.entitiesForRendering()) {
                  if (Targets.foe(o) && o.distanceTo(mc.player) < this.range.get()) {
                     best = Math.max(best, Dmg.explosion((LivingEntity)o, v, p));
                  }
               }

               float x = d.w / 2.0F + 14.0F;
               float m = Dmg.explosion(mc.player, v, p);
               d.shadow(Lang.f("Gegner: %s", Lang.num(best, 1)), x, d.h / 2.0F - 5.0F, Draw.Font.BOLD, best > 6.0F ? -6501489 : Theme.muted(), 0.0F);
               d.shadow(
                  Lang.f("Ich: %s", Lang.num(m, 1)),
                  x,
                  d.h / 2.0F + 7.0F,
                  Draw.Font.BOLD,
                  m >= Dmg.health(mc.player) ? -685462 : (m > 8.0F ? -998308 : Theme.muted()),
                  0.0F
               );
            }
         }
      }

      private String kill(LivingEntity e, String text) {
         return "★ " + (e != null && Dmg.holdsTotem(e) ? Lang.t("TOTEM-POP!") : text) + " ★";
      }

      /** Der Gegner am nächsten zum Fadenkreuz. */
      private LivingEntity near(double more) {
         LivingEntity best = null;
         double angle = 60.0;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (Targets.foe(e) && e.distanceTo(mc.player) < this.range.get() + more) {
               double a = Rot.angleTo(e.getBoundingBox().getCenter());
               if (a < angle) {
                  angle = a;
                  best = (LivingEntity)e;
               }
            }
         }

         return best;
      }

      /** Noch kein Gegner zu sehen: rechnet gegen volle Netherite-Rüstung mit Schutz 4, damit es sicher stimmt. */
      private static float armored(ItemStack mace, double fall) {
         double x = fall <= 3.0 ? 4.0 * fall : (fall <= 8.0 ? 12.0 + 2.0 * (fall - 3.0) : 22.0 + fall - 8.0);
         x += 0.5 * Inv.enchant(mace, net.minecraft.world.item.enchantment.Enchantments.DENSITY) * fall;
         var power = mc.player.getEffect(net.minecraft.world.effect.MobEffects.STRENGTH);
         double hit = (6.0 + (power == null ? 0 : 3 * (power.getAmplifier() + 1)) + x) * (mc.player.isSprinting() ? 1.0 : 1.5);
         double block = Math.max(4.0, 20.0 - hit / 5.0) / 25.0 - 0.15 * Inv.enchant(mace, net.minecraft.world.item.enchantment.Enchantments.BREACH);
         return (float)(hit * (1.0 - Math.max(0.0, block)) * (1.0 - 16.0 / 25.0));
      }

      /** Hintergrund, Rahmen, Akzent. */
      private int[] colors() {
         return this.style.is(1)
            ? new int[]{Theme.deep(), Draw.mix(Theme.on(), -16777216, 0.5F), Theme.on()}
            : new int[]{-15592424, -14012874, -5223169};
      }

      /** Schlichtes Feld mittig unter dem Fadenkreuz. */
      private void pill(Draw d, String text, boolean kill) {
         float y = d.h / 2.0F + 14.0F;
         int color = -6629121;
         int[] c = this.colors();
         long now = System.currentTimeMillis();
         if (kill) {
            color = Draw.mix(c[2], -1, (0.5F + 0.5F * (float)Math.sin(now * Math.PI * 2.0 / 300.0)) * 0.6F);
         }

         float w = d.width(text, Draw.Font.BOLD) + 14.0F;
         float x = (d.w - w) / 2.0F;
         d.round(x - 0.7F, y - 0.7F, w + 1.4F, 15.4F, 3.7F, c[1]);
         d.round(x, y, w, 14.0F, 3.0F, c[0]);
         d.rect(x + 4.0F, y + 12.6F, w - 8.0F, 0.8F, Draw.fade(c[2], kill ? 1.0F : 0.55F));
         d.text(text, d.w / 2.0F, y + 6.4F, Draw.Font.BOLD, color, 0.5F);
      }
   }

   /** Zwei Crystals kurz nacheinander am selben Gegner sind ein D-Tap, drei ein T-Tap. Egal ob von Hand oder vom Client. */
   public static class TapText extends Module {
      private final Setting.Num size = this.num("Größe", 1.0, 0.5, 2.0, 0.1, "x");
      private final Setting.Num stay = this.num("Bleibt stehen", 1.6, 0.5, 5.0, 0.1, "s");
      private final Setting.Num gap = this.num("Höchstens zwischen den Crystals", 1.6, 0.6, 4.0, 0.1, "s")
         .tip("Liegt mehr Zeit dazwischen, fängt die Zählung neu an");
      private final Setting.Bool dtap = this.bool("D-Tap zeigen", true);
      private final Setting.Bool ttap = this.bool("T-Tap zeigen", true);
      private int id = -1;
      private long last = -1000L;
      private int hits;
      public String text = "";
      private long shown;
      /** Wen mein angelegter Speer und wen mein Streitkolben zuletzt getroffen hat, und wem dabei schon ein Totem geplatzt ist. */
      private int speared = -1, maced = -1, popped = -1;
      private long spearAt = -1000L, maceAt = -1000L, popAt = -1000L;

      public TapText() {
         super("Tap Anzeige", Category.CRYSTAL, true, "Schreibt nach einem D-Tap oder T-Tap groß D-TAP oder T-TAP unter das Fadenkreuz, auch wenn du ihn selbst gemacht hast.");
         this.words = "DTap TTap Triple Double Combo Text";
      }

      /** Mein Crystal hat diesem Gegner wirklich Schaden gemacht. */
      public static void hit(LivingEntity e) {
         TapText m = Modules.get(TapText.class);
         if (m != null && m.active()) {
            m.count(e);
         }
      }

      private void count(LivingEntity e) {
         long now = Inv.now();
         if (now == this.last && e.getId() != this.id) {
            return;
         }

         this.hits = e.getId() == this.id && now >= this.last && now - this.last <= this.gap.get() * 20.0 ? this.hits + 1 : 1;
         this.id = e.getId();
         this.last = now;
         if (this.hits == 2 && this.dtap.value || this.hits == 3 && this.ttap.value) {
            this.show(this.hits == 2 ? "D-TAP" : "T-TAP");
         }

         if (this.hits >= 3) {
            this.hits = 0;
            this.id = -1;
         }
      }

      private void show(String text) {
         this.text = text;
         this.shown = System.currentTimeMillis();
      }

      /** Auch erst Speer, dann Streitkolben ist ein D-Tap, wenn beide ein Totem gekostet haben oder der zweite ihn umgebracht hat. */
      @Override
      public void onTotemPop(LivingEntity e) {
         long now = Inv.now(), late = Spots.lag() + 3L;
         if (Boolean.getBoolean("allahclient.slamtrace")) System.out.println("[SLAM] TAP Pop t" + now + " wer " + e.getId() + " speared " + this.speared + "@" + this.spearAt + " maced " + this.maced + "@" + this.maceAt + " popped " + this.popped + "@" + this.popAt);
         if (e.getId() == this.popped && e.getId() == this.maced && now - this.popAt <= 12L && now - this.maceAt <= late) {
            this.tapped();
         } else if (e.getId() == this.speared && now - this.spearAt <= late) {
            this.popped = e.getId();
            this.popAt = now;
         }
      }

      private void tapped() {
         this.popped = -1;
         if (this.dtap.value) {
            this.show("D-TAP");
         }
      }

      @Override
      public void onAttack(Entity e) {
         if (mc.player.getMainHandItem().is(Items.MACE)) {
            this.maced = e.getId();
            this.maceAt = Inv.now();
         }
      }

      @Override
      public void onTick() {
         ItemStack s = mc.player.getMainHandItem();
         if (Boolean.getBoolean("allahclient.slamtrace") && !mc.player.onGround()) System.out.println("[SLAM] TAP t" + Inv.now() + " " + s.getItem() + " nutzt " + mc.player.isUsingItem() + " " + mc.player.getTicksUsingItem() + "/" + Spear.delay(s));
         if (Spear.is(s) && mc.player.isUsingItem() && mc.player.getTicksUsingItem() >= Spear.delay(s)) {
            for (Entity e : mc.level.entitiesForRendering()) {
               if (e instanceof LivingEntity l && l != mc.player && l.isAlive() && l.distanceToSqr(mc.player) < 120.0 && Spear.passes(l, s)) {
                  this.speared = l.getId();
                  this.spearAt = Inv.now();
               }
            }
         }

         if (this.popped >= 0) {
            if (Inv.now() - this.popAt > 12L) {
               this.popped = -1;
            } else if (this.maced == this.popped && mc.level.getEntity(this.popped) instanceof LivingEntity l && l.isDeadOrDying()) {
               this.tapped();
            }
         }
      }

      @Override
      public void onDisable() {
         this.id = -1;
         this.popped = -1;
         this.text = "";
      }

      @Override
      public void onWorldDraw(Draw d) {
         float t = (System.currentTimeMillis() - this.shown) / 1000.0F;
         float all = (float)this.stay.get();
         if (this.text.isEmpty() || t < 0.0F || t > all) {
            return;
         }

         boolean triple = this.text.charAt(0) == 'T';
         // Springt groß herein, sitzt dann fest und blendet am Ende aus
         float in = Math.min(1.0F, t / 0.16F);
         float show = Math.min(1.0F, Math.min(in, (all - t) / 0.35F));
         float s = (float)this.size.get() * (triple ? 1.9F : 1.6F) * (1.0F + 0.7F * (1.0F - in) * (1.0F - in));
         float cx = d.w / 2.0F;
         float cy = d.h / 2.0F + 14.0F + 16.0F * (float)this.size.get() + (Modules.get(DamagePreview.class).active() ? 10.0F : 0.0F);
         float half = d.width(this.text, Draw.Font.TITLE) / 2.0F;
         int gold = Theme.on();
         int light = Draw.mix(gold, -1, triple ? 0.55F : 0.3F);
         d.zoom(cx, cy, s);
         d.glow(cx - half, cy - 7.0F, half * 2.0F, 14.0F, 7.0F, 16.0F, Draw.fade(gold, 0.35F * show));
         d.text(this.text, cx + 0.8F, cy + 0.9F, Draw.Font.TITLE, Draw.fade(-16777216, 0.75F * show), 0.5F);
         d.text(this.text, cx, cy, Draw.Font.TITLE, Draw.fade(light, show), 0.5F);
         // Zierlinien wachsen von der Mitte nach außen, beim T-Tap eine mehr
         float w = (half + 10.0F) * Math.min(1.0F, t / 0.35F);
         for (int i = 0; i < (triple ? 2 : 1); i++) {
            float y = cy + 11.0F + i * 2.6F, r = w * (1.0F - 0.35F * i);
            d.gradH(cx - r, y, r, 0.9F, Draw.fade(gold, 0.0F), Draw.fade(gold, show));
            d.gradH(cx, y, r, 0.9F, Draw.fade(gold, show), Draw.fade(gold, 0.0F));
         }

         d.unzoom(s);
      }
   }

   public static class HoleFill extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
      private final Setting.Num near = this.num("Gegner näher am Loch als", 3.0, 0.0, 10.0, 0.5, "Blöcke").zero("Egal");
      private final Setting.Num perTick;
      private final Setting.Num speed;
      private final Setting.Bool mine;
      private final Setting.Bool rotate;
      private final Setting.Listing blocks = this.list(
         "Womit füllen", Setting.Kind.BLOCK, "minecraft:obsidian", "minecraft:cobweb", "minecraft:crying_obsidian"
      );
      private final Targets targets;

      public HoleFill() {
         super("Löcher füllen", Category.CRYSTAL, false, "Macht sichere Löcher in der Nähe vom Gegner zu, damit er nicht hineinkommt.");
         this.mine = this.bool("Mein nächstes Loch frei lassen", true);
         this.perTick = this.num("Blöcke pro Tick", 1.0, 1.0, 8.0, 1.0, "").lv(2.0, 6.0);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1300.0, 1800.0).when(() -> this.rotate.value);
         this.targets = new Targets(this, false);
      }

      @Override
      public void onTick() {
         int slot = Inv.hotbar(s -> s.getItem() instanceof BlockItem b && this.blocks.has(b.getBlock()));
         if (slot >= 0 && mc.gui.screen() == null && Pvp.busy <= 0) {
            int r = (int)Math.ceil(this.range.get());
            int n = 0;
            BlockPos me = mc.player.blockPosition();
            BlockPos own = null;
            List<BlockPos> l = new ArrayList<>();

            for (BlockPos p : BlockPos.betweenClosed(me.offset(-r, -r, -r), me.offset(r, r, r))) {
               if (Crystal.hole(p) > 0 && Act.free(p)) {
                  l.add(p.immutable());
               }
            }

            if (this.mine.value) {
               for (BlockPos p : l) {
                  if (own == null || p.distSqr(me) < own.distSqr(me)) {
                     own = p;
                  }
               }
            }

            for (BlockPos p : l) {
               if (!p.equals(own)) {
                  if (!this.near.off()) {
                     boolean ok = false;

                     for (Entity e : mc.level.entitiesForRendering()) {
                        if (this.targets.ok(e) && e.position().distanceTo(Vec3.atCenterOf(p)) < this.near.get()) {
                           ok = true;
                           break;
                        }
                     }

                     if (!ok) {
                        continue;
                     }
                  }

                  Builder.Result x = Builder.place(p, slot, this.rotate.value, this.speed.get(), this.range.get());
                  if (x == Builder.Result.WAIT) {
                     break;
                  }

                  if (x == Builder.Result.PLACED) {
                     if (++n >= this.perTick.i()) {
                        break;
                     }
                  }
               }
            }

         }
      }
   }

   public static class HoleSnap extends Module {
      private final Setting.Num radius = this.num("Umkreis", 5.0, 1.0, 12.0, 0.5, "Blöcke");
      private final Setting.Num speed = this.num("Tempo", 5.6, 2.0, 12.0, 0.2, "Blöcke/s");
      private final Setting.Bool bed = this.bool("Nur Löcher aus Bedrock", false);
      private final Setting.Bool off = this.bool("Danach ausschalten", true);
      private BlockPos hole;
      private int stuck;

      public HoleSnap() {
         super("Ins Loch", Category.CRYSTAL, false, "Läuft von alleine in das nächste sichere Loch.");
      }

      @Override
      public void onEnable() {
         this.hole = null;
         this.stuck = 0;
         int r = (int)Math.ceil(this.radius.get());
         BlockPos me = mc.player.blockPosition();

         for (BlockPos p : BlockPos.betweenClosed(me.offset(-r, -4, -r), me.offset(r, 1, r))) {
            if (Crystal.hole(p) > (this.bed.value ? 1 : 0)
               && Math.sqrt(p.distSqr(me)) <= this.radius.get()
               && (this.hole == null || p.distSqr(me) < this.hole.distSqr(me))) {
               this.hole = p.immutable();
            }
         }

         if (this.hole == null) {
            Notify.warn(this.name, "Kein sicheres Loch in der Nähe");
            this.set(false, false);
         }
      }

      @Override
      public void onTick() {
         if (this.hole != null) {
            Vec3 d = new Vec3(this.hole.getX() + 0.5 - mc.player.getX(), 0.0, this.hole.getZ() + 0.5 - mc.player.getZ());
            if (d.length() < 0.12) {
               mc.player.setDeltaMovement(0.0, mc.player.getDeltaMovement().y, 0.0);
               if (this.off.value && mc.player.blockPosition().equals(this.hole)) {
                  this.set(false, true);
               }
            } else {
               Vec3 v = d.normalize().scale(Math.min(this.speed.get() / 20.0, d.length()));
               mc.player.setDeltaMovement(v.x, mc.player.getDeltaMovement().y, v.z);
               if (mc.player.horizontalCollision && ++this.stuck > 12) {
                  if (mc.player.onGround()) {
                     mc.player.jumpFromGround();
                  }

                  if (this.stuck > 60) {
                     this.set(false, true);
                  }
               }
            }
         }
      }
   }
}
