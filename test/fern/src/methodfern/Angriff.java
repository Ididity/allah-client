package methodfern;

import static methodfern.Fern.log;
import static methodfern.Fern.on;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.ServerGate;
import methodclient.modules.Client;
import methodclient.modules.Combat;
import methodclient.modules.Crystal;
import methodclient.modules.Fight;
import methodclient.util.Act;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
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
         tidy();
         x = (int)home.x;
         z = (int)home.z;
         // Für die Stellen in der Welt braucht es keine Plattform
         if (Integer.getInteger("fern.triple", 6) + Integer.getInteger("fern.sprung", 4) + Integer.getInteger("fern.dtap", 4) + Integer.getInteger("fern.fullbox", 4) + Integer.getInteger("fern.kanten", 0) == 0 || arena(home)) fights();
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

   /** Räumt Plattformen weg, die nach einem Abbruch stehen geblieben sind. Nur, wenn dort nichts anderes steht als das, was der Test hinstellt. */
   private static void tidy() throws Exception {
      y = 220;
      for (String s : System.getProperty("fern.reste", "").split(";")) {
         if (!s.contains(",")) continue;
         x = Integer.parseInt(s.split(",")[0]);
         z = Integer.parseInt(s.split(",")[1]);
         cmd("gamemode spectator " + Fern.ME, "tp " + Fern.ME + " " + x + " " + y + " " + z);
         boolean there = false;
         for (int i = 0; i < 60 && !there; i++) {
            Thread.sleep(500);
            there = on(() -> mc.player.distanceToSqr(x, y, z) < 25 && loaded());
         }

         Thread.sleep(1500);
         int[] b = there ? on(Angriff::mine) : null;
         if (b == null || b[4] > 0 || b[5] == 0) {
            log("Rest bei " + s + (b == null ? " lädt nicht" : b[4] > 0 ? " bleibt, da steht auch anderes: " + b[4] : ": nichts mehr da"));
            continue;
         }

         for (int h = y - 5; h < y + 15; h += 5) cmd("fill " + b[0] + " " + h + " " + b[2] + " " + b[1] + " " + (h + 4) + " " + b[3] + " air");
         cmd("kill @e[type=end_crystal" + area() + "]", "kill @e[type=item" + area() + "]");
         Thread.sleep(2000);
         log("Rest bei " + s + ": " + b[5] + " Blöcke weggeräumt, übrig " + on(() -> mine()[5]));
      }
   }

   /** Was vom Test in der Luft steht: von x bis x, von z bis z, wie viel Fremdes, wie viel Eigenes. */
   private static int[] mine() {
      int[] b = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, 0, 0};
      for (BlockPos p : BlockPos.betweenClosed(x - R - 7, y - 5, z - R - 7, x + R + 7, y + 14, z + R + 7)) {
         var s = mc.level.getBlockState(p);
         if (s.isAir()) continue;
         if (!List.of("stone", "barrier", "obsidian", "cobblestone", "glowstone", "respawn_anchor", "fire").contains(name(p))) {
            b[4]++;
            continue;
         }

         b[0] = Math.min(b[0], p.getX());
         b[1] = Math.max(b[1], p.getX());
         b[2] = Math.min(b[2], p.getZ());
         b[3] = Math.max(b[3], p.getZ());
         b[5]++;
      }

      return b;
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

      for (int i = Integer.getInteger("fern.von", 1); i <= k && Fern.here(); i++) {
         for (land = 0; land < LAND.length && Fern.here(); land++) {
            if (!ONLY.isEmpty() && !List.of(ONLY.split(",")).contains(LAND[land]) && !List.of(ONLY.split(",")).contains("" + land)) continue;
            // Über den Graben springt nur der Client selbst, und das macht er nur beim D-Tap
            if (land < GAP) fight(i, false, false);
            if (i % 2 == 1) fight(i, true, false);
         }
      }

      land = -1;
      if (Integer.getInteger("fern.welt", 0) > 0) outside(Integer.getInteger("fern.welt"));
   }

   /** Zufällige Stellen an der Oberfläche der normalen Welt, mit allem, was da wächst. Je drei in einer Gegend. */
   private static void outside(int n) throws Exception {
      int[] old = {x, y, z};
      cmd("time set day");
      try {
         for (int i = 1; i <= n && Fern.here(); i++) {
            if (i % 3 == 1 && !travel(old[0], old[2])) break;
            fight(i, false, false);
            if (i % 2 == 1 && Fern.here()) fight(i, true, false);
         }
      } finally {
         x = old[0];
         y = old[1];
         z = old[2];
         wild = false;
      }
   }

   private static final java.util.Random LUCK = new java.util.Random();
   private static boolean wild;
   private static int wx, wz;

   /** Ein paar hundert Blöcke weiter. Falsch: Da ist überall nur Wasser, oder es lädt nicht. */
   private static boolean travel(int fromX, int fromZ) throws Exception {
      for (int k = 0; k < 8 && Fern.here(); k++) {
         double a = LUCK.nextDouble() * 2 * Math.PI, d = 500 + LUCK.nextInt(900);
         x = wx = fromX + (int)(d * Math.cos(a));
         z = wz = fromZ + (int)(d * Math.sin(a));
         cmd("gamemode spectator " + Fern.ME, "tp " + Fern.ME + " " + x + " 190 " + z);
         boolean there = false;
         for (int i = 0; i < 100 && !there; i++) {
            Thread.sleep(500);
            there = on(() -> mc.player.distanceToSqr(wx, 190, wz) < 25 && loaded());
         }

         Thread.sleep(2000);
         wild = there && on(() -> pick(6.0)) != null;
         log("Gegend " + wx + " " + wz + (wild ? " passt" : there ? " passt nicht" : " lädt nicht"));
         if (wild) return true;
      }

      return false;
   }

   private record Place(Vec3 me, Vec3 him, String text) {
   }

   /** Irgendeine Stelle, an der beide auf festem Boden stehen und ich gerade auf ihn zulaufen kann. Am liebsten da, wo es nicht flach ist. */
   private static Place pick(double back) {
      for (int i = 0; i < 4000; i++) {
         double hx = wx + LUCK.nextInt(57) - 28 + LUCK.nextDouble(), hz = wz + LUCK.nextInt(57) - 28 + LUCK.nextDouble(), hy = stand(hx, hz), my = hy;
         for (double b = 0.25; b <= back && !Double.isNaN(my); b += 0.25) {
            double g = stand(hx, hz - b);
            my = g >= my && g <= my + 1.0 ? g : Double.NaN;
         }

         if (Double.isNaN(my) || BlockPos.betweenClosedStream(BlockPos.containing(hx - 7, hy - 5, hz - 7), BlockPos.containing(hx + 7, hy + 4, hz + 7)).anyMatch(p -> !mc.level.getFluidState(p).isEmpty())) continue;
         int low = 0, high = 0;
         for (int a = -4; a <= 4; a++) {
            for (int b = -2; b <= 8; b++) {
               int t = top(Mth.floor(hx) + a, Mth.floor(hz) + b).getY() + 1 - (int)hy;
               low = Math.min(low, t);
               high = Math.max(high, t);
            }
         }

         if (low == 0 && high == 0 && i < 2000) continue;
         BlockPos f = BlockPos.containing(hx, hy, hz);
         return new Place(new Vec3(hx, my, hz - back), new Vec3(hx, hy, hz), String.format(Locale.ROOT, "%.2f %.0f %.2f auf %s, %s an den Füßen, rundherum bis %d runter und %d hoch", hx, hy, hz, name(f.below()), name(f), -low, high));
      }

      return null;
   }

   private static String name(BlockPos p) {
      return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(p).getBlock()).getPath();
   }

   /** Der oberste Block mit Blättern weggedacht. */
   private static BlockPos top(int bx, int bz) {
      BlockPos p = new BlockPos(bx, mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, bx, bz) - 1, bz);
      for (; p.getY() > mc.level.getMinY(); p = p.below()) {
         var s = mc.level.getBlockState(p);
         if (!s.getFluidState().isEmpty() || !s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.getCollisionShape(mc.level, p).isEmpty()) break;
      }

      return p;
   }

   /** Höhe, auf der ein Spieler dort steht. NaN: geht nicht. */
   private static double stand(double px, double pz) {
      int t = -1000;
      for (int i = 0; i < 4; i++) {
         BlockPos p = top(Mth.floor(px + (i % 2 == 0 ? -0.3 : 0.3)), Mth.floor(pz + (i < 2 ? -0.3 : 0.3)));
         if (!mc.level.getFluidState(p).isEmpty() || !mc.level.getBlockState(p).isCollisionShapeFullBlock(mc.level, p)) return Double.NaN;
         t = Math.max(t, p.getY() + 1);
      }

      return mc.level.noCollision(new net.minecraft.world.phys.AABB(px - 0.3, t, pz - 0.3, px + 0.3, t + 3.1, pz + 0.3)) ? t : Double.NaN;
   }

   /** Was um ihn herum anders ist als auf freier Fläche. Ich komme immer von Norden, er fliegt also nach Süden. */
   private static final String[] LAND = {"Kante", "Kante daneben", "Kante schräg", "Kante schräg nah", "Ecke runter", "Loch", "Wand", "Ecke", "Insel", "Graben"};
   private static final int GAP = LAND.length - 1;
   private static final String ONLY = System.getProperty("fern.nur", "");
   private static int land = -1;

   private static String fill(int x0, int y0, int z0, int x1, int y1, int z1, String what) {
      return "fill " + x0 + " " + y0 + " " + z0 + " " + x1 + " " + y1 + " " + z1 + " " + what;
   }

   private static String[] shape() {
      int a = z + 2;
      // Drei tief, darunter Stein und eine Barriere, sonst fällt jemand durch, sobald ein Crystal den Stein sprengt
      return switch (land < 0 ? "" : LAND[land]) {
         case "Kante" -> new String[]{fill(x - R, y - 3, a + 1, x + R, y - 1, z + R, "air")};
         case "Kante daneben" -> new String[]{fill(x + 1, y - 3, z - R, x + R, y - 1, z + R, "air")};
         case "Kante schräg" -> slant(a, 2);
         case "Kante schräg nah" -> slant(a, 1);
         case "Ecke runter" -> new String[]{fill(x - R, y - 3, a + 1, x + R, y - 1, z + R, "air"), fill(x + 1, y - 3, z - R, x + R, y - 1, a, "air")};
         case "Loch" -> new String[]{fill(x, y - 3, a + 2, x + 1, y - 1, a + 3, "air")};
         case "Wand" -> new String[]{fill(x - R, y, a + 1, x + R, y + 3, a + 1, "stone")};
         case "Ecke" -> new String[]{fill(x - R, y, a + 1, x + R, y + 3, a + 1, "stone"), fill(x + 1, y, z - R, x + 1, y + 3, a, "stone")};
         case "Insel" -> new String[]{fill(x - R, y - 3, a - 1, x + R, y - 1, z + R, "air"), fill(x - 1, y - 3, a - 1, x + 1, y - 1, a + 1, "stone")};
         case "Graben" -> new String[]{fill(x - R, y - 3, a - 1, x + R, y - 1, a - 1, "air")};
         default -> new String[0];
      };
   }

   /** Die Kante läuft diagonal hinter ihm vorbei, so viele Blöcke entfernt. */
   private static String[] slant(int a, int far) {
      List<String> all = new java.util.ArrayList<>();
      for (int i = far - R; i <= R - 2; i++) all.add(fill(Math.max(x - R, x + far - i), y - 3, a + i, x + R, y - 1, a + i, "air"));
      return all.toArray(String[]::new);
   }

   // Nie genau auf 0.7: Da steckt man ein Hundertmillionstel in der Wand daneben, und Grim lässt einen nicht mehr los
   private static final double[][] SPOT = {{0.5, 0.5}, {0.3, 0.6}, {0.69, 0.4}, {0.5, 0.95}, {0.05, 0.5}, {0.98, 0.98}};

   /** Frischer Boden, volle Taschen, beide an ihrem Platz. */
   private static boolean ready(int nr, double back) throws Exception {
      double[] s = SPOT[(nr - 1) % SPOT.length];
      Place at = new Place(new Vec3(x + s[0], y, z + 2 + s[1] - back), new Vec3(x + s[0], y, z + 2 + s[1]), "");
      if (wild) {
         at = on(() -> pick(back));
         if (at == null) return false;
         x = Mth.floor(at.him.x);
         y = (int)at.him.y;
         z = Mth.floor(at.him.z);
         log("Stelle " + nr + ": " + at.text);
      }

      Place go = at;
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

      String a = "netherite_%s[enchantments={protection:4}]";
      if (rounds++ % 4 == 0 || wild) {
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

      cmd("kill @e[type=end_crystal" + area() + "]");
      if (wild) {
         // Sonst schlägt ein Zombie mit
         for (String m : new String[]{"#undead", "#arthropod", "creeper", "witch", "slime", "enderman"}) cmd("kill @e[type=" + m + area() + "]");
      } else {
         cmd("fill " + box(y - 5, y - 5) + " barrier", "fill " + box(y - 4, y - 1) + " stone", "fill " + box(y, y + 14) + " air");
         cmd(shape());
      }

      cmd("kill @e[type=item" + area() + "]");
      // Der Reihe nach in die leere Leiste
      for (String i : new String[]{"netherite_sword[enchantments={sharpness:5}]", "obsidian 64", "end_crystal 64", "netherite_pickaxe[enchantments={efficiency:5}]", "golden_apple 64", "glowstone 64", "totem_of_undying", "respawn_anchor 16", "ender_pearl 13", "totem_of_undying 9"}) cmd("give " + Fern.ME + " " + i);
      cmd("give " + Fern.FOE + " totem_of_undying 9");
      if (HUMAN) {
         cmd("clear " + Fern.FOE + " netherite_sword", "give " + Fern.FOE + " netherite_sword[enchantments={sharpness:5}]");
         tell("Runde " + rounds + " beginnt");
      }

      cmd("tp " + Fern.ME + " " + String.format(Locale.ROOT, "%.2f %.0f %.2f 0 10", go.me.x, go.me.y, go.me.z), "tp " + Fern.FOE + " " + String.format(Locale.ROOT, "%.2f %.0f %.2f 180 0", go.him.x, go.him.y, go.him.z));
      on(() -> {
         mc.gui.setScreen(null);
         mc.player.getInventory().setSelectedSlot(6);
         return 0;
      });
      for (int i = 0; i < 100; i++) {
         Thread.sleep(100);
         if (i > 25 && on(() -> foe() != null && foe().distanceToSqr(go.him) < (HUMAN ? 144.0 : 0.3) && mc.player.onGround() && mc.player.getInventory().getItem(8).is(Items.ENDER_PEARL) && (HUMAN || foe().getMainHandItem().is(Items.TOTEM_OF_UNDYING)))
            // Erst wenn auch die Heilung angekommen ist. Manche Server verraten fremde Leben nicht, dann nur kurz warten
            && (i > 70 || on(() -> foe() != null && foe().getHealth() > 19.5F && mc.player.getHealth() > 19.5F))) return true;
      }

      log("nicht bereit: " + on(() -> foe() == null ? "kein Gegner" : foe().position() + " ich " + mc.player.position() + " " + mc.player.getInventory().getItem(8)));
      return false;
   }

   private static void fight(int nr, boolean dtap, boolean jump) throws Exception {
      String name = (dtap ? "D-Tap " : jump ? "Triple Sprung " : "Triple ") + (wild ? "Welt " : land < 0 ? "" : LAND[land] + " ");
      if (!ready(nr, dtap ? 2.6 : 6.0)) {
         log(name + nr + " fällt aus");
         return;
      }

      if (land >= 0 && LAND[land].equals("Ecke") && nr % 3 == 0) {
         // Ganz an die Wand gelehnt, wie man im Spiel oft steht
         on(() -> { mc.options.keyLeft.setDown(true); return 0; });
         Thread.sleep(300);
         on(() -> { mc.options.keyLeft.setDown(false); return 0; });
         Thread.sleep(200);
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
                  methodclient.util.Rot.look(() -> methodclient.util.Rot.body(e), 700.0, 0.3, 5);
                  return false;
               }

               tap.trigger(true, true);
               return true;
            }

            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            if (HUMAN) methodclient.util.Rot.look(() -> methodclient.util.Rot.body(e), 700.0, 0.3, 5);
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
