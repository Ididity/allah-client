package methodbench;

import methodclient.core.Module;
import methodclient.core.Modules;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Lässt mich aus vielen Höhen auf Gegner mit und ohne Schild fallen und misst, ob Axt und Streitkolben sitzen. */
final class Slam {
   static final String[] GUARD = {"blockt", "ohne Schild", "blockt weggedreht", "hebt den Schild spät"};
   static final String[] MOVE = {"steht", "auf mich zu", "von mir weg", "nach links", "nach rechts", "hüpft", "läuft und springt", "Zickzack"};
   static Dummy foe;
   private static final boolean TRACE = Boolean.getBoolean("bench.trace");

   private Slam() {
   }

   static void round(ClientGameTestContext c, TestSingleplayerContext w, MinecraftServer s, ServerLevel l, ServerPlayer me, int id, java.lang.reflect.Method latency, java.lang.reflect.Field charge) throws Exception {
      Random r = new Random(id * 6967L + 5L);
      r.nextLong();
      boolean human = r.nextBoolean();
      int ping = human ? Variant.pick(r, 30, 35, 22, 13) : 0, mine = Variant.pick(r, 50, 30, 20), guard = Variant.pick(r, 60, 14, 14, 12), move = Variant.pick(r, 40, 8, 8, 10, 10, 8, 8, 8);
      double high = 2.5 + Math.pow(r.nextDouble(), 1.6) * 34.0, a = r.nextDouble() * Math.PI * 2.0, land = r.nextDouble() * 2.4, b = r.nextDouble() * Math.PI * 2.0, fast = r.nextDouble() * 0.45;
      int hold = Variant.pick(r, 55, 25, 10, 10), kind = Variant.pick(r, 40, 30, 30);
      int fall = 0;
      double y = 0.0, v = 0.0, go = 0.0, k = 1.0;
      while (y > -high) {
         y += v;
         v = (v - 0.08) * 0.98;
         go += k;
         k *= 0.91;
         fall++;
      }

      // Ohne Zutun lande ich ungefähr hier neben ihm
      Vec3 end = new Vec3(0.5 + Math.cos(a) * land, 101.0, 0.5 + Math.sin(a) * land), vel = new Vec3(Math.cos(b) * fast, 0.0, Math.sin(b) * fast);
      Vec3 from = new Vec3(end.x - vel.x * go, 101.0 + high, end.z - vel.z * go);
      int walk = move == 0 || move == 5 ? 0 : fall / 2;
      w.getServer().runOnServer(x -> {
         Land.sweep(l);
         if (foe != null) foe.leave();
         Land.build(new Variant(0), 1.0);
         for (int p = -Land.R; p <= Land.R; p++) for (int q = -Land.R; q <= Land.R; q++) for (int h = Land.LOW + 1; h <= Land.HIGH; h++) Land.put(p, h, q, (h <= 100 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
         Land.apply(l);
         s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "gamerule fall_damage false");
         me.removeAllEffects();
         me.setAbsorptionAmount(0.0F);
         me.setHealth(20.0F);
         me.getFoodData().setFoodLevel(20);
         me.getInventory().clearContent();
         me.getInventory().setItem(0, Bench.item(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5));
         me.getInventory().setItem(1, Bench.item(Items.MACE, kind == 0 ? Enchantments.DENSITY : kind == 1 ? Enchantments.BREACH : Enchantments.WIND_BURST, kind == 0 ? 5 : kind == 1 ? 4 : 3));
         me.getInventory().setItem(3, Bench.item(Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5));
         me.getInventory().setItem(8, new ItemStack(Items.GOLDEN_APPLE, 64));
         me.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         if (Boolean.getBoolean("bench.elytra")) me.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
         GameProfile g = new GameProfile(new UUID(id + 1L, 4712L), "Schild" + id);
         foe = Dummy.join(s, l, g, new Vec3(0.5, 101.0, 0.5), 0.0F, human, (ping + 1) / 2, ping / 2, r.nextBoolean(), false);
         Bench.armor(foe, 4);
         foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
         foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(guard == 1 ? Items.GOLDEN_APPLE : Items.SHIELD));
         foe.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 99999, 3, false, false));
         foe.setHealth(20.0F);
         // Vor dem Fallen schaue ich ihn einmal an, sonst zählt er nicht als gesehen
         Vec3 look = new Vec3(0.5 - from.x, 101.9 - from.y - 1.62, 0.5 - from.z);
         me.connection.teleport(new PositionMoveRotation(from, Vec3.ZERO, (float)Math.toDegrees(Math.atan2(-look.x, look.z)), (float)-Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)))), Set.of());
         me.setNoGravity(true);
      });
      Module m = Modules.ALL.stream().filter(x -> x.name.equals(System.getProperty("bench.modul", "Stun Slam"))).findFirst().orElseThrow();
      c.runOnClient(mc -> {
         mc.player.getInventory().setSelectedSlot(hold == 0 ? 0 : hold == 1 ? 1 : hold == 2 ? 3 : 8);
         m.set(true, false);
      });
      int[] at = {-1000};

      for (int i = 0; i < 8; i++) {
         tick(c, w, me, guard, move, at, 99, r);
      }

      Sync.up = mine / 2;
      Sync.down = mine - mine / 2;
      c.runOnClient(mc -> {
         try {
            Bench.ping(mc, mine);
            PlayerInfo he = mc.getConnection().getPlayerInfo(new UUID(id + 1L, 4712L));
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
      double[] deep = {0.0};

      for (; t < 120 && down < 6; t++) {
         tick(c, w, me, guard, move, at, fall - walk, r);
         down = c.computeOnClient(mc -> mc.player.onGround()) ? down + 1 : 0;
         if (TRACE) {
            String q = c.computeOnClient(mc -> String.format(Locale.ROOT, "[BENCH] SLAMSPUR %.2f %.2f %.2f v %.2f blick %.0f %.0f hand %s fall %.1f %s", mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getDeltaMovement().y, mc.player.getYRot(), mc.player.getXRot(), mc.player.getMainHandItem().getItem(), mc.player.fallDistance, m.info()));
            System.out.println(q);
         }
      }

      for (int i = 0; i < 3 + Sync.up + Sync.down; i++) tick(c, w, me, guard, move, at, 0, r);

      Sync.up = Sync.down = 0;
      c.runOnClient(mc -> m.set(false, false));
      w.getServer().runOnServer(x -> {
         StringBuilder q = new StringBuilder();
         double best = 0.0, ideal = 0.0;
         boolean axe = false;

         for (Dummy.Hurt h : foe.hurts) {
            q.append(String.format(Locale.ROOT, " %s@%d:%.1f f%.1f%s", h.with(), h.tick() - at[0], h.raw(), h.fallen(), h.before() == h.after() ? "~" : ""));
            if (h.with().contains("mace") && h.fallen() > 1.5 && h.before() > h.after()) best = Math.max(best, h.fallen());
            if (h.with().contains("axe") && !h.with().contains("pick")) axe = true;
         }

         ideal = high;
         System.out.println(String.format(Locale.ROOT, "[BENCH] SLAM %d|%s|%d|%d|%s|%s|%.1f|%.1f|%s|%s|%.1f|%s|%s", id, human ? "Mensch" : "Bot", ping, mine, GUARD[guard], MOVE[move], high, land, new String[]{"Schwert", "Streitkolben", "Axt", "Apfel"}[hold],
            new String[]{"Density", "Breach", "Wind Burst"}[kind], best, best > 0.0 ? "ok" : axe ? "nur Axt" : foe.hurts.isEmpty() ? "nichts" : "daneben", q.toString().trim()));
      });
      c.waitTicks(1);
   }

   private static void tick(ClientGameTestContext c, TestSingleplayerContext w, ServerPlayer me, int guard, int move, int[] at, int start, Random r) {
      w.getServer().runOnServer(x -> {
         int t = (int)Sync.cycle - at[0];
         double dx = me.getX() - foe.getX(), dz = me.getZ() - foe.getZ();
         float yaw = dx * dx + dz * dz < 0.02 ? foe.getYRot() : (float)Math.toDegrees(Math.atan2(-dx, dz));
         boolean on = at[0] >= 0 && t >= start;
         foe.forward = foe.side = 0.0F;
         foe.jump = move == 5 || move == 6 && on;
         foe.run = guard == 1;
         float pace = foe.isUsingItem() ? 0.2F : 1.0F;
         if (on) {
            switch (move) {
               case 1 -> foe.forward = pace;
               case 2 -> foe.forward = -pace;
               case 3 -> foe.side = pace;
               case 4 -> foe.side = -pace;
               case 6 -> foe.forward = pace;
               case 7 -> foe.side = t / 6 % 2 == 0 ? pace : -pace;
               default -> {
               }
            }
         }

         // Nie genau um 180 Grad: Da rechnet das Spiel acos(-1.0000001), und der Schild hält plötzlich von allen Seiten
         foe.yaw(guard == 2 ? yaw + 175.0F : yaw);
         boolean up = guard == 0 || guard == 2 || guard == 3 && at[0] >= 0 && me.getY() - foe.getY() < 9.0;
         if (up && !foe.isUsingItem() && !foe.getCooldowns().isOnCooldown(foe.getOffhandItem())) {
            foe.startUsingItem(InteractionHand.OFF_HAND);
         }

         if (foe.getHealth() < 20.0F) foe.setHealth(20.0F);
         foe.before();
      });
      c.waitTick();
   }
}
