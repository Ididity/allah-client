package methodclient.modules;

import methodclient.util.Human;
import methodclient.util.Press;
import methodclient.util.Compat;
import methodclient.MethodClient;
import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Notify;
import methodclient.core.ServerGate;
import methodclient.core.Setting;
import methodclient.mixin.FishingBobberAccessor;
import methodclient.mixin.InteractionManagerAccessor;
import methodclient.render.Draw;
import methodclient.util.Act;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Rot;
import methodclient.util.Targets;
import methodclient.render.Theme;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class World {
   private World() {
   }

   public static class AntiAfk extends Module {
      private final Setting.Num every;
      private final Setting.Bool jump;
      private final Setting.Bool look;
      private final Setting.Bool walk;
      private final Setting.Bool swing;
      private final Setting.Bool idle;
      private int timer;
      private int walkTicks;
      private int turnTicks;
      private int dir = 1;
      private float yaw0;
      private float pitch0;
      private float lastYaw;
      private float lastPitch;
      private float turnYaw;
      private float turnPitch;

      public AntiAfk() {
         super(
            "Anti AFK",
            Category.WORLD,
            false,
            "Bewegt dich ab und zu ein bisschen: springen, umschauen, kurz laufen. Solange du selbst spielst, passiert nichts."
         );
         this.words = "AFK Abwesend Kick Idle";
         this.every = this.num("Alle", 30.0, 5.0, 300.0, 5.0, "Sekunden");
         this.jump = this.bool("Springen", true);
         this.look = this.bool("Umschauen", true);
         this.walk = this.bool("Kurz vor und zurück laufen", false);
         this.swing = this.bool("Arm schwingen", true);
         this.idle = this.bool("Nur wenn du nichts machst", true).tip("Drückst du eine Taste oder bewegst die Maus, fängt die Zeit neu an");
      }

      @Override
      public void onEnable() {
         this.timer = 0;
         this.walkTicks = 0;
         this.turnTicks = 0;
         if (mc.player != null) {
            this.lastYaw = mc.player.getYRot();
            this.lastPitch = mc.player.getXRot();
         }
      }

      @Override
      public void onDisable() {
         this.release();
      }

      private void release() {
         if (this.walkTicks > 0) {
            Press.hold(mc.options.keyUp, false);
            Press.hold(mc.options.keyDown, false);
         }

         this.walkTicks = 0;
      }

      private boolean busy() {
         Options o = mc.options;
         boolean keys = o.keyUp.isDown() && this.walkTicks == 0
            || o.keyDown.isDown() && this.walkTicks == 0
            || o.keyLeft.isDown()
            || o.keyRight.isDown()
            || o.keyJump.isDown()
            || o.keyShift.isDown()
            || o.keyAttack.isDown()
            || o.keyUse.isDown();
         boolean mouse = this.turnTicks == 0
            && (Math.abs(mc.player.getYRot() - this.lastYaw) > 0.01F || Math.abs(mc.player.getXRot() - this.lastPitch) > 0.01F);
         return keys || mouse;
      }

      @Override
      public void onTick() {
         if (mc.player != null) {
            if (this.idle.value && this.busy() && this.walkTicks == 0) {
               this.timer = 0;
            }

            if (this.turnTicks > 0) {
               this.turnTicks--;
               float ty = this.turnYaw;
               float tp = this.turnPitch;
               Rot.look(() -> Rot.far(ty, tp), 90.0, 0.6, 3);
            }

            if (this.walkTicks > 0) {
               this.walkTicks--;
               boolean fwd = this.walkTicks >= 4;
               Press.hold(mc.options.keyUp, fwd);
               Press.hold(mc.options.keyDown, !fwd && this.walkTicks > 0);
               if (this.walkTicks == 0) {
                  this.release();
               }
            }

            this.lastYaw = mc.player.getYRot();
            this.lastPitch = mc.player.getXRot();
            if (mc.gui.screen() == null && !(++this.timer < this.every.get() * 20.0)) {
               this.timer = 0;
               if (this.jump.value && mc.player.onGround()) {
                  mc.player.jumpFromGround();
               }

               if (this.swing.value) {
                  Compat.punch();
               }

               if (this.look.value) {
                  if (this.turnTicks == 0) {
                     this.yaw0 = mc.player.getYRot();
                     this.pitch0 = mc.player.getXRot();
                  }

                  this.dir = -this.dir;
                  this.turnYaw = this.yaw0 + this.dir * (15.0F + mc.player.getRandom().nextFloat() * 20.0F);
                  this.turnPitch = Compat.clamp(this.pitch0 + (mc.player.getRandom().nextFloat() - 0.5F) * 10.0F, -60.0F, 60.0F);
                  this.turnTicks = 12;
               }

               if (this.walk.value && mc.player.onGround()) {
                  this.walkTicks = 8;
               }
            }
         }
      }
   }

   public static class AutoFish extends Module {
      private final Setting.Num react;
      private final Setting.Num cast;
      private int timer = -1;
      private boolean recast;

      public AutoFish() {
         super("Auto Fish", Category.WORLD, false, "Angelt von alleine.");
         this.react = this.num("Einholen nach", 3.0, 0.0, 20.0, 1.0, "Ticks");
         this.cast = this.num("Neu auswerfen nach", 15.0, 2.0, 60.0, 1.0, "Ticks");
      }

      @Override
      public void onTick() {
         boolean main = mc.player.getMainHandItem().is(Items.FISHING_ROD);
         if (!main && !mc.player.getOffhandItem().is(Items.FISHING_ROD)) {
            this.timer = -1;
            this.recast = false;
         } else {
            InteractionHand h = main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (this.timer > 0) {
               this.timer--;
            } else if (this.timer == 0) {
               this.timer = -1;
               Act.useItem(h);
               if (this.recast) {
                  this.recast = false;
               } else {
                  this.recast = true;
                  this.timer = Human.around(this.cast.i());
               }
            } else {
               if (mc.player.fishing != null && ((FishingBobberAccessor)mc.player.fishing).method$caught()) {
                  this.timer = Human.around(this.react.i());
               }
            }
         }
      }
   }

   public static class AutoLog extends Module {
      private final Setting.Num health = this.num("Unter", 4.0, 0.0, 36.0, 0.5, "Leben");
      private final Setting.Num totems;
      private final Setting.Num range;
      private final Setting.Bool noTotem = this.bool("Auch bei zu wenig Totems", false);
      private final Setting.Bool stranger;
      private final Setting.Bool off;

      public AutoLog() {
         super("Auto Log", Category.WORLD, false, "Verlässt den Server, bevor du stirbst.");
         this.totems = this.num("Totems unter", 1.0, 1.0, 20.0, 1.0, "").when(() -> this.noTotem.value);
         this.stranger = this.bool("Auch wenn ein Fremder kommt", false);
         this.range = this.num("Abstand", 40.0, 5.0, 150.0, 5.0, "Blöcke").when(() -> this.stranger.value);
         this.off = this.bool("Danach abschalten", true);
      }

      @Override
      public void onTick() {
         if (!mc.hasSingleplayerServer() && !mc.player.isCreative()) {
            String why = null;
            if (mc.player.getHealth() > 0.0F && Dmg.health(mc.player) < this.health.get()) {
               why = "Zu wenig Leben";
            } else if (this.noTotem.value && Inv.count(Items.TOTEM_OF_UNDYING) < this.totems.get()) {
               why = "Zu wenig Totems";
            } else if (this.stranger.value) {
               for (Entity e : mc.level.players()) {
                  if (e != mc.player && !Targets.friend(e) && e.distanceTo(mc.player) < this.range.get()) {
                     why = Lang.f("%s ist in der Nähe", e.getName().getString());
                     break;
                  }
               }
            }

            if (why != null) {
               if (this.off.value) {
                  this.set(false, false);
               }

               Notify.warn(this.name, why);
               mc.getConnection().getConnection().disconnect(Component.literal("[" + Theme.brand() + "] Auto Log: " + Lang.t(why)));
            }
         }
      }
   }

   public static class AutoRefill extends Module {
      private final Setting.Num below = this.num("Nachfüllen unter", 16.0, 1.0, 63.0, 1.0, "Stück");
      private final Setting.Num delay = this.num("Pause", 3.0, 0.0, 40.0, 1.0, "Ticks");
      private final Setting.Listing items = this.list("Nur diese Items (leer = alle)", Setting.Kind.ITEM);
      private int timer;

      public AutoRefill() {
         super("Auto Refill", Category.WORLD, false, "Füllt Stapel in der Hotbar aus dem Inventar nach.");
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (Inv.ownInventory()) {
            for (int i = 0; i < 9; i++) {
               ItemStack s = Inv.get(i);
               if (!s.isEmpty()
                  && s.getMaxStackSize() != 1
                  && s.getCount() < Math.min(this.below.i(), s.getMaxStackSize())
                  && (this.items.ids.isEmpty() || this.items.has(s.getItem()))) {
                  for (int j = 9; j < 36; j++) {
                     if (ItemStack.isSameItemSameComponents(s, Inv.get(j))) {
                        Inv.swap(j, 36 + i);
                        this.timer = Human.around(this.delay.i());
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   public static class AutoRespawn extends Module {
      private final Setting.Num delay = this.num("Pause", 5.0, 0.0, 100.0, 1.0, "Ticks");
      private final Setting.Bool coords = this.bool("Todesort in den Chat schreiben (nur für mich)", true);
      private int t;

      public AutoRespawn() {
         super("Auto Respawn", Category.WORLD, true, "Belebt dich nach dem Tod sofort wieder.");
      }

      @Override
      public void onTick() {
         if (mc.player.isAlive()) {
            this.t = 0;
         } else {
            if (this.t == 0 && this.coords.value) {
               Compat.message(
                     Component.literal(
                        "§6" + Lang.t("Gestorben bei") + " §f" + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()
                     )
                  );
            }

            if (this.t++ == this.delay.i()) {
               mc.player.respawn();
               mc.gui.setScreen(null);
            }
         }
      }
   }

   public static class AutoTool extends Module {
      private final Setting.Bool protect;
      private final Setting.Bool silk;
      private final Setting.Bool fortune;
      private final Setting.Bool noSword;
      private final Setting.Listing silkList;
      private final Setting.Listing fortuneList;
      private final Setting.Num min;
      private int old = -1;

      public AutoTool() {
         super("Auto Tool", Category.WORLD, false, "Nimmt beim Abbauen das schnellste Werkzeug.");
         this.protect = this.bool("Kaputte Werkzeuge schonen", true);
         this.min = this.num("Schonen unter", 5.0, 1.0, 50.0, 1.0, "% Haltbarkeit").when(() -> this.protect.value);
         this.silk = this.bool("Behutsamkeit bevorzugen für bestimmte Blöcke", true).tip("Endertruhen und Glas immer, dazu deine Liste");
         this.silkList = this.list(
               "Behutsamkeit für",
               Setting.Kind.BLOCK,
               "minecraft:glowstone",
               "minecraft:sea_lantern",
               "minecraft:bookshelf",
               "minecraft:ice",
               "minecraft:packed_ice",
               "minecraft:blue_ice"
            )
            .when(() -> this.silk.value);
         this.fortune = this.bool("Glück bevorzugen für Erze", true);
         this.fortuneList = this.list(
               "Glück für",
               Setting.Kind.BLOCK,
               "minecraft:diamond_ore",
               "minecraft:deepslate_diamond_ore",
               "minecraft:emerald_ore",
               "minecraft:deepslate_emerald_ore",
               "minecraft:lapis_ore",
               "minecraft:deepslate_lapis_ore",
               "minecraft:redstone_ore",
               "minecraft:deepslate_redstone_ore",
               "minecraft:coal_ore",
               "minecraft:deepslate_coal_ore",
               "minecraft:iron_ore",
               "minecraft:deepslate_iron_ore",
               "minecraft:gold_ore",
               "minecraft:deepslate_gold_ore",
               "minecraft:copper_ore",
               "minecraft:deepslate_copper_ore",
               "minecraft:nether_quartz_ore"
            )
            .when(() -> this.fortune.value);
         this.noSword = this.bool("Nicht wechseln im Kampf", true);
      }

      @Override
      public void onTick() {
         boolean mining = mc.gui.screen() == null && mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK;
         if (!mining) {
            this.old = -1;
         } else if (!this.noSword.value || Modules.get(Combat.KillAura.class).target == null) {
            int s = best(Act.state(((BlockHitResult)mc.hitResult).getBlockPos()));
            if (s >= 0 && s != Inv.selected()) {
               if (this.old < 0) {
                  this.old = Inv.selected();
               }

               Inv.select(s);
            }
         }
      }

      public static int best(BlockState st) {
         World.AutoTool t = Modules.get(World.AutoTool.class);
         boolean wantSilk = t.silk.value && (st.is(Blocks.ENDER_CHEST) || st.getBlock() instanceof TransparentBlock || t.silkList.has(st.getBlock()));
         boolean luck = t.fortune.value && t.fortuneList.has(st.getBlock());
         int best = -1;
         double top = t.score(Inv.get(Inv.selected()), st, wantSilk, luck);

         for (int i = 0; i < 9; i++) {
            double v = t.score(Inv.get(i), st, wantSilk, luck);
            if (v > top) {
               top = v;
               best = i;
            }
         }

         return best;
      }

      /** So viele Ticks dauert es mit dem besten Werkzeug aus der Hotbar, diesen Block abzubauen. */
      public static double ticks(BlockState st, BlockPos p) {
         float hard = st.getDestroySpeed(mc.level, p);
         if (hard < 0.0F) {
            return 1.0E9;
         }

         if (mc.player.isCreative() || hard == 0.0F) {
            return 1.0;
         }

         int b = best(st);
         ItemStack s = Inv.get(b < 0 ? Inv.selected() : b);
         double v = s.getDestroySpeed(st);
         int e = Inv.enchant(s, Enchantments.EFFICIENCY);
         if (v > 1.0 && e > 0) {
            v += e * e + 1;
         }

         var haste = mc.player.getEffect(net.minecraft.world.effect.MobEffects.HASTE);
         if (haste != null) {
            v *= 1.0 + 0.2 * (haste.getAmplifier() + 1);
         }

         boolean right = !st.requiresCorrectToolForDrops() || s.isCorrectToolForDrops(st);
         return Math.max(1.0, Math.ceil(hard * (right ? 30.0 : 100.0) / v));
      }

      private double score(ItemStack s, BlockState st, boolean wantSilk, boolean luck) {
         if (this.protect.value && s.isDamageableItem() && Inv.durability(s) * 100.0 < this.min.get()) {
            return 0.0;
         }

         double v = s.getDestroySpeed(st);
         int e = Inv.enchant(s, Enchantments.EFFICIENCY);
         if (v > 1.0 && e > 0) {
            v += e * e + 1;
         }

         if (s.isCorrectToolForDrops(st)) {
            v += 1000.0;
         }

         if (wantSilk && Inv.enchant(s, Enchantments.SILK_TOUCH) > 0) {
            v += 5000.0;
         }

         if (luck && s.isCorrectToolForDrops(st)) {
            v += 3000 * Inv.enchant(s, Enchantments.FORTUNE);
         }

         return v;
      }

      @Override
      public void onDisable() {
         this.old = -1;
      }
   }

   public static class ChestAura extends Module {
      private final Setting.Listing blocks;
      private final Setting.Num range;
      private final Setting.Num delay;
      private final Setting.Num again;
      private final Map<BlockPos, Long> done = new HashMap<>();
      private int timer, tries;
      private BlockPos at;

      public ChestAura() {
         super("Chest Aura", Category.WORLD, false, "Öffnet Kisten in der Nähe nacheinander. Zusammen mit Chest Stealer oder Chest Filler benutzen.");
         this.blocks = this.list(
            "Welche Behälter", Setting.Kind.BLOCK, "minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "minecraft:shulker_box"
         );
         this.range = this.num("Reichweite", 4.0, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
         this.delay = this.num("Pause", 10.0, 0.0, 100.0, 1.0, "Ticks").lv(5.0, 2.0);
         this.again = this.num("Dieselbe Kiste erst wieder nach", 300.0, 5.0, 3600.0, 5.0, "Sekunden");
      }

      @Override
      public void onDisable() {
         this.done.clear();
      }

      @Override
      public void onTick() {
         if (mc.gui.screen() != null) {
            this.timer = Human.around(this.delay.i());
         } else if (this.timer > 0) {
            this.timer--;
         } else {
            long now = System.currentTimeMillis();
            this.done.values().removeIf(t -> now - t > this.again.get() * 1000.0);
            int r = (int)Math.ceil(this.range.get());
            BlockHitResult best = null;
            double near = Double.MAX_VALUE;

            for (BlockPos q : BlockPos.withinManhattan(BlockPos.containing(mc.player.getEyePosition()), r, r, r)) {
               BlockPos p = q.immutable();
               if (!this.done.containsKey(p)
                  && this.blocks.has(Act.state(p).getBlock())
                  && !(Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition()) > this.range.get())) {
                  // Nur Kisten, die ich von hier auch sehe. Zuerst die, für die ich am wenigsten drehen muss
                  BlockHitResult h = Act.touch(p);
                  if (h != null && Rot.angleTo(h.getLocation()) < near) {
                     near = Rot.angleTo(h.getLocation());
                     best = h;
                  }
               }
            }

            if (best != null) {
               this.tries = best.getBlockPos().equals(this.at) ? this.tries + 1 : 0;
               this.at = best.getBlockPos();
               if (Act.use(best, InteractionHand.MAIN_HAND) || !Act.turning() || this.tries > 60) {
                  this.done.put(this.at, now);
                  this.timer = Human.around(this.delay.i());
               }
            }
         }
      }
   }

   public static class ChestFill extends Module {
      private final Setting.Mode what;
      private final Setting.Listing items;
      private final Setting.Num delay;
      private final Setting.Num start;
      private final Setting.Bool hotbar;
      private final Setting.Bool close;
      private int timer;
      private int id = -1;

      public ChestFill() {
         super("Chest Filler", Category.WORLD, false, "Räumt Items aus deinem Inventar in die geöffnete Kiste.");
         this.what = this.mode("Was", 0, "Alles, was schon in der Kiste liegt", "Nur aus der Liste", "Alles");
         this.items = this.list("Item-Liste", Setting.Kind.ITEM).when(() -> this.what.is(1));
         this.hotbar = this.bool("Auch aus der Hotbar", false);
         this.start = this.num("Pause nach dem Öffnen", 5.0, 0.0, 40.0, 1.0, "Ticks").lv(2.0, 0.0);
         this.delay = this.num("Pause pro Stapel", 3.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.close = this.bool("Danach schließen", false);
      }

      @Override
      public void onTick() {
         if (!(mc.gui.screen() instanceof ContainerScreen) && !(mc.gui.screen() instanceof ShulkerBoxScreen)) {
            this.id = -1;
         } else {
            AbstractContainerMenu h = mc.player.containerMenu;
            if (h.containerId != this.id) {
               this.id = h.containerId;
               this.timer = this.start.i();
            }

            if (this.timer > 0) {
               this.timer--;
            } else {
               int n = h.slots.size() - 36;

               for (int i = n; i < n + (this.hotbar.value ? 36 : 27); i++) {
                  ItemStack s = h.getSlot(i).getItem();
                  if (!s.isEmpty()) {
                     boolean ok = this.what.is(2) || this.what.is(1) && this.items.has(s.getItem());
                     if (this.what.is(0)) {
                        for (int k = 0; k < n && !ok; k++) {
                           ok = h.getSlot(k).getItem().is(s.getItem());
                        }
                     }

                     if (ok) {
                        int before = s.getCount();
                        Inv.click(i, 0, ContainerInput.QUICK_MOVE);
                        this.timer = Human.around(this.delay.i());
                        if (h.getSlot(i).getItem().getCount() == before) {
                           this.timer = 20;
                           if (this.close.value) {
                              mc.player.closeContainer();
                           }
                        }

                        return;
                     }
                  }
               }

               if (this.close.value) {
                  mc.player.closeContainer();
               }
            }
         }
      }
   }

   public static class ChestStealer extends Module {
      private final Setting.Num delay;
      private final Setting.Num start;
      private final Setting.Bool close;
      private final Setting.Bool onlyList;
      private final Setting.Bool storageOnly;
      private final Setting.Listing items;
      private int timer;
      private int id = -1;

      public ChestStealer() {
         super("Chest Stealer", Category.WORLD, false, "Nimmt alles aus geöffneten Kisten.");
         this.start = this.num("Pause nach dem Öffnen", 5.0, 0.0, 40.0, 1.0, "Ticks").lv(2.0, 0.0);
         this.delay = this.num("Pause pro Stapel", 3.0, 0.0, 20.0, 1.0, "Ticks").lv(1.0, 0.0);
         this.close = this.bool("Danach schließen", true);
         this.storageOnly = this.bool("Nur Kisten und Shulker", true);
         this.onlyList = this.bool("Nur Items aus der Liste", false);
         this.items = this.list("Item-Liste", Setting.Kind.ITEM).when(() -> this.onlyList.value);
      }

      @Override
      public void onTick() {
         boolean chest = mc.gui.screen() instanceof ContainerScreen || mc.gui.screen() instanceof ShulkerBoxScreen;
         if (mc.gui.screen() instanceof AbstractContainerScreen && mc.player.containerMenu != mc.player.inventoryMenu && (!this.storageOnly.value || chest)) {
            AbstractContainerMenu h = mc.player.containerMenu;
            if (h.containerId != this.id) {
               this.id = h.containerId;
               this.timer = this.start.i();
            }

            if (this.timer > 0) {
               this.timer--;
            } else {
               for (int n = 0; n < (this.delay.i() == 0 ? 54 : 1); n++) {
                  int found = -1;

                  for (int i = 0; i < h.slots.size() - 36; i++) {
                     ItemStack s = h.getSlot(i).getItem();
                     if (!s.isEmpty() && (!this.onlyList.value || this.items.has(s.getItem()))) {
                        found = i;
                        break;
                     }
                  }

                  boolean full = mc.player.getInventory().getFreeSlot() < 0;
                  if (found < 0 || full) {
                     if (this.close.value) {
                        mc.player.closeContainer();
                     }

                     return;
                  }

                  Inv.click(found, 0, ContainerInput.QUICK_MOVE);
               }

               this.timer = Human.around(this.delay.i());
            }
         } else {
            this.id = -1;
         }
      }
   }

   public static class FastBreak extends Module {
      private final Setting.Num delay = this.num("Pause", 3.0, 0.0, 5.0, 1.0, "Ticks").<Setting>lv(1.0, 0.0).tip("Vanilla sind 5 Ticks");
      private final Setting.Num speed = this.num("Abbau-Tempo", 100.0, 100.0, 300.0, 5.0, "%")
         .<Setting>lv(100.0, 130.0)
         .tip("Über 100 % nimmt der Server nicht jeden Block an");

      public FastBreak() {
         super("Fast Break", Category.WORLD, false, "Keine Pause zwischen zwei abgebauten Blöcken und schnelleres Abbauen.");
      }

      public static float factor() {
         World.FastBreak f = Modules.get(World.FastBreak.class);
         return f != null && f.active() ? f.speed.f() / 100.0F : 1.0F;
      }

      @Override
      public void onTick() {
         InteractionManagerAccessor a = (InteractionManagerAccessor)mc.gameMode;
         if (a.method$breakCooldown() > this.delay.i()) {
            a.method$setBreakCooldown(this.delay.i());
         }
      }
   }

   public static class GhostHand extends Module {
      private final Setting.Listing blocks = this.list(
         "Welche Blöcke öffnen",
         Setting.Kind.BLOCK,
         "minecraft:chest",
         "minecraft:trapped_chest",
         "minecraft:ender_chest",
         "minecraft:barrel",
         "minecraft:shulker_box",
         "minecraft:furnace",
         "minecraft:hopper",
         "minecraft:crafting_table"
      );
      private final Setting.Num range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
      private boolean was;
      /** Der Behälter, der gleich aufgeht, und bis wann ich es versuche. */
      private BlockPos box;
      private long until;

      public GhostHand() {
         super("Ghost Hand", Category.WORLD, false, "Öffnet Kisten und andere Behälter durch Wände hindurch.");
      }

      private boolean ok(BlockPos p) {
         BlockState s = Act.state(p);
         return this.blocks.has(s.getBlock()) || this.blocks.has(Blocks.SHULKER_BOX) && s.getBlock() instanceof ShulkerBoxBlock;
      }

      @Override
      public void onTick() {
         boolean d = mc.gui.screen() == null && mc.options.keyUse.isDown();
         boolean press = d && !this.was;
         this.was = d;
         if (press && !mc.player.isShiftKeyDown() && !(mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK && this.ok(h.getBlockPos()))) {
            Vec3 e = mc.player.getEyePosition();
            Vec3 v = Rot.look();

            for (double t = 0.2; t <= this.range.get(); t += 0.1) {
               BlockPos p = BlockPos.containing(e.add(v.scale(t)));
               if (this.ok(p)) {
                  this.box = p;
                  this.until = Inv.now() + 8L;
                  break;
               }
            }
         }

         if (this.box != null) {
            Vec3 e = mc.player.getEyePosition();
            BlockHitResult at = net.minecraft.world.phys.AABB.clip(java.util.List.of(new net.minecraft.world.phys.AABB(BlockPos.ZERO)), e, e.add(Rot.look().scale(this.range.get() + 1.0)), this.box);
            if (at == null || Inv.now() > this.until || mc.gui.screen() != null || Act.use(at, InteractionHand.MAIN_HAND) || !Act.turning()) {
               this.box = null;
            }
         }
      }
   }

   public static class InvCleaner extends Module {
      private final Setting.Listing items = this.list(
         "Wegwerfen", Setting.Kind.ITEM, "minecraft:rotten_flesh", "minecraft:poisonous_potato", "minecraft:wheat_seeds", "minecraft:dirt"
      );
      private final Setting.Num delay = this.num("Pause pro Stapel", 4.0, 0.0, 40.0, 1.0, "Ticks").lv(2.0, 0.0);
      private final Setting.Bool open = this.bool("Nur bei offenem Inventar", true).lv(1.0, 0.0);
      private final Setting.Bool hotbar = this.bool("Auch aus der Hotbar", false);
      private int timer;

      public InvCleaner() {
         super("Inv Cleaner", Category.WORLD, false, "Wirft Müll aus deiner Liste automatisch weg.");
      }

      @Override
      public void onTick() {
         if (this.timer > 0) {
            this.timer--;
         } else if (Inv.ownInventory() && (!this.open.value || mc.gui.screen() != null)) {
            for (int i = this.hotbar.value ? 0 : 9; i < 36; i++) {
               if (!Inv.get(i).isEmpty() && this.items.has(Inv.get(i).getItem())) {
                  Inv.click(i < 9 ? i + 36 : i, 1, ContainerInput.THROW);
                  this.timer = Human.around(this.delay.i());
                  return;
               }
            }
         }
      }
   }

   public static class InvSort extends Module {
      private final Setting.Key macro = this.bind("Sortier-Taste", -1);
      private final Setting.Mode order = this.mode("Reihenfolge", 0, "Nach Kategorie", "Nach Name", "Nach Anzahl");
      private final Setting.Num delay;
      private final Setting.Bool stack = this.bool("Halbe Stapel zusammenlegen", true);
      private boolean was;
      private boolean run;
      private int timer;

      public InvSort() {
         super("Inventar sortieren", Category.WORLD, false, "Sortiert dein Inventar mit einer Taste (Hotbar bleibt).");
         this.delay = this.num("Pause pro Schritt", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
         this.action("Jetzt", "Sortieren", () -> this.run = true);
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      private String key(ItemStack s) {
         int id = BuiltInRegistries.ITEM.getId(s.getItem());
         return s.isEmpty()
            ? "~"
            : (
               this.order.is(0)
                  ? String.format("%05d%03d", id, 999 - s.getCount())
                  : (
                     this.order.is(1)
                        ? s.getHoverName().getString() + String.format("%03d", 999 - s.getCount())
                        : String.format("%03d%05d", 999 - s.getCount(), id)
                  )
            );
      }

      @Override
      public void onTick() {
         boolean d = this.macro.down();
         if (d && !this.was) {
            this.run = true;
         }

         this.was = d;
         if (this.run) {
            if (this.timer > 0) {
               this.timer--;
            } else if (Inv.ownInventory()) {
               for (int n = 0; n < (this.delay.i() == 0 ? 8 : 1); n++) {
                  if (!this.step()) {
                     this.run = false;
                     Notify.good(this.name, "Fertig sortiert");
                     return;
                  }
               }

               this.timer = Human.around(this.delay.i());
            }
         }
      }

      private boolean step() {
         if (this.stack.value) {
            for (int i = 9; i < 36; i++) {
               ItemStack a = Inv.get(i);
               if (!a.isEmpty() && a.getCount() < a.getMaxStackSize()) {
                  for (int j = i + 1; j < 36; j++) {
                     if (ItemStack.isSameItemSameComponents(a, Inv.get(j)) && Inv.get(j).getCount() < a.getMaxStackSize()) {
                        Inv.swap(j, i);
                        return true;
                     }
                  }
               }
            }
         }

         for (int i = 9; i < 36; i++) {
            int m = i;

            for (int j = i + 1; j < 36; j++) {
               if (this.key(Inv.get(j)).compareTo(this.key(Inv.get(m))) < 0) {
                  m = j;
               }
            }

            if (m != i && !this.key(Inv.get(m)).equals(this.key(Inv.get(i)))) {
               Inv.swap(m, i);
               return true;
            }
         }

         return false;
      }
   }

   public static class Logout extends Module {
      private final Setting.Key macro = this.bind("Taste", -1);
      private final Setting.Bool twice = this.bool("Erst bei zweimal Drücken", false);
      private boolean was;
      private long first;

      public Logout() {
         super("Logout-Taste", Category.WORLD, true, "Verlässt den Server sofort mit einer Taste.");
      }

      @Override
      public boolean needsKey() {
         return this.macro.none();
      }

      @Override
      public void onTick() {
         boolean d = this.macro.down();
         boolean press = d && !this.was;
         this.was = d;
         if (press) {
            if (this.twice.value && System.currentTimeMillis() - this.first > 600L) {
               this.first = System.currentTimeMillis();
            } else if (mc.hasSingleplayerServer()) {
               mc.disconnectWithSavingScreen();
            } else {
               mc.getConnection().getConnection().disconnect(Component.literal("[" + Theme.brand() + "] " + Lang.t("Logout-Taste")));
            }
         }
      }
   }

   public static class Misclick extends Module {
      private final Setting.Bool friends = this.bool("Freunde nicht schlagen", true);
      private final Setting.Bool named;
      private final Setting.Bool villagers;
      private final Setting.Bool frames;
      private final Setting.Bool pets = this.bool("Gezähmte Tiere nicht schlagen", true);
      private final Setting.Listing blocks;

      public Misclick() {
         super("Schutz vor Versehen", Category.WORLD, true, "Verhindert, dass du aus Versehen Freunde, Haustiere oder wertvolle Blöcke triffst.");
         this.villagers = this.bool("Dorfbewohner nicht schlagen", true);
         this.named = this.bool("Mobs mit Namensschild nicht schlagen", false);
         this.frames = this.bool("Rahmen, Bilder und Rüstungsständer nicht abbauen", true);
         this.blocks = this.list(
            "Diese Blöcke nicht abbauen",
            Setting.Kind.BLOCK,
            "minecraft:budding_amethyst",
            "minecraft:spawner",
            "minecraft:enchanting_table",
            "minecraft:beacon"
         );
      }

      private static World.Misclick on() {
         World.Misclick m = Modules.get(World.Misclick.class);
         return m != null && m.active() && mc.player != null ? m : null;
      }

      public static boolean protects(Entity e) {
         World.Misclick m = on();
         return m != null
            && (
               m.friends.value && Targets.friend(e)
                  || m.villagers.value && e instanceof AbstractVillager
                  || m.pets.value && e instanceof TamableAnimal t && t.isTame()
                  || m.named.value && e.hasCustomName() && !(e instanceof Player)
                  || m.frames.value && (e instanceof HangingEntity || e instanceof ArmorStand)
            );
      }

      public static boolean protects(BlockPos p) {
         World.Misclick m = on();
         return m != null && !mc.player.isCreative() && m.blocks.has(Act.state(p).getBlock());
      }
   }

   public static class Nuker extends Module {
      private final Setting.Num range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
      private final Setting.Num perTick;
      private final Setting.Num speed;
      private final Setting.Mode mode = this.mode("Blöcke", 0, "Alle", "Nur aus der Liste", "Nur wie angeklickt");
      private final Setting.Bool flat;
      private final Setting.Bool rotate;
      private final Setting.Bool draw;
      private final Setting.Color color;
      private final Setting.Listing blocks = this.list("Block-Liste", Setting.Kind.BLOCK).when(() -> this.mode.is(1));
      private BlockPos now;
      private Block clicked;

      public Nuker() {
         super("Nuker", Category.WORLD, false, "Baut Blöcke im Umkreis automatisch ab.");
         this.perTick = this.num("Sofort-Blöcke pro Tick", 3.0, 1.0, 20.0, 1.0, "").tip("Gilt für Blöcke, die ohne Wartezeit brechen");
         this.flat = this.bool("Boden unter mir stehen lassen", true);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
         this.speed = this.num("Dreh-Tempo", 900.0, 60.0, 1800.0, 10.0, "°/s").when(() -> this.rotate.value);
         this.draw = this.bool("Block anzeigen", true);
         this.color = this.color("Farbe", -892868).when(() -> this.draw.value);
      }

      @Override
      public void onDisable() {
         this.now = null;
         mc.gameMode.stopDestroyBlock();
      }

      private boolean ok(BlockPos p) {
         BlockState s = Act.state(p);
         if (!s.isAir() && (s.getFluidState().isEmpty() || !s.canBeReplaced()) && (!(s.getDestroySpeed(mc.level, p) < 0.0F) || mc.player.isCreative())) {
            if (this.flat.value && p.getY() < mc.player.getBlockY()) {
               return false;
            } else {
               return (!this.mode.is(1) || this.blocks.has(s.getBlock())) && (!this.mode.is(2) || s.getBlock() == this.clicked)
                  ? Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition()) <= this.range.get()
                  : false;
            }
         } else {
            return false;
         }
      }

      private BlockPos find() {
         BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
         BlockPos best = null;
         int r = (int)Math.ceil(this.range.get());
         double bd = 1.0E9;

         for (BlockPos p : BlockPos.betweenClosed(eye.offset(-r, -r, -r), eye.offset(r, r, r))) {
            if (this.ok(p)) {
               double d = Vec3.atCenterOf(p).distanceToSqr(mc.player.getEyePosition());
               if (d < bd) {
                  bd = d;
                  best = p.immutable();
               }
            }
         }

         return best;
      }

      @Override
      public void onTick() {
         if (this.mode.is(2) && mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK) {
            this.clicked = Act.state(h.getBlockPos()).getBlock();
         }

         if (mc.gui.screen() == null) {
            for (int i = 0; i < this.perTick.i(); i++) {
               if (this.now == null || !this.ok(this.now)) {
                  this.now = this.find();
               }

               if (this.now == null) {
                  return;
               }

               Vec3 c = Act.dig(this.now);
               if (this.rotate.value) {
                  Rot.look(() -> c, this.speed.get(), 0.0, 5);
                  if (Rot.angleTo(c) > 12.0) {
                     return;
                  }
               }

               Act.mine(this.now);
               if (!Act.state(this.now).isAir()) {
                  return;
               }
            }
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (this.draw.value && this.now != null) {
            d.box3d(new AABB(this.now), 1.4F, this.color.get(), Draw.fade(this.color.get(), 0.2F));
         }
      }
   }

   public static class Scaffold extends Module {
      private final Setting.Num ahead;
      private final Setting.Num delay = this.num("Pause", 1.0, 0.0, 10.0, 1.0, "Ticks").lv(0.0, 0.0);
      private final Setting.Num speed;
      private final Setting.Bool rotate;
      private final Setting.Bool view;
      private final Setting.Bool tower;
      private final Setting.Bool down;
      private final Setting.Bool safe;
      private final Setting.Bool falling;
      private final Setting.Listing never;
      private int timer;
      private int level = Integer.MIN_VALUE;
      private int stuck;
      /** Wohin ich zuletzt gelaufen bin. Beim Bauen schaue ich genau andersherum. */
      private Vec3 way = Vec3.ZERO;

      public Scaffold() {
         super("Scaffold", Category.WORLD, false, "Setzt beim Laufen Blöcke unter dich.");
         this.ahead = this.num("Voraus bauen", 0.0, 0.0, 3.0, 0.1, "Blöcke");
         this.tower = this.bool("Turm beim Springen", true);
         this.down = this.bool("Runter bauen beim Schleichen", false);
         this.safe = this.bool("Nicht von Kanten fallen", true);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0).tip("Beim Bauen schaust du nach hinten unten auf die Kante, wie beim Brückenbauen von Hand");
         this.view = this.bool("Bild bleibt dabei vorne", true).<Setting>when(() -> this.rotate.value).tip("Nur dein Kopf dreht sich. Du siehst weiter nach vorne und lenkst ganz normal");
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1200.0, 1800.0).when(() -> this.rotate.value);
         this.falling = this.bool("Auch Sand und Kies", false);
         this.never = this.list(
            "Diese Blöcke nie",
            Setting.Kind.BLOCK,
            "minecraft:chest",
            "minecraft:ender_chest",
            "minecraft:tnt",
            "minecraft:crafting_table",
            "minecraft:furnace"
         );
      }

      public boolean safe() {
         return this.safe.value;
      }

      @Override
      public void onEnable() {
         this.level = Integer.MIN_VALUE;
         this.way = Vec3.ZERO;
         this.timer = 0;
         this.stuck = 0;
      }

      private boolean ok(ItemStack s) {
         if (!(s.getItem() instanceof BlockItem b && !this.never.has(b.getBlock()))) {
            return false;
         } else {
            return !this.falling.value && b.getBlock() instanceof FallingBlock
               ? false
               : b.getBlock().defaultBlockState().isCollisionShapeFullBlock(mc.level, BlockPos.ZERO);
         }
      }

      @Override
      public void onTick() {
         boolean rest = this.timer > 0;
         if (rest) {
            this.timer--;
         }

         int slot = Inv.hotbar(this::ok);
         if (slot < 0 || mc.gui.screen() != null || methodclient.util.Press.held(mc.options.keyAttack)) {
            return;
         }

         Vec3 d = Movement.wish();
         if (d != Vec3.ZERO) {
            this.way = d;
         }

         boolean drop = this.down.value && mc.options.keyShift.isDown();
         int under = Mth.floor(mc.player.getY() - (drop ? 1.5 : 0.5));
         // Beim Springen im Laufen geht die Brücke auf derselben Höhe weiter, nur beim Turm geht es hoch
         this.level = mc.player.onGround() || d == Vec3.ZERO || drop || this.level == Integer.MIN_VALUE ? under : Math.min(this.level, under);
         BlockPos p = this.cell(d.scale(this.ahead.get()));
         if (this.tower.value && mc.options.keyJump.isDown() && d == Vec3.ZERO && !Act.state(p).canBeReplaced() && mc.player.onGround()) {
            mc.player.jumpFromGround();
         }

         if (this.rotate.value) {
            this.build(p, d, slot, rest);
         } else if (!rest && Act.state(p).canBeReplaced()) {
            BlockHitResult hit = this.any(p);
            if (hit != null) {
               Inv.select(slot);
               this.click(hit);
            }
         }
      }

      private BlockPos cell(Vec3 off) {
         return BlockPos.containing(mc.player.getX() + off.x, this.level + 0.5, mc.player.getZ() + off.z);
      }

      private void click(BlockHitResult hit) {
         if (Act.use(hit, InteractionHand.MAIN_HAND)) {
            this.timer = Human.around(this.delay.i());
            this.stuck = 0;
         }
      }

      /** Irgendeine Seite, an der hier oder direkt daneben ein Block hängen kann. */
      private BlockHitResult any(BlockPos p) {
         BlockHitResult hit = Act.placeHit(p);
         if (hit == null) {
            for (Direction dir : Plane.HORIZONTAL) {
               BlockHitResult h = Act.placeHit(p.relative(dir));
               if (h != null
                  && (hit == null || h.getLocation().distanceToSqr(mc.player.getEyePosition()) < hit.getLocation().distanceToSqr(mc.player.getEyePosition()))) {
                  hit = h;
               }
            }
         }

         return hit;
      }

      /** Baut wie von Hand: rückwärts laufen, auf die Kante schauen und klicken, sobald man die Seite sieht. */
      private void build(BlockPos p, Vec3 d, int slot, boolean rest) {
         BlockPos need = this.next(p, d);
         if (need == null) {
            this.stuck = 0;
            return;
         }

         if (this.view.value) {
            methodclient.util.Sight.hold();
         }

         Inv.select(slot);
         Vec3 eye = mc.player.getEyePosition();
         if (!rest && Act.free(need)) {
            BlockHitResult hit = Act.aimed(need, false);
            if (hit == null) {
               BlockHitResult h = this.spot(need, eye);
               if (h == null && Act.state(p).canBeReplaced() && (this.ahead.get() > 0.0 || ++this.stuck > 8)) {
                  h = this.any(p);
                  if (h != null && Rot.angleTo(h.getLocation()) > 12.0) {
                     Vec3 v = h.getLocation();
                     Rot.look(() -> v, this.speed.get(), 0.0, 20);
                     return;
                  }
               }

               hit = h != null && Rot.angleTo(h.getLocation()) <= 12.0 ? h : null;
            }

            if (hit != null) {
               this.click(hit);
               need = this.next(p, d);
               if (need == null) {
                  return;
               }
            }
         }

         // Der Server muss den Blick vor dem Klick kennen: passend hinschauen, einen Tick so bleiben, dann klicken
         Vec3 step = Act.step();
         if (Act.aimed(need, false, eye.add(step)) != null) {
            Act.still();
            return;
         }

         BlockHitResult h = this.spot(need, eye.add(step).add(Act.after(step)));
         if (h != null) {
            Act.early(h.getLocation(), this.speed.get());
            return;
         }

         // Sonst schon so schauen, wie sie gleich von mir aus liegt
         Vec3 at = eye.add(this.until(need, d));
         h = this.spot(need, at);
         if (h != null) {
            Vec3 v = h.getLocation().subtract(at);
            float yaw = (float)Math.toDegrees(Math.atan2(-v.x, v.z)), pitch = (float)-Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z)));
            Rot.look(() -> Rot.far(yaw, pitch), this.speed.get(), 0.0, 20);
         }
      }

      /** Das nächste Feld auf meinem Weg, das noch einen Block braucht. */
      private BlockPos next(BlockPos p, Vec3 d) {
         if (Act.state(p).canBeReplaced()) {
            return this.held(p);
         }

         if (d != Vec3.ZERO) {
            for (double s = 0.2; s < 2.8; s += 0.2) {
               BlockPos c = this.cell(d.scale(s));
               if (Act.state(c).canBeReplaced()) {
                  return this.held(c);
               }
            }
         }

         return null;
      }

      /** Über Eck hängt der Block noch nirgends dran, dann kommt erst einer daneben. */
      private BlockPos held(BlockPos p) {
         if (this.solid(p.below())) {
            return p;
         }

         BlockPos best = null;
         double near = Double.MAX_VALUE;

         for (Direction dir : Plane.HORIZONTAL) {
            BlockPos n = p.relative(dir);
            if (this.solid(n)) {
               return p;
            }

            if (Act.state(n).canBeReplaced()) {
               for (Direction e : Plane.HORIZONTAL) {
                  double w = Vec3.atCenterOf(n).distanceToSqr(mc.player.getX(), this.level + 0.5, mc.player.getZ());
                  if (w < near && this.solid(n.relative(e))) {
                     near = w;
                     best = n;
                  }
               }
            }
         }

         return best;
      }

      private boolean solid(BlockPos b) {
         net.minecraft.world.level.block.state.BlockState s = Act.state(b);
         return !s.canBeReplaced() && !s.getShape(mc.level, b).isEmpty() && !Act.opens(b, s);
      }

      /** So weit laufe ich noch, bis ich die Seite sehe, an die der Block kommt. */
      private Vec3 until(BlockPos need, Vec3 d) {
         Vec3 v = mc.player.getDeltaMovement();
         if (d != Vec3.ZERO) {
            for (double s = 0.0; s < 3.0; s += 0.05) {
               Vec3 at = d.scale(s);
               if (this.spot(need, mc.player.getEyePosition().add(at)) != null) {
                  return at.add(d.scale(0.1));
               }
            }
         }

         return new Vec3(v.x, 0.0, v.z);
      }

      /** Die Stelle, die ich für diesen Block anklicke: möglichst genau hinter mir, nie außerhalb der Sicht. */
      private BlockHitResult spot(BlockPos c, Vec3 eye) {
         BlockHitResult best = null;
         double near = Double.MAX_VALUE;

         for (Direction f : Direction.values()) {
            BlockPos on = c.relative(f.getOpposite());
            Vec3 n = Vec3.atLowerCornerOf(f.getUnitVec3i());
            double h = eye.subtract(Vec3.atCenterOf(on).add(n.scale(0.5))).dot(n);
            if (h <= 0.01 || !this.solid(on)) {
               continue;
            }

            Vec3 core = Act.core(on), flat = eye.subtract(n.scale(h));
            double k = this.way.dot(n);
            if (f.getAxis() != Direction.Axis.Y && k > 0.15) {
               flat = eye.subtract(this.way.scale(h / k));
            }

            Vec3 at = new Vec3(
               f.getAxis() == Direction.Axis.X ? flat.x : methodclient.util.Compat.clamp(flat.x + (core.x - on.getX() - 0.5) * 0.3, on.getX() + 0.08, on.getX() + 0.92),
               f.getAxis() == Direction.Axis.Y ? flat.y : core.y,
               f.getAxis() == Direction.Axis.Z ? flat.z : methodclient.util.Compat.clamp(flat.z + (core.z - on.getZ() - 0.5) * 0.3, on.getZ() + 0.08, on.getZ() + 0.92)
            );
            double w = at.distanceTo(eye) + (k > 0.15 || f == Direction.UP ? 0.0 : 2.0);
            if (w < near && at.distanceTo(eye) <= mc.player.blockInteractionRange()) {
               BlockHitResult r = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, at.add(at.subtract(eye).normalize().scale(0.05)), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
               if (r.getType() == Type.BLOCK && r.getBlockPos().equals(on) && r.getDirection() == f) {
                  near = w;
                  best = r;
               }
            }
         }

         return best;
      }
   }

   public static class StashFinder extends Module {
      private final Setting.Num min;
      private final Setting.Bool file;
      private final Set<Long> seen = new HashSet<>();
      private Object world;
      private int timer;

      public StashFinder() {
         super("Lager-Finder", Category.WORLD, false, "Meldet Chunks mit vielen Kisten und merkt sie sich als Wegpunkt.");
         this.min = this.num("Ab so vielen Behältern im Chunk", 12.0, 2.0, 100.0, 1.0, "");
         this.file = this.bool("Auch in eine Datei schreiben", true).tip("config/method-client-lager.txt");
      }

      @Override
      public String info() {
         return this.seen.isEmpty() ? "" : String.valueOf(this.seen.size());
      }

      @Override
      public void onTick() {
         if (this.world != mc.level) {
            this.world = mc.level;
            this.seen.clear();
         }

         if (this.timer-- <= 0) {
            this.timer = 20;
            int r = mc.options.getEffectiveRenderDistance();
            int cx = mc.player.chunkPosition().x();
            int cz = mc.player.chunkPosition().z();

            for (int x = cx - r; x <= cx + r; x++) {
               for (int z = cz - r; z <= cz + r; z++) {
                  long k = ChunkPos.pack(x, z);
                  if (!this.seen.contains(k)) {
                     int n = 0;
                     BlockPos at = null;

                     for (BlockEntity b : mc.level.getChunk(x, z).getBlockEntities().values()) {
                        if (b instanceof RandomizableContainerBlockEntity || b instanceof EnderChestBlockEntity) {
                           n++;
                           at = b.getBlockPos();
                        }
                     }

                     if (!(n < this.min.get())) {
                        this.seen.add(k);
                        Notify.good(this.name, Lang.f("%s Behälter bei %s", n, at.toShortString()));
                        if (this.file.value) {
                           try {
                              Files.writeString(
                                 methodclient.util.Env.CONFIG.resolve("method-client-lager.txt"),
                                 LocalDateTime.now().withNano(0)
                                    + "  "
                                    + (ServerGate.address() == null ? "Einzelspieler" : ServerGate.address())
                                    + "  "
                                    + mc.level.dimension().identifier().getPath()
                                    + "  "
                                    + at.toShortString()
                                    + "  "
                                    + n
                                    + "\n",
                                 StandardOpenOption.CREATE,
                                 StandardOpenOption.APPEND
                              );
                           } catch (IOException e) {
                              MethodClient.LOG.warn("Lager-Datei", e);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static class ToolSaver extends Module {
      private final Setting.Num min = this.num("Schützen unter", 10.0, 1.0, 500.0, 1.0, "Haltbarkeit");
      private final Setting.Bool weapons = this.bool("Auch Schwert und Axt beim Abbauen", true);
      private long told;

      public ToolSaver() {
         super("Werkzeug-Schutz", Category.WORLD, true, "Hört auf abzubauen, bevor dein Werkzeug kaputt geht.");
      }

      public static boolean stop() {
         World.ToolSaver t = Modules.get(World.ToolSaver.class);
         if (t != null && t.active() && mc.player != null) {
            ItemStack s = mc.player.getMainHandItem();
            if (s.isDamageableItem() && !(s.getMaxDamage() - s.getDamageValue() > t.min.get()) && (t.weapons.value || !Combat.weapon(s))) {
               if (System.currentTimeMillis() - t.told > 4000L) {
                  t.told = System.currentTimeMillis();
                  Notify.warn(t.name, Lang.f("%s ist fast kaputt", s.getHoverName().getString()));
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   public static class VeinMiner extends Module {
      private final Setting.Listing blocks;
      private final Setting.Num max;
      private final Setting.Num range;
      private final Setting.Num speed;
      private final Setting.Bool sneak;
      private final Setting.Bool trees;
      private final Setting.Bool rotate;
      private final Setting.Bool tool;
      private final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
      private Block type;
      private static boolean own;

      public VeinMiner() {
         super("Vein Miner", Category.WORLD, false, "Baust du einen Block ab, werden alle verbundenen gleichen Blöcke mit abgebaut: ganze Erzadern und Bäume.");
         this.trees = this.bool("Alle Baumstämme", true);
         this.blocks = this.list(
            "Welche Blöcke",
            Setting.Kind.BLOCK,
            "minecraft:coal_ore",
            "minecraft:deepslate_coal_ore",
            "minecraft:iron_ore",
            "minecraft:deepslate_iron_ore",
            "minecraft:copper_ore",
            "minecraft:deepslate_copper_ore",
            "minecraft:gold_ore",
            "minecraft:deepslate_gold_ore",
            "minecraft:redstone_ore",
            "minecraft:deepslate_redstone_ore",
            "minecraft:lapis_ore",
            "minecraft:deepslate_lapis_ore",
            "minecraft:diamond_ore",
            "minecraft:deepslate_diamond_ore",
            "minecraft:emerald_ore",
            "minecraft:deepslate_emerald_ore",
            "minecraft:nether_gold_ore",
            "minecraft:nether_quartz_ore",
            "minecraft:ancient_debris"
         );
         this.max = this.num("Höchstens", 32.0, 2.0, 200.0, 1.0, "Blöcke");
         this.range = this.num("Reichweite", 4.5, 1.0, 6.0, 0.1, "Blöcke").<Setting.Num>van(4.5);
         this.sneak = this.bool("Nur beim Schleichen", false);
         this.tool = this.bool("Bestes Werkzeug nehmen", true);
         this.rotate = this.bool("Kamera drehen", true).<Setting.Bool>van(1.0).lv(1.0, 0.0);
         this.speed = this.num("Dreh-Tempo", 700.0, 60.0, 1800.0, 10.0, "°/s").<Setting>lv(1300.0, 1800.0).when(() -> this.rotate.value);
      }

      @Override
      public String info() {
         return this.queue.isEmpty() ? "" : String.valueOf(this.queue.size());
      }

      @Override
      public void onDisable() {
         this.queue.clear();
      }

      public static void broke(BlockPos p, BlockState s) {
         World.VeinMiner v = Modules.get(World.VeinMiner.class);
         if (v != null && v.active() && !own && (!v.sneak.value || mc.player.isShiftKeyDown()) && v.queue.isEmpty()) {
            if (v.blocks.has(s.getBlock()) || v.trees.value && s.is(BlockTags.LOGS)) {
               v.type = s.getBlock();
               Set<BlockPos> seen = new HashSet<>();
               ArrayDeque<BlockPos> open = new ArrayDeque<>();
               open.add(p.immutable());
               seen.add(p.immutable());

               while (!open.isEmpty() && v.queue.size() < v.max.i()) {
                  BlockPos q = open.poll();

                  for (BlockPos n : BlockPos.betweenClosed(q.offset(-1, -1, -1), q.offset(1, 1, 1))) {
                     BlockPos i = n.immutable();
                     if (seen.add(i) && Act.state(i).getBlock() == v.type && v.queue.size() < v.max.i()) {
                        v.queue.add(i);
                        open.add(i);
                     }
                  }
               }
            }
         }
      }

      @Override
      public void onTick() {
         if (!this.queue.isEmpty() && mc.gui.screen() == null) {
            this.queue.removeIf(p -> Act.state(p).getBlock() != this.type);
            BlockPos now = null;

            for (BlockPos p : this.queue) {
               if (Vec3.atCenterOf(p).distanceTo(mc.player.getEyePosition()) <= this.range.get()) {
                  now = p;
                  break;
               }
            }

            if (now == null) {
               if (mc.player.tickCount % 40 == 0) {
                  this.queue.clear();
               }
            } else {
               Vec3 c = Act.dig(now);
               if (this.tool.value) {
                  int t = World.AutoTool.best(Act.state(now));
                  if (t >= 0) {
                     Inv.select(t);
                  }
               }

               if (this.rotate.value) {
                  Rot.look(() -> c, this.speed.get(), 0.0, 6);
                  if (Rot.angleTo(c) > 14.0) {
                     return;
                  }
               }

               own = true;

               try {
                  Act.mine(now);
               } finally {
                  own = false;
               }
            }
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (BlockPos p : this.queue) {
            d.box3d(new AABB(p), 1.2F, -1458590, 417971810);
         }
      }
   }
}
