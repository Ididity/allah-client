package methodtest;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.ServerGate;
import methodclient.gui.ClickGui;
import methodclient.live.Live;
import methodclient.modules.Crystal;
import methodclient.util.Act;
import methodclient.util.Dmg;
import methodclient.util.Marks;
import methodclient.util.Press;
import methodclient.util.Seen;
import methodclient.util.Targets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Prüft den live injizierten Client. live/test/TestAgent holt die Klasse ins laufende Spiel, und zwar nur diese eine: innere Klassen gehen hier nicht. */
public class LiveTest extends io.netty.channel.ChannelDuplexHandler {
   static int bad;
   private static int booms;

   private static void check(String what, boolean ok) {
      System.out.println("[PROBE] " + (ok ? "OK   " : "FAIL ") + what);
      if (!ok) bad++;
   }

   private static <T> T on(Callable<T> c) throws Exception {
      return Minecraft.getInstance().submit(() -> {
         try {
            return c.call();
         } catch (Exception e) {
            throw new RuntimeException(e);
         }
      }).get();
   }

   private static long active() throws Exception {
      return on(() -> Modules.ALL.stream().filter(m -> !m.harmless && m.active()).count());
   }

   /** Bekommt der Client an den Stellen, an denen er sich ins Spiel einklinkt, wirklich etwas mit? Im Spiel-Thread rufen, eine Sekunde später heard. */
   static void hooks() {
      Minecraft mc = Minecraft.getInstance();
      var who = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(new java.util.UUID(7L, 7L), "Sammler"));
      who.setId(-4711);
      who.setPos(mc.player.position());
      var item = new net.minecraft.world.entity.item.ItemEntity(mc.level, mc.player.getX(), mc.player.getY(), mc.player.getZ(), new ItemStack(Items.END_CRYSTAL, 5));
      item.setId(-4712);
      mc.level.addEntity(who);
      mc.level.addEntity(item);
      mc.getConnection().handleTakeItemEntity(new net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket(-4712, -4711, 5));
      check("sieht, was andere aufheben", Seen.first(who).stream().anyMatch(e -> e.stack.is(Items.END_CRYSTAL) && e.stack.getCount() >= 5));
      mc.getConnection().handleEntityEvent(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(who, (byte)35));
      check("sieht, wenn ein Totem platzt", ghosts("fresh") > 0);
      mc.level.removeEntity(-4711, Entity.RemovalReason.DISCARDED);
      mc.level.removeEntity(-4712, Entity.RemovalReason.DISCARDED);

      // Mit allen Modulen an schwebt er manchmal ein Stück über dem Boden
      BlockPos feet = mc.player.blockPosition();
      for (int k = 0; k < 40 && mc.level.getBlockState(feet.below()).isAir(); k++) feet = feet.below();
      mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), new ItemStack(Items.OBSIDIAN, 64));

      check("zeigt, wo der Client etwas hinsetzt", place(feet, true));
      check("von Hand gesetzt leuchtet nichts", !place(feet, false));
      check("steuert die Lauftasten", steers(mc));
      Press.stay();
      // Beides erfährt der Server wie im normalen Spiel erst mit meinem nächsten Schritt, das prüft slower
      boolean told = Act.sprints();
      Act.dashNow();
      check("sprintet sofort los, aber ohne Paket mitten im Tick", mc.player.isSprinting() && Act.sprints() == told);
      Act.jog();
      check("hört sofort auf zu sprinten, auch ohne Paket mitten im Tick", !mc.player.isSprinting() && Act.calm() && Act.sprints() == told);
      fast = slow = false;
      asked = 0;
      int seen = methodclient.util.Life.splashes;
      mc.getConnection().handleLevelEvent(new net.minecraft.network.protocol.game.ClientboundLevelEventPacket(
         2007, feet, net.minecraft.world.effect.MobEffects.INSTANT_HEALTH.value().getColor(), false));
      check("bemerkt Heiltränke", methodclient.util.Life.splashes > seen);
      booms = Dmg.others;
      var server = mc.getSingleplayerServer();
      server.execute(() -> {
         var p = server.getPlayerList().getPlayers().get(0);
         p.level().explode(null, p.getX() + 6.0, p.getY() + 12.0, p.getZ(), 1.0F, Level.ExplosionInteraction.NONE);
      });
   }

   private static final String[] FAKES = {"vor mir", "hinter mir", "unsichtbar", "hinter einem Block"};
   private static BlockPos wall;

   /** Vier Spieler, die nur mein Spiel kennt. Angreifen darf der Client nur den, den ich sehe. Im Spiel-Thread rufen, eine halbe Sekunde später looked. */
   static void look() {
      Minecraft mc = Minecraft.getInstance();
      // Schräg nach oben, da steht nichts im Weg
      mc.player.setXRot(-50.0F);
      Vec3 eye = mc.player.getEyePosition(), front = Vec3.directionFromRotation(-50.0F, mc.player.getYRot()), side = Vec3.directionFromRotation(0.0F, mc.player.getYRot() + 90.0F);
      Vec3 far = eye.add(front.scale(9.0)).add(side.scale(4.0));
      Vec3[] at = {eye.add(front.scale(5.0)), eye.add(-front.x * 5.0, front.y * 5.0, -front.z * 5.0), eye.add(front.scale(5.0)).add(side.scale(-1.5)), far};
      for (int i = 0; i < 4; i++) {
         var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(new java.util.UUID(8L, i), "Fake" + i));
         p.setId(-4720 - i);
         p.setPos(at[i].x, at[i].y - 0.9, at[i].z);
         p.setOldPosAndRot();
         p.setInvisible(i == 2);
         mc.level.addEntity(p);
      }

      // Kommt der Wand-Spieler dahinter ganz zum Verschwinden? Drei mal drei Blöcke genau in der Mitte des Wegs
      wall = BlockPos.containing(eye.add(far.subtract(eye).scale(0.6)));
      for (BlockPos b : BlockPos.betweenClosed(wall.offset(-1, -1, -1), wall.offset(1, 1, 1))) mc.level.setBlock(b, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
   }

   /** Nach dem Injizieren lädt das Spiel Texturen und Töne neu und steht dabei. Wartet, bis die Welt wieder gezeichnet wird. */
   private static void ready() throws Exception {
      for (int i = 0; i < 300 && on(() -> Minecraft.getInstance().gui.overlay() != null); i++) Thread.sleep(100);
      frames(4);
   }

   /** Prüft die Haken. Wartet dabei auf Bilder und Pakete statt auf die Uhr, sonst ist ein langsamer Rechner schon ein Fehler. */
   private static void hooked() throws Exception {
      // Mit offenem Pausemenü steht das Spiel still
      on(() -> { Minecraft.getInstance().gui.setScreen(null); return 0; });
      Thread.sleep(300);
      on(() -> { hooks(); return 0; });
      frames(4);
      Thread.sleep(200);
      on(() -> { ghost(); return 0; });
      // Erst danach: Mit allen Modulen an dauert das Loslaufen manchmal ein paar Sekunden, und die Figur steht nur anderthalb
      for (int i = 0; i < 300 && !on(LiveTest::slower); i++) Thread.sleep(10);
      for (int i = 0; i < 200 && on(() -> Dmg.others <= booms); i++) Thread.sleep(50);
      on(() -> { heard(); return 0; });
   }

   /** Wartet, bis so viele neue Bilder gezeichnet sind, höchstens zehn Sekunden. */
   private static String frames(int n) throws Exception {
      java.lang.reflect.Field f = methodclient.render.Projector.class.getDeclaredField("at");
      f.setAccessible(true);
      long start = System.currentTimeMillis(), last = f.getLong(null);
      int k = 0;
      while (k < n && System.currentTimeMillis() - start < 10000L) {
         Thread.sleep(5L);
         long now = f.getLong(null);
         if (now != last) {
            last = now;
            k++;
         }
      }

      return k + " Bilder in " + (System.currentTimeMillis() - start) + " ms";
   }

   static void looked() {
      Minecraft mc = Minecraft.getInstance();
      StringBuilder seen = new StringBuilder();
      boolean ok = methodclient.render.Projector.fresh();
      for (int i = 0; i < 4; i++) {
         Entity e = mc.level.getEntity(-4720 - i);
         boolean r = e != null && Targets.foe(e);
         if (r) seen.append(seen.isEmpty() ? "" : ", ").append(FAKES[i]);
         ok &= e != null && Targets.enemy(e) && r == (i == 0);
         mc.level.removeEntity(-4720 - i, Entity.RemovalReason.DISCARDED);
      }

      for (BlockPos b : BlockPos.betweenClosed(wall.offset(-1, -1, -1), wall.offset(1, 1, 1))) mc.level.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
      check("greift nur Spieler an, die ich sehe (" + seen + ")", ok);
   }

   /** Laufe ich, wenn der Client es will, und bleibe ich stehen, wenn er es will? */
   private static boolean steers(Minecraft mc) {
      // Mit Freecam fliegt nur die Kamera, ich selbst stehe dann immer
      Module cam = Modules.get(methodclient.modules.Movement.Freecam.class);
      if (cam.enabled()) {
         cam.set(false, false);
      }

      // Andere Module halten mich manchmal kurz an, zum Beispiel Auto Totem, solange das Inventar offen ist
      for (int k = 0; k < 8; k++) {
         Press.go(false, false, true, false);
         mc.player.input.tick();
         boolean runs = moves(mc);
         Press.go(false, false, false, false);
         mc.player.input.tick();
         if (runs && !moves(mc)) {
            return true;
         }
      }

      return false;
   }

   private static boolean moves(Minecraft mc) {
      var i = mc.player.input.keyPresses;
      return i.forward() || i.backward() || i.left() || i.right();
   }

   /** Setzt einen Block neben mir. Leuchtet er danach? client: als käme der Klick vom Client und nicht von der Maus. */
   private static boolean place(BlockPos feet, boolean client) {
      Minecraft mc = Minecraft.getInstance();

      for (BlockPos q : BlockPos.betweenClosed(feet.offset(-3, -2, -3), feet.offset(3, 0, 3))) {
         if (!mc.level.getBlockState(q).canBeReplaced() && mc.level.getBlockState(q.above()).isAir()) {
            BlockPos on = q.immutable();
            field(Act.class, "clicking", null, client);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0.0, 0.5, 0.0), Direction.UP, on, false));
            field(Act.class, "clicking", null, false);
            if (Marks.ALL.stream().anyMatch(m -> m.by == null && m.done && m.cells.contains(on.above()))) {
               return true;
            }

            if (!client && mc.level.getBlockState(on.above()).is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
               return false;
            }
         }
      }

      // Es ging nirgends: Beides ist dann falsch
      return !client;
   }

   /** Liest ein verstecktes Feld. Mit value wird es vorher gesetzt. */
   private static Object field(Class<?> c, String name, Object of, Object... value) {
      try {
         var f = c.getDeclaredField(name);
         f.setAccessible(true);
         if (value.length > 0) {
            f.set(of, value[0]);
         }

         return f.get(of);
      } catch (ReflectiveOperationException e) {
         throw new RuntimeException(e);
      }
   }

   private static int ghosts(String list) {
      return ((java.util.List<?>)field(methodclient.modules.Render.PopGhost.class, list, Modules.get(methodclient.modules.Render.PopGhost.class))).size();
   }

   /** Eine halbe Sekunde nach hooks. */
   static void ghost() {
      check("zeichnet die Figur, wo das Totem geplatzt ist", ghosts("ghosts") > 0);
   }

   /** Der Server weiß, dass ich sprinte, und danach, dass ich nicht mehr sprinte. */
   private static boolean fast, slow;

   private static int asked;

   /**
    * In den nächsten Ticks nach hooks immer wieder aufrufen, bis es wahr ist: Erst sprintet er los, und sobald der Server das weiß, bleibt er
    * stehen. Nur langsamer werden reicht nicht, mit allen Modulen an sprintet er sonst gleich wieder los.
    */
   static boolean slower() {
      var p = Minecraft.getInstance().player;
      if (asked++ < 6) {
         System.out.println("[PROBE] Sprint: Server " + Act.sprints() + ", ich " + p.isSprinting() + ", vor " + p.input.hasForwardImpulse() + ", Tempo " + p.getDeltaMovement().horizontalDistance());
      }

      // Kommt er lange nicht los: Was hält ihn fest?
      if (!fast && asked % 60 == 0) {
         System.out.println("[PROBE] kommt nicht los: Hunger " + p.getFoodData().getFoodLevel() + ", benutzt " + p.isUsingItem() + ", Boden " + p.onGround() + ", Wasser " + p.isInWater() + ", fliegt " + p.getAbilities().flying + "/" + p.isFallFlying()
            + ", stößt an " + p.horizontalCollision + ", sitzt " + p.isPassenger() + ", Ort " + p.position() + ", Tempo " + p.getDeltaMovement() + ", Tasten " + p.input.keyPresses + ", FPS " + Minecraft.getInstance().getFps() + ", Bild " + Minecraft.getInstance().gui.screen());
      }

      if (!fast) {
         free();
         fast = Act.dash();
      }

      Press.go(!fast, false, false, false);
      return slow |= fast && !Act.sprints();
   }

   /** Mit allen Modulen an steht er manchmal in einer geschlossenen Fullbox und kann gar nicht loslaufen. Schafft Platz, im Spiel und auf dem Server. */
   private static void free() {
      Minecraft mc = Minecraft.getInstance();
      var server = mc.getSingleplayerServer();
      BlockPos me = mc.player.blockPosition();
      var where = mc.level.dimension();
      clear(mc.level, me);
      server.execute(() -> clear(server.getLevel(where), me));
   }

   private static void clear(Level level, BlockPos me) {
      for (BlockPos b : BlockPos.betweenClosed(me.offset(-3, 0, -3), me.offset(3, 2, 3))) {
         if (!level.getBlockState(b).isAir()) level.setBlock(b.immutable(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
      }
   }

   static void heard() {
      check("sagt dem Server, dass ich sprinte", fast);
      check("sagt dem Server, dass der Sprint vorbei ist", slow);
      Press.stay();
      check("hört Explosionen von anderen", Dmg.others > booms);
   }

   private static volatile Husk foe;
   private static final List<Integer> pops = new ArrayList<>();

   private static void say(MinecraftServer s, String... todo) {
      s.executeBlocking(() -> {
         for (String t : todo) s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), t);
      });
   }

   private static final boolean TRACE = Boolean.getBoolean("methodclient.ttaptrace");
   private static final List<String> track = new ArrayList<>();
   private static int seen;

   /** Zählt auf dem Server, welches Totem in welchem Tick platzt, und legt neue nach. */
   private static void refill(MinecraftServer s) {
      s.executeBlocking(() -> {
         if (TRACE && foe != null && s.getTickCount() != seen) {
            // Wo er wirklich ist, zum Vergleich mit dem, was der Client ausrechnet
            seen = s.getTickCount();
            Vec3 v = foe.getDeltaMovement(), me = s.getPlayerList().getPlayers().get(0).position();
            track.add(String.format(java.util.Locale.ROOT, "[SRV] T%d c%d er %.3f %.3f %.3f v %.3f %.3f %.3f ich %.3f %.3f %.3f uhr %.2f", seen, methodclient.util.Inv.now(), foe.getX(), foe.getY(), foe.getZ(), v.x, v.y, v.z, me.x, me.y, me.z, System.nanoTime() / 1.0E6));
         }

         for (EquipmentSlot h : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            if (foe != null && foe.isAlive() && foe.getItemBySlot(h).isEmpty()) {
               pops.add(s.getTickCount());
               foe.setItemSlot(h, new ItemStack(Items.TOTEM_OF_UNDYING));
            }
         }
      });
   }

   /** Verschiebt den Takt vom Spiel gegen den vom Server: Echte Server fangen ihre Ticks auch irgendwann an. */
   private static void shift(int ms) throws Exception {
      on(() -> {
         Minecraft mc = Minecraft.getInstance();
         for (java.lang.reflect.Field f : Minecraft.class.getDeclaredFields()) {
            if (f.getType() == net.minecraft.client.DeltaTracker.Timer.class) {
               f.setAccessible(true);
               Object timer = f.get(mc);
               for (java.lang.reflect.Field t : timer.getClass().getDeclaredFields()) {
                  if (t.getType() == long.class) {
                     t.setAccessible(true);
                     t.setLong(timer, t.getLong(timer) - ms);
                  }
               }
            }
         }

         return 0;
      });
   }

   /** Alles zwischen Spiel und Server braucht so lange wie über das Internet. 0: wieder ohne. */
   private static void ping(int ms) throws Exception {
      net.minecraft.network.Connection c = Minecraft.getInstance().getConnection().getConnection();
      for (java.lang.reflect.Field f : net.minecraft.network.Connection.class.getDeclaredFields()) {
         if (f.getType() == io.netty.channel.Channel.class) {
            f.setAccessible(true);
            io.netty.channel.ChannelPipeline p = ((io.netty.channel.Channel)f.get(c)).pipeline();
            if (p.get("methodping") != null) p.remove("methodping");
            if (ms > 0) {
               half = ms * 500000L;
               p.addFirst("methodping", new LiveTest());
            }
         }
      }
   }

   /** So lange braucht alles in eine Richtung, in Nanosekunden. */
   private static volatile long half;

   @Override
   public void channelRead(io.netty.channel.ChannelHandlerContext x, Object o) {
      x.executor().schedule(() -> { x.fireChannelRead(o); }, half, java.util.concurrent.TimeUnit.NANOSECONDS);
   }

   @Override
   public void write(io.netty.channel.ChannelHandlerContext x, Object o, io.netty.channel.ChannelPromise done) {
      x.executor().schedule(() -> { x.writeAndFlush(o, done); }, half, java.util.concurrent.TimeUnit.NANOSECONDS);
   }

   /** Ein echtes Triple wie bei einem Spieler: anlaufen, aus dem Sprint schlagen, W halten, den Rest macht der Client. Der Gegner trägt Netherit mit Schutz 4, beim Übungs-Bot fehlt er an der Hose. */
   private static boolean fight(int nr, boolean full) throws Exception {
      Minecraft mc = Minecraft.getInstance();
      MinecraftServer s = mc.getSingleplayerServer();
      int y = 200, x = 8, z = 8;
      String prot = "components:{\"minecraft:enchantments\":{\"minecraft:protection\":4}}", totem = "{id:\"minecraft:totem_of_undying\",count:1}", box = (x - 15) + " %d " + (z - 15) + " " + (x + 15) + " %d " + (z + 15);
      say(s, "difficulty hard", "gamemode survival @p", "time set noon", "kill @e[type=!player]", "effect clear @p", "effect give @p instant_health 1 10 true", "tp @p " + x + ".5 " + (y + 1) + " " + (z - 5) + ".5 0 5");
      Thread.sleep(700L);
      say(s, "fill " + String.format(box, y - 3, y - 1) + " stone", "fill " + String.format(box, y, y + 16) + " air", "tp @p " + x + ".5 " + y + " " + (z - 5) + ".5 0 5", "clear @p",
         "item replace entity @p hotbar.0 with netherite_sword[enchantments={sharpness:5}]", "item replace entity @p hotbar.1 with obsidian 64", "item replace entity @p hotbar.2 with end_crystal 64", "item replace entity @p hotbar.3 with netherite_pickaxe",
         "item replace entity @p hotbar.4 with golden_apple 64", "item replace entity @p hotbar.5 with glowstone 64", "item replace entity @p hotbar.6 with totem_of_undying", "item replace entity @p hotbar.7 with respawn_anchor 16", "item replace entity @p hotbar.8 with ender_pearl 13",
         "item replace entity @p weapon.offhand with totem_of_undying", "item replace entity @p armor.head with netherite_helmet[enchantments={protection:4}]", "item replace entity @p armor.chest with netherite_chestplate[enchantments={protection:4}]",
         "item replace entity @p armor.legs with netherite_leggings[enchantments={protection:4}]", "item replace entity @p armor.feet with netherite_boots[enchantments={protection:4}]",
         "summon husk " + x + ".5 " + y + " " + (z + 2) + ".5 {PersistenceRequired:1b,attributes:[{id:\"minecraft:movement_speed\",base:0.0d}],equipment:{head:{id:\"minecraft:netherite_helmet\",count:1," + prot + "},chest:{id:\"minecraft:netherite_chestplate\",count:1," + prot
            + "},legs:{id:\"minecraft:netherite_leggings\",count:1" + (full ? "," + prot : "") + "},feet:{id:\"minecraft:netherite_boots\",count:1," + prot + "},mainhand:" + totem + ",offhand:" + totem + "}}");
      pops.clear();
      on(() -> {
         mc.gui.setScreen(null);
         mc.player.getInventory().setSelectedSlot(6);
         Modules.get(Crystal.AutoTTap.class).set(true, false);
         return 0;
      });
      Thread.sleep(1200L);
      s.executeBlocking(() -> foe = s.overworld().getEntitiesOfClass(Husk.class, new AABB(x - 15, y - 5, z - 15, x + 15, y + 16, z + 15)).stream().findFirst().orElse(null));
      if (foe == null) {
         System.out.println("[PROBE] Triple " + nr + ": kein Gegner");
         return false;
      }

      int id = foe.getId();
      long end = System.currentTimeMillis() + 5000L;
      boolean hit = false;
      while (!hit && System.currentTimeMillis() < end) {
         hit = on(() -> {
            Entity e = mc.level.getEntity(id);
            if (e == null) return false;

            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(mc.player.getX() - e.getX(), e.getZ() - mc.player.getZ())));
            if (!mc.player.isSprinting() || Act.distance(e) > 2.2 || !(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult h) || h.getEntity() != e) return false;

            // Wie ein echter Mausklick: Das Spiel schlägt im nächsten Tick zu
            net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyAttack.saveString()));
            return true;
         });
         Thread.sleep(4L);
      }

      int t0 = s.getTickCount();
      Crystal.AutoTTap tap = Modules.get(Crystal.AutoTTap.class);
      boolean ran = false;
      // Der Klick zählt erst im nächsten Tick
      for (int i = 0; i < 40 && hit && !ran; i++) {
         ran = on(tap::running);
         Thread.sleep(5L);
      }

      end = System.currentTimeMillis() + 8000L;
      while (hit && System.currentTimeMillis() < end && on(tap::running)) {
         refill(s);
         Thread.sleep(4L);
      }

      for (int i = 0; i < 40; i++) {
         refill(s);
         Thread.sleep(5L);
      }

      on(() -> {
         mc.options.keyUp.setDown(false);
         mc.options.keySprint.setDown(false);
         return 0;
      });
      int[] left = new int[3];
      s.executeBlocking(() -> {
         var p = s.getPlayerList().getPlayers().get(0);
         left[0] = 64 - p.getInventory().countItem(Items.OBSIDIAN);
         left[1] = 64 - p.getInventory().countItem(Items.END_CRYSTAL);
         left[2] = p.isAlive() ? 1 : 0;
      });
      track.forEach(System.out::println);
      track.clear();
      System.out.println("[PROBE] Triple " + nr + (full ? " (voller Schutz): " : ": ") + (hit ? ran ? "" : "läuft nicht los, " : "kein Schlag, ") + pops.size() + " Pops nach " + pops.stream().map(t -> String.valueOf(t - t0)).toList() + " Ticks, " + left[0] + " Obsidian, " + left[1] + " Crystals, "
         + mc.getFps() + " FPS" + (left[2] == 1 ? "" : ", ICH TOT"));
      return pops.size() >= 3 && left[2] == 1;
   }

   public static void run(String phase) throws Exception {
      Minecraft mc = Minecraft.getInstance();
      switch (phase) {
         case "on" -> {
            ready();
            // Freie Sicht: Oft steht hier noch die Selbst-Box einer früheren Prüfung
            say(mc.getSingleplayerServer(), "execute at @p run fill ~-9 ~ ~-9 ~9 ~12 ~9 air");
            Thread.sleep(1000);
            on(() -> { look(); return 0; });
            // Gesehen zählt erst, was in einem neuen Bild war. Direkt nach dem Laden kann ein Bild hier lange dauern
            System.out.println("[PROBE] " + frames(4));
            Thread.sleep(300);
            on(() -> { looked(); return 0; });
            check("Live an, in einer Welt", Live.on && on(() -> mc.level != null && ServerGate.allowed()));
            for (Module m : Modules.ALL) {
               if (m.switchable && !m.name.equals("Alles aus")) {
                  on(() -> { m.set(true, false); return 0; });
                  Thread.sleep(60);
               }
            }

            System.out.println("[PROBE] aktiv: " + on(() -> Modules.ALL.stream().filter(Module::active).count()) + " von " + Modules.ALL.size());
            for (Object[] g : new Object[][]{{"2b2t.org", true, false}, {"example.invalid", false, false}, {"example.invalid", true, true}, {"hugosmp.net", false, true}}) {
               on(() -> {
                  ServerGate.mustWarn((String)g[0], null);
                  if ((Boolean)g[2]) ServerGate.confirm((String)g[0], null);
                  ServerGate.pretendAddress = (String)g[0];
                  ServerGate.pretend = true;
                  return 0;
               });
               Thread.sleep(300);
               check("als " + g[0] + " -> " + g[1], on(ServerGate::allowed).equals(g[1]) && active() > 0 == (Boolean)g[1]);
            }

            on(() -> { ServerGate.pretend = false; mc.gui.setScreen(null); return 0; });
         }
         case "haken" -> hooked();
         case "kampf" -> {
            int good = 0;
            on(() -> {
               Modules.get(Crystal.AutoTTap.class).set(true, false);
               return 0;
            });
            Thread.sleep(8000L);
            // Zum Messen auch mehr Kämpfe und nur gegen den Übungs-Bot
            int all = Integer.getInteger("methodtest.runden", 8);
            boolean bot = Boolean.getBoolean("methodtest.nurbot");
            ping(Integer.getInteger("methodtest.ping", 0));
            for (int k = 1; k <= all; k++) {
               if (fight(k, !bot && k % 2 == 0)) good++;
               shift(17);
            }

            ping(0);

            check("Triple im injizierten Spiel, " + good + " von " + all + " mal", good >= all - 1);
         }
         case "menu" -> on(() -> { mc.gui.setScreen(new ClickGui()); return 0; });
         case "cyber" -> on(() -> {
            Modules.get(methodclient.modules.Client.Menu.class).style.value = 1;
            mc.gui.setScreen(new ClickGui());
            return 0;
         });
         case "karten" -> on(() -> { mc.gui.setScreen(new methodclient.gui.Minigame.Blackjack(null)); return 0; });
         case "pause" -> { on(() -> { mc.gui.setScreen(new PauseScreen(true)); return 0; }); }
         case "zu" -> { on(() -> { mc.gui.setScreen(null); return 0; }); }
         case "off" -> {
            check("nach dem Entfernen läuft nichts mehr", !Live.on && active() == 0 && on(() -> mc.gui.screen() == null || !mc.gui.screen().getClass().getName().startsWith("allah")));
            java.nio.file.Path log = mc.gameDirectory.toPath().resolve("logs").resolve("latest.log");
            long spuren = 0;
            if (java.nio.file.Files.exists(log)) {
               for (String line : java.nio.file.Files.readAllLines(log, java.nio.charset.StandardCharsets.UTF_8)) {
                  String low = line.toLowerCase(java.util.Locale.ROOT);
                  if (low.contains("methodclient") || low.contains("itemmixer") || low.contains("method client") || low.contains("cyber client") || low.contains("[auto t-tap]")) {
                     spuren++;
                     if (spuren <= 3) System.out.println("[PROBE] Rest-Spur: " + line);
                  }
               }
            }
            check("keine Client-Spuren mehr in latest.log (" + spuren + ")", spuren == 0);
            java.util.List<String> threads = Thread.getAllStackTraces().keySet().stream().map(Thread::getName).filter(n -> n.startsWith("Allah")).sorted().toList();
            System.out.println("[PROBE] Threads danach: " + threads);
            check("Rechen-Threads sind weg", threads.isEmpty());
         }
         case "leave" -> { mc.execute(Live::remove); Thread.sleep(3000); }
         case "again" -> {
            ready();
            check("erneut injiziert, Einstellungen noch da", Live.on && active() > 20);
            hooked();
         }
         default -> check("unbekannt " + phase, false);
      }

      System.out.println("[PROBE] Phase " + phase + " fertig, Fehler=" + bad);
   }
}
