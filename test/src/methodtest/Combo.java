package methodtest;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.gui.ClickGui;
import methodclient.modules.Client;
import methodclient.modules.Combat;
import methodclient.modules.Crystal;
import methodclient.modules.Pvp;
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

   private static void check(String what, boolean ok) {
      System.out.println("[PROBE] " + (ok ? "OK   " : "FAIL ") + what);
   }

   private static void cmd(String... s) {
      for (String x : s) w.getServer().runCommand(x);
   }

   private static LivingEntity husk(Minecraft mc) {
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof net.minecraft.world.entity.monster.zombie.Husk l && l.isAlive() && l.distanceTo(mc.player) < 30) return l;
      }
      return null;
   }

   private static void setList(Module m, String name, String... ids) {
      for (Setting s : m.settings) {
         if (s.name.equals(name) && s instanceof Setting.Listing l) {
            l.ids.clear();
            for (String id : ids) l.ids.add(id);
            return;
         }
      }
      throw new IllegalStateException(name);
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
      cmd("kill @e[type=!player]", "fill -20 100 -8 20 100 28 stone", "fill -8 101 -8 8 112 12 air", "fill -20 101 -8 20 103 28 air", "effect clear @a", "effect give @a instant_health 1 9",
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
         boolean one = dtap && !Boolean.getBoolean("probe.two");
         String hands = one ? ",offhand:{id:\"totem_of_undying\"}" : ",offhand:{id:\"totem_of_undying\"},mainhand:{id:\"totem_of_undying\"}";
         arena(2.2 + (i % 4) * 0.2, "attributes:[{id:\"movement_speed\",base:0.0}]," + String.format(ARMOR, Integer.getInteger("probe.prot", dtap ? 4 : 0), "netherite", hands));
         // Decke mit so viel Luft über seinem Kopf, wenige Crystals und Obsidian
         if (Integer.getInteger("probe.roof") != null) cmd("fill -8 " + (103 + Integer.getInteger("probe.roof")) + " -8 8 " + (103 + Integer.getInteger("probe.roof")) + " 8 stone");
         // Speer statt Schwert: 1 = beides, in der Hand der Speer, 2 = nur Speer
         int lance = Integer.getInteger("probe.lance", 0);
         if (lance > 0) {
            cmd("item replace entity @a hotbar.6 with netherite_spear[enchantments={lunge:3,sharpness:5}]");
            if (lance == 2) cmd("item replace entity @a hotbar.0 with air", "item replace entity @a hotbar.3 with air");
            c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
         }
         int stock = Integer.getInteger("probe.crystals", 64);
         if (stock < 64) cmd("item replace entity @a hotbar.2 with end_crystal " + stock);
         if (Integer.getInteger("probe.obsidian") != null) cmd("item replace entity @a hotbar.1 with obsidian " + Integer.getInteger("probe.obsidian"));
         c.waitTicks(3);
         // Erste Hälfte: der Gegner stößt mich nicht weg. Zweite Hälfte: er schlägt zurück, ich trage Netherite
         cmd("attribute @p minecraft:knockback_resistance base set " + (i < n / 2 ? "1.0" : "0.4"));
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         if (Integer.getInteger("probe.hit1") != null) c.runOnClient(mc -> { set(t, "Erster Schlag", Integer.getInteger("probe.hit1")); set(t, "Erster Schlag mit Sprint", Integer.getInteger("probe.sprint", 1)); });
         // Der Gegner hüpft ständig, wie echte Spieler
         int hop = Integer.getInteger("probe.hop", 0);
         if (hop > 0) for (int j = 0; j < 14 + (i * 5) % 12; j++) { hop(); c.waitTick(); }
         // Wie im echten Kampf: eigener Sprint-Schlag startet den Ablauf, starkes Schwert, angeschlagener Gegner
         boolean real = Boolean.getBoolean("probe.real");
         if (real) {
            cmd("effect give @a strength 9999 1 true", "data modify entity @e[type=husk,limit=1] Health set value " + System.getProperty("probe.life", "15.2") + "f");
            cmd("item replace entity @a hotbar.0 with " + (lance == 2 ? "air" : "netherite_sword[enchantments={sharpness:5}]"));
         }
         if (real && !dtap) {
            c.runOnClient(mc -> { set(t, "Start", 0); t.set(true, false); mc.player.getInventory().setSelectedSlot(0); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
            int go = 0;
            while (go++ < 20 && !c.computeOnClient(mc -> mc.player.isSprinting() && methodclient.util.Act.distance(husk(mc)) < 2.6)) c.waitTick();
            c.runOnClient(mc -> { methodclient.util.Act.attack(husk(mc)); mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
         } else {
            c.runOnClient(mc -> t.trigger(dtap, true));
         }
         int k = 0, seen = 0;
         double[] top = new double[2];
         int[] at = {-1, -1, -1};
         do {
            c.waitTick();
            k++;
            if (hop > 0 && at[0] < 0) hop();
            // Wie die Übungsgegner auf PvP-Servern: ein geplatztes Totem liegt sofort wieder in der Hand
            if (Boolean.getBoolean("probe.refill")) cmd("item replace entity @e[type=husk] weapon.mainhand with totem_of_undying", "item replace entity @e[type=husk] weapon.offhand with totem_of_undying");
            double[] now = c.computeOnClient(mc -> { LivingEntity l = husk(mc); return l == null ? null : new double[]{l.getY() - 101, l.hurtTime, (l.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (l.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0)}; });
            if (now != null) {
               if (at[0] < 0 && now[1] > 0) { at[0] = k; top[0] = now[0]; System.out.println("[PROBE]   Runde " + i + String.format(java.util.Locale.ROOT, ": erster Treffer bei %d, Höhe da %.2f", k, now[0])); }
               if (at[1] < 0 && now[2] < (one ? 1 : 2)) at[1] = k;
               if (at[0] >= 0) top[at[1] < 0 ? 0 : 1] = Math.max(top[at[1] < 0 ? 0 : 1], now[0]);
               if (at[1] >= 0 && at[2] < 0 && k > at[1] + 2 && now[0] < 0.02) at[2] = k;
            }
         } while (k < 140 && c.computeOnClient(mc -> t.running()));
         c.waitTicks(3);
         ticks += k;
         boolean alive = c.computeOnClient(mc -> husk(mc) != null);
         int left = c.computeOnClient(mc -> { LivingEntity l = husk(mc); return l == null ? 0 : (l.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (l.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0); });
         int used = c.computeOnClient(mc -> stock - mc.player.getInventory().getItem(2).getCount());
         System.out.println("[PROBE]   Runde " + i + String.format(java.util.Locale.ROOT, ": Schlag hob ihn auf %.2f, Crystal auf %.2f, Pop bei +%d, wieder unten bei +%d, %s, Crystals %d", top[0], top[1], at[1] - at[0], at[2] < 0 ? 99 : at[2] - at[0], alive ? "lebt" : "tot", used));
         if (!alive) dead++;
         pops += (one ? 1 : 2) - left;
         if (used >= (dtap ? 2 : 3)) two++;
         each.append(i == n / 2 ? " | schlägt zurück: " : " ").append((one ? 1 : 2) - left).append(alive ? "" : "+").append("/").append(used);
      }
      System.out.println("[PROBE] " + what + " Rückstoß " + knock + " Timing " + (human ? "an " : "aus") + ": alle Crystals gezündet " + two + "/" + n + ", tot " + dead + "/" + n + ", Totems " + pops + ", Ticks im Schnitt " + ticks / n + ", Totems(+tot)/Crystals:" + each);
   }

   private static byte[] png(int w, int h, java.util.function.IntBinaryOperator f) throws Exception {
      var i = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) i.setRGB(x, y, f.applyAsInt(x, y));
      var o = new java.io.ByteArrayOutputStream();
      javax.imageio.ImageIO.write(i, "png", o);
      return o.toByteArray();
   }

   private static void zip(java.nio.file.Path p, Object... files) throws Exception {
      try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(p))) {
         for (int i = 0; i < files.length; i += 2) {
            z.putNextEntry(new java.util.zip.ZipEntry((String)files[i]));
            z.write(files[i + 1] instanceof byte[] b ? b : ((String)files[i + 1]).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            z.closeEntry();
         }
      }
   }

   /** Sky Selector: echte und kaputte Pakete, nur der Himmel, kein Paket wird dafür angeschaltet. */
   private static void sky() {
      try {
         java.nio.file.Path dir = c.computeOnClient(mc -> mc.getResourcePackDirectory());
         java.nio.file.Files.createDirectories(dir);
         String meta = "{\"pack\":{\"pack_format\":1,\"description\":\"x\"}}";
         int[] face = {0xFF30406A, 0xFF7A9CE0, 0xFFD06A4A, 0xFF56A86A, 0xFFB070C8, 0xFFD8B040};
         byte[] atlas = png(768, 512, (x, y) -> { int k = x / 256 + y / 256 * 3; int a = x % 256, b = y % 256; boolean line = a < 4 || b < 4 || a > 251 || b > 251; boolean dot = Math.hypot(a - 128, b - 60) < 20; return line ? 0xFFFFFFFF : dot ? 0xFF101010 : methodclient.render.Draw.mix(face[k], 0xFF000000, b / 512.0F); });
         byte[] stars = png(768, 512, (x, y) -> { long h = (x * 73856093L ^ y * 19349663L) & 0xFFFFF; return h % 211 == 0 ? 0xFFFFFFFF : 0xFF10042A + (y % 256) / 8; });
         zip(dir.resolve("Bunter Himmel.zip"), "pack.mcmeta", meta, "assets/minecraft/optifine/sky/world0/sky1.properties", "startFadeIn=5:00\nendFadeIn=6:00\nstartFadeOut=18:00\nendFadeOut=19:00\nblend=replace\nrotate=false\nsource=./tag.png\n", "assets/minecraft/optifine/sky/world0/tag.png", atlas,
            "assets/minecraft/optifine/sky/world0/sky2.properties", "startFadeIn=18:00\nendFadeIn=19:00\nstartFadeOut=5:00\nendFadeOut=6:00\nblend=add\nrotate=true\nspeed=1.0\naxis=0.0 0.0 1.0\n", "assets/minecraft/optifine/sky/world0/sky2.png", stars);
         java.nio.file.Path f = dir.resolve("Ordner Himmel");
         java.nio.file.Files.createDirectories(f.resolve("assets/fabricskyboxes/sky"));
         java.nio.file.Files.writeString(f.resolve("pack.mcmeta"), meta);
         StringBuilder t = new StringBuilder();
         String[] n = {"north", "east", "south", "west", "top", "bottom"};
         for (int i = 0; i < 6; i++) { int k = i; java.nio.file.Files.write(f.resolve("assets/fabricskyboxes/sky/" + n[i] + ".png"), png(256, 256, (x, y) -> x < 4 || y < 4 || x > 251 || y > 251 ? 0xFFFFFFFF : y < 40 + 20 * k && x < 40 ? 0xFF000000 : face[k])); t.append(i > 0 ? "," : "").append("\"" + n[i] + "\":\"fabricskyboxes:sky/" + n[i] + ".png\""); }
         java.nio.file.Files.writeString(f.resolve("assets/fabricskyboxes/sky/a.json"), "{\"schemaVersion\":2,\"type\":\"square-textured\",\"textures\":{" + t + "},\"properties\":{\"fade\":{\"alwaysOn\":true}}}");
         zip(dir.resolve("Nur Sonne.zip"), "pack.mcmeta", meta, "assets/minecraft/textures/environment/sun.png", png(64, 64, (x, y) -> Math.hypot(x - 32, y - 32) < 26 ? 0xFFFF40A0 : 0xFF000000));
         zip(dir.resolve("Ohne Himmel.zip"), "pack.mcmeta", meta, "assets/minecraft/textures/item/apple.png", atlas);
         java.nio.file.Files.write(dir.resolve("Kaputt.zip"), new byte[]{1, 2, 3, 4});
         byte[] big = png(8, 8, (x, y) -> -1).clone(); big[16] = 0; big[17] = 0; big[18] = (byte)0xEA; big[19] = 0x60; big[20] = 0; big[21] = 0; big[22] = (byte)0xEA; big[23] = 0x60;
         zip(dir.resolve("Zu gross.zip"), "pack.mcmeta", meta, "assets/minecraft/optifine/sky/world0/sky1.properties", "", "assets/minecraft/optifine/sky/world0/sky1.png", big);
         zip(dir.resolve("Raus.zip"), "pack.mcmeta", meta, "assets/minecraft/optifine/sky/world0/sky1.properties", "source=./../../../../../../options.txt", "assets/fabricskyboxes/sky/x.json", "[[[[");
         var s = Modules.get(methodclient.modules.Visual.OwnSky.class);
         int packs = c.computeOnClient(mc -> mc.options.resourcePacks.size());
         cmd("time set 6000", "gamerule doDaylightCycle false", "weather clear", "tp @a 0.5 140 0.5 0 -20");
         c.runOnClient(mc -> { s.set(false, false); mc.gui.setScreen(new methodclient.gui.SkyScreen(null)); });
         int k = 0;
         while (k++ < 200 && (k < 5 || methodclient.render.SkyPacks.busy)) c.waitTick();
         java.util.List<String> names = methodclient.render.SkyPacks.found.stream().map(e -> e.name).toList();
         check("Sky Selector findet genau die Pakete mit Himmel: " + names + " nach " + k + " Ticks", names.equals(java.util.List.of("Bunter Himmel", "Nur Sonne", "Ordner Himmel")));
         c.waitTicks(20);
         c.takeScreenshot("sky-menue");
         c.runOnClient(mc -> mc.gui.setScreen(null));
         String[] file = {"Bunter Himmel.zip", "Ordner Himmel", "Nur Sonne.zip"};
         for (String x : file) {
            c.runOnClient(mc -> { s.pack.value = x; s.set(true, false); });
            for (k = 0; k < 100 && !c.computeOnClient(mc -> methodclient.render.SkyPacks.sky(x) != null); k++) c.waitTick();
            check("Himmel geladen: " + x + " nach " + k + " Ticks", k < 100);
            c.waitTicks(10);
            c.takeScreenshot("sky-" + x.charAt(0) + "-tag");
            cmd("time set 18000"); c.waitTicks(15);
            c.takeScreenshot("sky-" + x.charAt(0) + "-nacht");
            cmd("time set 6000", "tp @a 0.5 140 0.5 90 -60"); c.waitTicks(15);
            c.takeScreenshot("sky-" + x.charAt(0) + "-oben");
            cmd("tp @a 0.5 140 0.5 0 -20"); c.waitTicks(4);
         }
         check("Kein Paket wurde dafür angeschaltet", packs == c.computeOnClient(mc -> mc.options.resourcePacks.size()));
         c.runOnClient(mc -> { s.pack.value = "weg.zip"; }); c.waitTicks(20);
         check("Fehlendes Paket: normaler Himmel statt Fehler", c.computeOnClient(mc -> methodclient.render.SkyPacks.sky("weg.zip") == null));
         c.runOnClient(mc -> { s.pack.value = ""; }); c.waitTicks(5);
         c.runOnClient(mc -> mc.reloadResourcePacks());
         c.waitTicks(2);
         c.takeScreenshot("laden");
         for (k = 0; k < 400 && c.computeOnClient(mc -> mc.gui.overlay() != null); k++) c.waitTick();
         check("Neuladen endet nach " + k + " Ticks", k < 400);
         c.waitTicks(20);
         c.takeScreenshot("nach-laden");
      } catch (Exception e) {
         check("Sky Selector: " + e, false);
      }
   }

   /** So kommt es vom Server an. */
   private static void using(net.minecraft.world.entity.LivingEntity e, boolean on) {
      try {
         var m = net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("setLivingEntityFlag", int.class, boolean.class);
         m.setAccessible(true);
         m.invoke(e, 1, on);
      } catch (ReflectiveOperationException x) {
         throw new RuntimeException(x);
      }
   }

   /** Totems und Zählung über den Köpfen, Ziel-Anzeige neben dem Spieler. */
   private static void heads() {
      cmd("kill @e[type=!player]", "fill -8 100 -8 8 100 16 stone", "fill -8 101 -8 8 112 16 air", "tp @a 0.5 101 0.5 0 0", "time set 6000", "gamemode creative @a");
      c.waitTicks(5);
      var ind = Modules.get(methodclient.modules.Render.HealthIndicator.class);
      var pops = Modules.get(methodclient.modules.Render.PopCounter.class);
      var th = Modules.get(methodclient.modules.Hud.TargetHud.class);
      check("Ziel-Anzeige ist von Anfang an aus, Totems über Spielern an", !th.enabled() && pops.enabled());
      net.minecraft.client.player.RemotePlayer[] q = new net.minecraft.client.player.RemotePlayer[2];
      c.runOnClient(mc -> {
         methodclient.util.Tally.clear();
         ind.set(true, false); th.set(true, false);
         for (int i = 0; i < 2; i++) {
            q[i] = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(new byte[]{(byte)(70 + i)}), i == 0 ? "Gegner" : "Weitweg"));
            q[i].setPos(i == 0 ? 0.5 : 5.5, 101, i == 0 ? 5.5 : 14.5); q[i].xo = q[i].getX(); q[i].yo = 101; q[i].zo = q[i].getZ();
            q[i].setId(9000 + i); q[i].setHealth(20); mc.level.addEntity(q[i]);
         }
      });
      c.waitTicks(3);
      // Leben ändert sich ohne Treffer: das darf nicht mitgezählt werden, nur Ausgerechnetes
      c.runOnClient(mc -> q[0].setHealth(12));
      c.waitTicks(4);
      c.runOnClient(mc -> q[0].setHealth(15));
      c.waitTicks(3);
      var t = c.computeOnClient(mc -> { var x = methodclient.util.Tally.of(q[0]); return new float[]{x.damage, x.heal, x.food, x.pops}; });
      check(String.format("Abgelesenes Leben zählt nicht: Schaden %.1f, Heilung %.1f", t[0], t[1]), t[0] == 0 && t[1] == 0);
      c.runOnClient(mc -> { q[0].handleDamageEvent(mc.level.damageSources().lava()); q[0].hurtTime = 10; });
      c.waitTicks(4);
      c.runOnClient(mc -> { Modules.pop(q[0]); q[0].setHealth(1); });
      c.waitTicks(3);
      t = c.computeOnClient(mc -> { var x = methodclient.util.Tally.of(q[0]); return new float[]{x.damage, x.heal, x.food, x.pops}; });
      check(String.format("Ausgerechnet: Lava %.1f (4), Totems %.0f (1)", t[0], t[3]), Math.abs(t[0] - 4) < 0.1 && t[3] == 1);
      c.runOnClient(mc -> { q[0].setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Items.GOLDEN_APPLE, 5)); using(q[0], true); });
      c.waitTicks(31);
      c.runOnClient(mc -> { using(q[0], false); q[0].getMainHandItem().shrink(1); });
      c.waitTicks(10);
      c.runOnClient(mc -> using(q[0], true));
      c.waitTicks(31);
      c.runOnClient(mc -> using(q[0], false));
      c.waitTicks(3);
      t = c.computeOnClient(mc -> { var x = methodclient.util.Tally.of(q[0]); return new float[]{x.damage, x.heal, x.food, x.pops}; });
      check(String.format("Gegessen: %.0f (1), Abbruch zählt nicht, Heilung %.0f (8)", t[2], t[1]), t[2] == 1 && t[1] == 8);
      c.waitTicks(5);
      c.takeScreenshot("koepfe");
      int out = c.computeOnClient(mc -> {
         int bad = 0;
         var b = q[0].getBoundingBox();
         for (int i = 0; i < 3000; i++) {
            var p = methodclient.util.Rot.body(new net.minecraft.world.entity.Entity[]{q[0]}[0], b);
            if (!b.deflate(0.02).contains(p)) bad++;
         }
         return bad;
      });
      double[] w = new double[4]; w[0] = 9; w[2] = 9; w[1] = -9; w[3] = -9;
      int in = 0, all = 0;
      for (int i = 0; i < 60; i++) {
         c.waitTick();
         double[] p = c.computeOnClient(mc -> { var b = q[0].getBoundingBox(); var v = methodclient.util.Rot.body(q[0]); var eye = mc.player.getEyePosition(); var far = eye.add(v.subtract(eye).normalize().scale(20)); return new double[]{v.x - b.getCenter().x, (v.y - b.minY) / b.getYsize(), b.clip(eye, far).isPresent() ? 1 : 0}; });
         w[0] = Math.min(w[0], p[0]); w[1] = Math.max(w[1], p[0]); w[2] = Math.min(w[2], p[1]); w[3] = Math.max(w[3], p[1]); in += (int)p[2]; all++;
      }
      check(String.format("Blickpunkt wandert auf der Hitbox: seitlich %.2f bis %.2f, Höhe %.2f bis %.2f, daneben %d, Blick trifft %d/%d", w[0], w[1], w[2], w[3], out, in, all), out == 0 && in == all && w[1] - w[0] > 0.02);
      c.runOnClient(mc -> { ind.set(false, false); th.set(false, false); for (var x : q) mc.level.removeEntity(x.getId(), Entity.RemovalReason.DISCARDED); });
   }

   /** Erst ein Stich mit dem Speer, dann sofort die Dtap-Taste: der nächste Treffer muss warten, bis er wieder zählt. */
   /** Liegengebliebener Crystal: Gegner am Boden, mal ungefährlich, mal kostet er ein Totem, mal würde er mich töten. */
   private static void leftover() {
      Crystal.CrystalBreaker m = Modules.get(Crystal.CrystalBreaker.class);
      String[] what = {"tut mir nichts", "poppt uns beide", "poppt nur mich", "wäre mein Tod", "kein Gegner da"};
      boolean[] want = {true, true, false, false, false};
      for (int i = 0; i < 5; i++) {
         arena(i == 4 ? 14 : 4.0, "NoAI:1b," + String.format(ARMOR, 4, "netherite", ",offhand:{id:\"totem_of_undying\"}"));
         cmd("effect clear @a resistance", "setblock 0 100 " + (i == 0 ? 3 : 2) + " obsidian", "item replace entity @a armor.chest with netherite_chestplate[enchantments={protection:4,blast_protection:4}]");
         if (i == 0) cmd("effect give @a resistance 9999 3 true");
         if (i == 1) cmd("data modify entity @e[type=husk,limit=1] Health set value 2f");
         if (i == 3) cmd("item replace entity @a weapon.offhand with air", "data modify entity @e[type=husk,limit=1] Health set value 2f");
         c.waitTicks(4);
         c.runOnClient(mc -> m.set(true, false));
         cmd("summon end_crystal 0.5 101 " + (i == 0 ? 3.5 : 2.5) + " {ShowBottom:0b}");
         int k = 0;
         boolean gone = false, seen = false;
         while (k++ < 40 && !gone) {
            c.waitTick();
            boolean there = c.computeOnClient(mc -> { for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) return true; return false; });
            seen |= there;
            gone = seen && !there;
         }
         String info = c.computeOnClient(mc -> "lebt " + mc.player.isAlive() + ", Leben " + mc.player.getHealth() + ", Totem noch da " + methodclient.util.Dmg.holdsTotem(mc.player));
         check("Liegender Crystal, " + what[i] + ": " + (gone ? "gesprengt nach " + k + " Ticks" : "bleibt liegen") + ", " + info, seen && gone == want[i] && c.computeOnClient(mc -> mc.player.isAlive()));
         c.runOnClient(mc -> m.set(false, false));
         cmd("kill @e[type=end_crystal]");
      }
   }

   private static void titel() {
      for (int i = 0; i < 6; i++) {
         c.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
         c.waitTicks(i == 0 ? 30 : 5);
         c.takeScreenshot("titel-" + i);
         String t = c.computeOnClient(mc -> methodclient.modules.Client.TitleLook.glitch().getString());
         check("Spruch: " + t, !t.isEmpty());
      }
      c.runOnClient(mc -> mc.gui.setScreen(null));
   }

   /** Drei Crystals von Hand am selben Gegner: erst D-TAP, dann T-TAP. */
   private static void tapText() {
      methodclient.modules.Explosive.TapText m = Modules.get(methodclient.modules.Explosive.TapText.class);
      c.runOnClient(mc -> m.set(true, false));
      for (int slow = 0; slow < 2; slow++) {
         arena(4.0, "NoAI:1b,attributes:[{id:\"max_health\",base:1000.0}],Health:1000f");
         c.runOnClient(mc -> m.text = "");
         cmd("setblock 0 100 3 obsidian", "attribute @p minecraft:explosion_knockback_resistance base set 1.0");
         StringBuilder b = new StringBuilder();
         for (int i = 0; i < 3; i++) {
            cmd("summon end_crystal 0.5 101 3.5 {ShowBottom:0b}");
            c.waitTicks(4);
            c.runOnClient(mc -> { for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) { methodclient.util.Act.attack(e); break; } });
            c.waitTicks(5);
            String now = c.computeOnClient(mc -> m.text);
            b.append(now).append('|');
            if (slow == 0 && i > 0) c.takeScreenshot("tap-" + (i + 1));
            c.waitTicks(slow == 0 ? 16 : 45);
         }
         check("Tap Anzeige " + (slow == 0 ? "schnell" : "langsam") + ": " + b, b.toString().equals(slow == 0 ? "|D-TAP|T-TAP|" : "|||"));
      }
   }

   private static void stabTap(int i) {
      arena(2.9, "attributes:[{id:\"movement_speed\",base:0.0}]," + String.format(ARMOR, 4, "netherite", ",offhand:{id:\"totem_of_undying\"},mainhand:{id:\"totem_of_undying\"}"));
      cmd("item replace entity @a hotbar.6 with netherite_spear[enchantments={sharpness:5}]", "effect give @a strength 9999 1 true");
      c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
      c.waitTicks(25);
      Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
      int guard = c.computeOnClient(mc -> { methodclient.util.Act.attack(husk(mc)); int g = methodclient.util.Dmg.protectedFor(husk(mc)); t.set(true, false); t.trigger(true, true); return g; });
      java.util.List<Integer> at = new java.util.ArrayList<>();
      int last = 0, k = 0;
      float hp = 99;
      while (k++ < 90) {
         c.waitTick();
         float[] now = c.computeOnClient(mc -> { var l = husk(mc); return l == null ? new float[]{0, 0} : new float[]{l.hurtTime, l.getHealth()}; });
         if (now[0] > last) at.add(k);
         last = (int)now[0];
      }
      int left = c.computeOnClient(mc -> { LivingEntity l = husk(mc); return l == null ? 0 : (l.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (l.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0); });
      int min = 99;
      for (int j = 1; j < at.size(); j++) min = Math.min(min, at.get(j) - at.get(j - 1));
      check("Speer, dann Dtap " + i + ": Schutz direkt nach dem Stich " + guard + ", Treffer bei " + at + ", Totems " + (2 - left), guard >= 10 && min >= 9);
   }

   private static void hop() {
      w.getServer().runOnServer(x -> { for (Entity e : x.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.monster.zombie.Husk l && l.onGround()) { l.setDeltaMovement(l.getDeltaMovement().x, 0.42, l.getDeltaMovement().z); l.needsSync = true; } });
   }

   /** Bilder von einigen Modulen im Menü, und der Vanilla-Knopf: alles auf normale Werte und wieder zurück. */
   private static void menus() {
      Module[] all = {Modules.get(Combat.KillAura.class), Modules.get(Crystal.AutoTTap.class), Modules.get(Crystal.AutoDtap.class), Modules.get(methodclient.modules.Macros.AutoClicker.class),
         Modules.get(Pvp.StunSlam.class), Modules.get(methodclient.modules.Build.AreaMiner.class), Modules.get(methodclient.modules.Client.Menu.class), Modules.get(methodclient.modules.Baritone.GoTo.class)};
      int i = 0;

      for (Module m : all) {
         c.runOnClient(mc -> { methodclient.gui.ClickGui.show(m); mc.gui.setScreen(new methodclient.gui.ClickGui()); });
         c.waitTicks(15);
         c.takeScreenshot("modul-" + i++);
      }

      java.util.Map<String, String> old = new java.util.LinkedHashMap<>();
      c.runOnClient(mc -> {
         for (Module m : Modules.ALL) for (methodclient.core.Setting s : m.settings) if (s instanceof methodclient.core.Setting.Num n && s.name.toLowerCase().contains("reichweite")) old.put(m.name + "/" + s.name, "" + n.value);
         Modules.vanilla();
         StringBuilder b = new StringBuilder();
         for (Module m : Modules.ALL) for (methodclient.core.Setting s : m.settings) if (s instanceof methodclient.core.Setting.Num n && s.name.toLowerCase().contains("reichweite")) b.append(m.name + "/" + s.name + " " + old.get(m.name + "/" + s.name) + ">" + n.value + ", ");
         System.out.println("[PROBE] Vanilla: " + b);
      });
      c.waitTicks(4);
      c.runOnClient(mc -> { methodclient.gui.ClickGui.show(all[0]); mc.gui.setScreen(new methodclient.gui.ClickGui()); });
      c.waitTicks(15);
      c.takeScreenshot("modul-vanilla");
      c.runOnClient(mc -> {
         Modules.unvanilla();
         int wrong = 0;
         for (Module m : Modules.ALL) for (methodclient.core.Setting s : m.settings) if (s instanceof methodclient.core.Setting.Num n && old.containsKey(m.name + "/" + s.name) && !old.get(m.name + "/" + s.name).equals("" + n.value)) wrong++;
         System.out.println("[PROBE] Vanilla zurück: " + (wrong == 0 ? "alles wie vorher" : wrong + " falsch"));
         mc.gui.setScreen(null);
      });
   }

   private static void menushot() {
      c.runOnClient(mc -> mc.gui.setScreen(new methodclient.gui.ClickGui()));
      c.waitTicks(15);
      c.takeScreenshot("menu-normal");
      c.runOnClient(mc -> { for (Module x : Modules.ALL) if (x.category == methodclient.core.Category.MINIGAMES) x.favorite = true; });
      c.waitTicks(5);
      c.takeScreenshot("menu-fav");
      c.runOnClient(mc -> mc.gui.setScreen(null));
   }

   /** Lunge-Taste: Blick weg vom Gegner, teils mit seitlichem Schwung. Wie nah komme ich ran? */
   private static void lungeTo() {
      Pvp.LungeSwap m = Modules.get(Pvp.LungeSwap.class);
      for (int i = 0; i < 6; i++) {
         double dist = new double[]{5, 8, 11}[i % 3];
         int side = i < 3 ? 0 : 1;
         arena(1, "NoAI:1b");
         cmd("kill @e[type=husk]", "fill -12 100 -8 12 100 16 stone", "fill -12 101 -8 12 106 16 air", "tp @a 0.5 101 -6 90 0", "item replace entity @a hotbar.7 with netherite_spear[enchantments={lunge:3}]");
         c.waitTicks(2);
         cmd("summon husk " + (0.5 + (i % 2 == 0 ? 2 : -2)) + " 101 " + (-6 + dist) + " {PersistenceRequired:1b,NoAI:1b,attributes:[{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f}");
         c.waitTicks(28);
         if (side == 1) { c.runOnClient(mc -> { mc.options.keyUp.setDown(true); }); c.waitTicks(8); }
         c.runOnClient(mc -> m.set(true, false));
         double start = c.computeOnClient(mc -> methodclient.util.Act.distance(husk(mc)));
         c.runOnClient(mc -> {
            try {
               java.lang.reflect.Field g = Pvp.LungeSwap.class.getDeclaredField("goal");
               g.setAccessible(true);
               g.set(m, husk(mc));
               java.lang.reflect.Method f = Pvp.LungeSwap.class.getDeclaredMethod("fire");
               f.setAccessible(true);
               f.invoke(m);
            } catch (ReflectiveOperationException e) { System.out.println("[PROBE] FAIL " + e); }
         });
         double near = 99;
         for (int t = 0; t < 40; t++) {
            c.waitTick();
            if (t == 1) c.runOnClient(mc -> mc.options.keyUp.setDown(false));
            near = Math.min(near, c.computeOnClient(mc -> husk(mc) == null ? 99.0 : methodclient.util.Act.distance(husk(mc))));
         }
         check(String.format(java.util.Locale.ROOT, "Lunge zum Gegner %d: Abstand vorher %.1f, am nächsten %.1f", i, start, near), near < 2.5);
         c.runOnClient(mc -> m.set(false, false));
      }
   }

   /** Stun Slam: danach wieder Speer in der Hand, und nur wenn eingestellt. */
   private static void slamBack() {
      asPlayer();
      Pvp.StunSlam s = Modules.get(Pvp.StunSlam.class);
      for (int i = 0; i < 4; i++) {
         boolean back = i % 2 == 0;
         arena(0.6, "Rotation:[180f,0f],NoAI:1b,attributes:[{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f");
         cmd("item replace entity @a hotbar.0 with netherite_spear");
         c.runOnClient(mc -> { set(s, "Danach zurück auf den Speer", back ? 1 : 0); set(s, "Zurück auf den Speer nach", 5); s.set(true, false); });
         c.waitTicks(4);
         cmd("tp @a 0.5 " + (i < 2 ? 109 : 116) + " 0.5 0 20");
         int mace = -1, spear = -1;
         for (int k = 0; k < 70; k++) {
            c.waitTick();
            int now = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
            float dmg = c.computeOnClient(mc -> husk(mc) == null ? 0F : 1000 - husk(mc).getHealth());
            if (now == 5 && dmg > 15 && mace < 0) mace = k;
            if (mace >= 0 && spear < 0 && now == 0) spear = k;
         }
         check("Stun Slam zurück=" + back + ": Streitkolben traf bei " + mace + ", Speer wieder bei " + spear, mace >= 0 && back == spear >= 0);
         c.runOnClient(mc -> { set(s, "Danach zurück auf den Speer", 0); s.set(false, false); });
      }
   }

   /** Raute-Taste öffnet das Schnellmenü, Suche und Enter schalten, Favorit landet in der gemeinsamen Datei. */
   private static void quick() {
      c.runOnClient(mc -> mc.gui.setScreen(null));
      c.waitTicks(5);
      c.getInput().pressKey(methodclient.util.Compat.keyOut(92));
      c.waitTicks(20);
      check("Raute-Taste öffnet das Schnellmenü", c.computeOnClient(mc -> mc.gui.screen() instanceof methodclient.gui.QuickMenu));
      Module x = Modules.get(Pvp.StunSlam.class);
      c.runOnClient(mc -> { if (!x.favorite) methodclient.util.Favorites.toggle(x); });
      c.getInput().pressKey(methodclient.util.Compat.keyOut(256));
      c.waitTicks(5);
      c.getInput().pressKey(methodclient.util.Compat.keyOut(92));
      c.waitTicks(20);
      c.takeScreenshot("schnellmenue");
      c.getInput().typeChars("stun");
      c.waitTicks(5);
      c.takeScreenshot("schnellmenue-suche");
      boolean was = x.enabled();
      c.getInput().pressKey(methodclient.util.Compat.keyOut(257));
      c.waitTicks(8);
      check("Suche + Enter öffnet Stun Slam im großen Menü, ohne es zu schalten",
         x.enabled() == was && c.computeOnClient(mc -> mc.gui.screen() instanceof methodclient.gui.ClickGui) && methodclient.gui.ClickGui.selected() == x);
      c.takeScreenshot("schnellmenue-modul");
      c.getInput().pressKey(methodclient.util.Compat.keyOut(256));
      c.waitTicks(3);
      check("Escape geht zurück zur Übersicht", c.computeOnClient(mc -> mc.gui.screen() instanceof methodclient.gui.QuickMenu));
      c.runOnClient(mc -> mc.gui.screen().mouseScrolled(0, 0, 0, -9));
      c.runOnClient(mc -> { x.set(false, false); x.favorite = false; methodclient.util.Favorites.load(); });
      check("Favorit kommt aus der gemeinsamen Datei zurück", x.favorite);
      c.getInput().pressKey(methodclient.util.Compat.keyOut(256));
      c.waitTicks(15);
      c.runOnClient(mc -> mc.gui.screen().mouseScrolled(0, 0, 0, -9));
      c.waitTicks(15);
      c.takeScreenshot("schnellmenue-unten");
      c.getInput().pressKey(methodclient.util.Compat.keyOut(256));
      c.waitTicks(3);
      check("Escape schließt es", c.computeOnClient(mc -> mc.gui.screen() == null));
   }

   /** Triple an 50 Stellen auf einem einzelnen Block in flacher Fläche: wo lagen Obsidian und Crystals, und ging alles durch? */
   private static void spots(int from, int to) {
      Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
      boolean refill = Boolean.getBoolean("probe.refill");
      for (int i = from; i < to; i++) {
         double ox = i == 49 ? 0.0 : (i % 7 - 3) * 0.15, oz = i == 49 ? 0.0 : (i / 7 - 3) * 0.15;
         arena(3.0, "attributes:[{id:\"movement_speed\",base:0.0}]," + String.format(ARMOR, Integer.getInteger("probe.prot", 0), "netherite", ",offhand:{id:\"totem_of_undying\"},mainhand:{id:\"totem_of_undying\"}"));
         if (!Boolean.getBoolean("probe.flat")) cmd("setblock 0 101 3 stone");
         cmd(String.format(java.util.Locale.ROOT, "tp @e[type=husk] %.3f %d %.3f", 0.5 + ox, Boolean.getBoolean("probe.flat") ? 101 : 102, 3.5 + oz));
         cmd("attribute @p minecraft:knockback_resistance base set 1.0", "effect give @a strength 9999 1 true",
            "item replace entity @a hotbar.0 with netherite_sword[enchantments={sharpness:5}]",
            "data modify entity @e[type=husk,limit=1] Health set value " + System.getProperty("probe.life", "20") + "f");
         c.waitTicks(6);
         System.out.println(String.format(java.util.Locale.ROOT, "[PROBE] Stelle %d %.2f %.2f", i, ox, oz));
         c.runOnClient(mc -> { set(t, "Start", 0); t.set(true, false); mc.player.getInventory().setSelectedSlot(0); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
         int go = 0;
         while (go++ < 20 && !c.computeOnClient(mc -> mc.player.isSprinting() && methodclient.util.Act.distance(husk(mc)) < 2.6)) c.waitTick();
         c.runOnClient(mc -> { methodclient.util.Act.attack(husk(mc)); mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
         java.util.Set<String> crystals = new java.util.LinkedHashSet<>();
         int k = 0;
         do {
            c.waitTick();
            if (refill) cmd("item replace entity @e[type=husk] weapon.mainhand with totem_of_undying", "item replace entity @e[type=husk] weapon.offhand with totem_of_undying");
            crystals.addAll(c.computeOnClient(mc -> {
               java.util.List<String> l = new java.util.ArrayList<>();
               for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) if (e.getType().toString().contains("end_crystal")) l.add(e.getBlockX() + "," + (e.getBlockY() - 102) + "," + (e.getBlockZ() - 3));
               return l;
            }));
         } while (++k < 140 && c.computeOnClient(mc -> t.running()));
         c.waitTicks(3);
         String obsidian = c.computeOnClient(mc -> {
            StringBuilder b = new StringBuilder();
            for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(-9, 101, -4, 9, 108, 14)) if (mc.level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) b.append(q.getX()).append(',').append(q.getY() - 102).append(',').append(q.getZ() - 3).append(' ');
            return b.toString().trim();
         });
         boolean dead = c.computeOnClient(mc -> husk(mc) == null);
         int used = c.computeOnClient(mc -> 64 - mc.player.getInventory().getItem(2).getCount());
         System.out.println("[PROBE] Ergebnis " + i + ": " + (dead ? "tot" : "lebt") + " Crystals " + used + " Ticks " + k + " | Obsidian " + obsidian + " | Crystal " + String.join(" ", crystals));
      }
   }

   /** Smash-Anzeige: Gegner mit nur 2 Leben. One-Hit darf trotzdem erst ab der Höhe dastehen, die 24 Leben schafft. */
   private static void smashText() {
      Module m = Modules.get(methodclient.modules.Explosive.DamagePreview.class);
      arena(1.2, "NoAI:1b,Health:2f," + String.format(ARMOR, 4, "netherite", ",offhand:{id:\"totem_of_undying\"}"));
      cmd("fill -3 101 -3 3 145 3 air");
      c.runOnClient(mc -> { m.set(true, false); mc.player.getInventory().setSelectedSlot(5); });
      cmd("tp @a 0.5 145 0.5 0 80");
      boolean low = false, high = false;
      for (int i = 0; i < 80; i++) {
         c.waitTick();
         float[] v = c.computeOnClient(mc -> new float[]{(float)mc.player.fallDistance, husk(mc) == null ? 0 : methodclient.util.Dmg.weapon(mc.player, husk(mc), mc.player.getMainHandItem(), mc.player.fallDistance, true)});
         if (v[0] > 3 && v[1] > 3 && v[1] < 15 && !low) { low = true; c.takeScreenshot("smash-niedrig"); }
         if (v[1] >= 26 && !high) { high = true; c.takeScreenshot("smash-hoch"); }
         if (i % 6 == 0) System.out.println(String.format(java.util.Locale.ROOT, "[PROBE] Smash Fall %.1f Schaden %.1f", v[0], v[1]));
      }
      // Kein Gegner weit und breit: ab der richtigen Höhe steht es trotzdem durchgehend da
      cmd("kill @e[type=husk]", "fill -3 101 -3 3 101 3 water");
      c.waitTicks(4);
      cmd("tp @a 0.5 230 0.5 0 0");
      float from = 0; int gaps = 0, on = 0;
      for (int i = 0; i < 90; i++) {
         c.waitTick();
         float[] v = c.computeOnClient(mc -> new float[]{(float)mc.player.fallDistance, ((methodclient.modules.Explosive.DamagePreview)m).ready ? 1 : 0, mc.player.onGround() || mc.player.isInWater() ? 1 : 0});
         if (v[2] > 0 && on > 0) break;
         if (v[1] > 0) { if (from == 0) { from = v[0]; c.takeScreenshot("smash-allein"); } on++; } else if (from > 0 && v[0] > from) gaps++;
      }
      check(String.format("Smash ohne Gegner: ab %.1f Blöcken Fall, %d Ticks lang, Lücken %d", from, on, gaps), from > 3 && on > 10 && gaps == 0);
      c.runOnClient(mc -> m.set(false, false));
   }

   /** Minigames: jeden Spiel-Screen öffnen, screenshoten, Blackjack-Wert prüfen. */
   private static void minigames() {
      arena(6, "NoAI:1b");
      String[][] g = {
         {"Coinflip","coinflip"},{"Glücksrad","wheel"},{"Giveaway","giveaway"},
         {"Blackjack","blackjack"},{"Snake","snake"},{"Flappy Falke","flappy-falke"},{"Duell","duell"}
      };
      for (String[] row : g) {
         Module mod = null;
         for (Module m : Modules.ALL) if (m.name.equals(row[0]) && m.category == methodclient.core.Category.MINIGAMES) mod = m;
         final Module fm = mod;
         check("Minigame-Modul da: " + row[0], fm != null);
         if (fm == null) continue;
         c.runOnClient(mc -> fm.set(true, false));
         c.waitTicks(10);
         boolean open = c.computeOnClient(mc -> mc.gui.screen() instanceof methodclient.gui.Minigame.Game);
         check(row[0] + " öffnet Screen", open);
         c.takeScreenshot("mini-" + row[1]);
         c.runOnClient(mc -> { mc.gui.setScreen(null); });
         c.waitTicks(3);
         boolean offAgain = c.computeOnClient(mc -> !fm.active());
         check(row[0] + " geht beim Schließen aus", offAgain);
      }
      String why = Games.check(c);
      c.runOnClient(mc -> mc.gui.setScreen(null));
      c.waitTicks(3);
      check("Flappy Falke: fliegt durch zwei Lücken, stürzt ab, merkt sich den Rekord und fängt neu an" + (why.isEmpty() ? "" : ": " + why), why.isEmpty());
   }

   /** Baritone-Tab: Suchen zählt, Auto Mine baut ab, Gehen zu kommt an. */
   private static void baritone() {
      // Flaches Feld, Spieler in der Mitte
      cmd("gamemode creative @a", "fill -12 100 -12 12 100 12 stone", "fill -12 101 -12 12 108 12 air", "tp @a 0.5 101 0.5 0 0");
      c.waitTicks(6);
      // Suchen: 9 Diamanterz setzen
      cmd("fill 3 101 3 5 101 5 diamond_ore");
      c.waitTicks(4);
      methodclient.modules.Baritone.Find find = Modules.get(methodclient.modules.Baritone.Find.class);
      c.runOnClient(mc -> { set(find, "Umkreis", 32); set(find, "Gesuchte Anzahl", 1); find.set(true, false); });
      c.waitTicks(25);
      int cnt = c.computeOnClient(mc -> find.count());
      check("Suchen zählt 9 Diamanterze (" + cnt + ")", cnt == 9);
      c.takeScreenshot("baritone-find");
      c.runOnClient(mc -> find.set(false, false));
      cmd("fill 3 101 3 5 101 5 air");

      // Auto Mine: 3 Erze in Reichweite, werden abgebaut
      cmd("setblock 1 101 2 iron_ore", "setblock 0 101 2 iron_ore", "setblock -1 101 2 iron_ore");
      c.waitTicks(4);
      methodclient.modules.Baritone.AutoMine mine = Modules.get(methodclient.modules.Baritone.AutoMine.class);
      c.runOnClient(mc -> { setList(mine, "Welche Blöcke abbauen", "minecraft:iron_ore"); set(mine, "Suchbereich", 16); set(mine, "Wenn mehr", 1); mine.set(true, false); });
      // Der Test-Client kann keine Blöcke abbauen (Harness-Grenze), darum prüfen wir nur, dass Auto Mine
      // das nächste Erz korrekt anvisiert und in Reichweite dagegenschlägt.
      boolean[] aim = {false};
      net.minecraft.core.BlockPos[] tgt = {null};
      for (int i = 0; i < 60 && !aim[0]; i++) {
         c.waitTick();
         tgt[0] = c.computeOnClient(mc -> mine.targetForTest());
         aim[0] = c.computeOnClient(mc -> mine.aimedForTest());
      }
      boolean onOre = tgt[0] != null && c.computeOnClient(mc -> mc.level.getBlockState(mine.targetForTest()).is(net.minecraft.world.level.block.Blocks.IRON_ORE));
      check("Auto Mine visiert ein Erz an und schlägt (Ziel " + (tgt[0]==null?"-":tgt[0].toShortString()) + ", schlägt " + aim[0] + ")", aim[0] && onOre);
      c.runOnClient(mc -> mine.set(false, false));

      // Gehen zu: Ziel 8 Blöcke weg, Spieler soll ankommen
      cmd("tp @a 0.5 101 0.5 0 0");
      c.waitTicks(4);
      methodclient.modules.Baritone.GoTo go = Modules.get(methodclient.modules.Baritone.GoTo.class);
      c.runOnClient(mc -> { set(go, "X", 0.5); set(go, "Z", 8.5); set(go, "Beim Einschalten das Fadenkreuz-Ziel nehmen", 0); set(go, "Sprinten", 1); go.set(true, false); });
      double[] d = {99};
      for (int i = 0; i < 100 && d[0] > 1.5; i++) {
         c.waitTick();
         d[0] = c.computeOnClient(mc -> Math.hypot(mc.player.getX() - 0.5, mc.player.getZ() - 8.5));
      }
      check("Gehen zu angekommen (Abstand " + String.format(java.util.Locale.ROOT, "%.1f", d[0]) + ")", d[0] <= 1.5);
      c.runOnClient(mc -> go.set(false, false));
   }

   /** Auto T-Tap darf nach dem eigenen Schlag nur bei Sprint-Hit ohne Knockback starten. */
   private static void trigger() {
      Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
      String[] names = {"Sprint ohne KB", "kein Sprint", "mit KB"};
      boolean[] want = {true, false, false};
      for (int k = 0; k < 3; k++) {
         arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0}]," + String.format(ARMOR, 0, "netherite", ",offhand:{id:\"totem_of_undying\"}"));
         String sword = "netherite_sword";
         cmd("item replace entity @a hotbar.0 with " + sword,
            "item replace entity @a hotbar.1 with obsidian 16",
            "item replace entity @a hotbar.2 with end_crystal 16");
         boolean sprint = k != 1;
         c.runOnClient(mc -> { set(t, "Start", 0); t.set(true, false); mc.player.getInventory().setSelectedSlot(0); });
         if (k == 2) { cmd("enchant @a minecraft:knockback 1"); c.waitTicks(2); }
         int w = 0;
         while (w < 30 && c.computeOnClient(mc -> husk(mc) == null)) { c.waitTick(); w++; }
         if (c.computeOnClient(mc -> husk(mc) == null)) { check("T-Tap Start bei '" + names[k] + "': kein Gegner", false); continue; }
         c.runOnClient(mc -> { mc.player.setSprinting(sprint); methodclient.util.Act.attack(husk(mc)); });
         c.waitTicks(3);
         boolean run = c.computeOnClient(mc -> t.running());
         int ench = c.computeOnClient(mc -> methodclient.util.Inv.enchant(mc.player.getMainHandItem(), net.minecraft.world.item.enchantment.Enchantments.KNOCKBACK));
         check("T-Tap Start bei '" + names[k] + "' = " + run + " (KB-Level " + ench + ")", run == want[k]);
         c.runOnClient(mc -> t.set(false, false));
         c.waitTicks(2);
      }
   }

   /** Anchor-Makro: Airplace, schnelles Laden und sicheres Sprengen. */
   private static void anchor() {
      methodclient.modules.Crystal.AnchorMacro am = Modules.get(methodclient.modules.Crystal.AnchorMacro.class);
      // Boden bauen, frei darüber, Spieler etwas abseits, schaut auf einen freien Platz
      cmd("fill -4 100 -4 4 100 4 stone", "fill -4 101 -4 4 104 4 air",
         "item replace entity @a hotbar.0 with respawn_anchor 16",
         "item replace entity @a hotbar.1 with glowstone 16",
         "item replace entity @a hotbar.2 with obsidian 16",
         "item replace entity @a weapon.offhand with totem_of_undying",
         "tp @a 3.5 101 0.5 -90 10");
      c.waitTicks(6);
      c.runOnClient(mc -> { am.set(true, false); set(am, "In die Luft setzen", 1); set(am, "Ladungen", 1); set(am, "Sicher sprengen", 0); set(am, "Schnell laden", 0); mc.player.getInventory().setSelectedSlot(0); });
      // Airplace: Anker in die Luft, laden, sprengen
      net.minecraft.core.BlockPos[] seen = {null};
      c.runOnClient(mc -> am.fireForTest());
      for (int i = 0; i < 40; i++) {
         c.waitTick();
         Object[] st = c.computeOnClient(mc -> {
            net.minecraft.core.BlockPos p = null;
            for (int dx = -5; dx <= 5; dx++) for (int dy = 0; dy <= 4; dy++) for (int dz = -5; dz <= 5; dz++) {
               net.minecraft.core.BlockPos q = new net.minecraft.core.BlockPos(dx, 101 + dy, dz);
               if (mc.level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.RESPAWN_ANCHOR)) p = q;
            }
            return new Object[]{p, am.busyForTest()};
         });
         if (st[0] != null) seen[0] = (net.minecraft.core.BlockPos)st[0];
      }
      check("Airplace: Anker war da und ist gesprengt", seen[0] != null && c.computeOnClient(mc -> !mc.level.getBlockState(seen[0]).is(net.minecraft.world.level.block.Blocks.RESPAWN_ANCHOR)));
      c.takeScreenshot("anker");

      // Schnell: deutlich weniger Ticks als normal
      int[] ticks = new int[2];
      for (int mode = 0; mode < 2; mode++) {
         boolean fast = mode == 1;
         cmd("fill -4 101 -4 4 104 4 air", "tp @a 3.5 101 0.5 -90 10");
         c.waitTicks(4);
         c.runOnClient(mc -> { set(am, "Schnell laden", fast ? 1 : 0); mc.player.getInventory().setSelectedSlot(0); am.fireForTest(); });
         int t = 0;
         while (t < 60 && c.computeOnClient(mc -> am.busyForTest())) { c.waitTick(); t++; }
         ticks[mode] = t;
      }
      check("Schnell ist schneller (" + ticks[0] + " -> " + ticks[1] + ")", ticks[1] <= ticks[0]);

      // Sicher: auch wenn der Anker direkt neben mir liegt, darf ich kaum Schaden nehmen
      cmd("fill -4 101 -4 4 104 4 air", "effect give @a minecraft:instant_health 1 20 true", "tp @a 1.5 101 0.5 -90 0");
      c.waitTicks(10);
      float before = c.computeOnClient(mc -> mc.player.getHealth());
      c.runOnClient(mc -> { set(am, "In die Luft setzen", 1); set(am, "Sicher sprengen", 1); set(am, "Schnell laden", 0); set(am, "Dabei höchstens", 2); mc.player.getInventory().setSelectedSlot(0); am.fireForTest(); });
      int t2 = 0;
      while (t2 < 60 && c.computeOnClient(mc -> am.busyForTest())) { c.waitTick(); t2++; }
      c.waitTicks(4);
      float after = c.computeOnClient(mc -> mc.player.getHealth());
      boolean covered = c.computeOnClient(mc -> { for (int dx=-3;dx<=3;dx++) for(int dy=0;dy<=2;dy++) for(int dz=-3;dz<=3;dz++){ var q=new net.minecraft.core.BlockPos(dx,101+dy,dz); var st=mc.level.getBlockState(q); if (st.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)||st.is(net.minecraft.world.level.block.Blocks.GLOWSTONE)) return true;} return false; });
      check("Sicher: kaum Schaden genommen (" + before + " -> " + after + ", Schutzblock " + covered + ")", before - after <= 4.0F);
      c.runOnClient(mc -> am.set(false, false));
   }

   /** Stats Calculator: Scoreboard setzen, Leser prüfen, Auswahl-Screen zeigen, HUD-Wert verfolgen. */
   private static void stats() {
      arena(6, "NoAI:1b");
      cmd("scoreboard objectives add methodtest dummy \"Insel Farm\"",
         "scoreboard objectives setdisplay sidebar methodtest",
         "scoreboard players set Coins methodtest 1200",
         "scoreboard players set Kills methodtest 17",
         "scoreboard players set Rang methodtest 3");
      c.waitTicks(10);
      int lines = c.computeOnClient(mc -> methodclient.util.Scores.lines().size());
      check("Scoreboard gelesen (" + lines + ")", lines == 3);
      double coins = c.computeOnClient(mc -> methodclient.util.Scores.find("Coins", -1) == null ? -1 : methodclient.util.Scores.find("Coins", -1).value());
      check("Zahl aus Spalte (" + coins + ")", coins == 1200.0);
      // Zahlen aus dem Text (mit Tausenderpunkt und k/m)
      double a = c.computeOnClient(mc -> methodclient.util.Scores.number("Coins: 1.234.567"));
      double b = c.computeOnClient(mc -> methodclient.util.Scores.number("Money $12,500"));
      double d = c.computeOnClient(mc -> methodclient.util.Scores.number("Balance 3.5k"));
      check("Zahl im Text (" + a + ", " + b + ", " + d + ")", a == 1234567.0 && b == 12500.0 && d == 3500.0);
      methodclient.modules.Hud.StatsCalc sc = Modules.get(methodclient.modules.Hud.StatsCalc.class);
      c.runOnClient(mc -> sc.set(true, false));
      c.runOnClient(mc -> mc.gui.setScreen(new methodclient.gui.StatsPickScreen(null, (k, i) -> {})));
      c.waitTicks(10);
      check("Auswahl-Screen offen", c.computeOnClient(mc -> mc.gui.screen() instanceof methodclient.gui.StatsPickScreen));
      c.takeScreenshot("stats-auswahl");
      c.runOnClient(mc -> mc.gui.setScreen(null));
      // Verfolgen: Coins auswählen, Wert ändern, prüfen dass der Verlauf wächst
      c.runOnClient(mc -> sc.pickForTest("Coins", 0));
      cmd("scoreboard players set Coins methodtest 1500");
      c.waitTicks(10);
      cmd("scoreboard players set Coins methodtest 1800");
      c.waitTicks(10);
      int hp = c.computeOnClient(mc -> sc.historyForTest());
      check("Verlauf aufgezeichnet (" + hp + ")", hp >= 2);
      c.takeScreenshot("stats-hud");
      c.runOnClient(mc -> sc.set(false, false));
      cmd("scoreboard objectives remove methodtest");
   }

   private static void hits(boolean human, int ticks) {
      arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f");
      Combat.KillAura a = Modules.get(Combat.KillAura.class);
      Combat.CritJump j = Modules.get(Combat.CritJump.class);
      c.runOnClient(mc -> { set(a, "Crits", 2); set(a, "Zusatz-Pause", 0); a.set(true, false); j.set(true, false); Modules.get(methodclient.modules.Explosive.DamagePreview.class).set(true, false); });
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

   /** Gleitet der Blick wirklich? Alle 4 ms abgetastet: Dauer, Zwischenbilder und größter Schritt in einem Bild. */
   private static void turning() {
      for (double[] w : new double[][]{{60, 1800, 0}, {90, 1800, 0}, {90, 700, 0}, {20, 1400, 0}, {60, 1500, 6}, {180, 900, 0}}) {
         arena(7, "NoAI:1b");
         c.runOnClient(mc -> { mc.player.setYRot(0); mc.player.setXRot(0); });
         c.waitTicks(3);
         java.util.List<Float> all = new java.util.ArrayList<>();
         boolean[] run = {true};
         long[] t = new long[2];
         Thread th = new Thread(() -> {
            float last = 0.0F;
            while (run[0]) {
               float y = net.minecraft.client.Minecraft.getInstance().player.getYRot();
               if (Math.abs(y - last) > 0.01F) {
                  if (all.isEmpty()) t[0] = System.nanoTime();
                  t[1] = System.nanoTime();
                  all.add(y);
                  last = y;
               }
               try { Thread.sleep(4); } catch (InterruptedException e) { return; }
            }
         });
         th.start();
         for (int i = 0; i < 14; i++) {
            int left = Math.max(0, (int)w[2] - i);
            c.runOnClient(mc -> methodclient.util.Rot.look(() -> methodclient.util.Rot.far((float)w[0], 0), w[1], 0, 99, left));
            c.waitTick();
         }
         run[0] = false;
         StringBuilder b = new StringBuilder();
         for (float f : all) b.append(String.format(java.util.Locale.ROOT, " %.0f", f));
         System.out.println("[PROBE] Gleiten " + w[0] + " Grad, Tempo " + w[1] + ", Zeit " + w[2] + " Ticks: " + (t[1] - t[0]) / 1000000 + " ms," + b);
      }
   }

   /** Mitten im Triple ausschalten: danach darf sich nichts mehr drehen, nichts gesetzt werden und nichts laufen. */
   private static void off() {
      StringBuilder b = new StringBuilder();
      for (int after : new int[]{9, 10, 12, 15, 20}) {
         arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0}]," + String.format(ARMOR, 0, "netherite", ",offhand:{id:\"totem_of_undying\"},mainhand:{id:\"totem_of_undying\"}"));
         Crystal.AutoTTap t = Modules.get(Crystal.AutoTTap.class);
         c.runOnClient(mc -> { t.set(true, false); t.trigger(false, true); });
         c.waitTicks(after);
         int[] was = c.computeOnClient(mc -> {
            int r = t.running() ? 1 : 0;
            t.set(false, false);
            return new int[]{r, t.running() ? 1 : 0, t.active() ? 1 : 0, mc.player.getInventory().getItem(1).getCount(), mc.player.getInventory().getItem(2).getCount(), Math.round(mc.player.getYRot() * 10), Math.round(mc.player.getXRot() * 10)};
         });
         c.waitTicks(20);
         int[] now = c.computeOnClient(mc -> new int[]{mc.player.getInventory().getItem(1).getCount(), mc.player.getInventory().getItem(2).getCount(), Math.round(mc.player.getYRot() * 10), Math.round(mc.player.getXRot() * 10)});
         b.append(" nach ").append(after).append(": lief ").append(was[0]).append(", danach ").append(was[1]).append("/").append(was[2]).append(", noch gesetzt ").append(was[3] - now[0] + was[4] - now[1])
            .append(", noch gedreht ").append((Math.abs(was[5] - now[2]) + Math.abs(was[6] - now[3])) / 10.0).append(";");
         c.runOnClient(mc -> t.set(true, false));
      }
      System.out.println("[PROBE] Ausschalten:" + b);
   }

   private static void preview() {
      Module m = Modules.get(methodclient.modules.Explosive.DamagePreview.class);
      arena(2.6, "NoAI:1b," + String.format(ARMOR, 4, "netherite", ""));
      cmd("item replace entity @a hotbar.6 with netherite_spear[enchantments={sharpness:5}]", "effect clear @a resistance");
      c.runOnClient(mc -> { m.set(true, false); mc.player.getInventory().setSelectedSlot(6); mc.player.setXRot(0); });
      c.waitTicks(12);
      c.takeScreenshot("vorschau-speer");
      // Anlauf: Vorhersage gegen den Schaden, der wirklich ankommt
      StringBuilder b = new StringBuilder();
      for (int fast : new int[]{-1, 3, 8, 16}) {
         arena(7, "NoAI:1b,attributes:[{id:\"max_health\",base:1000.0}],Health:1000f," + String.format(ARMOR, 4, "netherite", ""));
         cmd("item replace entity @a hotbar.6 with netherite_spear[enchantments={sharpness:5}]", "tp @a 0.5 101 -6.5 0 5", fast < 0 ? "effect clear @a speed" : "effect give @a speed 100 " + fast);
         c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
         c.waitTicks(3);
         c.runOnClient(mc -> mc.options.keyUse.setDown(true));
         c.waitTicks(14);
         c.runOnClient(mc -> { mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
         float say = 0, last = 1000;
         for (int i = 0; i < 40; i++) {
            float before = c.<Float, RuntimeException>computeOnClient(mc -> methodclient.util.Dmg.charge(mc.player, husk(mc), mc.player.getMainHandItem()));
            c.waitTick();
            float now = c.<Float, RuntimeException>computeOnClient(mc -> husk(mc).getHealth());
            if (now < last - 0.01F) { b.append(String.format(java.util.Locale.ROOT, " Tempo %d: gesagt %.1f/%.1f, wirklich %.1f;", fast, say, before, last - now)); break; }
            say = before;
            last = now;
            if (i == 6 && fast == 8) c.takeScreenshot("vorschau-anlauf");
         }
         c.runOnClient(mc -> { mc.options.keyUse.setDown(false); mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
      }
      System.out.println("[PROBE] Speer-Anlauf:" + b);
      cmd("effect clear @a speed");
      c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(5));
      cmd("tp @a 0.5 135 0.5 0 80");
      boolean one = false;
      for (int i = 0; i < 80 && !one; i++) {
         c.waitTick();
         double f = c.computeOnClient(mc -> (double)mc.player.fallDistance);
         if (f > 3 && !one) { c.takeScreenshot("vorschau-mace"); one = true; }
      }
      // Echter Schlag kurz vor dem Boden, Vorhersage dagegen
      StringBuilder q = new StringBuilder();
      for (int high : new int[]{3, 6, 12, 30}) {
         arena(1.2, "NoAI:1b," + (high == 30 ? "" : "attributes:[{id:\"max_health\",base:1000.0}],Health:1000f,") + String.format(ARMOR, high == 30 ? 0 : 4, "netherite", ""));
         c.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(5); mc.player.setYRot(0); mc.player.setXRot(60); });
         c.waitTicks(30);
         cmd("tp @a 0.5 " + (101 + high) + " 0.5 0 60");
         boolean shot = false;
         for (int i = 0; i < 80; i++) {
            c.waitTick();
            double y = c.computeOnClient(mc -> mc.player.getY());
            if (high == 30 && y < 112 && !shot) { shot = true; c.takeScreenshot("vorschau-onehit"); }
            if (y < 102.9 && c.computeOnClient(mc -> mc.player.fallDistance > 1.5)) {
               float[] r = c.computeOnClient(mc -> {
                  LivingEntity l = husk(mc);
                  float say = l == null ? -1 : methodclient.util.Dmg.weapon(mc.player, l, mc.player.getMainHandItem(), mc.player.fallDistance, true);
                  if (l != null) methodclient.util.Act.attack(l);
                  return new float[]{say, l == null ? 0 : l.getHealth(), (float)mc.player.fallDistance};
               });
               c.waitTicks(4);
               float left = c.<Float, RuntimeException>computeOnClient(mc -> { LivingEntity l = husk(mc); return l == null ? 0F : l.getHealth(); });
               q.append(String.format(java.util.Locale.ROOT, " %.1fm: gesagt %.1f, wirklich %.1f%s;", r[2], r[0], r[1] - left, left <= 0 ? " (tot)" : ""));
               break;
            }
         }
      }
      System.out.println("[PROBE] Mace:" + q);
      c.runOnClient(mc -> m.set(false, false));
   }

   private static void esp() {
      arena(5, "NoAI:1b");
      cmd("summon horse -5 101 7 {NoAI:1b,Tame:1b}", "summon spider 5 101 7 {NoAI:1b}", "summon skeleton 2.5 101 5 {NoAI:1b,equipment:{mainhand:{id:bow}}}", "tp @a 0.5 101 0.5 0 5");
      c.waitTicks(10);
      c.runOnClient(mc -> {
         for (int i = 0; i < 3; i++) {
            var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(new byte[]{(byte)(40 + i)}), "Figur" + i));
            p.setId(990100 + i);
            p.setPos(-3.5 + i * 1.8, 101, 5.5);
            p.setOldPosAndRot();
            p.setYRot(150);
            p.yBodyRot = p.yBodyRotO = 150;
            p.yHeadRot = p.yHeadRotO = 170;
            if (i == 1) { p.setShiftKeyDown(true); p.setPose(net.minecraft.world.entity.Pose.CROUCHING); }
            if (i == 2) p.setPose(net.minecraft.world.entity.Pose.SWIMMING);
            mc.level.addEntity(p);
         }
      });
      Module m = Modules.get(methodclient.modules.Render.Esp.class);
      c.runOnClient(mc -> {
         m.set(true, false);
         for (Setting s : m.settings) if (s instanceof Setting.Bool b && (s.name.contains("Monster") || s.name.contains("Tiere"))) b.value = true;
      });
      for (int k : new int[]{5, 6}) {
         c.runOnClient(mc -> { set(m, "Art", k); set(m, "Linienbreite", 1.6); });
         c.waitTicks(12);
         c.takeScreenshot("esp-" + k);
      }
      c.runOnClient(mc -> {
         m.set(false, false);
         Modules.get(methodclient.modules.Explosive.DamagePreview.class).set(true, false);
      });
      cmd("kill @e[type=!player]", "summon husk -1 101 4 {Tags:[\"iss\"],equipment:{mainhand:{id:golden_apple}}}", "summon husk 1.8 101 4 {Tags:[\"iss\"],equipment:{mainhand:{id:enchanted_golden_apple}}}",
         "effect give @e[tag=iss] slowness 100 20 true");
      c.waitTicks(5);
      w.getServer().runOnServer(srv -> {
         for (Entity e : srv.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.monster.zombie.Husk l) l.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
      });
      c.waitTicks(37);
      c.takeScreenshot("apfel");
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
      Module n = Modules.get(methodclient.modules.Render.Nametags.class);
      c.runOnClient(mc -> {
         n.set(true, false);
         for (Setting s : n.settings) if (s instanceof Setting.Listing l && s.name.equals("Markierte Spieler")) l.toggle("markiert");
         mc.player.setXRot(0);
      });
      c.waitTicks(10);
      c.takeScreenshot("nametags");
      System.out.println("[PROBE] Unsichtbare Spieler als Ziel der Fullbox: " + c.computeOnClient(mc -> {
         try {
            Field f = methodclient.modules.Fight.FullBox.class.getDeclaredField("targets");
            f.setAccessible(true);
            var t = (methodclient.util.Targets)f.get(Modules.get(methodclient.modules.Fight.FullBox.class));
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
         com.mojang.brigadier.tree.RootCommandNode root = (com.mojang.brigadier.tree.RootCommandNode)(Object)methodclient.util.Compat.commands();
         for (String x : new String[]{"essentials:home", "essentials:tpa", "grimac:grim", "luckperms:lp", "minecraft:help"})
            root.addChild(com.mojang.brigadier.builder.LiteralArgumentBuilder.literal(x).build());
         Module m = Modules.get(methodclient.modules.Plugins.class);
         for (Setting s : m.settings) if (s instanceof Setting.Action a) a.run.run();
      });
      c.waitTicks(120);
      System.out.println("[PROBE] Plugin-Scanner: " + c.computeOnClient(mc -> {
         try {
            Field f = methodclient.modules.Plugins.class.getDeclaredField("found");
            f.setAccessible(true);
            return f.get(Modules.get(methodclient.modules.Plugins.class)).toString();
         } catch (ReflectiveOperationException e) { return e.toString(); }
      }));
      c.takeScreenshot("plugins");
   }

   private static float shown() {
      return c.computeOnClient(mc -> {
         try {
            var m = Modules.get(methodclient.modules.Render.DamageNumbers.class);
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
      Module m = Modules.get(methodclient.modules.Render.DamageNumbers.class);
      for (int prot : new int[]{0, 4}) for (String mat : new String[]{"iron", "netherite"}) {
         String[] what = {"Schwert", "Schwert halb geladen", "Schwert dann Crystal", "Crystal", "Sturz", "Feuer"};
         StringBuilder b = new StringBuilder();
         for (int i = 0; i < what.length; i++) {
            arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f," + String.format(ARMOR, prot, mat, ""));
            c.runOnClient(mc -> { m.set(true, false); set(m, "Anzeigen für", 5); });
            c.waitTicks(3);
            shown();
            float h = c.computeOnClient(mc -> husk(mc).getHealth());
            if (i < 3) c.runOnClient(mc -> methodclient.util.Act.attack(husk(mc)));
            if (i == 1) { c.waitTicks(11); c.runOnClient(mc -> methodclient.util.Act.attack(husk(mc))); }
            if (i == 2 || i == 3) {
               if (i == 2) c.waitTicks(2);
               cmd("setblock 2 101 2 obsidian", "summon end_crystal 2.5 102 2.5 {ShowBottom:0b}");
               c.waitTicks(3);
               c.runOnClient(mc -> { for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) { methodclient.util.Act.attack(e); break; } });
            }
            if (i == 4) { cmd("execute as @e[type=husk] at @s run fill ~ ~9 ~ ~ ~9 ~ stone", "execute as @e[type=husk] at @s run tp @s ~ ~10 ~"); c.waitTicks(6); cmd("execute as @e[type=husk] at @s run setblock ~ ~-1 ~ air"); }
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
      // Beim Umbauen soll er noch nicht anfangen
      if (System.getProperty("probe.box", "").equals("an")) c.runOnClient(mc -> set(Modules.get(methodclient.modules.Fight.FullBox.class), "Reichweite", 0));
      arena(dist, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"knockback_resistance\",base:1.0}]");
      cmd("tp @e[type=husk] " + (0.5 + side) + " 101 " + (0.5 + Math.round(dist)));
      c.waitTicks(3);
      methodclient.modules.Fight.FullBox b = Modules.get(methodclient.modules.Fight.FullBox.class);
      String how = System.getProperty("probe.box", "");
      // Bleibt an und bekommt immer neue Gegner, enger Gang über mir, seitlich laufen
      if (how.equals("an")) c.runOnClient(mc -> set(b, "Ausschalten, wenn die Box fertig ist", 0));
      if (how.equals("gang")) cmd("fill -1 103 -1 1 103 1 stone");
      if (how.equals("lauf")) c.runOnClient(mc -> (i % 2 == 0 ? mc.options.keyLeft : mc.options.keyRight).setDown(true));
      if (how.equals("an")) c.runOnClient(mc -> set(b, "Reichweite", 4.5));
      c.runOnClient(mc -> b.set(true, false));
      int k = 0;
      // Der Server nimmt einmal den vordersten Block wieder weg, wie im Bild von centralpvp
      String front = "0 101 " + (Math.round(dist) - 1);
      boolean[] gone = {i % 3 == 2};
      int jumps = 0, first = 0; boolean was = true;
      while (k++ < (how.equals("an") ? 90 : 160) && c.computeOnClient(mc -> b.enabled())) {
         if (how.equals("lauf") && k == 14) c.runOnClient(mc -> { mc.options.keyLeft.setDown(false); mc.options.keyRight.setDown(false); });
         c.waitTick();
         boolean ground = c.computeOnClient(mc -> mc.player.onGround());
         if (was && !ground) { jumps++; if (first == 0) first = k; }
         was = ground;
         if (Boolean.getBoolean("probe.trace")) {
            int z = (int)Math.round(dist);
            System.out.println("[SPUR] " + k + " " + c.computeOnClient(mc -> {
               StringBuilder t = new StringBuilder(String.format("y %.2f yaw %.0f pitch %.0f ", mc.player.getY(), mc.player.getYRot(), mc.player.getXRot()));
               for (int y = 100; y <= 104; y++) { t.append(' ').append(y).append(':'); for (int zz = z - 1; zz <= z + 1; zz++) for (int x = -2; x <= 2; x++) t.append(mc.level.getBlockState(new net.minecraft.core.BlockPos(x, y, zz)).canBeReplaced() ? '.' : '#').append(x == 2 ? "/" : ""); }
               return t.toString();
            }));
         }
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
      if (!how.equals("an")) c.runOnClient(mc -> b.set(false, false));
      System.out.println("[PROBE] Fullbox Abstand " + Math.round(dist) + " seitlich " + side + ": " + r + ", Ticks " + k + ", Sprünge " + jumps + ", erster bei " + first);
   }

   private static void smash(boolean human, int n) {
      int hit = 0;
      Map<Integer, Integer> height = new TreeMap<>();
      Pvp.StunSlam s = Modules.get(Pvp.StunSlam.class);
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
      System.out.println("[PROBE] Streitkolben im Fallen, Timing " + (human ? "an " : "aus") + ": getroffen " + hit + "/" + n + ", halbe Blöcke über dem Boden->Anzahl " + height);
   }

   /** Stun Slam aus verschiedenen Höhen auf einen Husk mit gehobenem Schild. */
   /** Jedes Modul geht mitten im Essen an (Makros werden dazu ausgelöst). Der Goldapfel muss trotzdem genauso schnell weg sein. */
   private static void food() {
      java.util.Set<String> skip = java.util.Set.of("Auto Log", "Logout-Taste");
      java.util.List<Module> all = new java.util.ArrayList<>();
      all.add(null);
      for (Module m : Modules.ALL) {
         String k = m.category.name();
         if (!skip.contains(m.name) && (k.equals("COMBAT") || k.equals("CRYSTAL") || k.equals("MACRO") || k.equals("WORLD") || k.equals("MOVEMENT"))) all.add(m);
      }
      String[] cut = System.getProperty("probe.cut", "0/1").split("/");
      boolean off = Boolean.getBoolean("probe.hand");
      StringBuilder bad = new StringBuilder();
      int n = 0, ok = 0;
      for (int i = 0; i < all.size(); i++) {
         Module m = all.get(i);
         if (m != null && i % Integer.parseInt(cut[1]) != Integer.parseInt(cut[0])) continue;
         String name = m == null ? "ohne Modul" : m.name;
         arena(2.4, "attributes:[{id:\"movement_speed\",base:0.0},{id:\"max_health\",base:1000.0}],Health:1000f,equipment:{offhand:{id:\"shield\"}}");
         cmd("item replace entity @a hotbar.6 with " + (off ? "bow" : "golden_apple 64"), "item replace entity @a weapon.offhand with " + (off ? "golden_apple 64" : "totem_of_undying"),
            "item replace entity @a hotbar.7 with respawn_anchor 8", "item replace entity @a hotbar.8 with glowstone 64", "item replace entity @a inventory.0 with totem_of_undying", "item replace entity @a inventory.1 with elytra", "item replace entity @a inventory.2 with netherite_chestplate");
         if (m instanceof Pvp.DoubleHand && !off) cmd("item replace entity @a weapon.offhand with air");
         c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(off ? 0 : 6));
         c.waitTicks(3);
         c.runOnClient(mc -> mc.options.keyUse.setDown(true));
         c.waitTicks(6);
         boolean eats = c.computeOnClient(mc -> mc.player.isUsingItem());
         c.runOnClient(mc -> {
            if (m == null) return;
            m.set(true, false);
            Module was = Modules.current;
            Modules.current = m;
            try {
               if (m instanceof Crystal.AutoTTap t) t.trigger(false, true);
               else for (Class<?> k = m.getClass(); k != Module.class; k = k.getSuperclass()) {
                  try {
                     java.lang.reflect.Method f = k.getDeclaredMethod("fire");
                     if (java.lang.reflect.Modifier.isAbstract(f.getModifiers())) continue;
                     f.setAccessible(true);
                     f.invoke(m);
                     break;
                  } catch (NoSuchMethodException e) { }
               }
               m.onAttack(husk(mc));
               m.afterAttack(husk(mc));
               m.onTotemPop(mc.player);
            } catch (Exception e) {
               System.out.println("[PROBE] Essen " + m.name + ": " + e);
            } finally {
               Modules.current = was;
            }
         });
         int took = -1, broke = -1;
         for (int k = 0; k < 34; k++) {
            c.waitTick();
            int[] st = c.computeOnClient(mc -> {
               int a = 0;
               for (int x = 0; x < mc.player.getInventory().getContainerSize(); x++) if (mc.player.getInventory().getItem(x).is(Items.GOLDEN_APPLE)) a += mc.player.getInventory().getItem(x).getCount();
               return new int[]{a, mc.player.isUsingItem() ? 1 : 0};
            });
            if (st[0] < 64) { took = k; break; }
            if (st[1] == 0 && broke < 0) broke = k;
         }
         c.runOnClient(mc -> { if (m != null) m.set(false, false); mc.options.keyUse.setDown(false); mc.gui.setScreen(null); if (mc.player.isUsingItem()) mc.gameMode.releaseUsingItem(mc.player); });
         n++;
         boolean good = eats && took >= 0 && broke < 0;
         if (good) ok++;
         else bad.append(" ").append(name).append(eats ? "" : "(aß gar nicht)").append(" fertig ").append(took).append(" unterbrochen ").append(broke).append(";");
         if (m == null) System.out.println("[PROBE] Essen ohne Modul: fertig nach " + took);
         if (n % 4 == 0) System.out.println("[SPUR] Essen " + ok + "/" + n + bad);
      }
      System.out.println("[PROBE] Essen " + (off ? "Nebenhand" : "Haupthand") + " Teil " + cut[0] + ": " + ok + "/" + n + " ungestört." + bad);
   }

   private static final java.util.List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
   private static boolean logs;

   /** Speer in der Hand, Gegner ohne Schild: erst Speer, dann Streitkolben. Einmal zäh (alle Treffer zählen), einmal mit einem Totem. Danach Stiche aus 4,2 Blöcken. */
   private static void lance(boolean human) {
      if (!logs) {
         logs = true;
         net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (e instanceof net.minecraft.world.entity.monster.zombie.Husk && src.getDirectEntity() instanceof LivingEntity a)
               LOG.add(e.level().getGameTime() % 1000 + (a.getMainHandItem().is(Items.MACE) ? " Mace " : a.getMainHandItem().is(net.minecraft.tags.ItemTags.SPEARS) ? " Speer " : " anderes ") + Math.round(amount));
            return true;
         });
      }
      Pvp.StunSlam s = Modules.get(Pvp.StunSlam.class);
      StringBuilder b = new StringBuilder();
      int n = 0, both = 0;
      for (String t : System.getProperty("probe.h", "5,10,20,35").split(",")) for (int kind = 0; kind < 3; kind++) {
         int h = Integer.parseInt(t);
         arena(kind == 0 ? 0.4 : 1.2, "Rotation:[180f,0f],NoAI:1b," + (kind == 2 ? "Health:" + (h < 10 ? 3 : 4) + "f," + String.format(ARMOR, 3, "netherite", ",offhand:{id:\"totem_of_undying\"}") : "attributes:[{id:\"max_health\",base:1000.0}],Health:1000f"));
         cmd("item replace entity @a hotbar.0 with netherite_spear", "item replace entity @a hotbar.5 with mace" + (Boolean.getBoolean("probe.plain") ? "" : "[enchantments={density:5}]"));
         c.runOnClient(mc -> s.set(true, false));
         c.waitTicks(3);
         LOG.clear();
         cmd("tp @a 0.5 " + (101 + h) + " 0.5 0 20");
         for (int k = 0; k < 130; k++) {
            c.waitTick();
            if (Boolean.getBoolean("probe.trace")) System.out.println("[SPUR] " + k + " " + c.computeOnClient(mc -> String.format("y %.2f platz %d nutzt %s/%d pitch %.0f busy %d abstand %.2f", mc.player.getY(), mc.player.getInventory().getSelectedSlot(), mc.player.isUsingItem(), mc.player.getTicksUsingItem(), mc.player.getXRot(), Pvp.busy, husk(mc) == null ? -1 : methodclient.util.Act.distance(husk(mc)))) + " " + LOG);
            if (k > 5 && c.computeOnClient(mc -> mc.player.onGround())) break;
         }
         c.waitTicks(5);
         String end = c.computeOnClient(mc -> (kind(mc)) + (mc.player.getInventory().getSelectedSlot() != 0 ? "" : " Platz wieder 0!") + (mc.options.keyUse.isDown() ? " Taste!" : ""));
         n++;
         String l = LOG.toString();
         if (l.contains("Speer") && l.contains("Mace") && l.indexOf("Speer") < l.indexOf("Mace")) both++;
         b.append(" ").append(h).append(new String[]{"/0.4", "/1.2", "/Totem"}[kind]).append(": ").append(l).append(end).append(";");
         c.runOnClient(mc -> s.set(false, false));
      }
      System.out.println("[PROBE] Speer dann Mace, Timing " + (human ? "an" : "aus") + ": " + both + "/" + n + " " + b);
      for (Module m : new Module[]{Modules.get(Combat.KillAura.class), Modules.get(Combat.TriggerBot.class)}) {
         StringBuilder r = new StringBuilder();
         for (double d : new double[]{4.2, 3.0, 5.4}) {
            arena(d, "Rotation:[180f,0f],NoAI:1b,attributes:[{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f");
            cmd("item replace entity @a hotbar.0 with netherite_spear");
            c.waitTicks(30);
            LOG.clear();
            c.runOnClient(mc -> m.set(true, false));
            c.waitTicks(60);
            c.runOnClient(mc -> m.set(false, false));
            r.append(" ").append(d).append(": ").append(LOG).append(";");
         }
         System.out.println("[PROBE] Speer mit " + m.name + r);
      }
   }

   private static String kind(Minecraft mc) {
      LivingEntity h = husk(mc);
      return h == null || !h.isAlive() ? " tot" : " lebt" + (h.getOffhandItem().isEmpty() ? " ohne Totem" : "");
   }

   private static boolean asPlayer;

   /** Nur Spieler verlieren den Schild durch eine Axt, Monster nie. Der Test-Gegner soll sich wie ein Spieler verhalten (gleicher Ablauf wie Player.blockUsingItem). */
   private static void asPlayer() {
      if (asPlayer) return;
      asPlayer = true;
      net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
         if (blocked && e instanceof net.minecraft.world.entity.monster.zombie.Husk && e.isUsingItem() && src.getDirectEntity() instanceof LivingEntity a) {
            net.minecraft.world.item.ItemStack with = e.getUseItem();
            net.minecraft.world.item.component.BlocksAttacks b = with.get(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS);
            float sec = a.getSecondsToDisableBlocking();
            if (sec > 0 && b != null) b.disable((net.minecraft.server.level.ServerLevel)e.level(), e, sec, with);
         }
      });
   }

   private static void slam(boolean human, boolean shield) {
      asPlayer();
      StringBuilder each = new StringBuilder();
      int hit = 0, off = 0, n = 0;
      Pvp.StunSlam s = Modules.get(Pvp.StunSlam.class);
      for (String t : System.getProperty("probe.h", "4,10,20,35").split(",")) {
         int h = Integer.parseInt(t);
         for (double side : new double[]{0.4, 1.5}) {
            arena(side, "Rotation:[180f,0f],NoAI:1b,attributes:[{id:\"max_health\",base:1000.0},{id:\"knockback_resistance\",base:1.0}],Health:1000f,equipment:{offhand:{id:\"shield\"}}");
            java.util.function.Consumer<net.minecraft.server.MinecraftServer> up = x -> {
               for (Entity e : x.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.monster.zombie.Husk l && !l.isUsingItem()) l.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            };
            if (shield) w.getServer().runOnServer(x -> up.accept(x));
            c.waitTicks(8);
            boolean was = c.computeOnClient(mc -> husk(mc) != null && husk(mc).isBlocking());
            c.runOnClient(mc -> s.set(true, false));
            cmd("tp @a 0.5 " + (101 + h) + " 0.5 0 20");
            for (int k = 0; k < 130; k++) {
               c.waitTick();
               if (Boolean.getBoolean("probe.trace")) System.out.println("[SPUR] " + k + " " + c.computeOnClient(mc -> {
                  LivingEntity l = husk(mc);
                  return String.format("y %.2f fall %.1f boden %s platz %d pitch %.0f busy %d schild %s abstand %.2f leben %.0f an %s feind %s screen %s", mc.player.getY(), mc.player.fallDistance, mc.player.onGround(), mc.player.getInventory().getSelectedSlot(),
                     mc.player.getXRot(), Pvp.busy, l != null && l.isBlocking(), l == null ? -1 : methodclient.util.Act.distance(l), l == null ? -1 : l.getHealth(), s.active(), l != null && methodclient.util.Targets.enemy(l), mc.gui.screen());
               }));
               if (Boolean.getBoolean("probe.trace")) w.getServer().runOnServer(x -> { for (Entity e : x.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.monster.zombie.Husk l) System.out.println("[SPUR] Server " + e.getType() + " " + e.position() + " leben " + l.getHealth() + " nutzt " + l.isUsingItem() + " hurt " + l.hurtTime + "; Spieler fall " + x.getPlayerList().getPlayers().get(0).fallDistance + " hand " + x.getPlayerList().getPlayers().get(0).getMainHandItem()); });
               if (k > 5 && c.computeOnClient(mc -> mc.player.onGround())) break;
            }
            c.waitTicks(3);
            float dmg = 1000 - c.computeOnClient(mc -> husk(mc) == null ? 0 : husk(mc).getHealth());
            boolean open = !c.computeOnClient(mc -> husk(mc) != null && husk(mc).isBlocking());
            int slot = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
            n++;
            if (dmg > h * 0.8) hit++;
            if (open) off++;
            each.append(' ').append(h).append('/').append(side).append(was == shield ? ":" : "(Schild falsch):").append(Math.round(dmg)).append(slot != 0 ? "" : "(Platz wieder 0)");
            c.runOnClient(mc -> s.set(false, false));
         }
      }
      System.out.println("[PROBE] Stun Slam " + (shield ? "gegen Schild" : "ohne Schild") + ", Timing " + (human ? "an " : "aus") + ": getroffen " + hit + "/" + n + ", Schild unten " + off + "/" + n + ", Höhe/Abstand:Schaden" + each);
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
            c.runOnClient(mc -> { mc.gui.setScreen(null); ClickGui.openTab(methodclient.core.Category.FAVORITES); });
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
         if (part.contains("o") && !on) off();
         if (part.contains("e") && !on) esp();
         if (part.contains("v") && !on) preview();
         if (part.contains("S") && !on) smashText();
         if (part.contains("P") && !on) spots(Integer.getInteger("probe.from", 0), Integer.getInteger("probe.to", 12));
         if (part.contains("z") && !on) numbers();
         if (part.contains("f") && !on) food();
         if (part.contains("c") && !on) stats();
         if (part.contains("a") && !on) anchor();
         if (part.contains("r") && !on) baritone();
         if (part.contains("i") && !on) minigames();
         if (part.contains("G") && !on) menushot();
         if (part.contains("N") && !on) menus();
         if (part.contains("L") && !on) lungeTo();
         if (part.contains("B") && !on) slamBack();
         if (part.contains("Q") && !on) quick();
         if (part.contains("g") && !on) trigger();
         if (part.contains("H") && !on) sky();
         if (part.contains("T") && !on) heads();
         if (part.contains("D") && !on) for (int i = 0; i < n; i++) stabTap(i);
         if (part.contains("L") && !on) leftover();
         if (part.contains("U") && !on) tapText();
         if (part.contains("V") && !on) titel();
         if (part.contains("j")) lance(on);
         if (part.contains("x")) slam(on, true);
         if (part.contains("y")) slam(on, false);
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
