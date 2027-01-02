package methodclient.modules;

import methodclient.util.Marks;
import methodclient.util.Pace;
import methodclient.util.Press;
import methodclient.util.Human;
import methodclient.util.Compat;
import methodclient.MethodClient;
import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Notify;
import methodclient.core.ServerGate;
import methodclient.core.Setting;
import methodclient.render.Draw;
import methodclient.util.Act;
import methodclient.util.Builder;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Flight;
import methodclient.util.Grid;
import methodclient.util.Planner;
import methodclient.util.Rot;
import methodclient.util.Spots;
import methodclient.util.Sweep;
import methodclient.util.Targets;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import java.util.ArrayList;
import java.util.Arrays;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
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
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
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

      /** Schutzblock zwischen mich und den Anker. Wahr: Der Blick ist noch auf dem Weg dorthin. */
      private boolean cover() {
         Direction var1 = Direction.getApproximateNearest(mc.player.getX() - this.pos.getX() - 0.5, 0.0, mc.player.getZ() - this.pos.getZ() - 0.5);
         BlockPos var2 = this.pos.relative(var1);
         int var3 = Inv.hotbar(var1x -> var1x.getItem() instanceof BlockItem var2x && this.cover.has(var2x.getBlock()));
         BlockHitResult var4 = var3 >= 0 && Act.state(var2).canBeReplaced() && Act.free(var2) ? Act.spot(var2) : null;
         if (var4 != null && !var4.getBlockPos().equals(this.pos)) {
            Inv.select(var3);
            return !Act.use(var4, InteractionHand.MAIN_HAND) && Act.turning();
         }

         return false;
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
                        if ((this.shield.value || this.safe.value) && this.cover() && this.life < 30) {
                           return;
                        }

                        this.step = 2;
                        this.timer = this.delay(this.boomDelay.i());
                        if (this.shield.value || this.safe.value) {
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
                        if (Act.use(this.hit(), InteractionHand.MAIN_HAND) || !Act.turning()) {
                           this.step = 3;
                        }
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
         boolean air = false;
         if (mc.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK) {
            target = Act.state(var2.getBlockPos()).canBeReplaced() ? var2.getBlockPos() : var2.getBlockPos().relative(var2.getDirection());
            where = var2;
         } else if (this.airplace.value) {
            target = this.airTarget();
            where = target == null ? null : this.airHit(target);
            air = true;
         }

         if (where != null && target != null && Act.state(target).canBeReplaced()) {
            InteractionHand var3 = Crystal.hold(Items.RESPAWN_ANCHOR);
            if (var3 == null) {
               Notify.bad(this.name, "Kein Seelenanker in der Hotbar");
            } else if (air ? Act.useAir(where, var3) : Act.use(where, var3)) {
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

   /** Dieselbe Rechnung wie beim T-Tap, nur mit zwei Crystals und auf Tastendruck. */
   public static class AutoDtap extends Module {
      private final Setting.Key macro;
      private boolean was;

      public AutoDtap() {
         super(
            "Auto Dtap",
            Category.CRYSTAL,
            false,
            "Ein Tastendruck: Schlägt den Gegner hoch und sprengt ihn mit zwei Crystals. Reichweite, Sicherheit und Zeiten stellst du bei Auto T-Tap ein."
         );
         this.words = "Double Tap Doppel Hit Crystal";
         this.macro = this.bind("Makro-Taste", 86);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public String info() {
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         return t == null || t.active() ? "" : t.info();
      }

      @Override
      public void onDisable() {
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         if (t != null && !t.active()) {
            // Mitten im Ablauf ausgeschaltet: sonst bleiben Tasten gedrückt
            t.onDisable();
         }

         this.was = false;
      }

      @Override
      public void onTotemPop(LivingEntity e) {
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         if (t != null && !t.active()) {
            t.onTotemPop(e);
         }
      }

      @Override
      public void onTick() {
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         boolean down = this.macro.down();
         if (down && !this.was) {
            t.trigger(true, true);
         }

         this.was = down;
         if (!t.active()) {
            t.run();
         }
      }
   }

   public static class AutoTTap extends Module {
      private final Setting.Bool land;
      private final Setting.Bool whole;
      private static final int HIT = 0, OBS = 1, CRY = 2, BREAK = 3, AIR = 4;
      private static final String[] STEPS = new String[]{"Erster Schlag", "Obsidian", "Crystal", "Sprengen", "Schlag in der Luft"};
      private final Setting.Mode start;
      private final Setting.Mode hit1;
      private final Setting.Mode hit2;
      private final Setting.Bool always;
      private static final double LIKE = Double.parseDouble(System.getProperty("methodclient.gern", "0.6"));
      private static final double HURRY = Double.parseDouble(System.getProperty("methodclient.eile", "0.02"));
      private static final double CALM = Double.parseDouble(System.getProperty("methodclient.ruhe", "0.08"));
      private static final double BRISK = Double.parseDouble(System.getProperty("methodclient.flott", "0.05"));
      /** Ein Triple braucht zwei Obsidian: Der dritte Crystal kommt auf den vom zweiten. So viel kostet jeder weitere. */
      private static final double STONE = Double.parseDouble(System.getProperty("methodclient.stein", "0.4"));
      private final Setting.Key key;
      private final Setting.Num range;
      private final Setting.Num afterHit;
      private final Setting.Num setGap;
      private final Setting.Num blowGap;
      private final Setting.Num speed;
      private final Setting.Bool waitHurt;
      private final Setting.Bool safe;
      private final Setting.Bool rotate;
      private final Setting.Bool follow;
      private boolean dtap;
      private boolean dtSword;
      private int held;
      private final Setting.Bool sprint;
      private final Setting.Bool refill;
      private final Setting.Bool debug;
      private final Setting.Bool after;
      private final Setting.Bool shield;
      private final Setting.Mode redo;
      private final Setting.Bool pearl;
      private final Setting.Bool around;
      private final Setting.Bool learn;
      private boolean walking;
      private boolean sprintKey;
      private int charging;
      private int airborne;
      private int extra;
      private boolean weak;
      private boolean sprintNoKb;
      private int dtSlot = -1;
      private LivingEntity enemy;
      private double hitExtra;
      private int step = -1;
      private int timer;
      private int life;
      private int brokenId = -1;
      /** So lange habe ich vor dem Schlag noch Zeit zum Drehen. */
      private int eta;
      private int pops;
      private float firstHit;
      private boolean was;
      private boolean ours;
      public AutoTTap() {
         super(
            "Auto T-Tap",
            Category.CRYSTAL,
            false,
            "Rechnet nach deinem Schlag aus, wo der Gegner hinfliegt, und sprengt ihn mit bis zu drei Crystals hintereinander: zwei Totems weg, dann tot."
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
         this.hit2 = this.mode("Schlag in der Luft mit", 1, "Totem, sonst Axt", "Axt, sonst Totem", "Schwert").main();
         this.always = this.bool("Schlag in der Luft immer, wenn er geht", true)
            .<Setting>main()
            .tip("Nach dem ersten Pop kommt ein Schlag, genau dann, wenn er wieder zählt. Die beiden letzten Crystals kommen danach schnell hintereinander. Aus: nur, wenn es ohne ihn schlechter ginge");
         this.range = this.num("Gegner bis", 4.5, 2.0, 6.0, 0.5, "Blöcke").main();
         this.header("Sicherheit").more();
         this.safe = this.bool("Nicht, wenn ich davon sterben würde", true)
            .<Setting>more()
            .tip("Mit Totem in der Hand ist ein eigener Pop erlaubt, nur Sterben nicht");
         this.refill = this.bool("Abbrechen, wenn er Totems nachlegt", false)
            .<Setting>more()
            .tip("Übungs-Bots legen endlos Totems nach. Ist das an, hört es bei ihnen nach dem ersten Pop auf");
         this.land = this.bool("Abbrechen, wenn er wieder am Boden ist", true)
            .<Setting>more()
            .tip("Sobald er nach dem Hochschlagen landet, ist Schluss. Nur wenn ihn ein Crystal unter ihm sicher noch poppt, geht es weiter. Gilt für Dtap und T-Tap");
this.whole = this.bool("Nur anfangen, wenn es für alle reicht", true)
            .<Setting>more()
            .tip("Setzt erst Obsidian, wenn der Plan alle Totems platzen lässt. Sonst schlägt er neu oder lässt es ganz");
                  this.header("Zeiten").more();
         this.waitHurt = this.bool("Auf die Schutzzeit achten", true)
            .<Setting>more()
            .tip("Nach jedem Treffer ist der Gegner einen halben Moment geschützt. Schläge und Crystals kommen dann so, dass ihr Schaden auch zählt");
         this.afterHit = this.num("Nach dem ersten Schlag", 0.0, 0.0, 10.0, 1.0, "Ticks").more();
         this.setGap = this.num("Nach jedem Setzen", 0.0, 0.0, 10.0, 1.0, "Ticks").<Setting.Num>more().tip("Nach jedem Obsidian und jedem gesetzten Crystal");
         this.blowGap = this.num("Nach jedem Sprengen", 1.0, 0.0, 20.0, 1.0, "Ticks").more();
         this.follow = this.bool("Hinterherlaufen", true)
            .<Setting>more()
            .tip("Fliegt er nach dem Schlag weg, läufst du kurz hinterher. So bleiben Obsidian, Crystals und der Schlag in der Luft in Reichweite");
         this.around = this.bool("Beste Seite zum Schlagen suchen", true)
            .<Setting>more()
            .tip("Rechnet vor dem Schlag aus, von welcher Seite der ganze Ablauf klappt, zum Beispiel weg von einem Loch, und läuft dafür kurz um ihn herum. Nur wenn der Client selbst schlägt");
         this.redo = this.mode("Neuer Versuch, wenn es nicht klappt", 0, "Nur bei Dtap", "Immer", "Nie")
            .<Setting>more()
            .tip("Bei einem neuen Versuch läufst du wieder ran und schlägst ihn neu hoch. Zu Fuß höchstens zweimal, mit Enderperlen bis zu viermal. Kommt er unter einer niedrigen Decke gar nicht hoch, sprengt vorher ein Crystal Platz frei. Sonst ist nach dem ersten Versuch Schluss");
         this.pearl = this.bool("Enderperle hinterherwerfen", true)
            .tip("Fliegt er nach einem Crystal zu weit weg oder rennt er dir davon, wirfst du eine Enderperle aus der Hotbar hinterher und machst dort weiter: mit dem nächsten Crystal, sonst mit einem neuen Schlag. Nur wenn es sonst nicht für alle Totems reicht");
         this.shield = this.bool("Ersten und letzten Crystal mit Totem sprengen", true)
            .<Setting>more()
            .tip("Dabei hältst du ein Totem aus der Hotbar in der Hand. Würde dich ein Crystal dazwischen umbringen, dann auch bei dem");
         this.after = this.bool("Danach Totem in die Hand", true).<Setting>more().tip("Sobald der letzte Crystal gesprengt ist, nimmst du ein Totem aus der Hotbar in die Hand");
         this.header("Lernen").more();
         this.learn = this.bool("Beim Zocken dazulernen", true)
            .<Setting>more()
            .tip("Merkt sich je Server, ob die Crystals wie ausgerechnet gepoppt haben und wie lange der Server braucht, und je Spieler, wie er sich bewegt. Danach wird genauer gerechnet. Bleibt nur auf deinem PC");
         this.action("Gelerntes", "Vergessen", () -> {
            methodclient.util.Learn.forget();
            Notify.good(this.name, "Alles Gelernte ist gelöscht");
         }).more();
         this.header("Drehen").more();
         this.rotate = this.bool("Kamera mitdrehen", true).<Setting.Bool>van(1.0).more();
         this.speed = this.num("Drehtempo", 720.0, 90.0, 1800.0, 10.0, "°/s").<Setting>more().when(() -> this.rotate.value);
         this.debug = this.bool("Ablauf ins Log schreiben", false).<Setting>more().tip("Nur für die Fehlersuche. Steht nur in deiner eigenen latest.log");
      }

      @Override
      public String info() {
         return this.step < 0 ? "" : Lang.t(STEPS[this.step]) + (this.step >= OBS && this.step <= BREAK ? " " + (this.blown + 1) : "");
      }

      @Override
      public void onDisable() {
         this.finish();
      }

      @Override
      public void onTotemPop(LivingEntity var1) {
         if (this.step >= 0 && var1 == this.enemy) {
            this.pops++;
            this.poppedAt = Inv.now();
            if (!this.proofs.isEmpty()) {
               methodclient.util.Learn.shot(this.proofs.remove(0)[1], true);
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
            if (var1 instanceof LivingEntity e) {
               this.dealt(e, Dmg.open(e) ? Dmg.melee(mc.player, e) : 0.0F);
            }
         }
      }

      @Override
      public void afterAttack(Entity var1) {
         if (!this.ours && this.step < 0 && this.start.is(0) && this.sprintNoKb && var1 instanceof LivingEntity var2 && Dmg.raised(var2, 0) < 0 && this.fresh(var2)) {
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
            this.step = OBS;
         }
      }

      private static void log(String var0) {
         Crystal.AutoTTap var1 = Modules.get(Crystal.AutoTTap.class);
         if (var1 != null && (var1.debug.value || Boolean.getBoolean("methodclient.ttapdebug"))) {
            MethodClient.LOG.info("[Auto T-Tap] t{} {}", Inv.now(), var0);
         }
      }

      /** Hier hätte er schon poppen müssen: Die Rechnung war zu knapp. */
      private void prove(long until) {
         while (!this.proofs.isEmpty() && this.proofs.get(0)[0] <= until) {
            methodclient.util.Learn.shot(this.proofs.remove(0)[1], false);
         }
      }

      public boolean learns() {
         return this.learn.value;
      }

      private void finish() {
         this.stopWalk();
         if (this.ducked) {
            this.ducked = false;
            Press.free(mc.options.keyShift);
         }

         if (this.blown > 0 && this.enemy != null) {
            this.prove(Inv.now() - Spots.lag() - 1L);
            this.proofs.clear();
            methodclient.util.Learn.done(this.pops >= (this.dtap ? 2 : 3) || !this.enemy.isAlive());
            this.blown = 0;
         }

         this.step = -1;
         this.enemy = null;
         this.timer = 0;
         this.life = 0;
         this.brokenId = -1;
         this.tossAt = -1L;
      }

      private void abort(String var1) {
         Notify.warn(this.name, var1);
         log("Abbruch bei " + STEPS[Math.max(0, this.step)] + ": " + var1);
         if (this.enemy != null && this.enemy.isAlive() && this.pops == 0 && this.tries == 0 && this.start.is(0) && this.firstHit >= 4.0F && Dmg.strongArmor(this.enemy)) {
            Notify.warn(this.name, "Tipp: Gegen starke Rüstung zuerst mit dem Totem schlagen, dann zählt der erste Crystal fast ganz");
         }

         // Nicht mit Obsidian, Crystal oder Perle in der Hand stehen bleiben
         ItemStack hand = mc.player.getMainHandItem();
         if (hand.is(Items.OBSIDIAN) || hand.is(Items.END_CRYSTAL) || hand.is(Items.ENDER_PEARL)) {
            this.guard();
         }

         this.finish();
      }

      private void done() {
         boolean var1 = this.enemy != null && !this.enemy.isAlive();
         if (var1) {
            Notify.good(this.name, this.pops > 0 ? Lang.f("%s Totems geplatzt, dann besiegt", this.pops) : "Besiegt");
         }

         log("Fertig: " + this.pops + " Totems, " + (var1 ? "besiegt" : "lebt noch"));
         if (!var1 && !this.dtap && this.pops == 0 && this.tries == 0 && this.enemy != null && this.start.is(0) && this.firstHit >= 4.0F && Dmg.strongArmor(this.enemy)) {
            Notify.warn(this.name, "Tipp: Gegen starke Rüstung zuerst mit dem Totem schlagen, dann zählt der erste Crystal fast ganz");
         }

         this.finish();
      }

      private boolean ready(LivingEntity var1) {
         if (!ServerGate.allowed()) {
            return false;
         }

         if (var1 == mc.player || !var1.isAlive() || !Targets.foe(var1) || Act.distance(var1) > this.range.get()) {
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
         if (enough) {
            return true;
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

      private void begin(LivingEntity var1) {
         if (this.coach != null) {
            this.coach.halt();
         }

         this.held = 0;
         this.enemy = var1;
         this.life = 0;
         this.brokenId = -1;
         this.dtSlot = -1;
         this.timer = 0;
         this.pops = 0;
         this.charging = 0;
         this.airborne = 0;
         this.brain.reset();
         this.lame = 0;
         this.stall = 0;
         this.blank = 0;
         this.swings = 0;
         this.stones = 0;
         this.chase = 0;
         this.noSwing = 0L;
         this.misses = 0;
         this.tries = 0;
         this.vents = 0;
         this.vent = null;
         this.rooms = null;
         this.lost = 0;
         this.top = 0.0;
         this.next = 0.0;
         this.hitAt = Inv.now();
         this.circling = 0;
         this.side = -1;
         java.util.Arrays.fill(this.worthAt, -100L);
         this.hopes.clear();
         this.proofs.clear();
         this.blown = 0;
         this.used = 0;
         this.mine.clear();
         this.missed.clear();
         this.refusals = 0;
         this.clicks.clear();
         this.laid.clear();
         this.placed.clear();
         this.lastAttack = Inv.now();
         this.idle = 0;
         this.standing = this.grounded = 0;
         this.flown = false;
         this.tossAt = -1L;
         this.tossed = -100L;
         this.landed = -100L;
         this.down = -1L;
         Flight f = Spots.ahead(var1, 0);
         double dx = f.x - mc.player.getX(), dz = f.z - mc.player.getZ();
         this.fled = f.ix * dx + f.iz * dz > 0.05 * Math.sqrt(dx * dx + dz * dz);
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
            LivingEntity var3 = mc.hitResult instanceof EntityHitResult var5 && var5.getEntity() instanceof LivingEntity var4 && Targets.foe(var4)
               ? var4
               : this.nearest();
            if (var3 == null) {
               Notify.warn(this.name, "Kein Gegner in der Nähe");
            } else if (this.ready(var3)) {
               this.begin(var3);
               this.step = HIT;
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

      private final Planner brain = new Planner();
      /** Gesprengte Crystals, bei denen ein Pop zu erwarten ist, der noch nicht angekommen ist. */
      private final List<Long> hopes = new ArrayList<>();
      /** Dasselbe zum Lernen: wann gesprengt und wie viel Schaden laut Rechnung übrig war. */
      private final List<double[]> proofs = new ArrayList<>();
      private int blown;
      /** So viele Crystals hat dieser Ablauf schon verbraucht, auch über einen neuen Schlag hinweg. */
      private int used;
      /** Hier steht ein Crystal von mir oder ist gerade unterwegs. */
      private final java.util.Set<BlockPos> mine = new java.util.HashSet<>();
      /** Hier habe ich in diesem Ablauf Obsidian gesetzt. */
      private final java.util.Set<BlockPos> laid = new java.util.HashSet<>();
      /** Crystals, die ich gesetzt habe und noch nicht sehe. */
      private final java.util.Map<BlockPos, Long> placed = new java.util.HashMap<>();
      /** Die Nummer vom Klick, mit dem ich ihn gesetzt habe. */
      private final java.util.Map<BlockPos, Integer> clicks = new java.util.HashMap<>();
      /** Hier hat der Server einen Crystal abgelehnt, so wie es aussah. */
      private final java.util.Set<BlockPos> missed = new java.util.HashSet<>();
      private long lastBlast;
      private long lastAttack;
      private float hurt;
      private long hurtTick;
      /** So viel Leben hatte er vor meinem letzten Treffer. */
      private float before;
      private int idle;
      private int standing;
      private long poppedAt = -100L;
      /** So oft hat der Server in dieser Combo schon einen Crystal nicht angenommen. */
      private int refusals;
      private static final int REFUSALS = 3;
      /** Wie standing, aber seine eigenen Hüpfer zählen nicht als Flug: alle Ticks am Boden seit dem letzten Crystal. */
      private int grounded;
      private boolean flown;
      private int lame;
      /** So viel Luft war beim letzten Crystal zwischen ihm und dem Platz. */
      private double gapAt;
      /** So oft hintereinander nichts getan, obwohl gleich etwas dran war. */
      private int stall;
      /** So viele Ticks am Stück bereite ich schon einen Wurf vor, und wann zuletzt. */
      private int drawing;
      private long drawAt = -100L;
      /** Ich halte gerade die Taste zum Schleichen, um nicht über eine Kante zu rutschen. */
      private boolean ducked;
      /** So oft hintereinander gab es gar keinen Plan mehr. */
      private int blank;
      /** Schläge in der Luft seit dem letzten Crystal. */
      private int swings;
      /** So viele Obsidian habe ich seit dem Schlag gesetzt, der ihn hochgehoben hat. */
      private int stones;
      /** So lange laufe ich ihm vor dem Schlag schon hinterher. */
      private int chase;
      private long noSwing;
      /** Wie oft ich nach einem Fehlschlag schon noch einmal zugeschlagen habe. */
      private int tries;

      /** Darf ich nach einem Fehlversuch noch einmal zu ihm hin und neu zuschlagen? */
      private boolean twice() {
         return this.redo.is(1) || this.redo.is(0) && this.dtap;
      }

      /** Der beste Plan seit dem letzten Schlag, der ihn hochheben soll. */
      private double top;
      /** So viel verspricht es, noch einmal ranzulaufen und neu zu schlagen. */
      private double next;
      /** Wann mein letzter Schlag war, der ihn hochheben soll. */
      private long hitAt;
      /** In diese Richtung zum Blick laufe ich mit den Tasten gerade, und seit so vielen Ticks. */
      private float keys;
      private int steady;
      private static final boolean TRACE = Boolean.getBoolean("methodclient.ttaptrace");
      private int misses;

      /** So viele Crystals nimmt ein Ablauf höchstens: drei beim T-Tap, zwei beim Dtap. */
      private int most() {
         return this.dtap ? 2 : 3;
      }

      /** So viele Crystals darf und kann ich noch setzen. */
      private int gems() {
         return Math.min(count(Items.END_CRYSTAL), this.most() - this.used);
      }

      /** Dasselbe für Obsidian: einer weniger als Crystals ist genug, und nur wenn der nicht reicht, noch einer dazu. */
      private int rocks() {
         return Math.min(count(Items.OBSIDIAN), this.most() - (int)this.laid.stream().filter(p -> !Act.state(p).canBeReplaced()).count());
      }

      /** So viele Pops fehlen noch. Für jeden gibt es genau einen Crystal. */
      private int need() {
         return Math.min(this.most() - this.pops - this.hopes.size(), this.most() - this.used + this.mine.size());
      }

      private void smart() {
         Pvp.busy = Math.max(Pvp.busy, 2);
         long now = Inv.now();
         if (this.enemy == null) {
            this.finish();
            return;
         }

         if (!this.enemy.isAlive()) {
            this.done();
            return;
         }

         if (this.refilled()) {
            this.abort("Er hat Totems nachgelegt und würde überleben");
            return;
         }

         int lag = Spots.lag();
         this.hopes.removeIf(t -> now - t > lag + 1);
         this.prove(now - lag - 4L);
         if (this.vent != null) {
            this.venting(now, lag);
            return;
         }

         int goal = this.need();
         Flight him = Spots.ahead(this.enemy, 0);
         if (!him.ground) {
            this.flown = true;
            this.standing = 0;
         } else if (this.flown) {
            this.standing++;
            this.grounded++;
         }

         if (goal <= 0) {
            this.stopWalk();
            this.guard();
            if (this.pops >= this.most() || this.hopes.isEmpty()) {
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
               this.step = HIT;
               this.timer = 0;
            }

            return;
         }

         if (++this.life > 130 || this.blown >= 8) {
            this.abort(this.blown > 1 ? "Der letzte Crystal würde nicht reichen, nach dem Dtap aufgehört" : "Er ist wieder am Boden");
            return;
         }

         Planner b = this.brain;
         b.enemy = this.enemy;
         b.goal = goal;
         float life = this.effHealth(this.enemy);
         if (!this.hopes.isEmpty()) {
            life = 10.0F;
         } else if (now - this.poppedAt <= 2L && life > 10.0F) {
            // Das Totem meldet der Server sofort, sein neues Leben erst einen Tick später: ein halbes Herz und vier goldene
            life = 10.0F;
         } else if (now - this.hurtTick < lag + 3L && life > this.before - this.hurt * 0.5F) {
            // Die Antwort vom Server ist noch unterwegs. Kommt sie später als sonst, gilt so lange, was ich ausgerechnet habe
            life -= this.hurt;
         }

         b.health = life;
         b.prot = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
         b.last = Dmg.shield(this.enemy);
         // Erst wenn der Server den Schlag gemeldet hat, steht fest, wann er losfliegt. Vorher gesetzt läge der Crystal oft falsch und wäre verschenkt
         int wait = this.blown > 0 ? 0 : Math.max(AWAIT ? Spots.awaits(this.enemy) : 0, (int)(this.afterHit.get() - (now - this.lastAttack)));
         b.obsIn = Math.max(wait, this.ready(Items.OBSIDIAN) ? 0 : 1);
         b.cryIn = Math.max(wait, this.ready(Items.END_CRYSTAL) ? 0 : 1);
         if (TRACE) {
            log("Bereit: Obsidian in " + b.obsIn + ", Crystal in " + b.cryIn + ", Meldung in " + Spots.awaits(this.enemy) + ", Ping " + Spots.ping() + ", Hand " + mc.player.getMainHandItem().getItem() + (Inv.changed() ? " gerade gewechselt" : ""));
         }

         this.feed(b, now, lag);
         int left = this.gems() + b.alive();
         if (left <= 0) {
            if (this.used < this.most()) {
               this.abort("Keine Crystals mehr in der Hotbar");
            } else {
               this.guard();
            }

            return;
         }

         b.goal = Math.min(goal, left);
         b.block = mc.player.blockInteractionRange();
         b.reach = mc.player.entityInteractionRange();
         this.flying(b, now);
         long t0 = System.nanoTime();
         boolean ok;

         try {
            ok = this.blown > 0 ? b.weigh() : b.think();
         } catch (RuntimeException e) {
            // Darf den Ablauf nie abbrechen: dann eben im nächsten Tick neu
            MethodClient.LOG.error("T-Tap rechnet falsch", e);
            b.reset();
            ok = false;
         }

         log(String.format(Locale.ROOT, "Ziel %d Leben %.1f Schutz %d/%.1f %.1f ms %s", goal, life, b.prot, b.last, (System.nanoTime() - t0) / 1.0E6, b.text()));
         if (TRACE) {
            if (Pace.slow() > 1.02 || Pace.brave() == 0) {
               log(String.format(Locale.ROOT, "Server-Tempo %.1f, Schutz %d Ticks", Pace.tps(), Pace.gap()));
            }

            log(b.trace());
            log(this.picture(b));
            log("Schlagwert" + b.blow());
            String deep = b.deep();
            if (!deep.isEmpty()) {
               log(deep);
            }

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
            double have = ok ? b.worth() : 0.0;
            if (this.twice() && have < (Math.hypot(him.ix, him.iz) > 0.05 ? 0.8 : goal - 0.3) && this.stays() && Math.max(this.anew(0), have > 1.5 ? this.anew(1) : 0.0) > have + 0.2) {
               log("Dein Schlag hebt ihn zu wenig, ich schlage noch einmal mit Sprint");
               b.reset();
               this.step = HIT;
               this.timer = 0;
               return;
            }
         }

         if (this.blown == 0 && now - this.hitAt <= 6L) {
            this.top = Math.max(this.top, ok ? b.worth() : 0.0);
            this.outlook(now - this.hitAt, goal);
            // Nicht einmal der erste platzt sicher: dann gleich neu ansetzen. Fehlt nur der letzte im Plan, findet er sich nach dem ersten Knall meistens noch (3 von 4 Mal gemessen)
            double wx = him.x - mc.player.getX(), wz = him.z - mc.player.getZ();
            boolean flees = him.ix * wx + him.iz * wz > 0.05 * Math.hypot(wx, wz);
            if (now - this.hitAt >= 3L && goal > 1 && this.top < (flees ? 0.6 : 0.9) && this.next > this.top + 0.3 && !(ok && b.heavy && b.plan[0].soft) && this.retry("So reicht es nicht für alle")) {
               return;
            }
         }

         if (this.toss(b, ok, now, false)) {
            return;
         }

         Planner.Shot s = b.plan[0];
         boolean coming = this.tossAt >= 0L;
         this.blank = ok || coming ? 0 : this.blank + 1;
         // Er ist nach dem ersten Knall gelandet: Schluss, außer der nächste Crystal mit Obsidian unter ihm poppt ihn auch so noch. Vor dem ersten setzt er neu an, wenn er darf
         if (!coming && this.land.value && this.flown && (this.blown > 0 || !this.twice()) && this.standing > 1 && this.hopes.isEmpty() && (!ok || s.hit || (s.soft ? !b.heavy : s.sure < 0.55) || s.at > 12)) {
            this.abort("Er ist gelandet");
            return;
         }

         if (this.blank > 2 && (this.blown > 0 || now - this.hitAt >= 4L) && this.again(now)) {
            return;
         }

         // Er steht schon länger wieder: nur noch weitermachen, wenn gleich sicher noch einer poppt
         if (!coming && this.land.value && this.flown && this.standing > Planner.GROUND && this.blown > 0 && (!ok || s.hit || (s.soft ? !b.heavy : s.sure < 0.75) || s.at > 12)) {
            if (!this.retry("Er ist wieder am Boden")) {
               this.abort("Er ist wieder am Boden");
            }

            return;
         }

         // Manche hüpfen nach dem Landen einfach weiter und stehen nie länger still
         if (!ok && !coming && this.flown && (this.standing > 2 || this.grounded > 1 && this.blank > 4) && this.hopes.isEmpty() && this.retry("Kein Plan mehr")) {
            return;
         }

         if (this.blank > 50 && this.hopes.isEmpty()) {
            // Er rennt mir davon: lieber aufhören, als ewig hinterherzulaufen
            this.abort("Gegner ist zu weit weg");
            return;
         }

         if (!ok || this.blown == 0 && (s.soft ? b.worth() < 0.8 && !b.heavy : s.sure < 0.55)) {
            this.walkTo(b.goalX, b.goalY, b.goalZ, b.stop, true);
            if (coming) {
               Flight f = Spots.ahead(this.enemy, b.jumpAt);
               this.look(new Vec3(f.x, f.y + 0.5, f.z));
            } else if (this.blown == 0 && ++this.idle > 12) {
               if (this.retry("Der erste Crystal reicht so nicht")) {
                  return;
               }

               this.abort("Der erste Crystal würde ihn nicht poppen, darum gar nicht erst gesetzt");
            } else if (this.rotate.value) {
               this.track();
            }

            return;
         }

         if (this.whole.value && this.used == 0 && this.blown == 0 && this.stones == 0 && this.laid.isEmpty() && goal > 1 && b.crystals() < goal) {
            // Noch reicht es nicht für alle: dann gar nicht erst Obsidian setzen
            this.track();
            if (++this.idle > 8 && !this.retry("Für alle reicht es so nicht")) {
               this.abort("Hier geht gerade kein ganzer Tap, darum gar nicht erst angefangen");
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
            this.walkTo(on ? s.gx : b.goalX, on ? s.gy : b.goalY, on ? s.gz : b.goalZ, b.stop, !(s.hit && s.at < 4));
            if (this.blown > before && this.tossAt < 0L) {
               this.hurry(b, this.need(), now, lag);
            }
         }
      }

      /** Gerade gesprengt: Hilft danach nur noch eine Perle, nehme ich sie noch im selben Tick in die Hand und schaue schon hin. */
      private void hurry(Planner b, int goal, long now, int lag) {
         if (goal <= 0 || this.hopes.isEmpty() || !this.pearls()) {
            return;
         }

         b.goal = goal;
         b.health = 10.0F;
         b.prot = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
         b.last = Dmg.shield(this.enemy);
         b.obsIn = b.cryIn = 1;
         this.feed(b, now, lag);

         try {
            this.toss(b, b.think(), now, true);
         } catch (RuntimeException e) {
            MethodClient.LOG.error("T-Tap rechnet falsch", e);
            b.reset();
         }
      }

      /** Ab wann ich nach dem Wurf laut Rechnung dort stehe, wo das ist, und wo ich im letzten Tick war. -1: keine unterwegs. */
      private long tossAt = -1L, tossed = -100L;
      /** Wann ich zuletzt mit einer Perle gelandet bin. */
      private long landed = -100L;
      private Vec3 tossTo = Vec3.ZERO, stood = Vec3.ZERO, seenTo = Vec3.ZERO;
      /** Wann und wo die fliegende Perle zuletzt zu landen schien. */
      private long seenAt = -1L;

      /** Ist eine Perle unterwegs, plant alles schon von der Landung aus. */
      private final java.util.Set<Integer> strays = new java.util.HashSet<>();
      /** So oft hintereinander sah es schon so aus, als flöge die Perle an ihm vorbei und weit weg. */
      private int lostAt;

      private void flying(Planner b, long now) {
         Vec3 p = mc.player.position();
         if (this.tossAt >= 0L) {
            if (p.distanceTo(this.stood) > 1.6 && p.distanceTo(this.tossTo) < this.stood.distanceTo(this.tossTo)) {
               log(String.format(Locale.ROOT, "Perle gelandet bei %.2f %.2f %.2f, gerechnet %.2f %.2f %.2f, %d Ticks später als gedacht", p.x, p.y, p.z, this.tossTo.x, this.tossTo.y, this.tossTo.z, now - this.tossAt));
               this.tossAt = -1L;
               this.landed = now;
               this.steady = 0;
            } else if (now > this.tossAt + 6L) {
               log("Perle kam nicht an");
               this.tossAt = -1L;
            } else {
               for (Entity e : mc.level.entitiesForRendering()) {
                  if (e instanceof ThrownEnderpearl t && t.getOwner() == mc.player && !this.strays.contains(t.getId())) {
                     double[] q = b.glide(t.position(), t.getDeltaMovement(), t.tickCount);
                     if (TRACE) {
                        log(String.format(Locale.ROOT, "Perle %d bei %.2f %.2f %.2f: %s, gerechnet in %d", t.tickCount, t.getX(), t.getY(), t.getZ(), q == null ? "weg" : String.format(Locale.ROOT, "noch %.0f, dann %.2f %.2f %.2f", q[0], q[1], q[2], q[3]), this.tossAt - now));
                     }

                     // Vorbei: Darauf warten bringt nichts mehr
                     boolean off = q == null || q[0] > 12.0 && this.tossTo.distanceTo(new Vec3(q[1], q[2], q[3])) > 6.0;
                     this.lostAt = off ? this.lostAt + 1 : 0;
                     if (this.lostAt >= 2) {
                        log("Perle fliegt an ihm vorbei");
                        this.tossAt = -1L;
                        break;
                     }

                     if (q != null) {
                        long at = now + (long)q[0] + 1L;
                        Vec3 to = new Vec3(q[1], q[2], q[3]);
                        // Zweimal dasselbe gesehen, aber anders als gerechnet: Sie streut, oder sie fliegt an ihm vorbei. Dann lande ich dort
                        if (at == this.seenAt && to.distanceTo(this.seenTo) < 0.3 && (at != this.tossAt || to.distanceTo(this.tossTo) > 0.5)) {
                           log(String.format(Locale.ROOT, "Perle landet woanders: in %d bei %.2f %.2f %.2f statt in %d bei %.2f %.2f %.2f", at - now, to.x, to.y, to.z, this.tossAt - now, this.tossTo.x, this.tossTo.y, this.tossTo.z));
                           this.tossAt = at;
                           this.tossTo = to;
                        }

                        this.seenAt = at;
                        this.seenTo = to;
                     }
                  }
               }
            }
         }

         this.stood = p;
         b.jumpAt = this.tossAt < 0L ? 0 : (int)Math.max(1L, this.tossAt - now);
         b.jumpX = this.tossTo.x;
         b.jumpY = this.tossTo.y;
         b.jumpZ = this.tossTo.z;
      }

      /** Reicht es so nicht mehr für alle Totems, weil er zu weit weg ist? Dann eine Enderperle hinterher, wenn es damit klar besser wird. all: gleich alle Würfe selbst durchprobieren. */
      private boolean toss(Planner b, boolean ok, long now, boolean all) {
         double have = ok ? b.worth() : 0.0;
         if (have > Math.min(b.goal, 3) - 0.4 || !this.pearls() || !this.cooled(now)) {
            return false;
         }

         long t0 = System.nanoTime();
         boolean there = mc.player.getMainHandItem().is(Items.ENDER_PEARL) && !Inv.changed();
         // Gründlich sucht der zweite Kern, außer gleich nach einer Explosion: Da zählt jeder Tick
         Planner.Toss tip = all || !Planner.helped() ? null : b.hint();
         if (tip == null && !all && !there && Planner.helped()) {
            return false;
         }

         Planner.Toss q = b.toss(1, false, tip), n = there ? b.toss(0, true, null) : null;
         double ms = (System.nanoTime() - t0) / 1.0E6;
         if (n != null && n.value > have + 0.25 && (q == null || n.value > q.value - 0.08 - this.haste(now))) {
            this.fling(n, now);
            log(String.format(Locale.ROOT, "Enderperle hinterher, sonst nur noch %.2f. %s", have, n));
            this.stall = this.idle = 0;
            this.preselect(Items.OBSIDIAN);
            return true;
         }

         if (q == null || q.value < have + 0.3) {
            if (TRACE) {
               log(String.format(Locale.ROOT, "Keine Perle, %.1f ms: %s", ms, b.failed));
            }

            return false;
         }

         log(String.format(Locale.ROOT, "Perle vorbereiten, %.1f ms, sonst nur noch %.2f. %s%s", ms, have, q, n == null ? "" : String.format(Locale.ROOT, ", jetzt wäre es %.2f", n.value)));
         this.draw(q);
         this.walkTo(b.goalX, b.goalY, b.goalZ, b.stop, true);
         return true;
      }

      /** Perle in die Hand und in die Richtung schauen, in die ich werfen will. */
      private void draw(Planner.Toss q) {
         if (!mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
            Inv.select(Inv.hotbar(Items.ENDER_PEARL));
         }

         long now = Inv.now();
         this.drawing = now - this.drawAt <= 2L ? this.drawing + 1 : 0;
         this.drawAt = now;
         float yaw = q.yaw, pitch = q.pitch;
         Rot.look(() -> Rot.far(yaw, pitch), Math.max(1400.0, this.speed.get()), 0.0, 26);
      }

      /** Je länger ich schon ziele, desto eher reicht auch ein fast so guter Wurf. Sonst sieht der nächste Tick immer etwas besser aus, und die Perle fliegt nie los. */
      private double haste(long now) {
         return now - this.drawAt <= 2L ? 0.03 * this.drawing : 0.0;
      }

      /** Wirft die Perle jetzt, und merkt sich, wann und wo ich lande. */
      private void fling(Planner.Toss q, long now) {
         // Was jetzt schon fliegt, ist an ihm vorbei und hat mit diesem Wurf nichts zu tun
         this.strays.clear();
         this.lostAt = 0;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ThrownEnderpearl t && t.getOwner() == mc.player) {
               this.strays.add(t.getId());
            }
         }

         Act.useItem(InteractionHand.MAIN_HAND);
         this.tossed = now;
         this.tossAt = now + q.at;
         this.tossTo = new Vec3(q.x, q.y, q.z);
         this.seenAt = -1L;
         this.stood = mc.player.position();
      }

      /** Kann ich in diesem Tick werfen? */
      private boolean cooled(long now) {
         int slot = Inv.hotbar(Items.ENDER_PEARL);
         return this.tossAt < 0L && now - this.tossed >= Pace.wait(20, true) - 1 && slot >= 0 && !mc.player.getCooldowns().isOnCooldown(Inv.get(slot));
      }

      /** Käme ich mit einer Perle zu ihm? Nicht, wenn er weit weg ist oder tief unten liegt. */
      private boolean leapable() {
         double up = this.enemy.getY() - mc.player.getY();
         return this.pearls() && mc.player.distanceTo(this.enemy) < 32.0F && up > -6.0 && up < 9.0;
      }

      /** Der beste Wurf zu ihm hin. Von manchen Seiten geht es nach dem Schlag besser weiter: Das rechnet er für höchstens so viele Seiten neu aus. */
      private Planner.Toss leap(Planner b, int in, boolean aimed, int more) {
         // Nach einem Wurf nehme ich das Totem, siehe first()
         int w = this.weapon(Inv.hotbar(Items.TOTEM_OF_UNDYING) >= 0 ? 1 : this.first());
         // Beim Wechseln lädt er wieder von vorne auf
         double wait = 19.0 / Math.max(0.5, 4.0 + (w < 0 ? 0.0 : Inv.attribute(Inv.get(w), EquipmentSlot.MAINHAND, Attributes.ATTACK_SPEED)));
         b.enemy = this.enemy;
         b.prot = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
         long now = Inv.now();
         Planner.Toss top = null;

         for (Planner.Toss q : b.leap(in, aimed, in + 2 + (int)Math.ceil(wait))) {
            if (q == null) {
               break;
            }

            Flight him = new Flight().from(Spots.ahead(this.enemy, q.hit));
            int side = Math.floorMod((int)Math.round(Math.atan2(q.z - him.z, q.x - him.x) / angle(1)), SIDES);
            if (now - this.worthAt[side] > 12L && more-- > 0) {
               this.worth[side] = this.dream(him, side, w, null);
               this.worthAt[side] = now;
            }

            int goal = Math.max(1, this.need());
            q.value += now - this.worthAt[side] > 12L ? 0.2 : 0.4 * Math.min(1.0, this.worth[side] / goal);
            if (top == null || q.value > top.value) {
               top = q;
            }
         }

         return top;
      }

      /** Zu Fuß käme ich nicht mehr oder viel zu spät an ihn heran: mit einer Perle zu ihm und dann neu schlagen. Wahr: Dieser Tick gehört ihr. */
      private boolean leap(long now) {
         Planner b = this.brain;
         if (this.tossAt >= 0L) {
            this.flying(b, now);
            if (this.tossAt >= 0L) {
               int w = this.weapon(this.first()), in = (int)Math.max(1L, this.tossAt - now);
               if (w >= 0 && w != Inv.selected()) {
                  Inv.select(w);
               }

               Flight f = Spots.ahead(this.enemy, Math.max(0, in + 1 - Spots.lag()));
               this.look(new Vec3(f.x, f.y + f.tall * 0.6, f.z));
               if (in <= 2) {
                  // Schon loslaufen: Der Sprint bleibt nach der Landung an
                  Press.hold(mc.options.keyUp, true);
                  this.walking = true;
                  this.dash(mc.player.getFoodData().getFoodLevel() > 6);
               } else {
                  this.stopWalk();
               }

               return true;
            }
         }

         if (!this.leapable() || !this.cooled(now) || this.onFoot() < 12) {
            return false;
         }

         // Beim Zielen laufe ich weiter auf ihn zu, höchstens bis an die Kante. Wird es so nichts, dann im Stehen
         b.walk = this.follow.value && (now - this.drawAt > 2L || this.drawing < 8);
         Planner.Toss q = this.leap(b, 1, false, 2), n = mc.player.getMainHandItem().is(Items.ENDER_PEARL) && !Inv.changed() ? this.leap(b, 0, true, 1) : null;
         if (TRACE && q == null && n == null) {
            log("Zu Fuß dauert es " + this.onFoot() + ", und kein Wurf bringt mich nah genug hin");
         }

         if (n != null && (q == null || n.value > q.value - 0.12 - this.haste(now))) {
            this.fling(n, now);
            log("Mit der Perle zu ihm, dann neu schlagen. " + n);
            int w = this.weapon(this.first());
            if (w >= 0) {
               Inv.select(w);
            }

            this.chase = this.charging = this.airborne = 0;
            return true;
         }

         if (q == null) {
            return false;
         }

         if (TRACE) {
            log("Perle zu ihm vorbereiten: " + q + String.format(Locale.ROOT, ". Blick %.1f %.1f, Hand %s, jetzt %s", mc.player.getYRot(), mc.player.getXRot(), mc.player.getMainHandItem().getItem(), n));
         }

         if (b.walk) {
            this.walkTo(b.goalX, b.goalY, b.goalZ, b.stop, true);
         } else {
            this.stopWalk();
         }

         this.draw(q);
         return true;
      }

      /** Mit Crystals geht gerade gar nichts mehr und zu Fuß dauert es zu lange: nicht warten, sondern gleich mit einer Perle zu ihm. */
      private boolean again(long now) {
         if (!this.twice() || !this.leapable() || !this.cooled(now) || this.onFoot() < 12 || this.leap(this.brain, 1, false, 2) == null || !this.retry("Zu Fuß komme ich nicht mehr hin")) {
            return false;
         }

         this.leap(now);
         return true;
      }

      /** Hole ich ihn bald ein, wenn er so weiterläuft? Fällt er tief hinunter oder rennt er mir davon, gibt es keinen zweiten Anlauf. */
      private boolean stays() {
         return this.onFoot() < 99;
      }

      /** In so vielen Ticks bin ich zu Fuß bei ihm, wenn er so weiterläuft. 99: Ich hole ihn nicht ein. */
      private int onFoot() {
         // Eine Wand oder ein Loch dazwischen: Der Weg außen herum zählt, und ohne Weg komme ich gar nicht hin
         int way = this.detour ? this.walker.ahead().size() * 4 : 0;
         if (this.step == HIT && this.lost > 0) {
            return 99;
         }

         // Auf längeren Strecken springe ich mit, das ist schneller
         double run = (mc.player.distanceTo(this.enemy) > 5.0F ? 0.33 : 0.27) * mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / (mc.player.isSprinting() ? 0.13 : 0.1);

         Flight s = Spots.ahead(this.enemy, 0);

         for (int k = 0; k <= 44; k++) {
            Flight f = Spots.ahead(this.enemy, k);
            if (f.ground) {
               // Noch steht er oben an der Kante: Ob er wirklich hinuntergeht, weiß keiner
               double y = s.ground && f.y < s.y - 1.05 ? s.y : f.y;
               // Zwei Blöcke höher reicht mein Arm noch, drei tiefer kann ich ohne Schaden hinterher
               if (y - mc.player.getY() > 2.05 || mc.player.getY() - y > 3.05) {
                  return 99;
               }

               if (Math.hypot(f.x - mc.player.getX(), f.z - mc.player.getZ()) < 2.8 + run * Math.max(0, k - 3)) {
                  return Math.max(k, Math.min(98, way));
               }
            }
         }

         return 99;
      }

      /** Von hier geht es nicht: noch einmal ran und richtig schlagen, höchstens zweimal. */
      private boolean retry(String why) {
         if (!this.twice() || this.gems() < 1 || this.land.value && this.blown > 0) {
            // Nach dem ersten Knall noch einmal hochschlagen hieße: Er war dazwischen am Boden. Alles soll aber in einem Flug gehen
            return false;
         }

         boolean walk = this.tries < 2 && mc.player.distanceTo(this.enemy) <= 13.0F && Math.abs(this.enemy.getY() - mc.player.getY()) <= 3.05 && this.stays();
         if (!walk && (this.tries >= 4 || !this.leapable())) {
            return false;
         }

         this.tries++;
         log(why + ", ich laufe noch einmal ran und schlage neu");
         this.restart();
         return true;
      }

      /** Alles auf Anfang für einen neuen Schlag. */
      private void restart() {
         this.vent = null;
         this.rooms = null;
         this.blank = 0;
         this.lost = 0;
         this.circling = 0;
         this.side = -1;
         java.util.Arrays.fill(this.worthAt, -100L);
         this.stopWalk();
         this.brain.reset();
         this.step = HIT;
         this.timer = 0;
         this.life = 0;
         this.idle = 0;
         this.standing = this.grounded = 0;
         this.flown = false;
         this.weak = false;
         this.charging = 0;
         this.airborne = 0;
         this.chase = 0;
         this.swings = 0;
         this.stones = 0;
         this.stall = 0;
         this.misses = 0;
      }

      /** Alles, was für den Plan sonst noch zählt: Einstellungen, mein Leben, meine Waffe, was schon liegt. */
      private void feed(Planner b, long now, int lag) {
         b.first = this.blown == 0;
         b.weaken = this.pops == 0 && this.hopes.isEmpty();
         b.gapObs[0] = b.gapObs[1] = b.gapCry[0] = b.gapCry[1] = (int)this.setGap.get();
         b.gapBlow[0] = b.gapBlow[1] = (int)this.blowGap.get();
         b.mine0 = this.safe.value ? Dmg.health(mc.player) : -1.0F;
         b.saves = this.lives();
         b.myProt = Dmg.protectedFor(mc.player);
         float shield = Dmg.shield(mc.player);
         b.myLast = shield >= 1000.0F ? 0.0F : shield;
         int w = this.weapon(new int[]{3, 4, 0}[this.hit2.value]);
         // Sprinte ich für den Server noch, muss ich erst einen Schritt lang aufhören. Und schaue ich woandershin, muss ich mich erst zu ihm drehen
         b.hitIn = w < 0 ? 99 : Math.max(w == Inv.selected() && !Inv.changed() && !Act.sprints() ? 0 : 1, this.turnIn());
         // Zwischen zwei Crystals reicht ein Schlag. Jeder weitere kostet nur wieder eine halbe Sekunde
         b.strike = w < 0 || now < this.noSwing || this.swings > 0 ? 0.0F : rawHit(w);
         b.charge = w < 0 ? 5.0 : 20.0 / Math.max(0.5, 4.0 + Inv.attribute(Inv.get(w), EquipmentSlot.MAINHAND, Attributes.ATTACK_SPEED));
         b.rested = (int)Math.min(99L, now - this.lastAttack);
         b.like = this.always.value ? LIKE : -0.02;
         b.hurry = HURRY;
         b.brisk = BRISK;
         b.quick = this.swings > 0;
         b.calm = CALM;
         b.popped = this.blown > 0 && (this.pops > 0 || !this.hopes.isEmpty());
         this.crystals(b, now, lag);
         b.walk = this.follow.value;
         b.keys = this.keys;
         b.steady = this.chasing ? this.steady : 0;
         b.land = this.land.value;
         b.blocks = this.rocks();
         b.gems = this.gems();
         b.stones = this.stones;
         b.enough = this.dtap ? 1 : 2;
         b.stone = this.dtap ? STONE * 0.25 : STONE;
         b.aside = !this.dtap;
         b.sure = STEADY && this.rotate.value;
         b.aims = this.rotate.value && (AIMS || Act.wary());
         b.tossIn = this.pearls() ? (int)Math.max(0L, this.tossed + Pace.wait(20, true) - 1 - now) : 999;
      }

      /** So viele Ticks dauert es, bis ich ihn anschaue. */
      private int turnIn() {
         return !this.rotate.value || this.enemy == null || Act.looksAt(this.enemy) ? 0 : Rot.angleTo(this.enemy.getBoundingBox().getCenter()) < 65.0 ? 1 : 2;
      }

      /** Darf und kann ich Enderperlen werfen? Die Landung tut etwas weh. */
      private boolean pearls() {
         return this.pearl.value && this.rotate.value && Inv.hotbar(Items.ENDER_PEARL) >= 0 && (Dmg.health(mc.player) > 5.5F || this.lives() > 0);
      }

      /** So oft fängt mich noch ein Totem auf: das in der Nebenhand, die in der Hotbar und die, die Auto Totem nachlegt. */
      private int lives() {
         int n = mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0;
         boolean more = Modules.get(Combat.AutoTotem.class).enabled();

         for (int i = 0; i < (more ? 36 : 9); i++) {
            n += Inv.get(i).is(Items.TOTEM_OF_UNDYING) ? 1 : 0;
         }

         return n;
      }

      /** Geht ein Crystal gerade mit bloßer Hand kaputt? Mit Schwäche nicht. */
      private static boolean bare() {
         MobEffectInstance weak = mc.player.getEffect(MobEffects.WEAKNESS), strong = mc.player.getEffect(MobEffects.STRENGTH);
         return weak == null || 1.0 + (strong == null ? 0.0 : 3.0 * (strong.getAmplifier() + 1)) - 4.0 * (weak.getAmplifier() + 1) > 0.0;
      }

      /** Womit ich diesen Crystal sprenge: ein Platz in der Hotbar, -1: egal womit. */
      private int striker(Planner b, Planner.Shot s) {
         if (!bare()) {
            return Inv.hotbar(i -> i.is(ItemTags.SWORDS) || i.is(ItemTags.AXES));
         }

         if (mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
            return -1;
         }

         boolean sure = this.blown == 0 || this.need() <= 1, more = false;

         for (int i = 1; i < b.shots && !sure; i++) {
            more |= !b.plan[i].hit;
         }

         // Beim ersten und beim letzten immer, sonst nur, wenn es für mich eng wird. Steht danach keiner mehr im Plan, kann das schon der letzte sein
         boolean want = this.shield.value && (sure || !more);
         if (this.shield.value && !sure && spare() == 1 && mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && (more || b.worth() > 1.4 && s.mine > Dmg.health(mc.player) - 1.0F)) {
            // Das letzte aus der Hotbar ist für den letzten Crystal, bis dahin reicht das in der Nebenhand. Der kommt vielleicht erst nach einer Perle
            return -1;
         }

         return want || s.mine > Dmg.health(mc.player) - 4.0F ? Inv.hotbar(Items.TOTEM_OF_UNDYING) : -1;
      }

      /** Totems in der Hotbar. */
      private static int spare() {
         int n = 0;

         for (int i = 0; i < 9; i++) {
            n += Inv.get(i).is(Items.TOTEM_OF_UNDYING) ? 1 : 0;
         }

         return n;
      }

      /** Schon in die Hand nehmen, womit ich den Crystal gleich sprenge. false: Es ist egal, womit. */
      private boolean arm(Planner b, Planner.Shot s) {
         int w = this.striker(b, s);
         if (w >= 0 && w != Inv.selected()) {
            Inv.select(w);
         }

         return w >= 0 || mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING);
      }

      // ---- Warmrechnen

      private static final int WARM = 160;
      private static int warm;
      private Planner coach;

      /**
       * Rechnet nach dem Beitreten ein paar gedachte Kämpfe an meiner Stelle durch, möglichst nebenher auf einem zweiten Kern.
       * Neuen Code führt Java am Anfang sehr langsam aus, sonst würde das Spiel beim ersten echten Schlag kurz hängen.
       */
      private void warm() {
         if (warm >= WARM || !mc.player.onGround()) {
            return;
         }

         boolean aside = Planner.helped();
         if (this.coach == null) {
            this.coach = aside ? Planner.coach() : this.scout;
         }

         Planner b = this.coach;
         if (b.busy()) {
            return;
         }

         int n = warm++;
         double a = n * 2.4, x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
         Flight him = new Flight().at(x, y, z);
         him.ground = true;
         him.vy = Flight.REST;
         b.width = n < 30 ? 1 : n < 60 ? 2 : n < 100 ? 3 : 5;
         b.then = Math.min(b.width, 4);
         b.last3 = Math.min(b.width, 3);
         b.enemy = mc.player;
         this.feed(b, Inv.now(), 2);
         b.blocks = b.gems = 64;
         b.goal = n < 10 ? 1 : n < 30 ? 2 : 3;
         b.health = 14.0F;
         b.prot = Pace.gap();
         b.last = 1.0F;
         b.obsIn = b.cryIn = 1;
         b.first = true;
         b.rested = 0;
         b.block = 4.5;
         b.reach = 3.0;
         Vec3 from = new Vec3(x + Math.cos(a) * 2.7, y, z + Math.sin(a) * 2.7);

         try {
            if (aside) {
               b.train(him, from, 0.5);
            } else {
               b.imagine(him, from, 0.5, null);
               b.reset();
            }
         } catch (RuntimeException e) {
            MethodClient.LOG.error("T-Tap rechnet falsch", e);
            warm = WARM;
         }

         if (warm >= WARM) {
            this.coach = null;
         }
      }

      // ---- Vor dem ersten Schlag: die beste Seite

      private static final int SIDES = 16;
      private static final boolean NOSIDE = Boolean.getBoolean("methodclient.noside");
      private final Planner scout = new Planner();
      private final double[] worth = new double[SIDES];
      private final long[] worthAt = new long[SIDES];
      private int circling;
      /** Ist er beim ersten Schlag vor mir weggerannt, und seit wann steht er wieder am Boden? */
      private boolean fled;
      private long down = -1L;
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

         double y = mc.player.getY();
         for (int k = 1; k <= Math.abs(d) * 3; k++) {
            double a = angle(from) + k * Integer.signum(d) * angle(1) / 3.0, x = him.x + Math.cos(a) * 2.9, z = him.z + Math.sin(a) * 2.9;
            // Auch dazwischen: Ein einzelnes Loch passt sonst genau zwischen zwei Seiten
            double f = k % 3 == 0 ? floor(x, y, z) : Grid.MAIN.floor(x - 0.2, y + 1.05, z - 0.2, x + 0.2, y + 1.5, z + 0.2, 2.3);
            if (Double.isNaN(f) || f < y - 1.2) {
               return -1;
            }
         }

         return Math.abs(d);
      }

      private boolean gets(Flight him, int from, int to) {
         int d = this.around(him, from, to);
         return d >= 0 && this.arrive(to, 4 * d) < 99;
      }

      /** In so vielen Ticks bin ich an dieser Seite, wenn er so weiterläuft, frühestens nach least. Hole ich ihn nicht ein: 99. */
      private int arrive(int to, int least) {
         double run = 0.27 * mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / (mc.player.isSprinting() ? 0.13 : 0.1);
         double x = Math.cos(angle(to)) * 2.9 - mc.player.getX(), z = Math.sin(angle(to)) * 2.9 - mc.player.getZ();

         for (int k = Math.max(1, least); k <= 36; k++) {
            Flight f = Spots.ahead(this.enemy, k);
            if (Math.hypot(f.x + x, f.z + z) <= 0.4 + run * k) {
               return k;
            }
         }

         return 99;
      }

      /**
       * Rechnet jeden Tick für eine Seite aus, wie weit es nach einem Schlag von dort geht. Klappt es von woanders klar besser,
       * zum Beispiel weg vom Loch, laufe ich dahin. Wahr, solange ich noch unterwegs bin.
       */
      private boolean circle(int weapon) {
         // Nach einer Perle stehe ich schon auf der Seite, die ich wollte
         if (NOSIDE || !this.around.value || !this.follow.value || this.circling > 45 || this.detour || !mc.player.onGround() || Inv.now() - this.landed < 25L) {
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
         if (!soon.ground) {
            this.down = -1L;
         } else if (this.down < 0L) {
            this.down = now;
         }

         // Auch quer zu mir: Bis ich fertig gerechnet habe, ist er sonst weg. Gerade erst gelandet rennt er wohl weiter wie vorher
         boolean leaves = run > 0.1 || run > -0.1 && Math.hypot(then.x - soon.x, then.z - soon.z) > 0.6 || this.fled && now - this.down < 5L;

         long t0 = System.nanoTime();

         // So viele Seiten, wie in diesen Tick passen, ohne dass das Bild hängt
         for (int n = 0; n == 0 || next >= 0 && n < 4 && (Planner.waits() || System.nanoTime() - t0 < 3000000L); n++) {
            next = -1;

            for (int i = 0; i < SIDES && next < 0; i++) {
               int j = Math.floorMod(here + (i % 2 == 0 ? i / 2 : -(i + 1) / 2), SIDES);
               if (now - this.worthAt[j] > (j == here ? 3L : 15L)) {
                  next = j;
               }
            }

            if (next >= 0) {
               this.worth[next] = this.dream(him, next, weapon, null);
               this.worthAt[next] = now;
            }
         }

         int goal = Math.max(1, this.need()), best = here;
         double top = now - this.worthAt[here] > 15L ? 0.0 : this.worth[here] + 0.4;
         if (top - 0.4 > goal - 0.4 || leaves && this.worth[here] > 0.9 && now - this.worthAt[here] <= 15L) {
            return false;
         }

         for (int j = 0; j < SIDES; j++) {
            if (j != here && now - this.worthAt[j] <= 15L && this.worth[j] > top) {
               int d = this.around(him, here, j);
               double v = d < 0 ? 0.0 : this.worth[j] - 0.02 * this.arrive(j, 4 * d) + (j == this.side ? 0.15 : 0.0);
               if (v > top) {
                  top = v;
                  best = j;
               }
            }
         }

         if (best != here && this.netted()) {
            // Im Netz komme ich kaum vom Fleck
            best = here;
         }

         if (best == here) {
            // Noch nicht alles gerechnet: kurz stehen bleiben und weiterrechnen
            this.circling++;
            if (next < 0 || leaves || this.circling >= 10 || this.worth[here] >= goal - 1.0) {
               return false;
            }

            this.stopWalk();
            return true;
         }

         if (best != this.side) {
            log(String.format(Locale.ROOT, "Von hier %.2f, von Seite %d aus %.2f: laufe herum", this.worth[here], best - here, this.worth[best]));
         }

         this.side = best;
         this.circling++;
         int d = Math.floorMod(best - here, SIDES);
         d = d > SIDES / 2 ? d - SIDES : d;
         // Immer nur zwei Seiten weiter, sonst liefe ich durch ihn durch. Klebt er an mir, laufe ich gleich ganz dorthin: er kommt hinterher und steht dann richtig
         int step = far < 1.3 && run < 0.05 ? d : Math.max(-2, Math.min(2, d));
         double a = angle(here + step);
         this.stopWalk();
         this.walkTo(him.x + Math.cos(a) * 3.1, him.y, him.z + Math.sin(a) * 3.1, 0.3, false);
         if (TRACE) {
            Vec3 v = mc.player.getDeltaMovement();
            log(String.format(Locale.ROOT, "Herum: ich %.2f %.2f %.2f v %.2f %.2f %s, nach %.2f %.2f, er %.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ(), v.x, v.z, mc.player.onGround() ? "Boden" : "Luft", him.x + Math.cos(a) * 3.1, him.z + Math.sin(a) * 3.1, him.x, him.y, him.z));
         }

         return true;
      }

      /** Hänge ich in einem Spinnennetz? */
      private boolean netted() {
         return netted(mc.player.getX(), mc.player.getY(), mc.player.getZ());
      }

      private static boolean netted(double x, double y, double z) {
         BlockPos p = BlockPos.containing(x, y + 0.01, z);
         return Act.state(p).is(net.minecraft.world.level.block.Blocks.COBWEB) || Act.state(p.above()).is(net.minecraft.world.level.block.Blocks.COBWEB);
      }

      /** Rechnet nebenher aus, was ein neuer Schlag bringt, wenn er wieder steht: jeden Tick von einer anderen Seite. */
      private void outlook(long since, int goal) {
         if (since >= 1L && since <= 3L && goal > 1 && this.twice() && this.tries < 2 && this.top < 0.9) {
            this.next = Math.max(this.next, this.anew(since == 1L ? 0 : since == 2L ? 1 : -1));
         }
      }

      /** So viele Pops brächte ein neuer Schlag, sobald er wieder steht. side: 0 von meiner Seite aus, sonst daneben. */
      private double anew(int side) {
         int k = 1;
         while (k < 40 && !Spots.ahead(this.enemy, k).ground) k++;

         Flight him = new Flight().from(Spots.ahead(this.enemy, k));
         if (!him.ground || him.y - mc.player.getY() > 2.05 || mc.player.getY() - him.y > 3.05) {
            return 0.0;
         }

         int here = Math.floorMod((int)Math.round(Math.atan2(mc.player.getZ() - him.z, mc.player.getX() - him.x) / angle(1)), SIDES);
         double v = this.dream(him, here + side, this.weapon(this.first()), null);
         if (TRACE) {
            log(String.format(Locale.ROOT, "Neuer Schlag brächte %.2f", v));
         }

         return v;
      }

      /** Der Rechner für alles, was nur ausprobiert wird, mit dem Stand von jetzt. */
      private Planner scout() {
         Planner b = this.scout;
         b.width = 3;
         b.then = 3;
         b.last3 = 2;
         b.enemy = this.enemy;
         this.feed(b, Inv.now(), Spots.lag());
         return b;
      }

      /** Hier macht ein Crystal gerade Platz: Unter einer Decke oder im Loch hebt ihn sonst kein Schlag hoch. */
      private BlockPos vent;
      private long ventAt;
      /** Wie oft schon Platz gemacht wurde, und wie oft es gerade nicht weiterging. */
      private int vents, stuck;
      /** Welche Stellen dafür infrage kommen, wie weit ich damit bin, und die beste bisher. */
      private List<Planner.Shot> rooms;
      private int room;
      private double roomTop;
      private Planner.Shot roomBest;

      /** Von keiner Seite geht etwas, auch nicht nach dem letzten Schlag. Macht ein Crystal genug Platz, dass es danach geht, kommt der zuerst. */
      private boolean vent(long now, int weapon) {
         if (this.tries < 1 || this.vents > 2 || this.top > 0.5 || !this.twice() || !mc.player.onGround() || this.gems() < 2) {
            return false;
         }

         Flight him = Spots.ahead(this.enemy, 0);
         boolean none = him.ground && Dmg.protectedFor(this.enemy) < 9;

         int here = Math.floorMod((int)Math.round(Math.atan2(mc.player.getZ() - him.z, mc.player.getX() - him.x) / angle(1)), SIDES);
         Flight then = Spots.ahead(this.enemy, 3);
         boolean runs = Math.hypot(then.x - him.x, then.z - him.z) > 0.3;

         for (int i = 0; i < SIDES && none; i++) {
            int d = Math.floorMod(i - here, SIDES);
            // Läuft er, zählen nur die Seiten, an die ich auch rechtzeitig komme. Für die auf seiner anderen Seite reicht dann die Zeit nicht
            none = now - this.worthAt[i] <= 40L ? this.worth[i] < 0.6 || d > 0 && !this.gets(him, here, i) : runs && Math.min(d, SIDES - d) > 1;
         }

         if (!none) {
            this.rooms = null;
            return false;
         }

         if (this.rooms == null) {
            Planner b = this.scout();
            b.health = this.effHealth(this.enemy);
            b.prot = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
            b.last = Dmg.shield(this.enemy);
            b.obsIn = b.cryIn = 1;
            b.goal = 1;
            b.walk = false;
            b.block = mc.player.blockInteractionRange();
            b.reach = mc.player.entityInteractionRange();
            this.rooms = b.clear(null, 5);
            this.room = 0;
            this.roomTop = 0.0;
            this.roomBest = null;
            this.stopWalk();
            log("Nichts hebt ihn hoch. Platz machen könnten: " + this.rooms);
         }

         long t0 = System.nanoTime();
         // Läuft er, muss es schnell gehen: Dann zählt nur die Seite, auf der ich schon bin
         int sides = runs ? 1 : 3;

         while (this.room < this.rooms.size() * sides && this.roomTop < 1.5) {
            if (System.nanoTime() - t0 > 3000000L && !Planner.waits()) {
               return true;
            }

            Planner.Shot s = this.rooms.get(this.room / sides);
            int n = this.room++ % sides;
            double v = this.dream(him, here + (n == 0 ? 0 : n == 1 ? SIDES / 4 : -SIDES / 4), weapon, new Vec3(s.spot.cx, s.spot.cy, s.spot.cz));
            if (v > this.roomTop) {
               this.roomTop = v;
               this.roomBest = s;
            }
         }

         this.rooms = null;
         if (this.roomTop < 0.9) {
            log(String.format(Locale.ROOT, "Platz machen bringt nichts: %.2f", this.roomTop));
            // Läuft er, sieht es ein paar Blöcke weiter wieder anders aus
            this.vents = runs ? this.vents + 1 : 9;
            return false;
         }

         log(String.format(Locale.ROOT, "Erst Platz machen bei %s, danach %.2f", this.roomBest.spot, this.roomTop));
         this.vents++;
         this.vent = this.roomBest.spot.pos();
         this.ventAt = now;
         this.stuck = 0;
         this.brain.reset();
         this.stopWalk();
         this.step = OBS;
         this.smart();
         return true;
      }

      /** Obsidian, Crystal und sprengen wie sonst auch, nur an dieser einen Stelle. Danach kommt der neue Schlag. */
      private void venting(long now, int lag) {
         Planner b = this.brain;
         b.enemy = this.enemy;
         b.goal = 1;
         b.health = this.effHealth(this.enemy);
         b.prot = this.waitHurt.value ? Dmg.protectedFor(this.enemy) : 0;
         b.last = Dmg.shield(this.enemy);
         b.obsIn = this.ready(Items.OBSIDIAN) ? 0 : 1;
         b.cryIn = this.ready(Items.END_CRYSTAL) ? 0 : 1;
         this.feed(b, now, lag);
         b.walk = false;
         b.block = mc.player.blockInteractionRange();
         b.reach = mc.player.entityInteractionRange();
         this.stopWalk();
         int before = this.blown;
         if (b.clear(this.vent, 1).isEmpty()) {
            this.stuck++;
         } else {
            this.play(b, b.plan[0]);
         }

         if (this.step >= 0 && (this.blown > before || this.stuck > 4 || now - this.ventAt > 25L)) {
            boolean did = this.blown > before;
            log(did ? "Platz gemacht, jetzt neu schlagen" : "Platz machen klappt hier nicht");
            this.blown = before;
            this.tries = Math.min(this.tries, 1);
            this.restart();
            // Die Blöcke verschwinden erst, wenn der Server es sagt
            this.timer = did ? lag + 2 : 0;
         }
      }

      /** So viele Pops sind nach einem Schlag von dieser Seite zu erwarten. blast: Hier hat vorher ein Crystal Platz gemacht, sonst null. */
      private double dream(Flight him, int from, int weapon, Vec3 blast) {
         double a = angle(from), x = him.x + Math.cos(a) * 2.7, z = him.z + Math.sin(a) * 2.7, y = floor(x, mc.player.getY(), z);
         if (Double.isNaN(y) && him.y < mc.player.getY() - 1.0) {
            // Er steht tiefer: dann von dort unten aus
            y = floor(x, him.y, z);
         }

         if (Double.isNaN(y) || netted(x, y, z) && !this.netted()) {
            return 0.0;
         }

         Planner b = this.scout();
         float raw = weapon < 0 ? 1.0F : rawHit(weapon);
         b.health = this.effHealth(this.enemy) - Dmg.reduce(this.enemy, raw);
         b.prot = this.waitHurt.value ? Pace.gap() : 0;
         b.last = raw;
         b.obsIn = b.cryIn = 1;
         b.first = true;
         b.rested = 0;
         b.goal = Math.min(Math.max(1, this.need()), this.gems());

         try {
            return b.goal <= 0 ? 0.0 : b.imagine(him, new Vec3(x, y, z), this.sprints() ? Math.max(0.5, Spots.extraKnock()) : Spots.extraKnock(), blast);
         } catch (RuntimeException e) {
            MethodClient.LOG.error("T-Tap rechnet falsch", e);
            return 0.0;
         }
      }

      /** Dem Plan alle Crystals melden, die stehen oder gleich auftauchen. Gerade gesprengte reißen die anderen mit, das Bild weiß es nur noch nicht. */
      private void crystals(Planner b, long now, int lag) {
         b.clearCrystals();
         boolean late = this.blown > 0 && now - this.lastBlast < lag;

         for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EndCrystal && e.isAlive() && e.getId() != this.brokenId && !late && e.distanceToSqr(mc.player) < 100.0) {
               BlockPos on = e.blockPosition().below();
               b.crystal(e.getX(), e.getY(), e.getZ(), 0);
               this.placed.remove(on);
               if (this.missed.remove(on)) {
                  // Kam nur viel später als sonst: Er zählt doch
                  this.mine.add(on);
                  this.used++;
               }
            }
         }

         // Taucht er nicht auf, hat der Server ihn abgelehnt: gleich noch einmal
         if (this.placed.entrySet().removeIf(t -> this.refused(t.getKey(), now - t.getValue(), lag) && this.back(t.getKey()))) {
            log(String.format(Locale.ROOT, "Der Crystal kam nicht, Luft war %.2f", this.gapAt));
         }

         // Den hat jemand anders gesprengt: Er ist trotzdem weg
         this.mine.removeIf(p -> !this.placed.containsKey(p) && Act.crystalOn(p) == null);

         this.placed.forEach((p, t) -> b.crystal(p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, (int)Math.max(1L, t + lag - now)));
      }

      /** Der Crystal ist nicht da. Wurde er wirklich abgelehnt, oder braucht nur die Antwort länger? Das steht erst fest, wenn der Server den Klick bestätigt hat. */
      private boolean refused(BlockPos p, long age, int lag) {
         return Spots.confirms() ? Spots.done(this.clicks.getOrDefault(p, 0)) : age > lag + 3;
      }

      /** Diesen Crystal hat der Server nicht angenommen, also ist er noch im Inventar. */
      private boolean back(BlockPos p) {
         if (this.mine.remove(p)) {
            this.used--;
            this.missed.add(p);
            this.refusals++;
            Act.doubt();
         }

         return true;
      }

      private boolean ready(Item i) {
         return !Inv.blocked() && (mc.player.getMainHandItem().is(i) || mc.player.getOffhandItem().is(i) || Inv.can(Inv.hotbar(i)));
      }

      /** Mein Crystal auf diesem Obsidian, aber nicht der, den ich gerade schon gesprengt habe. */
      private EndCrystal fresh(BlockPos p) {
         EndCrystal c = Act.crystalOn(p);
         return c == null || c.getId() == this.brokenId ? null : c;
      }

      /** Den nächsten Schritt machen, oder wenn er noch nicht dran ist, schon hinschauen und das Richtige in die Hand nehmen. */
      private void play(Planner b, Planner.Shot s) {
         this.mark(b);
         if (s.hit) {
            this.step = AIR;
            this.swing(b, s.at);
            return;
         }

         BlockPos p = s.spot.pos();
         if (!Act.crystalBase(p)) {
            this.step = OBS;
            this.lay(b, p, s.obs);
         } else if (this.fresh(p) == null && !this.placed.containsKey(p)) {
            this.step = CRY;
            this.put(b, p, s.cry);
         } else {
            this.step = BREAK;
            Planner.Shot n = b.shots > 1 ? b.plan[1] : null;
            // Bis es knallt, ist noch Zeit: den nächsten Obsidian schon hinlegen. Den für den dritten Crystal nicht: Erst nach dem zweiten Knall weiß man, ob der alte nicht doch reicht
            if (n != null && !n.hit && n.obs >= 0 && n.obs < s.at && this.blown == 0 && !Act.crystalBase(n.spot.pos())) {
               this.lay(b, n.spot.pos(), n.obs);
            } else {
               this.burst(b, s, p);
            }
         }
      }

      /** Für die Platzier-Anzeige: alle Stellen aus dem Plan, in der Reihenfolge, in der es knallt. */
      private void mark(Planner b) {
         for (int i = 0, n = this.blown; i < b.shots; i++) {
            if (!b.plan[i].hit) {
               BlockPos p = b.plan[i].spot.pos();
               n++;
               if (!Act.crystalBase(p)) {
                  Marks.plan(this, Marks.OBSIDIAN, n, p);
               }

               Marks.plan(this, Marks.CRYSTAL, n, p.above());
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

            this.meet(b, n.at);
            return;
         }

         boolean there = Act.crystalBase(n.spot.pos());
         this.preselect(there ? Items.END_CRYSTAL : Items.OBSIDIAN);
         this.look(this.where(b, n.spot.pos(), there, there ? n.cry : n.obs), there ? n.cry : n.obs);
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
         this.look(to, 0);
      }

      /** So viele Ticks vor dem Klick ist der Blick da, wenn die Zeit reicht: über einen, dann kennt ihn auch der Server schon. Nach jedem Klick etwas anders, sonst sähe jede Drehung gleich aus. */
      private double early = 1.2;

      /** Dreht dorthin. in: So viele Ticks ist noch Zeit bis zum Klick, die nutze ich aus, statt hinzuspringen und dann zu warten. */
      private void look(Vec3 to, int in) {
         if (this.rotate.value) {
            if (this.tossAt >= 0L) {
               // Die Perle ist noch unterwegs: schon so schauen, wie es nach der Landung passt
               Vec3 by = to.subtract(this.tossTo.add(0.0, mc.player.getEyeHeight(), 0.0));
               Rot.look(() -> mc.player.getEyePosition().add(by), this.turn(), 0.0, 26);
               return;
            }

            Rot.look(() -> to, this.turn(), 0.0, 26, Math.max(0.0, in - this.early));
            Rot.stride(this.brain.stride());
         }
      }

      /** Nur für den Test: wo ich ihn sehe und wo ich ihn in den nächsten Ticks sehen sollte. */
      private String picture(Planner b) {
         StringBuilder s = new StringBuilder(String.format(Locale.ROOT, "Bild %.3f %.3f %.3f", this.enemy.getX(), this.enemy.getY(), this.enemy.getZ()));

         for (int k = 1; k <= 4; k++) {
            AABB a = b.seen(k);
            s.append(String.format(Locale.ROOT, " | %.3f %.3f %.3f", (a.minX + a.maxX) / 2.0, a.minY, (a.minZ + a.maxZ) / 2.0));
         }

         return s.toString();
      }

      /** Nur für den Test: Warum geht hier kein Klick, obwohl er so geplant war? */
      private String why(Planner b, BlockPos p) {
         Vec3 e = mc.player.getEyePosition(), g = b.eyes(0);
         BlockHitResult free = Act.legitHit(p, false), far = Act.legitHit(p, false, e, 9.0), there = Act.legitHit(p, false, g);
         return String.format(Locale.ROOT, ", Auge %.2f %.2f %.2f, gedacht %.2f %.2f %.2f, ohne Wesen %s, weiter weg %s, von gedacht %s", e.x, e.y, e.z, g.x, g.y, g.z, free != null, far != null, there != null);
      }

      private static final int THINK = Integer.getInteger("methodclient.denken", 2), WAIT = Integer.getInteger("methodclient.kurzwarten", 1);
      private static final boolean AWAIT = !Boolean.getBoolean("methodclient.sofort");

      private void lay(Planner b, BlockPos p, int in) {
         InteractionHand hand = Crystal.hold(Items.OBSIDIAN);
         if (hand == null) {
            this.abort("Kein Obsidian in der Hotbar");
            return;
         }

         if (this.stones == 0 && Inv.now() - this.hitAt < (b.sound ? WAIT : THINK)) {
            // Gleich nach dem Schlag rechnet er noch: Erst wenn der Plan steht, dreht sich die Kamera, sonst schwenkt sie sofort wieder woandershin
            log("Obsidian " + p.toShortString() + ": noch am Rechnen");
            return;
         }

         BlockHitResult h = Act.legitHit(p, true);
         if (h == null) {
            if (in <= 0) {
               log("Hier geht gerade kein Klick: " + p.toShortString() + (TRACE ? this.why(b, p) : ""));
               b.avoid(p, 3);
            }

            this.look(this.where(b, p, false, in), in);
            return;
         }

         // Beim Klick bin ich schon weiter und er vielleicht im Weg: gleich dahin schauen, wo es dann geht
         BlockHitResult soon = in > 0 ? Act.legitHit(p, b.eyes(in), b.seen(in)) : null;
         this.look((soon != null ? soon : h).getLocation(), in);
         BlockHitResult on = this.rotate.value ? Act.aimed(p) : h;
         if (in <= 0 && b.patient) {
            // Reicht auch später noch: solange weiterrechnen
            log("Obsidian " + p.toShortString() + " kann noch warten");
         } else if (in <= 0 && (b.aims || b.brief) && this.rotate.value && on != null && !Act.known(on)) {
            log("Obsidian: Der Server kennt den Blick noch nicht" + (b.aims ? "" : ", und es ist noch Zeit"));
         } else if (in <= 0 && !Inv.blocked() && on != null) {
            if (Act.use(on, hand)) {
               log("Obsidian gesetzt bei " + p.toShortString());
               this.early = 1.05 + Math.random() * 0.5;
               this.stones++;
               this.laid.add(p.immutable());
               this.stall = 0;
               // War das schon der für den nächsten Crystal, wird jetzt erst einmal der gesprengt, der noch steht
               if (this.step != BREAK || !this.arm(b, b.plan[0])) {
                  this.preselect(Items.END_CRYSTAL);
               }

               BlockHitResult up = this.step != BREAK && this.rotate.value ? Act.crown(p, b.eyes(1), false) : null;
               if (up != null) {
                  // Gleich oben auf den neuen Obsidian schauen: Der Crystal und der Schlag danach gehen von dort ohne Drehung
                  this.look(up.getLocation(), 1);
               }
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
         if (this.refusals >= REFUSALS) {
            // Da steht für den Server noch etwas, das ich nicht sehe: nicht immer wieder dagegen klicken
            this.abort("Der Server nimmt hier keine Crystals an");
            return;
         }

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

            this.look(this.where(b, p, true, in), in);
            return;
         }

         BlockHitResult on = this.rotate.value ? Act.under(p) : h;
         boolean good = on != null && Act.firm(on);
         // Liegt das Fadenkreuz schon richtig, bleibt es da. Am besten so, dass auch der Schlag danach ohne Drehung trifft
         BlockHitResult up = good && Act.over(p, mc.player.getEyePosition(), on.getLocation()) ? on : Act.crown(p, mc.player.getEyePosition(), true);
         this.look((up != null ? up : good ? on : h).getLocation(), in);
         if (in <= 0 && b.patient) {
            log("Crystal " + p.toShortString() + " kann noch warten");
         } else if (in <= 0 && (b.aims || b.brief) && this.rotate.value && on != null && !Act.known(on)) {
            log("Crystal: Der Server kennt den Blick noch nicht" + (b.aims ? "" : ", und es ist noch Zeit"));
         } else if (in <= 0 && !Inv.blocked() && on != null) {
            if (Act.use(on, hand)) {
               log("Crystal gesetzt bei " + p.toShortString());
               this.early = 1.05 + Math.random() * 0.5;
               this.placed.put(p, Inv.now());
               this.clicks.put(p, Spots.click());
               this.mine.add(p.immutable());
               this.used++;
               // Wurde hier schon einer abgelehnt, ist das jetzt ein neuer: Sonst zählt er doppelt, sobald er auftaucht, und danach ist zu früh Schluss
               this.missed.remove(p);
               this.gapAt = b.gap(p);
               this.stall = 0;
               Planner.Shot n = b.shots > 1 ? b.plan[1] : null;
               if (n != null && !n.hit && n.obs >= 0 && n.obs < b.plan[0].at) {
                  this.ahead(b, 1);
               } else {
                  this.arm(b, b.plan[0]);
                  Vec3 q = b.peek(b.plan[0]);
                  this.look(q != null ? q : Act.top(p).getLocation().add(0.0, 0.8, 0.0), b.plan[0].at);
               }
            } else {
               log("Crystal abgelehnt bei " + p.toShortString());
               b.avoid(p, 2);
            }
         } else if (in <= 0) {
            log("Crystal: " + (Inv.changed() ? "Hand" : "Blick") + " noch nicht da");
         } else if (TRACE) {
            Vec3 l = Rot.look(), w = (up != null ? up : good ? on : h).getLocation().subtract(mc.player.getEyePosition()).normalize();
            log(String.format(Locale.ROOT, "Crystal %s in %d: Hand %s, oben %s, Blick %.2f %.2f %.2f soll %.2f %.2f %.2f, trifft %s %s", p.toShortString(), in, this.ready(Items.END_CRYSTAL), up != null,
               l.x, l.y, l.z, w.x, w.y, w.z, on != null, good) + this.why(b, p));
         }
      }

      private void burst(Planner b, Planner.Shot s, BlockPos p) {
         EndCrystal c = this.fresh(p);
         // Schon jetzt dahin, wo ich ihn beim Sprengen an ihm vorbei treffe
         Vec3 to = s.at > 0 ? b.peek(s) : null;
         if (to == null && c != null) {
            to = Act.point(c);
         }

         this.look(to != null ? to : Act.top(p).getLocation().add(0.0, 0.8, 0.0), s.at);
         this.arm(b, s);
         if (c == null || s.at > 0) {
            return;
         }

         if (this.rotate.value && !Act.looksAt(c)) {
            log("Sprengen: Blick noch nicht da");
            return;
         }

         if (!Act.clear(c)) {
            log("Sprengen: Er ist noch im Weg");
            return;
         }

         if (!Act.now()) {
            // Erst im nächsten Tick wäre er vielleicht schon in die Linie geflogen: dann lieber neu hinschauen
            log("Sprengen: In diesem Tick war schon etwas anderes dran");
            return;
         }

         if (STEADY && this.rotate.value && !Act.known(c)) {
            log("Sprengen: Der Server kennt den Blick noch nicht");
            return;
         }

         if (this.safe.value && !Dmg.holdsTotem(mc.player) && Dmg.explosion(mc.player, c.position(), 6.0F) > Dmg.health(mc.player) - 1.0F) {
            // Kein Totem in der Hand: Daran würde ich wirklich sterben
            log("Nicht gesprengt, das wäre dein Tod");
            return;
         }

         Flight f = Spots.ahead(this.enemy, 0);
         this.ours = true;

         try {
            if (Inv.changed()) {
               Act.attackNow(c);
            } else {
               Act.attack(c);
            }
         } finally {
            this.ours = false;
         }

         log(String.format(Locale.ROOT, "Crystal gesprengt bei %s, Gegner %.2f %.2f %.2f, ich %.2f %.2f %.2f: %.1f von %.1f, roh %.1f", p.toShortString(), f.x, f.y, f.z, mc.player.getX(), mc.player.getY(), mc.player.getZ(), s.dmg, s.need, s.raw));
         log("Uhr: " + methodclient.util.Beat.text());
         this.brokenId = c.getId();
         this.lastAttack = Inv.now();
         this.hitAt = -1L;
         b.blown(c.position());
         b.next();
         this.stall = 0;
         this.swings = 0;
         int id = c.getId();
         long at = Inv.now();
         boolean own = this.mine.contains(p);
         methodclient.util.Gone.take(c, () -> this.stands(id, p, at, own));
         this.blown++;
         if (!this.mine.remove(p)) {
            // Der stand schon vorher da
            this.used++;
         }

         this.grounded = 0;
         this.lastBlast = Inv.now();
         this.placed.clear();
         if (s.soft) {
            if (b.heavy) {
               // Er hat jetzt klar weniger Leben: Das zählt nicht als Fehlversuch
               this.tries = Math.max(0, this.tries - 1);
            }

            this.dealt(this.enemy, s.dmg);
         } else if (s.sure > 0.4) {
            this.hopes.add(Inv.now());
            this.proofs.add(new double[]{Inv.now(), s.dmg - s.need});
         }

         if (b.shots > 1) {
            this.ahead(b, 1);
         } else if (this.need() <= 0) {
            this.guard();
         }
      }

      private static final boolean STEADY = !Boolean.getBoolean("methodclient.vorschnell"), AIMS = Boolean.getBoolean("methodclient.vorsicht");

      /** Der Server hat diesen Schlag nicht gezählt, der Crystal steht noch: Was ich danach angenommen habe, stimmt nicht, und ich kann ihn noch einmal schlagen. */
      private void stands(int id, BlockPos p, long at, boolean own) {
         if (this.step < 0 || this.blown <= 0) {
            return;
         }

         if (this.brokenId == id) {
            this.brokenId = -1;
         }

         if (this.lastBlast == at) {
            this.lastBlast = -100L;
         }

         this.blown--;
         this.hopes.removeIf(t -> t == at);
         this.proofs.removeIf(x -> x[0] == at);
         // Den neuen an derselben Stelle konnte der Server gar nicht annehmen, da stand ja noch der alte
         if (this.placed.remove(p) != null) {
            this.used--;
            this.mine.remove(p);
         }

         this.missed.remove(p);
         this.refusals = 0;
         if (own) {
            this.mine.add(p);
         } else {
            this.used--;
         }

         log("Der Schlag auf den Crystal bei " + p.toShortString() + " zählte nicht, er steht noch");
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

         this.eta = 0;
         if (this.tossAt >= 0L) {
            // Die Perle ist noch unterwegs: dahin schauen, wo er nach der Landung steht
            Flight f = Spots.ahead(this.enemy, Math.max(0, Math.max(in, b.jumpAt) - Spots.lag() - 1));
            this.look(new Vec3(f.x, f.y + f.tall * 0.6, f.z));
            return;
         }

         this.meet(b, in);
         // Schon vorher aufhören zu sprinten, so wie man es auch selbst macht
         boolean calm = in >= 4 || Act.jog();
         boolean far = Act.distance(this.enemy) > mc.player.entityInteractionRange();
         if (in > 0 || !calm || Inv.changed() || far || this.rotate.value && !Act.looksAt(this.enemy)) {
            if (in <= 0 && TRACE) {
               Vec3 l = Rot.look(), to = Act.closest(this.enemy.getBoundingBox()).subtract(mc.player.getEyePosition());
               log(String.format(Locale.ROOT, "Schlag geht nicht: %s, Abstand %.2f, Blick %.1f Grad daneben, Ziel %.1f Grad, verdeckt %s", far ? "zu weit" : !calm ? "Sprint" : Inv.changed() ? "Hand" : "Blick", to.length(),
                  Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, l.dot(to.normalize()))))), Rot.angleTo(this.enemy.getBoundingBox().getCenter()), Act.blocked(Act.closest(this.enemy.getBoundingBox()))));
            }

            if (in <= 0 && (far || ++this.lame > 2)) {
               // Der Schlag kommt nicht zustande: nicht darauf warten, sondern gleich mit dem Crystal weiter
               this.lame = 0;
               this.noSwing = Inv.now() + 15L;
            }

            return;
         }

         this.lame = 0;
         this.stall = 0;
         this.swings++;
         this.dealt(this.enemy, Dmg.melee(mc.player, this.enemy));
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
      private void walkTo(double x, double y, double z, double stop, boolean run) {
         if (!this.follow.value) {
            this.stopWalk();
            return;
         }

         Vec3 to = new Vec3(x - mc.player.getX(), 0.0, z - mc.player.getZ());
         this.goalY = y;
         // Nicht über eine tiefe Kante laufen, auch wenn er dahinter fliegt. Und nicht für jede Handbreit kurz antippen
         boolean go = to.length() > stop + (this.steady > 0 ? 0.0 : Planner.TAP) && !(mc.player.onGround() && Planner.edge(mc.player.getX(), mc.player.getY(), mc.player.getZ(), to.x / to.length(), to.z / to.length(), y));
         // Die Tasten wirken erst im nächsten Tick, mit dem Blick von dann
         float turn = Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-to.x, to.z)) - Rot.soon());
         // Eine Hand tippt nicht jeden Tick andere Tasten: Solange die Richtung ungefähr stimmt, bleiben sie gedrückt
         boolean same = Planner.holds(this.steady, Mth.wrapDegrees(turn - this.keys));
         float a = same ? this.keys : Mth.wrapDegrees(45.0F * Math.round(turn / 45.0F));
         this.steady = !go ? 0 : same ? this.steady + 1 : 1;
         this.keys = a;
         float b = Math.abs(a);
         this.press(mc.options.keyUp, go && b < 67.5F);
         this.press(mc.options.keyDown, go && b > 112.5F);
         this.press(mc.options.keyRight, go && a > 22.5F && a < 157.5F);
         this.press(mc.options.keyLeft, go && a < -22.5F && a > -157.5F);
         // Hält der Spieler selbst noch W, käme ich woanders an als ausgerechnet
         Press.go(go && b < 67.5F, go && b > 112.5F, go && a < -22.5F && a > -157.5F, go && a > 22.5F && a < 157.5F);
         // Nur über Stufen im Gelände, nie auf Obsidian: Sonst springe ich in den Crystal
         this.press(mc.options.keyJump, go && mc.player.onGround() && mc.player.horizontalCollision && !Planner.base(mc.player.getX(), mc.player.getY(), mc.player.getZ(), to.x / to.length(), to.z / to.length()));
         this.chasing = true;
         this.dash(run && go && b < 67.5F && to.length() > stop + 1.0 && mc.player.getFoodData().getFoodLevel() > 6 && !mc.player.isUsingItem());
      }

      /** Sprinten. Dafür muss die Taste gehalten sein: Der Server schickt den Zustand vom letzten Tick zurück, und ohne Taste wäre der Sprint jeden zweiten Tick weg. */
      private void dash(boolean on) {
         if (on) {
            Press.hold(mc.options.keySprint, true);
            this.sprintKey = true;
            if (!mc.player.isSprinting() && mc.player.input.hasForwardImpulse()) {
               mc.player.setSprinting(true);
            }
         } else if (this.sprintKey) {
            this.sprintKey = false;
            Press.free(mc.options.keySprint);
         }
      }

      /** Wie hoch die Stelle liegt, zu der ich gerade laufe. */
      private double goalY = Double.NaN;

      public void run() {
         long t0 = System.nanoTime();
         boolean on = this.step >= 0;
         this.goalY = Double.NaN;
         this.move();
         this.brake();
         if (TRACE && on) {
            log(String.format(Locale.ROOT, "Rechenzeit %.1f ms", (System.nanoTime() - t0) / 1.0E6));
         }
      }

      /** Rutsche ich beim Stehenbleiben über eine tiefe Kante, ducke ich mich kurz, wie es jeder Spieler macht. */
      private void brake() {
         if (this.detour) {
            // Da passt der Umweg selbst auf, dieselbe Taste darf ich ihm nicht loslassen
            this.ducked = false;
            return;
         }

         boolean on = false;
         if (this.step >= 0 && this.enemy != null && mc.player.onGround()) {
            Vec3 v = mc.player.getDeltaMovement();
            double x = v.x * 2.3, z = v.z * 2.3, low = Double.isNaN(this.goalY) ? this.enemy.getY() : Math.min(this.goalY, this.enemy.getY());
            double f = Press.ahead(), s = Press.aside();
            if (f != 0.0 || s != 0.0) {
               // Ich laufe noch: Wo stehe ich im nächsten Tick?
               double a = Math.toRadians(Rot.soon()), p = 0.98 * mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) / Math.hypot(f, s);
               x = v.x + (s * Math.cos(a) - f * Math.sin(a)) * p;
               z = v.z + (f * Math.cos(a) + s * Math.sin(a)) * p;
            }

            on = !mc.options.keyJump.isDown() && x * x + z * z > 1.0E-5 && Planner.drops(mc.player.getX() + x, mc.player.getY(), mc.player.getZ() + z, low);
         }

         if (on || this.ducked) {
            this.ducked = on;
            Press.set(mc.options.keyShift, on);
         }
      }

      /** So rot war ich im letzten Tick noch. */
      private int sore;

      /** Hat mich gerade jemand anderes getroffen? Der Schaden von meinen eigenen Crystals zählt nicht. */
      private boolean struck() {
         int was = this.sore;
         this.sore = mc.player.hurtTime;
         if (this.sore <= 0 || this.sore < was) {
            return false;
         }

         net.minecraft.world.damagesource.DamageSource d = mc.player.getLastDamageSource();
         return d != null && d.getEntity() != null && d.getEntity() != mc.player;
      }

      private void move() {
         boolean struck = this.struck();
         if (this.step >= 0 && struck && !this.dtap) {
            this.abort("Du wurdest getroffen");
            return;
         }

         if (this.step >= 0 && this.enemy != null && Dmg.raised(this.enemy, 1) >= 0) {
            this.abort("Gegner blockt mit dem Schild");
            return;
         }

         if (this.step >= 0 && mc.gui.screen() != null && !(mc.gui.screen() instanceof methodclient.gui.HiddenInventory)) {
            Notify.warn(this.name, "Abgebrochen, weil ein Menü offen ist");
            log("Abbruch: Menü offen");
            this.finish();
            return;
         }

         if (this.step >= 1) {
            this.smart();
            this.beside();
            return;
         }

         if (this.step < 0) {
            Spots.align();
            this.warm();
            return;
         }

         // Bis zum ersten Schlag, auch beim zweiten Anlauf
         Pvp.busy = Math.max(Pvp.busy, 2);
         if (this.enemy == null) {
            this.finish();
         } else if (++this.life > 40) {
            this.abort("Ich komme nicht zum Schlagen");
         } else if (!this.enemy.isAlive()) {
            this.done();
         } else if (this.refilled()) {
            this.abort("Er hat Totems nachgelegt und würde überleben");
         } else if (this.leap(Inv.now())) {
            this.life = Math.max(0, this.life - 1);
         } else {
            this.eta = this.timer + (this.sprints() ? Pace.until(0.9) : 0);
            this.follow();
            if (this.timer > 0) {
               this.timer--;
               this.aim();
            } else if (Inv.fresh()) {
               this.aim();
            } else {
               int kind = this.first();
               if (TRACE) {
                  Flight f = Spots.ahead(this.enemy, 0);
                  log(String.format(Locale.ROOT, "Vor dem Schlag: Abstand %.2f, lädt noch %d, Sprint %s, Schutz %d, hebt %s, ich %.2f %.2f %.2f, er %.2f %.2f %.2f %s, Hand %s, Tasten %s%s%s%s%s%s%s", Act.distance(this.enemy), Pace.until(0.9), mc.player.isSprinting(), Dmg.protectedFor(this.enemy), this.lifts(0),
                     mc.player.getX(), mc.player.getY(), mc.player.getZ(), f.x, f.y, f.z, f.ground ? "Boden" : "Luft", mc.player.getMainHandItem().getItem(), mc.options.keyUp.isDown() ? "W" : "", mc.options.keyLeft.isDown() ? "A" : "", mc.options.keyDown.isDown() ? "S" : "", mc.options.keyRight.isDown() ? "D" : "",
                     mc.options.keyJump.isDown() ? "J" : "", mc.options.keySprint.isDown() ? "+" : "", mc.options.keyShift.isDown() ? "-" : ""));
               }

               int w = this.weapon(kind);
               if (this.circle(w)) {
                  this.life = Math.max(0, this.life - 1);
                  if (w >= 0 && w != Inv.selected()) {
                     // Lädt schon auf, während ich noch rechne oder herumlaufe
                     Inv.select(w);
                  }

                  this.aim();
               } else if (this.vent(Inv.now(), w)) {
                  this.life = Math.max(0, this.life - 1);
                  if (this.step == HIT) {
                     this.aim();
                  }
               } else {
                  this.hit(kind);
                  this.beside();
               }
            }
         }
      }

      /** Bis zum nächsten Tick auf einem zweiten Kern weitersuchen. Was ich gerade gesetzt habe, soll die Suche schon kennen. */
      private void beside() {
         if (this.step >= 1 && this.brain.eager()) {
            this.brain.pearl = this.pearls() && this.tossAt < 0L;
            this.crystals(this.brain, Inv.now(), Spots.lag());
            this.brain.more();
         }
      }

      /** Womit der erste Schlag kommt: 0 Schwert, 1 Totem, 2 Axt, 5 das Schwert für den Dtap. */
      private int first() {
         if ((this.tries > 0 || Inv.now() - this.tossed < 40L) && Inv.hotbar(Items.TOTEM_OF_UNDYING) >= 0) {
            // Mitten im Kampf zählt jeder Tick: Mit dem Totem ist der Schlag nach fünf Ticks aufgeladen, mit dem Schwert erst nach zwölf
            return 1;
         }

         if (this.dtap) {
            return this.dtSword ? 5 : 1;
         }

         return this.hit1.value == 0 ? (Dmg.strongArmor(this.enemy) ? 1 : 0) : this.hit1.value - 1;
      }

      /** Hat er mehr Totems nachgelegt, als ich noch poppen kann? */
      private boolean refilled() {
         return this.refill.value && this.pops > 0 && this.pops + this.held(this.enemy) > 2 && ++this.extra > 4;
      }

      private boolean sprints() {
         if (this.dtap) {
            // Nur mit Sprint hebt Netherite weit genug ab. Leichte Rüstung oder ein Rückstoß-Schwert brauchen das nicht
            int slot = this.weapon(this.dtSword ? 5 : 1);
            return this.enemy != null && Spots.kbRes(this.enemy) >= 0.25 && (slot < 0 || Inv.enchant(Inv.get(slot), Enchantments.KNOCKBACK) == 0);
         }

         return this.sprint.value;
      }

      private boolean chasing;
      /** Steht da, wo ich bei einem Sprung landen würde, ein Crystal? */
      private boolean sharp(double dx, double dz) {
         return !mc.level.getEntitiesOfClass(EndCrystal.class, mc.player.getBoundingBox().expandTowards(dx * 4.0, 0.0, dz * 4.0).inflate(1.0)).isEmpty();
      }

      /** Liegt in Laufrichtung gleich ein Block, über den ich springen kann? */
      private boolean blockAhead(Vec3 to) {
         AABB b = mc.player.getBoundingBox().deflate(0.01).move(to.normalize().scale(0.6)).move(0.0, 0.02, 0.0);
         return !mc.level.noCollision(mc.player, b) && mc.level.noCollision(mc.player, b.move(0.0, 1.05, 0.0)) && mc.level.noCollision(mc.player, mc.player.getBoundingBox().deflate(0.01).move(0.0, 1.05, 0.0));
      }

      private void press(net.minecraft.client.KeyMapping k, boolean on) {
         if (TRACE && on && k == mc.options.keyJump) {
            log(String.format(Locale.ROOT, "Sprung bei %.2f %.2f %.2f%s", mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.horizontalCollision ? ", stoße an" : ""));
         }

         Press.set(k, on);
      }

      /** Vor dem Schlag: nah genug dranbleiben. */
      private void follow() {
         if (this.sprintKey || this.detour) {
            return;
         }

         double x = this.enemy.getX() - mc.player.getX(), z = this.enemy.getZ() - mc.player.getZ();
         float turn = Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-x, z)) - mc.player.getYRot());
         if (this.follow.value && Math.hypot(x, z) > (this.dtap ? 2.6 : 1.7) && Math.abs(turn) < 75.0F) {
            this.onward();
            Press.hold(mc.options.keyUp, true);
            this.walking = true;
         } else {
            this.stopWalk();
         }
      }

      /** Ab jetzt geradeaus: Vom Herumlaufen sind sonst noch die Tasten zur Seite und nach hinten gedrückt. */
      private void onward() {
         if (this.chasing) {
            this.press(mc.options.keyDown, false);
            this.press(mc.options.keyLeft, false);
            this.press(mc.options.keyRight, false);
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
         this.dash(false);
         Press.stay();
         this.steady = 0;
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
            Press.free(mc.options.keyUp);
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
            this.stopWalk();
            return false;
         }

         int left = Pace.until(0.9);
         if (left > 1 && !this.detour) {
            Flight f = Spots.ahead(this.enemy, left);
            if (left > this.runUp(f.x - mc.player.getX(), f.z - mc.player.getZ())) {
               // Die Waffe lädt noch: Abstand halten und erst so spät losrennen, dass ich genau zum vollen Schlag bei ihm bin
               this.stopWalk();
               return false;
            }
         }

         this.approach();
         boolean var1 = mc.player.getFoodData().getFoodLevel() <= 6 || Act.dash();
         double dx = this.enemy.getX() - mc.player.getX();
         double dz = this.enemy.getZ() - mc.player.getZ();
         // Nah genug ran, damit der Platz hinter ihm und der Schlag in der Luft in Reichweite sind
         return var1 && left == 0 && (this.charging > 14 || dx * dx + dz * dz < 4.0 || Inv.now() - this.landed < 25L);
      }

      /** So viele Ticks brauche ich im Sprint bis kurz vor diese Stelle. Mindestens zwei, sonst weiß der Server noch nichts vom Sprint. */
      private int runUp(double dx, double dz) {
         double far = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), push = mc.player.getSpeed() * (mc.player.isSprinting() ? 0.98 : 1.27);
         Vec3 v = mc.player.getDeltaMovement();
         double fast = (v.x * dx + v.z * dz) / far, gone = 0.0;
         int k = 0;

         do {
            fast += push;
            gone += fast;
            fast *= 0.546;
            k++;
         } while (k < 40 && gone < far - 1.9);

         return Math.max(2, k);
      }

      private final methodclient.util.Walker walker = new methodclient.util.Walker();
      private boolean detour;
      /** Wie oft ich keinen Weg zu ihm gefunden habe. */
      private int lost;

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
            // Nur so tief hinunter, dass ich auch wieder zu ihm hochkomme
            this.walker.fall = Math.max(1, Math.min(3, Mth.ceil(mc.player.getY() - this.enemy.getY() - 0.1)));
            log(String.format(Locale.ROOT, "Kein gerader Weg zu ihm, laufe außen herum: ich %.2f %.2f %.2f, er %.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ(), this.enemy.getX(), this.enemy.getY(), this.enemy.getZ()));
         } else if (mc.player.onGround() && (!this.walker.busy() && this.walker.ahead().isEmpty() || this.passes(wx, wz, far))) {
            this.detour = false;
            this.lost = this.walker.ahead().isEmpty() ? this.lost + 1 : 0;
            this.walker.stop();
            return false;
         }

         Flight f = Spots.ahead(this.enemy, 6);
         String key = Mth.floor(f.x / 2.0) + " " + Mth.floor(f.z / 2.0);
         methodclient.util.Walker.State w = this.walker.go(key, methodclient.util.Path.near(f.x, f.y, f.z, 1.6, true));
         if (w == methodclient.util.Walker.State.WALKS) {
            return true;
         }

         this.lost += w == methodclient.util.Walker.State.STUCK ? 1 : 0;
         this.detour = false;
         this.walker.stop();
         return false;
      }

      /** Komme ich geradeaus bis zu ihm, höchstens mit einem Sprung über einzelne Blöcke? */
      private boolean passes(double wx, double wz, double far) {
         double y = mc.player.getY(), dx = wx / far, dz = wz / far, low = Math.min(y, this.enemy.getY()) - 1.2;

         for (double d = 0.4; d < far - 0.5; d += 0.4) {
            double x = mc.player.getX() + dx * d, z = mc.player.getZ() + dz * d, up = 0.0;
            while (up < 1.01 && !Grid.MAIN.free(x - 0.28, y + up + 0.02, z - 0.28, x + 0.28, y + up + 1.8, z + 0.28)) up += 0.25;

            if (up > 1.01) {
               return false;
            }

            // Schmaler als ich selbst: Halb über einem Loch entlang geht es sonst schief, sobald er sich bewegt
            double f = Grid.MAIN.floor(x - 0.18, y + up + 0.03, z - 0.18, x + 0.18, y + up + 0.5, z + 0.18, 3.6);
            // Da unten käme ich nicht mehr zu ihm hoch
            if (f <= y + up - 3.5 || f < low) {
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

         if (far > 0.1 && mc.player.onGround() && Planner.edge(mc.player.getX(), mc.player.getY(), mc.player.getZ(), wx / far, wz / far, this.enemy.getY())) {
            if (this.sprints() && !mc.player.isUsingItem() && mc.player.getFoodData().getFoodLevel() > 6 && Act.distance(this.enemy) <= mc.player.entityInteractionRange() - 0.1) {
               // Das Loch liegt zwischen uns, treffen kann ich ihn aber schon von hier: kurz ansprinten, vor der Kante ducke ich mich
               this.onward();
               Press.hold(mc.options.keyUp, true);
               this.walking = true;
               this.dash(true);
               this.chasing = true;
            } else {
               this.stopWalk();
            }
         } else if (!mc.player.isUsingItem()) {
            this.onward();
            Press.hold(mc.options.keyUp, true);
            this.walking = true;
            if (mc.player.getFoodData().getFoodLevel() > 6) {
               this.dash(true);
            }

            // Rennt er weg, bin ich nur mit Sprüngen schneller als er
            Flight f = Spots.ahead(this.enemy, 0);
            boolean flees = far > 2.6 && (f.ix * wx + f.iz * wz) / far > 0.05 && mc.player.isSprinting() && this.straight(wx / far, wz / far);
            this.press(mc.options.keyJump, far > 1.0 && mc.player.onGround() && !this.sharp(wx / far, wz / far) && (flees || mc.player.horizontalCollision || this.blockAhead(new Vec3(wx, 0.0, wz))));
            this.chasing = true;
         }

         return false;
      }

      /** Kann ich in diese Richtung ein paar Blöcke weit springen, ohne in ein Loch zu fallen? */
      private boolean straight(double dx, double dz) {
         for (double d = 1.0; d <= 4.5; d += 0.7) {
            if (Planner.cliff(mc.player.getX() + dx * d, mc.player.getY(), mc.player.getZ() + dz * d, this.enemy.getY())) {
               return false;
            }
         }

         return true;
      }

      private LivingEntity nearest() {
         LivingEntity var1 = null;

         for (Entity var3 : mc.level.entitiesForRendering()) {
            if (var3 instanceof LivingEntity var4
               && var4 != mc.player
               && var4.isAlive()
               && Targets.foe(var4)
               && Act.distance(var4) <= this.range.get()
               && (var1 == null || Act.distance(var4) < Act.distance(var1))) {
               var1 = var4;
            }
         }

         return var1;
      }

      /** Ist ein Loch oder eine Wand im Weg, treffe ich ihn aber schon von hier aus voll im Sprint: Dann gleich schlagen statt erst außen herum zu laufen. */
      private boolean reaches() {
         if (!mc.player.isSprinting() || Pace.until(0.9) > 0 || Act.distance(this.enemy) > mc.player.entityInteractionRange() - 0.1 || Dmg.protectedFor(this.enemy) > 0 || !this.lifts(0) || Act.point(this.enemy) == null) {
            return false;
         }

         double wx = this.enemy.getX() - mc.player.getX(), wz = this.enemy.getZ() - mc.player.getZ(), far = Math.sqrt(wx * wx + wz * wz);
         if (far <= 1.2 || !this.detour && this.passes(wx, wz, far)) {
            return false;
         }

         if (this.detour) {
            this.detour = false;
            this.walker.stop();
         }

         // An der Kante weiter nach vorn drücken und nur schleichen: Lasse ich los, ist der Sprint weg, bevor der Blick bei ihm ist
         this.onward();
         Press.hold(mc.options.keyUp, true);
         this.walking = true;
         this.dash(true);
         return true;
      }

      /** Der Schlag, der ihn hochhebt: ranlaufen, aufladen und den richtigen Moment abwarten. */
      private void hit(int kind) {
         Flight him = Spots.ahead(this.enemy, 0);
         // Gleich kann ich die nächste Perle werfen
         boolean soon = this.leapable() && Inv.now() - this.tossed < 30L;
         if (!soon && (this.lost > 3 || mc.player.onGround() && (him.y < mc.player.getY() - 3.5 || him.ground && him.y > mc.player.getY() + 2.2))) {
            this.abort("Zu ihm führt kein Weg");
            return;
         }

         int slot = this.weapon(kind);
         if (slot >= 0 && slot != Inv.selected()) {
            Inv.select(slot);
            return;
         }

         if (this.sprints() && !this.reaches()) {
            if (!this.sprintReady()) {
               if (!this.detour) {
                  this.aim();
               }

               return;
            }
         }

         if (this.airborne < 30 && (!this.lifts(0) || Dmg.protectedFor(this.enemy) > 0)) {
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

         if (Act.distance(this.enemy) > mc.player.entityInteractionRange() - 0.02 || this.detour || Act.point(this.enemy) == null) {
            // Noch nicht nah genug, oder eine Wand ist dazwischen. Läuft er schneller weg als ich, bringt es nichts
            if (!this.approach()) {
               this.aim();
            }

            if (++this.chase > 50 || !soon && this.chase > 10 && mc.player.distanceTo(this.enemy) > 9.0F) {
               this.abort("Er ist dir weggelaufen");
            } else {
               this.life = Math.max(0, this.life - 1);
            }

            return;
         }

         if (!this.onEnemy()) {
            return;
         }

         if (this.sprints() ? this.charging <= 30 && mc.player.getFoodData().getFoodLevel() > 6 && !Act.dash() : this.dtap && !Act.jog()) {
            return;
         }

         this.hitExtra = Spots.extraKnock();
         this.dealt(this.enemy, Dmg.open(this.enemy) ? Dmg.melee(mc.player, this.enemy) : 0.0F);
         this.lastAttack = this.hitAt = Inv.now();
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
         this.stopWalk();
         this.step = OBS;
         this.life = 0;
         this.lost = 0;
         this.top = 0.0;
         this.next = 0.0;
         this.preselect(Items.OBSIDIAN);
         // Schon in diesem Tick zum ersten Platz losdrehen
         this.smart();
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

      /** Nach diesem Platz käme auch der dritte Crystal noch hin. */
      /** Mein Treffer geht gerade raus und kostet ihn so viel. */
      private void dealt(LivingEntity e, float amount) {
         this.hurt = amount;
         this.hurtTick = Inv.now();
         this.before = this.effHealth(e);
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
         // Auch beim zweiten Anlauf und nach einer Perle: Dann ist er oft nur einen Tick lang zu treffen
         return this.step >= 1 || this.tries > 0 || Inv.now() - this.landed < 25L ? Math.max(1400.0, this.speed.get()) : this.speed.get();
      }

      private void aim() {
         if (this.rotate.value && this.enemy.isAlive()) {
            this.track();
         }
      }

      /** Bleibt weich am Gegner dran, so wie er über den Bildschirm fliegt. */
      private void track() {
         LivingEntity e = this.enemy;
         Vec3 near = Act.closest(e.getBoundingBox().deflate(0.15));
         // Ist die nächste Stelle verdeckt, auf eine freie schauen
         Vec3 free = near.distanceToSqr(mc.player.getEyePosition()) > 0.01 && (Act.blocked(near) || !Act.open(near, e)) ? Act.point(e) : null, off = free == null ? null : free.subtract(e.position());
         double wide = off != null ? 0.0 : this.roam(e, near);
         Rot.look(() -> {
            // Von da, wo er eben noch zu sehen war, bis dahin, wo ihn der nächste Schlag trifft
            double k = Rot.part.getAsDouble() - 1.0;
            if (off != null) {
               return e.position().add(off).add((e.getX() - e.xo) * k, (e.getY() - e.yo) * k, (e.getZ() - e.zo) * k);
            }

            AABB b = e.getBoundingBox().deflate(0.15).move((e.getX() - e.xo) * k, (e.getY() - e.yo) * k, (e.getZ() - e.zo) * k);
            Vec3 p = Act.closest(b);
            return p.distanceToSqr(mc.player.getEyePosition()) < 0.01 ? b.getCenter() : wide > 0.0 ? p.lerp(Rot.body(e, b), wide) : p;
         }, this.turn(), 0.0, 26, this.eta);
         Rot.stride(new Vec3(mc.player.getX() - mc.player.xo, mc.player.getY() - mc.player.yo, mc.player.getZ() - mc.player.zo));
      }

      /** Schaut schon dahin, wo er beim Schlag auf meinem Bildschirm ist, von der Stelle aus, an der ich dann bin. Er fliegt schnell: Wer nur hinterherschaut, schaut im richtigen Moment daneben. */
      private void meet(Planner b, int in) {
         if (!this.rotate.value) {
            return;
         }

         int k = Math.max(1, in);
         AABB box = b.seen(k);
         Vec3 eye = b.eyes(k), body = Rot.body(this.enemy, box), to = null;
         Vec3 near = new Vec3(Compat.clamp(eye.x, box.minX + 0.05, box.maxX - 0.05), Compat.clamp(eye.y, box.minY + 0.05, box.maxY - 0.05), Compat.clamp(eye.z, box.minZ + 0.05, box.maxZ - 0.05));
         double reach = mc.player.entityInteractionRange(), best = 0.0;

         // Zur Mitte hin passt es auch noch, wenn er etwas anders fliegt, am nächsten Punkt auch noch, wenn er etwas weiter weg ist. Dazwischen liegt die sicherste Stelle
         for (double f = 1.0; f > -0.01; f -= 0.125) {
            Vec3 p = near.lerp(body, Math.max(0.0, f)), in2 = box.contains(eye) ? p : box.clip(eye, eye.add(p.subtract(eye).scale(1.3))).orElse(null);
            double room = in2 == null ? 0.0 : Math.min(reach - in2.distanceTo(eye), 0.05 + 0.25 * f);
            if (room > best + 0.001 && mc.level.clip(new net.minecraft.world.level.ClipContext(eye, in2, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player)).getType() != Type.BLOCK) {
               best = room;
               to = p;
            }
         }

         Vec3 at = to == null ? near : to;
         Rot.look(() -> at, this.turn(), 0.0, 26, Math.max(0, k - 1));
         Rot.lead(eye.subtract(b.eyes(1)));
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
         return Act.distance(this.enemy) < 0.05 || Act.looksAt(this.enemy);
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
         this.maxSelf = this.num("Höchst-Schaden an mir", 12.0, 0.0, 36.0, 0.5, "");
         this.minRatio = this.num("Gegner- zu Eigenschaden", 1.5, 0.0, 5.0, 0.1, "x");
         this.suicide = this.bool("Nie mich selbst töten", true).tip("Ohne Totem in der Hand bleiben dir immer mindestens zwei Herzen");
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
         if ((!this.suicide.value || !(var2 >= Dmg.health(mc.player) - 4.0F) || Dmg.holdsTotem(mc.player)) && !(var2 > this.maxSelf.get())) {
            if (var1 >= Dmg.health(this.target)) {
               return true;
            }

            double var3 = Dmg.health(this.target) <= this.facePlace.get() ? Math.min(1.5, this.minDmg.get()) : this.minDmg.get();
            return var1 >= var3 && var1 >= var2 * this.minRatio.get();
         } else {
            return false;
         }
      }

      /** Wie gut eine Stelle ist: viel Schaden an ihm, wenig an mir. Poppt sie ihn sowieso, zählt nur noch mein Schaden. */
      private float worth(float his, float mine) {
         return (his >= Dmg.health(this.target) ? 100.0F : his) - 0.5F * mine;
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
         float var2 = -1000.0F;

         for (Entity var4 : mc.level.entitiesForRendering()) {
            if (var4 instanceof EndCrystal var5
               && var5.isAlive()
               && !(Act.distance(var5) > this.breakRange.get())
               && (this.walls.value || mc.player.hasLineOfSight(var5))) {
               float var6 = Dmg.explosion(this.target, var5.position(), 6.0F);
               float mine = Dmg.explosion(mc.player, var5.position(), 6.0F);
               if (this.worth(var6, mine) > var2 && this.good(var6, mine)) {
                  var2 = this.worth(var6, mine);
                  var1 = var5;
               }
            }
         }

         if (var1 == null) {
            return false;
         } else if (this.aimed(Rot.body(var1)) && this.bt <= 0 && this.when.hurts(this.target) && this.gate.go(Human.reachSlack(var1, this.breakRange.get()))) {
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
            float var7 = 0.0F, best = -1000.0F;

            for (BlockPos var9 : BlockPos.betweenClosed(var5.offset(-var4, -var4, -var4), var5.offset(var4, var4, var4))) {
               if (Act.crystalBase(var9) && !(var9.distToCenterSqr(this.target.position()) > 64.0)) {
                  Vec3 var10 = Vec3.atCenterOf(var9).add(0.0, 0.5, 0.0);
                  if (!(var10.distanceTo(mc.player.getEyePosition()) > this.placeRange.get())
                     && Act.canPlaceCrystal(var9)
                     && (this.walls.value || !Act.blocked(var10.add(0.0, 0.05, 0.0)))) {
                     float var11 = Dmg.explosion(this.target, var10, 6.0F);
                     float mine = Dmg.explosion(mc.player, var10, 6.0F);
                     if (this.worth(var11, mine) > best && this.good(var11, mine)) {
                        best = this.worth(var11, mine);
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
               Marks.plan(this, Marks.CRYSTAL, 0, var6);
               this.shownDmg = var7;
               this.shownAt = System.currentTimeMillis();
               if (this.aimed(Act.top(var6).getLocation())) {
                  InteractionHand var13 = var2 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                  if (!var2 && !var3) {
                     Inv.select(var1);
                  }

                  if (Act.use(Act.top(var6), var13) || !Act.turning()) {
                     this.pt = Human.pause(this.placeDelay.i());
                  }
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
                              // Der Obsidian selbst hält einen Teil ab. Ohne das käme er hierhin und danach nie ein Crystal
                              float var9 = Dmg.explosionAt(this.target, this.target.position(), var8, 6.0F, var7);
                              float mine = Dmg.explosionAt(mc.player, mc.player.position(), var8, 6.0F, var7);
                              if (this.good(var9, mine)) {
                                 var3.add(new Crystal.CrystalAura.Spot(var7.immutable(), var9, this.worth(var9, mine)));
                              }
                           }
                        }
                     }
                  }
               }
            }

            var3.sort((var0, var1x) -> Float.compare(var1x.worth(), var0.worth()));

            for (Crystal.CrystalAura.Spot var12 : var3) {
               Builder.Result var13 = Builder.place(var12.p(), var1, this.rotate.value, this.speed.get(), this.placeRange.get(), this.legitObs.value);
               if (var13 != Builder.Result.NO) {
                  if (var13 != Builder.Result.WAIT) {
                     this.shown = var12.p();
                     Marks.plan(this, Marks.CRYSTAL, 0, var12.p());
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
            if (!Marks.on) {
               var1.box3d(new AABB(this.shown), 1.4F, var3, Draw.fade(var3, 0.25F));
            }

            float[] var4 = this.showDmg.value ? var1.project(Vec3.atCenterOf(this.shown)) : null;
            if (var4 != null) {
               var1.shadow(Lang.num(this.shownDmg, 1), var4[0], var4[1], Draw.Font.BOLD, Draw.fade(-1, var2), 0.5F);
            }
         }
      }

      private record Spot(BlockPos p, float d, float worth) {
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
      private long hitAt;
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
            if (e instanceof LivingEntity l && l != mc.player && l.isAlive() && l.distanceToSqr(at) < 144.0 && Targets.foe(l)) {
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
            if (e instanceof EndCrystal c && c.isAlive() && (c.getId() != this.hit || Inv.now() - this.hitAt > 20L) && Act.distance(c) <= mc.player.entityInteractionRange() - 0.05 && mc.player.hasLineOfSight(c)) {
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
            } else if (Act.known(c) && Act.clear(c) && this.gate.go(Human.aimSlack(c, mc.player.entityInteractionRange()))) {
               Act.attack(c);
               // Steht er nach einer Sekunde immer noch, ging der Schlag verloren
               this.hit = c.getId();
               this.hitAt = Inv.now();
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
         if (var1 instanceof EndCrystal c && (!mc.hasSingleplayerServer() || !mc.player.isCreative())) {
            MobEffectInstance var2 = mc.player.getEffect(MobEffects.WEAKNESS);
            if (var2 == null || !(Inv.attribute(mc.player.getMainHandItem(), EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE) <= 4.0)) {
               methodclient.util.Gone.take(c, null);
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
      private List<Crystal.HoleEsp.Hole> holes = new ArrayList<>(), next = new ArrayList<>();
      private final Sweep sweep = new Sweep();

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
         this.next.clear();
         this.sweep.reset();
      }

      @Override
      public void onTick() {
         if (this.sweep.step(mc.player.blockPosition(), this.radius.i(), this.depth.i(), 8, this::look)) {
            List<Crystal.HoleEsp.Hole> old = this.holes;
            this.holes = this.next;
            this.next = old;
            old.clear();
         }
      }

      private void look(BlockPos p) {
         int kind = Crystal.hole(p);
         if (kind > 0) {
            this.next.add(new Crystal.HoleEsp.Hole(new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1), kind));
         } else if (this.doubles.value && Act.state(p).isAir()) {
            for (int i = 0; i < 2; i++) {
               Direction d = i == 0 ? Direction.EAST : Direction.SOUTH;
               if (this.pair(p, d)) {
                  this.next.add(new Crystal.HoleEsp.Hole(new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 1 + d.getStepX(), p.getY() + 1, p.getZ() + 1 + d.getStepZ()), 3));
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
