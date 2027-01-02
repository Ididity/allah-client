package methodbench;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.modules.Crystal;
import methodclient.util.Act;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** T-Tap in vielen Lagen: Position auf dem Block, Abstand, Winkel, Bewegung, Gelände, Gegner-Art und Ping. */
public final class Bench implements FabricClientGameTest {
   private static ClientGameTestContext c;
   private static MinecraftServer s;
   private static ServerLevel l;
   private static ServerPlayer me;
   private static Dummy dummy;
   private static LivingEntity foe;
   private static Field charge;
   private static Method latency;
   private static java.util.Random dice;
   /** Beim Husk zählen nur die verbrauchten Totems. */
   private static volatile int husk;
   /** -Dbench.perle=false: ohne Enderperlen in der Hotbar. */
   private static final boolean PEARLS = !"false".equals(System.getProperty("bench.perle"));
   /** Wie im echten Spiel: Meine Totems füllt niemand auf, nur Auto Totem aus dem Inventar. */
   private static final boolean REAL = Boolean.getBoolean("bench.echt");
   /** Tasten, die der Spieler im Test gerade wirklich festhält. */
   public static final java.util.Set<Integer> HELD = java.util.concurrent.ConcurrentHashMap.newKeySet();
   /** Wie oft mich ein Totem gerettet hat, wie oft ich gestorben wäre und was ich bei jedem Sprengen in der Hand hatte. */
   private static int saved, killed;
   private static String hands = "";

   /** Was mein Spiel beim Losschicken eines Schlags dachte. */
   private record Swing(float charge, boolean sprint, int cool, double far) {
   }

   private static final java.util.ArrayDeque<Swing> swings = new java.util.ArrayDeque<>();
   /** Schläge in diesem Kampf: alle, und wie viele davon nichts gebracht haben. */
   private static int blows, duds;

   /** Mein Spiel schickt gerade einen Schlag los. */
   public static void swung(Minecraft mc, Entity e) {
      LivingEntity f = foe;
      if (f != null && e.getId() == f.getId() && e instanceof LivingEntity x) {
         synchronized (swings) {
            swings.add(new Swing(mc.player.getAttackStrengthScale(0.5F), mc.player.isSprinting(), methodclient.util.Dmg.protectedFor(x), Act.distance(e)));
         }
      }
   }

   /** Jetzt kommt er beim Server an: Zählt er dort auch, und gibt es den Schub vom Sprint? */
   public static void arrived(ServerPlayer p, Entity e) {
      if (p != me || e != foe) {
         return;
      }

      Swing w;
      synchronized (swings) {
         w = swings.poll();
      }

      if (w == null) {
         return;
      }

      float q = p.getAttackStrengthScale(0.5F);
      int cool = foe.damageCooldownTime;
      String why = cool > 10 ? "geschützt" : !w.sprint ? "ok" : q <= 0.9F ? "zu schwach" : !p.isSprinting() ? "ohne Sprint" : !foe.onGround() ? "Luft" : "ok";
      blows++;
      duds += why.equals("ok") ? 0 : 1;
      System.out.println(String.format(Locale.ROOT, "[BENCH] SCHLAG %d|t%d|%s|%s|Ladung %.2f>%.2f|Sprint %b>%b|Schutz %d>%d|Abstand %.2f", current == null ? -1 : current.id, Sync.cycle, why,
         net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath(), w.charge, q, w.sprint, p.isSprinting(), w.cool, Math.max(0, cool - 10), w.far));
   }

   /** true: Ich wäre jetzt tot. */
   public static boolean mine(LivingEntity e, boolean totem, String by) {
      if (e != me || phase < 1) {
         return e == me && !totem;
      }

      if (totem) {
         saved++;
      } else {
         killed++;
         System.out.println("[BENCH] TOD durch " + by + " an " + e.position());
      }

      return !totem;
   }

   public static void burst(ServerPlayer p) {
      if (p == me && phase >= 1) {
         Item i = p.getMainHandItem().getItem();
         hands += i == Items.TOTEM_OF_UNDYING ? "T" : i == Items.END_CRYSTAL ? "c" : i == Items.OBSIDIAN ? "o" : p.getMainHandItem().isEmpty() ? "-" : "w";
      }
   }

   static ItemStack item(Item i, Object... ench) {
      ItemStack t = new ItemStack(i);

      for (int k = 0; k < ench.length; k += 2) {
         if ((Integer)ench[k + 1] > 0) {
            @SuppressWarnings("unchecked")
            ResourceKey<Enchantment> e = (ResourceKey<Enchantment>)ench[k];
            t.enchant(l.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(e), (Integer)ench[k + 1]);
         }
      }

      return t;
   }

   static void armor(LivingEntity e, int prot) {
      e.setItemSlot(EquipmentSlot.HEAD, item(Items.NETHERITE_HELMET, Enchantments.PROTECTION, prot));
      e.setItemSlot(EquipmentSlot.CHEST, item(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, prot));
      e.setItemSlot(EquipmentSlot.LEGS, item(Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, prot));
      e.setItemSlot(EquipmentSlot.FEET, item(Items.NETHERITE_BOOTS, Enchantments.PROTECTION, prot));
   }

   private static final java.util.Random wobble = new java.util.Random(5L);
   private static int since;

   /** Was an dieser Lage besonders ist: seine Wirkungen, seine Rüstung, einer, der danebensteht. */
   private static void wild(Variant v, Land.Place at) {
      since = 0;
      wobble.setSeed(v.id);
      java.util.function.Consumer<MobEffectInstance> give = e -> {
         if (dummy != null) dummy.effect(e);
         else foe.addEffect(e);
      };
      if (v.is("Goldapfel")) {
         give.accept(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 0));
         give.accept(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
      }

      if (v.is("Zauberapfel")) {
         give.accept(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 3));
         give.accept(new MobEffectInstance(MobEffects.REGENERATION, 400, 1));
         give.accept(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 0));
         give.accept(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000, 0));
      }

      if (v.is("er schnell")) give.accept(new MobEffectInstance(MobEffects.SPEED, 9999, 1));
      if (v.is("er Sprungkraft")) give.accept(new MobEffectInstance(MobEffects.JUMP_BOOST, 9999, 1));
      if (v.is("er sanfter Fall")) give.accept(new MobEffectInstance(MobEffects.SLOW_FALLING, 9999, 0));
      if (v.is("Diamant")) {
         foe.setItemSlot(EquipmentSlot.HEAD, item(Items.DIAMOND_HELMET, Enchantments.PROTECTION, 4));
         foe.setItemSlot(EquipmentSlot.CHEST, item(Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 4));
         foe.setItemSlot(EquipmentSlot.LEGS, item(Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 4));
         foe.setItemSlot(EquipmentSlot.FEET, item(Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 4));
      }

      if (v.is("Explosionsschutz")) foe.setItemSlot(EquipmentSlot.LEGS, item(Items.NETHERITE_LEGGINGS, Enchantments.BLAST_PROTECTION, 4));
      if (v.is("er schleicht")) {
         if (dummy != null) dummy.sneak();
         else foe.setShiftKeyDown(true);
      }

      if (v.is("er schlägt zurück") && dummy != null) {
         dummy.armed = true;
         foe.setItemSlot(EquipmentSlot.MAINHAND, item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5));
      }

      if (v.is("zweiter Gegner")) {
         java.util.Random r = new java.util.Random(v.id * 77L + 1L);
         r.nextLong();
         double a = r.nextDouble() * Math.PI * 2.0, d = 1.5 + r.nextDouble() * 1.8;
         Vec3 p = at.enemy().add(Math.cos(a) * d, 0.0, Math.sin(a) * d);
         if (p.distanceTo(at.me()) > 1.5) {
            Husk h = EntityTypes.HUSK.create(l, EntitySpawnReason.COMMAND);
            h.setPersistenceRequired();
            h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            h.snapTo(p.x, p.y + 0.01, p.z, 0.0F, 0.0F);
            armor(h, 4);
            h.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            l.addFreshEntity(h);
         }
      }
   }

   /** Wo er wirklich war, als der Server meine Pakete bekam, und was ich dafür vorhergesagt hatte. */
   private static final boolean TRACE = Boolean.getBoolean("bench.trace");
   private static final boolean DTAP = Boolean.getBoolean("bench.dtap");
   private static final int[] AHEAD = {0, 1, 2, 4, 6, 8, 10, 14, 20};
   private static final java.util.Map<Long, Vec3> truth = new java.util.concurrent.ConcurrentHashMap<>();
   private static final java.util.List<Object[]> guesses = new java.util.ArrayList<>();
   private static final java.util.TreeMap<String, java.util.List<double[]>> errors = new java.util.TreeMap<>();
   private static volatile int watch = -1;
   private static volatile int phase;
   private static volatile Variant current;

   static void predict(Minecraft mc) {
      if (watch < 0 || mc.level == null || !(mc.level.getEntity(watch) instanceof LivingEntity e)) return;

      long at = Sync.cycle + 1L + Sync.up;

      for (int k : AHEAD) {
         guesses.add(new Object[]{at + k, k, phase, methodclient.util.Spots.ahead(e, k - 1).pos(), at});
      }

      if (TRACE) {
         var f = methodclient.util.Spots.ahead(e, -1);
         System.out.println(String.format(Locale.ROOT, "[BENCH] ich t%d erwartet %.3f %.3f %.3f v %.3f %.3f %.3f lenkt %.3f %.3f boden %b mensch %b ping %d", at, f.x, f.y, f.z, f.vx, f.vy, f.vz, f.ix, f.iz, f.ground, f.human, methodclient.util.Spots.ping()));
      }
   }

   /** Vergleicht nach jeder Runde die Vorhersagen mit dem, was wirklich passiert ist. */
   private static void check(Variant v) {
      for (Object[] g : guesses) {
         Vec3 real = truth.get((Long)g[0]);
         if (real == null) continue;

         // Zwischen Vorhersage und Eintreffen darf nichts Neues passiert sein
         boolean clean = true;
         for (long h : events) if (h >= (Long)g[4] && h <= (Long)g[0]) clean = false;
         if (!clean) continue;

         Vec3 p = (Vec3)g[3];
         errors.computeIfAbsent(String.format(Locale.ROOT, "%s Phase %d Ticks %02d", Variant.KIND[v.kind], (Integer)g[2], (Integer)g[1]), x -> new java.util.ArrayList<>())
            .add(new double[]{Math.hypot(p.x - real.x, p.z - real.z), p.y - real.y, v.id});
      }

      guesses.clear();
      truth.clear();
      events.clear();
   }

   /** Mein Ping in dieser Runde. Ein echter Server hat nicht alle paar Sekunden einen anderen, darum gilt das in der Runde davor Gemessene nicht mehr. */
   static void ping(Minecraft mc, int ticks) throws ReflectiveOperationException {
      latency.invoke(mc.getConnection().getPlayerInfo(mc.player.getUUID()), ticks * 50);

      try {
         for (String f : new String[]{"trips", "acks"}) {
            java.lang.reflect.Field g = methodclient.util.Spots.class.getDeclaredField(f);
            g.setAccessible(true);
            Object o = g.get(null);
            java.lang.reflect.Field n = o.getClass().getDeclaredField("n");
            n.setAccessible(true);
            n.setInt(o, 0);
         }
      } catch (NoSuchFieldException e) {
         // Bis 1.9.21 merkte er selbst, dass der Ping nicht mehr passt
      }
   }

   static final java.util.List<Long> events = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

   /** Schlag oder Explosion hat ihn erreicht. */
   static void struck(boolean blast) {
      events.add(Sync.cycle);
      if (TRACE) System.out.println("[BENCH] " + (blast ? "Explosion" : "Schlag") + " t" + Sync.cycle);
      phase++;
   }

   /** Bleibt der Sprint auch seitwärts und rückwärts an? Misst das Tempo auf ebenem Boden. */
   private static void sprint(ClientGameTestContext ctx) {
      for (boolean all : new boolean[]{false, true}) {
         for (String way : new String[]{"vor", "zurück", "links", "rechts"}) {
            net.minecraft.client.KeyMapping[] key = new net.minecraft.client.KeyMapping[1];
            Vec3[] p = new Vec3[2];
            int[] on = new int[1];
            c.runOnClient(mc -> {
               Module m = Modules.get(methodclient.modules.Movement.Sprint.class);
               for (var x : m.settings) if (x.name.equals("In alle Richtungen")) ((methodclient.core.Setting.Bool)x).value = all;
               if (!m.enabled()) m.toggle();
               key[0] = switch (way) {
                  case "vor" -> mc.options.keyUp;
                  case "zurück" -> mc.options.keyDown;
                  case "links" -> mc.options.keyLeft;
                  default -> mc.options.keyRight;
               };
               mc.player.setYRot(90.0F);
               key[0].setDown(true);
            });
            c.waitTicks(12);
            c.runOnClient(mc -> p[0] = mc.player.position());

            for (int i = 0; i < 20; i++) {
               c.waitTicks(1);
               c.runOnClient(mc -> on[0] += mc.player.isSprinting() ? 1 : 0);
            }

            c.runOnClient(mc -> {
               p[1] = mc.player.position();
               key[0].setDown(false);
            });
            System.out.println(String.format(Locale.ROOT, "[BENCH] SPRINT alle Richtungen %b, %s: %.4f je Tick, Sprint an in %d von 20 Ticks", all, way, p[1].subtract(p[0]).horizontalDistance() / 20.0, on[0]));
            c.runOnClient(mc -> mc.player.setPos(0.5, mc.player.getY(), 0.5));
            c.waitTicks(4);
         }
      }
   }

   private static void summary() {
      for (var e : errors.entrySet()) {
         double[] h = e.getValue().stream().mapToDouble(x -> x[0]).sorted().toArray();
         double[] y = e.getValue().stream().mapToDouble(x -> Math.abs(x[1])).sorted().toArray();
         double side = e.getValue().stream().mapToDouble(x -> x[1]).average().orElse(0.0);
         int n = h.length;
         System.out.println(String.format(Locale.ROOT, "[BENCH] VORHERSAGE %s n %d seitlich mitte %.2f 90%% %.2f hoehe mitte %.2f 90%% %.2f schnitt %+.2f", e.getKey(), n, h[n / 2], h[n * 9 / 10], y[n / 2], y[n * 9 / 10], side));
      }
   }

   static void afterPackets() {
      LivingEntity f = foe;
      if (watch >= 0 && f != null) {
         truth.put(Sync.cycle, f.position());
         if (TRACE) {
            Vec3 p = f.position(), m = f.getDeltaMovement();
            String g = dummy == null ? "" : dummy.ghost();
            System.out.println(String.format(Locale.ROOT, "[BENCH] server t%d %.3f %.3f %.3f v %.3f %.3f %.3f boden %b %s", Sync.cycle, p.x, p.y, p.z, m.x, m.y, m.z, f.onGround(), g));
         }
      }

      if (dummy != null && dummy.human && dummy.late && dummy.isAlive()) {
         dummy.report();
      }
   }

   private static void say(String cmd) {
      try {
         s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd);
      } catch (Throwable t) {
         System.out.println("[BENCH] Befehl " + cmd + ": " + t);
      }
   }

   @Override
   public void runTest(ClientGameTestContext ctx) {
      c = ctx;

      try (TestSingleplayerContext w = ctx.worldBuilder().create()) {
         ctx.waitTicks(20);
         s = ctx.computeOnClient(Minecraft::getSingleplayerServer);
         w.getServer().runOnServer(x -> {
            l = s.overworld();
            me = s.getPlayerList().getPlayers().get(0);

            for (String g : new String[]{
               "gamerule block_drops false", "gamerule keep_inventory true", "gamerule show_death_messages false", "gamerule spawn_mobs false", "gamerule random_tick_speed 0",
               "gamerule advance_time false", "gamerule show_advancement_messages false", "gamemode survival @a", "tp @a 0.5 101 0.5", "save-off", "tick rate 10000"
            }) say(g);
         });
         charge = LivingEntity.class.getDeclaredField("attackStrengthTicker");
         charge.setAccessible(true);
         latency = PlayerInfo.class.getDeclaredMethod("setLatency", int.class);
         latency.setAccessible(true);

         try {
            Field f = Class.forName("java.lang.Math$RandomNumberGeneratorHolder").getDeclaredField("randomNumberGenerator");
            f.setAccessible(true);
            dice = (java.util.Random)f.get(null);
         } catch (Throwable t) {
            System.out.println("[BENCH] Zufall nicht festlegbar: " + t);
         }

         w.getServer().runOnServer(x -> {
            Land.build(new Variant(0), 1.0);
            Land.apply(l);
         });
         ctx.waitTicks(Integer.getInteger("bench.warten", 20));
         StringBuilder on = new StringBuilder();
         ctx.runOnClient(mc -> {
            for (Module m : Modules.ALL) if (m.enabled()) on.append(m.name).append(", ");
         });
         System.out.println("[BENCH] An: " + on);
         // Für Bilder muss das Spiel wirklich zeichnen, im Zeitraffer tut es das nicht
         if (!Boolean.getBoolean("bench.bild") && !Boolean.getBoolean("bench.stil") && FILM == null) Sync.start();
         ctx.waitTicks(3);
         int from = Integer.getInteger("bench.from", 0), to = Integer.getInteger("bench.to", 20), step = Integer.getInteger("bench.step", 1);
         String only = System.getProperty("bench.only", "");
         long t0 = System.nanoTime(), n = 0;
         if (Boolean.getBoolean("bench.config")) {
            ctx.runOnClient(mc -> Old.check());
         } else if (Boolean.getBoolean("bench.sprint")) {
            sprint(ctx);
         } else if (Boolean.getBoolean("bench.slam")) {
            if (only.isEmpty()) {
               for (int i = from; i < to; i += step) {
                  Slam.round(c, w, s, l, me, i, latency, charge);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Slam.round(c, w, s, l, me, Integer.parseInt(o), latency, charge);
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.stich")) {
            if (only.isEmpty()) {
               for (int i = from; i < to; i += step) {
                  Stab.round(c, w, s, l, me, i, latency, charge);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Stab.round(c, w, s, l, me, Integer.parseInt(o), latency, charge);
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.box")) {
            if (only.isEmpty()) {
               for (int i = from; i < to; i += step) {
                  Box.round(c, w, s, l, me, i, latency);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Box.round(c, w, s, l, me, Integer.parseInt(o), latency);
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.module")) {
            if (only.isEmpty()) {
               for (int i = from; i < Math.min(to, Mods.size()); i += step) {
                  Mods.round(c, w, s, l, me, i);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Mods.round(c, w, s, l, me, Integer.parseInt(o));
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.ki")) {
            for (String o : (only.isEmpty() ? "0,1,2,3" : only).split(",")) {
               Chat.round(c, Integer.parseInt(o));
               n++;
            }
         } else if (Boolean.getBoolean("bench.ruckler")) {
            Lag.scene(c, w, s, l, me);
            if (only.isEmpty()) {
               for (int i = from; i < to; i += step) {
                  Lag.round(c, i);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Lag.round(c, Integer.parseInt(o));
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.stil")) {
            Mods.s = s;
            Mods.l = l;
            Mods.me = me;
            if (only.isEmpty()) {
               for (int i = from; i < Math.min(to, Show.size()); i += step) {
                  Show.round(c, w, i);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Show.round(c, w, Integer.parseInt(o));
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.bild")) {
            if (only.isEmpty()) {
               for (int i = from; i < Math.min(to, Look.size()); i += step) {
                  Look.round(c, w, s, l, me, i);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Look.round(c, w, s, l, me, Integer.parseInt(o));
                  n++;
               }
            }
         } else if (Boolean.getBoolean("bench.weg")) {
            if (only.isEmpty()) {
               for (int i = from; i < to; i += step) {
                  Trek.round(c, w, l, me, i);
                  n++;
               }
            } else {
               for (String o : only.split(",")) {
                  Trek.round(c, w, l, me, Integer.parseInt(o));
                  n++;
               }
            }
         } else if (only.isEmpty()) {
            // Nur ein Gelände (-Dbench.nurland=13) oder nur ohne schwer (-Dbench.nurnormal=true)
            int land = Integer.getInteger("bench.nurland", -1);
            for (int i = from; i < to; i += step) {
               Variant v = new Variant(i);
               if ((land < 0 || v.land == land) && (!v.hard || !Boolean.getBoolean("bench.nurnormal"))) {
                  round(w, v);
                  n++;
               }
            }
         } else {
            for (String o : only.split(",")) {
               round(w, new Variant(Integer.parseInt(o)));
               n++;
            }
         }

         summary();
         System.out.println("[BENCH] LEBENSWERTE " + methodclient.util.Life.score() + ", fremde Explosionen " + methodclient.util.Dmg.others);
         System.out.println(String.format(Locale.ROOT, "[BENCH] ENDE %d Varianten, %.1f s, %d Ticks, %.2f ms pro Tick", n, (System.nanoTime() - t0) / 1.0E9, Sync.cycle, (System.nanoTime() - t0) / 1.0E6 / Sync.cycle));
         System.out.flush();
         if (jdk.jfr.FlightRecorder.isInitialized()) {
            // Läuft ein Mitschnitt, muss er vorher auf die Platte
            jdk.jfr.FlightRecorder.getFlightRecorder().getRecordings().forEach(jdk.jfr.Recording::stop);
         }

         Runtime.getRuntime().halt(0);
      } catch (Throwable t) {
         t.printStackTrace(System.out);
         System.out.println("[BENCH] KAPUTT " + t);
         System.out.flush();
         Runtime.getRuntime().halt(2);
      }
   }

   /** Tasten des Gegners für diesen Tick. */
   private static void drive(Variant v, Land.Place at, int t) {
      if (dummy == null || t < 0) return;

      double dx = me.getX() - dummy.getX(), dz = me.getZ() - dummy.getZ();
      float toMe = (float)Math.toDegrees(Math.atan2(-dx, dz));
      dummy.forward = 0.0F;
      dummy.side = 0.0F;
      dummy.jump = v.move == 5 || v.move == 6;
      dummy.run = v.run;
      switch (v.move) {
         case 1 -> dummy.forward = 1.0F;
         case 2 -> {
            toMe += 180.0F;
            dummy.forward = 1.0F;
         }
         case 3 -> dummy.side = 1.0F;
         case 4 -> dummy.side = -1.0F;
         case 6 -> {
            toMe = (float)Math.toDegrees(Math.atan2(-v.way.x, v.way.z));
            dummy.forward = 1.0F;
         }
         case 7 -> dummy.side = t / v.turn % 2 == 0 ? 1.0F : -1.0F;
         default -> {
         }
      }

      if (v.is("er schleicht")) {
         dummy.forward *= 0.3F;
         dummy.side *= 0.3F;
         dummy.run = false;
      }

      dummy.yaw(toMe);
   }

   /** Durch eine Wand kann niemand schlagen: Ist wenigstens eine Stelle von ihm frei zu sehen? */
   private static boolean sees(net.minecraft.world.entity.player.Player p, Entity e) {
      Vec3 eye = p.getEyePosition();
      net.minecraft.world.phys.AABB b = e.getBoundingBox().inflate(-0.02);

      for (double h : new double[]{0.85, 0.5, 0.15}) {
         for (double q : new double[]{0.5, 0.0, 1.0}) {
            Vec3 to = new Vec3(b.minX + b.getXsize() * q, b.minY + b.getYsize() * h, b.minZ + b.getZsize() * (q == 0.5 ? 0.5 : eye.x > b.getCenter().x == eye.z > b.getCenter().z ? 1.0 - q : q));
            if (p.level().clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
               return true;
            }
         }
      }

      return false;
   }

   /** Das Gelände als Text, Schicht für Schicht: # Block, O Obsidian oder Bedrock, E Gegner, M ich. */
   private static void map(Land.Place at) {
      int cx = (int)Math.floor(at.enemy().x), cy = (int)Math.floor(at.enemy().y), cz = (int)Math.floor(at.enemy().z);

      for (int y = cy + 3; y >= cy - 3; y--) {
         System.out.println("[BENCH] KARTE y " + y + ", x " + (cx - 8) + " bis " + (cx + 8) + ", z von " + (cz - 8));

         for (int z = cz - 8; z <= cz + 8; z++) {
            StringBuilder b = new StringBuilder();

            for (int x = cx - 8; x <= cx + 8; x++) {
               var t = l.getBlockState(new net.minecraft.core.BlockPos(x, y, z));
               char q = t.isAir() ? '.' : t.is(net.minecraft.world.level.block.Blocks.OBSIDIAN) || t.is(net.minecraft.world.level.block.Blocks.BEDROCK) ? 'O' : '#';
               if (q == '.' && y == (int)Math.floor(at.me().y) && x == (int)Math.floor(at.me().x) && z == (int)Math.floor(at.me().z)) q = 'M';
               if (q == '.' && y == cy && x == cx && z == cz) q = 'E';
               b.append(q);
            }

            System.out.println("[BENCH] KARTE " + b);
         }
      }
   }

   private static void round(TestSingleplayerContext w, Variant v) throws Exception {
      current = v;
      blows = duds = 0;
      synchronized (swings) {
         swings.clear();
      }

      System.out.println("[BENCH] START " + v.text());
      Land.Place[] at = new Land.Place[1];
      Sync.up = 0;
      Sync.down = 0;
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         if (dummy != null) dummy.leave();
         dummy = null;
         s.setDifficulty(v.hard ? Difficulty.HARD : Difficulty.NORMAL, true);
         at[0] = Land.build(v, 1.0);
         Land.apply(l);
         l.getRandom().setSeed(v.id * 31L + 7L);
         me.removeAllEffects();
         me.setAbsorptionAmount(0.0F);
         me.setHealth(20.0F);
         me.getFoodData().setFoodLevel(20);
         me.clearFire();
         if (v.strength > 0) me.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 99999, v.strength - 1, false, false));
         me.getInventory().clearContent();
         ItemStack[] bar = {
            item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5), new ItemStack(Items.OBSIDIAN, 64), new ItemStack(Items.END_CRYSTAL, 64), item(Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5),
            new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.MACE), new ItemStack(Items.TOTEM_OF_UNDYING), PEARLS ? new ItemStack(Items.ENDER_PEARL, 16) : new ItemStack(Items.COBWEB, 16), new ItemStack(Items.GOLDEN_APPLE, 64)
         };
         if (Variant.YOU) {
            bar[3] = item(Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5);
            bar[4] = new ItemStack(Items.GOLDEN_APPLE, 64);
            bar[5] = new ItemStack(Items.GLOWSTONE, 64);
            bar[7] = new ItemStack(Items.RESPAWN_ANCHOR, 16);
            bar[8] = new ItemStack(Items.ENDER_PEARL, 13);
         }

         for (int i = 0; i < bar.length; i++) me.getInventory().setItem(i, bar[i]);
         armor(me, 4);
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         if (REAL || Variant.YOU) {
            for (int i = 9; i < (Variant.YOU ? 24 : 12); i++) me.getInventory().setItem(i, new ItemStack(Items.TOTEM_OF_UNDYING));
         }

         if (v.is("wenig Crystals")) {
            me.getInventory().setItem(1, new ItemStack(Items.OBSIDIAN, 3));
            me.getInventory().setItem(2, new ItemStack(Items.END_CRYSTAL, 4));
         }

         if (v.is("nur Totem in der Nebenhand")) {
            for (int i : new int[]{4, 6, 9, 10, 11}) me.getInventory().setItem(i, ItemStack.EMPTY);
         }

         if (v.is("ich schnell")) me.addEffect(new MobEffectInstance(MobEffects.SPEED, 99999, 1, false, false));
         if (v.is("ich verletzt")) me.setHealth(8.0F);

         saved = killed = 0;
         hands = "";
         me.setDeltaMovement(Vec3.ZERO);
         me.connection.teleport(at[0].me().x, at[0].me().y, at[0].me().z, at[0].yaw(), 5.0F);
      });
      c.waitTicks(2);
      int[] id = new int[1];
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         Vec3 p = at[0].from();
         float back = at[0].yaw() + 180.0F;
         if (v.kind == 0) {
            Husk h = EntityTypes.HUSK.create(l, EntitySpawnReason.COMMAND);
            h.setPersistenceRequired();
            h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            h.snapTo(p.x, p.y, p.z, back, 0.0F);
            foe = h;
            l.addFreshEntity(h);
         } else {
            GameProfile g = new GameProfile(new UUID(v.id + 1L, 4711L), "Gegner" + v.id);
            if (Boolean.getBoolean("bench.orakel")) {
               // Nur zum Messen: Der Client weiß schon vorher, wessen Pakete zuerst drankommen
               System.setProperty("methodclient.first", String.valueOf(v.kind == 2 && !v.late));
            }

            dummy = Dummy.join(s, l, g, p, back, v.kind == 2, v.in, v.out, v.late, true);
            foe = dummy;
         }

         armor(foe, v.prot);
         if (v.exact) foe.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
         foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         foe.setHealth(v.life);
         wild(v, at[0]);
         husk = 0;
         id[0] = foe.getId();
         if (TRACE) {
            map(at[0]);
         }
      });
      Crystal.AutoTTap tap = Modules.get(Crystal.AutoTTap.class);
      c.runOnClient(mc -> {
         mc.player.getInventory().setSelectedSlot(Variant.YOU ? 6 : 0);
         tap.set(true, false);
         Modules.get(methodclient.modules.Combat.AutoTotem.class).set(true, false);
         mc.options.keyUp.setDown(false);
         mc.options.keySprint.setDown(false);
         if (dice != null) dice.setSeed(v.id * 131L + 3L);
      });

      for (int i = 0; i < 6; i++) {
         tick(w, v, at[0], -1);
      }

      final int more = v.is("hoher Ping") ? 1 + v.id % 2 : 0;
      Sync.up = v.up + more;
      Sync.down = v.down + more;
      c.runOnClient(mc -> {
         try {
            ping(mc, v.up + v.down + 2 * more);
            PlayerInfo he = v.kind == 0 ? null : mc.getConnection().getPlayerInfo(new UUID(v.id + 1L, 4711L));
            if (he != null) latency.invoke(he, v.kind == 1 ? 0 : (v.in + v.out) * 50 + 3 + v.id % 23);
            charge.setInt(mc.player, 100);
         } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
         }
      });
      w.getServer().runOnServer(x -> {
         try {
            charge.setInt(me, 100);
         } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
         }
      });
      // Anlauf: ich laufe mit Sprint hin und schlage im gewünschten Abstand zu
      int lead = at[0].lead(), t = 0, hit = -1;

      // Er ist schon in Bewegung, ich stehe noch
      while (t < lead) {
         tick(w, v, at[0], t++);
      }

      double[] far = {0.0};
      String[] note = {""};

      while (hit < 0 && t < lead + 30) {
         final int now = t - lead;
         boolean done = c.computeOnClient(mc -> {
            Entity e = mc.level.getEntity(id[0]);
            if (e == null) {
               note[0] = "Gegner nicht zu sehen";
               return false;
            }

            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            // Wie jeder Spieler schaue ich ihm dabei hinterher
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-(e.getX() - mc.player.getX()), e.getZ() - mc.player.getZ())));
            double d = Act.distance(e);
            if (mc.player.isSprinting() && now >= 2 && (d <= v.want || now >= 6 && d <= 3.0) && sees(mc.player, e)) {
               far[0] = d;
               if (DTAP) {
                  tap.trigger(true);
               } else if (Boolean.getBoolean("bench.taste")) {
                  tap.trigger(false);
               } else {
                  Act.attack(e);
               }

               if (v.hold > 0) {
                  hold(mc, true);
               } else {
                  mc.options.keyUp.setDown(false);
                  mc.options.keySprint.setDown(false);
               }

               return true;
            }

            return false;
         });
         if (done) hit = t;
         tick(w, v, at[0], t++);
      }

      if (hit >= 0) {
         phase = 1;
         watch = id[0];
      }

      boolean started = c.computeOnClient(mc -> tap.running());
      int k = 0;
      // Mitten im Ablauf kommt etwas dazwischen: Dann muss sofort Schluss sein
      final int when = 2 + v.id * 7 % 19;
      int[] trouble = {-1, 0};

      while (k++ < 170 && c.computeOnClient(mc -> tap.running())) {
         final int n = k;
         if (v.hold > 0 && n <= v.hold) {
            c.runOnClient(mc -> {
               if (n == v.hold) {
                  hold(mc, false);
               } else if (v.id % 2 == 0 && n > 3) {
                  // Eine festgehaltene Taste meldet das Betriebssystem immer wieder neu
                  mc.options.keyUp.setDown(true);
               }
            });
         }

         if (TROUBLE != null && k >= when && trouble[0] < 0) {
            if (TROUBLE.equals("menue")) {
               c.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
               trouble[0] = k;
            } else if (TROUBLE.equals("schild")) {
               // Erst in die Hand nehmen, drei Ticks später hochhalten
               w.getServer().runOnServer(x -> {
                  if (!foe.getMainHandItem().is(Items.SHIELD)) foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SHIELD));
               });
               // Sonst bekommt er gleich wieder ein Totem in diese Hand
               if (dummy != null) dummy.armed = true;
               if (++trouble[1] > 3) {
                  w.getServer().runOnServer(x -> foe.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND));
                  trouble[0] = k;
               }
            } else {
               boolean[] hurt = {false};
               w.getServer().runOnServer(x -> hurt[0] = me.damageCooldownTime <= 10 && foe.isAlive()
                  && me.hurtServer(l, foe instanceof ServerPlayer p ? l.damageSources().playerAttack(p) : l.damageSources().mobAttack(foe), 3.0F));
               if (hurt[0]) trouble[0] = k;
            }
         }

         tick(w, v, at[0], t++);
         if (FILM != null) film(v.id, k);
      }

      final int[] had = new int[2];
      final float[] seen = new float[2];
      if (trouble[0] >= 0) {
         c.runOnClient(mc -> {
            had[0] = mc.player.getInventory().countItem(Items.OBSIDIAN) + mc.player.getInventory().countItem(Items.END_CRYSTAL);
            seen[0] = mc.player.getYRot();
            seen[1] = mc.player.getXRot();
            trouble[1] = tap.running() ? 1 : 0;
         });
      }

      final int over = k;

      for (int i = 0; i < (FILM != null ? 25 : 3) + Sync.up + Sync.down; i++) {
         tick(w, v, at[0], t++);
         if (FILM != null) film(v.id, k + i);
      }

      if (TROUBLE != null) {
         final int n = trouble[0] < 0 ? -1 : over - trouble[0];
         if (TROUBLE.equals("schild")) {
            String his = w.getServer().computeOnServer(x -> foe.isUsingItem() + " " + foe.getUseItem().getItem() + " " + foe.getTicksUsingItem() + " " + foe.isBlocking());
            System.out.println("[BENCH] SCHILD " + v.id + " Server " + his + ", ich sehe " + c.computeOnClient(mc -> mc.level.getEntity(id[0]) instanceof LivingEntity e ? e.isUsingItem() + " " + e.getUseItem().getItem() + " " + e.getTicksUsingItem() + " " + e.isBlocking() : "nichts"));
         }

         c.runOnClient(mc -> {
            had[1] = mc.player.getInventory().countItem(Items.OBSIDIAN) + mc.player.getInventory().countItem(Items.END_CRYSTAL);
            boolean keys = mc.options.keyUp.isDown() || mc.options.keyDown.isDown() || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown() || mc.options.keyJump.isDown() || mc.options.keySprint.isDown() || mc.options.keyShift.isDown();
            System.out.println(String.format(Locale.ROOT, "[BENCH] STOER %d|%s|bei %d|%s|danach gesetzt %d|%s|%s|Hand %s", v.id, TROUBLE, trouble[0], n < 0 ? "kam nicht dazu" : trouble[1] == 1 ? "läuft weiter" : "aus nach " + n, had[0] - had[1],
               keys ? "Tasten" + (mc.options.keyUp.isDown() ? " W" : "") + (mc.options.keyDown.isDown() ? " S" : "") + (mc.options.keyLeft.isDown() ? " A" : "") + (mc.options.keyRight.isDown() ? " D" : "") + (mc.options.keyJump.isDown() ? " Sprung" : "") + (mc.options.keySprint.isDown() ? " Sprint" : "") + (mc.options.keyShift.isDown() ? " Ducken" : "") + (v.hold >= over ? ", halte ich selbst" : "") : "Tasten frei", Math.abs(mc.player.getYRot() - seen[0]) + Math.abs(mc.player.getXRot() - seen[1]) < 0.01F ? "Blick still" : "Blick dreht", mc.player.getMainHandItem().getItem()));
            if (TROUBLE.equals("menue")) mc.gui.setScreen(null);
         });
      }

      c.runOnClient(mc -> {
         hold(mc, false);
         tap.set(false, false);
      });
      Sync.up = 0;
      Sync.down = 0;
      watch = -1;
      phase = 0;
      check(v);
      if (Double.parseDouble(System.getProperty("bench.nein", "0")) > 0.0) {
         ghosts(v, w);
      }

      final int struck = hit < 0 ? hit : hit - lead, ticks = k;
      w.getServer().runOnServer(x -> {
         StringBuilder b = new StringBuilder();
         int pops = dummy == null ? husk + (foe.getMainHandItem().isEmpty() ? 1 : 0) + (foe.getOffhandItem().isEmpty() ? 1 : 0) + (foe.isAlive() ? 0 : 1) : 0, blasts = 0;
         if (dummy != null) {
            for (Dummy.Hurt h : dummy.hurts) {
               if (h.pop() || h.dead()) pops++;
               if (h.blast()) blasts++;
               b.append(String.format(Locale.ROOT, " %s%.1f:%.1f>%.1f%s", h.blast() ? "C" : "S", h.raw(), h.before(), h.after(), h.pop() ? "P" : h.dead() ? "T" : ""));
               if (h.cool() > 10 || h.before() == h.after() && !h.pop()) b.append("~").append(h.cool()).append('@').append(h.tick());
            }
         }

         if (dummy != null && !dummy.hurts.isEmpty()) {
            // Wann was kam, in Server-Ticks ab dem ersten Treffer
            StringBuilder q = new StringBuilder();
            for (Dummy.Hurt h : dummy.hurts) {
               q.append(h.blast() ? " C" : " S").append(h.tick() - dummy.hurts.get(0).tick()).append(h.pop() ? "P" : h.dead() ? "T" : h.before() == h.after() ? "~" : "");
            }

            System.out.println("[BENCH] ZEITEN " + v.id + "|" + q.toString().trim());
         }

         int used = (v.is("wenig Crystals") ? 4 : 64) - me.getInventory().getItem(2).getCount(), obs = (v.is("wenig Crystals") ? 3 : 64) - me.getInventory().getItem(1).getCount();
         System.out.println(
            String.format(
               Locale.ROOT, "[BENCH] ERGEBNIS %s|%s|%d|%.2f|%d|%d|%d|%d|%d|%s|%s|%s", v.text(), started ? "lief" : "kein Start", struck, far[0], pops, blasts, used, obs, ticks,
               foe.isAlive() ? "lebt" : "tot", b.toString().trim(), note[0] + " Hand " + me.getMainHandItem().getItem() + " Ich " + saved + " Pops " + killed + " Tode gesprengt mit " + hands + (v.extra.isEmpty() ? "" : " Extra " + String.join("+", v.extra))
            )
         );
      });
   }

   /** Ist nach dem Kampf bei mir etwas zu sehen, das es auf dem Server nicht gibt, oder umgekehrt? */
   private static void ghosts(Variant v, TestSingleplayerContext w) {
      c.waitTicks(10);
      java.util.Set<String> mine = new java.util.TreeSet<>(), real = new java.util.TreeSet<>();
      c.runOnClient(mc -> around(mc.level, mc.player.blockPosition(), mine));
      w.getServer().runOnServer(x -> around(me.level(), me.blockPosition(), real));
      java.util.Set<String> extra = new java.util.TreeSet<>(mine), lost = new java.util.TreeSet<>(real);
      extra.removeAll(real);
      lost.removeAll(mine);
      System.out.println("[BENCH] GEIST " + v.id + "|nur bei mir " + extra + "|nur beim Server " + lost + "|beide " + (mine.size() - extra.size()));
   }

   private static void around(net.minecraft.world.level.Level l, net.minecraft.core.BlockPos at, java.util.Set<String> out) {
      for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(at.offset(-8, -4, -8), at.offset(8, 8, 8))) {
         if (l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
            out.add("O " + p.toShortString());
         }
      }

      for (net.minecraft.world.entity.Entity e : l.getEntities((net.minecraft.world.entity.Entity)null, new net.minecraft.world.phys.AABB(at).inflate(10.0))) {
         if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) {
            out.add("C " + e.blockPosition().toShortString());
         }
      }
   }

   private static final boolean CAMERA = Boolean.getBoolean("bench.kamera");
   private static final StringBuilder turns = new StringBuilder();

   /** Schreibt jedes Bild mit, wohin ich schaue, und jeden Tick, welche Tasten gedrückt sind. */
   static void camera(int i, int n) {
      if (!CAMERA || phase < 1 || current == null) return;
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player == null) return;
      if (i == 0) turns.setLength(0);
      float[] o = methodclient.util.Rot.offset();
      turns.append(String.format(Locale.ROOT, "%s%.2f,%.2f", i == 0 ? "" : ";", mc.player.getYRot() + o[0], mc.player.getXRot() + o[1]));
      if (i == n - 1) {
         System.out.println("[BENCH] KAM " + current.id + "|" + (Modules.get(Crystal.AutoTTap.class).running() ? 1 : 0) + "|" + turns + "|" + (mc.options.keyUp.isDown() ? "W" : "") + (mc.options.keyLeft.isDown() ? "A" : "")
            + (mc.options.keyDown.isDown() ? "S" : "") + (mc.options.keyRight.isDown() ? "D" : "") + (mc.options.keyJump.isDown() ? "J" : "") + (mc.player.isSprinting() ? "+" : ""));
      }
   }

   /** Was mitten im Ablauf dazwischenkommt: menue (ich öffne das Inventar), schlag (er trifft mich) oder schild (er blockt). */
   private static final String TROUBLE = System.getProperty("bench.stoer");
   /** In diesen Ordner kommt von jedem Tick eines Kampfes ein Bild. */
   private static final String FILM = System.getProperty("bench.film");

   private static void film(int id, int tick) {
      try {
         java.nio.file.Path p = c.takeScreenshot(String.format(Locale.ROOT, "film-%d-%03d", id, tick)), to = java.nio.file.Path.of(FILM, String.format(Locale.ROOT, "%d-%03d.png", id, tick));
         java.nio.file.Files.createDirectories(to.getParent());
         java.nio.file.Files.copy(p, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (java.io.IOException e) {
         System.out.println("[BENCH] FILM " + e);
      }
   }

   /** Der Spieler hält W und Sprint fest oder lässt beides los. */
   private static void hold(Minecraft mc, boolean on) {
      for (net.minecraft.client.KeyMapping k : new net.minecraft.client.KeyMapping[]{mc.options.keyUp, mc.options.keySprint}) {
         k.setDown(on);
         int code = com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString()).getValue();
         if (on) {
            HELD.add(code);
         } else {
            HELD.remove(code);
         }
      }
   }

   /** Ein Tick: erst sein Spiel, dann meins und der Server. */
   private static void tick(TestSingleplayerContext w, Variant v, Land.Place at, int t) {
      Sync.plan();
      w.getServer().runOnServer(x -> {
         if (dummy != null) {
            drive(v, at, t);
            dummy.before();
         } else if (foe != null && foe.isAlive()) {
            husk += (foe.getMainHandItem().isEmpty() ? 1 : 0) + (foe.getOffhandItem().isEmpty() ? 1 : 0);
            if (foe.getMainHandItem().isEmpty()) foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            if (foe.getOffhandItem().isEmpty()) foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         }

         if (v.is("Ping schwankt") && phase >= 1 && t % 5 == 0) {
            // Mal kommt alles sofort an, mal erst zwei Ticks später
            Sync.up = v.up + wobble.nextInt(2);
            Sync.down = v.down + wobble.nextInt(2);
         }

         if (v.is("er schlägt zurück") && dummy != null && dummy.isAlive() && t >= 0 && ++since >= 13 && dummy.distanceTo(me) < 3.3F && dummy.hasLineOfSight(me)) {
            since = 0;
            dummy.attack(me);
         }

         if (!REAL) {
            if (me.getOffhandItem().isEmpty()) me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            if (me.getInventory().getItem(4).isEmpty()) me.getInventory().setItem(4, new ItemStack(Items.TOTEM_OF_UNDYING));
         }
      });
      c.waitTick();
   }
}
