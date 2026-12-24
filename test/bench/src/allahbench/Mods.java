package allahbench;

import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Setting;
import allahclient.util.Compat;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.ObjIntConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Probiert jedes Modul einzeln aus: Macht es wirklich, was dransteht? Jede Aufgabe läuft zweimal, erst ohne das Modul.
 * Klappt sie auch ohne, sagt der Test nichts aus.
 */
final class Mods {
   private static final int G = 71;
   private static final List<Task> ALL = new ArrayList<>();
   private static ServerLevel l;
   private static ServerPlayer me;
   private static MinecraftServer s;
   private static Dummy foe;
   private static int serial;
   private static double mark;
   private static int tick;

   private Mods() {
   }

   /** Eine Aufgabe für ein Modul. */
   private static final class Task {
      final String module, what;
      int ticks = 100;
      float yaw, pitch;
      Vec3 at = new Vec3(0.5, 101.0, 0.5);
      Runnable build = () -> {};
      BooleanSupplier until = () -> false;
      BooleanSupplier never = () -> false;
      IntConsumer server = t -> {};
      ObjIntConsumer<Minecraft> client = (mc, t) -> {};
      boolean end;
      int key, from, to;
      final List<Object[]> sets = new ArrayList<>();

      Task(String module, String what) {
         this.module = module;
         this.what = what;
         ALL.add(this);
      }

      Task ticks(int n) {
         this.ticks = n;
         return this;
      }

      Task at(double x, double y, double z) {
         this.at = new Vec3(x, y, z);
         return this;
      }

      Task look(double yaw, double pitch) {
         this.yaw = (float)yaw;
         this.pitch = (float)pitch;
         return this;
      }

      Task build(Runnable r) {
         this.build = r;
         return this;
      }

      /** Geschafft, sobald das einmal stimmt. */
      Task until(BooleanSupplier b) {
         this.until = b;
         return this;
      }

      /** Geschafft, wenn das am Ende stimmt. */
      Task end(BooleanSupplier b) {
         this.until = b;
         this.end = true;
         return this;
      }

      Task never(BooleanSupplier b) {
         this.never = b;
         return this;
      }

      Task server(IntConsumer r) {
         this.server = r;
         return this;
      }

      Task client(ObjIntConsumer<Minecraft> r) {
         this.client = r;
         return this;
      }

      Task set(String name, Object v) {
         this.sets.add(new Object[]{name, v});
         return this;
      }

      /** Hält von Tick from bis to die Taste des Moduls. */
      Task key(int from, int to) {
         this.key = G;
         this.from = from;
         this.to = to;
         return this;
      }
   }

   private static void give(int slot, Item i, int n) {
      me.getInventory().setItem(slot, new ItemStack(i, n));
   }

   private static void put(int x, int y, int z, Block b) {
      Land.put(x, y, z, b.defaultBlockState());
   }

   private static void put(int x, int y, int z, BlockState b) {
      Land.put(x, y, z, b);
   }

   private static BlockState at(int x, int y, int z) {
      return l.getBlockState(new BlockPos(x, y, z));
   }

   private static <T extends Entity> T spawn(EntityType<T> t, double x, double y, double z) {
      T e = t.create(l, EntitySpawnReason.COMMAND);
      e.snapTo(x, y, z, 0.0F, 0.0F);
      l.addFreshEntity(e);
      return e;
   }

   private static void foe(double x, double y, double z, float yaw) {
      serial++;
      foe = Dummy.join(s, l, new GameProfile(new UUID(serial, 4714L), "Modul" + serial), new Vec3(x, y, z), yaw, false, 0, 0, false, false);
      foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
      Bench.armor(foe, 4);
      foe.setHealth(20.0F);
   }

   private static int count(Item i) {
      int n = 0;

      for (int k = 0; k < me.getInventory().getContainerSize(); k++) {
         if (me.getInventory().getItem(k).is(i)) n += me.getInventory().getItem(k).getCount();
      }

      return n;
   }

   private static int entities(Class<? extends Entity> c) {
      int n = 0;

      for (Entity e : l.getAllEntities()) {
         if (c.isInstance(e) && e.isAlive()) n++;
      }

      return n;
   }

   private static boolean off(Item i) {
      return me.getOffhandItem().is(i);
   }

   private static long hits(boolean blast) {
      return foe.hurts.stream().filter(h -> h.blast() == blast).count();
   }

   private static void chest(int x, int y, int z, ItemStack... in) {
      l.setBlock(new BlockPos(x, y, z), Blocks.CHEST.defaultBlockState(), 3);
      if (l.getBlockEntity(new BlockPos(x, y, z)) instanceof ChestBlockEntity c) {
         for (int i = 0; i < in.length; i++) c.setItem(i * 2, in[i]);
      }
   }

   private static void forward(Minecraft mc, boolean sprint) {
      mc.options.keyUp.setDown(true);
      mc.options.keySprint.setDown(sprint);
   }

   private static boolean ground(double y) {
      return me.onGround() && Math.abs(me.getY() - y) < 0.05;
   }

   static {
      // ---- Welt
      new Task("Air Place", "Block frei in der Luft").look(0, -25).build(() -> give(0, Items.STONE, 64)).client((mc, t) -> mc.options.keyUse.setDown(t > 3 && t < 6)).until(() -> {
         for (int z = 1; z < 6; z++) for (int y = 102; y < 107; y++) if (!at(0, y, z).isAir()) return true;
         return false;
      });
      new Task("Auto Zucht", "zwei Kühe").build(() -> {
         give(0, Items.WHEAT, 64);
         spawn(EntityTypes.COW, 1.6, 101, 2.0);
         spawn(EntityTypes.COW, -0.6, 101, 2.0);
      }).until(() -> {
         int n = 0;
         for (Entity e : l.getAllEntities()) if (e instanceof Animal a && (a.isInLove() || a.getAge() != 0)) n++;
         return n >= 2;
      });
      new Task("Auto Farm", "Weizen ernten und neu pflanzen").ticks(200).build(() -> {
         give(2, Items.WHEAT_SEEDS, 64);
         for (int x = -1; x <= 1; x++) for (int z = 2; z <= 4; z++) {
            put(x, 100, z, Blocks.FARMLAND);
            put(x, 101, z, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
         }
      }).until(() -> {
         int n = 0;
         for (int x = -1; x <= 1; x++) for (int z = 2; z <= 4; z++) if (at(x, 101, z).is(Blocks.WHEAT) && at(x, 101, z).getValue(CropBlock.AGE) < 7) n++;
         return n == 9;
      });
      new Task("Auto Schere", "zwei Schafe").build(() -> {
         give(1, Items.SHEARS, 1);
         spawn(EntityTypes.SHEEP, 1.6, 101, 2.0);
         spawn(EntityTypes.SHEEP, -0.6, 101, 2.0);
      }).until(() -> {
         int n = 0;
         for (Entity e : l.getAllEntities()) if (e.getType() == EntityTypes.SHEEP && !((net.minecraft.world.entity.Shearable)e).readyForShearing()) n++;
         return n >= 2;
      });
      new Task("Auto Fackel", "im Dunkeln").build(() -> give(3, Items.TORCH, 64)).until(() -> {
         for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (at(x, 101, z).is(Blocks.TORCH)) return true;
         return false;
      });
      new Task("Lava zumachen", "zwei Quellen").build(() -> {
         give(2, Items.COBBLESTONE, 64);
         put(2, 100, 2, Blocks.LAVA);
         put(-2, 100, 3, Blocks.LAVA);
      }).until(() -> !at(2, 100, 2).is(Blocks.LAVA) && !at(-2, 100, 3).is(Blocks.LAVA));
      new Task("Auto Refill", "Stapel fast leer").build(() -> {
         give(0, Items.COBBLESTONE, 5);
         give(20, Items.COBBLESTONE, 64);
      }).until(() -> me.getInventory().getItem(0).getCount() > 16);
      new Task("Auto Tool", "Stein abbauen mit Schwert in der Hand").look(0, 0).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(4, Items.DIAMOND_PICKAXE, 1);
         put(0, 102, 2, Blocks.STONE);
      }).client((mc, t) -> mc.options.keyAttack.setDown(t > 3)).until(() -> me.getInventory().getSelectedSlot() == 4 && at(0, 102, 2).isAir());
      new Task("Chest Stealer", "Kiste leeren").look(0, 30).build(() -> chest(0, 101, 2, new ItemStack(Items.DIAMOND, 7), new ItemStack(Items.APPLE, 9), new ItemStack(Items.STONE, 64), new ItemStack(Items.STICK, 3)))
         .client((mc, t) -> mc.options.keyUse.setDown(t > 5 && t < 8 && mc.gui.screen() == null)).until(() -> count(Items.DIAMOND) == 7 && count(Items.APPLE) == 9 && count(Items.STONE) == 64 && count(Items.STICK) == 3);
      new Task("Chest Aura", "Kiste daneben").build(() -> chest(2, 101, 1, new ItemStack(Items.DIAMOND, 7))).until(() -> me.containerMenu != me.inventoryMenu);
      new Task("Chest Filler", "gleiche Items einräumen").look(0, 30).build(() -> {
         chest(0, 101, 2, new ItemStack(Items.COBBLESTONE, 1));
         give(12, Items.COBBLESTONE, 64);
         give(20, Items.COBBLESTONE, 64);
         give(21, Items.DIAMOND, 5);
      }).client((mc, t) -> mc.options.keyUse.setDown(t > 5 && t < 8 && mc.gui.screen() == null)).until(() -> count(Items.COBBLESTONE) == 0 && count(Items.DIAMOND) == 5);
      new Task("Ghost Hand", "Kiste hinter der Wand").look(0, 14).build(() -> {
         for (int x = -2; x <= 2; x++) for (int y = 101; y <= 103; y++) put(x, y, 2, Blocks.STONE);
         chest(0, 101, 3, new ItemStack(Items.DIAMOND, 7));
      }).client((mc, t) -> mc.options.keyUse.setDown(t > 5 && t < 8 && mc.gui.screen() == null)).until(() -> me.containerMenu != me.inventoryMenu);
      new Task("Inv Cleaner", "Müll wegwerfen").set("Nur bei offenem Inventar", false).build(() -> {
         give(10, Items.ROTTEN_FLESH, 12);
         give(15, Items.ROTTEN_FLESH, 64);
         give(16, Items.DIAMOND, 4);
      }).until(() -> count(Items.ROTTEN_FLESH) == 0 && count(Items.DIAMOND) == 4);
      new Task("Inventar sortieren", "mit Taste").key(5, 9).ticks(160).build(() -> {
         int[] at = {9, 12, 17, 22, 26, 30, 33, 35};
         Item[] it = {Items.STONE, Items.APPLE, Items.STONE, Items.DIAMOND, Items.APPLE, Items.OBSIDIAN, Items.STONE, Items.DIAMOND};
         for (int i = 0; i < at.length; i++) give(at[i], it[i], 10 + i);
      }).until(() -> {
         int full = 0;
         for (int i = 9; i < 36; i++) if (!me.getInventory().getItem(i).isEmpty()) full++;
         for (int i = 9; i < 9 + full; i++) if (me.getInventory().getItem(i).isEmpty()) return false;
         return full == 4;
      });
      new Task("Nuker", "sechs Blöcke Erde").ticks(200).set("Blöcke", 1).build(() -> {
         give(0, Items.DIAMOND_SHOVEL, 1);
         for (int i = 0; i < 6; i++) put(i % 3 - 1, 101 + i / 3, 2, Blocks.DIRT);
      }).client((mc, t) -> list("Nuker", "Block-Liste", "minecraft:dirt")).until(() -> {
         for (int i = 0; i < 6; i++) if (!at(i % 3 - 1, 101 + i / 3, 2).isAir()) return false;
         return true;
      });
      new Task("Scaffold", "Brücke über den Abgrund").build(() -> {
         give(0, Items.COBBLESTONE, 64);
         island(1);
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getZ() > 7.0 && me.getY() > 100.9);
      new Task("Werkzeug-Schutz", "Spitzhacke fast kaputt").look(0, 0).ticks(120).build(() -> {
         ItemStack p = new ItemStack(Items.IRON_PICKAXE);
         p.setDamageValue(p.getMaxDamage() - 2);
         me.getInventory().setItem(0, p);
         for (int z = 2; z < 6; z++) for (int y = 101; y < 104; y++) put(0, y, z, Blocks.STONE);
      }).client((mc, t) -> mc.options.keyAttack.setDown(t > 3)).end(() -> me.getInventory().getItem(0).is(Items.IRON_PICKAXE));
      new Task("Vein Miner", "acht Erze").look(0, 0).ticks(300).build(() -> {
         give(0, Items.DIAMOND_PICKAXE, 1);
         for (int i = 0; i < 8; i++) put(i % 2, 101 + i / 2 % 2, 2 + i / 4, Blocks.COAL_ORE);
      }).client((mc, t) -> mc.options.keyAttack.setDown(t > 3 && !mc.level.getBlockState(new BlockPos(0, 102, 2)).isAir())).until(() -> {
         for (int i = 0; i < 8; i++) if (!at(i % 2, 101 + i / 2 % 2, 2 + i / 4).isAir()) return false;
         return true;
      });
      new Task("Auto Fish", "fängt etwas").look(0, 20).ticks(1500).build(() -> {
         give(0, Items.FISHING_ROD, 1);
         for (int x = -3; x <= 3; x++) for (int z = 2; z <= 9; z++) for (int y = 97; y <= 100; y++) put(x, y, z, Blocks.WATER);
      }).client((mc, t) -> mc.options.keyUse.setDown(t > 5 && t < 7)).until(() -> me.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.FISH_CAUGHT)) > mark);

      // ---- Kampf
      new Task("Aim Assist", "Gegner 25 Grad daneben").set("Nur bei gedrückter Maustaste", false).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(2.0, 101, 3.8, 160.0F);
      }).until(() -> Math.abs(net.minecraft.util.Mth.wrapDegrees(me.getYRot() + 24.4F)) < 9.0F);
      new Task("Auto Armor", "aus dem Inventar anziehen").set("Nur bei offenem Inventar", false).build(() -> {
         give(10, Items.NETHERITE_HELMET, 1);
         give(11, Items.NETHERITE_CHESTPLATE, 1);
         give(12, Items.NETHERITE_LEGGINGS, 1);
         give(13, Items.NETHERITE_BOOTS, 1);
      }).until(() -> !me.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !me.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !me.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && !me.getItemBySlot(EquipmentSlot.FEET).isEmpty());
      new Task("Auto Bow", "voll geladen loslassen").look(0, -10).build(() -> {
         give(0, Items.BOW, 1);
         give(9, Items.ARROW, 64);
      }).client((mc, t) -> mc.options.keyUse.setDown(t > 3)).until(() -> entities(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class) > 0);
      new Task("Auto Heal", "Goldapfel bei wenig Leben").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(3, Items.GOLDEN_APPLE, 8);
         me.setHealth(8.0F);
      }).until(() -> me.getAbsorptionAmount() > 0.0F);
      new Task("Auto Totem", "Nebenhand füllen, auch nach dem Verbrauchen").ticks(160).build(() -> {
         me.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         give(12, Items.TOTEM_OF_UNDYING, 1);
         give(25, Items.TOTEM_OF_UNDYING, 1);
         mark = 0;
      }).server(t -> {
         if (mark == 0 && off(Items.TOTEM_OF_UNDYING)) {
            me.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            mark = 1;
         } else if (mark == 1 && off(Items.TOTEM_OF_UNDYING)) {
            mark = 2;
         }
      }).until(() -> mark == 2);
      new Task("Auto Weapon", "Schwert nehmen beim Schlag").look(0, 5).build(() -> {
         give(0, Items.STICK, 1);
         give(2, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 3.0, 180.0F);
      }).client((mc, t) -> click(mc, t == 12 || t == 40)).until(() -> foe.hurts.stream().anyMatch(h -> h.with().contains("netherite_sword")));
      new Task("Auto Crit", "Sprung beim Angreifen").look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 3.0, 180.0F);
      }).client((mc, t) -> mc.options.keyAttack.setDown(t > 5)).until(() -> me.getY() > 101.4);
      new Task("Kill Aura", "Gegner 35 Grad daneben").look(35, 0).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).until(() -> hits(false) >= 2);
      new Task("Auto Block", "Schild heben").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
         foe(0.5, 101, 3.4, 180.0F);
      }).until(() -> me.isBlocking());
      new Task("Surround", "vier Blöcke um die Füße").build(() -> give(2, Items.OBSIDIAN, 64)).until(() -> {
         BlockPos p = me.blockPosition();
         return me.onGround() && l.getBlockState(p.north()).is(Blocks.OBSIDIAN) && l.getBlockState(p.south()).is(Blocks.OBSIDIAN) && l.getBlockState(p.east()).is(Blocks.OBSIDIAN) && l.getBlockState(p.west()).is(Blocks.OBSIDIAN);
      });
      new Task("Trigger Bot", "Fadenkreuz auf dem Gegner").look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).until(() -> hits(false) >= 2);
      new Task("Auto Crossbow", "nachladen").build(() -> {
         give(0, Items.CROSSBOW, 1);
         give(9, Items.ARROW, 64);
      }).until(() -> net.minecraft.world.item.CrossbowItem.isCharged(me.getInventory().getItem(0)));
      new Task("Auto Web", "Netz an seine Füße").build(() -> {
         give(3, Items.COBWEB, 16);
         foe(0.5, 101, 3.5, 180.0F);
      }).until(() -> at(0, 101, 3).is(Blocks.COBWEB));
      new Task("Bogen-Zielhilfe", "24 Blöcke weit, 6 Grad daneben").look(6, 0).ticks(120).build(() -> {
         give(0, Items.BOW, 1);
         give(9, Items.ARROW, 64);
         foe(0.5, 101, 24.5, 180.0F);
      }).client((mc, t) -> mc.options.keyUse.setDown(t > 3 && t < 40)).until(() -> !foe.hurts.isEmpty());
      new Task("Auto Löschen", "ich brenne").ticks(60).build(() -> {
         give(5, Items.WATER_BUCKET, 1);
         me.setRemainingFireTicks(400);
      }).until(() -> !me.isOnFire());
      new Task("Schnellbogen", "fünf Pfeile in zwei Sekunden").look(0, -30).ticks(45).build(() -> {
         give(0, Items.BOW, 1);
         give(9, Items.ARROW, 64);
      }).client((mc, t) -> mc.options.keyUse.setDown(t > 3)).until(() -> count(Items.ARROW) <= 59);
      new Task("Abstand halten", "Gegner ganz nah").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 2.2, 180.0F);
      }).until(() -> me.distanceTo(foe) > 2.6);
      new Task("Nebenhand", "erst Crystals, bei wenig Leben Totem").ticks(160).build(() -> {
         me.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         give(15, Items.END_CRYSTAL, 32);
         give(25, Items.TOTEM_OF_UNDYING, 1);
         mark = 0;
      }).server(t -> {
         if (mark == 0 && off(Items.END_CRYSTAL)) {
            me.setHealth(6.0F);
            mark = 1;
         } else if (mark == 1 && off(Items.TOTEM_OF_UNDYING)) {
            mark = 2;
         }
      }).until(() -> mark == 2);
      new Task("Geschosse abwehren", "Feuerball vom Ghast").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         var f = spawn(EntityTypes.FIREBALL, 0.5, 102, 14);
         f.setDeltaMovement(0, 0, -0.6);
         f.accelerationPower = 0.0;
      }).until(() -> {
         for (Entity e : l.getAllEntities()) if (e.getType() == EntityTypes.FIREBALL && e.getDeltaMovement().z > 0.1) return true;
         return false;
      });
      new Task("Auto Shield Break", "er blockt").look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(3, Items.NETHERITE_AXE, 1);
         foe(0.5, 101, 2.9, 180.0F);
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
      }).server(t -> {
         if (!foe.isUsingItem() && !foe.getCooldowns().isOnCooldown(foe.getOffhandItem())) foe.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
      }).until(() -> foe.getCooldowns().isOnCooldown(foe.getOffhandItem()));
      new Task("Pfeilen ausweichen", "Pfeil von vorne").ticks(60).build(() -> {
         var a = spawn(EntityTypes.ARROW, 0.5, 102.3, 24);
         a.setDeltaMovement(0, 0.12, -1.6);
      }).never(() -> me.hurtTime > 0).end(() -> true);
      new Task("Auto D-Hand", "nach dem Verbrauchen Totem in die Haupthand").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(6, Items.TOTEM_OF_UNDYING, 1);
      }).server(t -> {
         if (t == 20) me.hurtServer(l, l.damageSources().generic(), 100.0F);
      }).until(() -> me.getMainHandItem().is(Items.TOTEM_OF_UNDYING));

      // ---- Crystal
      new Task("Anchor Makro", "setzen, laden, sprengen").key(8, 11).look(0, 35).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(2, Items.RESPAWN_ANCHOR, 16);
         give(3, Items.GLOWSTONE, 64);
         foe(0.5, 101, 4.4, 180.0F);
         Bench.armor(me, 4);
      }).until(() -> hits(true) > 0);
      new Task("Auto XP", "Flaschen werfen").key(8, 60).build(() -> {
         give(4, Items.EXPERIENCE_BOTTLE, 64);
         ItemStack c = new ItemStack(Items.DIAMOND_CHESTPLATE);
         c.setDamageValue(300);
         me.setItemSlot(EquipmentSlot.CHEST, c);
      }).until(() -> count(Items.EXPERIENCE_BOTTLE) < 60);
      new Task("Crystal Aura", "Gegner in der Nähe").ticks(160).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(2, Items.OBSIDIAN, 64);
         give(3, Items.END_CRYSTAL, 64);
         foe(0.5, 101, 4.4, 180.0F);
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         Bench.armor(me, 4);
      }).until(() -> hits(true) >= 2);
      new Task("Crystal Makro", "drei Crystals auf dem Obsidian").key(8, 90).look(0, 38).build(() -> {
         give(0, Items.END_CRYSTAL, 64);
         give(2, Items.OBSIDIAN, 64);
         put(0, 100, 2, Blocks.OBSIDIAN);
         Bench.armor(me, 4);
      }).until(() -> count(Items.END_CRYSTAL) <= 61 && entities(EndCrystal.class) == 0);
      new Task("Crystal Breaker", "Crystal neben ihm").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 5.2, 180.0F);
         put(0, 100, 3, Blocks.OBSIDIAN);
         spawn(EntityTypes.END_CRYSTAL, 0.5, 101, 3.5);
         Bench.armor(me, 4);
      }).until(() -> hits(true) > 0);
      new Task("Löcher füllen", "Loch neben ihm").build(() -> {
         give(2, Items.OBSIDIAN, 64);
         hole(1, 3);
         foe(-0.8, 101, 3.5, 180.0F);
      }).until(() -> !at(1, 100, 3).isAir());
      new Task("Ins Loch", "Loch drei Blöcke weiter").build(() -> hole(1, 3)).until(() -> me.getY() < 100.2 && me.blockPosition().equals(new BlockPos(1, 100, 3)));

      // ---- Makros
      new Task("Auto Clicker", "Maustaste halten").look(0, 5).ticks(60).build(() -> {
         give(0, Items.STICK, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).client((mc, t) -> mc.options.keyAttack.setDown(t > 3)).until(() -> foe.hurts.size() >= 3);
      new Task("Enchant Swap", "Bann gegen Zombies").look(0, 5).build(() -> {
         me.getInventory().setItem(0, Bench.item(Items.IRON_SWORD, Enchantments.SHARPNESS, 1));
         me.getInventory().setItem(2, Bench.item(Items.IRON_SWORD, Enchantments.SMITE, 5));
         LivingEntity z = spawn(EntityTypes.ZOMBIE, 0.5, 101, 2.9);
         ((net.minecraft.world.entity.Mob)z).setNoAi(true);
         mark = serial = serial + 1;
      }).client((mc, t) -> click(mc, t == 14)).until(() -> {
         for (Entity e : l.getAllEntities()) if (e.getType() == EntityTypes.ZOMBIE && ((LivingEntity)e).getHealth() > 5.0F) return false;
         return true;
      });
      new Task("Auto Clutch", "aus 40 Blöcken mit Wassereimer").at(0.5, 141, 0.5).ticks(140).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(5, Items.WATER_BUCKET, 1);
         say("gamerule fall_damage true");
      }).never(() -> me.hurtTime > 0 || me.getOffhandItem().isEmpty()).until(() -> me.getY() < 101.5 && me.getDeltaMovement().y > -0.6 && (me.onGround() || me.isInWater()));
      new Task("Auto Pot", "Heiltrank bei wenig Leben").build(() -> {
         ItemStack p = new ItemStack(Items.SPLASH_POTION);
         p.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.STRONG_HEALING));
         for (int i = 4; i < 8; i++) me.getInventory().setItem(i, p.copy());
         me.setHealth(5.0F);
      }).until(() -> me.getHealth() >= 11.0F);
      new Task("Mace Swap", "Schlag im Fallen").at(0.5, 111, 0.8).look(0, 70).ticks(60).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(3, Items.MACE, 1);
         foe(0.5, 101, 2.2, 180.0F);
      }).client((mc, t) -> click(mc, mc.player.getY() < 104.3 && mc.player.getY() > 101.2)).until(() -> foe.hurts.stream().anyMatch(h -> h.with().contains("mace")));
      new Task("Quick Items", "Perle auf Taste").key(8, 11).look(0, -20).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(7, Items.ENDER_PEARL, 16);
      }).until(() -> count(Items.ENDER_PEARL) == 15);

      // ---- Bewegung
      new Task("Bunny Hop", "springt").client((mc, t) -> forward(mc, true)).until(() -> me.getY() > 101.5);
      new Task("Auto Walk", "läuft").until(() -> me.getZ() > 3.5);
      new Task("Auto Sneak", "schleicht").until(() -> me.isShiftKeyDown());
      new Task("Sprint", "sprintet").client((mc, t) -> mc.options.keyUp.setDown(true)).until(() -> me.isSprinting());
      new Task("Eagle", "bleibt an der Kante").ticks(80).build(() -> island(2)).client((mc, t) -> forward(mc, false)).never(() -> me.getY() < 100.8).end(() -> me.getZ() > 2.6);
      new Task("Safe Walk", "bleibt an der Kante").ticks(80).build(() -> island(2)).client((mc, t) -> forward(mc, false)).never(() -> me.getY() < 100.8).end(() -> me.getZ() > 2.6);
      new Task("Step", "Block hoch ohne Sprung").build(() -> {
         for (int x = -3; x <= 3; x++) for (int z = 2; z <= 8; z++) put(x, 101, z, Blocks.STONE);
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getY() > 101.9 && me.getZ() > 3.0);
      new Task("Spider", "Wand hoch").build(() -> {
         for (int x = -3; x <= 3; x++) for (int y = 101; y <= 106; y++) put(x, y, 2, Blocks.STONE);
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getY() > 105.0);
      new Task("Auf Wasser laufen", "über den Teich").build(() -> {
         for (int x = -3; x <= 3; x++) for (int z = 2; z <= 9; z++) for (int y = 97; y <= 100; y++) put(x, y, z, Blocks.WATER);
      }).client((mc, t) -> forward(mc, false)).never(() -> me.getY() < 100.6).until(() -> me.getZ() > 8.0);
      new Task("No Fall", "aus 20 Blöcken").at(0.5, 121, 0.5).build(() -> say("gamerule fall_damage true")).never(() -> me.getHealth() < 20.0F).until(() -> ground(101.0));
      new Task("High Jump", "höher als normal").ticks(40).client((mc, t) -> mc.options.keyJump.setDown(t > 5 && t < 9)).until(() -> me.getY() > 102.6);
      new Task("Long Jump", "weiter als normal").ticks(60).client((mc, t) -> {
         forward(mc, true);
         mc.options.keyJump.setDown(t > 12 && t < 15);
      }).server(t -> {
         if (t == 13) mark = me.getZ();
      }).until(() -> mark > 0 && me.getZ() - mark > 6.5 && me.getY() > 101.05);
      new Task("Speed", "schneller als Sprinten").ticks(50).client((mc, t) -> forward(mc, true)).until(() -> me.getZ() > 15.5);
      new Task("Fast Climb", "Leiter").ticks(50).build(() -> {
         for (int y = 101; y <= 112; y++) {
            put(0, y, 2, Blocks.STONE);
            put(0, y, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, net.minecraft.core.Direction.NORTH));
         }
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getY() > 108.0);
      new Task("Air Jump", "Sprung in der Luft").ticks(60).client((mc, t) -> mc.options.keyJump.setDown(t > 5 && t % 8 < 3)).until(() -> me.getY() > 103.4);
      new Task("Fly", "steigt").ticks(60).client((mc, t) -> mc.options.keyJump.setDown(t > 5)).until(() -> me.getY() > 105.0);
      new Task("Gleiten", "fällt langsam").at(0.5, 121, 0.5).ticks(60).end(() -> me.getY() > 108.0);
      new Task("Fast Fall", "schneller am Boden").at(0.5, 101, 0.5).ticks(30).build(() -> {
         for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 101; y <= 103; y++) put(x, y, z, Blocks.STONE);
      }).at(0.5, 104, 0.5).client((mc, t) -> forward(mc, false)).server(t -> {
         if (mark == 0 && me.getY() < 103.9) mark = t;
      }).until(() -> mark > 0 && ground(101.0) && tick - mark <= 6);
      new Task("Auto Elytra", "öffnet beim Fallen").at(0.5, 141, 0.5).build(() -> me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA))).until(() -> me.isFallFlying());
      new Task("No Slow", "essen und dabei laufen").ticks(50).build(() -> {
         give(0, Items.GOLDEN_APPLE, 8);
         mark = 0;
      }).client((mc, t) -> {
         forward(mc, true);
         mc.options.keyUse.setDown(t > 14 && t < 46);
      }).server(t -> {
         if (t == 18) mark = me.getZ();
      }).until(() -> mark > 0 && tick == 40 && me.getZ() - mark > 3.5);
      new Task("Anti Knockback", "Schlag vom Gegner").ticks(40).build(() -> {
         foe(0.5, 101, 2.6, 180.0F);
         mark = 0;
      }).server(t -> {
         if (t == 12) foe.attack(me);
      }).never(() -> me.distanceToSqr(0.5, 101.0, 0.5) > 0.5).end(() -> me.getHealth() < 20.0F);
      new Task("Inv Move", "laufen im Inventar").ticks(80).client((mc, t) -> {
         if (t == 6) mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
      }).until(() -> me.getZ() > 3.5);
   }

   /** Ein einzelner Linksklick. */
   private static void click(Minecraft mc, boolean on) {
      mc.options.keyAttack.setDown(on);
      if (on) {
         net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyAttack.saveString()));
      }
   }

   private static void list(String module, String setting, String id) {
      for (Module m : Modules.ALL) if (m.name.equals(module)) for (Setting q : m.settings) if (q instanceof Setting.Listing x && q.name.equals(setting)) x.ids.add(id);
   }

   private static void say(String cmd) {
      s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd);
   }

   /** Nur eine kleine Insel, drumherum geht es tief runter. */
   private static void island(int r) {
      for (int x = -Land.R; x <= Land.R; x++) for (int z = -Land.R; z <= Land.R; z++) if (Math.abs(x) > r || Math.abs(z) > r) for (int y = Land.LOW + 1; y <= 100; y++) put(x, y, z, Blocks.AIR);
   }

   private static void hole(int x, int z) {
      put(x, 100, z, Blocks.AIR);
      put(x, 99, z, Blocks.OBSIDIAN);
      put(x + 1, 100, z, Blocks.OBSIDIAN);
      put(x - 1, 100, z, Blocks.OBSIDIAN);
      put(x, 100, z + 1, Blocks.OBSIDIAN);
      put(x, 100, z - 1, Blocks.OBSIDIAN);
   }

   static int size() {
      return ALL.size();
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, MinecraftServer server, ServerLevel level, ServerPlayer player, int id) throws Exception {
      s = server;
      l = level;
      me = player;
      Task q = ALL.get(id);
      Module m = Modules.ALL.stream().filter(x -> x.name.equals(q.module)).findFirst().orElse(null);
      if (m == null) {
         System.out.println("[BENCH] MODUL " + id + "|" + q.module + "|" + q.what + "|GIBT ES NICHT|0|0|");
         return;
      }

      int bare = run(c, w, q, m, false), with = run(c, w, q, m, true);
      System.out.println(String.format(Locale.ROOT, "[BENCH] MODUL %d|%s|%s|%s|%d|%d|%s", id, q.module, q.what, with < 0 ? "GEHT NICHT" : bare >= 0 ? "geht auch ohne" : "ok", with, bare, String.format(Locale.ROOT, "ich %.2f %.2f %.2f Blick %.0f %.0f Hand %s", me.getX(), me.getY(), me.getZ(), me.getYRot(), me.getXRot(), me.getMainHandItem().getItem())));
   }

   /** Nach wie vielen Ticks es geschafft war, unter 0: gar nicht. */
   private static int run(ClientGameTestContext c, TestSingleplayerContext w, Task q, Module m, boolean on) throws Exception {
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         if (foe != null) foe.leave();
         foe = null;
         for (Entity e : l.getAllEntities()) if (!(e instanceof Player)) e.discard();
         Land.build(new Variant(0), 1.0);
         for (int p = -Land.R; p <= Land.R; p++) for (int z = -Land.R; z <= Land.R; z++) for (int h = Land.LOW + 1; h <= Land.HIGH; h++) put(p, h, z, h <= 100 ? Blocks.STONE : Blocks.AIR);
         say("gamerule fall_damage false");
         me.closeContainer();
         me.stopFallFlying();
         me.removeAllEffects();
         me.clearFire();
         me.setAbsorptionAmount(0.0F);
         me.setHealth(20.0F);
         me.getFoodData().setFoodLevel(20);
         me.getInventory().clearContent();
         for (EquipmentSlot e : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) me.setItemSlot(e, ItemStack.EMPTY);
         // Damit ich beim Testen nie sterbe
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         mark = q.module.equals("Auto Fish") ? me.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.FISH_CAUGHT)) : 0;
         Land.apply(l);
         q.build.run();
         Land.apply(l);
         me.connection.teleport(new PositionMoveRotation(q.at, Vec3.ZERO, q.yaw, q.pitch), Set.of());
         me.fallDistance = 0.0;
      });
      c.runOnClient(mc -> {
         mc.gui.setScreen(null);
         mc.player.getInventory().setSelectedSlot(0);
         free(mc);
         for (Object[] o : q.sets) set(m, (String)o[0], o[1]);
         if (q.key != 0) {
            for (Setting x : m.settings) {
               if (x instanceof Setting.Key k) {
                  k.binds.clear();
                  k.binds.add(new int[]{q.key});
                  break;
               }
            }
         }
      });
      if (q.at.y < 102.0) c.waitTicks(4);
      c.runOnClient(mc -> m.set(on, false));
      int done = -1;
      boolean[] got = {false, false};
      boolean held = false;

      for (int t = 0; t < q.ticks && done < 0 && !got[1]; t++) {
         final int now = t;
         if (q.key != 0 && now == q.from) {
            c.getInput().holdKey(Compat.keyOut(q.key));
            held = true;
         } else if (held && now >= q.to) {
            c.getInput().releaseKey(Compat.keyOut(q.key));
            held = false;
         }

         if (q.module.equals("Inv Move") && now == 8) c.getInput().holdKey(mc -> mc.keyUp);
         c.runOnClient(mc -> q.client.accept(mc, now));
         w.getServer().runOnServer(x -> {
            tick = now;
            q.server.accept(now);
         });
         c.waitTicks(1);
         w.getServer().runOnServer(x -> {
            got[0] = q.until.getAsBoolean();
            got[1] = q.never.getAsBoolean();
         });
         if (got[0] && !q.end && !got[1]) done = t + 1;
      }

      if (q.end && got[0] && !got[1]) done = q.ticks;
      if (held) c.getInput().releaseKey(Compat.keyOut(q.key));
      if (q.module.equals("Inv Move")) c.getInput().releaseKey(mc -> mc.keyUp);
      c.runOnClient(mc -> {
         m.set(false, false);
         free(mc);
         mc.gui.setScreen(null);
      });
      c.waitTicks(3);
      return done;
   }

   private static void free(Minecraft mc) {
      for (var k : new net.minecraft.client.KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump, mc.options.keyShift, mc.options.keySprint, mc.options.keyUse, mc.options.keyAttack}) k.setDown(false);
   }

   private static void set(Module m, String name, Object v) {
      for (Setting x : m.settings) {
         if (x.name.equals(name)) {
            if (x instanceof Setting.Bool b) b.value = (Boolean)v;
            if (x instanceof Setting.Num n) n.value = ((Number)v).doubleValue();
            if (x instanceof Setting.Mode o) o.value = ((Number)v).intValue();
            return;
         }
      }

      System.out.println("[BENCH] MODUL Einstellung fehlt: " + m.name + " / " + name);
   }
}
