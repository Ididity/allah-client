package methclient.modules;

import methclient.util.Press;
import methclient.util.Human;
import methclient.util.Compat;
import methclient.core.Category;
import methclient.core.Lang;
import methclient.core.Module;
import methclient.core.Notify;
import methclient.core.Setting;
import methclient.mixin.MinecraftClientAccessor;
import methclient.render.Draw;
import methclient.util.Act;
import methclient.util.Ballistics;
import methclient.util.Dmg;
import methclient.util.Inv;
import methclient.util.Rot;
import methclient.util.Seq;
import methclient.util.Targets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Macros {
   private Macros() {
   }

   public static class AutoClicker extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Mode how = this.mode("Links: klicken oder halten", 0, "Klicken", "Gedrückt halten", "Gedrückt halten, nur auf Blöcken");
      private final Setting.Num left = this.num("Linke Maustaste", 10.0, 0.0, 20.0, 0.5, "CPS").zero("Aus").<Setting.Num>lv(14.0, 20.0).when(() -> this.how.is(0));
      private final Setting.Num right = this.num("Rechte Maustaste", 0.0, 0.0, 20.0, 0.5, "CPS").zero("Aus");
      private final Setting.Bool hold = this.bool("Nur solange ich die Maustaste halte", true);
      private final Setting.Bool full = this.bool("Links: auf volle Ladung warten", false).when(() -> this.how.is(0));
      private final Setting.Bool mining = this.bool("Links: nicht, wenn ich einen Block anschaue", true).when(() -> this.how.is(0));
      private final Setting.Bool weapon = this.bool("Links: nur mit Waffe", false).when(() -> this.how.is(0));
      private final Setting.Bool blocks = this.bool("Rechts: nur mit Blöcken", false);
      private final Setting.Bool inGui = this.bool("Auch in Menüs weiterlaufen", false);
      private double l;
      private double r;

      public AutoClicker() {
         super("Auto Clicker", Category.MACRO, false, "Klickt von alleine oder hält die linke Maustaste gedrückt. Links und rechts getrennt einstellbar.");
         this.words = "Auto Mine Abbauen Halten CPS";
      }

      @Override
      public void onDisable() {
         Press.free(mc.options.keyAttack);
      }

      @Override
      public void onTick() {
         if (!this.how.is(0) && mc.gui.screen() == null) {
            Press.set(mc.options.keyAttack, this.how.is(1) || mc.hitResult != null && mc.hitResult.getType() == Type.BLOCK);
         }

         if (mc.gui.screen() == null || this.inGui.value) {
            MinecraftClientAccessor a = (MinecraftClientAccessor)mc;
            boolean block = mc.hitResult != null && mc.hitResult.getType() == Type.BLOCK;
            if (this.how.is(0)
               && !this.left.off()
               && (!this.hold.value || mc.options.keyAttack.isDown())
               && (!this.mining.value || !block)
               && (!this.weapon.value || Combat.weapon(mc.player.getMainHandItem()))) {
               this.l = Math.min(3.0, this.l + this.left.get() / 20.0 * Human.wobble());

               while (this.l >= 1.0) {
                  this.l--;
                  if (!this.full.value || methclient.util.Pace.charge(false) >= 1.0F && (!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult h) ? this.gate.go(Human.FREE) : this.gate.aimed(h.getEntity(), Human.FREE))) {
                     a.meth$setAttackCooldown(0);
                     a.meth$attack();
                  }
               }
            } else {
               this.l = 0.0;
            }

            if (!this.right.off()
               && (!this.hold.value || mc.options.keyUse.isDown())
               && (!this.blocks.value || mc.player.getMainHandItem().getItem() instanceof BlockItem)) {
               this.r = Math.min(3.0, this.r + this.right.get() / 20.0 * Human.wobble());

               while (this.r >= 1.0) {
                  this.r--;
                  a.meth$setUseCooldown(0);
                  a.meth$use();
               }
            } else {
               this.r = 0.0;
            }
         }
      }
   }

   /** Ein Handgriff. kind steht für den Platz in der Liste Aktion, der Rest gehört dazu, wenn die Aktion ihn braucht. */
   public record Grip(int kind, int slot, java.util.function.Predicate<ItemStack> item, int ticks, float yaw, float pitch, String text, int delay) {
   }

   /** Macht Handgriffe nacheinander, für eigene Makros und für die KI. */
   public static final class Play {
      private final Seq seq = new Seq();
      private boolean sneaking;
      private int sprint;
      private int old;
      private double speed;

      public boolean running() {
         return this.seq.running();
      }

      public void cancel() {
         this.seq.cancel();
      }

      /** Auch das loslassen, was nach dem letzten Schritt noch gedrückt bleibt. */
      public void close() {
         this.seq.cancel();
         this.end();
         if (this.sprint > 0) {
            this.sprint = 0;
            Press.free(mc().options.keySprint);
         }
      }

      private static net.minecraft.client.Minecraft mc() {
         return net.minecraft.client.Minecraft.getInstance();
      }

      private void end() {
         if (methclient.util.Eat.own || !methclient.util.Eat.on()) {
            Press.hold(mc().options.keyUse, false);
         }

         methclient.util.Eat.own = false;
         if (this.sneaking) {
            Press.hold(mc().options.keyShift, false);
            this.sneaking = false;
         }
      }

      private boolean look(float y, float p) {
         float py = Compat.clamp(p, -90.0F, 90.0F);
         Rot.look(() -> Rot.far(y, py), this.speed, 0.0, 42);
         return Math.abs(Mth.wrapDegrees(mc().player.getYRot() - y)) < 1.5 && Math.abs(mc().player.getXRot() - py) < 1.5;
      }

      public void start(java.util.List<Grip> l, double speed) {
         net.minecraft.client.Minecraft mc = mc();
         this.old = Inv.selected();
         this.speed = speed;
         this.seq.start(2000, this::end);

         for (Grip g : l) {
            int d = g.delay;
            float[] goal = new float[2];
            boolean[] set = new boolean[]{false};
            switch (g.kind) {
               case 1:
                  this.seq.run(d, () -> Inv.select(g.slot - 1));
                  break;
               case 2:
                  this.seq.run(d, () -> Inv.select(Inv.hotbar(s -> !s.isEmpty() && g.item.test(s))));
                  break;
               case 3:
                  this.seq.run(d, () -> ((MinecraftClientAccessor)mc).meth$use());
                  break;
               case 4:
                  this.seq.run(d, () -> {
                     methclient.util.Eat.own = true;
                     Press.hold(mc.options.keyUse, true);
                     ((MinecraftClientAccessor)mc).meth$use();
                  }).run(g.ticks, () -> {
                     Press.hold(mc.options.keyUse, false);
                     if (mc.player.isUsingItem()) {
                        mc.gameMode.releaseUsingItem(mc.player);
                     }

                     methclient.util.Eat.own = false;
                  });
                  break;
               case 5:
                  this.seq.run(d, () -> ((MinecraftClientAccessor)mc).meth$attack());
                  break;
               case 6:
                  this.seq.run(d, () -> {
                     if (mc.player.onGround()) {
                        mc.player.jumpFromGround();
                     }
                  });
                  break;
               case 7:
                  this.seq.run(d, () -> {
                     this.sneaking = true;
                     Press.hold(mc.options.keyShift, true);
                  });
                  break;
               case 8:
                  this.seq.run(d, () -> {
                     this.sneaking = false;
                     Press.hold(mc.options.keyShift, false);
                  });
                  break;
               case 9:
                  // Ohne gedrückte Taste nimmt der Server den Sprint im nächsten Tick wieder weg
                  this.seq.run(d, () -> {
                     this.sprint = 4;
                     Press.hold(mc.options.keySprint, true);
                     mc.player.setSprinting(true);
                  });
                  break;
               case 10:
               case 11:
               case DOWN:
               case UP:
                  this.seq.then(d, () -> {
                     if (!set[0]) {
                        set[0] = true;
                        goal[0] = (g.kind == 11 ? 0.0F : mc.player.getYRot()) + (g.kind < DOWN ? g.yaw : 0.0F);
                        goal[1] = g.kind == DOWN ? 90.0F : g.kind == UP ? -90.0F : (g.kind == 10 ? mc.player.getXRot() : 0.0F) + g.pitch;
                     }

                     return this.look(goal[0], goal[1]);
                  });
                  break;
               case 12:
                  this.seq
                     .then(
                        d,
                        () -> {
                           Entity t = null;

                           for (Entity e : mc.level.entitiesForRendering()) {
                              if (Targets.foe(e)
                                 && e.distanceTo(mc.player) < 10.0F
                                 && (t == null || Rot.angleTo(e.getBoundingBox().getCenter()) < Rot.angleTo(t.getBoundingBox().getCenter()))) {
                                 t = e;
                              }
                           }

                           if (t == null) {
                              return true;
                           }

                           float[] a = Rot.angles(Rot.body(t));
                           return this.look(a[0], a[1]);
                        }
                     );
                  break;
               case 13:
                  this.seq
                     .run(d, () -> mc.getConnection().send(new ServerboundPlayerActionPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN)));
                  break;
               case 14:
                  this.seq.run(d, () -> Compat.drop());
                  break;
               case 15:
                  this.seq.run(d, () -> Client.say(g.text));
                  break;
               case 16:
                  this.seq.run(d, () -> Inv.select(this.old));
                  break;
               case ORDER:
                  this.seq.run(d, () -> methclient.core.Modules.get(Ki.class).order(g.text));
                  break;
               default:
                  this.seq.run(d, () -> {});
            }
         }
      }

      public void tick() {
         if (this.sprint > 0 && --this.sprint == 0) {
            Press.free(mc().options.keySprint);
         }

         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            this.seq.tick();
         }
      }
   }

   public static final int DOWN = 18;
   public static final int UP = 19;
   public static final int ORDER = 20;

   public abstract static class Custom extends Module {
      public static final int STEPS = 14;
      private static final String[] ACT = new String[]{
         "Ende",
         "Hotbar-Platz wählen",
         "Item wählen",
         "Rechtsklick",
         "Rechtsklick halten",
         "Linksklick",
         "Springen",
         "Schleichen an",
         "Schleichen aus",
         "Sprint an",
         "Blick drehen",
         "Blick auf festen Winkel",
         "Auf Gegner schauen",
         "Nebenhand tauschen",
         "Wegwerfen",
         "Text schreiben",
         "Vorheriger Platz",
         "Nur warten",
         "Nach unten schauen",
         "Nach oben schauen",
         "Auftrag ausführen"
      };
      private final Setting.Str title;
      private final Setting.Key macro;
      private final Setting.Bool repeat;
      private final Setting.Bool stop;
      private final Setting.Num speed;
      private final Setting.Mode[] act = new Setting.Mode[STEPS];
      private final Setting.Num[] slot = new Setting.Num[STEPS];
      private final Setting.Num[] delay = new Setting.Num[STEPS];
      private final Setting.Num[] yaw = new Setting.Num[STEPS];
      private final Setting.Num[] pitch = new Setting.Num[STEPS];
      private final Setting.Num[] ticks = new Setting.Num[STEPS];
      private final Setting.Listing[] item = new Setting.Listing[STEPS];
      private final Setting.Str[] text = new Setting.Str[STEPS];
      private final Play play = new Play();
      private boolean was;

      Custom(int n) {
         super("Makro " + n, Category.MACRO, false, "Dein eigenes Makro: stell Schritt für Schritt zusammen, was beim Tastendruck passiert. Oder erklär es einfach der KI.");
         this.title = this.str("Eigener Name", "", 24);
         this.macro = this.bind("Makro-Taste", -1);
         this.repeat = this.bool("Wiederholen solange gehalten", false);
         this.stop = this.bool("Abbrechen beim Loslassen", false);
         this.speed = this.num("Dreh-Tempo", 900.0, 60.0, 1800.0, 10.0, "°/s");

         for (int i = 0; i < STEPS; i++) {
            int k = i;
            BooleanSupplier on = () -> k == 0 || !this.act[k - 1].is(0) && this.act[k - 1].visible();
            Setting.Header h = this.header("Schritt " + (i + 1));
            h.when(on);
            this.act[i] = this.mode("Aktion", 0, ACT).when(on);
            this.slot[i] = this.num("Platz", 1.0, 1.0, 9.0, 1.0, "").when(() -> on.getAsBoolean() && this.act[k].is(1));
            this.item[i] = this.list("Welches Item (das erste gefundene)", Setting.Kind.ITEM).when(() -> on.getAsBoolean() && this.act[k].is(2));
            this.ticks[i] = this.num("Halten für", 10.0, 1.0, 100.0, 1.0, "Ticks").when(() -> on.getAsBoolean() && this.act[k].is(4));
            this.yaw[i] = this.num("Nach rechts", 0.0, -180.0, 180.0, 5.0, "°").when(() -> on.getAsBoolean() && (this.act[k].is(10) || this.act[k].is(11)));
            this.pitch[i] = this.num("Nach unten", 0.0, -90.0, 90.0, 5.0, "°").when(() -> on.getAsBoolean() && (this.act[k].is(10) || this.act[k].is(11)));
            this.text[i] = this.str("Text oder /Befehl", "", 200).when(() -> on.getAsBoolean() && (this.act[k].is(15) || this.act[k].is(ORDER)));
            this.delay[i] = this.num("Pause davor", 1.0, 0.0, 100.0, 1.0, "Ticks").when(() -> on.getAsBoolean() && !this.act[k].is(0));
         }
      }

      @Override
      public String title() {
         return this.title.value.isBlank() ? super.title() : this.title.value;
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public void onDisable() {
         this.play.close();
      }

      /** Noch nichts eingestellt? */
      public boolean empty() {
         return this.act[0].is(0);
      }

      public boolean on(int key) {
         return this.macro.binds.stream().anyMatch(b -> b.length == 1 && b[0] == key);
      }

      public String keys() {
         return this.macro.none() ? "" : this.macro.text();
      }

      /** Trägt ein ganzes Makro ein, das alte ist dann weg. ids[i] sind die Items für Schritt i. */
      public void write(String name, int key, boolean repeat, java.util.List<Grip> l, java.util.List<java.util.List<String>> ids) {
         this.clear();
         this.title.value = name.substring(0, Math.min(24, name.length()));
         this.macro.binds.clear();
         this.macro.binds.add(new int[]{key});
         this.repeat.value = repeat;

         for (int i = 0; i < Math.min(STEPS, l.size()); i++) {
            Grip g = l.get(i);
            this.act[i].value = g.kind;
            this.slot[i].value = Math.max(1, g.slot);
            this.ticks[i].value = Math.max(1, g.ticks);
            this.yaw[i].value = g.yaw;
            this.pitch[i].value = g.pitch;
            this.text[i].value = g.text;
            this.delay[i].value = g.delay;
            this.item[i].ids.clear();
            this.item[i].ids.addAll(ids.get(i));
         }

         // Die Taste wird vielleicht gerade noch gehalten
         this.was = true;
         this.set(true, false);
         methclient.core.Config.markDirty();
      }

      public void clear() {
         this.set(false, false);
         this.settings.forEach(Setting::reset);
         methclient.core.Config.markDirty();
      }

      private void start() {
         java.util.List<Grip> l = new ArrayList<>();
         for (int i = 0; i < STEPS && !this.act[i].is(0); i++) {
            Setting.Listing w = this.item[i];
            l.add(new Grip(this.act[i].value, this.slot[i].i(), s -> w.has(s.getItem()), this.ticks[i].i(), this.yaw[i].f(), this.pitch[i].f(), this.text[i].value, this.delay[i].i()));
         }

         this.play.start(l, this.speed.get());
      }

      @Override
      public void onTick() {
         boolean d = this.macro.down();
         if (d && !this.play.running() && (!this.was || this.repeat.value)) {
            this.start();
         }

         if (!d && this.was && this.stop.value) {
            this.play.cancel();
         }

         this.was = d;
         this.play.tick();
      }
   }

   public static class EnchantSwap extends Module {
      private final Setting.Bool loot;
      private final Setting.Bool fire;
      private final Setting.Bool knock;
      private final Setting.Bool smite;
      private final Setting.Num edge;
      private int old = -1;
      private int timer;

      public EnchantSwap() {
         super("Enchant Swap", Category.MACRO, false, "Nimmt genau beim Schlag das Schwert mit der passenden Verzauberung.");
         this.loot = this.bool("Plünderung beim letzten Schlag", true);
         this.fire = this.bool("Verbrennung, wenn das Ziel nicht brennt", true);
         this.smite = this.bool("Bann gegen Untote", true);
         this.knock = this.bool("Rückstoß an Kanten", false).tip("Wenn hinter dem Ziel ein Abgrund ist");
         this.edge = this.num("Abgrund ab", 4.0, 2.0, 30.0, 1.0, "Blöcke").when(() -> this.knock.value);
      }

      private int with(ResourceKey<Enchantment> k) {
         int b = -1;
         int l = 0;

         for (int i = 0; i < 9; i++) {
            int v = Inv.enchant(Inv.get(i), k);
            if (v > l) {
               l = v;
               b = i;
            }
         }

         return b;
      }

      private boolean cliff(Entity t) {
         Vec3 d = t.position().subtract(mc.player.position()).multiply(1.0, 0.0, 1.0).normalize();

         for (int i = 1; i <= 4; i++) {
            BlockPos p = BlockPos.containing(t.position().add(d.scale(i)).add(0.0, 0.1, 0.0));
            if (!Act.state(p).getCollisionShape(mc.level, p).isEmpty()) {
               return false;
            }

            int n = 0;

            while (n < this.edge.i() && Act.state(p.below(n + 1)).getCollisionShape(mc.level, p.below(n + 1)).isEmpty()) {
               n++;
            }

            if (n >= this.edge.i()) {
               return true;
            }
         }

         return false;
      }

      @Override
      public void onAttack(Entity t) {
         if (Pvp.busy <= 0 && t instanceof LivingEntity l && (mc.player.getMainHandItem().is(ItemTags.SWORDS) || mc.player.getMainHandItem().is(ItemTags.AXES))
            )
          {
            int s = -1;
            double dmg = Dmg.weapon(mc.player) * (Combat.critNow() ? 1.5 : 1.0);
            if (this.loot.value && !(t instanceof Player) && Dmg.health(l) <= dmg) {
               s = this.with(Enchantments.LOOTING);
            }

            if (s < 0 && this.knock.value && this.cliff(t)) {
               s = this.with(Enchantments.KNOCKBACK);
            }

            if (s < 0 && this.smite.value && l.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
               s = this.with(Enchantments.SMITE);
            }

            if (s < 0 && this.fire.value && !t.isOnFire() && !t.fireImmune()) {
               s = this.with(Enchantments.FIRE_ASPECT);
            }

            if (s >= 0 && s != Inv.selected()) {
               if (this.old < 0) {
                  this.old = Inv.selected();
               }

               Inv.select(s);
               this.timer = 1;
            }
         }
      }

      private void restore() {
         this.old = -1;
      }

      @Override
      public void afterAttack(Entity t) {
         if (this.old >= 0 && this.timer == 0) {
            this.restore();
         }
      }

      @Override
      public void onTick() {
         if (this.old >= 0 && --this.timer <= 0) {
            this.restore();
         }
      }

      @Override
      public void onDisable() {
         if (this.old >= 0) {
            this.restore();
         }
      }
   }

   public static class Macro1 extends Macros.Custom {
      public Macro1() {
         super(1);
      }
   }

   public static class Macro2 extends Macros.Custom {
      public Macro2() {
         super(2);
      }
   }

   public static class Macro3 extends Macros.Custom {
      public Macro3() {
         super(3);
      }
   }

   public static class Macro4 extends Macros.Custom {
      public Macro4() {
         super(4);
      }
   }

   public static class Macro5 extends Macros.Custom {
      public Macro5() {
         super(5);
      }
   }

   public static class Macro6 extends Macros.Custom {
      public Macro6() {
         super(6);
      }
   }

   public static class PearlCatch extends Module {
      private final Setting.Key macro;
      private final Setting.Mode dir;
      private final Setting.Num up;
      private final Setting.Num delay;
      private final Setting.Num speed;
      private final Setting.Num tolerance;
      private final Setting.Num backDelay;
      private final Setting.Bool show;
      private final Setting.Bool mace;
      private final Setting.Bool view;
      private final Setting.Bool preview;
      private final Setting.Color cPearl;
      private final Setting.Color cWind;
      private final Setting.Color cHit;
      private final Seq seq = new Seq();
      private boolean was;
      private int old;
      private int age;
      private float yaw0;
      private float pitch0;
      private Vec3 from;
      private Vec3 vel;
      private Supplier<Vec3> look;
      private long shown;
      private Meet meet;
      /** Treffpunkt, wenn die Windkugel erst im nächsten Tick fliegt: dorthin dreht sich die Kamera schon. */
      private Meet next;
      private Entity pearl;

      public PearlCatch() {
         super("Pearl Catch", Category.MACRO, false, "Wirft eine Perle, rechnet ihre Flugbahn aus und trifft sie mit einer Windkugel in der Luft.");
         this.macro = this.bind("Makro-Taste", -1);
         this.dir = this.mode("Richtung der Perle", 0, "Blickrichtung", "Schräg nach oben", "Gerade nach oben", "Zum nächsten Gegner");
         this.up = this.num("Neigung nach oben", 60.0, 10.0, 89.0, 1.0, "°").when(() -> this.dir.is(1));
         this.header("Ablauf");
         this.delay = this.num("Windkugel frühestens nach", 1.0, 1.0, 20.0, 1.0, "Ticks");
         this.speed = this.num("Dreh-Tempo", 1200.0, 60.0, 1800.0, 10.0, "°/s").lv(1500.0, 1800.0);
         this.tolerance = this.num("Genauigkeit", 1.0, 0.2, 5.0, 0.1, "°").tip("Wirft erst, wenn die Kamera so genau zielt");
         this.mace = this.bool("Danach Streitkolben in die Hand", true);
         this.view = this.bool("Blick zurückdrehen", true);
         this.backDelay = this.num("Blick zurückdrehen nach", 2.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.header("Anzeige");
         this.show = this.bool("Flugbahnen zeigen", true);
         this.preview = this.bool("Treffpunkt schon vorher zeigen, wenn ich eine Perle halte", true).when(() -> this.show.value);
         this.cPearl = this.color("Farbe Perle", -10499656).when(() -> this.show.value);
         this.cWind = this.color("Farbe Windkugel", -927325).when(() -> this.show.value);
         this.cHit = this.color("Farbe Treffpunkt", -892868).when(() -> this.show.value);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public void onDisable() {
         this.seq.cancel();
      }

      /** at: Dort treffen sich beide. aim: Dorthin muss ich dafür schauen, mein eigener Schwung ist schon abgezogen. */
      private record Meet(Vec3 at, Vec3 aim) {
      }

      /**
       * since: So viele Ticks nach der Perle kommt die Windkugel. Der Server bewegt in jedem Tick erst die Perle, und die prüft dabei, ob auf ihrem
       * Stück gerade die Windkugel steht. Danach fliegt die Windkugel weiter.
       */
      private static Meet meet(Vec3 from, Vec3 vel, int since, Vec3 eye) {
         Vec3 p = from, v = vel, own = Ballistics.own();

         for (int n = 1; n < 100; n++) {
            Vec3 was = p;
            v = Ballistics.next(v, 0.03, 0.99, true);
            p = p.add(v);
            int k = n - 1 - since;
            if (k > 0) {
               Vec3 gone = own.scale(k), a = was.subtract(gone).subtract(eye), b = p.subtract(gone).subtract(eye);
               double r = 1.5 * k;
               if (a.length() <= r) {
                  // Auf dem Stück von a nach b ist die Windkugel genau so weit
                  double lo = 0.0, hi = 1.0;

                  for (int i = 0; i < 12 && b.length() > r; i++) {
                     double m = (lo + hi) / 2.0;
                     if (a.lerp(b, m).length() > r) {
                        hi = m;
                     } else {
                        lo = m;
                     }
                  }

                  Vec3 q = a.lerp(b, hi).add(eye);
                  return new Meet(q.add(gone), q);
               }
            }
         }

         return null;
      }

      /**
       * Wo die Perle in die Windkugel fliegt, oder null. Nur die Perle prüft das, und sie muss dafür von außen in deren Hülle hinein: Die Windkugel
       * muss also schon ein Stück vor ihr sein.
       */
      private static Vec3 hit(Vec3 from, Vec3 vel, Vec3 eye, Vec3 wind, int since) {
         Vec3 p = from, v = vel, w = null;

         for (int n = 1; n < 80; n++) {
            if (n - 1 == since) {
               w = eye;
            }

            v = Ballistics.next(v, 0.03, 0.99, true);
            Vec3 to = p.add(v);
            if (w != null) {
               double m = Math.max(0.0, Math.min(0.3, (n - 2) / 20.0)), r = 0.15625 + m;
               Vec3 h = new AABB(w.x - r, w.y - m, w.z - r, w.x + r, w.y + 0.3125 + m, w.z + r).clip(p, to).orElse(null);
               if (h != null) {
                  return h;
               }

               w = w.add(wind);
            }

            p = to;
         }

         return null;
      }

      /** Der Blick, bei dem es am sichersten klappt: Jeder Wurf streut bis zu ein Grad, und die Windkugel kann einen Tick früher oder später ankommen. */
      private static Meet plan(Vec3 from, Vec3 vel, int since, Vec3 eye) {
         Meet m = meet(from, vel, since, eye);
         if (m == null) {
            return null;
         }

         Vec3 own = Ballistics.own();
         float[] a = Rot.angles(m.aim());
         int n = 57;
         double[] good = new double[n];
         Vec3[] at = new Vec3[n];
         double best = 0.0;
         int pick = -1;

         for (int i = 0; i < n; i++) {
            Vec3 w = Vec3.directionFromRotation(a[1] + (i - n / 2) * 0.25F, a[0]).scale(1.5).add(own);
            at[i] = hit(from, vel, eye, w, since);
            good[i] = (at[i] != null ? 0.7 : 0.0) + (hit(from, vel, eye, w, since + 1) != null ? 0.15 : 0.0) + (since > 1 && hit(from, vel, eye, w, since - 1) != null ? 0.15 : 0.0);
         }

         for (int i = 0; i < n; i++) {
            double sum = 0.0;

            for (int j = -4; j <= 4; j++) {
               sum += i + j < 0 || i + j >= n ? 0.0 : good[i + j] * (5 - Math.abs(j));
            }

            if (at[i] != null && sum > best) {
               best = sum;
               pick = i;
            }
         }

         return pick < 0 ? null : new Meet(at[pick], eye.add(Vec3.directionFromRotation(a[1] + (pick - n / 2) * 0.25F, a[0]).scale(20.0)));
      }

      /** Sobald meine Perle zu sehen ist, steht fest, wie sie beim Abwurf gestreut hat. */
      private void track() {
         if (this.pearl == null) {
            for (Entity e : mc.level.entitiesForRendering()) {
               if (e instanceof ThrownEnderpearl p && p.getOwner() == mc.player && p.tickCount <= Math.min(5, this.age) && p.position().distanceTo(this.from) < 9.0) {
                  Vec3 at = p.position(), v = p.getDeltaMovement();

                  // Je nach Server kommt sie mit dem Stand vor oder nach ihrem ersten Tick an: so weit zurückrechnen, bis sie bei mir am Auge ist
                  for (int i = 0; i < 8; i++) {
                     if (at.distanceTo(this.from) < 0.6 && v.distanceTo(this.vel) < 0.2) {
                        this.from = at;
                        this.vel = v;
                        break;
                     }

                     at = at.subtract(v);
                     v = v.scale(1.0 / 0.99).add(0.0, 0.03, 0.0);
                  }

                  this.pearl = p;
                  return;
               }
            }
         }
      }

      private float[] aim() {
         float y = mc.player.getYRot();
         if (this.dir.is(1)) {
            return new float[]{y, -this.up.f()};
         }

         if (this.dir.is(2)) {
            return new float[]{y, -89.0F};
         }

         if (this.dir.is(3)) {
            Entity t = null;

            for (Entity e : mc.level.entitiesForRendering()) {
               if (Targets.foe(e) && e.distanceTo(mc.player) < 60.0F && (t == null || e.distanceTo(mc.player) < t.distanceTo(mc.player))) {
                  t = e;
               }
            }

            if (t != null) {
               float p = Ballistics.pitchFor(mc.player.getEyePosition(), t.getEyePosition().add(0.0, 2.0, 0.0), 1.5, 0.03, true);
               if (!Float.isNaN(p)) {
                  return new float[]{Rot.angles(t.getEyePosition())[0], p};
               }
            }
         }

         return new float[]{y, mc.player.getXRot()};
      }

      private static Vec3 throwVel(float yaw, float pitch) {
         return Ballistics.velocity(Ballistics.PEARL, yaw, pitch, true);
      }

      /** Geht der Wurf damit genau in diesem Tick raus? Einen Tick später fliegen beide aneinander vorbei. */
      private boolean now(net.minecraft.world.item.Item i) {
         return mc.player.getMainHandItem().is(i) && Act.now() && !Inv.blocked();
      }

      private void start() {
         int p = Inv.hotbar(Items.ENDER_PEARL);
         int w = Inv.hotbar(Items.WIND_CHARGE);
         if (p >= 0 && w >= 0) {
            if (!mc.player.getCooldowns().isOnCooldown(Inv.get(p))) {
               this.old = Inv.selected();
               this.yaw0 = mc.player.getYRot();
               this.pitch0 = mc.player.getXRot();
               float[] a = this.aim();
               this.look = () -> Rot.far(a[0], a[1]);
               this.seq
                  .start(80, () -> {
                     this.look = null;
                     int m = this.mace.value ? Inv.hotbar(Items.MACE) : -1;
                     if (m >= 0) {
                        Inv.select(m);
                     }
                  })
                  .then(
                     0,
                     () -> Math.abs(Mth.wrapDegrees(mc.player.getYRot() - a[0])) < this.tolerance.get()
                        && Math.abs(mc.player.getXRot() - a[1]) < this.tolerance.get()
                  )
                  .then(0, () -> {
                     Inv.select(Inv.hotbar(Items.ENDER_PEARL));
                     if (!this.now(Items.ENDER_PEARL)) {
                        return false;
                     }

                     this.from = mc.player.getEyePosition().add(0.0, -0.1, 0.0);
                     this.vel = throwVel(mc.player.getYRot(), mc.player.getXRot());
                     this.age = 0;
                     this.pearl = null;
                     this.meet = null;
                     this.shown = System.currentTimeMillis();
                     Act.useItem(InteractionHand.MAIN_HAND);
                     Inv.select(Inv.hotbar(Items.WIND_CHARGE));
                     // Der Treffpunkt wandert, geworfen wird frühestens im nächsten Tick
                     this.next = plan(this.from, this.vel, 1, mc.player.getEyePosition().add(Ballistics.own()));
                     this.look = () -> this.next == null ? Rot.far(a[0], a[1]) : this.next.aim();
                     return true;
                  })
                  .then(this.delay.i(), () -> {
                     if (this.age > 60) {
                        return true;
                     } else {
                        this.track();
                        Meet m = plan(this.from, this.vel, this.age, mc.player.getEyePosition());
                        this.next = plan(this.from, this.vel, this.age + 1, mc.player.getEyePosition().add(Ballistics.own()));
                        this.meet = m;
                        if (m != null && this.now(Items.WIND_CHARGE) && !(Rot.angleTo(m.aim()) > this.tolerance.get())) {
                           Act.useItem(InteractionHand.MAIN_HAND);
                           Movement.Velocity.boost = 20;
                           return true;
                        } else {
                           return false;
                        }
                     }
                  })
                  .run(this.backDelay.i(), () -> {
                     if (this.view.value) {
                        this.look = () -> Rot.far(this.yaw0, this.pitch0);
                     } else {
                        this.look = null;
                     }
                  })
                  .then(0, () -> !this.view.value || Math.abs(mc.player.getXRot() - this.pitch0) < 3.0F);
            }
         } else {
            Notify.warn(this.name, p < 0 ? "Keine Enderperle in der Hotbar" : "Keine Windkugel in der Hotbar");
         }
      }

      @Override
      public void onTick() {
         boolean d = this.macro.down();
         if (d && !this.was && !this.seq.running()) {
            this.start();
         }

         this.was = d;
         if (this.from != null) {
            this.age++;
         }

         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            if (this.look != null) {
               Rot.look(this.look, this.speed.get(), 0.0, 41);
            }

            this.seq.tick();
         }
      }

      private void draw(Draw d, Vec3 f, Vec3 v, Vec3 m, Vec3 eye, float a) {
         Vec3 p = f;

         for (int i = 0; i < 70; i++) {
            v = Ballistics.next(v, 0.03, 0.99, true);
            Vec3 n = p.add(v);
            d.line3d(p, n, 1.6F, Draw.fade(this.cPearl.get(), a));
            if (m != null && n.distanceTo(m) < 0.8) {
               break;
            }

            p = n;
         }

         if (m != null) {
            d.line3d(eye, m, 1.6F, Draw.fade(this.cWind.get(), a));
            float[] s = d.project(m);
            if (s != null) {
               d.ring(s[0], s[1], 5.0F, 1.4F, Draw.fade(this.cHit.get(), a));
               d.pearl(s[0], s[1], 2.0F, this.cHit.get());
            }
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (this.show.value) {
            Vec3 eye = mc.player.getEyePosition(d.partial).add(0.0, -0.15, 0.0);
            float f = 1.0F - (float)(System.currentTimeMillis() - this.shown) / 3000.0F;
            if (this.from != null && f > 0.0F) {
               this.draw(d, this.from, this.vel, this.meet == null ? null : this.meet.at(), eye, Math.min(1.0F, f * 2.0F));
            } else if (this.preview.value && mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
               float[] a = this.aim();
               Vec3 v = throwVel(a[0], a[1]);
               Vec3 p = mc.player.getEyePosition().add(0.0, -0.1, 0.0);
               Meet m = meet(p, v, Math.max(3, this.delay.i()), eye);
               this.draw(d, p, v, m == null ? null : m.at(), eye, 0.7F);
            }
         }
      }
   }

   public static class PearlChase extends Module {
      private final Setting.Num range;
      private final Setting.Num min;
      private final Setting.Num speed;
      private final Setting.Num side;
      private final Setting.Bool keyOnly;
      private final Setting.Mode where;
      private final Setting.Key macro;
      private final Set<Integer> done = new HashSet<>();
      private final Seq seq = new Seq();
      private int old;
      /** Gier und Neigung für den Wurf an die beste Stelle. */
      private float[] aim;

      public PearlChase() {
         super(
            "Perle hinterher",
            Category.MACRO,
            false,
            "Wirft dein Gegner eine Enderperle, wirfst du sofort deine eigene: neben seinen Landepunkt oder genau dahin."
         );
         this.words = "Pearl Enderperle Follow Chase";
         this.where = this.mode("Wohin", 1, "Genau auf seinen Landepunkt", "Neben ihn").main();
         this.side = this.num("Abstand daneben", 2.0, 1.0, 4.0, 0.5, "Blöcke").<Setting>main().when(() -> this.where.is(1));
         this.keyOnly = this.bool("Nur solange die Taste gehalten wird", false);
         this.macro = this.bind("Taste", -1).when(() -> this.keyOnly.value);
         this.range = this.num("Gegner bis Abstand", 30.0, 5.0, 100.0, 5.0, "Blöcke");
         this.min = this.num("Nur wenn er weiter kommt als", 6.0, 0.0, 40.0, 1.0, "Blöcke");
         this.speed = this.num("Dreh-Tempo", 900.0, 60.0, 1800.0, 10.0, "°/s").lv(1400.0, 1800.0);
      }

      @Override
      public void onDisable() {
         this.seq.cancel();
         this.done.clear();
      }

      @Override
      public void onTick() {
         if (this.seq.running()) {
            Pvp.busy = Math.max(Pvp.busy, 2);
            this.seq.tick();
         } else if (mc.gui.screen() == null && (!this.keyOnly.value || this.macro.down())) {
            for (Entity e : mc.level.entitiesForRendering()) {
               if (e instanceof ThrownEnderpearl p
                  && !this.done.contains(e.getId())
                  && p.getOwner() instanceof LivingEntity o
                  && o != mc.player
                  && Targets.foe(o)
                  && !(o.distanceTo(mc.player) > this.range.get())) {
                  this.done.add(e.getId());
                  if (this.done.size() > 200) {
                     this.done.clear();
                  }

                  Ballistics.Flight f = Ballistics.fly(p.position(), p.getDeltaMovement(), 0.03, 0.99, true, o, 200);
                  this.aim = null;
                  if (f.landed() && !(f.end().distanceTo(mc.player.position()) < this.min.get())) {
                     Vec3 target = this.where.is(0) ? f.end() : this.beside(f.end(), o);
                     if (target == null) {
                        Notify.warn(this.name, "Neben seinem Landepunkt ist kein Platz, genau dahin");
                        target = f.end();
                     }

                     if (this.aim == null) {
                        this.aim = Ballistics.aim(target, 1.5, 0.03, 0.99, 1.5);
                     }

                     int s = Inv.hotbar(Items.ENDER_PEARL);
                     if (s < 0) {
                        Notify.bad(this.name, "Keine Enderperle in der Hotbar");
                     } else if (!mc.player.getCooldowns().isOnCooldown(Inv.get(s))) {
                        float[] aim = this.aim;
                        if (aim != null) {
                           float yaw = aim[0];
                           float pitch = aim[1];
                           this.old = Inv.selected();
                              this.seq.start(40, () -> {}).then(0, () -> {
                                 Rot.look(() -> Rot.far(yaw, pitch), this.speed.get(), 0.0, 41);
                                 return Math.abs(Mth.wrapDegrees(mc.player.getYRot() - yaw)) < 0.5 && Math.abs(mc.player.getXRot() - pitch) < 0.5;
                              }).run(0, () -> {
                                 Inv.select(s);
                                 Act.useItem(InteractionHand.MAIN_HAND);
                              }).run(2, () -> {});

                           return;
                        }

                        Notify.warn(this.name, "Dorthin kommt keine Perle");
                     }
                  }
               }
            }
         }
      }

      /** Die Stelle neben seinem Landepunkt, an der ich am schnellsten bin. Steht jemand im Weg, müsste ich sonst hoch darüber werfen. */
      private Vec3 beside(Vec3 land, LivingEntity o) {
         Vec3 best = null;
         double bestD = Double.MAX_VALUE;
         ArrayList<Vec3> spots = new ArrayList<>();
         double r = this.side.get();

         for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8.0;
            Vec3 c = land.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);

            for (int dy = 2; dy >= -3; dy--) {
               BlockPos feet = BlockPos.containing(c.x, land.y + dy, c.z);
               BlockPos under = feet.below();
               VoxelShape sh = Act.state(under).getCollisionShape(mc.level, under);
               if (!sh.isEmpty()
                  && Act.state(feet).getCollisionShape(mc.level, feet).isEmpty()
                  && Act.state(feet.above()).getCollisionShape(mc.level, feet.above()).isEmpty()) {
                  if (!Act.state(under).is(Blocks.LAVA) && !Act.state(feet).is(Blocks.LAVA)) {
                     Vec3 spot = new Vec3(feet.getX() + 0.5, under.getY() + sh.max(Axis.Y), feet.getZ() + 0.5);
                     spots.add(spot);
                  }
                  break;
               }
            }
         }

         for (Vec3 spot : spots) {
            float[] a = Ballistics.aim(spot, 1.5, 0.03, 0.99, 0.8);
            if (a != null) {
               double d = Ballistics.fly(
                     mc.player.getEyePosition().add(0.0, -0.1, 0.0),
                     Ballistics.velocity(Ballistics.PEARL, a[0], a[1], true),
                     0.03,
                     0.99,
                     true,
                     mc.player,
                     200
                  )
                  .ticks()
                  + Math.abs(spot.y - land.y) * 2.0;
               if (d < bestD) {
                  bestD = d;
                  best = spot;
                  this.aim = a;
               }
            }
         }

         return best;
      }
   }

   public static class ShieldDrain extends Module {
      private final Human.Gate gate = new Human.Gate();
      private final Setting.Num fall;
      private final Setting.Num hits;
      private final Setting.Num reset;
      private final Setting.Mode pick;
      private final Setting.Bool axe;
      private final Setting.Bool players;
      private final Setting.Bool count;
      private final Setting.Bool auto;
      private int old = -1;
      private int timer;
      private int done;
      private Entity last;
      private long time;

      public ShieldDrain() {
         super("Shield Drain", Category.MACRO, false, "Schlägt mit dem Streitkolben auf den Schild, bis er kaputt ist, und nimmt erst danach die Axt.");
         this.auto = this.bool("Von selbst zuschlagen", true).tip("Schlägt beim Fallen von selbst auf den Schild, du musst nicht klicken");
         this.fall = this.num("Ab Fallhöhe", 1.6, 0.0, 40.0, 0.1, "Blöcke").tip("Je höher, desto mehr Haltbarkeit verliert der Schild");
         this.hits = this.num("Schläge bis zur Axt", 3.0, 1.0, 20.0, 1.0, "");
         this.axe = this.bool("Danach Axt nehmen", true);
         this.pick = this.mode("Welcher Streitkolben", 1, "Meister Schaden", "Breach zuerst", "Dichte zuerst", "Erster in der Hotbar");
         this.reset = this.num("Neu zählen nach", 6.0, 1.0, 60.0, 1.0, "Sekunden");
         this.players = this.bool("Nur gegen Spieler", false);
         this.count = this.bool("Schild-Haltbarkeit melden", true);
      }

      @Override
      public String info() {
         return this.done == 0 ? "" : this.done + "/" + this.hits.i();
      }

      private void restore() {
         this.old = -1;
      }

      @Override
      public void onDisable() {
         if (this.old >= 0) {
            this.restore();
         }

         this.done = 0;
      }

      @Override
      public void onAttack(Entity t) {
         int s = this.swap(t);
         if (s >= 0) {
            Inv.select(s);
         }
      }

      /** Zählt den Schlag auf den Schild mit. Zurück kommt der Platz, mit dem er sein soll, sonst -1. */
      private int swap(Entity t) {
         int s = -1;
         if (t instanceof LivingEntity l && (!this.players.value || t instanceof Player) && l.isBlocking()) {
            if (t != this.last || System.currentTimeMillis() - this.time > this.reset.get() * 1000.0) {
               this.done = 0;
            }

            this.last = t;
            this.time = System.currentTimeMillis();
            boolean drain = this.done < this.hits.i() && mc.player.fallDistance >= this.fall.get();
            s = drain ? Pvp.bestMace(l, this.pick.value) : (this.axe.value && this.done >= this.hits.i() ? Inv.hotbar(i -> i.is(ItemTags.AXES)) : -1);
            if (s >= 0) {
               if (drain) {
                  this.done++;
               } else {
                  this.done = 0;
               }

               if (this.old < 0 && s != Inv.selected()) {
                  this.old = Inv.selected();
               }

               this.timer = 3;
               Pvp.busy = 2;
               ItemStack sh = l.getUseItem();
               if (this.count.value && sh.is(Items.SHIELD)) {
                  Notify.push(l.getName().getString(), Lang.f("Schild: noch %s %%", Math.round(Inv.durability(sh) * 100.0)), -998308);
               }
            }
         }

         return s;
      }

      /** Wen mein Blick genau jetzt trifft. Das Fadenkreuz vom Spiel ist noch vom Anfang des Ticks, beim Fallen wäre es damit schon zu spät. */
      private static LivingEntity seen() {
         LivingEntity best = null;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && e != mc.player && l.isAlive() && methclient.util.Seen.real(e) && Act.distance(e) <= mc.player.entityInteractionRange()
               && (best == null || Act.distance(e) < Act.distance(best)) && Act.looksAt(e)) {
               best = l;
            }
         }

         return best;
      }

      @Override
      public void onTick() {
         if (this.old >= 0) {
            if (--this.timer <= 0) {
               this.restore();
            }
         } else if (this.auto.value
            && mc.gui.screen() == null
            && (mc.player.fallDistance >= this.fall.get() || this.done >= this.hits.i())
            && !(methclient.util.Pace.charge(true) < 0.9F)) {
            LivingEntity l = seen();
            // Ohne Streitkolben in der Leiste oder mit Elytra gibt es nichts leer zu schlagen
            if (l != null && l.isBlocking() && (!this.players.value || l instanceof Player) && (this.done >= this.hits.i() || Pvp.bestMace(l, this.pick.value) >= 0)) {
               int slack = Human.slack(l, mc.player.entityInteractionRange(), !mc.player.onGround());
               if (this.gate.aimed(l, slack)) {
                  if (slack > 0 || mc.player.onGround()) {
                     Act.attack(l);
                  } else {
                     // Im nächsten Tick bin ich schon gelandet, dann zählt der Fall nicht mehr
                     int s = this.swap(l);
                     if (s >= 0) {
                        Inv.selectNow(s);
                     }

                     Act.attackNow(l);
                  }
               }
            }
         }
      }
   }
}
