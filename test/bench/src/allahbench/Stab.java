package allahbench;

import allahclient.core.Module;
import allahclient.core.Modules;
import com.mojang.authlib.GameProfile;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Ich falle mit dem Speer in der Hand auf einen Gegner ohne Schild. Kommt nach dem Speer der Streitkolben, und platzen dabei zwei Totems? */
final class Stab {
   static final String[] MOVE = {"steht", "auf mich zu", "von mir weg", "nach links", "nach rechts", "hüpft", "läuft und springt", "Zickzack"};
   static final String[] ARMOR = {"Netherite Schutz 4", "Netherite, Beine Explosionsschutz", "Diamant Schutz 4", "Netherite ohne Verzauberung"};
   static final String[] MACE = {"Density 5", "Breach 4", "Density 5 und Wind Burst 3", "Density 3", "Density 5 und Breach 4"};
   private static final boolean TRACE = Boolean.getBoolean("bench.trace");
   static Dummy foe;
   private static float hp, gold;

   private Stab() {
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, MinecraftServer s, ServerLevel l, ServerPlayer me, int id, java.lang.reflect.Method latency, java.lang.reflect.Field charge) throws Exception {
      Random r = new Random(id * 7919L + 11L);
      r.nextLong();
      boolean human = r.nextInt(100) < 60;
      int ping = human ? Variant.pick(r, 30, 35, 22, 13) : 0, mine = Variant.pick(r, 50, 30, 20), move = Variant.pick(r, 45, 7, 7, 9, 9, 8, 7, 8);
      // Hoch genug, dass beides überhaupt poppen kann, ist es erst ab gut 20 Blöcken. Darunter muss der Streitkolben allein kommen
      double high = 6.0 + Math.pow(r.nextDouble(), 1.3) * 124.0, a = r.nextDouble() * Math.PI * 2.0, land = 0.3 + r.nextDouble() * 2.0, b = r.nextDouble() * Math.PI * 2.0, fast = r.nextDouble() * 0.25;
      int armor = Variant.pick(r, 45, 25, 20, 10), mace = Variant.pick(r, 50, 12, 23, 10, 5), spear = Variant.pick(r, 70, 20, 10), life = Variant.pick(r, 25, 15, 15, 45), sharp = r.nextInt(3) == 0 ? 0 : 5;
      // Voll, voll mit Goldapfel, gerade gepoppt, irgendwo dazwischen
      hp = life == 0 || life == 1 ? 20.0F : life == 2 ? 1.0F + r.nextInt(3) : 2.0F + Math.round(r.nextFloat() * 34.0F) / 2.0F;
      gold = life == 1 ? 4.0F : life == 2 ? 8.0F : 0.0F;
      boolean braced = r.nextInt(4) == 0;
      int fall = 0;
      double y = 0.0, v = 0.0, go = 0.0, k = 1.0;
      while (y > -high) {
         y += v;
         v = (v - 0.08) * 0.98;
         go += k;
         k *= 0.91;
         fall++;
      }

      Vec3 end = new Vec3(0.5 + Math.cos(a) * land, 101.0, 0.5 + Math.sin(a) * land), vel = new Vec3(Math.cos(b) * fast, 0.0, Math.sin(b) * fast);
      Vec3 from = new Vec3(end.x - vel.x * go, 101.0 + high, end.z - vel.z * go);
      int walk = move == 0 || move == 5 ? 0 : Math.min(14, fall / 2);
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         if (foe != null) foe.leave();
         Land.build(new Variant(0), 1.0);
         for (int p = -Land.R; p <= Land.R; p++) for (int q = -Land.R; q <= Land.R; q++) for (int h = Land.LOW + 1; h <= Land.HIGH; h++) Land.put(p, h, q, (h <= 100 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
         Land.apply(l);
         s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "gamerule fall_damage false");
         s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "gamerule natural_health_regeneration false");
         me.removeAllEffects();
         me.setAbsorptionAmount(0.0F);
         me.setHealth(20.0F);
         me.getFoodData().setFoodLevel(20);
         me.getInventory().clearContent();
         me.getInventory().setItem(0, Bench.item(spear == 0 ? Items.NETHERITE_SPEAR : spear == 1 ? Items.DIAMOND_SPEAR : Items.IRON_SPEAR, Enchantments.SHARPNESS, sharp));
         me.getInventory().setItem(4, mace == 1 ? Bench.item(Items.MACE, Enchantments.BREACH, 4) : Bench.item(Items.MACE, Enchantments.DENSITY, mace == 3 ? 3 : 5, Enchantments.WIND_BURST, mace == 2 ? 3 : 0));
         if (mace == 4) me.getInventory().setItem(5, Bench.item(Items.MACE, Enchantments.BREACH, 4));
         me.getInventory().setItem(2, Bench.item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5));
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         if (Boolean.getBoolean("bench.elytra")) me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
         GameProfile g = new GameProfile(new UUID(id + 1L, 4713L), "Speer" + id);
         foe = Dummy.join(s, l, g, new Vec3(0.5, 101.0, 0.5), 0.0F, human, (ping + 1) / 2, ping / 2, r.nextBoolean(), true);
         Bench.armor(foe, armor == 3 ? 0 : 4);
         if (armor == 1) foe.setItemSlot(EquipmentSlot.LEGS, Bench.item(Items.NETHERITE_LEGGINGS, Enchantments.BLAST_PROTECTION, 4));
         if (armor == 2) {
            foe.setItemSlot(EquipmentSlot.HEAD, Bench.item(Items.DIAMOND_HELMET, Enchantments.PROTECTION, 4));
            foe.setItemSlot(EquipmentSlot.CHEST, Bench.item(Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 4));
            foe.setItemSlot(EquipmentSlot.LEGS, Bench.item(Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 4));
            foe.setItemSlot(EquipmentSlot.FEET, Bench.item(Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 4));
         }

         foe.armed = r.nextBoolean();
         if (foe.armed) foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         if (gold > 0.0F) foe.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 99999, gold > 4.0F ? 1 : 0, false, false));
         life();
         Vec3 look = new Vec3(0.5 - from.x, 101.9 - from.y - 1.62, 0.5 - from.z);
         me.connection.teleport(new PositionMoveRotation(from, Vec3.ZERO, (float)Math.toDegrees(Math.atan2(-look.x, look.z)), (float)-Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)))), Set.of());
         me.setNoGravity(true);
      });
      Module m = Modules.ALL.stream().filter(x -> x.name.equals("Stun Slam")).findFirst().orElseThrow();
      // Steht danach groß D-TAP da?
      Module sign = Modules.ALL.stream().filter(x -> x.name.equals("Tap Anzeige")).findFirst().orElseThrow();
      c.runOnClient(mc -> {
         Mods.free(mc);
         // Vom letzten Kampf bleibt nichts hängen, auch nicht, ob dieser Server beim Leben schwindelt
         allahclient.util.Life.clear();
         mc.player.getInventory().setSelectedSlot(0);
         m.set(true, false);
         sign.set(true, false);
         shown(sign, "");
      });
      int[] at = {-1000};

      for (int i = 0; i < 8; i++) {
         tick(c, w, me, move, at, 999, high);
      }

      c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
      Sync.up = mine / 2;
      Sync.down = mine - mine / 2;
      c.runOnClient(mc -> {
         try {
            latency.invoke(mc.getConnection().getPlayerInfo(mc.player.getUUID()), mine * 50);
            PlayerInfo he = mc.getConnection().getPlayerInfo(new UUID(id + 1L, 4713L));
            if (he != null) latency.invoke(he, human ? ping * 50 + 3 + id % 23 : 0);
            charge.setInt(mc.player, 100);
         } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
         }
      });
      w.getServer().runOnServer(x -> {
         foe.hurts.clear();
         me.setNoGravity(false);
         me.fallDistance = 0.0;
         me.connection.teleport(new PositionMoveRotation(from, vel, 0.0F, 60.0F), Set.of());
         at[0] = (int)Sync.cycle;
      });
      int t = 0, down = 0;

      for (; t < 220 && down < 6; t++) {
         final int now = t;
         // Manche halten den Speer schon selbst angelegt
         if (braced) c.runOnClient(mc -> mc.options.keyUse.setDown(now > 3));
         tick(c, w, me, move, at, fall - walk, high);
         down = c.computeOnClient(mc -> mc.player.onGround()) ? down + 1 : 0;
         if (TRACE) {
            String way = c.computeOnClient(mc -> String.format(Locale.ROOT, "[BENCH] STICHSPUR t%d %.2f %.2f %.2f v %.2f Blick %.0f %.0f Hand %s nutzt %d Fall %.1f Er %.2f %.2f %.2f", now, mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getDeltaMovement().y, mc.player.getYRot(), mc.player.getXRot(), mc.player.getMainHandItem().getItem(),
               mc.player.isUsingItem() ? mc.player.getTicksUsingItem() : -1, mc.player.fallDistance, foe.getX(), foe.getY(), foe.getZ()));
            System.out.println(way);
         }

         // Mit Wind Burst fliege ich nach dem Schlag wieder hoch. Hier zählt nur der erste Anflug
         if (mace == 2 && foe.hurts.stream().anyMatch(h -> h.with().contains("mace")) && c.computeOnClient(mc -> mc.player.getDeltaMovement().y > 0.3)) down += 3;
      }

      for (int i = 0; i < 3 + Sync.up + Sync.down; i++) tick(c, w, me, move, at, 0, high);

      Sync.up = Sync.down = 0;
      String said = c.computeOnClient(mc -> {
         m.set(false, false);
         Mods.free(mc);
         String text = shown(sign, null);
         sign.set(false, false);
         return text;
      });
      w.getServer().runOnServer(x -> {
         StringBuilder q = new StringBuilder();
         int pops = 0, first = -1;
         boolean stab = false, slam = false;

         for (Dummy.Hurt h : foe.hurts) {
            if (first >= 0 && h.tick() - first > 12) break;
            if (first < 0) first = (int)h.tick();
            q.append(String.format(Locale.ROOT, " %s@%d:%.1f f%.1f %.1f>%.1f%s", h.with(), h.tick() - at[0], h.raw(), h.fallen(), h.before(), h.after(), h.pop() || h.dead() ? "P" : ""));
            if (h.pop() || h.dead()) pops++;
            stab |= h.with().contains("spear");
            slam |= h.with().contains("mace") && h.fallen() > 1.5;
         }

         double[] want = ideal(high, mace, spear, sharp, me.getInventory().getItem(0), foe);
         System.out.println(String.format(Locale.ROOT, "[BENCH] STICH %d|%s|%d|%d|%s|%.1f|%.1f|%s|%.1f|%s|%s|%s|%s|%d|%d|%s|%s", id, human ? "Mensch" : "Bot", ping, mine, MOVE[move], high, land, ARMOR[armor], hp + gold, new String[]{"Netherite", "Diamant", "Eisen"}[spear] + (sharp > 0 ? " Schärfe" : ""),
            MACE[mace], braced ? "angelegt" : "frei", String.format(Locale.ROOT, "Speer %.1f danach %.1f allein %.1f", want[0], want[1], want[2]), (int)want[3], pops, (stab ? "S" : "-") + (slam ? "M" : "-"), q.toString().trim() + " Anzeige:" + said));
      });
      c.waitTicks(1);
   }

   /** Was die Tap Anzeige gerade zeigt. to: vorher so setzen, null: nur lesen. */
   private static String shown(Module sign, String to) {
      try {
         java.lang.reflect.Field f = sign.getClass().getDeclaredField("text");
         f.setAccessible(true);
         if (to != null) f.set(sign, to);
         String s = String.valueOf(f.get(sign));
         return s.isEmpty() ? "nichts" : s;
      } catch (ReflectiveOperationException e) {
         return "?";
      }
   }

   /** Unabhängig vom Client gerechnet: {Speer nach der Rüstung, der Rest vom Streitkolben danach, Streitkolben allein, so viele Totems gehen höchstens}. */
   private static double[] ideal(double high, int mace, int spear, int sharp, ItemStack s, Dummy foe) {
      double y = 0.0, v = 0.0, speed = 0.0;

      // Der Speer trifft, wenn meine Augen 4,5 Blöcke und den Weg eines Ticks über seinem Kopf sind
      while (high + y + 1.62 - 1.8 > 4.5 + Math.abs(v)) {
         y += v;
         speed = Math.abs(v);
         v = (v - 0.08) * 0.98;
      }

      double k = spear == 0 ? 1.2 : spear == 1 ? 1.075 : 0.95, stab = 1.0 + Math.floor(speed * 20.0 * k) + (sharp > 0 ? 0.5 * sharp + 0.5 : 0.0);
      double two = 0.0, one = 0.0;

      for (int[] e : mace == 1 ? new int[][]{{0, 4}} : mace == 3 ? new int[][]{{3, 0}} : mace == 4 ? new int[][]{{5, 0}, {0, 4}} : new int[][]{{5, 0}}) {
         double f = high - 1.0, raw = 1.2 + (f <= 3.0 ? 4.0 * f : f <= 8.0 ? 12.0 + 2.0 * (f - 3.0) : 22.0 + f - 8.0) + 0.5 * e[0] * f;
         two = Math.max(two, soak(raw - stab, e[1], foe));
         one = Math.max(one, soak(raw, e[1], foe));
      }

      double first = soak(stab, 0, foe), life = hp + gold;
      return new double[]{first, two, one, first >= life && two >= 9.0 ? 2 : Math.max(first, one) >= life ? 1 : 0};
   }

   private static double soak(double raw, int breach, Dummy foe) {
      if (raw <= 0.0) return 0.0;
      double a = foe.getArmorValue(), t = foe.getAttributeValue(Attributes.ARMOR_TOUGHNESS), part = Math.max(a * 0.2, Math.min(20.0, a - raw / (2.0 + t / 4.0))) / 25.0;
      int prot = 0;
      for (EquipmentSlot e : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         prot += net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(foe.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION), foe.getItemBySlot(e));
      }

      return raw * (1.0 - Math.max(0.0, part - 0.15 * breach)) * (1.0 - Math.min(20, prot) / 25.0);
   }

   private static void life() {
      foe.setHealth(hp);
      foe.setAbsorptionAmount(gold);
   }

   private static void tick(ClientGameTestContext c, TestSingleplayerContext w, ServerPlayer me, int move, int[] at, int start, double high) {
      w.getServer().runOnServer(x -> {
         int t = (int)Sync.cycle - at[0];
         double dx = me.getX() - foe.getX(), dz = me.getZ() - foe.getZ();
         float yaw = dx * dx + dz * dz < 0.02 ? foe.getYRot() : (float)Math.toDegrees(Math.atan2(-dx, dz));
         boolean on = at[0] >= 0 && t >= start;
         foe.forward = foe.side = 0.0F;
         foe.jump = move == 5 || move == 6 && on;
         if (on) {
            switch (move) {
               case 1, 6 -> foe.forward = 1.0F;
               case 2 -> foe.forward = -1.0F;
               case 3 -> foe.side = 1.0F;
               case 4 -> foe.side = -1.0F;
               case 7 -> foe.side = t / 6 % 2 == 0 ? 1.0F : -1.0F;
               default -> {
               }
            }
         }

         foe.yaw(yaw);
         foe.before();
         if (TRACE && at[0] >= 0) {
            System.out.println(String.format(Locale.ROOT, "[BENCH] STICHSERVER t%d ich %.2f %.2f %.2f Kopf %.0f %.0f nutzt %d Weg %.2f Er %.2f %.2f %.2f", t, me.getX(), me.getY(), me.getZ(), me.getYHeadRot(), me.getXRot(), me.isUsingItem() ? me.getTicksUsingItem() : -1, me.getKnownMovement().y,
               foe.getX(), foe.getY(), foe.getZ()));
         }
      });
      c.waitTick();
   }
}
