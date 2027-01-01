package allahfern;

import static allahfern.Fern.log;
import static allahfern.Fern.on;

import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.ServerGate;
import allahclient.modules.Client;
import allahclient.modules.Combat;
import allahclient.modules.Crystal;
import allahclient.modules.Fight;
import allahclient.util.Act;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Prüft Triple, D-Tap und Auto Fullbox gegen den zweiten Account. Alles auf einer eigenen Plattform hoch oben, die danach wieder verschwindet. */
final class Angriff {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final int R = 15;
   private static int x, y, z;
   private static boolean built;
   private static int rounds;
   /** Der Gegner ist ein echter Spieler: Er bewegt sich, wie er will, und schlägt zurück. */
   static final boolean HUMAN = Boolean.getBoolean("fern.mensch");
   private static String his, mode = "survival";

   private static void tell(String s) throws Exception {
      cmd("tellraw " + Fern.FOE + " {\"text\":\"[Test] " + s + "\",\"color\":\"yellow\"}");
   }

   /** Was der Server über den Gegner sagt, zum Beispiel wo er steht. null: keine Antwort. */
   private static String ask(String what) throws Exception {
      synchronized (Fern.lines) {
         Fern.lines.clear();
      }

      cmd("data get entity " + Fern.FOE + " " + what);
      for (int i = 0; i < 50; i++) {
         Thread.sleep(100);
         synchronized (Fern.lines) {
            for (String l : Fern.lines) if (l.contains("entity data: ")) return l.substring(l.indexOf("entity data: ") + 13).trim();
         }
      }

      return null;
   }

   /** Fragt erst, merkt sich dann, wo er war, und fasst sein Inventar nicht an, solange etwas drin ist. */
   private static boolean invite() throws Exception {
      for (int i = 0; !empty(Fern.FOE); i++) {
         if (i >= 40) return false;
         if (i % 4 == 0) tell("Leg bitte alles aus deinem Inventar und deine Rüstung in eine Kiste. Sobald es leer ist, geht es los. Es wird vorher nichts gelöscht.");
         Thread.sleep(5000);
      }

      String at = ask("Pos"), m = ask("playerGameType"), dim = ask("Dimension");
      java.util.regex.Matcher g = java.util.regex.Pattern.compile("(-?[\\d.]+)d?, (-?[\\d.]+)d?, (-?[\\d.]+)d?").matcher(at == null ? "" : at);
      if (!g.find() || m == null || dim == null || !dim.contains("minecraft:overworld")) {
         log("weiß nicht, wohin er zurück soll: " + at + " " + m + " " + dim);
         tell("Abgebrochen: Geh bitte in die normale Welt und lass den Test noch einmal starten.");
         return false;
      }

      his = g.group(1) + " " + g.group(2) + " " + g.group(3);
      mode = m.startsWith("1") ? "creative" : m.startsWith("2") ? "adventure" : m.startsWith("3") ? "spectator" : "survival";
      tell("In 10 Sekunden geht es los. Beweg dich, schlag zurück und spring, wie du willst. Totems füllt der Test nach. Danach kommst du dahin zurück, wo du jetzt stehst.");
      Thread.sleep(10000);
      return true;
   }

   static void prepare() throws Exception {
      on(() -> {
         // Hier klickt niemand die Warnung vor fremden Servern weg
         Modules.get(Client.Servers.class).always.value = false;
         Modules.get(Client.Servers.class).known.ids.add(ServerGate.clean(net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(Fern.SERVER).getHost()));
         for (Module m : Modules.ALL) if (m.name.equals("Plugin-Scanner")) m.set(false, false);
         return 0;
      });
   }

   private static void cmd(String... all) throws Exception {
      for (String s : all) {
         on(() -> {
            mc.getConnection().sendCommand("minecraft:" + s);
            return 0;
         });
      }
   }

   private static String box(int y0, int y1) {
      return (x - R) + " " + y0 + " " + (z - R) + " " + (x + R) + " " + y1 + " " + (z + R);
   }

   private static String area() {
      return ",x=" + (x - R - 6) + ",y=" + (y - 10) + ",z=" + (z - R - 6) + ",dx=" + (2 * R + 12) + ",dy=40,dz=" + (2 * R + 12);
   }

   private static Player foe() {
      return mc.level.players().stream().filter(p -> p.getScoreboardName().equals(Fern.FOE)).findFirst().orElse(null);
   }

   /** Schaut mit einer Anfrage, die nichts löscht, ob jemand schon etwas dabeihat. */
   private static boolean empty(String who) throws Exception {
      synchronized (Fern.lines) {
         Fern.lines.clear();
      }

      cmd("clear " + who + " * 0");
      for (int i = 0; i < 60; i++) {
         Thread.sleep(100);
         synchronized (Fern.lines) {
            for (String l : Fern.lines) {
               if (l.contains("No items were found")) return true;
               if (l.contains("matching item")) return false;
            }
         }
      }

      return false;
   }

   /** So viele Sachen dieser Art hat er dabei. Löscht nichts. -1: keine Antwort. */
   private static int count(String who, String item) throws Exception {
      synchronized (Fern.lines) {
         Fern.lines.clear();
      }

      cmd("clear " + who + " " + item + " 0");
      for (int i = 0; i < 60; i++) {
         Thread.sleep(100);
         synchronized (Fern.lines) {
            for (String l : Fern.lines) {
               if (l.contains("No items were found")) return 0;
               java.util.regex.Matcher m = java.util.regex.Pattern.compile("Found (\\d+) matching item").matcher(l);
               if (m.find()) return Integer.parseInt(m.group(1));
            }
         }
      }

      return -1;
   }

   /** Leer, oder nur noch genau die Ausrüstung aus einem Test, der sich nicht mehr aufräumen konnte. */
   private static boolean kit(String who) throws Exception {
      if (empty(who)) return true;
      if (!who.equals(Fern.FOE)) return false;
      int all = count(who, "*"), mine = 0;
      for (String i : new String[]{"helmet", "chestplate", "leggings", "boots", "sword"}) {
         int n = count(who, "minecraft:netherite_" + i);
         if (n < 0 || n > 1) return false;
         mine += n;
      }

      int t = count(who, "minecraft:totem_of_undying");
      log("Bei " + who + " liegen " + all + " Sachen, davon Testausrüstung " + (mine + t) + " (" + t + " Totems)");
      return t >= 0 && t <= 10 && all > 0 && all == mine + t;
   }

   static void run() throws Exception {
      boolean look = Boolean.getBoolean("fern.geschichte");
      for (int i = 0; i < 240 && !look && on(() -> mc.getConnection().getPlayerInfo(Fern.FOE) == null); i++) Thread.sleep(500);
      if (!look && on(() -> mc.getConnection().getPlayerInfo(Fern.FOE) == null)) {
         log("Gegner kommt nicht");
         return;
      }

      boolean op = false;
      for (int i = 0; i < 240 && !op; i++) {
         if (i == 5) say("Test: Bitte /op " + Fern.ME + " eingeben, dann geht es los");
         op = on(() -> mc.getConnection().getCommands().getRoot().getChild("minecraft:fill") != null || mc.getConnection().getCommands().getRoot().getChild("fill") != null);
         if (!op) Thread.sleep(1000);
      }

      log("OP " + op + ", Schwierigkeit " + on(() -> mc.level.getDifficulty()) + ", Welt " + on(() -> mc.level.dimension()) + ", Ping " + ping());
      if (!op) return;
      if (Integer.getInteger("fern.triple", 6) + Integer.getInteger("fern.sprung", 4) + Integer.getInteger("fern.dtap", 4) > 0) {
         // Darunter macht ein Crystal zu wenig Schaden für einen Pop
         for (int i = 0; i < 240 && easy(); i++) {
            if (i == 0) say("Test: Bitte /difficulty hard eingeben, sonst macht ein Crystal zu wenig Schaden");
            Thread.sleep(1000);
         }

         log("Schwierigkeit jetzt " + on(() -> mc.level.getDifficulty()));
         if (easy()) return;
      }

      if (Boolean.getBoolean("fern.geschichte")) {
         // Nur nachsehen, was Grim sich gemerkt hat
         { on(() -> { mc.getConnection().sendCommand("grim history " + Fern.ME); return 0; }); }
         Thread.sleep(4000);
         for (int k = Integer.getInteger("fern.von", 1); k <= Integer.getInteger("fern.bis", 30); k++) {
            for (int q = 1; q <= Integer.getInteger("fern.seiten", 1); q++) {
               String ask = "grim history " + Fern.ME + " session " + k + " page " + q + " -d -v";
               on(() -> { mc.getConnection().sendCommand(ask); return 0; });
               Thread.sleep(1500);
            }

         }

         return;
      }

      Thread.sleep(3000);
      if (HUMAN ? !empty(Fern.ME) || !invite() : !Boolean.getBoolean("fern.leeren") && (!kit(Fern.ME) || !kit(Fern.FOE))) {
         log("INVENTAR NICHT LEER, ich lösche nichts");
         return;
      }

      Vec3 home = on(() -> mc.player.position());
      boolean live = toggle("verbose", "verbose enabled");
      log(live ? "Grim meldet alles sofort im Chat" : "Hier meldet Grim nichts im Chat");
      try {
         if (arena(home)) fights();
      } finally {
         if (Fern.here()) {
            if (live) {
               // So wie vorher: Einschalten schaltet auch die normalen Meldungen mit ein
               toggle("verbose", "verbose disabled");
               toggle("alerts", "alerts disabled", "benachrichtigungen deaktiviert");
            }

            // Tote dürfen keine Befehle schicken, dann bliebe alles liegen
            if (on(() -> { boolean dead = mc.player.isDeadOrDying(); if (dead) mc.player.respawn(); return dead; })) Thread.sleep(1500);
            on(() -> { for (Module m : Modules.ALL) if (m.active() && m.switchable && !m.harmless) m.set(false, false); return 0; });
            String back = String.format(Locale.ROOT, "%.2f %.2f %.2f", home.x, home.y, home.z);
            cmd("gamemode creative " + Fern.ME, "effect clear " + Fern.ME, "effect clear " + Fern.FOE, "clear " + Fern.ME, "clear " + Fern.FOE, "tp " + Fern.FOE + " " + (his == null ? back : his), "gamemode " + mode + " " + Fern.FOE);
            if (HUMAN) tell("Fertig, danke! Du kannst deine Sachen wieder nehmen.");
            if (built) cmd("kill @e[type=end_crystal" + area() + "]", "fill " + box(y - 5, y - 1) + " air", "fill " + box(y, y + 14) + " air", "kill @e[type=item" + area() + "]", "kill @e[type=experience_orb" + area() + "]");
            cmd("tp " + Fern.ME + " " + back, "gamemode survival " + Fern.ME);
            Thread.sleep(3000);
            log("aufgeräumt");
         }
      }
   }

   /** Ein Schalter von Grim, den man nur umlegen kann: so lange, bis die Antwort passt. Falsch: Grim antwortet nicht, oder das Recht fehlt. */
   private static boolean toggle(String what, String... want) throws Exception {
      for (int i = 0; i < 2; i++) {
         int from;
         synchronized (Fern.lines) { from = Fern.lines.size(); }
         on(() -> { mc.getConnection().sendCommand("grim " + what); return 0; });
         Thread.sleep(1200);
         String all;
         synchronized (Fern.lines) { all = String.join(" ", Fern.lines.subList(Math.min(from, Fern.lines.size()), Fern.lines.size())).toLowerCase(Locale.ROOT); }
         for (String w : want) if (all.contains(w)) return true;
         if (!all.contains("abled") && !all.contains("aktiviert")) return false;
      }

      return false;
   }

   private static int ping() throws Exception {
      return on(() -> mc.getConnection().getPlayerInfo(Fern.ME).getLatency());
   }

   /** Eine freie Stelle in der Luft, weit weg vom Spawn. Nur wenn dort wirklich nichts ist. */
   private static boolean arena(Vec3 home) throws Exception {
      y = 220;
      for (int k = 1; k <= 4; k++) {
         x = (int)home.x + 300 * k;
         z = (int)home.z + 300;
         cmd("gamemode spectator " + Fern.ME, "tp " + Fern.ME + " " + x + " " + y + " " + z);
         boolean there = false;
         for (int i = 0; i < 80 && !there; i++) {
            Thread.sleep(500);
            there = on(() -> mc.player.distanceToSqr(x, y, z) < 25 && loaded());
         }

         Thread.sleep(1500);
         boolean free = there && on(() -> BlockPos.betweenClosedStream(x - R - 8, y - 14, z - R - 8, x + R + 8, y + 18, z + R + 8).allMatch(p -> mc.level.getBlockState(p).isAir()));
         log("Platz " + k + (there ? free ? " frei" : " nicht frei" : " nicht geladen"));
         if (free) {
            built = true;
            // Erst wenn der Boden wirklich da ist, darf jemand darauf stehen
            for (int i = 0; i < 40; i++) {
               if (i % 8 == 0) cmd("fill " + box(y - 4, y - 1) + " stone");
               Thread.sleep(250);
               if (on(() -> BlockPos.betweenClosedStream(x - R, y - 1, z - R, x + R, y - 1, z + R).allMatch(p -> mc.level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.STONE)))) return true;
            }

            log("der Boden kommt nicht");
            return false;
         }
      }

      return false;
   }

   /** Hat der Server mir die ganze Stelle schon geschickt? */
   private static boolean loaded() {
      for (int a = x - R - 8 >> 4; a <= x + R + 8 >> 4; a++) {
         for (int b = z - R - 8 >> 4; b <= z + R + 8 >> 4; b++) {
            if (mc.level.getChunkSource().getChunk(a, b, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) == null) return false;
         }
      }

      return true;
   }

   private static void say(String s) throws Exception {
      on(() -> { mc.getConnection().sendChat(s); return 0; });
   }

   private static boolean easy() throws Exception {
      return on(() -> mc.level.getDifficulty().getId() < 2);
   }

   private static void fights() throws Exception {
      int t = Integer.getInteger("fern.triple", 6), d = Integer.getInteger("fern.dtap", 4), f = Integer.getInteger("fern.fullbox", 4);
      for (int i = 1; i <= t && Fern.here(); i++) fight(i, false, false);
      for (int i = 1; i <= Integer.getInteger("fern.sprung", 4) && Fern.here(); i++) fight(i, false, true);
      for (int i = 1; i <= d && Fern.here(); i++) fight(i, true, false);
      for (int i = 1; i <= f && Fern.here(); i++) box(i);
      int k = Integer.getInteger("fern.kanten", 0);

      for (int i = 1; i <= k && Fern.here(); i++) {
         for (land = 0; land < LAND.length && Fern.here(); land++) {
            // Über den Graben springt nur der Client selbst, und das macht er nur beim D-Tap
            if (land < GAP) fight(i, false, false);
            if (i % 2 == 1) fight(i, true, false);
         }
      }

      land = -1;
   }

   /** Was um ihn herum anders ist als auf freier Fläche. Ich komme immer von Norden, er fliegt also nach Süden. */
   private static final String[] LAND = {"Kante", "Kante daneben", "Loch", "Wand", "Ecke", "Stufe", "Insel", "Graben"};
   private static final int GAP = 7;
   private static int land = -1;

   private static String fill(int x0, int y0, int z0, int x1, int y1, int z1, String what) {
      return "fill " + x0 + " " + y0 + " " + z0 + " " + x1 + " " + y1 + " " + z1 + " " + what;
   }

   private static String[] shape() {
      int a = z + 2;
      // Drei tief, darunter Stein und eine Barriere, sonst fällt jemand durch, sobald ein Crystal den Stein sprengt
      return switch (land) {
         case 0 -> new String[]{fill(x - R, y - 3, a + 1, x + R, y - 1, z + R, "air")};
         case 1 -> new String[]{fill(x + 1, y - 3, z - R, x + R, y - 1, z + R, "air")};
         case 2 -> new String[]{fill(x, y - 3, a + 2, x + 1, y - 1, a + 3, "air")};
         case 3 -> new String[]{fill(x - R, y, a + 1, x + R, y + 3, a + 1, "stone")};
         case 4 -> new String[]{fill(x - R, y, a + 1, x + R, y + 3, a + 1, "stone"), fill(x + 1, y, z - R, x + 1, y + 3, a, "stone")};
         case 5 -> new String[]{fill(x - R, y, a + 2, x + R, y, z + R, "stone")};
         case 6 -> new String[]{fill(x - R, y - 3, a - 1, x + R, y - 1, z + R, "air"), fill(x - 1, y - 3, a - 1, x + 1, y - 1, a + 1, "stone")};
         case 7 -> new String[]{fill(x - R, y - 3, a - 1, x + R, y - 1, a - 1, "air")};
         default -> new String[0];
      };
   }

   private static final double[][] SPOT = {{0.5, 0.5}, {0.3, 0.6}, {0.7, 0.4}, {0.5, 0.95}, {0.05, 0.5}, {0.98, 0.98}};

   /** Frischer Boden, volle Taschen, beide an ihrem Platz. */
   private static boolean ready(int nr, double back) throws Exception {
      for (int i = 0; i < 60; i++) {
         String near = on(() -> mc.level.players().stream().filter(p -> p != mc.player && !p.isSpectator() && !p.getScoreboardName().equals(Fern.FOE) && p.distanceToSqr(x, y, z) < 1600).map(Player::getScoreboardName).findFirst().orElse(null));
         if (near == null) break;
         if (i % 20 == 0) {
            log("jemand steht zu nah");
            cmd("tellraw " + near + " {\"text\":\"[Test] Geh bitte weiter weg oder in den Zuschauermodus, sonst triffst du eine Explosion.\"}");
         }

         if (i == 59) return false;
         Thread.sleep(1000);
      }

      double[] s = SPOT[(nr - 1) % SPOT.length];
      String a = "netherite_%s[enchantments={protection:4}]";
      if (rounds++ % 4 == 0) {
         for (String w : new String[]{Fern.ME, Fern.FOE}) {
            cmd("gamemode survival " + w, "item replace entity " + w + " armor.head with " + String.format(a, "helmet"), "item replace entity " + w + " armor.chest with " + String.format(a, "chestplate"),
               "item replace entity " + w + " armor.legs with " + String.format(a, "leggings"), "item replace entity " + w + " armor.feet with " + String.format(a, "boots"));
         }
      }

      cmd("effect clear @a[name=" + Fern.ME + "]", "effect clear @a[name=" + Fern.FOE + "]");
      for (String w : new String[]{Fern.ME, Fern.FOE}) {
         cmd("effect give " + w + " instant_health 1 10 true", "effect give " + w + " saturation 1 10 true");
         for (String i : new String[]{"obsidian", "end_crystal", "netherite_sword", "netherite_pickaxe", "golden_apple", "glowstone", "totem_of_undying", "respawn_anchor", "ender_pearl"}) if (w.equals(Fern.ME) || i.startsWith("totem")) cmd("clear " + w + " " + i);
         cmd("item replace entity " + w + " weapon.offhand with totem_of_undying");
      }

      cmd("kill @e[type=end_crystal" + area() + "]", "fill " + box(y - 5, y - 5) + " barrier", "fill " + box(y - 4, y - 1) + " stone", "fill " + box(y, y + 14) + " air", "kill @e[type=item" + area() + "]");
      cmd(shape());
      // Der Reihe nach in die leere Leiste
      for (String i : new String[]{"netherite_sword[enchantments={sharpness:5}]", "obsidian 64", "end_crystal 64", "netherite_pickaxe[enchantments={efficiency:5}]", "golden_apple 64", "glowstone 64", "totem_of_undying", "respawn_anchor 16", "ender_pearl 13", "totem_of_undying 9"}) cmd("give " + Fern.ME + " " + i);
      cmd("give " + Fern.FOE + " totem_of_undying 9");
      if (HUMAN) {
         cmd("clear " + Fern.FOE + " netherite_sword", "give " + Fern.FOE + " netherite_sword[enchantments={sharpness:5}]");
         tell("Runde " + rounds + " beginnt");
      }

      cmd("tp " + Fern.ME + " " + String.format(Locale.ROOT, "%.2f %d %.2f 0 10", x + s[0], y, z + 2 + s[1] - back), "tp " + Fern.FOE + " " + String.format(Locale.ROOT, "%.2f %d %.2f 180 0", x + s[0], y, z + 2 + s[1]));
      on(() -> {
         mc.gui.setScreen(null);
         mc.player.getInventory().setSelectedSlot(6);
         return 0;
      });
      for (int i = 0; i < 100; i++) {
         Thread.sleep(100);
         if (i > 25 && on(() -> foe() != null && foe().distanceToSqr(x + s[0], y, z + 2 + s[1]) < (HUMAN ? 144.0 : 0.3) && mc.player.onGround() && mc.player.getInventory().getItem(8).is(Items.ENDER_PEARL) && (HUMAN || foe().getMainHandItem().is(Items.TOTEM_OF_UNDYING)))
            // Erst wenn auch die Heilung angekommen ist. Manche Server verraten fremde Leben nicht, dann nur kurz warten
            && (i > 70 || on(() -> foe() != null && foe().getHealth() > 19.5F && mc.player.getHealth() > 19.5F))) return true;
      }

      log("nicht bereit: " + on(() -> foe() == null ? "kein Gegner" : foe().position() + " ich " + mc.player.position() + " " + mc.player.getInventory().getItem(8)));
      return false;
   }

   private static void fight(int nr, boolean dtap, boolean jump) throws Exception {
      String name = (dtap ? "D-Tap " : jump ? "Triple Sprung " : "Triple ") + (land < 0 ? "" : LAND[land] + " ");
      if (!ready(nr, dtap ? 2.6 : 6.0)) {
         log(name + nr + " fällt aus");
         return;
      }

      Crystal.AutoTTap tap = Modules.get(Crystal.AutoTTap.class);
      on(() -> {
         Modules.get(Combat.AutoTotem.class).set(true, false);
         tap.set(!dtap, false);
         Modules.get(Crystal.AutoDtap.class).set(dtap, false);
         return 0;
      });
      if (jump) Fern.JUMP.createNewFile();
      Thread.sleep(jump ? 1200 + nr * 130 : 700);
      synchronized (Fern.pops) {
         Fern.pops.clear();
      }

      int ghosts = Fern.ghosts, lost = Fern.lost, unseen = Fern.unseen;
      boolean hit = false;
      long end = System.currentTimeMillis() + (HUMAN ? 20000 : 5000);
      while (!hit && System.currentTimeMillis() < end) {
         hit = on(() -> {
            Player e = foe();
            if (e == null) return false;
            if (dtap) {
               if (HUMAN && Act.distance(e) > 2.8) {
                  mc.options.keyUp.setDown(true);
                  mc.options.keySprint.setDown(true);
                  allahclient.util.Rot.look(() -> allahclient.util.Rot.body(e), 700.0, 0.3, 5);
                  return false;
               }

               tap.trigger(true, true);
               return true;
            }

            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            if (HUMAN) allahclient.util.Rot.look(() -> allahclient.util.Rot.body(e), 700.0, 0.3, 5);
            else mc.player.setYRot((float)Math.toDegrees(Math.atan2(mc.player.getX() - e.getX(), e.getZ() - mc.player.getZ())));
            if (!mc.player.isSprinting() || Act.distance(e) > 2.2 || !(mc.hitResult instanceof EntityHitResult h) || h.getEntity() != e) return false;
            KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyAttack.saveString()));
            return true;
         });
         Thread.sleep(4);
      }

      long t0 = on(() -> mc.level.getGameTime());
      boolean ran = false;
      for (int i = 0; i < 40 && hit && !ran; i++) {
         ran = on(tap::running);
         Thread.sleep(5);
      }

      end = System.currentTimeMillis() + 8000;
      // Zählt nur, wenn er zwischen den Pops nicht wieder am Boden war: Ticks, in denen er steht
      java.util.TreeSet<Long> floor = new java.util.TreeSet<>();
      while (hit && System.currentTimeMillis() < end && on(() -> {
         Player e = foe();
         if (e != null && e.onGround()) floor.add(mc.level.getGameTime() - t0);
         return tap.running();
      })) Thread.sleep(10);
      Fern.JUMP.delete();
      on(() -> { mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); return 0; });
      Thread.sleep(800);
      List<Long> at;
      synchronized (Fern.pops) {
         at = Fern.pops.stream().map(p -> p[1] - t0).toList();
      }

      int[] n = on(() -> new int[]{64 - mc.player.getInventory().countItem(Items.OBSIDIAN), 64 - mc.player.getInventory().countItem(Items.END_CRYSTAL), mc.getFps(), mc.player.isAlive() ? 1 : 0});
      System.out.println("[PROBE] " + name + nr + ": " + (hit ? ran ? "" : "läuft nicht los, " : "kein Schlag, ") + at.size() + " Pops nach " + at + " Ticks" + (at.size() < 2 ? "" : floor.subSet(at.get(0), true, at.get(at.size() - 1), false).isEmpty() ? " in einem Flug" : " MIT LANDUNG") + ", " + n[0] + " Obsidian, " + n[1] + " Crystals, " + n[2] + " FPS, Ping " + ping()
         + ", Geister " + (Fern.ghosts - ghosts) + ", Schläge verworfen " + (Fern.lost - lost) + ", davon unsichtbar " + (Fern.unseen - unseen) + (n[3] == 1 ? "" : ", ICH TOT"));
      on(() -> { tap.set(false, false); Modules.get(Crystal.AutoDtap.class).set(false, false); return 0; });
   }

   private static void box(int nr) throws Exception {
      if (!ready(nr, 3.2)) {
         log("Fullbox " + nr + " fällt aus");
         return;
      }

      Fight.FullBox f = Modules.get(Fight.FullBox.class);
      int ghosts = Fern.ghosts, clicks = Fern.clicks, blind = Fern.blind;
      log("Fullbox " + nr + " los, er " + on(() -> foe().position()) + ", ich " + on(() -> mc.player.position()));
      long t = System.currentTimeMillis();
      on(() -> { f.set(true, false); return 0; });
      boolean done = false;
      while (!done && System.currentTimeMillis() - t < 15000) {
         Thread.sleep(20);
         done = on(() -> !f.active());
      }

      long took = System.currentTimeMillis() - t;
      Thread.sleep(2000);
      // Nach zwei Sekunden steht nur noch, was der Server angenommen hat: Kommt man vom Gegner aus irgendwo raus?
      int open = on(() -> {
         on: {
            Player e = foe();
            if (e == null) break on;
            java.util.HashSet<BlockPos> seen = new java.util.HashSet<>();
            java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
            todo.add(BlockPos.containing(e.getX(), e.getY() + 0.2, e.getZ()));
            while (!todo.isEmpty() && seen.size() < 200) {
               BlockPos p = todo.poll();
               if (!mc.level.getBlockState(p).canBeReplaced() || !seen.add(p)) continue;
               for (net.minecraft.core.Direction q : net.minecraft.core.Direction.values()) todo.add(p.relative(q));
            }

            return seen.size();
         }
         return -1;
      });
      int used = on(() -> 64 - mc.player.getInventory().countItem(Items.OBSIDIAN));
      System.out.println("[PROBE] Fullbox " + nr + ": " + (done ? "fertig nach " + took + " ms" : "NICHT FERTIG") + ", " + (open >= 0 && open <= 8 ? "zu" : "OFFEN") + " (" + open + " Felder), " + used + " Obsidian, Ping " + ping() + ", Geister " + (Fern.ghosts - ghosts) + ", Klicks " + (Fern.clicks - clicks) + ", davon blind " + (Fern.blind - blind));
      on(() -> { f.set(false, false); return 0; });
   }
}
