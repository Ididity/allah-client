package methodbench;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.util.Compat;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.ObjIntConsumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Alles, was man nur sieht: je ein Bild ohne und mit dem Modul. Sind beide gleich, tut es nichts. */
final class Look {
   private static final List<Pic> ALL = new ArrayList<>();

   private Look() {
   }

   private static final class Pic {
      final String module, what;
      Runnable world = () -> {};
      IntConsumer server = t -> {};
      ObjIntConsumer<Minecraft> act = (mc, t) -> {};
      final List<Object[]> sets = new ArrayList<>();
      int ticks = 20;
      int key;
      float yaw, pitch = 8.0F;
      Vec3 at = new Vec3(0.5, 101.0, 0.5);
      boolean third, inventory, night;

      Pic(String module, String what) {
         this.module = module;
         this.what = what;
         ALL.add(this);
      }

      Pic world(Runnable r) {
         this.world = r;
         return this;
      }

      Pic server(IntConsumer r) {
         this.server = r;
         return this;
      }

      Pic act(ObjIntConsumer<Minecraft> r) {
         this.act = r;
         return this;
      }

      Pic set(String name, Object v) {
         this.sets.add(new Object[]{name, v});
         return this;
      }

      Pic ticks(int n) {
         this.ticks = n;
         return this;
      }

      Pic key(int k) {
         this.key = k;
         return this;
      }

      Pic look(double yaw, double pitch) {
         this.yaw = (float)yaw;
         this.pitch = (float)pitch;
         return this;
      }

      Pic at(double x, double y, double z) {
         this.at = new Vec3(x, y, z);
         return this;
      }

      Pic third() {
         this.third = true;
         return this;
      }

      Pic night() {
         this.night = true;
         return this;
      }

      Pic inventory() {
         this.inventory = true;
         return this;
      }
   }

   private static void rich() {
      Mods.give(0, Items.NETHERITE_SWORD, 1);
      Mods.foe(0.5, 101, 3.2, 180.0F);
      Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
   }

   /** Er zeigt nacheinander, was er dabei hat, und bekommt ab und zu einen Schlag. */
   private static void brawl(Minecraft mc, int t) {
      net.minecraft.world.item.Item[] all = {Items.END_CRYSTAL, Items.OBSIDIAN, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.COBWEB, Items.EXPERIENCE_BOTTLE, Items.NETHERITE_SWORD};
      int[] many = {51, 64, 16, 63, 64, 64, 1};
      int i = Math.min(all.length - 1, t / 5);
      Mods.s.execute(() -> Mods.foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(all[i], many[i])));
      Mods.click(mc, t == 14 || t == 30 || t == 44);
   }

   private static void enemy() {
      Mods.foe(2.5, 101, 6.5, 160.0F);
   }

   private static void wall() {
      for (int x = -8; x <= 8; x++) for (int y = 101; y <= 106; y++) Mods.put(x, y, 8, Blocks.STONE);
   }

   private static void still(Entity e) {
      if (e instanceof Mob m) {
         m.setNoAi(true);
         m.setPersistenceRequired();
      }

      e.setSilent(true);
   }

   static {
      new Pic("Hole ESP", "Loch aus Obsidian und eins aus Bedrock").look(0, 28).world(() -> {
         Mods.hole(2, 6);
         Mods.hole(-2, 6);
         for (int[] p : new int[][]{{-2, 99, 6}, {-1, 100, 6}, {-3, 100, 6}, {-2, 100, 7}, {-2, 100, 5}}) Mods.put(p[0], p[1], p[2], Blocks.BEDROCK);
      });
      new Pic("Schwachstellen", "er steht im Loch").look(0, 28).world(() -> {
         Mods.hole(0, 5);
         Mods.foe(0.5, 100, 5.5, 180.0F);
      });
      new Pic("Schadens-Vorschau", "Fall mit Streitkolben").at(0.5, 112, 0.5).look(0, 60).ticks(9).world(() -> {
         Mods.give(0, Items.MACE, 1);
         Mods.foe(0.5, 101, 4.5, 180.0F);
      });
      new Pic("Freecam", "nach vorne fliegen").world(Look::enemy).act((mc, t) -> mc.options.keyUp.setDown(t > 2));
      new Pic("Anti Vanish", "unsichtbarer Spieler").world(() -> {
         enemy();
         for (EquipmentSlot e : EquipmentSlot.values()) if (Mods.foe.getItemBySlot(e) != ItemStack.EMPTY) Mods.foe.setItemSlot(e, ItemStack.EMPTY);
         Mods.foe.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 2000, 0, false, false));
      });
      new Pic("Block ESP", "Diamanterz hinter der Wand").ticks(60).world(() -> {
         wall();
         for (int x = -3; x <= 3; x += 2) Mods.put(x, 102, 11, Blocks.DIAMOND_ORE);
      });
      new Pic("Breadcrumbs", "Weg hinter mir").ticks(30).act((mc, t) -> {
         mc.options.keyUp.setDown(t < 18);
         if (t >= 20) {
            mc.player.setYRot(180.0F);
            mc.player.setXRot(25.0F);
         }
      });
      new Pic("Crosshair", "Fadenkreuz");
      new Pic("Schadens-Zahlen", "nach einem Schlag").ticks(16).world(() -> {
         Mods.give(0, Items.NETHERITE_SWORD, 1);
         Mods.foe(0.5, 101, 3.0, 180.0F);
      }).act((mc, t) -> Mods.click(mc, t == 12));
      new Pic("ESP", "Spieler, Mob und Item hinter der Wand").world(() -> {
         wall();
         Mods.foe(2.5, 101, 11.5, 160.0F);
         still(Mods.spawn(EntityTypes.ZOMBIE, -2.5, 101, 11.5));
      });
      new Pic("Fullbright", "nachts").night().world(Look::enemy);
      new Pic("Geschoss-Vorhersage", "Perle im Flug").ticks(14).world(Look::enemy).server(t -> {
         if (t == 9) {
            var e = new ThrownEnderpearl(Mods.l, Mods.foe, new ItemStack(Items.ENDER_PEARL));
            e.setPos(4.5, 102.5, 8.5);
            e.setDeltaMovement(-0.5, 0.3, 0.0);
            Mods.l.addFreshEntity(e);
         }
      });
      new Pic("Licht-Anzeige", "nachts dunkel").look(0, 30).ticks(40).night();
      new Pic("Logout-Orte", "er geht vom Server").ticks(24).world(Look::enemy).server(t -> {
         if (t == 12) Mods.foe.leave();
      });
      new Pic("Nametags", "Schild über ihm").world(Look::enemy);
      new Pic("No Render", "Feuer und Kürbis").world(() -> {
         Mods.me.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
         Mods.LATER.add(() -> Mods.me.igniteForSeconds(30.0F));
      });
      new Pic("Mobs ausblenden", "Schwein").world(() -> {
         Mods.list("Mobs ausblenden", "Welche Mobs ausblenden (leer = keine)", "minecraft:pig");
         still(Mods.spawn(EntityTypes.PIG, 1.5, 101, 5.5));
      });
      new Pic("Health Indicator", "nach einem Schlag").ticks(18).world(() -> {
         Mods.give(0, Items.NETHERITE_SWORD, 1);
         Mods.foe(0.5, 101, 3.0, 180.0F);
      }).act((mc, t) -> Mods.click(mc, t == 12));
      new Pic("Pop Counter", "sein Totem platzt").ticks(30).world(() -> {
         enemy();
         Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
      }).server(t -> {
         if (t == 12) Mods.foe.hurtServer(Mods.l, Mods.l.damageSources().generic(), 500.0F);
      });
      new Pic("Spawner ESP", "Spawner hinter der Wand").ticks(40).world(() -> {
         wall();
         Mods.put(0, 101, 11, Blocks.SPAWNER);
         Mods.FILL.add(() -> Mods.say("data merge block 0 101 11 {SpawnData:{entity:{id:\"minecraft:zombie\"}},Delay:400}"));
      });
      new Pic("Storage ESP", "Kisten hinter der Wand").ticks(40).world(() -> {
         wall();
         Mods.put(-2, 101, 11, Blocks.CHEST);
         Mods.put(0, 101, 11, Blocks.BARREL);
         Mods.put(2, 101, 11, Blocks.ENDER_CHEST);
      });
      new Pic("Tracers", "Linie zu ihm").world(Look::enemy);
      new Pic("Trajectories", "Perle in der Hand").look(20, -10).world(() -> Mods.give(0, Items.ENDER_PEARL, 16));
      new Pic("Wegpunkte", "Punkt gesetzt").ticks(30).act((mc, t) -> {
         if (t == 4) for (Setting x : module("Wegpunkte").settings) if (x instanceof Setting.Action a && x.name.equals("Punkt")) a.run.run();
         mc.options.keyDown.setDown(t > 5);
      });
      new Pic("X-Ray", "Erz hinter Stein").ticks(60).world(() -> {
         wall();
         for (int x = -3; x <= 3; x += 2) Mods.put(x, 102, 11, Blocks.DIAMOND_ORE);
      });
      new Pic("Zoom", "Taste gehalten").key(67).world(Look::enemy);
      new Pic("Block-Auswahl", "Blick auf einen Block").look(0, 50);
      new Pic("Kamera", "3. Person mit Wand im Rücken").third().world(() -> {
         for (int x = -3; x <= 3; x++) for (int y = 101; y <= 105; y++) Mods.put(x, y, -1, Blocks.STONE);
      });
      new Pic("Wüstenhimmel", "Blick nach oben").look(0, -20);
      new Pic("Treffer-Effekte", "nach einem Schlag").ticks(15).world(() -> {
         Mods.give(0, Items.NETHERITE_SWORD, 1);
         Mods.foe(0.5, 101, 3.0, 180.0F);
      }).act((mc, t) -> Mods.click(mc, t == 12));
      new Pic("Schmuck", "um meine Figur").third();
      new Pic("Sprung-Ringe", "nach dem Absprung").third().look(0, 30).ticks(16).act((mc, t) -> mc.options.keyJump.setDown(t == 8 || t == 9));
      new Pic("Reichweiten-Kreise", "er und ich").look(0, 30).world(Look::enemy);
      new Pic("Tageszeit", "feste Uhrzeit").look(-90, -10).set("Art", 0);
      new Pic("Item-Beschreibung", "Schwert im Inventar").inventory().world(() -> {
         Mods.give(0, Items.NETHERITE_SWORD, 1);
         Mods.me.getInventory().getItem(0).set(DataComponents.DAMAGE, 500);
      });
      new Pic("Spur", "im Laufen").third().ticks(16).act((mc, t) -> mc.options.keyLeft.setDown(t > 3));
      new Pic("Hand-Ansicht", "doppelt so groß").set("Größe", 200.0).world(() -> Mods.give(0, Items.NETHERITE_SWORD, 1));
      new Pic("Wetter", "Regen bei klarem Himmel").look(0, -10).set("Wetter", 1).ticks(60);
      new Pic("Tap Anzeige", "nur an, ohne Tap").world(Look::enemy);
      new Pic("X-Ray", "Erz hinter Stein, viel Zeit").ticks(300).world(() -> {
         wall();
         for (int x = -3; x <= 3; x += 2) Mods.put(x, 102, 11, Blocks.DIAMOND_ORE);
         Mods.put(-2, 103, 6, Blocks.DIAMOND_ORE);
         Mods.put(2, 103, 8, Blocks.DIAMOND_ORE);
         Mods.put(0, 104, 11, Blocks.CHEST);
      });
      new Pic("X-Ray", "Lava und Wasser hinter Stein").ticks(300).world(() -> {
         wall();
         Mods.put(-2, 101, 11, Blocks.LAVA);
         Mods.put(2, 101, 11, Blocks.WATER);
         Mods.put(0, 101, 11, Blocks.ANCIENT_DEBRIS);
      });
      new Pic("Rüstung", "alle Anzeigen").ticks(40).world(() -> {
         enemy();
         Mods.give(0, Items.NETHERITE_SWORD, 1);
         Mods.give(1, Items.TOTEM_OF_UNDYING, 1);
         Mods.give(2, Items.ENDER_PEARL, 16);
         Mods.me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
      }).act((mc, t) -> {
         if (t == 0) for (Module x : Modules.ALL) if (x instanceof methodclient.modules.Hud.Element) x.set(module("Rüstung").enabled(), false);
      });
      int[] when = {10, 22, 70};
      for (int n : when) {
         new Pic("Platzier-Anzeige", "Auto Fullbox nach " + n + " Ticks").look(0, 14).ticks(n + 8).world(() -> {
            Mods.give(0, Items.OBSIDIAN, 64);
            Mods.foe(0.5, 101, 4.2, 180.0F);
         }).act((mc, t) -> {
            Module box = module("Auto Fullbox");
            // Vor dem Umsetzen aus, sonst klickt sie noch, während der Server auf meine neue Stelle wartet
            if (t == 1 || t == n + 7) box.set(t == 1, false);
         });
      }
      new Pic("Gegner-Leiste", "im Kampf").ticks(50).world(Look::rich).act(Look::brawl);
      new Pic("Gegner-Karte", "im Kampf").ticks(50).world(Look::rich).act(Look::brawl);
      new Pic("Gegner-Karte", "Server erfindet das Leben").ticks(60).world(Look::rich).act((mc, t) -> {
         brawl(mc, t);
         if (t % 7 == 3) Mods.s.execute(() -> Mods.lie(1.0F + t % 19));
      });
      new Pic("Gegner-Leiste", "alles zusammen, während Auto Fullbox baut").look(0, 14).ticks(34).world(() -> {
         rich();
         Mods.give(2, Items.OBSIDIAN, 64);
      }).act((mc, t) -> {
         brawl(mc, t < 14 ? t * 2 : 60);
         if (t == 1) for (Module m : Modules.ALL) if (m.name.equals("Gegner-Karte") || m.name.equals("Platzier-Anzeige")) m.set(true, false);
         if (t == 16) for (Module m : Modules.ALL) if (m.name.equals("Auto Fullbox")) m.set(true, false);
      });
      for (int n : new int[]{12, 20, 22, 24, 26, 28, 30, 32, 34, 36}) {
         new Pic("Platzier-Anzeige", "T-Tap nach " + n + " Ticks").look(0, 8).ticks(n + 8).world(() -> {
            Mods.give(0, Items.NETHERITE_SWORD, 1);
            Mods.give(1, Items.OBSIDIAN, 64);
            Mods.give(2, Items.END_CRYSTAL, 64);
            Mods.give(4, Items.TOTEM_OF_UNDYING, 1);
            Mods.foe(0.5, 101, 3.8, 180.0F);
            Mods.foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            Bench.armor(Mods.me, 4);
         }).act((mc, t) -> {
            var tap = methodclient.core.Modules.get(methodclient.modules.Crystal.AutoTTap.class);
            if (t == 4 || t == n + 7) tap.set(t == 4, false);
            if (t == 7) tap.trigger(false);
         });
      }

      new Pic("Item-Zähler", "große Kacheln").ticks(30).set("Anordnung", 2).world(() -> {
         Mods.give(0, Items.TOTEM_OF_UNDYING, 1);
         Mods.give(1, Items.END_CRYSTAL, 64);
         Mods.give(2, Items.OBSIDIAN, 64);
         Mods.give(3, Items.GOLDEN_APPLE, 40);
      });
      new Pic("Platzier-Anzeige", "Selbst-Box von innen").look(30, -20).ticks(16).world(() -> Mods.give(0, Items.OBSIDIAN, 64)).act((mc, t) -> {
         if (t == 1 || t == 16) module("Selbst-Box").set(t == 1, false);
      });
      for (int n : new int[]{1, 12, 24}) {
         new Pic("Totem-Geist", "Totem platzt, er fliegt weg, " + n + " Ticks danach").ticks(14 + n).world(() -> {
            Mods.foe(1.5, 101, 4.5, 160.0F);
            Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         }).server(t -> {
            if (t == 12) Mods.foe.hurtServer(Mods.l, Mods.l.damageSources().generic(), 500.0F);
            if (t >= 12 && t < 20) Mods.foe.setPos(Mods.foe.position().add(-0.3, 0.2, 0.15));
         });
      }

      // Alles so wie beim Triple vom Nutzer: Schlag mit dem Totem, dann macht der Client den Rest
      for (int n : new int[]{8, 12, 16, 19, 22, 25, 28, 31, 34, 40}) {
         new Pic("Totem-Geist", "T-Tap nach " + n + " Ticks").look(0, 8).ticks(n + 8).world(() -> {
            Mods.give(0, Items.NETHERITE_SWORD, 1);
            Mods.give(1, Items.OBSIDIAN, 64);
            Mods.give(2, Items.END_CRYSTAL, 64);
            Mods.give(6, Items.TOTEM_OF_UNDYING, 1);
            Mods.foe(0.5, 101, 3.3, 180.0F);
            Mods.foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            Bench.armor(Mods.me, 4);
            Mods.me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         }).act((mc, t) -> {
            var tap = methodclient.core.Modules.get(methodclient.modules.Crystal.AutoTTap.class);
            module("Platzier-Anzeige").set(t < n + 7, false);
            if (t == 4 || t == n + 7) tap.set(t == 4, false);
            if (t == 7) tap.trigger(false);
         });
      }

      // Von Hand gesetzt sieht alles normal aus: Hier darf kein Unterschied sein
      new Pic("Platzier-Anzeige", "Obsidian und Crystal von Hand").look(0, 40).ticks(22).world(() -> {
         Mods.give(0, Items.OBSIDIAN, 64);
         Mods.give(1, Items.END_CRYSTAL, 64);
      }).act((mc, t) -> {
         mc.options.keyUse.setDown(t > 8 && t < 10 || t > 15 && t < 17);
         if (t == 12) mc.player.getInventory().setSelectedSlot(1);
         if (t == 21) {
            StringBuilder all = new StringBuilder();
            for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) all.append(' ').append(e.position());
            System.out.println("[BENCH] CRYSTALS" + all + " ich " + mc.player.position() + " Blick " + mc.hitResult.getLocation());
         }
      });
      // ---- Der Slot mit seinen Totems: genau, gleiches Kit, nur gesehen, keins gesehen
      new Pic("Gegner-Leiste", "Totem-Slot in der eigenen Welt, 2 geplatzt").ticks(56).world(() -> {
         rich();
         for (int k = 0; k < 7; k++) Mods.foe.getInventory().setItem(10 + k, new ItemStack(Items.TOTEM_OF_UNDYING));
      }).server(t -> Mods.pops(t, 16, 34)).act(Look::brawl);
      new Pic("Gegner-Leiste", "Totem-Slot auf einem Server, gleiches Kit").ticks(60).world(() -> {
         rich();
         Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      }).server(t -> {
         Mods.kits(t, 9, true);
         Mods.pops(t, 24, 40, 54);
      }).act((mc, t) -> {
         methodclient.util.Totems.blind = true;
         Mods.click(mc, t == 28 || t == 44);
      });
      new Pic("Gegner-Leiste", "Totem-Slot auf einem Server, nur gesehen").ticks(50).world(Look::rich).act((mc, t) -> {
         methodclient.util.Totems.blind = true;
         brawl(mc, t);
      });
      new Pic("Gegner-Leiste", "Totem-Slot auf einem Server, keins gesehen").ticks(50).world(() -> {
         rich();
         Mods.foe.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      }).act((mc, t) -> {
         methodclient.util.Totems.blind = true;
         brawl(mc, t);
      });
   }

   static int size() {
      return ALL.size();
   }

   private static Module module(String name) {
      return Modules.ALL.stream().filter(x -> x.name.equals(name)).findFirst().orElse(null);
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, MinecraftServer server, ServerLevel level, ServerPlayer player, int id) throws Exception {
      Mods.s = server;
      Mods.l = level;
      Mods.me = player;
      Pic q = ALL.get(id);
      Module m = module(q.module);
      if (m == null) {
         System.out.println("[BENCH] BILD " + id + "|" + q.module + "|GIBT ES NICHT");
         return;
      }

      // Sonst sieht man die anderen Anzeigen mit
      c.runOnClient(mc -> {
         for (Module x : Modules.ALL) if (x.enabled() && (x.category.name().equals("RENDER") || x.category.name().equals("HUD"))) x.set(false, false);
      });
      Path a = shot(c, w, q, m, false, id, "ohne"), b = shot(c, w, q, m, false, id, "nochmal"), d = shot(c, w, q, m, true, id, "mit");
      double noise = diff(a, b), change = diff(b, d);
      System.out.println(String.format(Locale.ROOT, "[BENCH] BILD %d|%s|%s|%s|anders %.2f %%|von selbst %.2f %%", id, q.module, q.what, change > noise * 1.5 + 0.02 ? "ok" : "KEIN UNTERSCHIED", change * 100.0, noise * 100.0));
   }

   private static Path shot(ClientGameTestContext c, TestSingleplayerContext w, Pic q, Module m, boolean on, int id, String how) throws Exception {
      w.getServer().runOnServer(x -> {
         Land.sweep(Mods.l);
         if (Mods.foe != null) Mods.foe.leave();
         Mods.foe = null;
         for (Entity e : Mods.l.getAllEntities()) if (!(e instanceof Player)) e.discard();
         Land.build(new Variant(0), 1.0);
         for (int p = -Land.R; p <= Land.R; p++) for (int z = -Land.R; z <= Land.R; z++) for (int h = Land.LOW + 1; h <= Land.HIGH; h++) Mods.put(p, h, z, h <= 100 ? Blocks.STONE : Blocks.AIR);
         Mods.say("gamerule advance_time false");
         Mods.say("gamerule advance_weather false");
         Mods.say("weather clear");
         Mods.say(q.night ? "time set midnight" : "time set noon");
         Mods.me.closeContainer();
         Mods.me.removeAllEffects();
         Mods.me.clearFire();
         Mods.me.setHealth(20.0F);
         Mods.me.getInventory().clearContent();
         for (EquipmentSlot e : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) Mods.me.setItemSlot(e, ItemStack.EMPTY);
         Land.apply(Mods.l);
         Mods.FILL.clear();
         Mods.LATER.clear();
         q.world.run();
         Land.apply(Mods.l);
         Mods.FILL.forEach(Runnable::run);
         Mods.me.connection.teleport(new PositionMoveRotation(q.at, Vec3.ZERO, q.yaw, q.pitch), Set.of());
         Mods.me.fallDistance = 0.0;
      });
      c.runOnClient(mc -> {
         mc.gui.setScreen(null);
         mc.player.getInventory().setSelectedSlot(0);
         Mods.free(mc);
         mc.options.setCameraType(q.third ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
         mc.options.bobView().set(false);
         for (Object[] o : q.sets) Mods.set(m, (String)o[0], o[1]);
         mc.particleEngine.clearParticles();
      });
      c.waitTicks(6);
      w.getServer().runOnServer(x -> Mods.LATER.forEach(Runnable::run));
      c.runOnClient(mc -> {
         Show.style().value = Boolean.getBoolean("bench.cyber") ? 1 : 0;
         m.set(on, false);
      });
      if (q.inventory) {
         c.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
         c.waitTicks(2);
         double[] p = c.computeOnClient(mc -> new double[]{(mc.getWindow().getGuiScaledWidth() / 2.0 - 88.0 + 16.0) * mc.getWindow().getGuiScale(), (mc.getWindow().getGuiScaledHeight() / 2.0 - 83.0 + 150.0) * mc.getWindow().getGuiScale()});
         c.getInput().setCursorPos(p[0], p[1]);
      }

      if (q.key != 0) c.getInput().holdKey(Compat.keyOut(q.key));

      for (int t = 0; t < q.ticks; t++) {
         final int now = t;
         c.runOnClient(mc -> q.act.accept(mc, now));
         w.getServer().runOnServer(x -> q.server.accept(now));
         c.waitTicks(1);
      }

      Path p = c.takeScreenshot("bild-" + id + "-" + how);
      Path to = Path.of(System.getProperty("bench.bilder", "bilder"), id + "-" + how + ".png");
      Files.createDirectories(to.getParent());
      Files.copy(p, to, StandardCopyOption.REPLACE_EXISTING);
      if (q.key != 0) c.getInput().releaseKey(Compat.keyOut(q.key));
      c.runOnClient(mc -> {
         m.set(false, false);
         for (Module x : Modules.ALL) if (x instanceof methodclient.modules.Hud.Element && x.enabled()) x.set(false, false);
         Mods.free(mc);
         mc.gui.setScreen(null);
         mc.options.setCameraType(CameraType.FIRST_PERSON);
      });
      c.waitTicks(2);
      return to;
   }

   /** Welcher Teil der Bildpunkte ist deutlich anders? */
   private static double diff(Path a, Path b) throws Exception {
      BufferedImage x = ImageIO.read(a.toFile()), y = ImageIO.read(b.toFile());
      int n = 0, w = Math.min(x.getWidth(), y.getWidth()), h = Math.min(x.getHeight(), y.getHeight());

      for (int i = 0; i < w; i++) {
         for (int j = 0; j < h; j++) {
            int p = x.getRGB(i, j), q = y.getRGB(i, j), d = 0;
            for (int s = 0; s < 24; s += 8) d = Math.max(d, Math.abs((p >> s & 255) - (q >> s & 255)));
            if (d > 20) n++;
         }
      }

      return (double)n / (w * h);
   }
}
