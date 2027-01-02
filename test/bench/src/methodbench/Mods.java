package methodbench;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.util.Compat;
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
   /** Größter und mittlerer Fehler vom angezeigten Leben. */
   private static double[] off = new double[2];

   /** Kommt erst dran, wenn das Gelände steht. */
   static final List<Runnable> FILL = new ArrayList<>();
   /** Kommt dran, wenn ich dort stehe. */
   static final List<Runnable> LATER = new ArrayList<>();
   static ServerLevel l;
   static ServerPlayer me;
   static MinecraftServer s;
   static Dummy foe;
   /** Ein Spieler, den ich nicht sehen kann. Den darf der Client nie von selbst angreifen. */
   private static Dummy fake;
   private static int serial;
   private static double mark;
   private static int tick;
   private static double worth;
   private static String lied = "";
   /** Was die Gegner-Leiste zuletzt als Anzahl gezeigt hat. */
   private static String told = "";
   private static Vec3 before = Vec3.ZERO;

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
      final List<String> also = new ArrayList<>();
      java.util.function.DoubleSupplier value;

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

      /** Wird nur mit ausgegeben, zum Vergleichen mit und ohne. */
      Task value(java.util.function.DoubleSupplier d) {
         this.value = d;
         return this;
      }

      /** Dieses Modul ist in beiden Durchgängen auch an. */
      Task also(String module) {
         this.also.add(module);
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

   static void give(int slot, Item i, int n) {
      me.getInventory().setItem(slot, new ItemStack(i, n));
   }

   static void put(int x, int y, int z, Block b) {
      Land.put(x, y, z, b.defaultBlockState());
   }

   static void put(int x, int y, int z, BlockState b) {
      Land.put(x, y, z, b);
   }

   private static BlockState at(int x, int y, int z) {
      return l.getBlockState(new BlockPos(x, y, z));
   }

   static <T extends Entity> T spawn(EntityType<T> t, double x, double y, double z) {
      T e = t.create(l, EntitySpawnReason.COMMAND);
      e.snapTo(x, y, z, 0.0F, 0.0F);
      l.addFreshEntity(e);
      return e;
   }

   static void foe(double x, double y, double z, float yaw) {
      serial++;
      foe = Dummy.join(s, l, new GameProfile(new UUID(serial, 4714L), "Modul" + serial), new Vec3(x, y, z), yaw, false, 0, 0, false, false);
      foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
      Bench.armor(foe, 4);
      foe.setHealth(20.0F);
   }

   /** Nur mein Spiel kennt ihn: unsichtbar ohne Rüstung, oder sichtbar, aber nie in meinem Bild. */
   private static void fake(double x, double y, double z, boolean invisible) {
      serial++;
      fake = Dummy.join(s, l, new GameProfile(new UUID(serial, 4714L), "Falsch" + serial), new Vec3(x, y, z), 0.0F, false, 0, 0, false, false);
      if (!invisible) Bench.armor(fake, 4);
      fake.setInvisible(invisible);
      fake.setHealth(20.0F);
   }

   /** Beide bleiben, wo sie sind. */
   private static void both(double fx, double fz, double x, double z, int t) {
      back(x, 101, z, t);
      if (t % 10 == 9) {
         fake.snapTo(fx, 101, fz);
         fake.setDeltaMovement(Vec3.ZERO);
      }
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

   static void chest(int x, int y, int z, ItemStack... in) {
      put(x, y, z, Blocks.CHEST);
      FILL.add(() -> {
         if (l.getBlockEntity(new BlockPos(x, y, z)) instanceof ChestBlockEntity c) {
            for (int i = 0; i < in.length; i++) c.setItem(i * 2, in[i]);
         }
      });
   }

   /** Der Gegner kommt nach jedem Schlag wieder her. */
   private static void back(double x, double y, double z, int t) {
      if (t % 10 == 9) {
         foe.snapTo(x, y, z);
         foe.setDeltaMovement(Vec3.ZERO);
      }
   }

   static void aim(Minecraft mc, double x, double y, double z) {
      Vec3 d = new Vec3(x, y, z).subtract(mc.player.getEyePosition());
      mc.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x, d.z)));
      mc.player.setXRot((float)-Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
   }

   private static double side(double x, double z) {
      return Math.hypot(me.getX() - x, me.getZ() - z);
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
         for (int x = -1; x <= 1; x++) for (int z = 1; z <= 3; z++) {
            put(x, 100, z, Blocks.FARMLAND);
            put(x, 101, z, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
         }
      }).until(() -> {
         int n = 0;
         for (int x = -1; x <= 1; x++) for (int z = 1; z <= 3; z++) if (at(x, 101, z).is(Blocks.WHEAT) && at(x, 101, z).getValue(CropBlock.AGE) < 7) n++;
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
         put(-2, 100, 2, Blocks.LAVA);
      }).until(() -> !at(2, 100, 2).is(Blocks.LAVA) && !at(-2, 100, 2).is(Blocks.LAVA));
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
      }).server(t -> back(0.5, 101, 2.9, t)).until(() -> hits(false) >= 2);
      new Task("Auto Block", "Schild heben").build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
         foe(0.5, 101, 2.9, 180.0F);
      }).look(0, 5).client((mc, t) -> click(mc, t == 30)).server(t -> {
         if (t == 29) mark = me.isBlocking() ? 1 : 0;
         back(0.5, 101, 2.9, t);
      }).until(() -> tick > 38 && mark > 0 && hits(false) == 1 && me.isBlocking());
      new Task("Surround", "vier Blöcke um die Füße").build(() -> give(2, Items.OBSIDIAN, 64)).until(() -> {
         BlockPos p = me.blockPosition();
         return me.onGround() && l.getBlockState(p.north()).is(Blocks.OBSIDIAN) && l.getBlockState(p.south()).is(Blocks.OBSIDIAN) && l.getBlockState(p.east()).is(Blocks.OBSIDIAN) && l.getBlockState(p.west()).is(Blocks.OBSIDIAN);
      });
      new Task("Trigger Bot", "Fadenkreuz auf dem Gegner").look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).server(t -> back(0.5, 101, 2.9, t)).until(() -> hits(false) >= 2);
      new Task("Auto Crossbow", "nachladen").build(() -> {
         give(0, Items.CROSSBOW, 1);
         give(9, Items.ARROW, 64);
      }).until(() -> net.minecraft.world.item.CrossbowItem.isCharged(me.getInventory().getItem(0)));
      new Task("Auto Web", "Netz an seine Füße").build(() -> {
         give(3, Items.COBWEB, 16);
         foe(0.5, 101, 3.5, 180.0F);
      }).until(() -> at(0, 101, 3).is(Blocks.COBWEB));
      new Task("Bogen-Zielhilfe", "18 Blöcke weit, 6 Grad daneben").look(6, 0).ticks(120).build(() -> {
         give(0, Items.BOW, 1);
         give(9, Items.ARROW, 64);
         foe(0.5, 101, 18.5, 180.0F);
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
         var a = spawn(EntityTypes.ARROW, 0.5, 102.3, 20);
         a.setDeltaMovement(0, 0.26, -1.6);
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
      new Task("Crystal Aura", "Gegner in der Nähe").set("Aktiv", 1).ticks(200).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(2, Items.OBSIDIAN, 64);
         give(3, Items.END_CRYSTAL, 64);
         foe(0.5, 101, 4.4, 180.0F);
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         Bench.armor(me, 4);
         for (int x = -6; x <= 6; x++) for (int z = -3; z <= 9; z++) put(x, 100, z, Blocks.OBSIDIAN);
      }).until(() -> hits(true) >= 2);
      new Task("Crystal Aura", "ohne Obsidian im Boden, er springt").set("Aktiv", 1).ticks(200).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(2, Items.OBSIDIAN, 64);
         give(3, Items.END_CRYSTAL, 64);
         foe(0.5, 101, 4.9, 180.0F);
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         Bench.armor(me, 4);
      }).server(t -> {
         if (t % 12 == 0 && foe.onGround()) foe.setDeltaMovement(0.0, 0.42, 0.0);
      }).until(() -> hits(true) >= 1);
      new Task("Crystal Makro", "drei Crystals auf dem Obsidian").key(8, 90).look(0, 29).build(() -> {
         give(0, Items.END_CRYSTAL, 64);
         give(2, Items.OBSIDIAN, 64);
         put(0, 100, 3, Blocks.OBSIDIAN);
         Bench.armor(me, 4);
         // Sonst schleudert mich schon der erste weg
         me.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(1.0);
      }).server(t -> {
         if (t == 98) me.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(0.0);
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
         // Das hier ist meins und bleibt offen
         hole(-3, 0);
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
      }).client((mc, t) -> click(mc, t == 14)).server(t -> {
         for (Entity e : l.getAllEntities()) if (e.getType() == EntityTypes.ZOMBIE) System.out.println("[BENCH] MODSPUR Enchant Swap Server t" + t + " Platz " + me.getInventory().getSelectedSlot() + " Zombie " + ((LivingEntity)e).getHealth() + " " + me.getMainHandItem().getEnchantments());
      }).value(() -> worth).until(() -> {
         for (Entity e : l.getAllEntities()) if (e.getType() == EntityTypes.ZOMBIE) worth = ((LivingEntity)e).getHealth();
         for (Entity e : l.getAllEntities()) if (e.getType() == EntityTypes.ZOMBIE && ((LivingEntity)e).getHealth() > 5.0F) return false;
         return true;
      });
      new Task("Auto Clutch", "aus 40 Blöcken mit Wassereimer").at(0.5, 141, 0.5).ticks(140).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(5, Items.WATER_BUCKET, 1);
         say("gamerule fall_damage true");
      }).never(() -> tick > 5 && (me.hurtTime > 0 || me.getOffhandItem().isEmpty())).end(() -> me.getY() < 101.95);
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
      }).client((mc, t) -> {
         aim(mc, 0.5, 101.6, 2.2);
         click(mc, mc.player.getY() < 103.6 && mc.player.getY() > 101.2);
      }).until(() -> foe.hurts.stream().anyMatch(h -> h.with().contains("mace")));
      new Task("Quick Items", "Perle auf Taste").key(8, 11).look(0, -20).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(7, Items.ENDER_PEARL, 16);
      }).until(() -> count(Items.ENDER_PEARL) == 15);

      // ---- Bewegung
      new Task("Bunny Hop", "springt").client((mc, t) -> forward(mc, true)).until(() -> me.getY() > 101.5);
      new Task("Auto Walk", "läuft").until(() -> me.getZ() > 3.5);
      new Task("Auto Sneak", "schleicht").until(() -> me.isShiftKeyDown());
      new Task("Sprint", "sprintet").client((mc, t) -> mc.options.keyUp.setDown(true)).until(() -> me.isSprinting());
      new Task("Eagle", "schleicht beim Bauen an der Kante").ticks(80).build(() -> {
         island(2);
         give(0, Items.COBBLESTONE, 64);
      }).client((mc, t) -> mc.options.keyDown.setDown(true)).never(() -> me.getY() < 100.8).end(() -> me.getZ() < -1.6);
      new Task("Safe Walk", "bleibt an der Kante").ticks(80).build(() -> island(2)).client((mc, t) -> forward(mc, false)).never(() -> me.getY() < 100.8).end(() -> me.getZ() > 2.6);
      new Task("Step", "Block hoch ohne Sprung").build(() -> {
         for (int x = -3; x <= 3; x++) for (int z = 2; z <= 8; z++) put(x, 101, z, Blocks.STONE);
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getY() > 101.9 && me.getZ() > 3.0);
      new Task("Spider", "Wand hoch").build(() -> {
         for (int x = -3; x <= 3; x++) for (int y = 101; y <= 106; y++) put(x, y, 2, Blocks.STONE);
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getY() > 105.0);
      new Task("Auf Wasser laufen", "über den Teich").build(() -> {
         for (int x = -3; x <= 3; x++) for (int z = 2; z <= 9; z++) for (int y = 97; y <= 100; y++) put(x, y, z, Blocks.WATER);
      }).client((mc, t) -> forward(mc, false)).never(() -> me.getY() < 100.3).value(() -> me.getZ()).ticks(45).until(() -> me.getZ() > 7.6);
      new Task("No Fall", "aus 20 Blöcken").at(0.5, 121, 0.5).build(() -> say("gamerule fall_damage true")).never(() -> me.getHealth() < 20.0F).until(() -> ground(101.0));
      new Task("High Jump", "höher als normal").ticks(40).client((mc, t) -> mc.options.keyJump.setDown(t > 5 && t < 9)).until(() -> me.getY() > 102.6);
      new Task("Long Jump", "weiter als normal").ticks(60).client((mc, t) -> {
         forward(mc, true);
         mc.options.keyJump.setDown(t > 12 && t < 15);
      }).server(t -> {
         if (t == 0) worth = 0.0;
         if (t == 13) mark = me.getZ();
         if (t > 16 && worth == 0.0 && me.onGround()) worth = me.getZ() - mark;
      }).value(() -> worth).ticks(40).end(() -> worth > 6.5);
      new Task("Speed", "schneller als Sprinten").ticks(50).client((mc, t) -> forward(mc, true)).until(() -> me.getZ() > 15.5);
      new Task("Fast Climb", "Leiter").ticks(50).build(() -> {
         for (int y = 101; y <= 112; y++) {
            put(0, y, 2, Blocks.STONE);
            put(0, y, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, net.minecraft.core.Direction.NORTH));
         }
      }).client((mc, t) -> forward(mc, false)).until(() -> me.getY() > 108.0);
      new Task("Air Jump", "Sprung in der Luft").ticks(60).client((mc, t) -> mc.options.keyJump.setDown(t > 5 && t % 8 < 3)).until(() -> me.getY() > 102.9);
      new Task("Fly", "steigt").ticks(60).client((mc, t) -> mc.options.keyJump.setDown(t > 5)).until(() -> me.getY() > 105.0);
      new Task("Gleiten", "fällt langsam").at(0.5, 121, 0.5).ticks(60).end(() -> me.getY() > 108.0);
      new Task("Fast Fall", "schneller am Boden").at(0.5, 101, 0.5).ticks(30).build(() -> {
         for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 101; y <= 103; y++) put(x, y, z, Blocks.STONE);
      }).at(0.5, 104, 0.5).client((mc, t) -> forward(mc, false)).server(t -> {
         if (mark == 0 && me.getY() < 103.9) mark = t;
      }).ticks(18).until(() -> mark > 0 && ground(101.0));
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
      }).value(() -> side(0.5, 0.5)).never(() -> side(0.5, 0.5) > 1.7).end(() -> me.getHealth() < 20.0F);
      new Task("Inv Move", "laufen im Inventar").ticks(80).client((mc, t) -> {
         if (t == 6) mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
      }).until(() -> me.getZ() > 3.5);

      new Task("Litematica Placer", "Treppe, Ofen, obere Stufe, Stamm und Verstärker richtig herum").ticks(180).look(0, 20).build(() -> {
         // Daran klickt man für die obere Stufe und den liegenden Stamm
         put(-2, 101, 3, Blocks.STONE);
         put(2, 101, 4, Blocks.STONE);
         give(0, Items.OAK_STAIRS, 8);
         give(1, Items.FURNACE, 8);
         give(2, Items.STONE_SLAB, 8);
         give(3, Items.OAK_LOG, 8);
         give(4, Items.REPEATER, 8);
         net.minecraft.core.Direction north = net.minecraft.core.Direction.NORTH, south = north.getOpposite(), west = net.minecraft.core.Direction.WEST;
         Plan.WANT.clear();
         Plan.want(0, 101, 3, Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, south));
         Plan.want(3, 101, 0, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, west));
         Plan.want(-2, 101, 2, Blocks.STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
         Plan.want(2, 101, 3, Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Z));
         Plan.want(0, 101, -2, Blocks.REPEATER.defaultBlockState().setValue(net.minecraft.world.level.block.RepeaterBlock.FACING, south).setValue(net.minecraft.world.level.block.RepeaterBlock.DELAY, 3));
         fi.dy.masa.litematica.world.SchematicWorldHandler.plan = Plan.make();
      }).value(() -> {
         List<String> wrong = Plan.WANT.entrySet().stream().filter(w -> !l.getBlockState(w.getKey()).equals(w.getValue())).map(w -> l.getBlockState(w.getKey()) + " statt " + w.getValue()).toList();
         told = wrong.toString();
         return Plan.WANT.size() - wrong.size();
      }).until(() -> Plan.WANT.entrySet().stream().allMatch(w -> l.getBlockState(w.getKey()).equals(w.getValue())));

      // Wer gerade sein Inventar offen hat, dem nimmt kein Modul das Item aus der Hand. Danach geht es normal weiter
      String[] still = {"Auto Fackel", "Auto Löschen", "Auto Web", "Crystal Aura"};
      for (String who : still) {
         Task q = new Task(who, "wartet, solange das Inventar offen ist").ticks(140).look(0, 20).build(() -> {
            give(0, Items.STICK, 1);
            give(3, Items.TORCH, 64);
            give(4, Items.COBWEB, 16);
            give(5, Items.WATER_BUCKET, 1);
            give(6, Items.OBSIDIAN, 64);
            give(7, Items.END_CRYSTAL, 64);
            mark = 0;
            if (who.equals("Auto Löschen")) me.setRemainingFireTicks(400);
            if (who.equals("Auto Web")) foe(0.5, 101, 3.5, 180.0F);
            if (who.equals("Crystal Aura")) {
               // Ohne Rüstung bekäme sie selbst zu viel ab, und ohne Totem wäre er nach dem ersten Crystal weg
               foe(0.5, 101, 4.4, 180.0F);
               foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
               Bench.armor(me, 4);
               for (int x = -6; x <= 6; x++) for (int z = -3; z <= 9; z++) put(x, 100, z, Blocks.OBSIDIAN);
            }
         }).client((mc, t) -> {
            if (t == 1) mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            if (t == 40) mc.gui.setScreen(null);
         }).server(t -> {
            if (t > 3 && t < 40 && me.getInventory().getSelectedSlot() != 0) mark++;
         }).value(() -> mark).never(() -> mark > 0).until(() -> tick > 42 && me.getInventory().getSelectedSlot() != 0);
         if (who.equals("Crystal Aura")) q.set("Aktiv", 1);
      }

      // ---- Dazu gekommen
      new Task("Reach", "Gegner 3,6 Blöcke weit").set("Schlagen", 4.0).look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 4.4, 180.0F);
      }).client((mc, t) -> click(mc, t == 16 || t == 40)).until(() -> hits(false) > 0);
      new Task("Hitboxes", "0,15 Blöcke daneben gezielt").look(-10.5, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).client((mc, t) -> click(mc, t == 16 || t == 40)).until(() -> hits(false) > 0);
      new Task("KB Replace", "erst gesehen, dann Blick 70 Grad daneben, er fliegt dorthin").look(0, 5).ticks(50).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).client((mc, t) -> {
         if (t == 6) mc.player.setYRot(-70.0F);
         click(mc, t == 16);
      }).value(() -> foe.getX() - 0.5).until(() -> hits(false) > 0 && foe.getX() > 1.2);
      new Task("Jump Reset", "weniger Rückstoß durch Springen").ticks(40).build(() -> foe(0.5, 101, 6.6, 180.0F)).client((mc, t) -> forward(mc, true)).server(t -> {
         if (t == 12) {
            foe.snapTo(0.5, 101, me.getZ() + 2.0);
            mark = me.getZ();
            foe.attack(me);
            foe.snapTo(6.5, 101, 6.6);
         }
         if (t == 24) worth = me.getZ() - mark;
      }).value(() -> worth).end(() -> worth > 0.4);
      new Task("Mace Damage", "Schlag vom Boden aus").look(0, 5).ticks(60).build(() -> {
         give(0, Items.MACE, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).client((mc, t) -> click(mc, t == 30)).until(() -> foe.hurts.stream().anyMatch(h -> h.raw() > 12.0F));
      new Task("No Delay", "gleich nach einem Schlag ins Leere").look(0, 5).ticks(16).build(() -> {
         give(0, Items.STICK, 1);
         foe(8.5, 101, 2.9, 180.0F);
      }).client((mc, t) -> {
         // Schnelles Klicken: zwischen zwei Klicks ist die Taste nie einen ganzen Tick lang los
         click(mc, t == 5 || t == 12);
         mc.options.keyAttack.setDown(t >= 5);
      }).server(t -> {
         if (t == 7) foe.snapTo(0.5, 101, 2.9);
      }).until(() -> hits(false) > 0);
      new Task("Hit Through", "durch ein Spinnennetz").look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         put(0, 101, 1, Blocks.COBWEB);
         put(0, 102, 1, Blocks.COBWEB);
         foe(0.5, 101, 3.0, 180.0F);
      }).client((mc, t) -> click(mc, t == 16 || t == 40)).until(() -> hits(false) > 0);
      new Task("Pearl Catch", "Perle und Windkugel").key(8, 11).look(0, -30).ticks(80).build(() -> {
         give(3, Items.ENDER_PEARL, 16);
         give(4, Items.WIND_CHARGE, 16);
         give(5, Items.MACE, 1);
      }).value(() -> me.getY()).until(() -> count(Items.ENDER_PEARL) == 15 && count(Items.WIND_CHARGE) == 15 && me.getY() > 108.0);
      new Task("Perle hinterher", "er wirft eine").ticks(80).build(() -> {
         give(3, Items.ENDER_PEARL, 16);
         foe(0.5, 101, 5.5, 0.0F);
      }).server(t -> {
         if (t == 10) {
            var e = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl(l, foe, new ItemStack(Items.ENDER_PEARL));
            e.setDeltaMovement(0.0, 0.35, 0.4);
            l.addFreshEntity(e);
         }
      }).until(() -> count(Items.ENDER_PEARL) == 15 && me.getZ() > 8.0);
      new Task("Anti Void", "über einem Loch ohne Boden").at(0.5, -50, 0.5).ticks(60).build(() -> {
         // Der flache Boden der Testwelt muss hier weg, sonst ist es kein Loch
         for (int x = -4; x <= 5; x++) for (int z = -4; z <= 5; z++) for (int y = -64; y <= -58; y++) l.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
      }).client((mc, t) -> {}).never(() -> me.getY() < -66.0).end(() -> true);
      new Task("Boat Fly", "Boot steigt").ticks(60).build(() -> FILL.add(() -> {
         var b = spawn(EntityTypes.OAK_BOAT, 0.5, 101, 0.5);
         LATER.add(() -> me.startRiding(b, true, true));
      })).client((mc, t) -> mc.options.keyJump.setDown(t > 12)).until(() -> me.getY() > 105.0);
      new Task("Elytra Fly", "geradeaus ohne Raketen").at(0.5, 141, 0.5).ticks(70).build(() -> me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA))).client((mc, t) -> {
         forward(mc, false);
         mc.options.keyJump.setDown(t == 6 || t == 7);
      }).value(() -> me.getZ()).until(() -> me.getZ() > 40.0 && me.getY() > 135.0);
      new Task("Strafe", "in der Luft umlenken").ticks(24).client((mc, t) -> {
         mc.options.keySprint.setDown(t < 13);
         mc.options.keyUp.setDown(t < 13);
         mc.options.keyLeft.setDown(t >= 13);
         mc.options.keyJump.setDown(t == 10 || t == 11);
      }).value(() -> me.getX() - 0.5).until(() -> me.getX() - 0.5 > 1.5);
      new Task("Fast Swim", "acht Blöcke schwimmen").at(0.5, 98.5, 0.5).ticks(60).build(() -> {
         for (int x = -3; x <= 3; x++) for (int z = -2; z <= 14; z++) for (int y = 97; y <= 100; y++) put(x, y, z, Blocks.WATER);
      }).client((mc, t) -> forward(mc, false)).value(() -> me.getZ()).until(() -> me.getZ() > 9.0);
      new Task("Target Strafe", "um den Gegner herum").also("Kill Aura").ticks(100).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 3.2, 180.0F);
      }).client((mc, t) -> forward(mc, false)).server(t -> {
         back(0.5, 101, 3.2, t);
         // Zählt, wie weit ich um ihn herumgelaufen bin
         double a = Math.toDegrees(Math.atan2(me.getX() - 0.5, me.getZ() - 3.2)), was = Math.toDegrees(Math.atan2(before.x - 0.5, before.z - 3.2));
         if (t > 5 && side(0.5, 3.2) > 0.8 && side(0.5, 3.2) < 5.0) mark += net.minecraft.util.Mth.wrapDegrees(a - was);
         before = me.position();
      }).value(() -> Math.abs(mark)).until(() -> Math.abs(mark) > 200.0);
      new Task("Reittier-Tempo", "Pferd").ticks(50).build(() -> FILL.add(() -> {
         var h = spawn(EntityTypes.HORSE, 0.5, 101, 0.5);
         h.setTamed(true);
         h.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
         LATER.add(() -> me.startRiding(h, true, true));
      })).client((mc, t) -> forward(mc, false)).value(() -> side(0.5, 0.5)).until(() -> side(0.5, 0.5) > 24.0);
      new Task("Rutschen", "auf Eis nicht rutschen").ticks(50).build(() -> {
         for (int x = -3; x <= 3; x++) for (int z = -3; z <= 18; z++) put(x, 100, z, Blocks.PACKED_ICE);
      }).client((mc, t) -> forward(mc, t < 20)).client((mc, t) -> mc.options.keyUp.setDown(t < 20)).server(t -> {
         if (t == 22) mark = me.getZ();
      }).value(() -> me.getZ() - mark).end(() -> me.getZ() - mark < 1.0);
      new Task("No Push", "Gegner steht in mir").ticks(40).build(() -> foe(3.5, 101, 0.5, 180.0F)).server(t -> {
         if (t == 6) foe.snapTo(0.85, 101, 0.5);
      }).value(() -> side(0.5, 0.5)).end(() -> side(0.5, 0.5) < 0.05);
      new Task("Fast Break", "sechs Blöcke am Stück").look(0, 0).ticks(110).build(() -> {
         give(0, Items.DIAMOND_PICKAXE, 1);
         for (int z = 2; z < 5; z++) for (int x = -1; x <= 1; x++) put(x, 102, z, Blocks.STONE);
      }).client((mc, t) -> mc.options.keyAttack.setDown(t > 3)).until(() -> at(0, 102, 2).isAir() && at(0, 102, 3).isAir() && at(0, 102, 4).isAir());
      new Task("Schutz vor Versehen", "zahmer Hund").look(0, 28).ticks(40).build(() -> {
         give(0, Items.STICK, 1);
         var w = spawn(EntityTypes.WOLF, 0.5, 101, 2.4);
         w.tame(me);
         w.setNoAi(true);
         w.setCustomName(net.minecraft.network.chat.Component.literal("Hund"));
      }).client((mc, t) -> click(mc, t == 12)).never(() -> {
         for (Entity e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.animal.wolf.Wolf w && w.hurtTime > 0) return true;
         return false;
      }).end(() -> entities(net.minecraft.world.entity.animal.wolf.Wolf.class) == 1);
      new Task("Anti AFK", "bewegt sich von selbst").ticks(1400).until(() -> side(0.5, 0.5) > 0.2 || me.getY() > 101.2 || Math.abs(me.getYRot()) > 3.0F);
      new Task("Auto Rakete", "zündet beim Gleiten").at(0.5, 141, 0.5).ticks(80).build(() -> {
         me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
         give(4, Items.FIREWORK_ROCKET, 16);
      }).client((mc, t) -> {
         forward(mc, false);
         mc.options.keyJump.setDown(t == 6 || t == 7);
      }).until(() -> count(Items.FIREWORK_ROCKET) < 16);
      new Task("W-Tap", "zweiter Schlag wieder mit vollem Rückstoß").ticks(60).look(0, 5).at(0.5, 101, -2.0).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 3.5, 180.0F);
         mark = 0;
      }).client((mc, t) -> {
         forward(mc, true);
         click(mc, mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult && mc.player.getAttackStrengthScale(0.5F) >= 1.0F);
      }).server(t -> {
         if (hits(false) >= 1 && me.isSprinting()) mark++;
      }).value(() -> foe.getZ()).until(() -> hits(false) >= 2 && foe.getZ() > 9.0);
      // ---- Scaffold in allen Richtungen
      new Task("Scaffold", "schräg").look(45, 0).build(() -> {
         give(0, Items.COBBLESTONE, 64);
         island(1);
         mark = 0;
      }).client((mc, t) -> {
         forward(mc, false);
         if (t > 0 && Math.abs(methodclient.util.Sight.yaw() - 45.0F) > 2.0F) mark++;
      }).value(() -> mark).until(() -> side(0.5, 0.5) > 7.0 && me.getY() > 100.9).never(() -> mark > 0);
      new Task("Scaffold", "nach rechts").build(() -> {
         give(0, Items.COBBLESTONE, 64);
         island(1);
      }).client((mc, t) -> mc.options.keyRight.setDown(true)).until(() -> me.getX() < -6.5 && me.getY() > 100.9);
      new Task("Scaffold", "sprinten und springen").ticks(140).build(() -> {
         give(0, Items.COBBLESTONE, 64);
         island(1);
      }).client((mc, t) -> {
         forward(mc, true);
         mc.options.keyJump.setDown(true);
      }).until(() -> me.getZ() > 12.0 && me.getY() > 100.9);
      new Task("Scaffold", "Turm").ticks(140).build(() -> give(0, Items.COBBLESTONE, 64)).client((mc, t) -> mc.options.keyJump.setDown(true)).until(() -> me.getY() > 106.5);
      new Task("Scaffold", "danach wieder nach vorne schauen").ticks(70).build(() -> {
         give(0, Items.COBBLESTONE, 64);
         island(1);
      }).client((mc, t) -> {
         mc.options.keyUp.setDown(t < 40);
         if (t == 45) for (Module m : Modules.ALL) if (m.name.equals("Scaffold")) m.set(false, false);
      }).end(() -> me.getZ() > 4.0 && me.getY() > 100.9 && Math.abs(net.minecraft.util.Mth.wrapDegrees(me.getYRot())) < 3.0F && Math.abs(me.getXRot()) < 3.0F);
      // ---- Schneller benutzen
      new Task("Fast Place", "Block halten").look(0, 60).ticks(30).build(() -> give(0, Items.COBBLESTONE, 64)).client((mc, t) -> {
         mc.options.keyUse.setDown(t > 3);
         mc.player.setYRot(t * 11.0F);
      }).value(() -> tick).until(() -> count(Items.COBBLESTONE) <= 61);
      new Task("Fast Throw", "Schneebälle").look(0, -20).ticks(30).build(() -> give(0, Items.SNOWBALL, 16)).client((mc, t) -> mc.options.keyUse.setDown(t > 3)).value(() -> 16 - count(Items.SNOWBALL)).end(() -> count(Items.SNOWBALL) < 6);
      new Task("Fast XP", "Flaschen").look(0, 60).ticks(30).build(() -> give(0, Items.EXPERIENCE_BOTTLE, 64)).client((mc, t) -> mc.options.keyUse.setDown(t > 3)).value(() -> 64 - count(Items.EXPERIENCE_BOTTLE)).end(() -> count(Items.EXPERIENCE_BOTTLE) < 52);
      new Task("Fast Use", "Eier").look(0, -20).ticks(30).build(() -> give(0, Items.EGG, 16)).client((mc, t) -> mc.options.keyUse.setDown(t > 3)).value(() -> 16 - count(Items.EGG)).end(() -> count(Items.EGG) < 6);
      new Task("Fast Crystal", "Crystals halten").look(0, 60).ticks(30).build(() -> {
         give(0, Items.END_CRYSTAL, 64);
         for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) put(x, 100, z, Blocks.OBSIDIAN);
      }).client((mc, t) -> {
         mc.options.keyUse.setDown(t > 3);
         mc.player.setYRot(t * 14.0F);
      }).value(() -> tick).until(() -> count(Items.END_CRYSTAL) <= 62);
      new Task("Shield Drain", "Schild beim Fallen leer schlagen").at(0.5, 113, 0.8).look(0, 70).ticks(90).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         give(1, Items.MACE, 1);
         give(2, Items.NETHERITE_AXE, 1);
         foe(0.5, 101, 3.0, 180.0F);
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
      }).server(t -> {
         if (t % 5 == 0 && !foe.isUsingItem()) foe.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
      }).client((mc, t) -> {
         // Die Module lesen den Blick ganz am Anfang vom nächsten Tick, da stehe ich noch genau hier
         aim(mc, 0.5, 102.2, 3.0);
      }).value(() -> foe.getOffhandItem().getDamageValue()).end(() -> foe.getOffhandItem().isEmpty() || foe.getOffhandItem().getDamageValue() > 10);
      new Task("Crystal-Timing", "zweiter Crystal gleich nach dem ersten").ticks(60).look(0, 22).build(() -> {
         firm();
         spawn(EntityTypes.END_CRYSTAL, 0.5, 101, 3.5);
      }).server(t -> {
         if (t == 23) spawn(EntityTypes.END_CRYSTAL, 0.5, 101, 3.5);
         if (t == 58) loose();
      }).client((mc, t) -> click(mc, t == 20 || t == 25)).value(() -> hits(true)).until(() -> foe.hurts.stream().filter(h -> h.blast() && (h.pop() || h.dead() || h.before() - h.after() > 3.0F)).count() >= 2);
      new Task("Crystal-Timing", "Crystal gleich nach dem Schwert").ticks(60).look(0, 0).build(() -> {
         firm();
         foe.snapTo(0.5, 101, 3.2, 180.0F, 0.0F);
         put(0, 100, 3, Blocks.STONE);
         put(2, 100, 2, Blocks.OBSIDIAN);
         spawn(EntityTypes.END_CRYSTAL, 2.5, 101, 2.5);
      }).server(t -> {
         if (t == 58) loose();
      }).client((mc, t) -> {
         if (t < 22) aim(mc, 0.5, 102.2, 3.2);
         else aim(mc, 2.5, 101.6, 2.5);
         click(mc, t == 20 || t == 24);
      }).value(() -> foe.hurts.stream().filter(Dummy.Hurt::blast).mapToDouble(h -> h.before() - h.after()).max().orElse(0.0)).end(() -> foe.hurts.stream().anyMatch(h -> h.blast() && h.before() - h.after() > 13.5F));
      // Schlägt ein Modul von allein auf Crystals, muss trotzdem jeder voll zählen
      for (String who : new String[]{"Crystal Aura", "Crystal Makro"}) {
         Task q = new Task(who, "mit Crystal-Timing, dazu mein Schwert").also("Crystal-Timing").ticks(200).look(0, 29).build(() -> {
            firm();
            give(0, Items.NETHERITE_SWORD, 1);
            give(1, Items.END_CRYSTAL, 64);
            give(2, Items.OBSIDIAN, 64);
            foe.snapTo(0.5, 101, 4.9, 180.0F, 0.0F);
            // Auf Stein lohnt sich für die Aura hier keine Stelle: Sie bekäme selbst zu viel ab
            if (who.equals("Crystal Aura")) for (int x = -6; x <= 6; x++) for (int z = -3; z <= 9; z++) put(x, 100, z, Blocks.OBSIDIAN);
         }).server(t -> {
            // Sonst ist er nach drei Crystals tot, und meins genauso
            foe.setHealth(20.0F);
            me.setHealth(20.0F);
            foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            if (t % 45 == 20) foe.hurtServer(l, l.damageSources().playerAttack(me), 17.0F);
            if (t == 198) loose();
         });
         if (who.equals("Crystal Aura")) q.set("Aktiv", 1);
         else q.key(8, 190);
         // cool: So lange war er beim Treffer noch geschützt, über 10 zählt nur der Rest.
         // Ab 19 kam der Schlag hier vom Server im selben Moment, das konnte der Client noch nicht wissen
         q.value(() -> foe.hurts.stream().filter(h -> h.blast() && h.cool() > 10 && h.cool() < 19).count())
            .end(() -> foe.hurts.stream().filter(h -> h.blast() && h.cool() <= 10).count() >= 4 && foe.hurts.stream().noneMatch(h -> h.blast() && h.cool() > 10 && h.cool() < 19));
      }

      new Task("Gegner-Karte", "Heiltränke sind keine Lüge").ticks(260).look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 3.0, 180.0F);
         foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
         for (EquipmentSlot e : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) foe.setItemSlot(e, ItemStack.EMPTY);
         off = new double[2];
      }).server(t -> {
         // Schlag und Trank im Wechsel, sonst ist er tot
         if (t % 40 == 30) {
            ItemStack potion = new ItemStack(Items.SPLASH_POTION);
            potion.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS, new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.STRONG_HEALING));
            var x = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion(l, 0.5, 103.6, 3.9, potion);
            x.setDeltaMovement(0.0, -0.5, 0.0);
            l.addFreshEntity(x);
         }
         if (t > 20) {
            double d = life(t);
            off[0] = Math.max(off[0], d);
            off[1] += d / 239.0;
         }
      }).client((mc, t) -> {
         if (t == 1) lied = methodclient.util.Life.score().split(" ")[0];
         click(mc, t % 40 == 12);
      }).value(() -> off[1]).end(() -> off[1] < 0.8 && lied.equals(methodclient.util.Life.score().split(" ")[0]));

      // So machen es Kits und Übungs-Bots nach jeder Runde: von fast tot auf einen Schlag voll
      new Task("Gegner-Karte", "Befehl heilt ihn ganz").ticks(260).look(0, 5).build(() -> {
         give(0, Items.NETHERITE_SWORD, 1);
         foe(0.5, 101, 3.0, 180.0F);
         foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
         for (EquipmentSlot e : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) foe.setItemSlot(e, ItemStack.EMPTY);
         off = new double[2];
      }).server(t -> {
         if (t % 40 == 30) foe.setHealth(foe.getMaxHealth());
         if (t > 20) {
            double d = life(t);
            off[0] = Math.max(off[0], d);
            off[1] += d / 239.0;
         }
      }).client((mc, t) -> {
         // In den Prüfungen davor wurde er ständig von Hand geheilt. Das sieht für den Client nach einem Server aus, der lügt
         if (t == 0) methodclient.util.Life.clear();
         click(mc, t % 40 == 12);
      }).value(() -> off[1]).end(() -> off[1] < 0.8);

      String[] lies = {"Server würfelt das Leben", "Server sagt immer 20", "Server lügt manchmal"};
      for (int k = 1; k <= 3; k++) {
         final int how = k;
         new Task("Gegner-Karte", lies[k - 1]).ticks(260).look(0, 5).build(() -> {
            give(0, Items.NETHERITE_SWORD, 1);
            Liar.install(me);
            foe(0.5, 101, 3.0, 180.0F);
            Liar.about(foe, how);
            foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
            foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            foe.getFoodData().setSaturation(20.0F);
            Bench.armor(me, 4);
            me.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(1.0);
            foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(1.0);
            off = new double[2];
         }).server(t -> {
            // Ab und zu etwas Größeres als mein Schwert
            if (t == 60 || t == 150) l.explode(null, 3.2, 101.0, 3.0, 6.0F, false, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            if (t > 20) {
               double d = life(t);
               off[0] = Math.max(off[0], d);
               off[1] += d / 239.0;
            }
            if (t == 258) {
               Liar.mode = 0;
               loose();
            }
         }).client((mc, t) -> click(mc, t > 10 && t % 14 == 0)).value(() -> off[1])
            // Lügt er nur manchmal, schwankt es von Lauf zu Lauf zwischen 0,9 und 1,6
            .end(() -> off[1] < (how == 3 ? 1.8 : 1.5));
      }
      // ---- Nur Spieler, die ich wirklich sehe. Axt, damit kein Rundumschlag den Falschen trifft
      new Task("Kill Aura", "Unsichtbarer näher als der echte Gegner").look(0, 5).set("Sichtfeld", 360.0).build(() -> {
         give(0, Items.NETHERITE_AXE, 1);
         foe(0.5, 101, 2.9, 180.0F);
         fake(1.6, 101, 1.6, true);
      }).server(t -> both(1.6, 1.6, 0.5, 2.9, t)).end(() -> hits(false) >= 2 && fake.hurts.isEmpty());
      new Task("Kill Aura", "Fake-Spieler hinter mir, nie im Bild").look(0, 5).set("Sichtfeld", 360.0).build(() -> {
         give(0, Items.NETHERITE_AXE, 1);
         foe(0.5, 101, 2.9, 180.0F);
         fake(0.5, 101, -1.2, false);
      }).server(t -> both(0.5, -1.2, 0.5, 2.9, t)).end(() -> hits(false) >= 2 && fake.hurts.isEmpty());
      new Task("Kill Aura", "Gegner erst gesehen, dann hinter mir").look(0, 5).ticks(50).set("Sichtfeld", 360.0).build(() -> {
         give(0, Items.STICK, 1);
         give(1, Items.NETHERITE_AXE, 1);
         foe(0.5, 101, 2.9, 180.0F);
      }).client((mc, t) -> {
         if (t == 8) mc.player.setYRot(180.0F);
         if (t == 10) mc.player.getInventory().setSelectedSlot(1);
      }).server(t -> back(0.5, 101, 2.9, t)).until(() -> hits(false) >= 1);
      new Task("Kill Aura", "nur ein Spieler hinter einer Wand").look(0, 5).set("Sichtfeld", 360.0).set("Durch Wände", true).build(() -> {
         give(0, Items.NETHERITE_AXE, 1);
         for (int x = -3; x <= 3; x++) for (int y = 101; y <= 104; y++) put(x, y, 2, Blocks.STONE);
         foe(0.5, 101, 3.4, 180.0F);
      }).server(t -> back(0.5, 101, 3.4, t)).end(() -> foe.hurts.isEmpty());
      new Task("Auto Web", "Fake-Spieler hinter mir, nie im Bild").look(0, 5).build(() -> {
         give(3, Items.COBWEB, 16);
         foe(0.5, 101, 3.5, 180.0F);
         fake(0.5, 101, -1.5, false);
      }).end(() -> at(0, 101, 3).is(Blocks.COBWEB) && !at(0, 101, -2).is(Blocks.COBWEB));
      // ---- Wie viele Totems hat er noch?
      new Task("Gegner-Leiste", "eigene Welt: 1 in der Hand, 6 im Inventar, 2 geplatzt").build(() -> stock(6)).server(t -> pops(t, 10, 22)).until(() -> left("5", false));
      new Task("Gegner-Leiste", "fremder Server: 2 gezeigt, 1 geplatzt").build(() -> {
         stock(6);
         foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
      }).server(t -> pops(t, 14)).until(() -> left("1+", true));
      new Task("Gegner-Leiste", "fremder Server: legt nach dem Pop eins nach").build(() -> stock(6)).server(t -> {
         pops(t, 14);
         if (t == 16) foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
      }).ticks(40).end(() -> left("1+", true));
      new Task("Gegner-Leiste", "fremder Server: beide bekommen dasselbe Kit, 2 geplatzt").ticks(60).build(() -> {
         stock(0);
         foe.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      }).server(t -> {
         kits(t, 8, true);
         pops(t, 30, 44);
      }).end(() -> left("≈6", true));
      new Task("Gegner-Leiste", "fremder Server: er hat ein anderes Kit").ticks(60).build(() -> {
         stock(0);
         foe.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      }).server(t -> {
         kits(t, 8, false);
         pops(t, 30);
         if (t == 32) foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
      }).end(() -> left("1+", true));
      new Task("Gegner-Leiste", "fremder Server: hebt 2 auf, wirft eins weg").ticks(70).build(() -> stock(0)).server(t -> {
         if (t == 5) {
            var i = new net.minecraft.world.entity.item.ItemEntity(l, foe.getX(), foe.getY(), foe.getZ(), new ItemStack(Items.TOTEM_OF_UNDYING, 2));
            i.setNoPickUpDelay();
            l.addFreshEntity(i);
         }
         if (t == 30) {
            for (int i = 0; i < 36; i++) if (foe.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) {
               l.addFreshEntity(foe.createItemStackToDrop(foe.getInventory().removeItem(i, 1), false, true));
               break;
            }
         }
      }).end(() -> left("2+", true));
      new Task("Gegner-Leiste", "fremder Server: nie ein Totem gesehen").ticks(30).build(() -> {
         stock(6);
         foe.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      }).end(() -> left("?", true));
   }

   /** Ein Gegner mit einem Totem in der Nebenhand und so vielen im Inventar, wo sie auf Servern niemand sieht. */
   static void stock(int n) {
      foe(0.5, 101, 5.0, 180.0F);
      foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
      for (int i = 0; i < n; i++) foe.getInventory().setItem(10 + i, new ItemStack(Items.TOTEM_OF_UNDYING));
   }

   /** In diesen Ticks platzt ihm ein Totem. Liegt keins in der Hand, holt er sich vorher eins aus dem Inventar. */
   static void pops(int t, int... when) {
      for (int w : when) {
         if (t == w - 4 && !foe.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            for (int i = 0; i < 36; i++) if (foe.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) {
               foe.setItemSlot(EquipmentSlot.OFFHAND, foe.getInventory().removeItem(i, 1));
               break;
            }
         }
         if (t == w) {
            foe.setAbsorptionAmount(0.0F);
            foe.hurtServer(l, l.damageSources().magic(), 1000.0F);
         }
      }
   }

   /** Bei Tick 10 gibt der Server uns beiden ein Kit mit so vielen Totems. same: Seins ist dasselbe wie meins. */
   static void kits(int t, int n, boolean same) {
      if (t != 10) return;
      for (ServerPlayer p : new ServerPlayer[]{me, foe}) {
         p.getInventory().clearContent();
         Bench.armor(p, p == me || same ? 4 : 2);
         p.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
         p.getInventory().setItem(1, new ItemStack(Items.OBSIDIAN, 64));
         p.getInventory().setItem(2, new ItemStack(Items.END_CRYSTAL, 64));
         p.getInventory().setItem(3, new ItemStack(Items.GOLDEN_APPLE, 64));
         p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         for (int i = 1; i < n; i++) p.getInventory().setItem(10 + i, new ItemStack(Items.TOTEM_OF_UNDYING));
      }
   }

   /** Steht in der Leiste genau das? blind: wie auf einem fremden Server, wo mein Rechner sein Inventar nicht kennt. */
   private static boolean left(String want, boolean blind) {
      methodclient.util.Totems.blind = blind;
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || !(mc.level.getEntity(foe.getId()) instanceof Player p)) return false;
      told = methodclient.util.Totems.left(p);
      return told.equals(want);
   }

   private static void firm() {
      give(0, Items.NETHERITE_SWORD, 1);
      put(0, 100, 3, Blocks.OBSIDIAN);
      foe(0.5, 101, 5.4, 180.0F);
      Bench.armor(me, 4);
      // Sonst fliegen beide schon beim ersten weg
      for (ServerPlayer p : new ServerPlayer[]{me, foe}) p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(1.0);
   }

   private static void loose() {
      me.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(0.0);
   }

   /** Meldet mir ein falsches Leben vom Gegner. */
   @SuppressWarnings({"unchecked", "rawtypes"})
   static void lie(float hp) {
      var all = foe.getEntityData().getNonDefaultValues();
      if (all == null) return;
      for (var v : all) {
         if (v.value() instanceof Float f && Math.abs(f - foe.getHealth()) < 0.001F) {
            me.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket(foe.getId(), List.of(new net.minecraft.network.syncher.SynchedEntityData.DataValue(v.id(), v.serializer(), hp))));
            return;
         }
      }
   }

   /** So weit liegt das angezeigte Leben neben dem echten. */
   private static double life(int t) {
      Minecraft mc = Minecraft.getInstance();
      if (foe == null || mc.level == null || !(mc.level.getEntity(foe.getId()) instanceof net.minecraft.world.entity.LivingEntity e)) return 99.0;
      double shown = methodclient.util.Life.of(e), real = foe.getHealth() + foe.getAbsorptionAmount();
      if (t % 10 == 0) System.out.println(String.format(Locale.ROOT, "[BENCH] LEBEN %d echt %.1f gemeldet %.1f gezeigt %.1f %s", t, real, e.getHealth(), shown, (methodclient.util.Life.counted(e) ? "gerechnet " : "vom Server ") + methodclient.util.Life.score()));
      return Math.abs(shown - real);
   }

   /** Ein einzelner Linksklick. */
   static void click(Minecraft mc, boolean on) {
      mc.options.keyAttack.setDown(on);
      if (on) {
         net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyAttack.saveString()));
      }
   }

   static void list(String module, String setting, String id) {
      for (Module m : Modules.ALL) if (m.name.equals(module)) for (Setting q : m.settings) if (q instanceof Setting.Listing x && q.name.equals(setting)) x.ids.add(id);
   }

   static void say(String cmd) {
      s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd);
   }

   /** Nur eine kleine Insel, drumherum geht es tief runter. */
   private static void island(int r) {
      for (int x = -Land.R; x <= Land.R; x++) for (int z = -Land.R; z <= Land.R; z++) if (Math.abs(x) > r || Math.abs(z) > r) for (int y = Land.LOW + 1; y <= 100; y++) put(x, y, z, Blocks.AIR);
   }

   static void hole(int x, int z) {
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
      if (java.util.Arrays.stream(System.getProperty("bench.modul", "").split(",")).noneMatch(x -> (q.module + ": " + q.what).contains(x.replace('_', ' ')))) {
         // Nur bestimmte Module oder Prüfungen, zum Beispiel -Dbench.modul=Placer,Air_Place oder -Dbench.modul=Scaffold:_schräg
         return;
      }

      Module m = Modules.ALL.stream().filter(x -> x.name.equals(q.module)).findFirst().orElse(null);
      if (m == null) {
         System.out.println("[BENCH] MODUL " + id + "|" + q.module + "|" + q.what + "|GIBT ES NICHT|0|0|");
         return;
      }

      int bare = run(c, w, q, m, false);
      double first = worth;

      // Was vom Zufall abhängt, lieber öfter: -Dbench.mal=20
      int often = Integer.getInteger("bench.mal", 1), with = -1;
      List<Integer> good = new java.util.ArrayList<>();

      for (int k = 0; k < often; k++) {
         with = run(c, w, q, m, true);
         if (with >= 0) good.add(with);
      }

      if (often > 1) System.out.println(String.format(Locale.ROOT, "[BENCH] MODUL %d %s: %d von %d, im Schnitt %.0f Ticks | %s", id, q.module, good.size(), often, good.stream().mapToInt(x -> x).average().orElse(0.0), q.what));
      String more = q.value == null ? "" : String.format(Locale.ROOT, " Wert %.2f statt %.2f", worth, first);
      if (q.module.equals("Gegner-Leiste")) more += " gezeigt " + told;
      if (q.module.equals("Litematica Placer")) more += " falsch " + told;
      if (foe != null) more += " Treffer " + foe.hurts.stream().map(h -> (h.blast() ? "C" : "S") + String.format(Locale.ROOT, "%.1f:%.1f>%.1f~%d@%d %s", h.raw(), h.before(), h.after(), h.cool(), h.tick(), h.with())).toList();
      System.out.println(String.format(Locale.ROOT, "[BENCH] MODUL %d|%s|%s|%s|%d|%d|%s", id, q.module, q.what, with < 0 ? "GEHT NICHT" : bare >= 0 ? "geht auch ohne" : "ok", with, bare, String.format(Locale.ROOT, "ich %.2f %.2f %.2f Blick %.0f %.0f Hand %s%s", me.getX(), me.getY(), me.getZ(), me.getYRot(), me.getXRot(), me.getMainHandItem().getItem(), more)));
   }

   /** Nach wie vielen Ticks es geschafft war, unter 0: gar nicht. */
   private static int run(ClientGameTestContext c, TestSingleplayerContext w, Task q, Module m, boolean on) throws Exception {
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         if (foe != null) foe.leave();
         if (fake != null) fake.leave();
         foe = null;
         fake = null;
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
         // Was aus der Kiste vom letzten Durchgang gefallen ist, zählte sonst mit
         for (Entity e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
         me.getInventory().clearContent();
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         FILL.clear();
         LATER.clear();
         me.stopRiding();
         q.build.run();
         if (Boolean.getBoolean("bench.mace")) give(0, Items.MACE, 1);
         if (Boolean.getBoolean("bench.elytra")) me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
         Land.apply(l);
         FILL.forEach(Runnable::run);
         me.hurtTime = 0;
         me.connection.teleport(new PositionMoveRotation(q.at, Vec3.ZERO, q.yaw, q.pitch), Set.of());
         me.fallDistance = 0.0;
      });
      c.runOnClient(mc -> {
         mc.gui.setScreen(null);
         // Vom letzten Durchgang kann das Bild noch vom Kopf getrennt sein
         methodclient.util.Sight.drop();
         methodclient.util.Rot.stop();
         mc.player.setYRot(q.yaw);
         mc.player.setXRot(q.pitch);
         mc.player.getInventory().setSelectedSlot(0);
         free(mc);
         ((methodclient.mixin.InteractionManagerAccessor)mc.gameMode).method$setBreakCooldown(0);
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
      if (q.at.y > 0.0 && q.at.y < 102.0) c.waitTicks(4);
      w.getServer().runOnServer(x -> LATER.forEach(Runnable::run));
      c.runOnClient(mc -> {
         also(q, true);
         m.set(on, false);
      });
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
         c.runOnClient(mc -> {
            q.client.accept(mc, now);
            if (on) trace(q, now);
         });
         w.getServer().runOnServer(x -> {
            tick = now;
            q.server.accept(now);
            if (on) flying(now);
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
      w.getServer().runOnServer(x -> worth = q.value == null ? 0.0 : q.value.getAsDouble());
      c.runOnClient(mc -> {
         m.set(false, false);
         also(q, false);
         free(mc);
         mc.gui.setScreen(null);
      });
      c.waitTicks(3);
      return done;
   }

   private static void also(Task q, boolean on) {
      for (Module x : Modules.ALL) if (q.also.contains(x.name)) x.set(on, false);
   }

   /** Schreibt mit -Dbench.modlog=true auch mit, wo auf dem Server gerade etwas fliegt. */
   private static void flying(int t) {
      if (Boolean.getBoolean("bench.modlog")) {
         for (Entity e : l.getAllEntities()) {
            if (e instanceof Projectile p) {
               System.out.println(String.format(Locale.ROOT, "[BENCH] FLUG t%d %s %d von %s %.3f %.3f %.3f Tempo %.4f %.4f %.4f alt %d", t, e.getType().toShortString(), e.getId(), p.getOwner() == null ? "?" : p.getOwner().getName().getString(), e.getX(), e.getY(), e.getZ(), e.getDeltaMovement().x, e.getDeltaMovement().y, e.getDeltaMovement().z, e.tickCount));
            }
         }
      }
   }

   /** Schreibt mit -Dbench.modlog=true jeden Tick mit, wie es im Spiel aussieht. */
   private static void trace(Task q, int t) {
      if (Boolean.getBoolean("bench.modlog")) {
         Minecraft mc = Minecraft.getInstance();
         System.out.println(String.format(Locale.ROOT, "[BENCH] MODSPUR %s t%d ich %.2f %.2f %.2f Blick %.1f %.1f %s Hand %s benutzt %s Ziel %s", q.module, t, mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYRot(), mc.player.getXRot(),
            mc.player.onGround() ? "Boden" : "Luft", mc.player.getMainHandItem().getItem(), mc.player.isUsingItem(), mc.hitResult == null ? "nichts" : mc.hitResult.getType())
            + (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b ? " " + b.getBlockPos().toShortString() : "") + " Abbau-Pause " + ((methodclient.mixin.InteractionManagerAccessor)mc.gameMode).method$breakCooldown()
            + (mc.gui.screen() == null ? "" : " Fenster " + mc.gui.screen().getClass().getSimpleName()) + String.format(Locale.ROOT, " Bild %.1f %.1f %s", methodclient.util.Sight.yaw(), methodclient.util.Sight.pitch(), methodclient.util.Sight.split() ? "getrennt" : "zusammen") + " Nutzen " + mc.options.keyUse.isDown() + " Pause " + ((methodclient.mixin.MinecraftClientAccessor)mc).method$useCooldown());
      }
   }

   static void free(Minecraft mc) {
      for (var k : new net.minecraft.client.KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump, mc.options.keyShift, mc.options.keySprint, mc.options.keyUse, mc.options.keyAttack}) k.setDown(false);
   }

   static void set(Module m, String name, Object v) {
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
