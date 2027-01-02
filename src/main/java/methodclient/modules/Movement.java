package methodclient.modules;

import methodclient.util.Human;
import methodclient.util.Press;
import methodclient.util.Compat;
import methodclient.core.Category;
import methodclient.core.Keys;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.mixin.KeyBindingAccessor;
import methodclient.util.Act;
import methodclient.util.Inv;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Movement {
   public static int freeze;
   public static int noForward;
   public static int tapBack;
   /** Springt im nächsten Tick, auch ohne Leertaste. */
   public static boolean hop;
   private static Vec3 step;

   private Movement() {
   }

   public static Input modify(Input i) {
      i = methodclient.util.Press.way(i);
      if (hop) {
         hop = false;
         i = new Input(i.forward(), i.backward(), i.left(), i.right(), true, i.shift(), i.sprint());
      }

      if (freeze > 0) {
         freeze--;
         return Input.EMPTY;
      }

      if (Modules.active(Movement.Freecam.class)) {
         return Input.EMPTY;
      }

      if (methodclient.util.Sight.split()) {
         return methodclient.util.Sight.keys(i);
      }

      Vec3 to = step;
      step = null;
      if (to != null && !i.forward() && !i.backward() && !i.left() && !i.right()) {
         // Es gibt nur acht Richtungen, ausgehend vom Blick
         double yaw = Math.toRadians(Minecraft.getInstance().player.getYRot()), ahead = to.z * Math.cos(yaw) - to.x * Math.sin(yaw), left = to.x * Math.cos(yaw) + to.z * Math.sin(yaw);
         return new Input(ahead > 0.38, ahead < -0.38, left > 0.38, left < -0.38, i.jump(), i.shift(), false);
      }

      boolean f = i.forward();
      boolean b = i.backward();
      if (noForward > 0) {
         noForward--;
         f = false;
      }

      if (tapBack > 0) {
         tapBack--;
         f = false;
         b = true;
      }

      return f == i.forward() && b == i.backward() ? i : new Input(f, b, i.left(), i.right(), i.jump(), i.shift(), i.sprint());
   }

   /** Im nächsten Tick einen Schritt in diese Richtung, egal wohin ich schaue. Lauftasten des Spielers gehen vor. */
   public static void step(Vec3 dir) {
      step = dir;
   }

   /** Wohin der Spieler laufen will, vom Bild aus gesehen. */
   static Vec3 wish() {
      Minecraft mc = Minecraft.getInstance();
      double f = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
      double s = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
      if (f == 0.0 && s == 0.0 || Modules.active(Movement.Freecam.class)) {
         return Vec3.ZERO;
      }

      double yaw = Math.toRadians(methodclient.util.Sight.yaw());
      return new Vec3(-Math.sin(yaw) * f + Math.cos(yaw) * s, 0.0, Math.cos(yaw) * f + Math.sin(yaw) * s).normalize();
   }

   static Vec3 dir() {
      if (methodclient.util.Sight.split()) {
         return wish();
      }

      LocalPlayer p = Minecraft.getInstance().player;
      Input i = p.input.keyPresses;
      double f = (i.forward() ? 1 : 0) - (i.backward() ? 1 : 0);
      double s = (i.left() ? 1 : 0) - (i.right() ? 1 : 0);
      if (f == 0.0 && s == 0.0) {
         return Vec3.ZERO;
      }

      double yaw = Math.toRadians(p.getYRot());
      return new Vec3(-Math.sin(yaw) * f + Math.cos(yaw) * s, 0.0, Math.cos(yaw) * f + Math.sin(yaw) * s).normalize();
   }

   public static class AirJump extends Module {
      private final Setting.Num count = this.num("Sprünge in der Luft", 1.0, 1.0, 50.0, 1.0, "").<Setting>lv(2.0, 50.0).tip("50 = unbegrenzt");
      private final Setting.Num power = this.num("Sprungkraft", 100.0, 20.0, 300.0, 5.0, "%");
      private final Setting.Bool hold = this.bool("Leertaste halten reicht", false);
      private int used;
      private int wait;
      private boolean was;
      private boolean ground;

      public AirJump() {
         super("Air Jump", Category.MOVEMENT, false, "Springt auch in der Luft.");
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         }

         boolean j = mc.gui.screen() == null && mc.options.keyJump.isDown();
         if (!mc.player.onGround() && !mc.player.isInWater() && !mc.player.onClimbable()) {
            // Mit diesem Drücken bin ich gerade erst vom Boden abgesprungen, das zählt nicht als Sprung in der Luft
            if (j
               && !this.ground
               && (!this.was || this.hold.value)
               && this.wait == 0
               && (this.used < this.count.i() || this.count.get() >= 50.0)
               && !mc.player.isFallFlying()
               && !mc.player.getAbilities().flying) {
               mc.player.jumpFromGround();
               Vec3 v = mc.player.getDeltaMovement();
               mc.player.setDeltaMovement(v.x, v.y * this.power.get() / 100.0, v.z);
               mc.player.fallDistance = 0.0;
               this.used++;
               this.wait = 6;
            }

            this.was = j;
            this.ground = false;
         } else {
            this.used = 0;
            this.was = j;
            this.ground = true;
         }
      }
   }

   public static class AntiVoid extends Module {
      private final Setting.Num below;
      private final Setting.Num up;
      private final Setting.Mode mode = this.mode("Rettung", 0, "Nach oben springen", "Schweben bleiben");
      private int used;

      public AntiVoid() {
         super("Anti Void", Category.MOVEMENT, false, "Rettet dich, bevor du in die Leere fällst.");
         this.below = this.num("Ab Höhe über der untersten Ebene", 2.0, -40.0, 60.0, 1.0, "Blöcke");
         this.up = this.num("Sprungkraft", 24.0, 8.0, 60.0, 1.0, "Blöcke/s").when(() -> this.mode.is(0));
      }

      @Override
      public void onTick() {
         if (mc.player.onGround()) {
            this.used = 0;
         } else if (!(mc.player.getDeltaMovement().y >= 0.0) && !(mc.player.getY() > mc.level.getMinY() + this.below.get()) && !mc.player.isFallFlying()) {
            for (int y = mc.player.getBlockY(); y >= mc.level.getMinY(); y--) {
               BlockPos p = new BlockPos(mc.player.getBlockX(), y, mc.player.getBlockZ());
               if (!mc.level.getBlockState(p).getCollisionShape(mc.level, p).isEmpty()) {
                  return;
               }
            }

            Vec3 v = mc.player.getDeltaMovement();
            if (this.mode.is(0)) {
               if (this.used++ < 3) {
                  mc.player.setDeltaMovement(v.x, this.up.get() / 20.0, v.z);
               }
            } else {
               mc.player.setDeltaMovement(v.x, 0.0, v.z);
            }

            mc.player.fallDistance = 0.0;
         }
      }
   }

   public static class AutoElytra extends Module {
      private final Setting.Num fall = this.num("Ab Fallhöhe", 4.0, 0.5, 50.0, 0.5, "Blöcke");
      private final Setting.Num height = this.num("Nur wenn Platz nach unten", 4.0, 0.0, 60.0, 1.0, "Blöcke");
      private final Setting.Bool jump = this.bool("Sofort bei doppelt Springen", true);
      private int wait;
      private boolean was;

      public AutoElytra() {
         super("Auto Elytra", Category.MOVEMENT, false, "Öffnet die Elytra von alleine beim Fallen.");
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         }

         boolean j = mc.options.keyJump.isDown();
         boolean again = j && !this.was && !mc.player.onGround();
         this.was = j;
         if (this.wait <= 0
            && !mc.player.isFallFlying()
            && !mc.player.onGround()
            && !mc.player.isInWater()
            && mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            if (!this.jump.value || !again) {
               if (mc.player.fallDistance < this.fall.get()) {
                  return;
               }

               for (int i = 1; i <= this.height.i(); i++) {
                  BlockPos p = mc.player.blockPosition().below(i);
                  if (!mc.level.getBlockState(p).getCollisionShape(mc.level, p).isEmpty()) {
                     return;
                  }
               }
            }

            mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
            this.wait = 8;
         }
      }
   }

   public static class AutoJump extends Module {
      private final Setting.Bool edge;
      private final Setting.Bool moving = this.bool("Nur beim Laufen", true);

      public AutoJump() {
         super("Bunny Hop", Category.MOVEMENT, false, "Springt automatisch.");
         this.edge = this.bool("Nur an Kanten (Parkour)", false);
      }

      @Override
      public void onTick() {
         if (mc.player.onGround() && !mc.player.isShiftKeyDown() && mc.gui.screen() == null && (!this.moving.value || Movement.dir() != Vec3.ZERO)) {
            if (this.edge.value) {
               AABB b = mc.player.getBoundingBox().move(0.0, -0.5, 0.0).inflate(-0.001, 0.0, -0.001);
               if (!mc.level.noCollision(mc.player, b)) {
                  return;
               }
            }

            mc.player.jumpFromGround();
         }
      }
   }

   public static class AutoRocket extends Module {
      private final Setting.Num slow = this.num("Langsamer als", 22.0, 2.0, 60.0, 1.0, "Blöcke/s");
      private final Setting.Num pause;
      private final Setting.Num up = this.num("Nur wenn ich höchstens so steil nach unten schaue", 30.0, -90.0, 90.0, 5.0, "°");
      private final Setting.Bool forward = this.bool("Nur solange Vorwärts gedrückt", true);
      private final Setting.Bool inventory = this.bool("Raketen aus dem Inventar nachlegen", true);
      private int wait;

      public AutoRocket() {
         super("Auto Rakete", Category.MOVEMENT, false, "Zündet beim Elytra-Flug von alleine eine Rakete, wenn du langsam wirst.");
         this.pause = this.num("Pause dazwischen", 30.0, 5.0, 200.0, 5.0, "Ticks");
      }

      @Override
      public void onTick() {
         if (this.wait > 0) {
            this.wait--;
         } else if (mc.player.isFallFlying()
            && mc.gui.screen() == null
            && (!this.forward.value || mc.options.keyUp.isDown())
            && !(mc.player.getXRot() > this.up.get())
            && !(mc.player.getDeltaMovement().length() * 20.0 > this.slow.get())) {
            if (mc.player.getOffhandItem().is(Items.FIREWORK_ROCKET)) {
               Act.useItem(InteractionHand.OFF_HAND);
               this.wait = Human.around(this.pause.i());
            } else {
               int s = Inv.hotbar(Items.FIREWORK_ROCKET);
               if (s >= 0) {
                  Inv.select(s);
                  Act.useItem(InteractionHand.MAIN_HAND);
                  this.wait = Human.around(this.pause.i());
               } else {
                  if (this.inventory.value && Inv.ownInventory()) {
                     for (int i = 9; i < 36; i++) {
                        if (Inv.get(i).is(Items.FIREWORK_ROCKET)) {
                           Inv.toHotbar(i, 8);
                           this.wait = 3;
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static class AutoSneak extends Module {
      private final Setting.Bool gui = this.bool("Auch bei offenem Inventar", false);

      public AutoSneak() {
         super("Auto Sneak", Category.MOVEMENT, true, "Schleicht dauernd, ohne dass du die Taste hältst.");
      }

      @Override
      public void onDisable() {
         Press.hold(mc.options.keyShift, false);
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() == null || this.gui.value) {
            Press.hold(mc.options.keyShift, true);
         }
      }
   }

   public static class AutoWalk extends Module {
      public AutoWalk() {
         super("Auto Walk", Category.MOVEMENT, false, "Läuft von alleine geradeaus.");
      }

      @Override
      public void onTick() {
         Press.hold(mc.options.keyUp, true);
      }

      @Override
      public void onDisable() {
         Press.hold(mc.options.keyUp, false);
      }
   }

   public static class BoatFly extends Module {
      private final Setting.Num speed = this.num("Tempo", 12.0, 1.0, 60.0, 1.0, "Blöcke/s");
      private final Setting.Num vertical = this.num("Hoch/Runter-Tempo", 8.0, 1.0, 40.0, 1.0, "Blöcke/s");
      private final Setting.Num sink = this.num("Langsames Sinken", 0.4, 0.0, 5.0, 0.1, "Blöcke/s");

      public BoatFly() {
         super("Boat Fly", Category.MOVEMENT, false, "Fliegt mit Booten und anderen Reittieren.");
      }

      @Override
      public void onTick() {
         Entity v = mc.player.getVehicle();
         if (v != null) {
            Vec3 d = Movement.dir();
            double y = mc.options.keyJump.isDown()
               ? this.vertical.get() / 20.0
               : (mc.options.keySprint.isDown() ? -this.vertical.get() / 20.0 : -this.sink.get() / 20.0);
            v.setYRot(mc.player.getYRot());
            v.setDeltaMovement(d.x * this.speed.get() / 20.0, y, d.z * this.speed.get() / 20.0);
         }
      }
   }

   public static class Eagle extends Module {
      private final Setting.Num edge = this.num("Abstand zur Kante", 0.12, 0.0, 0.5, 0.01, "Blöcke");
      private final Setting.Bool back = this.bool("Nur beim Rückwärtslaufen", true);
      private final Setting.Bool block = this.bool("Nur mit Blöcken in der Hand", true);
      private boolean held;

      public Eagle() {
         super("Eagle", Category.MOVEMENT, false, "Schleicht von alleine genau an Kanten, damit du sicher Brücken bauen kannst.");
      }

      private void sneak(boolean v) {
         if (v || this.held) {
            Press.hold(mc.options.keyShift, v);
         }

         this.held = v;
      }

      @Override
      public void onDisable() {
         this.sneak(false);
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() == null
            && mc.player.onGround()
            && (!this.back.value || mc.options.keyDown.isDown())
            && (!this.block.value || mc.player.getMainHandItem().getItem() instanceof BlockItem)) {
            AABB b = mc.player.getBoundingBox().inflate(-this.edge.get(), 0.0, -this.edge.get()).move(0.0, -0.4, 0.0);
            this.sneak(mc.level.noCollision(mc.player, b));
         } else {
            this.sneak(false);
         }
      }
   }

   public static class ElytraFly extends Module {
      private final Setting.Num speed;
      private final Setting.Num vertical;
      private final Setting.Mode mode = this.mode("Art", 0, "Tasten-Steuerung", "In Blickrichtung");

      public ElytraFly() {
         super("Elytra Fly", Category.MOVEMENT, false, "Steuert die Elytra ohne Raketen.");
         this.speed = this.num("Tempo", 25.0, 2.0, 80.0, 1.0, "Blöcke/s");
         this.vertical = this.num("Hoch/Runter-Tempo", 12.0, 1.0, 60.0, 1.0, "Blöcke/s").when(() -> this.mode.is(0));
      }

      @Override
      public void onTick() {
         if (mc.player.isFallFlying()) {
            Input i = mc.player.input.keyPresses;
            if (this.mode.is(1)) {
               if (i.forward()) {
                  mc.player.setDeltaMovement(mc.player.getLookAngle().scale(this.speed.get() / 20.0));
               }
            } else {
               Vec3 d = Movement.dir().scale(this.speed.get() / 20.0);
               mc.player.setDeltaMovement(d.x, ((i.jump() ? 1 : 0) - (i.shift() ? 1 : 0)) * this.vertical.get() / 20.0, d.z);
            }
         }
      }
   }

   public static class FastClimb extends Module {
      private final Setting.Num up = this.num("Hoch", 5.0, 2.4, 20.0, 0.2, "Blöcke/s").tip("Vanilla sind 2,4");
      private final Setting.Num down = this.num("Runter", 6.0, 3.0, 30.0, 0.5, "Blöcke/s");

      public FastClimb() {
         super("Fast Climb", Category.MOVEMENT, false, "Klettert Leitern und Ranken schneller.");
      }

      @Override
      public void onTick() {
         if (mc.player.onClimbable()) {
            Vec3 v = mc.player.getDeltaMovement();
            if ((!mc.player.horizontalCollision || Movement.dir() == Vec3.ZERO) && !mc.options.keyJump.isDown()) {
               if (!mc.player.isShiftKeyDown() && v.y < 0.0) {
                  mc.player.setDeltaMovement(v.x, -this.down.get() / 20.0, v.z);
               }
            } else {
               mc.player.setDeltaMovement(v.x, this.up.get() / 20.0, v.z);
            }
         }
      }
   }

   public static class Fly extends Module {
      private final Setting.Num speed = this.num("Tempo", 10.0, 1.0, 60.0, 0.5, "Blöcke/s");
      private final Setting.Num vertical = this.num("Hoch/Runter-Tempo", 8.0, 1.0, 40.0, 0.5, "Blöcke/s");
      private final Setting.Num sink = this.num("Langsames Sinken", 0.0, 0.0, 2.0, 0.05, "Blöcke/s").tip("Manche Server werfen schwebende Spieler raus");

      public Fly() {
         super("Fly", Category.MOVEMENT, false, "Fliegen wie im Kreativmodus.");
      }

      @Override
      public void onDisable() {
         mc.player.setDeltaMovement(Vec3.ZERO);
      }

      @Override
      public void onTick() {
         Vec3 d = Movement.dir();
         Input i = mc.player.input.keyPresses;
         double y = ((i.jump() ? 1 : 0) - (i.shift() ? 1 : 0)) * this.vertical.get() / 20.0 - this.sink.get() / 20.0;
         mc.player.setDeltaMovement(d.x * this.speed.get() / 20.0, y, d.z * this.speed.get() / 20.0);
         mc.player.fallDistance = 0.0;
      }
   }

   public static class Freecam extends Module {
      private final Setting.Num speed = this.num("Tempo", 15.0, 1.0, 80.0, 1.0, "Blöcke/s");
      private final Setting.Bool offDamage = this.bool("Aus bei Schaden", true);
      private Vec3 pos;
      public float yaw;
      public float pitch;
      private long last;
      private float health;

      public Freecam() {
         super("Freecam", Category.MOVEMENT, false, "Kamera fliegt frei herum, dein Spieler bleibt stehen.");
      }

      @Override
      public void onEnable() {
         this.start();
      }

      private void start() {
         this.pos = mc.gameRenderer.mainCamera().position();
         this.yaw = mc.player.getYRot();
         this.pitch = mc.player.getXRot();
         this.last = System.nanoTime();
         this.health = mc.player.getHealth();
         mc.smartCull = false;
      }

      @Override
      public void onDisable() {
         this.pos = null;
         mc.smartCull = true;
      }

      @Override
      public void onTick() {
         if (this.pos == null) {
            this.start();
         }

         if (this.offDamage.value && mc.player.getHealth() < this.health - 0.01F) {
            this.set(false, true);
         } else {
            this.health = mc.player.getHealth();
         }
      }

      public void turn(double dx, double dy) {
         this.yaw += (float)dx * 0.15F;
         this.pitch = Compat.clamp(this.pitch + (float)dy * 0.15F, -90.0F, 90.0F);
      }

      public Vec3 frame() {
         long now = System.nanoTime();
         double dt = Math.min(0.1, (now - this.last) / 1.0E9) * this.speed.get();
         this.last = now;
         if (this.pos != null && mc.gui.screen() == null) {
            double f = this.k(mc.options.keyUp) - this.k(mc.options.keyDown);
            double s = this.k(mc.options.keyLeft) - this.k(mc.options.keyRight);
            double y = this.k(mc.options.keyJump) - this.k(mc.options.keyShift);
            if (mc.options.keySprint.isDown()) {
               dt *= 2.0;
            }

            double r = Math.toRadians(this.yaw);
            Vec3 d = new Vec3(-Math.sin(r) * f + Math.cos(r) * s, 0.0, Math.cos(r) * f + Math.sin(r) * s);
            if (d.lengthSqr() > 1.0) {
               d = d.normalize();
            }

            return this.pos = this.pos.add(d.x * dt, y * dt, d.z * dt);
         } else {
            return this.pos;
         }
      }

      private int k(KeyMapping b) {
         return b.isDown() ? 1 : 0;
      }
   }

   public static class Glide extends Module {
      private final Setting.Num sink = this.num("Sink-Tempo", 2.5, 0.2, 15.0, 0.1, "Blöcke/s");
      private final Setting.Bool hold = this.bool("Nur solange Leertaste gehalten", false);

      public Glide() {
         super("Gleiten", Category.MOVEMENT, false, "Fällt ganz langsam wie mit einem Fallschirm.");
      }

      @Override
      public void onTick() {
         Vec3 v = mc.player.getDeltaMovement();
         if (!mc.player.onGround() && !mc.player.isFallFlying() && (!this.hold.value || mc.options.keyJump.isDown()) && !(v.y >= -this.sink.get() / 20.0)) {
            mc.player.setDeltaMovement(v.x, -this.sink.get() / 20.0, v.z);
            mc.player.fallDistance = 0.0;
         }
      }
   }

   public static class HighJump extends Module {
      private final Setting.Num power = this.num("Sprungkraft", 130.0, 50.0, 500.0, 5.0, "%").tip("100 = normal (1,25 Blöcke), 150 = etwa 2,5 Blöcke");

      public HighJump() {
         super("High Jump", Category.MOVEMENT, false, "Springt höher als normal.");
      }

      @Override
      public String info() {
         return this.power.text();
      }

      public static float factor() {
         Movement.HighJump h = Modules.get(Movement.HighJump.class);
         return h != null && h.active() ? h.power.f() / 100.0F : 1.0F;
      }
   }

   public static class InvMove extends Module {
      private final Setting.Bool sneak;
      private final Setting.Bool jump = this.bool("Springen", true);

      public InvMove() {
         super("Inv Move", Category.MOVEMENT, false, "Laufen, während das Inventar oder eine Kiste offen ist.");
         this.sneak = this.bool("Schleichen", false);
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() instanceof AbstractContainerScreen
            && !(mc.gui.screen() instanceof AnvilScreen)
            && !(mc.gui.screen() instanceof CreativeModeInventoryScreen)) {
            this.hold(mc.options.keyUp);
            this.hold(mc.options.keyDown);
            this.hold(mc.options.keyLeft);
            this.hold(mc.options.keyRight);
            this.hold(mc.options.keySprint);
            if (this.jump.value) {
               this.hold(mc.options.keyJump);
            }

            if (this.sneak.value) {
               this.hold(mc.options.keyShift);
            }
         }
      }

      private void hold(KeyMapping k) {
         Press.hold(k, Press.held(k));
      }
   }

   public static class Jesus extends Module {
      private final Setting.Bool water = this.bool("Wasser", true);
      private final Setting.Bool lava = this.bool("Lava", true);
      private final Setting.Bool fall = this.bool("Bei tiefem Fall eintauchen", true).tip("So nimmst du keinen Fallschaden");

      public Jesus() {
         super("Auf Wasser laufen", Category.MOVEMENT, false, "Läuft über Wasser und Lava. Schleichen lässt dich einsinken.");
      }

      public static boolean walks(FluidState f) {
         Movement.Jesus j = Modules.get(Movement.Jesus.class);
         return j != null && j.active() && !mc.player.isShiftKeyDown() && (!j.fall.value || !(mc.player.fallDistance > 3.0)) && !mc.player.isUnderWater()
            ? j.water.value && f.is(FluidTags.WATER) || j.lava.value && f.is(FluidTags.LAVA)
            : false;
      }

      @Override
      public void onTick() {
         if (!mc.player.isShiftKeyDown() && (!this.fall.value || !(mc.player.fallDistance > 3.0))) {
            if (this.water.value && mc.player.isInWater() || this.lava.value && mc.player.isInLava()) {
               Vec3 v = mc.player.getDeltaMovement();
               mc.player.setDeltaMovement(v.x, 0.11, v.z);
            }
         }
      }
   }

   public static class LongJump extends Module {
      private final Setting.Num speed = this.num("Tempo beim Absprung", 16.0, 6.0, 40.0, 0.5, "Blöcke/s").<Setting>lv(22.0, 36.0).tip("Normal sind es etwa 7");
      private final Setting.Bool auto = this.bool("Beim Vorwärtslaufen von selbst springen", false);
      private boolean ground;

      public LongJump() {
         super("Long Jump", Category.MOVEMENT, false, "Springt viel weiter.");
      }

      @Override
      public void onTick() {
         Vec3 d = Movement.dir();
         if (this.auto.value && mc.player.onGround() && d != Vec3.ZERO && mc.gui.screen() == null) {
            mc.player.jumpFromGround();
         }

         if (this.ground && !mc.player.onGround() && mc.player.getDeltaMovement().y > 0.0 && d != Vec3.ZERO) {
            mc.player.setDeltaMovement(d.x * this.speed.get() / 20.0, mc.player.getDeltaMovement().y, d.z * this.speed.get() / 20.0);
         }

         this.ground = mc.player.onGround();
      }
   }

   public static class NoFall extends Module {
      private final Setting.Num from = this.num("Ab Fallhöhe", 2.5, 2.0, 20.0, 0.5, "Blöcke");

      public NoFall() {
         super("No Fall", Category.MOVEMENT, false, "Kein Fallschaden.");
      }

      @Override
      public void onTick() {
         if (mc.player.fallDistance > this.from.get() && !mc.player.isFallFlying() && !mc.player.isCreative()) {
            mc.getConnection().send(new StatusOnly(true, mc.player.horizontalCollision));
         }
      }
   }

   public static class NoPush extends Module {
      private final Setting.Bool mobs = this.bool("Andere Spieler und Mobs", true);
      private final Setting.Bool fluid = this.bool("Strömendes Wasser", true);
      private final Setting.Bool block = this.bool("Aus Blöcken heraus", true);

      public NoPush() {
         super("No Push", Category.MOVEMENT, false, "Nichts schiebt dich weg.");
      }

      private static Movement.NoPush on() {
         Movement.NoPush n = Modules.get(Movement.NoPush.class);
         return n != null && n.active() ? n : null;
      }

      public static boolean entities() {
         Movement.NoPush n = on();
         return n != null && n.mobs.value;
      }

      public static boolean water() {
         Movement.NoPush n = on();
         return n != null && n.fluid.value;
      }

      public static boolean blocks() {
         Movement.NoPush n = on();
         return n != null && n.block.value;
      }
   }

   public static class NoSlow extends Module {
      public final Setting.Bool items = this.bool("Beim Essen/Blocken", true);
      public final Setting.Bool sneak = this.bool("Beim Schleichen", false);
      public final Setting.Num web;
      public final Setting.Num berries;
      public final Setting.Num snow;

      public NoSlow() {
         super("No Slow", Category.MOVEMENT, false, "Nicht langsamer beim Essen, Blocken oder Schleichen.");
         this.header("Im Weg");
         this.web = this.num("In Spinnweben", 0.0, 0.0, 100.0, 5.0, "% frei").<Setting.Num>van(0.0).<Setting>lv(50.0, 100.0).tip("100 = Spinnweben bremsen gar nicht");
         this.berries = this.num("In Beerenbüschen", 0.0, 0.0, 100.0, 5.0, "% frei").<Setting.Num>van(0.0).lv(50.0, 100.0);
         this.snow = this.num("In Pulverschnee", 0.0, 0.0, 100.0, 5.0, "% frei").<Setting.Num>van(0.0).lv(50.0, 100.0);
      }

      public Vec3 soften(BlockState s, Vec3 v) {
         double f = s.is(Blocks.COBWEB)
            ? this.web.get()
            : (s.is(Blocks.SWEET_BERRY_BUSH) ? this.berries.get() : (s.is(Blocks.POWDER_SNOW) ? this.snow.get() : 0.0));
         return f == 0.0 ? v : v.lerp(new Vec3(1.0, 1.0, 1.0), f / 100.0);
      }
   }

   public static class ReverseStep extends Module {
      private final Setting.Num height = this.num("Nur bis Tiefe", 3.0, 1.0, 10.0, 0.5, "Blöcke");
      private final Setting.Num speed = this.num("Tempo nach unten", 20.0, 5.0, 60.0, 1.0, "Blöcke/s");
      private boolean ground;

      public ReverseStep() {
         super("Fast Fall", Category.MOVEMENT, false, "Kommt an Kanten viel schneller wieder auf den Boden.");
      }

      @Override
      public void onTick() {
         boolean g = mc.player.onGround();
         if (this.ground
            && !g
            && mc.player.getDeltaMovement().y <= 0.0
            && !mc.options.keyJump.isDown()
            && !mc.player.isInWater()
            && !mc.player.isFallFlying()
            && !mc.player.onClimbable()) {
            AABB b = mc.player.getBoundingBox().expandTowards(0.0, -this.height.get(), 0.0);
            if (!mc.level.noCollision(mc.player, b)) {
               mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, -this.speed.get() / 20.0, mc.player.getDeltaMovement().z);
            }
         }

         this.ground = g;
      }
   }

   public static class RideSpeed extends Module {
      private final Setting.Num speed = this.num("Tempo", 14.0, 2.0, 60.0, 1.0, "Blöcke/s");
      private final Setting.Bool ground = this.bool("Nur am Boden oder im Wasser", false);

      public RideSpeed() {
         super("Reittier-Tempo", Category.MOVEMENT, false, "Pferde, Boote und andere Reittiere sind schneller.");
      }

      @Override
      public void onTick() {
         Entity v = mc.player.getVehicle();
         Vec3 d = Movement.dir();
         if (v != null && d != Vec3.ZERO && (!this.ground.value || v.onGround() || v.isInWater())) {
            v.setDeltaMovement(d.x * this.speed.get() / 20.0, v.getDeltaMovement().y, d.z * this.speed.get() / 20.0);
         }
      }
   }

   public static class SafeWalk extends Module {
      public SafeWalk() {
         super("Safe Walk", Category.MOVEMENT, false, "Du fällst nicht von Kanten, als würdest du schleichen.");
      }
   }

   public static class Slippy extends Module {
      private final Setting.Num grip;
      private final Setting.Mode mode = this.mode("Art", 0, "Eis rutscht nicht mehr", "Alles gleich rutschig");

      public Slippy() {
         super("Rutschen", Category.MOVEMENT, false, "Ändert, wie rutschig der Boden ist.");
         this.grip = this.num("Rutschigkeit", 60.0, 60.0, 99.0, 1.0, "%").<Setting>when(() -> this.mode.is(1)).tip("60 = normaler Boden, 98 = Eis");
      }

      public static float change(float v) {
         Movement.Slippy s = Modules.get(Movement.Slippy.class);
         if (s != null && s.active()) {
            return s.mode.is(0) ? Math.min(v, 0.6F) : s.grip.f() / 100.0F;
         } else {
            return v;
         }
      }
   }

   public static class Speed extends Module {
      private final Setting.Num speed;
      private final Setting.Mode mode = this.mode("Art", 0, "Hüpfend", "Am Boden");
      private final Setting.Bool water;

      public Speed() {
         super("Speed", Category.MOVEMENT, false, "Läuft schneller als normal.");
         this.speed = this.num("Tempo", 7.0, 4.0, 30.0, 0.1, "Blöcke/s").tip("Sprinten ist etwa 5,6");
         this.water = this.bool("Auch im Wasser", false);
      }

      @Override
      public String info() {
         return this.speed.text();
      }

      @Override
      public void onTick() {
         if (!mc.player.isFallFlying() && !mc.player.isPassenger() && !mc.player.getAbilities().flying && (this.water.value || !mc.player.isInWater())) {
            Vec3 d = Movement.dir();
            if (d != Vec3.ZERO) {
               if (!this.mode.is(1) || mc.player.onGround()) {
                  double v = this.speed.get() / 20.0;
                  mc.player.setDeltaMovement(d.x * v, mc.player.getDeltaMovement().y, d.z * v);
                  if (this.mode.is(0) && mc.player.onGround()) {
                     mc.player.jumpFromGround();
                  }
               }
            }
         }
      }
   }

   public static class Spider extends Module {
      private final Setting.Num speed = this.num("Tempo", 4.0, 0.5, 15.0, 0.5, "Blöcke/s");

      public Spider() {
         super("Spider", Category.MOVEMENT, false, "Klettert Wände hoch wie eine Spinne.");
      }

      @Override
      public void onTick() {
         if (mc.player.horizontalCollision && !mc.player.onClimbable() && Movement.dir() != Vec3.ZERO) {
            Vec3 v = mc.player.getDeltaMovement();
            mc.player.setDeltaMovement(v.x, this.speed.get() / 20.0, v.z);
         }
      }
   }

   public static class Sprint extends Module {
      private final Setting.Bool hunger = this.bool("Nur mit genug Hunger", true);
      private final Setting.Bool all = this.bool("In alle Richtungen", false).tip("Auch seitwärts und rückwärts");

      public Sprint() {
         super("Sprint", Category.MOVEMENT, true, "Sprintet automatisch beim Vorwärtslaufen.");
      }

      @Override
      public void onDisable() {
         Press.hold(mc.options.keySprint, false);
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() == null && (!this.hunger.value || mc.player.getFoodData().getFoodLevel() > 6)) {
            Press.hold(mc.options.keySprint, true);
            if (any() && !methodclient.util.Act.calm()) {
               mc.player.setSprinting(true);
            }
         }
      }

      /** Bleibt der Sprint gerade auch seitwärts und rückwärts an? */
      public static boolean any() {
         Sprint s = Modules.get(Sprint.class);
         return s.active()
            && s.all.value
            && (!s.hunger.value || mc.player.getFoodData().getFoodLevel() > 6)
            && Movement.dir() != Vec3.ZERO
            && !mc.player.isShiftKeyDown()
            && !mc.player.isUsingItem();
      }
   }

   public static class Step extends Module {
      private final Setting.Num height = this.num("Höhe", 1.0, 0.6, 3.0, 0.1, "Blöcke");

      public Step() {
         super("Step", Category.MOVEMENT, false, "Läuft Blöcke einfach hoch, ohne zu springen.");
      }

      private void apply(double v) {
         AttributeInstance a = mc.player.getAttribute(Attributes.STEP_HEIGHT);
         if (a != null && a.getBaseValue() != v) {
            a.setBaseValue(v);
         }
      }

      @Override
      public void onTick() {
         this.apply(this.height.get());
      }

      @Override
      public void onDisable() {
         this.apply(0.6);
      }
   }

   public static class Strafe extends Module {
      private final Setting.Num control = this.num("Kontrolle", 60.0, 5.0, 100.0, 5.0, "%").lv(80.0, 100.0);
      private final Setting.Num boost = this.num("Tempo", 100.0, 50.0, 200.0, 5.0, "%").tip("100 = gleich schnell wie vorher");

      public Strafe() {
         super("Strafe", Category.MOVEMENT, false, "Volle Kontrolle in der Luft: du fliegst sofort in die Richtung, in die du drückst.");
      }

      @Override
      public void onTick() {
         if (!mc.player.onGround() && !mc.player.isFallFlying() && !mc.player.isPassenger() && !mc.player.isInWater() && !mc.player.getAbilities().flying) {
            Vec3 d = Movement.dir();
            Vec3 v = mc.player.getDeltaMovement();
            if (d != Vec3.ZERO) {
               double sp = Math.max(Math.hypot(v.x, v.z), 0.12) * (1.0 + (this.boost.get() - 100.0) / 1000.0);
               double k = this.control.get() / 100.0;
               mc.player.setDeltaMovement(v.x + (d.x * sp - v.x) * k, v.y, v.z + (d.z * sp - v.z) * k);
            }
         }
      }
   }

   public static class SwimSpeed extends Module {
      private final Setting.Num speed = this.num("Tempo", 6.0, 2.0, 30.0, 0.2, "Blöcke/s");
      private final Setting.Num vertical = this.num("Hoch/Runter-Tempo", 4.0, 1.0, 20.0, 0.5, "Blöcke/s");
      private final Setting.Bool lava = this.bool("Auch in Lava", true);

      public SwimSpeed() {
         super("Fast Swim", Category.MOVEMENT, false, "Schwimmt schneller.");
      }

      @Override
      public void onTick() {
         if ((mc.player.isInWater() || this.lava.value && mc.player.isInLava()) && !mc.player.isPassenger()) {
            Vec3 d = Movement.dir();
            Vec3 v = mc.player.getDeltaMovement();
            if (mc.player.isSwimming()) {
               if (d != Vec3.ZERO) {
                  mc.player.setDeltaMovement(mc.player.getLookAngle().scale(this.speed.get() / 20.0));
               }
            } else {
               double y = mc.options.keyJump.isDown() ? this.vertical.get() / 20.0 : (mc.options.keyShift.isDown() ? -this.vertical.get() / 20.0 : v.y);
               mc.player.setDeltaMovement(d == Vec3.ZERO ? v.x : d.x * this.speed.get() / 20.0, y, d == Vec3.ZERO ? v.z : d.z * this.speed.get() / 20.0);
            }
         }
      }
   }

   public static class TargetStrafe extends Module {
      private final Setting.Num radius;
      private final Setting.Num speed;
      private final Setting.Bool jump;
      private final Setting.Bool hold;
      private final Setting.Bool edge;
      private int side = 1;

      public TargetStrafe() {
         super("Target Strafe", Category.MOVEMENT, false, "Läuft im Kreis um das Ziel der Kill Aura.");
         this.radius = this.num("Abstand", 2.4, 1.0, 6.0, 0.1, "Blöcke");
         this.speed = this.num("Tempo", 5.6, 3.0, 20.0, 0.2, "Blöcke/s").lv(7.0, 10.0);
         this.jump = this.bool("Dabei springen", true);
         this.hold = this.bool("Nur solange Vorwärts gedrückt", true);
         this.edge = this.bool("An Abgründen umdrehen", true);
      }

      @Override
      public void onTick() {
         LivingEntity t = Modules.get(Combat.KillAura.class).target;
         if (t != null && (!this.hold.value || mc.options.keyUp.isDown()) && !mc.player.isInWater()) {
            double dx = mc.player.getX() - t.getX();
            double dz = mc.player.getZ() - t.getZ();
            double r = Math.max(0.1, Math.hypot(dx, dz));
            double v = this.speed.get() / 20.0;
            if (mc.player.horizontalCollision) {
               this.side = -this.side;
            }

            double in = Compat.clamp((this.radius.get() - r) * 0.5, -0.7, 0.7);
            double x = -dz / r * this.side + dx / r * in;
            double z = dx / r * this.side + dz / r * in;
            double l = Math.hypot(x, z);
            x = x / l * v;
            z = z / l * v;
            if (this.edge.value && mc.player.onGround()) {
               AABB b = mc.player.getBoundingBox().move(x * 4.0, 0.0, z * 4.0).expandTowards(0.0, -3.0, 0.0);
               if (mc.level.noCollision(mc.player, b)) {
                  this.side = -this.side;
                  return;
               }
            }

            mc.player.setDeltaMovement(x, mc.player.getDeltaMovement().y, z);
            if (this.jump.value && mc.player.onGround()) {
               mc.player.jumpFromGround();
            }
         }
      }
   }

   public static class Timer extends Module {
      private final Setting.Num speed = this.num("Tempo", 100.0, 10.0, 500.0, 5.0, "%").tip("Gut zum Üben: langsamer stellen und Kombos trainieren");

      public Timer() {
         super("Timer", Category.MOVEMENT, false, "Lässt dein ganzes Spiel schneller oder langsamer laufen.");
      }

      @Override
      public String info() {
         return this.speed.text();
      }

      public static float factor() {
         Movement.Timer t = Modules.get(Movement.Timer.class);
         return t != null && t.active() ? t.speed.f() / 100.0F : 1.0F;
      }
   }

   public static class Velocity extends Module {
      public final Setting.Num horizontal;
      public final Setting.Num vertical;
      public final Setting.Num boom;
      public final Setting.Num every;
      public final Setting.Bool explosions;
      public final Setting.Bool onlyPvp;
      public final Setting.Bool rods;
      public final Setting.Bool ground;
      public final Setting.Bool facing;
      private int hits;
      public static int boost;
      public static boolean skip;

      public Velocity() {
         super("Anti Knockback", Category.MOVEMENT, false, "Weniger oder gar kein Rückstoß, wenn dich jemand trifft.");
         this.words = "Velocity Anti KB Rückschlag No Knockback";
         this.horizontal = this.num("Rückstoß waagerecht", 60.0, 0.0, 100.0, 1.0, "%").<Setting.Num>van(100.0).<Setting>lv(30.0, 0.0).tip("100 = normal, 0 = gar keiner");
         this.vertical = this.num("Rückstoß nach oben", 100.0, 0.0, 100.0, 1.0, "%").<Setting.Num>van(100.0).<Setting>lv(60.0, 0.0).tip("100 = normal, 0 = gar keiner");
         this.header("Wogegen");
         this.onlyPvp = this.bool("Nur nach einem Treffer", true).<Setting>lv(1.0, 0.0).tip("Schub durch Lunge, Windkugeln und Trampoline bleibt normal");
         this.explosions = this.bool("Auch bei Explosionen", true);
         this.boom = this.num("Explosions-Rückstoß", 60.0, 0.0, 100.0, 1.0, "%").<Setting.Num>van(100.0).<Setting>lv(30.0, 0.0).when(() -> this.explosions.value);
         this.rods = this.bool("Angelhaken ziehen mich nicht", true);
         this.header("Wann");
         this.ground = this.bool("Nur am Boden", false);
         this.facing = this.bool("Nur wenn ich nach vorne laufe", false);
         this.every = this.num("Wirkt bei jedem", 1.0, 1.0, 10.0, 1.0, "").tip("1 = jeder Treffer, 2 = jeder zweite …");
      }

      @Override
      public void onTick() {
         if (boost > 0) {
            boost--;
         }
      }

      private boolean off() {
         return boost > 0 || this.ground.value && !mc.player.onGround() || this.facing.value && !mc.options.keyUp.isDown();
      }

      public Vec3 explosion(Vec3 v) {
         return this.off() ? v : v.scale(this.boom.get() / 100.0);
      }

      @Override
      public String info() {
         return this.horizontal.i() + "/" + this.vertical.i();
      }

      public Vec3 change(Vec3 v) {
         if (!skip && !this.off() && (!this.onlyPvp.value || mc.player.hurtTime != 0 || mc.player.hurtDuration != 0)) {
            if (++this.hits % this.every.i() != 0) {
               return v;
            }

            Vec3 c = mc.player.getDeltaMovement();
            double h = this.horizontal.get() / 100.0;
            double y = this.vertical.get() / 100.0;
            return new Vec3(c.x + (v.x - c.x) * h, c.y + (v.y - c.y) * y, c.z + (v.z - c.z) * h);
         } else {
            return v;
         }
      }

      public static boolean noRod(Entity e) {
         Movement.Velocity m = Modules.get(Movement.Velocity.class);
         return m != null && m.active() && m.rods.value && e == mc.player;
      }
   }
}
