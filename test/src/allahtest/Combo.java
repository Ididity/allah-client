package allahtest;

import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Setting;
import allahclient.gui.ClickGui;
import allahclient.modules.Client;
import allahclient.modules.Combat;
import allahclient.modules.Crystal;
import allahclient.modules.Pvp;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/** Dtap, T-Tap, Crits und Mace viele Male mit und ohne "Menschliches Timing" gegen einen Husk. */
class Combo {
   private static TestSingleplayerContext w;
   private static ClientGameTestContext c;
   private static final String ARMOR = "equipment:{head:{id:\"netherite_helmet\",components:{\"minecraft:enchantments\":{\"minecraft:protection\":%1$d}}},chest:{id:\"%2$s_chestplate\",components:{\"minecraft:enchantments\":{\"minecraft:protection\":%1$d}}},"
      + "legs:{id:\"%2$s_leggings\",components:{\"minecraft:enchantments\":{\"minecraft:protection\":%1$d}}},feet:{id:\"%2$s_boots\",components:{\"minecraft:enchantments\":{\"minecraft:protection\":%1$d}}}%3$s}";

   private static void cmd(String... s) {
      for (String x : s) w.getServer().runCommand(x);
   }

   private static LivingEntity husk(Minecraft mc) {
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof net.minecraft.world.entity.monster.zombie.Husk l && l.isAlive() && l.distanceTo(mc.player) < 30) return l;
      }
      return null;
   }

   private static void set(Module m, String name, double v) {
      for (Setting s : m.settings) {
         if (s.name.equals(name)) {
            if (s instanceof Setting.Bool b) b.value = v > 0;
            else if (s instanceof Setting.Mode o) o.value = (int)v;
            else if (s instanceof Setting.Num n) n.value = v;
            return;
         }
      }
      throw new IllegalStateException(name);
   }

   private static void arena(double dist, String nbt) {
      cmd("kill @e[type=!player]", "fill -8 100 -8 8 100 8 stone", "fill -8 101 -8 8 112 8 air", "effect clear @a", "effect give @a instant_health 1 9",
         "effect give @a resistance 9999 4 true", "effect give @a saturation 9999 4 true", "tp @a 0.5 101 0.5 0 10",
         "clear @a", "item replace entity @a hotbar.0 with netherite_sword" + (knock > 0 ? "[enchantments={knockback:" + knock + "}]" : ""), "item replace entity @a hotbar.1 with obsidian 64",
         "item replace entity @a hotbar.2 with end_crystal 64", "item replace entity @a hotbar.3 with netherite_axe", "item replace entity @a hotbar.4 with totem_of_undying",
         "item replace entity @a hotbar.5 with mace", "item replace entity @a weapon.offhand with totem_of_undying");
      c.waitTicks(4);
      cmd("kill @e[type=!player]", "summon husk 0.5 101 " + (0.5 + dist) + " {PersistenceRequired:1b," + nbt + "}");
      c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
      c.waitTicks(16);
   }

   private static int knock = 0;
//#if >=26.3
   private static final int LEFT = 1;
//#else
   private static final int LEFT = 0;
//#endif

   private static void round(String what, boolean dtap, boolean human, int n) {
      StringBuilder each = new StringBuilder();
      int dead = 0, pops = 0, two = 0;
      long ticks = 0;
      for (int i = 0; i < n; i++) {
         String hands = dtap ? ",offhand:{id:\"totem_of_undying\"}" : ",offhand:{id:\"totem_of_undying\"},mainhand:{id:\"totem_of_undying\"}";
         arena(2.2 + (i % 4) * 0.2, "attributes:[{id:\"movement_speed\",base:0.0}]," + String.format(ARMOR, dtap ? 4 : 0, "netherite", hands));
         // Erste Hälfte: der Gegner stößt mich nicht weg. Zweite Hälfte: er schlägt zurück, ich trage Netherite
         cmd("attribute @p minecraft:knockback_resistance base set " + (i < n / 2 ? "1.0" : "0.4"));
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         c.runOnClient(mc -> t.trigger(dtap, true));
         int k = 0, seen = 0;
         do {
            c.waitTick();
            k++;
         } while (k < 140 && c.computeOnClient(mc -> t.running()));
         c.waitTicks(3);
         ticks += k;
         boolean alive = c.computeOnClient(mc -> husk(mc) != null);
         int left = c.computeOnClient(mc -> { LivingEntity l = husk(mc); return l == null ? 0 : (l.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (l.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0); });
         int used = c.computeOnClient(mc -> 64 - mc.player.getInventory().getItem(2).getCount());
         if (!alive) dead++;
         pops += (dtap ? 1 : 2) - left;
         if (used >= (dtap ? 2 : 3)) two++;
         each.append(i == n / 2 ? " | schlägt zurück: " : " ").append((dtap ? 1 : 2) - left).append(alive ? "" : "+").append("/").append(used);
      }
      System.out.println("[PROBE] " + what + " Rückstoß " + knock + " Timing " + (human ? "an " : "aus") + ": alle Crystals gezündet " + two + "/" + n + ", tot " + dead + "/" + n + ", Totems " + pops + ", Ticks im Schnitt " + ticks / n + ", Totems(+tot)/Crystals:" + each);
   }

   private static void hits(boolean human, int ticks) {
      arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f");
      Combat.KillAura a = Modules.get(Combat.KillAura.class);
      Combat.CritJump j = Modules.get(Combat.CritJump.class);
      c.runOnClient(mc -> { set(a, "Crits", 2); set(a, "Zusatz-Pause", 0); a.set(true, false); j.set(true, false); Modules.get(allahclient.modules.Explosive.DamagePreview.class).set(true, false); });
      Map<Integer, Integer> dmg = new TreeMap<>(), late = new TreeMap<>();
      float[] h = {c.computeOnClient(mc -> husk(mc).getHealth())};
      int ready = 0;
      for (int i = 0; i < ticks; i++) {
         boolean r = c.computeOnClient(mc -> mc.player.getAttackStrengthScale(0.5F) >= 1.0F && mc.player.fallDistance > 0.0 && !mc.player.onGround());
         c.waitTick();
         float now = c.computeOnClient(mc -> husk(mc).getHealth());
         if (r) ready++;
         if (now < h[0]) {
            dmg.merge(Math.round(h[0] - now), 1, Integer::sum);
            late.merge(ready, 1, Integer::sum);
            ready = 0;
            if (dmg.values().stream().mapToInt(x -> x).sum() == 2) { c.waitTicks(3); c.takeScreenshot("schaden"); }
         }
         h[0] = now;
      }
      c.runOnClient(mc -> { a.set(false, false); j.set(false, false); });
      System.out.println("[PROBE] Kill Aura nur Crits, Timing " + (human ? "an " : "aus") + ": Schaden->Anzahl " + dmg + ", Ticks nach dem frühesten Moment->Anzahl " + late);
   }

   /** Unsichtbarer Mitspieler hinter einer Wand: Schild da, markierbar, Ziel der Fullbox. */
   /** Schilder von Minecraft selbst vor dem Himmel. */
   private static void signs() {
      arena(6, "NoAI:1b");
      cmd("kill @e[type=husk]",
         "summon armor_stand -1.5 106 6 {CustomName:\"Normal\",CustomNameVisible:1b,NoGravity:1b}",
         "summon text_display 1.5 107 6 {text:\"Text im Himmel\",billboard:\"center\"}",
         "summon text_display 1.5 105.5 6 {text:\"Durchsichtig\",see_through:1b,billboard:\"center\"}");
      c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(-40); });
      c.waitTicks(20);
      c.takeScreenshot("himmel");
   }

   /** Lunge Swap: wie viele Ticks bis zum Stoß, wie weit, was ist danach in der Hand. */
   private static void lunge() {
      Module m = Modules.get(Pvp.LungeSwap.class);
      StringBuilder out = new StringBuilder();
      for (int i = 0; i < 6; i++) {
         arena(7, "NoAI:1b");
         cmd("kill @e[type=husk]", "effect clear @a saturation", "tp @a 0.5 101 -6 0 0", "item replace entity @a hotbar.7 with netherite_spear[enchantments={lunge:3}]");
         c.waitTicks(30);
         boolean jump = i % 2 == 0;
         c.runOnClient(mc -> {
            set(m, "Dabei springen", jump ? 1 : 0);
            m.set(true, false);
            try {
               java.lang.reflect.Method f = Pvp.LungeSwap.class.getDeclaredMethod("fire");
               f.setAccessible(true);
               f.invoke(m);
            } catch (ReflectiveOperationException e) { System.out.println("[PROBE] " + e); }
         });
         double z0 = c.computeOnClient(mc -> mc.player.getZ()), fast = 0;
         int first = -1;
         for (int t = 0; t < 45; t++) {
            c.waitTick();
            double v = c.computeOnClient(mc -> mc.player.getDeltaMovement().z);
            if (v > 0.2 && first < 0) first = t;
            fast = Math.max(fast, v);
         }
         out.append(String.format(java.util.Locale.ROOT, " %s Stoß nach %d Ticks, Tempo %.2f, %.1f Blöcke, Slot %d;", jump ? "Sprung" : "Boden", first, fast, c.computeOnClient(mc -> mc.player.getZ()) - z0, c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot())));
      }
      c.runOnClient(mc -> m.set(false, false));
      System.out.println("[PROBE] Lunge Swap:" + out);
   }

   /** Blick zur Seite, normaler Linksklick: fliegt der Gegner dorthin, wohin ich schaue? */
   private static void replace() {
      Module m = Modules.get(Pvp.KbReplace.class);
      StringBuilder out = new StringBuilder();
      for (int yaw : new int[]{0, 60, 90, -90, 135, 180}) {
         arena(2.2, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"max_health\",base:1000.0}],Health:1000f");
         c.runOnClient(mc -> { m.set(true, false); mc.player.setYRot(yaw); mc.player.setXRot(0); });
         c.waitTicks(15);
         double[] a = c.computeOnClient(mc -> new double[]{husk(mc).getX(), husk(mc).getZ()});
         c.getInput().pressMouse(LEFT);
         c.waitTick();
         float seen = c.computeOnClient(mc -> mc.player.getYRot());
         if (yaw == 90) c.takeScreenshot("replace");
         c.waitTicks(14);
         float end = c.computeOnClient(mc -> mc.player.getYRot());
         float health = c.computeOnClient(mc -> husk(mc).getHealth());
         double[] b = c.computeOnClient(mc -> new double[]{husk(mc).getX(), husk(mc).getZ()});
         double dx = b[0] - a[0], dz = b[1] - a[1];
         out.append(String.format(java.util.Locale.ROOT, " Blick %d -> flog nach %.0f (%.1f Blöcke, Treffer %s, Blick beim Schlag %.0f, danach %.0f);", yaw, Math.toDegrees(Math.atan2(-dx, dz)), Math.hypot(dx, dz), health < 1000 ? "ja" : "nein", seen, end));
      }
      c.runOnClient(mc -> m.set(false, false));
      System.out.println("[PROBE] KB Replace:" + out);
   }

   /** Dreht der Blick nur so schnell, wie er muss? 60 Grad mit 10, 4 und ohne Ticks Zeit, erlaubt sind 1500 Grad pro Sekunde. */
   private static void turning() {
      for (int eta : new int[]{10, 4, 0}) {
         arena(7, "NoAI:1b");
         c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(0); });
         c.waitTicks(3);
         StringBuilder b = new StringBuilder();
         for (int i = 0; i < 12; i++) {
            int left = Math.max(0, eta - i);
            c.runOnClient(mc -> allahclient.util.Rot.look(() -> allahclient.util.Rot.far(60, 0), 1500, 0, 99, left));
            c.waitTick();
            b.append(String.format(java.util.Locale.ROOT, " %.0f", (float)c.<Float, RuntimeException>computeOnClient(mc -> mc.player.getYRot())));
         }
         System.out.println("[PROBE] Drehen in " + eta + " Ticks:" + b);
      }
   }

   private static void ghost() {
      arena(6, "NoAI:1b");
      cmd("kill @e[type=husk]", "fill -3 101 4 3 104 4 stone");
      c.waitTicks(5);
      c.runOnClient(mc -> {
         for (int i = 0; i < 2; i++) {
            var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(new byte[]{(byte)i}), i == 0 ? "Geist" : "Markiert"));
            p.setId(990001 + i);
            p.setPos(-1.0 + i * 3, 101, 6.5);
            p.setOldPosAndRot();
            p.setInvisible(true);
            mc.level.addEntity(p);
         }
      });
      Module n = Modules.get(allahclient.modules.Render.Nametags.class);
      c.runOnClient(mc -> {
         n.set(true, false);
         for (Setting s : n.settings) if (s instanceof Setting.Listing l && s.name.equals("Markierte Spieler")) l.toggle("markiert");
         mc.player.setXRot(0);
      });
      c.waitTicks(10);
      c.takeScreenshot("nametags");
      System.out.println("[PROBE] Unsichtbare Spieler als Ziel der Fullbox: " + c.computeOnClient(mc -> {
         try {
            Field f = allahclient.modules.Fight.FullBox.class.getDeclaredField("targets");
            f.setAccessible(true);
            var t = (allahclient.util.Targets)f.get(Modules.get(allahclient.modules.Fight.FullBox.class));
            return t.ok(mc.level.getEntity(990001)) + " " + t.ok(mc.level.getEntity(990002));
         } catch (ReflectiveOperationException e) {
            return e.toString();
         }
      }));
      c.runOnClient(mc -> { for (int i = 0; i < 2; i++) mc.level.removeEntity(990001 + i, Entity.RemovalReason.DISCARDED); });
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   private static void plugins() {
      c.runOnClient(mc -> {
         com.mojang.brigadier.tree.RootCommandNode root = (com.mojang.brigadier.tree.RootCommandNode)(Object)allahclient.util.Compat.commands();
         for (String x : new String[]{"essentials:home", "essentials:tpa", "grimac:grim", "luckperms:lp", "minecraft:help"})
            root.addChild(com.mojang.brigadier.builder.LiteralArgumentBuilder.literal(x).build());
         Module m = Modules.get(allahclient.modules.Plugins.class);
         for (Setting s : m.settings) if (s instanceof Setting.Action a) a.run.run();
      });
      c.waitTicks(120);
      System.out.println("[PROBE] Plugin-Scanner: " + c.computeOnClient(mc -> {
         try {
            Field f = allahclient.modules.Plugins.class.getDeclaredField("found");
            f.setAccessible(true);
            return f.get(Modules.get(allahclient.modules.Plugins.class)).toString();
         } catch (ReflectiveOperationException e) { return e.toString(); }
      }));
      c.takeScreenshot("plugins");
   }

   private static float shown() {
      return c.computeOnClient(mc -> {
         try {
            var m = Modules.get(allahclient.modules.Render.DamageNumbers.class);
            Field f = m.getClass().getDeclaredField("hits");
            f.setAccessible(true);
            var l = (java.util.List<?>)f.get(m);
            float sum = 0;
            for (Object o : l) { var a = o.getClass().getDeclaredMethod("amount"); a.setAccessible(true); sum += (Float)a.invoke(o); }
            l.clear();
            return sum;
         } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
      });
   }

   /** Ausgerechneter Schaden neben dem Gegner gegen das, was der Server wirklich abzieht. */
   private static void numbers() {
      Module m = Modules.get(allahclient.modules.Render.DamageNumbers.class);
      for (int prot : new int[]{0, 4}) for (String mat : new String[]{"iron", "netherite"}) {
         String[] what = {"Schwert", "Schwert halb geladen", "Schwert dann Crystal", "Crystal", "Sturz", "Feuer"};
         StringBuilder b = new StringBuilder();
         for (int i = 0; i < what.length; i++) {
            arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f," + String.format(ARMOR, prot, mat, ""));
            c.runOnClient(mc -> { m.set(true, false); set(m, "Anzeigen für", 5); });
            c.waitTicks(3);
            shown();
            float h = c.computeOnClient(mc -> husk(mc).getHealth());
            if (i < 3) c.runOnClient(mc -> allahclient.util.Act.attack(husk(mc)));
            if (i == 1) { c.waitTicks(11); c.runOnClient(mc -> allahclient.util.Act.attack(husk(mc))); }
            if (i == 2 || i == 3) {
               if (i == 2) c.waitTicks(2);
               cmd("setblock 2 101 2 obsidian", "summon end_crystal 2.5 102 2.5 {ShowBottom:0b}");
               c.waitTicks(3);
               c.runOnClient(mc -> { for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) { allahclient.util.Act.attack(e); break; } });
            }
            if (i == 4) cmd("execute as @e[type=husk] at @s run tp @s ~ ~10 ~");
            if (i == 5) cmd("execute as @e[type=husk] at @s run damage @s 1 minecraft:in_fire");
            c.waitTicks(i == 4 ? 26 : 8);
            float real = h - c.computeOnClient(mc -> husk(mc).getHealth());
            b.append(String.format(java.util.Locale.ROOT, "%s %.1f/%.1f, ", what[i], shown(), real));
            if (i == 3 && prot == 4) c.takeScreenshot("zahl-" + mat);
         }
         System.out.println("[PROBE] Zahl/wirklich " + mat + " Schutz " + prot + ": " + b);
      }
      c.runOnClient(mc -> m.set(false, false));
   }

   private static void box(int i) {
      double dist = 2.2 + (i % 4) * 0.5, side = i % 2 == 0 ? 0 : 0.5;
      arena(dist, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"knockback_resistance\",base:1.0}]");
      cmd("tp @e[type=husk] " + (0.5 + side) + " 101 " + (0.5 + Math.round(dist)));
      c.waitTicks(3);
      allahclient.modules.Fight.FullBox b = Modules.get(allahclient.modules.Fight.FullBox.class);
      c.runOnClient(mc -> b.set(true, false));
      int k = 0;
      // Der Server nimmt einmal den vordersten Block wieder weg, wie im Bild von centralpvp
      String front = "0 101 " + (Math.round(dist) - 1);
      boolean[] gone = {i % 3 == 2};
      while (k++ < 300 && c.computeOnClient(mc -> b.enabled())) {
         c.waitTick();
         if (!gone[0] && c.computeOnClient(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(0, 102, (int)Math.round(dist) - 1)).is(net.minecraft.world.level.block.Blocks.OBSIDIAN))) {
            gone[0] = true;
            c.waitTicks(3);
            cmd("setblock 0 102 " + (Math.round(dist) - 1) + " air", "setblock " + front + " air");
         }
      }
      c.waitTicks(4);
      if (i < 3) c.takeScreenshot("fullbox-" + i);
      String r = c.computeOnClient(mc -> {
         LivingEntity h = husk(mc);
         if (h == null) return "weg";
         int open = 0, roof = 0, all = 0;
         var a = h.getBoundingBox().deflate(0.01);
         for (int x = (int)Math.floor(a.minX); x <= Math.floor(a.maxX); x++) for (int z = (int)Math.floor(a.minZ); z <= Math.floor(a.maxZ); z++) {
            all++;
            var q = new net.minecraft.core.BlockPos(x, 101, z);
            if (!mc.level.getBlockState(q.above(2)).canBeReplaced()) roof++;
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int y = 0; y < 2; y++) {
               var o = q.above(y).relative(dir);
               if (mc.level.getBlockState(o).canBeReplaced() && !new net.minecraft.world.phys.AABB(o).intersects(a)) open++;
            }
         }
         return "Decke " + roof + "/" + all + ", offene Seiten " + open;
      });
      c.runOnClient(mc -> b.set(false, false));
      System.out.println("[PROBE] Fullbox Abstand " + Math.round(dist) + " seitlich " + side + ": " + r + ", Ticks " + k);
   }

   private static void smash(boolean human, int n) {
      int hit = 0;
      Map<Integer, Integer> height = new TreeMap<>();
      Pvp.AutoSmash s = Modules.get(Pvp.AutoSmash.class);
      for (int i = 0; i < n; i++) {
         arena(1.2, "NoAI:1b,attributes:[{id:\"max_health\",base:1000.0}],Health:1000f");
         c.runOnClient(mc -> s.set(true, false));
         cmd("tp @a 0.5 " + (108 + i % 5) + " 0.5 0 60");
         float dmg = 0;
         for (int k = 0; k < 40 && dmg == 0; k++) {
            c.waitTick();
            dmg = 1000 - c.computeOnClient(mc -> husk(mc) == null ? 0 : husk(mc).getHealth());
            if (dmg > 0) height.merge((int)Math.round((c.<Double, RuntimeException>computeOnClient(mc -> mc.player.getY()) - 101) * 2), 1, Integer::sum);
         }
         if (dmg > 12) hit++;
         c.runOnClient(mc -> s.set(false, false));
      }
      System.out.println("[PROBE] Auto Smash, Timing " + (human ? "an " : "aus") + ": getroffen " + hit + "/" + n + ", halbe Blöcke über dem Boden->Anzahl " + height);
   }

   private static double f(Object o, Class<?> k, String n) throws ReflectiveOperationException {
      Field x = k.getDeclaredField(n);
      x.setAccessible(true);
      return ((Number)x.get(o)).doubleValue();
   }

   static void star(ClientGameTestContext c) {
      c.runOnClient(mc -> mc.gui.setScreen(new ClickGui()));
      c.waitTicks(20);
      for (int i = 0; i < 2; i++) {
         double[] p = c.computeOnClient(mc -> {
            try {
               Object g = mc.gui.screen();
               Field d = ClickGui.class.getSuperclass().getDeclaredField("d");
               d.setAccessible(true);
               double r = f(d.get(g), d.getType(), "ratio");
               return new double[]{(f(g, ClickGui.class, "ox") + 101.3 + 282.7 - 12 - 38 - 6) * r, (f(g, ClickGui.class, "oy") + 145.3 + 17) * r};
            } catch (ReflectiveOperationException e) {
               throw new RuntimeException(e);
            }
         });
         c.getInput().setCursorPos(p[0], p[1]);
         c.waitTicks(20);
         c.takeScreenshot("fav-" + i);
         c.runOnClient(mc -> mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(0, 0, new net.minecraft.client.input.MouseButtonInfo(LEFT, 0)), false));
         c.waitTicks(4);
         System.out.println("[PROBE] Stern-Klick " + (i + 1) + ": Favoriten " + c.computeOnClient(mc -> Modules.ALL.stream().filter(m -> m.favorite).map(m -> m.name).toList()));
         if (i == 0) {
            c.runOnClient(mc -> { mc.gui.setScreen(null); ClickGui.openTab(allahclient.core.Category.FAVORITES); });
            c.waitTicks(20);
         }
      }
      c.takeScreenshot("fav-leer");
      c.runOnClient(mc -> mc.gui.setScreen(null));
   }

   static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
      c = ctx;
      w = world;
      String part = System.getProperty("probe.part", "");
      if (part.contains("s")) star(c);
      cmd("difficulty hard", "gamemode survival @a", "time set day", "forceload add -16 -16 16 16");
      for (String r : new String[]{"doMobSpawning", "spawn_mobs", "minecraft:spawn_mobs"}) {
         try { cmd("gamerule " + r + " false"); } catch (Throwable t) { }
      }
      c.waitTicks(20);
      Module human = Modules.get(Client.Timing.class);
      int n = Integer.getInteger("probe.n", 20);
      for (boolean on : Boolean.getBoolean("probe.off") ? new boolean[]{false} : new boolean[]{false, true}) {
         c.runOnClient(mc -> human.set(on, false));
         c.waitTicks(2);
         if (part.contains("h")) hits(on, 400);
         if (part.contains("b") && !on) for (int i = 0; i < n; i++) box(i);
         if (part.contains("n") && !on) ghost();
         if (part.contains("p") && !on) plugins();
         if (part.contains("w") && !on) signs();
         if (part.contains("l") && !on) lunge();
         if (part.contains("k") && !on) replace();
         if (part.contains("r") && !on) turning();
         if (part.contains("z") && !on) numbers();
         if (part.contains("m")) smash(on, n / 2);
         Module dt = Modules.get(Crystal.AutoDtap.class);
         c.runOnClient(mc -> dt.set(true, false));
         if (part.contains("0")) round("Dtap", true, on, n);
         if (part.contains("2")) { knock = 2; round("Dtap", true, on, n); knock = 0; }
         if (part.contains("t")) round("T-Tap", false, on, n);
         c.runOnClient(mc -> dt.set(false, false));
      }
   }
}
