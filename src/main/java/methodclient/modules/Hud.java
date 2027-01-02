package methodclient.modules;

import methodclient.util.Compat;
import methodclient.MethodClient;
import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.ServerGate;
import methodclient.core.Setting;
import methodclient.render.Draw;
import methodclient.render.Tape;
import methodclient.render.Icons;
import methodclient.render.Theme;
import methodclient.util.Act;
import methodclient.util.Day;
import methodclient.util.Dmg;
import methodclient.util.Inv;
import methodclient.util.Seen;
import methodclient.util.Stats;
import methodclient.util.Targets;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;

public final class Hud {
   static final Draw.Font S = Draw.Font.SMALL;
   private static final Draw.Font B = Draw.Font.BODY;
   static final Draw.Font F = Draw.Font.BOLD;
   static final Draw.Font N = Draw.Font.NAME;
   static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final List<float[]> TAKEN = new ArrayList<>();
   private static final ArrayDeque<long[]> CHAT = new ArrayDeque<>();
   private static int chatLines;
   private static long frame;
   private static float ease;

   private Hud() {
   }

   public static void chat(Component var0) {
      Minecraft var1 = Minecraft.getInstance();
      int var2 = Math.max(1, (int)Math.ceil(var1.font.width(var0) / Math.max(40.0, ChatComponent.getWidth(var1.options.chatWidth().get()))));
      CHAT.add(new long[]{System.currentTimeMillis(), var2});
      chatLines = Math.min(100, chatLines + var2);

      while (CHAT.size() > 40) {
         CHAT.poll();
      }
   }

   public static void begin(Draw var0, Hud.Element var1) {
      Minecraft var2 = Minecraft.getInstance();
      TAKEN.clear();
      long var3 = System.nanoTime();
      ease = 1.0F - (float)Math.exp(-Math.min(0.25, (var3 - frame) / 1.0E9) * 14.0);
      frame = var3;
      if (Client.Menu.dodge() && var2.player != null) {
         float var5 = (float)var2.getWindow().getWidth() / var0.ctx.guiWidth() / var0.ratio;
         float var6 = 91 + (var2.player.getOffhandItem().isEmpty() ? 0 : 30);
         float var7 = var2.gameMode != null && var2.gameMode.canHurtPlayer() ? 50.0F : 23.0F;
         if (var2.player.isSpectator()) {
            TAKEN.add(new float[]{0.0F, var0.h, 0.0F, 0.0F});
         } else {
            TAKEN.add(new float[]{var0.w / 2.0F - var6 * var5, var0.h - var7 * var5, (var6 + 91.0F) * var5, var7 * var5});
         }

         // Die Trank-Symbole von Minecraft oben rechts: gute in der ersten Reihe, schlechte in der zweiten, jedes 25 breit
         if (!Render.NoRender.on(n -> n.effects)) {
            int good = 0, bad = 0;

            for (MobEffectInstance e : var2.player.getActiveEffects()) {
               if (e.showIcon() && e.getEffect().value().isBeneficial()) {
                  good++;
               } else if (e.showIcon()) {
                  bad++;
               }
            }

            if (good + bad > 0) {
               float wide = (Math.max(good, bad) * 25.0F + 1.0F) * var5;
               TAKEN.add(new float[]{var0.w - wide, 0.0F, wide, (bad > 0 ? 51.0F : 25.0F) * var5});
            }
         }

         if (var1 != null) {
            TAKEN.add(new float[]{var1.x, var1.y, var1.w * var1.scale(), var1.h * var1.scale()});
         }

         while (!CHAT.isEmpty() && System.currentTimeMillis() - ((long[])CHAT.peek())[0] > 10000L) {
            CHAT.poll();
         }

         int var8 = 0;

         for (long[] var10 : CHAT) {
            var8 += (int)var10[1];
         }

         boolean var12 = var2.gui.screen() instanceof ChatScreen;
         if (var12) {
            var8 = chatLines;
         }

         float var13 = var2.options.chatScale().get().floatValue() * var5;
         float var11 = Math.min(var8 * 9, ChatComponent.getHeight((var12 ? var2.options.chatHeightFocused() : var2.options.chatHeightUnfocused()).get()))
            * var13;
         if (var8 > 0 && var2.options.chatVisibility().get() != ChatVisiblity.HIDDEN) {
            TAKEN.add(new float[]{0.0F, var0.h - 40.0F * var5 - var11, (ChatComponent.getWidth(var2.options.chatWidth().get()) + 12) * var13, var11});
         }
      }
   }

   static int ping() {
      PlayerInfo var0 = mc() != null && mc().getConnection() != null && mc().player != null ? mc().getConnection().getPlayerInfo(mc().player.getUUID()) : null;
      return var0 == null ? 0 : var0.getLatency();
   }

   private static Minecraft mc() {
      return Minecraft.getInstance();
   }

   private static LivingEntity current() {
      LivingEntity var0 = Modules.get(Combat.KillAura.class).target;
      if (var0 == null
         && mc().hitResult instanceof EntityHitResult var1
         && var1.getEntity() instanceof LivingEntity var2
         && Targets.type(var2) != Targets.Type.NONE) {
         var0 = var2;
      }

      return var0 == null && Stats.target != null && Stats.target.isAlive() ? Stats.target : var0;
   }

   static void figure(Draw var0, LivingEntity var1, float var2, float var3, float var4, float var5) {
      var0.flush();
      Matrix3x2fStack var6 = var0.ctx.pose();
      Vector2f var7 = var6.transformPosition(var2, var3, new Vector2f());
      Vector2f var8 = var6.transformPosition(var2 + var4, var3 + var5, new Vector2f());
      float var9 = var8.y - var7.y;
      float var10 = var8.x - var7.x;
      int var11 = Math.max(4, Math.round(Math.min(var9 / Math.max(0.6F, var1.getBbHeight()) * 0.86F, var10 / Math.max(0.5F, var1.getBbWidth()) * 0.9F)));
      var6.pushMatrix();
      var6.identity();

      try {
//#if >=26.4
         Compat.figure(var0.ctx, Math.round(var7.x), Math.round(var7.y), Math.round(var8.x), Math.round(var8.y), var11, var7.x - var10, var7.y + var9 * 0.3F, var1);
//#else
         InventoryScreen.extractEntityInInventoryFollowsMouse(
            var0.ctx,
            Math.round(var7.x),
            Math.round(var7.y),
            Math.round(var8.x),
            Math.round(var8.y),
            var11,
            0.0625F,
            var7.x - var10,
            var7.y + var9 * 0.3F,
            var1
         );
//#endif
      } finally {
         var6.popMatrix();
      }
   }

   public static void migrate() {
      Object[][] var0 = new Object[][]{
         {Hud.Info.class, 0.8, 98.6},
         {Hud.TargetHud.class, 62.0, 64.0},
         {Hud.ArmorHud.class, 65.0, 98.6},
         {Hud.ItemCounter.class, 35.0, 98.6},
         {Hud.Speedo.class, 92.0, 92.0}
      };

      for (Module var2 : Modules.ALL) {
         for (Object[] var6 : var0) {
            if (var2.getClass() == var6[0]
               && var2 instanceof Hud.Element var7
               && Math.abs(var7.px.get() - (Double)var6[1]) < 0.06
               && Math.abs(var7.py.get() - (Double)var6[2]) < 0.06) {
               var7.px.reset();
               var7.py.reset();
            }
         }
      }
   }

   /** So viele Anzeigen dürfen noch neu gezeichnet werden. Wächst mit der Zeit, damit nicht alle im selben Bild dran sind. */
   private static double credit;
   private static float lastW;
   private static float lastH;
   private static float lastRatio;
   /** Nur für Tests: jede Anzeige einmal zeichnen, danach nur noch wiederholen. */
   private static final boolean STILL = Boolean.getBoolean("methodclient.standbild");

   public static void renderAll(Draw d) {
      long before = frame;
      begin(d, null);
      Minecraft mc = Minecraft.getInstance();
      // In Menüs und beim Neuladen kann sich die Schrift ändern, dann lieber jedes Bild frisch
      boolean fresh = mc.gui.screen() != null || mc.gui.overlay() != null || d.w != lastW || d.h != lastH || d.ratio != lastRatio;
      lastW = d.w;
      lastH = d.h;
      lastRatio = d.ratio;
      int n = 0;
      double all = 0.0;

      for (Module m : Modules.ALL) {
         if (m instanceof Hud.Element e && e.active()) {
            n++;
            all += e.rate();
         }
      }

      credit = Math.min(n, credit + all * Math.min(0.1, (frame - before) / 1.0E9));

      for (Module m : Modules.ALL) {
         if (m instanceof Hud.Element e) {
            if (!e.active()) {
               e.drawn = 0L;
               continue;
            }

            long age = frame - e.drawn;
            boolean live = fresh || e.drawn == 0L || e.live();
            if (!live && (STILL || age < (age > 40000000L || credit >= 1.0 ? 1000000000L / e.rate() - 1500000L : Long.MAX_VALUE))) {
               e.again(d);
               continue;
            }

            if (!live) {
               credit--;
            }

            ease = 1.0F - (float)Math.exp(-Math.min(0.25, age / 1.0E9) * 14.0);
            e.drawn = frame;

            try {
               e.render(d);
            } catch (Exception x) {
               MethodClient.LOG.error("HUD {}", e.name, x);
               e.set(false, false);
            }
         }
      }
   }

   public static class ArmorHud extends Hud.Element {
      private final Setting.Mode mode;
      private final Setting.Mode way = this.mode("Anordnung", 0, "Nebeneinander", "Untereinander");
      private final Setting.Num warn;
      private final Setting.Bool hands;
      private final Setting.Bool blink;

      public ArmorHud() {
         super("Rüstung", "Deine Rüstung mit Haltbarkeit.", 74.0, 98.6, false);
         this.mode = this.mode("Anzeige", 0, "Prozent", "Zahl", "Nur Balken");
         this.hands = this.bool("Auch Hände", false);
         this.warn = this.num("Warnen unter", 20.0, 0.0, 80.0, 5.0, "%");
         this.blink = this.bool("Beim Warnen blinken", true);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList var3 = new ArrayList();

         for (EquipmentSlot var7 : Hud.ARMOR) {
            var3.add(mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(var7));
         }

         if (this.hands.value && mc.player != null) {
            var3.add(mc.player.getMainHandItem());
            var3.add(mc.player.getOffhandItem());
         }

         boolean var13 = this.way.is(1);
         if (var13) {
            this.panel(var1, 56.0F, var3.size() * 18 + 8);
         } else {
            this.panel(var1, var3.size() * 24 + 8, 33.0F);
         }

         for (int var14 = 0; var14 < var3.size(); var14++) {
            ItemStack var15 = (ItemStack)var3.get(var14);
            float var16 = var13 ? this.x + 14.0F : this.x + 16.0F + var14 * 24;
            float var8 = var13 ? this.y + 13.0F + var14 * 18 : this.y + 12.0F;
            if (var15.isEmpty()) {
               var1.ring(var16, var8, 2.0F, 0.8F, Theme.line());
            } else {
               var1.item(var15, var16 - 7.5F, var8 - 7.5F, 15.0F);
               if (var15.isDamageableItem()) {
                  float var9 = (float)Inv.durability(var15);
                  boolean var10 = var9 * 100.0F < this.warn.get() && (!this.blink.value || System.currentTimeMillis() % 600L < 300L);
                  if (this.mode.is(2)) {
                     float var11 = var13 ? var16 + 11.0F : var16 - 7.0F;
                     float var12 = var13 ? var8 : this.y + 25.0F;
                     var1.rect(var11, var12, 14.0F, 1.6F, -1610612736);
                     var1.rect(var11, var12, 14.0F * var9, 1.6F, Render.healthColor(var9));
                  } else {
                     this.txt(
                        var1,
                        this.mode.is(0) ? Math.round(var9 * 100.0F) + "%" : String.valueOf(var15.getMaxDamage() - var15.getDamageValue()),
                        var13 ? var16 + 11.0F : var16,
                        var13 ? var8 : this.y + 25.5F,
                        Hud.S,
                        var10 ? -1 : Render.healthColor(var9),
                        var13 ? 0.0F : 0.5F
                     );
                  }
               }
            }
         }
      }
   }

   public static class BlockInfo extends Hud.Element {
      private final Setting.Bool tool = this.bool("Passt das Werkzeug?", true);
      private final Setting.Bool time = this.bool("Abbau-Zeit", true);
      private final Setting.Bool id;
      private final Setting.Bool pos = this.bool("Position", false);

      public BlockInfo() {
         super("Block-Info", "Was du gerade anschaust und ob dein Werkzeug passt.", 50.0, 9.0, false);
         this.id = this.bool("Technischer Name", false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         this.w = 130.0F;
         this.h = 30.0F;
         if (mc.player == null) {
            this.idle = true;
         } else {
            String var3 = "";
            ItemStack var4 = ItemStack.EMPTY;
            int var5 = this.soft();
            String var6;
            if (mc.hitResult instanceof BlockHitResult var7 && var7.getType() == Type.BLOCK) {
               BlockState var16 = Act.state(var7.getBlockPos());
               var6 = var16.getBlock().getName().getString();
               var4 = new ItemStack(var16.getBlock());
               ArrayList var17 = new ArrayList();
               float var11 = var16.getDestroyProgress(mc.player, mc.level, var7.getBlockPos());
               if (var16.getDestroySpeed(mc.level, var7.getBlockPos()) < 0.0F) {
                  var17.add(Lang.t("Unzerstörbar"));
                  var5 = -685462;
               } else {
                  if (this.tool.value && var16.requiresCorrectToolForDrops()) {
                     boolean var12 = mc.player.hasCorrectToolForDrops(var16);
                     var17.add(Lang.t(var12 ? "Werkzeug passt" : "Falsches Werkzeug"));
                     var5 = var12 ? -6501489 : -685462;
                  }

                  if (this.time.value) {
                     var17.add(var11 >= 1.0F ? Lang.t("Sofort") : Lang.num(Math.ceil(1.0 / Math.max(1.0E-6, var11)) / 20.0, 1) + " s");
                  }
               }

               if (this.pos.value) {
                  var17.add(var7.getBlockPos().toShortString());
               }

               if (this.id.value) {
                  var17.add(BuiltInRegistries.BLOCK.getKey(var16.getBlock()).getPath());
               }

               var3 = String.join("   ", var17);
            } else if (mc.hitResult instanceof EntityHitResult var8) {
               var6 = var8.getEntity().getName().getString();
               if (var8.getEntity() instanceof LivingEntity var15) {
                  var3 = Lang.num(Dmg.health(var15), 1) + " / " + Lang.num(var15.getMaxHealth(), 0) + " " + Lang.t("Leben");
               }

               if (this.id.value) {
                  var3 = var3 + "   " + BuiltInRegistries.ENTITY_TYPE.getKey(var8.getEntity().getType()).getPath();
               }
            } else {
               if (!var2) {
                  this.idle = true;
                  return;
               }

               var6 = Lang.t("Kein Block");
            }

            float var13 = var4.isEmpty() ? 10.0F : 30.0F;
            this.panel(var1, Math.max(var1.width(var6, Hud.N), var1.width(var3, Hud.S)) + var13 + 10.0F, var3.isEmpty() ? 22.0F : 32.0F);
            if (!var4.isEmpty()) {
               var1.item(var4, this.x + 8.0F, this.y + this.h / 2.0F - 8.0F, 16.0F);
            }

            this.txt(var1, var6, this.x + var13, this.y + (var3.isEmpty() ? 11.0F : 11.5F), Hud.N, Theme.head(), 0.0F);
            this.txt(var1, var3, this.x + var13, this.y + 23.0F, Hud.S, var5, 0.0F);
         }
      }
   }

   public static class Clock extends Hud.Element {
      private final Setting.Num diameter;
      private final Setting.Mode which = this.mode("Zeit", 0, "Echte Uhrzeit", "Minecraft-Zeit");
      private final Setting.Bool seconds;
      private final Setting.Bool digital;

      public Clock() {
         super("Uhr", "Zeigeruhr mit geschliffenem Rand.", 99.2, 22.0, false);
         this.diameter = this.num("Durchmesser", 64.0, 30.0, 200.0, 2.0, "");
         this.seconds = this.bool("Sekundenzeiger", true);
         this.digital = this.bool("Auch als Zahl", true);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         float var3 = this.diameter.f();
         float var4 = var3 / 2.0F;
         float var5 = this.x + var4;
         float var6 = this.y + var4;
         this.w = var3;
         this.h = var3;
         if (this.bg.value) {
            var1.glow(this.x + 1.0F, this.y + 1.0F, var3 - 2.0F, var3 - 2.0F, var4, 7.0F, 1610612736);
            var1.circle(var5, var6, var4, Draw.fade(Theme.deep(), 0.85F));
         }

         var1.ring(var5, var6, var4 - 1.0F, 1.5F, Theme.on());
         var1.ring(var5, var6, var4 - 4.0F, 0.6F, Draw.fade(Theme.on(), 0.4F));

         for (int var7 = 0; var7 < 12; var7++) {
            double var8 = var7 * Math.PI / 6.0;
            float var10 = (float)Math.sin(var8);
            float var11 = (float)(-Math.cos(var8));
            float var12 = var7 % 3 == 0 ? var4 - 10.0F : var4 - 7.0F;
            var1.line(
               var5 + var10 * var12,
               var6 + var11 * var12,
               var5 + var10 * (var4 - 5.0F),
               var6 + var11 * (var4 - 5.0F),
               var7 % 3 == 0 ? 1.4F : 0.8F,
               var7 % 3 == 0 ? Theme.second() : Theme.dim()
            );
         }

         double var9;
         double var15;
         double var16;
         if (this.which.is(1) && mc.level != null) {
            double var17 = (Day.time() + 6000L) % 24000L;
            var9 = var17 / 1000.0;
            var15 = var9 % 1.0 * 60.0;
            var16 = var15 % 1.0 * 60.0;
         } else {
            LocalTime var13 = LocalTime.now();
            var16 = var13.getSecond() + var13.getNano() / 1.0E9;
            var15 = var13.getMinute() + var16 / 60.0;
            var9 = var13.getHour() + var15 / 60.0;
         }

         hand(var1, var5, var6, var9 / 12.0, var4 * 0.5F, 2.0F, Theme.head());
         hand(var1, var5, var6, var15 / 60.0, var4 * 0.72F, 1.4F, Theme.head());
         if (this.seconds.value && this.which.is(0)) {
            hand(var1, var5, var6, Math.floor(var16) / 60.0, var4 * 0.78F, 0.8F, -892868);
         }

         if (this.digital.value) {
            this.txt(var1, String.format("%02d:%02d", (int)var9 % 24, (int)var15), var5, var6 + var4 * 0.42F, Hud.S, this.soft(), 0.5F);
         }

         var1.pearl(var5, var6, 2.4F, Theme.on());
      }

      private static void hand(Draw var0, float var1, float var2, double var3, float var5, float var6, int var7) {
         double var8 = var3 * Math.PI * 2.0;
         float var10 = (float)Math.sin(var8);
         float var11 = (float)(-Math.cos(var8));
         var0.line(var1 - var10 * var5 * 0.16F, var2 - var11 * var5 * 0.16F, var1 + var10 * var5, var2 + var11 * var5, var6, var7);
      }
   }

   public static class Combo extends Hud.Element {
      private final Setting.Bool reach;
      private final Setting.Bool best;
      private final Setting.Bool big = this.bool("Große Zahl", true);

      public Combo() {
         super("Kombo", "Zählt deine Treffer hintereinander und zeigt die letzte Reichweite.", 50.0, 60.0, false);
         this.reach = this.bool("Letzte Reichweite", true);
         this.best = this.bool("Bester Wert", false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         int var3 = var2 ? 7 : Stats.combo;
         this.w = 74.0F;
         this.h = this.big.value ? 44.0F : 26.0F;
         if (var3 < 2 && !var2) {
            this.idle = true;
         } else {
            this.panel(var1, this.w, this.h);
            if (this.big.value) {
               this.txt(var1, String.valueOf(var3), this.x + this.w / 2.0F, this.y + 16.0F, Draw.Font.TITLE, Theme.wave(0.0F), 0.5F);
               this.txt(var1, Lang.t("Treffer"), this.x + this.w / 2.0F, this.y + 30.0F, Hud.S, this.soft(), 0.5F);
            } else {
               this.txt(var1, Lang.f("%s Treffer", var3), this.x + this.w / 2.0F, this.y + 10.0F, Hud.N, Theme.wave(0.0F), 0.5F);
            }

            String var4 = this.reach.value ? Lang.num(var2 ? 2.94 : Stats.reach, 2) + " m" : "";
            if (this.best.value) {
               var4 = var4 + (var4.isEmpty() ? "" : "   ") + Lang.f("Rekord %s", Stats.bestCombo);
            }

            this.txt(var1, var4, this.x + this.w / 2.0F, this.y + this.h - 7.0F, Hud.S, this.ink(), 0.5F);
         }
      }
   }

   public static class Compass extends Hud.Element {
      private final Setting.Num width = this.num("Breite", 240.0, 100.0, 600.0, 10.0, "");
      private final Setting.Num angle = this.num("Sichtbarer Winkel", 140.0, 60.0, 360.0, 10.0, "°");
      private final Setting.Bool degrees = this.bool("Gradzahl", true);
      private final Setting.Bool players;
      private final Setting.Bool numbers = this.bool("Zahlen alle 15°", true);

      public Compass() {
         super("Kompass", "Leiste mit Himmelsrichtungen oben im Bild.", 50.0, 1.4, false);
         this.players = this.bool("Wegpunkte anzeigen", true);
      }

      @Override
      protected int rate() {
         return 144;
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         this.panel(var1, this.width.f(), this.degrees.value ? 34.0F : 24.0F);
         float var3 = mc.player == null ? 0.0F : mc.player.getViewYRot(var1.partial);
         float var4 = this.x + this.w / 2.0F;
         float var5 = (this.w - 16.0F) / this.angle.f();
         String[] var6 = new String[]{"S", "SW", "W", "NW", "N", "NO", "O", "SO"};

         for (int var7 = 0; var7 < 360; var7 += 15) {
            float var8 = Mth.wrapDegrees(var7 - var3) * var5;
            if (!(Math.abs(var8) > this.w / 2.0F - 10.0F)) {
               float var9 = 1.0F - Math.abs(var8) / (this.w / 2.0F - 10.0F);
               int var10 = Draw.fade(var7 % 90 == 0 ? Theme.second() : (var7 % 45 == 0 ? Theme.text() : Theme.muted()), Math.min(1.0F, var9 * 2.2F));
               if (var7 % 45 == 0) {
                  this.txt(var1, Lang.t(var6[var7 / 45]), var4 + var8, this.y + 11.0F, var7 % 90 == 0 ? Hud.N : Hud.S, var10, 0.5F);
               } else if (this.numbers.value) {
                  this.txt(var1, String.valueOf(var7), var4 + var8, this.y + 11.0F, Hud.S, Draw.fade(var10, 0.6F), 0.5F);
               }

               var1.line(var4 + var8, this.y + 18.0F, var4 + var8, this.y + (var7 % 45 == 0 ? 21.5F : 20.5F), 0.8F, var10);
            }
         }

         if (this.players.value && mc.player != null) {
            for (Render.Waypoints.Point var12 : Render.Waypoints.here()) {
               float var13 = Mth.wrapDegrees(
                     (float)Math.toDegrees(Math.atan2(-(var12.x() + 0.5 - mc.player.getX()), var12.z() + 0.5 - mc.player.getZ())) - var3
                  )
                  * var5;
               if (Math.abs(var13) < this.w / 2.0F - 8.0F) {
                  var1.pearl(var4 + var13, this.y + 19.5F, 2.6F, var12.color());
               }
            }
         }

         var1.poly(Theme.on(), var4 - 3.4F, this.y + 23.2F, var4, this.y + 18.6F, var4 + 3.4F, this.y + 23.2F);
         if (this.degrees.value) {
            this.txt(
               var1,
               Math.round(Mth.wrapDegrees(var3) < 0.0F ? Mth.wrapDegrees(var3) + 360.0F : Mth.wrapDegrees(var3)) % 360 + "°",
               var4,
               this.y + 28.0F,
               Hud.S,
               this.soft(),
               0.5F
            );
         }
      }
   }

   public static class Cooldowns extends Hud.Element {
      private final Setting.Bool names = this.bool("Namen", false);
      private final Setting.Num scale = this.num("Balken-Breite", 60.0, 20.0, 160.0, 5.0, "");

      public Cooldowns() {
         super("Abklingzeiten", "Wartezeit von Perlen, Windkugeln, Chorusfrucht, Schild und mehr.", 50.0, 72.0, false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList<ItemStack> var3 = new ArrayList<>();
         ArrayList var4 = new ArrayList();
         if (mc.player != null) {
            for (int var5 = 0; var5 < 37; var5++) {
               ItemStack var6 = var5 == 36 ? mc.player.getOffhandItem() : Inv.get(var5);
               float var7 = var6.isEmpty() ? 0.0F : mc.player.getCooldowns().getCooldownPercent(var6, var1.partial);
               if (var7 > 0.0F && var3.stream().noneMatch(var1x -> var1x.is(var6.getItem()))) {
                  var3.add(var6);
                  var4.add(var7);
               }
            }
         }

         if (var3.isEmpty() && var2) {
            var3.add(new ItemStack(Items.ENDER_PEARL));
            var4.add(0.6F);
         }

         this.w = 90.0F;
         this.h = 22.0F;
         if (var3.isEmpty()) {
            this.idle = true;
         } else {
            this.panel(var1, this.scale.f() + 34.0F, var3.size() * 18 + 6);

            for (int var9 = 0; var9 < var3.size(); var9++) {
               float var10 = this.y + 12.0F + var9 * 18;
               var1.item((ItemStack)var3.get(var9), this.x + 7.0F, var10 - 7.0F, 14.0F);
               float var11 = this.x + 25.0F;
               float var8 = var10 + (this.names.value ? 4 : 0);
               if (this.names.value) {
                  this.txt(
                     var1,
                     var1.clip(((ItemStack)var3.get(var9)).getHoverName().getString(), this.scale.f(), Hud.S),
                     var11,
                     var10 - 3.5F,
                     Hud.S,
                     this.ink(),
                     0.0F
                  );
               }

               var1.rect(var11, var8 - 1.0F, this.scale.f(), 2.0F, Theme.line());
               var1.gradH(var11, var8 - 1.0F, this.scale.f() * (Float)var4.get(var9), 2.0F, Theme.on(), Theme.second());
               var1.pearl(var11 + this.scale.f() * (Float)var4.get(var9), var8, 2.8F, Theme.on());
            }
         }
      }
   }

   public static class Cps extends Hud.Element {
      private final Setting.Mode show = this.mode("Anzeigen", 0, "Links und rechts", "Nur links", "Nur rechts");

      public Cps() {
         super("Klicks", "Klicks pro Sekunde.", 0.8, 50.0, false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         String var3 = this.show.is(0) ? Stats.cps(0) + " | " + Stats.cps(1) : String.valueOf(Stats.cps(this.show.value - 1));
         this.panel(var1, var1.width(var3, Hud.F) + var1.width("CPS", Hud.B) + 24.0F, 20.0F);
         this.txt(var1, var3, this.x + 9.0F, this.y + 10.0F, Hud.F, this.ink(), 0.0F);
         this.txt(var1, "CPS", this.x + this.w - 9.0F, this.y + 10.0F, Hud.B, this.soft(), 1.0F);
      }
   }

   public static class StatsCalc extends Hud.Element {
      private final Setting.Key open = this.bind("Zahl auswählen", 0);
      private final Setting.Bool graph = this.bool("Verlaufsgraph", true);
      private final Setting.Bool rate = this.bool("Änderung pro Minute", true);
      private final Setting.Num span = this.num("Verlauf behalten", 5.0, 1.0, 60.0, 1.0, "Minuten");
      private final Setting.Str savedKey = this.str("", "", 256);
      private final Setting.Str savedLabel = this.str("", "", 256);
      private final java.util.ArrayDeque<double[]> hist = new java.util.ArrayDeque<>();
      private boolean was;
      private int idx = -1;
      private double last = Double.NaN;

      public StatsCalc() {
         super("Stats Calculator", "Verfolgt eine Zahl vom Scoreboard und zeigt, wie sie sich über die Zeit verändert. Taste zum Anklicken der Zahl setzen.", 1.0, 30.0, false);
         this.words = "Scoreboard Zahl Verlauf Statistik Graph Counter";
      }

      private String key() {
         return this.savedKey.value;
      }

      public void pickForTest(String k, int i) {
         this.savedKey.value = k;
         this.idx = i;
         this.hist.clear();
         this.last = Double.NaN;
      }

      public int historyForTest() {
         return this.hist.size();
      }

      @Override
      public void onTick() {
         boolean down = this.open.down();
         if (down && !this.was && mc.gui.screen() == null) {
            mc.gui.setScreen(new methodclient.gui.StatsPickScreen(null, (k, i) -> {
               this.savedKey.value = k;
               this.idx = i;
               this.hist.clear();
               this.last = Double.NaN;
               methodclient.core.Config.markDirty();
            }));
         }

         this.was = down;
         if (mc.level == null || this.key().isEmpty()) {
            return;
         }

         methodclient.util.Scores.Line line = methodclient.util.Scores.find(this.key(), this.idx);
         if (line == null || Double.isNaN(line.value())) {
            return;
         }

         this.savedLabel.value = line.text();
         long now = System.currentTimeMillis();
         if (this.hist.isEmpty() || line.value() != this.last) {
            this.hist.addLast(new double[]{now, line.value()});
            this.last = line.value();
         }

         long keep = (long)(this.span.get() * 60000.0);
         while (this.hist.size() > 2 && now - (long)this.hist.peekFirst()[0] > keep) {
            this.hist.removeFirst();
         }
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         String label = this.savedLabel.value.isBlank() ? Lang.t("Stats Calculator") : this.savedLabel.value;
         if (this.key().isEmpty()) {
            label = Lang.t("Keine Zahl gewählt");
         }

         String val = this.hist.isEmpty() ? "--" : methodclient.gui.StatsPickScreen.num(this.hist.peekLast()[1]);
         String right = "";
         if (!this.hist.isEmpty() && this.hist.size() > 1) {
            double[] a = this.hist.peekFirst();
            double[] b = this.hist.peekLast();
            double d = b[1] - a[1];
            double mins = Math.max(1.0E-4, (b[0] - a[0]) / 60000.0);
            right = (d >= 0.0 ? "+" : "") + methodclient.gui.StatsPickScreen.num(d);
            if (this.rate.value) {
               right = right + "  (" + (d >= 0.0 ? "+" : "") + methodclient.gui.StatsPickScreen.num(d / mins) + Lang.t("/min") + ")";
            }
         }

         float wLabel = var1.width(label, Hud.B);
         float wVal = var1.width(val, Hud.F);
         float wRight = right.isEmpty() ? 0.0F : var1.width(right, Hud.S) + 10.0F;
         float w = Math.max(96.0F, Math.max(wLabel + 18.0F, wVal + wRight + 18.0F));
         boolean g = this.graph.value && this.hist.size() > 1;
         float h = g ? 54.0F : 34.0F;
         this.panel(var1, w, h);
         this.txt(var1, label, this.x + 9.0F, this.y + 11.0F, Hud.B, this.soft(), 0.0F);
         this.txt(var1, val, this.x + 9.0F, this.y + 25.0F, Hud.F, this.ink(), 0.0F);
         if (!right.isEmpty()) {
            this.txt(var1, right, this.x + this.w - 9.0F, this.y + 25.0F, Hud.S, this.soft(), 1.0F);
         }

         if (g) {
            this.sparkline(var1, this.x + 9.0F, this.y + 33.0F, this.w - 18.0F, 15.0F);
         }
      }

      private void sparkline(Draw var1, float x, float y, float w, float h) {
         double min = Double.MAX_VALUE;
         double max = -Double.MAX_VALUE;

         for (double[] p : this.hist) {
            min = Math.min(min, p[1]);
            max = Math.max(max, p[1]);
         }

         double range = max - min;
         if (range < 1.0E-6) {
            range = 1.0;
         }

         long t0 = (long)this.hist.peekFirst()[0];
         long t1 = (long)this.hist.peekLast()[0];
         double tr = Math.max(1.0, t1 - t0);
         float px = -1.0F;
         float py = -1.0F;
         int col = this.ink();

         for (double[] p : this.hist) {
            float fx = x + (float)((p[0] - t0) / tr) * w;
            float fy = y + h - (float)((p[1] - min) / range) * h;
            if (px >= 0.0F) {
               var1.line(px, py, fx, fy, 1.2F, col);
            }

            px = fx;
            py = fy;
         }
      }
   }

   public static class Effects extends Hud.Element {
      private final Setting.Bool bars = this.bool("Farbpunkt", true);
      private final Setting.Bool hidden = this.bool("Auch versteckte Effekte", false);
      private final Setting.Num warn = this.num("Rot unter", 10.0, 0.0, 60.0, 1.0, "Sekunden");

      public Effects() {
         super("Effekte", "Aktive Tränke mit Restzeit.", 99.2, 62.0, false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList var3 = new ArrayList();
         ArrayList var4 = new ArrayList();
         ArrayList var5 = new ArrayList();
         if (mc.player != null) {
            for (MobEffectInstance var7 : mc.player.getActiveEffects()) {
               if (var7.showIcon() || this.hidden.value) {
                  var3.add(var7.getEffect().value().getDisplayName().getString() + (var7.getAmplifier() > 0 ? " " + (var7.getAmplifier() + 1) : ""));
                  int var8 = var7.getDuration() / 20;
                  var4.add(var7.isInfiniteDuration() ? "∞" : var8 / 60 + ":" + String.format("%02d", var8 % 60));
                  var5.add(
                     new int[]{0xFF000000 | var7.getEffect().value().getColor(), !var7.isInfiniteDuration() && var8 < this.warn.get() ? -685462 : this.soft()}
                  );
               }
            }
         }

         if (var3.isEmpty()) {
            if (!var2) {
               this.w = 80.0F;
               this.h = 18.0F;
               this.idle = true;
               return;
            }

            var3.add(Lang.t("Stärke 2"));
            var4.add("1:30");
            var5.add(new int[]{-14592, this.soft()});
         }

         float var11 = 0.0F;
         float var12 = 0.0F;
         float var13 = this.bars.value ? 16.0F : 9.0F;

         for (int var9 = 0; var9 < var3.size(); var9++) {
            var11 = Math.max(var11, var1.width((String)var3.get(var9), Hud.B));
            var12 = Math.max(var12, var1.width((String)var4.get(var9), Hud.F));
         }

         this.panel(var1, var11 + var12 + var13 + 20.0F, var3.size() * 13 + 8);

         for (int var14 = 0; var14 < var3.size(); var14++) {
            float var10 = this.y + 10.5F + var14 * 13;
            if (this.bars.value) {
               var1.pearl(this.x + 9.5F, var10, 2.4F, ((int[])var5.get(var14))[0]);
            }

            this.txt(var1, (String)var3.get(var14), this.x + var13, var10, Hud.B, this.ink(), 0.0F);
            this.txt(var1, (String)var4.get(var14), this.x + this.w - 9.0F, var10, Hud.F, ((int[])var5.get(var14))[1], 1.0F);
         }
      }
   }

   public abstract static class Element extends Module {
      protected boolean idle;
      /** Was zuletzt gezeichnet wurde, wann, und ob es Platz belegt hat. */
      private final Tape tape = new Tape();
      private long drawn;
      private float[] took;
      private float ox;
      private float oy;
      private boolean placed;
      public final Setting.Num px;
      public final Setting.Num py;
      public final Setting.Num size;
      public final Setting.Bool bg;
      private final Setting.Num opacity;
      private final Setting.Num dark;
      private final Setting.Num round;
      private final Setting.Bool gold;
      private final Setting.Bool soft;
      private final Setting.Bool ownBg;
      private final Setting.Bool ownText;
      private final Setting.Bool shade;
      private final Setting.Bool hideGui;
      private final Setting.Bool hideTab;
      private final Setting.Bool fight;
      private final Setting.Color bgColor;
      private final Setting.Color textColor;
      private final Setting.Mode shape;
      public float x;
      public float y;
      public float w = 60.0F;
      public float h = 14.0F;
      public boolean free;

      protected Element(String var1, String var2, double var3, double var5, boolean var7) {
         this(var1, var2, var3, var5, var7, true);
      }

      protected Element(String var1, String var2, double var3, double var5, boolean var7, boolean var8) {
         super(var1, Category.HUD, var8, var2);
         this.px = new Setting.Num("Position X", var3, 0.0, 100.0, 0.1, "%");
         this.py = new Setting.Num("Position Y", var5, 0.0, 100.0, 0.1, "%");
         this.size = new Setting.Num("Größe", 100.0, 40.0, 300.0, 5.0, "%");
         this.opacity = new Setting.Num("Deckkraft", 100.0, 10.0, 100.0, 5.0, "%");
         this.bg = new Setting.Bool("Hintergrund", true);
         this.dark = new Setting.Num("Deckkraft des Hintergrunds", 80.0, 0.0, 100.0, 5.0, "%").when(() -> this.bg.value);
         this.gold = new Setting.Bool("Farbiger Rand", true).when(() -> this.bg.value);
         this.soft = new Setting.Bool("Weicher Schatten", true).when(() -> this.bg.value);
         this.shape = new Setting.Mode("Ecken", 0, "Wie das Menü", "Passend zum Stil", "Facetten", "Rund", "Eckig").when(() -> this.bg.value);
         this.round = new Setting.Num("Ecken-Größe", 5.0, 0.0, 20.0, 0.5, "").when(() -> this.bg.value);
         this.ownBg = new Setting.Bool("Eigene Hintergrundfarbe", false).when(() -> this.bg.value);
         this.bgColor = new Setting.Color("Hintergrundfarbe", -15594231).when(() -> this.bg.value && this.ownBg.value);
         this.ownText = new Setting.Bool("Eigene Textfarbe", false);
         this.textColor = new Setting.Color("Textfarbe", -528675).when(() -> this.ownText.value);
         this.shade = new Setting.Bool("Text-Schatten", false);
         this.hideGui = new Setting.Bool("Bei offenen Menüs ausblenden", false);
         this.hideTab = new Setting.Bool("Bei offener Tab-Liste ausblenden", false);
         this.fight = new Setting.Bool("Nur im Kampf zeigen", false);
         if (var7) {
            this.defaultOn();
         }
      }

      @Override
      public final void late() {
         this.header("Position und Größe");

         for (Setting var4 : new Setting[]{this.px, this.py, this.size, this.opacity}) {
            this.add(var4);
         }

         this.header("Aussehen").closed();

         for (Setting var11 : new Setting[]{
            this.bg, this.dark, this.gold, this.soft, this.shape, this.round, this.ownBg, this.bgColor, this.ownText, this.textColor, this.shade
         }) {
            this.add(var11);
         }

         this.header("Anzeigen").closed();

         for (Setting var12 : new Setting[]{this.hideGui, this.hideTab, this.fight}) {
            this.add(var12);
         }
      }

      protected abstract void paint(Draw var1, boolean var2);

      public float scale() {
         return this.size.f() / 100.0F;
      }

      /** Hängt die Anzeige an etwas, das sich mit der Kamera bewegt, muss sie jedes Bild frisch sein. */
      protected boolean live() {
         return false;
      }

      /** So oft pro Sekunde wird sie höchstens neu gezeichnet. */
      protected int rate() {
         return 60;
      }

      private void render(Draw d) {
         Draw t = new Draw(this.tape.record(d.ctx), d);
         int n = Hud.TAKEN.size();

         try {
            this.render(t, false);
         } finally {
            t.end();
         }

         this.took = Hud.TAKEN.size() > n ? Hud.TAKEN.getLast() : null;
         this.tape.play(d.ctx.guiRenderState);
      }

      private void again(Draw d) {
         if (this.took != null) {
            Hud.TAKEN.add(this.took);
         }

         this.tape.play(d.ctx.guiRenderState);
      }

      public void render(Draw var1, boolean var2) {
         if (var2
            || (!this.hideGui.value || mc.gui.screen() == null)
               && (!this.hideTab.value || !mc.options.keyPlayerList.isDown())
               && (!this.fight.value || Stats.fighting(6.0))) {
            float var3 = this.scale();
            this.x = (float)(this.px.get() / 100.0 * Math.max(0.0F, var1.w - this.w * var3));
            this.y = (float)(this.py.get() / 100.0 * Math.max(0.0F, var1.h - this.h * var3));
            this.dodge(var1, this.w * var3, this.h * var3);
            float var4 = var1.alpha;
            var1.alpha = var1.alpha * (this.opacity.f() / 100.0F);
            this.idle = false;
            if (var3 != 1.0F) {
               var1.zoom(this.x, this.y, var3);
            }

            this.paint(var1, var2);
            if (var3 != 1.0F) {
               var1.unzoom(var3);
            }

            var1.alpha = var4;
            if (!this.idle && !this.free) {
               Hud.TAKEN.add(new float[]{this.x, this.y, this.w * var3, this.h * var3});
            }
         }
      }

      public void still() {
         this.ox = this.oy = 0.0F;
      }

      private void dodge(Draw var1, float var2, float var3) {
         float var4 = this.x;
         float var5 = this.y;
         if (!this.free && Client.Menu.dodge()) {
            boolean var6 = this.py.get() > 50.0;
            boolean var7 = false;

            for (int var8 = 0; var8 < 10 && !var7; var8++) {
               float[] var9 = null;

               for (float[] var11 : Hud.TAKEN) {
                  if (var4 < var11[0] + var11[2] - 1.0F && var4 + var2 > var11[0] + 1.0F && var5 < var11[1] + var11[3] - 1.0F && var5 + var3 > var11[1] + 1.0F) {
                     var9 = var11;
                     break;
                  }
               }

               if (var9 == null) {
                  var7 = var5 > 0.0F && var5 + var3 < var1.h;
                  break;
               }

               if (var9 == Hud.TAKEN.getFirst() && Math.abs(this.px.get() - 50.0) > 8.0) {
                  float var13 = this.px.get() < 50.0 ? var9[0] - var2 - 5.0F : var9[0] + var9[2] + 5.0F;
                  if (var13 > 1.0F && var13 + var2 < var1.w - 1.0F) {
                     var4 = var13;
                     continue;
                  }
               }

               var5 = var6 ? var9[1] - var3 - 4.0F : var9[1] + var9[3] + 4.0F;
            }

            if (!var7) {
               var4 = this.x;
               var5 = this.y;
            }
         }

         float var12 = this.placed && !this.idle ? Hud.ease : 1.0F;
         this.placed = true;
         this.ox = this.ox + (var4 - this.x - this.ox) * var12;
         this.oy = this.oy + (var5 - this.y - this.oy) * var12;
         if (this.free) {
            this.ox = this.oy = 0.0F;
         }

         this.x = this.x + this.ox;
         this.y = this.y + this.oy;
      }

      protected int ink() {
         return this.ownText.value ? this.textColor.get() : Theme.text();
      }

      protected int soft() {
         return this.ownText.value ? Draw.fade(this.textColor.get(), 0.7F) : Theme.muted();
      }

      protected void panel(Draw var1, float var2, float var3) {
         this.w = var2;
         this.h = var3;
         this.plate(var1, this.x, this.y, var2, var3);
      }

      protected void plate(Draw var1, float var2, float var3, float var4, float var5) {
         if (this.bg.value) {
            float var6 = this.dark.f() / 100.0F;
            float var7 = Math.min(this.round.f(), Math.min(var4, var5) / 3.0F);
            int var8 = Draw.fade((this.ownBg.value ? this.bgColor.get() : Theme.deep()) | 0xFF000000, var6);
            int var9 = this.shape.is(0) ? Theme.corners() : (this.shape.is(1) ? Theme.corner() : this.shape.value - 1);
            if (this.soft.value) {
               var1.glow(var2 + 1.0F, var3 + 1.0F, var4 - 2.0F, var5 - 2.0F, var7, 7.0F, Draw.fade(1879048192, var6));
            }

            var1.form(var2, var3, var4, var5, var7, var8, var9);
            if (this.gold.value) {
               var1.border(var2 + 0.6F, var3 + 0.6F, var4 - 1.2F, var5 - 1.2F, var7, 0.8F, Draw.fade(Theme.on(), 0.62F), var9);
            }
         }
      }

      protected void txt(Draw var1, String var2, float var3, float var4, Draw.Font var5, int var6, float var7) {
         if (this.bg.value && !this.shade.value) {
            var1.text(var2, var3, var4, var5, var6, var7);
         } else {
            var1.shadow(var2, var3, var4, var5, var6, var7);
         }
      }

      protected boolean right() {
         return this.px.get() > 50.0;
      }

      protected void table(Draw var1, List<String[]> var2) {
         float var3 = 0.0F;
         float var4 = 0.0F;

         for (String[] var6 : var2) {
            var3 = Math.max(var3, var1.width(var6[0], Hud.B));
            var4 = Math.max(var4, var1.width(var6[1], Hud.F));
         }

         this.panel(var1, var3 + var4 + 26.0F, var2.size() * 13 + 8);

         for (int var7 = 0; var7 < var2.size(); var7++) {
            this.txt(var1, ((String[])var2.get(var7))[0], this.x + 9.0F, this.y + 10.5F + var7 * 13, Hud.B, this.soft(), 0.0F);
            this.txt(var1, ((String[])var2.get(var7))[1], this.x + var3 + 17.0F, this.y + 10.5F + var7 * 13, Hud.F, this.ink(), 0.0F);
         }
      }

      protected static String[] row(String var0, String var1) {
         return new String[]{Lang.t(var0), var1};
      }
   }

   public static class FightLog extends Hud.Element {
      private final Setting.Num lines = this.num("Zeilen", 6.0, 1.0, 20.0, 1.0, "");
      private final Setting.Num seconds = this.num("Anzeigen für", 10.0, 1.0, 60.0, 1.0, "Sekunden");
      private final Setting.Bool heal = this.bool("Auch Heilung", false);

      public FightLog() {
         super("Kampf-Protokoll", "Die letzten Treffer: wie viel Schaden du gemacht und bekommen hast.", 99.2, 80.0, false, false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList var3 = new ArrayList();
         long var4 = System.currentTimeMillis();

         for (int var6 = Stats.LOG.size() - 1; var6 >= 0 && var3.size() < this.lines.i(); var6--) {
            Stats.Event var7 = Stats.LOG.get(var6);
            if (var4 - var7.time() < this.seconds.get() * 1000.0 && (this.heal.value || var7.amount() < 0.0F)) {
               var3.add(var7);
            }
         }

         if (var3.isEmpty() && var2) {
            var3.add(new Stats.Event(var4, -7.5F, false, "Alex"));
            var3.add(new Stats.Event(var4, -3.0F, true, ""));
         }

         this.w = 110.0F;
         this.h = 20.0F;
         if (var3.isEmpty()) {
            this.idle = true;
         } else {
            this.panel(var1, 126.0F, var3.size() * 13 + 8);

            for (int var9 = 0; var9 < var3.size(); var9++) {
               Stats.Event var10 = (Stats.Event)var3.get(var9);
               float var8 = this.y + 10.5F + var9 * 13;
               this.txt(var1, var1.clip(var10.me() ? Lang.t("Ich") : var10.who(), 72.0F, Hud.B), this.x + 9.0F, var8, Hud.B, this.ink(), 0.0F);
               this.txt(
                  var1,
                  (var10.amount() > 0.0F ? "+" : "") + Lang.num(var10.amount(), 1),
                  this.x + this.w - 9.0F,
                  var8,
                  Hud.F,
                  var10.amount() > 0.0F ? -6501489 : (var10.me() ? -685462 : Theme.second()),
                  1.0F
               );
            }
         }
      }
   }

   public static class Graph extends Hud.Element {
      private final Setting.Mode what;
      private final Setting.Num width;
      private final Setting.Num height;
      private final float[] v = new float[120];
      private int n;
      private long last;

      public Graph() {
         super("Verlauf", "Kurve von FPS, Ping, TPS oder Tempo.", 0.8, 70.0, false);
         this.what = this.mode("Was", 0, "FPS", "Ping", "TPS", "Tempo");
         this.width = this.num("Breite", 130.0, 60.0, 400.0, 5.0, "");
         this.height = this.num("Höhe", 46.0, 24.0, 160.0, 2.0, "");
      }

      private float value() {
         return switch (this.what.value) {
            case 0 -> mc.getFps();
            case 1 -> Hud.ping();
            case 2 -> (float)Hud.Info.tps;
            default -> mc.player == null ? 0.0F : (float)Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20.0F;
         };
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         long var3 = System.currentTimeMillis();
         if (var3 - this.last > 100L) {
            this.last = var3;
            this.v[this.n++ % this.v.length] = this.value();
         }

         this.panel(var1, this.width.f(), this.height.f());
         float var5 = 1.0F;

         for (float var9 : this.v) {
            var5 = Math.max(var5, var9);
         }

         this.txt(var1, this.what.text(), this.x + 8.0F, this.y + 9.0F, Hud.S, this.soft(), 0.0F);
         this.txt(var1, Lang.num(this.value(), this.what.value < 2 ? 0 : 1), this.x + this.w - 8.0F, this.y + 9.0F, Hud.F, this.ink(), 1.0F);
         float var16 = 0.0F;
         float var17 = 0.0F;
         float var18 = this.x + 8.0F;
         float var19 = this.w - 16.0F;
         float var10 = this.y + this.h - 7.0F;
         float var11 = this.h - 23.0F;

         for (int var12 = 0; var12 < this.v.length; var12++) {
            float var13 = this.v[(this.n + var12) % this.v.length];
            float var14 = var18 + var19 * var12 / (this.v.length - 1);
            float var15 = var10 - var11 * var13 / var5;
            if (var12 > 0) {
               var1.quad(
                  var16,
                  var17,
                  Draw.fade(Theme.on(), 0.3F),
                  var14,
                  var15,
                  Draw.fade(Theme.on(), 0.3F),
                  var14,
                  var10,
                  Draw.fade(Theme.on(), 0.0F),
                  var16,
                  var10,
                  Draw.fade(Theme.on(), 0.0F)
               );
               var1.line(var16, var17, var14, var15, 1.1F, Theme.on());
            }

            var16 = var14;
            var17 = var15;
         }

         var1.pearl(var16, var17, 2.2F, Theme.on());
      }
   }

   public static class Info extends Hud.Element {
      public static long lastTime;
      public static double tps = 20.0;
      private final Setting.Bool coords = this.bool("Koordinaten", true);
      private final Setting.Bool nether;
      private final Setting.Bool ping;
      private final Setting.Bool tpsOn;
      private final Setting.Bool speed;
      private final Setting.Bool dir;
      private final Setting.Bool biome;
      private final Setting.Bool light;
      private final Setting.Bool fps;
      private final Setting.Bool day;
      private final Setting.Bool chunk;
      private final Setting.Bool view;
      private final Setting.Bool server;
      private final Setting.Num digits = this.num("Nachkommastellen", 0.0, 0.0, 3.0, 1.0, "").when(() -> this.coords.value);

      public Info() {
         super("Infos", "Koordinaten, Ping, TPS, Tempo und mehr.", 99.2, 98.6, true);
         this.nether = this.bool("Nether-Koordinaten", true);
         this.chunk = this.bool("Chunk", false);
         this.dir = this.bool("Richtung", true);
         this.view = this.bool("Blickwinkel", false);
         this.biome = this.bool("Biom", false);
         this.light = this.bool("Licht am Boden", false);
         this.day = this.bool("Minecraft-Tag und Uhrzeit", false);
         this.fps = this.bool("FPS", false);
         this.ping = this.bool("Ping", true);
         this.tpsOn = this.bool("Server-TPS", true);
         this.speed = this.bool("Tempo", true);
         this.server = this.bool("Server, Software und Version", true)
            .tip("Adresse, Server-Software (zum Beispiel Paper, Spigot, Fabric) und die Minecraft-Version des Servers");
      }

      public static void timePacket() {
         long var0 = System.nanoTime();
         if (lastTime != 0L) {
            double var2 = 20.0 / Math.max(0.05, (var0 - lastTime) / 1.0E9);
            tps = tps * 0.7 + Math.min(20.0, var2) * 0.3;
         }

         lastTime = var0;
      }

      private String n(double var1) {
         return this.digits.i() == 0 ? String.valueOf((long)Math.floor(var1)) : Lang.num(var1, this.digits.i());
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList var3 = new ArrayList();
         LocalPlayer var4 = mc.player;
         if (var4 == null) {
            var3.add(new String[]{"XYZ", "128  64  -256"});
            var3.add(new String[]{"Ping", "24 ms"});
         } else {
            if (this.coords.value) {
               var3.add(new String[]{"XYZ", this.n(var4.getX()) + "  " + this.n(var4.getY()) + "  " + this.n(var4.getZ())});
            }

            boolean var5 = mc.level.dimension() == Level.NETHER;
            if (this.nether.value && (var5 || mc.level.dimension() == Level.OVERWORLD)) {
               double var6 = var5 ? 8.0 : 0.125;
               var3.add(row(var5 ? "Oberwelt" : "Nether", (int)(var4.getX() * var6) + "  " + (int)(var4.getZ() * var6)));
            }

            if (this.chunk.value) {
               var3.add(row("Chunk", var4.chunkPosition().x() + "  " + var4.chunkPosition().z()));
            }

            if (this.dir.value) {
               var3.add(row("Richtung", Lang.t(switch (Direction.fromYRot(var4.getYRot())) {
                  case NORTH -> "Norden (-Z)";
                  case SOUTH -> "Süden (+Z)";
                  case EAST -> "Osten (+X)";
                  default -> "Westen (-X)";
               })));
            }

            if (this.view.value) {
               var3.add(row("Blickwinkel", Lang.num(Mth.wrapDegrees(var4.getYRot()), 1) + "  " + Lang.num(var4.getXRot(), 1)));
            }

            if (this.biome.value) {
               var3.add(
                  row(
                     "Biom",
                     mc.level
                        .getBiome(var4.blockPosition())
                        .unwrapKey()
                        .map(var0 -> I18n.get("biome." + var0.identifier().getNamespace() + "." + var0.identifier().getPath()))
                        .orElse("?")
                  )
               );
            }

            if (this.light.value) {
               var3.add(
                  row(
                     "Licht",
                     mc.level.getBrightness(LightLayer.BLOCK, var4.blockPosition()) + " / " + mc.level.getBrightness(LightLayer.SKY, var4.blockPosition())
                  )
               );
            }

            if (this.day.value) {
               long var10 = Day.time();
               var3.add(row("Tag", var10 / 24000L + "  " + String.format("%02d:%02d", (var10 / 1000L + 6L) % 24L, var10 % 1000L * 60L / 1000L)));
            }

            if (this.speed.value) {
               var3.add(row("Tempo", Lang.num(Math.hypot(var4.getX() - var4.xo, var4.getZ() - var4.zo) * 20.0, 1) + " " + Lang.t("Blöcke/s")));
            }

            if (this.fps.value) {
               var3.add(new String[]{"FPS", String.valueOf(mc.getFps())});
            }

            if (this.ping.value && mc.getConnection() != null && mc.getConnection().getPlayerInfo(var4.getUUID()) != null) {
               var3.add(new String[]{"Ping", Hud.ping() + " ms"});
            }

            if (this.tpsOn.value) {
               var3.add(new String[]{"TPS", Lang.num(tps, 1)});
            }

            if (this.server.value) {
               ServerData var11 = mc.getCurrentServer();
               boolean var7 = mc.hasSingleplayerServer();
               var3.add(row("Server", var7 ? Lang.t("Einzelspieler") : (var11 == null ? "?" : var11.ip)));
               String var8 = mc.getConnection() == null ? null : mc.getConnection().serverBrand();
               if (var8 != null && !var8.isBlank()) {
                  var3.add(row("Software", var8.length() > 40 ? var8.substring(0, 40) : var8));
               }

               String var9 = var7 ? SharedConstants.getCurrentVersion().name() : (var11 != null && var11.version != null ? var11.version.getString() : "");
               if (!var7 && var11 != null && var11.protocol > 0 && var11.protocol != SharedConstants.getProtocolVersion()) {
                  var9 = var9 + " (" + Lang.t("andere Version als deine") + ")";
               }

               if (!var9.isBlank()) {
                  var3.add(row("Version", var9));
               }
            }
         }

         if (var3.isEmpty()) {
            var3.add(new String[]{"", ""});
         }

         this.table(var1, var3);
      }
   }

   public static class InvScanner extends Hud.Element {
      private final Setting.Num seconds;
      private final Setting.Num max;
      private final Setting.Num range = this.num("Reichweite", 32.0, 4.0, 128.0, 4.0, "Blöcke");
      private final Setting.Bool enchants;
      private final Setting.Bool ago;
      private final Setting.Bool used;
      private final Setting.Bool armor;
      private final Setting.Bool blast;
      private final Setting.Bool always = this.bool("Immer den nächsten Spieler zeigen", true);
      private final Setting.Bool pops;
      private final Setting.Bool drawn = this.bool("Nur wenn der Spieler gerade gerendert wird", true);
      private Player target;
      private long seen;

      public InvScanner() {
         super("Inv erkennen", "Merkt sich, welche Items dein Gegner schon gezeigt, benutzt oder angehabt hat.", 99.2, 36.0, false, false);
         this.armor = this.bool("Rüstung mit Haltbarkeit", true);
         this.enchants = this.bool("Verzauberungen der Waffe", true);
         this.blast = this.bool("Explosionsschutz melden", true);
         this.pops = this.bool("Verbrauchte Totems", true);
         this.used = this.bool("Wie viel er verbraucht hat", true);
         this.ago = this.bool("Wann zuletzt gesehen", true);
         this.seconds = this.num("Vergessen nach", 0.0, 0.0, 600.0, 10.0, "Sekunden").zero("Nie");
         this.max = this.num("Höchstens", 14.0, 2.0, 36.0, 1.0, "Items");
         this.action("Gemerkte Items", "Löschen", Seen::clear);
      }

      @Override
      public void onTick() {
         Player var1 = Hud.current() instanceof Player var2 && var2 != mc.player ? var2 : null;
         if (var1 == null && this.always.value) {
            double var6 = this.range.get();

            for (Player var5 : mc.level.players()) {
               if (var5 != mc.player && !var5.isSpectator() && var5.distanceTo(mc.player) < var6 && (!this.drawn.value || Seen.visible(var5))) {
                  var6 = var5.distanceTo(mc.player);
                  var1 = var5;
               }
            }
         }

         if (var1 != null && this.drawn.value && !Seen.visible(var1)) {
            var1 = null;
         }

         if (var1 != null) {
            this.target = var1;
            this.seen = System.currentTimeMillis();
         } else if (this.drawn.value) {
            this.target = null;
         } else if (System.currentTimeMillis() - this.seen > 4000L) {
            this.target = null;
         }
      }

      @Override
      public void onDisable() {
         this.target = null;
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         Player var3 = this.target == null && var2 ? mc.player : this.target;
         this.w = 150.0F;
         this.h = 40.0F;
         if (var3 == null) {
            this.idle = true;
         } else {
            List var4 = Seen.of(var3, this.seconds.get());
            if (var4.size() > this.max.i()) {
               var4 = var4.subList(0, this.max.i());
            }

            ArrayList var5 = new ArrayList();
            ItemStack var6 = var3.getMainHandItem();
            if (this.enchants.value) {
               for (Entry var8 : var6.getEnchantments().entrySet()) {
                  if (var5.size() < 4) {
                     var5.add(Enchantment.getFullname((Holder<Enchantment>)var8.getKey(), var8.getIntValue()).getString());
                  }
               }
            }

            int var21 = (var4.size() + 6) / 7;
            float var22 = 22.0F;
            float var9 = var22 + (this.armor.value ? 26 : 0);
            this.panel(var1, 150.0F, var9 + var21 * 25 + var5.size() * 10 + (var21 > 0 ? 4 : 2) + 4.0F);
            this.txt(
               var1,
               var1.clip(var3.getName().getString(), 92.0F, Hud.N),
               this.x + 9.0F,
               this.y + 11.5F,
               Hud.N,
               Targets.friend(var3) ? -6501489 : Theme.head(),
               0.0F
            );
            int var10 = this.pops.value ? methodclient.util.Tally.of(var3).total : 0;
            if (var10 > 0) {
               this.txt(var1, "-" + var10 + " Totem" + (var10 == 1 ? "" : "s"), this.x + this.w - 9.0F, this.y + 11.5F, Hud.S, -998308, 1.0F);
            } else if (this.blast.value) {
               this.txt(
                  var1,
                  Lang.t(Targets.blast(var3) ? "Explosionsschutz" : "Kein Expl.-Schutz"),
                  this.x + this.w - 9.0F,
                  this.y + 11.5F,
                  Hud.S,
                  Targets.blast(var3) ? -685462 : -6501489,
                  1.0F
               );
            }

            if (this.armor.value) {
               EquipmentSlot[] var11 = new EquipmentSlot[]{
                  EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
               };

               for (int var12 = 0; var12 < 6; var12++) {
                  ItemStack var13 = var3.getItemBySlot(var11[var12]);
                  float var14 = this.x + 8.0F + var12 * 22.6F;
                  if (var13.isEmpty()) {
                     var1.ring(var14 + 8.0F, this.y + var22 + 8.0F, 2.0F, 0.8F, Theme.line());
                  } else {
                     var1.item(var13, var14, this.y + var22, 15.0F, var12 > 3 && var13.getCount() > 1);
                     if (var13.isDamageableItem()) {
                        float var15 = (float)Inv.durability(var13);
                        var1.rect(var14 + 1.0F, this.y + var22 + 17.0F, 14.0F, 1.5F, -1610612736);
                        var1.rect(var14 + 1.0F, this.y + var22 + 17.0F, 14.0F * var15, 1.5F, Render.healthColor(var15));
                     }
                  }
               }
            }

            for (int var23 = 0; var23 < var5.size(); var23++) {
               this.txt(var1, (String)var5.get(var23), this.x + 9.0F, this.y + var9 + 4.0F + var23 * 10, Hud.S, this.soft(), 0.0F);
            }

            float var24 = this.y + var9 + var5.size() * 10 + 2.0F;
            long var25 = System.currentTimeMillis();

            for (int var26 = 0; var26 < var4.size(); var26++) {
               Seen.Entry var27 = (Seen.Entry)var4.get(var26);
               float var16 = this.x + 8.0F + var26 % 7 * 19.6F;
               float var17 = var24 + var26 / 7 * 25;
               var1.item(var27.stack, var16, var17, 14.0F, true);
               long var18 = (var25 - var27.time) / 1000L;
               String var20 = this.used.value && var27.used > 0
                  ? "-" + var27.used
                  : (this.ago.value && var18 > 1L ? (var18 < 60L ? var18 + "s" : var18 / 60L + "m") : "");
               this.txt(var1, var20, var16 + 7.5F, var17 + 19.0F, Hud.S, var27.used > 0 && this.used.value ? -998308 : this.soft(), 0.5F);
            }
         }
      }
   }

   public static class InventoryHud extends Hud.Element {
      private final Setting.Bool hotbar = this.bool("Auch die Hotbar", false);
      private final Setting.Bool lines;
      private final Setting.Bool craft = this.bool("Freie Plätze zählen", true);

      public InventoryHud() {
         super("Inventar", "Zeigt dein Inventar, ohne es zu öffnen.", 99.2, 98.6, false);
         this.lines = this.bool("Felder zeichnen", true);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         int var3 = this.hotbar.value ? 4 : 3;
         int var4 = 0;
         float var5 = this.craft.value ? 15.0F : 6.0F;
         this.panel(var1, 164.0F, var3 * 17 + var5 + 6.0F);

         for (int var6 = 0; var6 < var3 * 9; var6++) {
            int var7 = var6 < 27 ? var6 + 9 : var6 - 27;
            float var8 = this.x + 6.0F + var6 % 9 * 17;
            float var9 = this.y + var5 + var6 / 9 * 17 + (var6 >= 27 ? 2 : 0);
            if (this.lines.value) {
               var1.border(var8, var9, 16.0F, 16.0F, 2.0F, 0.6F, Draw.fade(Theme.line(), 0.8F));
            }

            ItemStack var10 = mc.player == null ? ItemStack.EMPTY : Inv.get(var7);
            if (var10.isEmpty()) {
               var4++;
            } else {
               var1.item(var10, var8 + 0.8F, var9 + 0.8F, 14.4F, true);
            }
         }

         if (this.craft.value) {
            this.txt(var1, Lang.f("%s Plätze frei", var4), this.x + this.w / 2.0F, this.y + 8.0F, Hud.S, var4 < 3 ? -685462 : this.soft(), 0.5F);
         }
      }
   }

   public static class ItemCounter extends Hud.Element {
      private final Setting.Listing items = this.list(
         "Items",
         Setting.Kind.ITEM,
         "minecraft:totem_of_undying",
         "minecraft:end_crystal",
         "minecraft:obsidian",
         "minecraft:enchanted_golden_apple",
         "minecraft:golden_apple",
         "minecraft:experience_bottle"
      );
      private final Setting.Bool zero;
      private final Setting.Mode way = this.mode("Anordnung", 0, "Nebeneinander", "Untereinander", "Große Kacheln");
      private final Setting.Num few;

      public ItemCounter() {
         super("Item-Zähler", "Zählt Totems, Crystals und andere Items im Inventar.", 11.0, 98.6, false);
         this.zero = this.bool("Auch bei 0 anzeigen", true);
         this.few = this.num("Rot ab", 1.0, 0.0, 64.0, 1.0, "Stück");
      }

      /** Für jedes Item eine eigene Kachel, großes Bild und darunter die Zahl. */
      private void tiles(Draw d, List<Item> what, List<Integer> many) {
         float left = this.x;

         for (int i = 0; i < what.size(); i++) {
            this.x = left + i * 45.0F;
            this.panel(d, 40.0F, 48.0F);
            d.item(new ItemStack((ItemLike)what.get(i)), this.x + 9.0F, this.y + 7.0F, 22.0F);
            this.txt(d, String.valueOf(many.get(i)), this.x + 20.0F, this.y + 38.0F, Hud.N, many.get(i) <= this.few.get() ? -685462 : this.ink(), 0.5F);
         }

         this.x = left;
         this.w = Math.max(40.0F, what.size() * 45.0F - 5.0F);
         this.h = 48.0F;
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList var3 = new ArrayList();
         ArrayList var4 = new ArrayList();

         for (String var6 : this.items.ids) {
            Identifier var7 = Identifier.tryParse(var6);
            if (var7 != null) {
               Item var8 = BuiltInRegistries.ITEM.getValue(var7);
               int var9 = mc.player == null ? 5 : Inv.count(var8);
               if (var8 != Items.AIR && (var9 > 0 || this.zero.value)) {
                  var3.add(var8);
                  var4.add(var9);
               }
            }
         }

         boolean var10 = this.way.is(1);
         if (this.way.is(2)) {
            this.tiles(var1, var3, var4);
            return;
         }

         if (var10) {
            this.panel(var1, 48.0F, Math.max(1, var3.size()) * 18 + 8);
         } else {
            this.panel(var1, Math.max(1, var3.size()) * 24 + 8, 33.0F);
         }

         for (int var11 = 0; var11 < var3.size(); var11++) {
            float var12 = var10 ? this.x + 14.0F : this.x + 16.0F + var11 * 24;
            float var13 = var10 ? this.y + 13.0F + var11 * 18 : this.y + 12.0F;
            var1.item(new ItemStack((ItemLike)var3.get(var11)), var12 - 7.5F, var13 - 7.5F, 15.0F);
            this.txt(
               var1,
               String.valueOf(var4.get(var11)),
               var10 ? var12 + 12.0F : var12,
               var10 ? var13 : this.y + 25.5F,
               Hud.F,
               ((Integer)var4.get(var11)).intValue() <= this.few.get() ? -685462 : this.ink(),
               var10 ? 0.0F : 0.5F
            );
         }
      }
   }

   public static class ItemInfo extends Hud.Element {
      private final Setting.Bool enchants;
      private final Setting.Bool durability = this.bool("Haltbarkeit", true);
      private final Setting.Bool count;

      public ItemInfo() {
         super("Item-Info", "Name, Haltbarkeit und Verzauberungen von dem Item in deiner Hand.", 50.0, 84.0, false);
         this.enchants = this.bool("Verzauberungen", true);
         this.count = this.bool("Anzahl im ganzen Inventar", true);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ItemStack var3 = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
         if (var3.isEmpty() && var2) {
            var3 = new ItemStack(Items.NETHERITE_SWORD);
         }

         this.w = 120.0F;
         this.h = 22.0F;
         if (var3.isEmpty()) {
            this.idle = true;
         } else {
            ArrayList<String> var4 = new ArrayList<>();
            if (this.durability.value && var3.isDamageableItem()) {
               var4.add(var3.getMaxDamage() - var3.getDamageValue() + " / " + var3.getMaxDamage());
            }

            if (this.count.value && var3.getMaxStackSize() > 1 && mc.player != null) {
               var4.add(Lang.f("%s im Inventar", Inv.count(var3.getItem())));
            }

            if (this.enchants.value) {
               for (Entry var6 : var3.getEnchantments().entrySet()) {
                  var4.add(Enchantment.getFullname((Holder<Enchantment>)var6.getKey(), var6.getIntValue()).getString());
               }
            }

            float var8 = var1.width(var3.getHoverName().getString(), Hud.N);

            for (String var7 : var4) {
               var8 = Math.max(var8, var1.width(var7, Hud.S));
            }

            this.panel(var1, var8 + 40.0F, Math.max(24, 18 + var4.size() * 10 + 4));
            var1.item(var3, this.x + 8.0F, this.y + 4.0F, 16.0F);
            this.txt(var1, var3.getHoverName().getString(), this.x + 30.0F, this.y + 11.5F, Hud.N, Theme.head(), 0.0F);

            for (int var10 = 0; var10 < var4.size(); var10++) {
               this.txt(var1, (String)var4.get(var10), this.x + 30.0F, this.y + 22.5F + var10 * 10, Hud.S, this.soft(), 0.0F);
            }
         }
      }
   }

   public static class Keystrokes extends Hud.Element {
      private final Setting.Bool mouse;
      private final Setting.Bool space;
      private final Setting.Bool sneak;
      private final Setting.Bool cps;
      private final Setting.Num key;
      private final Setting.Num gap;
      private final Setting.Color on;
      private final float[] anim = new float[9];

      public Keystrokes() {
         super("Tasten", "Zeigt gedrückte Tasten (gut für Videos).", 0.8, 55.0, false);
         this.mouse = this.bool("Maustasten", true);
         this.cps = this.bool("Klicks pro Sekunde auf den Maustasten", true).when(() -> this.mouse.value);
         this.space = this.bool("Leertaste", true);
         this.sneak = this.bool("Schleichen und Sprinten", false);
         this.key = this.num("Tasten-Größe", 21.0, 12.0, 40.0, 1.0, "");
         this.gap = this.num("Abstand", 2.5, 0.0, 10.0, 0.5, "");
         this.on = this.color("Farbe beim Drücken", -1855413);
      }

      private void key(Draw var1, int var2, KeyMapping var3, String var4, String var5, float var6, float var7, float var8, float var9) {
         this.anim[var2] = this.anim[var2] + ((var3.isDown() ? 1 : 0) - this.anim[var2]) * 0.3F;
         this.plate(var1, var6, var7, var8, var9);
         if (this.anim[var2] > 0.02F) {
            var1.round(var6, var7, var8, var9, 5.0F, Draw.fade(this.on.get() | 0xFF000000, 0.88F * this.anim[var2]));
         }

         int var10 = Draw.mix(this.ink(), Theme.ink(), this.anim[var2]);
         if (var4.equals("—")) {
            var1.line(var6 + var8 * 0.3F, var7 + var9 / 2.0F, var6 + var8 * 0.7F, var7 + var9 / 2.0F, 1.6F, var10);
         } else {
            this.txt(var1, var4, var6 + var8 / 2.0F, var7 + var9 / 2.0F - (var5.isEmpty() ? 0.0F : 3.5F), Hud.F, var10, 0.5F);
         }

         if (!var5.isEmpty()) {
            this.txt(var1, var5, var6 + var8 / 2.0F, var7 + var9 / 2.0F + 5.0F, Hud.S, Draw.fade(var10, 0.8F), 0.5F);
         }
      }

      private static String n(KeyMapping var0) {
         String var1 = var0.getTranslatedKeyMessage().getString();
         return var1.length() > 3 ? var1.substring(0, 3) : var1.toUpperCase();
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         Options var3 = mc.options;
         float var4 = this.key.f();
         float var5 = this.gap.f();
         this.w = var4 * 3.0F + var5 * 2.0F;
         this.key(var1, 0, var3.keyUp, n(var3.keyUp), "", this.x + var4 + var5, this.y, var4, var4);
         this.key(var1, 1, var3.keyLeft, n(var3.keyLeft), "", this.x, this.y + var4 + var5, var4, var4);
         this.key(var1, 2, var3.keyDown, n(var3.keyDown), "", this.x + var4 + var5, this.y + var4 + var5, var4, var4);
         this.key(var1, 3, var3.keyRight, n(var3.keyRight), "", this.x + (var4 + var5) * 2.0F, this.y + var4 + var5, var4, var4);
         float var6 = this.y + (var4 + var5) * 2.0F;
         if (this.mouse.value) {
            this.key(var1, 4, var3.keyAttack, Lang.t("LMT"), this.cps.value ? Stats.cps(0) + " CPS" : "", this.x, var6, (this.w - var5) / 2.0F, var4);
            this.key(
               var1,
               5,
               var3.keyUse,
               Lang.t("RMT"),
               this.cps.value ? Stats.cps(1) + " CPS" : "",
               this.x + (this.w + var5) / 2.0F,
               var6,
               (this.w - var5) / 2.0F,
               var4
            );
            var6 += var4 + var5;
         }

         if (this.space.value) {
            this.key(var1, 6, var3.keyJump, "—", "", this.x, var6, this.w, var4 * 0.62F);
            var6 += var4 * 0.62F + var5;
         }

         if (this.sneak.value) {
            this.key(var1, 7, var3.keyShift, n(var3.keyShift), "", this.x, var6, (this.w - var5) / 2.0F, var4 * 0.8F);
            this.key(var1, 8, var3.keySprint, n(var3.keySprint), "", this.x + (this.w + var5) / 2.0F, var6, (this.w - var5) / 2.0F, var4 * 0.8F);
            var6 += var4 * 0.8F + var5;
         }

         this.h = var6 - this.y - var5;
      }
   }

   public static class ModuleList extends Hud.Element {
      private final Setting.Bool info;
      private final Setting.Bool bar;
      private final Setting.Bool hideHud;
      private final Setting.Bool keys;
      private final Setting.Bool hideHarmless;
      private final Setting.Mode color;
      private final Setting.Mode sort = this.mode("Reihenfolge", 0, "Nach Länge", "Nach Name", "Nach Kategorie");
      private final Setting.Color own;
      private final Setting.Num gap;
      private final Setting.Num speed;
      private final Setting.Listing hidden;
      private long last;
      // Eine Farbe je Kategorie, in ihrer Reihenfolge
      private static final int[] CAT = new int[]{
         0xFFF2786A, 0xFFF3A65A, 0xFFE9C46A, 0xFF7CC6C0, 0xFF93C47D, 0xFFD99AC5, 0xFFC7A27C, 0xFFF1E9DF, 0xFF8FB3E0, 0xFFCDBFB0, 0xFFA99F95, 0xFFF9C4A4
      };
      private static final int[] SAND = new int[]{
         -892868, -2512912, -998308, -10499656, -6501489, -1534582, -1458590, -528675, -8407351, -2569556, -4215152, -927325
      };
      private static final int[] NEON = new int[]{
         0xFFFF7AA8, 0xFFB47CFF, 0xFFFFB070, 0xFF5CD6FF, 0xFF7CF0C8, 0xFFFF8CF0, 0xFF6F9BFF, 0xFFEAF2FF, 0xFF8FB4FF, 0xFFB9C8F2, 0xFF9A8CFF, 0xFFE0C6FF
      };

      public ModuleList() {
         super("Modul-Liste", "Liste aller eingeschalteten Module.", 99.2, 1.4, true);
         this.info = this.bool("Zusatz-Infos", true);
         this.keys = this.bool("Tasten anzeigen", false);
         this.bar = this.bool("Farbstreifen am Rand", true);
         this.hideHud = this.bool("HUD-Module weglassen", true);
         this.hideHarmless = this.bool("Nur Cheat-Module", false);
         this.color = this.mode("Farbe", 0, "Wandernder Verlauf", "Textfarbe", "Eigene Farbe", "Nach Kategorie");
         this.own = this.color("Eigene Farbe", -927325).when(() -> this.color.is(2));
         this.gap = this.num("Zeilenhöhe", 14.0, 10.0, 24.0, 0.5, "");
         this.speed = this.num("Animations-Tempo", 12.0, 2.0, 40.0, 1.0, "");
         this.hidden = this.list("Diese Module nie zeigen (Namen)", Setting.Kind.TEXT);
      }

      private String text(Module var1) {
         return var1.title() + (this.keys.value && !var1.key.none() ? " [" + var1.key.text() + "]" : "");
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         long var3 = System.nanoTime();
         float var5 = Math.min(0.1F, (float)(var3 - this.last) / 1.0E9F);
         this.last = var3;
         ArrayList<Module> var6 = new ArrayList<>();

         for (Module var8 : Modules.ALL) {
            boolean var9 = var8.enabled()
               && var8.rules.inList.value
               && var8.category != Category.CLIENT
               && (!this.hideHud.value || var8.category != Category.HUD)
               && var8.allowed()
               && (!this.hideHarmless.value || !var8.harmless)
               && (this.hidden.ids.size() <= 0 || !this.hidden.has(var8.name.toLowerCase()) && !this.hidden.has(var8.title().toLowerCase()));
            var8.listAnim = var8.listAnim + ((var9 ? 1 : 0) - var8.listAnim) * (1.0F - (float)Math.exp(-var5 * this.speed.get()));
            if (var8.listAnim > 0.02F) {
               var6.add(var8);
            }
         }

         if (this.sort.is(0)) {
            java.util.IdentityHashMap<Module, Float> long1 = new java.util.IdentityHashMap<>();
            var6.forEach(m -> long1.put(m, this.len(var1, m)));
            var6.sort((a, b) -> Float.compare(long1.get(b), long1.get(a)));
         } else if (this.sort.is(1)) {
            var6.sort((var0, var1x) -> var0.title().compareToIgnoreCase(var1x.title()));
         }

         float var20 = this.y;
         float var21 = 44.0F;
         float var22 = this.gap.f();
         boolean var10 = this.right();

         for (int var11 = 0; var11 < var6.size(); var11++) {
            Module var12 = (Module)var6.get(var11);
            float var13 = var12.listAnim;
            float var14 = this.len(var1, var12);
            float var15 = var14 + 13.0F;
            var21 = Math.max(var21, var15);
            float var16 = var10 ? this.x + this.w - var15 * var13 : this.x - var15 * (1.0F - var13);
            float var17 = var22 * var13;

            int var18 = switch (this.color.value) {
               case 0 -> Theme.wave(-var11 * 0.06F);
               case 1 -> this.ink();
               case 2 -> this.own.get();
               default -> Theme.pick(CAT, NEON, SAND)[var12.category.ordinal() % CAT.length];
            };
            if (!var12.allowed()) {
               var18 = Theme.dim();
            } else if (!var12.active()) {
               var18 = Draw.mix(var18, Theme.dim(), 0.55F);
            }

            if (this.bg.value) {
               var1.gradH(
                  var16, var20, var15, var17, Draw.fade(Theme.deep(), (var10 ? 0.35F : 0.8F) * var13), Draw.fade(Theme.deep(), (var10 ? 0.8F : 0.35F) * var13)
               );
            }

            if (this.bar.value) {
               var1.rect(var10 ? var16 + var15 - 1.4F : var16, var20, 1.4F, var17, Draw.fade(var18, var13));
            }

            float var19 = var16 + 6.0F;
            this.txt(var1, this.text(var12), var19, var20 + var17 / 2.0F, Hud.B, Draw.fade(var18, var13), 0.0F);
            if (this.info.value && !var12.info().isEmpty()) {
               this.txt(
                  var1, var12.info(), var19 + var1.width(this.text(var12), Hud.B) + 4.0F, var20 + var17 / 2.0F, Hud.B, Draw.fade(this.soft(), var13), 0.0F
               );
            }

            var20 += var17;
         }

         this.w = var21;
         this.h = Math.max(14.0F, var20 - this.y);
      }

      private float len(Draw var1, Module var2) {
         return var1.width(this.text(var2), Hud.B) + (this.info.value && !var2.info().isEmpty() ? 4.0F + var1.width(var2.info(), Hud.B) : 0.0F);
      }

      @Override
      public void render(Draw var1, boolean var2) {
         float var3 = this.h;
         this.h = 14.0F;
         super.render(var1, var2);
         if (this.h == 14.0F) {
            this.h = var3;
         }
      }
   }

   public static class NearPlayers extends Hud.Element {
      private final Setting.Num max;
      private final Setting.Num range = this.num("Reichweite", 128.0, 8.0, 512.0, 8.0, "Blöcke");
      private final Setting.Bool hp;
      private final Setting.Bool dist;
      private final Setting.Bool ping;
      private final Setting.Bool armor;
      private final Setting.Bool drawn;

      public NearPlayers() {
         super("Spieler in der Nähe", "Liste der nächsten Spieler mit Leben und Entfernung.", 0.8, 32.0, false, false);
         this.max = this.num("Höchstens", 8.0, 1.0, 30.0, 1.0, "Spieler");
         this.hp = this.bool("Leben", true);
         this.dist = this.bool("Entfernung", true);
         this.ping = this.bool("Ping", false);
         this.armor = this.bool("Rüstungspunkte", false);
         this.drawn = this.bool("Nur wenn der Spieler gerade gerendert wird", false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList<Player> var3 = new ArrayList<>();
         if (mc.player != null) {
            for (Player var5 : mc.level.players()) {
               if ((var5 != mc.player || var2)
                  && !var5.isSpectator()
                  && var5.distanceTo(mc.player) < this.range.get()
                  && (var2 || !this.drawn.value || Seen.visible(var5))) {
                  var3.add(var5);
               }
            }
         }

         var3.sort((var0, var1x) -> Float.compare(var0.distanceTo(mc.player), var1x.distanceTo(mc.player)));
         this.w = 130.0F;
         this.h = 30.0F;
         if (var3.isEmpty()) {
            this.idle = true;
         } else {
            int var10 = Math.min(var3.size(), this.max.i());
            this.panel(var1, 150.0F, 18 + var10 * 13 + 5);
            this.txt(var1, Lang.f("%s Spieler", var3.size()), this.x + 9.0F, this.y + 10.0F, Hud.N, Theme.head(), 0.0F);

            for (int var11 = 0; var11 < var10; var11++) {
               Player var6 = (Player)var3.get(var11);
               float var7 = this.y + 24.0F + var11 * 13;
               float var8 = this.x + this.w - 9.0F;
               if (this.dist.value) {
                  String var9 = Math.round(var6.distanceTo(mc.player)) + "m";
                  this.txt(var1, var9, var8, var7, Hud.B, this.soft(), 1.0F);
                  var8 -= Math.max(24.0F, var1.width(var9, Hud.B) + 5.0F);
               }

               if (this.hp.value) {
                  String var12 = Lang.num(Dmg.health(var6), 0);
                  this.txt(var1, var12, var8, var7, Hud.F, Render.healthColor(Math.min(1.0F, methodclient.util.Life.red(var6) / var6.getMaxHealth())), 1.0F);
                  var8 -= 18.0F;
               }

               if (this.armor.value) {
                  this.txt(var1, String.valueOf(var6.getArmorValue()), var8, var7, Hud.B, -10499656, 1.0F);
                  var8 -= 16.0F;
               }

               if (this.ping.value) {
                  PlayerInfo var13 = mc.getConnection().getPlayerInfo(var6.getUUID());
                  this.txt(var1, (var13 == null ? "?" : var13.getLatency()) + "ms", var8, var7, Hud.S, this.soft(), 1.0F);
                  var8 -= 28.0F;
               }

               this.txt(
                  var1,
                  var1.clip(var6.getName().getString(), var8 - this.x - 12.0F, Hud.B),
                  this.x + 9.0F,
                  var7,
                  Hud.B,
                  Targets.friend(var6) ? -6501489 : this.ink(),
                  0.0F
               );
            }
         }
      }
   }

   public static class Note extends Hud.Element {
      private final Setting.Str a = this.str("Zeile 1", "", 120);
      private final Setting.Str b = this.str("Zeile 2", "", 120);
      private final Setting.Str c = this.str("Zeile 3", "", 120);
      private final Setting.Bool big = this.bool("Große Schrift", false);

      public Note() {
         super("Notiz", "Eigener Text auf dem Bildschirm, zum Beispiel für Videos.", 50.0, 94.0, false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList<String> var3 = new ArrayList<>();

         for (Setting.Str var7 : new Setting.Str[]{this.a, this.b, this.c}) {
            if (!var7.value.isBlank()) {
               var3.add(var7.value);
            }
         }

         if (var3.isEmpty() && var2) {
            var3.add(Lang.t("Dein Text"));
         }

         this.w = 80.0F;
         this.h = 20.0F;
         if (var3.isEmpty()) {
            this.idle = true;
         } else {
            Draw.Font var9 = this.big.value ? Draw.Font.HEAD : Hud.N;
            float var10 = this.big.value ? 22.0F : 15.0F;
            float var11 = 0.0F;

            for (String var8 : var3) {
               var11 = Math.max(var11, var1.width(var8, var9));
            }

            this.panel(var1, var11 + 22.0F, var3.size() * var10 + 7.0F);

            for (int var13 = 0; var13 < var3.size(); var13++) {
               this.txt(var1, (String)var3.get(var13), this.x + this.w / 2.0F, this.y + 3.5F + var10 / 2.0F + var13 * var10, var9, Theme.head(), 0.5F);
            }
         }
      }
   }

   public static class PlayerModel extends Hud.Element {
      private final Setting.Num height;
      private final Setting.Mode who = this.mode("Wen", 0, "Mich", "Meinen Gegner");

      public PlayerModel() {
         super("Spielerfigur", "Zeigt deine Figur klein im Bild.", 0.8, 26.0, false);
         this.height = this.num("Höhe", 80.0, 30.0, 240.0, 5.0, "");
         this.bg.value = true;
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         LivingEntity var3 = this.who.is(1) ? Hud.current() : mc.player;
         if (var3 == null && var2) {
            var3 = mc.player;
         }

         this.w = this.height.f() * 0.62F;
         this.h = this.height.f();
         if (var3 == null) {
            this.idle = true;
         } else {
            this.panel(var1, this.w, this.h);
            Hud.figure(var1, var3, this.x + 3.0F, this.y + 3.0F, this.w - 6.0F, this.h - 6.0F);
         }
      }
   }

   public static class Radar extends Hud.Element {
      private final Setting.Num diameter = this.num("Durchmesser", 100.0, 50.0, 240.0, 5.0, "");
      private final Setting.Num range = this.num("Reichweite", 64.0, 16.0, 256.0, 8.0, "Blöcke");
      private final Setting.Num dot;
      private final Setting.Bool mobs;
      private final Setting.Bool names;
      private final Setting.Bool north;
      private final Setting.Bool turn = this.bool("Dreht sich mit", true);
      private final Setting.Bool rings;
      private final Setting.Color cp;
      private final Setting.Color cf;
      private final Setting.Color cm;
      private final Setting.Color ca;

      public Radar() {
         super("Radar", "Runde Mini-Karte mit Spielern in der Nähe.", 0.8, 9.0, false, false);
         this.north = this.bool("Himmelsrichtungen", true);
         this.rings = this.bool("Hilfslinien", true);
         this.mobs = this.bool("Auch Mobs", true);
         this.names = this.bool("Namen", false);
         this.dot = this.num("Punkt-Größe", 2.4, 1.0, 6.0, 0.2, "");
         this.cp = this.color("Farbe Spieler", -892868);
         this.cf = this.color("Farbe Freunde", -6501489);
         this.cm = this.color("Farbe Monster", -1458590);
         this.ca = this.color("Farbe Tiere", -4215152);
      }

      @Override
      protected int rate() {
         return 144;
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         float var3 = this.diameter.f();
         float var4 = var3 / 2.0F;
         float var5 = this.x + var4;
         float var6 = this.y + var4;
         this.w = var3;
         this.h = var3;
         if (this.bg.value) {
            var1.glow(this.x + 1.0F, this.y + 1.0F, var3 - 2.0F, var3 - 2.0F, var4, 8.0F, 1610612736);
            var1.circle(var5, var6, var4, Draw.fade(Theme.deep(), 0.82F));
         }

         var1.ring(var5, var6, var4 - 1.0F, 1.4F, Theme.on());
         var1.ring(var5, var6, var4 - 4.0F, 0.7F, Draw.fade(Theme.on(), 0.4F));
         if (this.rings.value) {
            int var7 = Draw.fade(Theme.on(), 0.18F);
            var1.ring(var5, var6, var4 * 0.5F, 0.7F, var7);
            var1.line(var5 - var4 + 5.0F, var6, var5 + var4 - 5.0F, var6, 0.7F, var7);
            var1.line(var5, var6 - var4 + 5.0F, var5, var6 + var4 - 5.0F, 0.7F, var7);
         }

         double var19 = mc.player != null && this.turn.value ? Math.toRadians(mc.player.getViewYRot(var1.partial)) : Math.PI;
         if (this.north.value) {
            String[] var9 = new String[]{"N", "O", "S", "W"};

            for (int var10 = 0; var10 < 4; var10++) {
               double var11 = var10 == 1 ? 1.0 : (var10 == 3 ? -1.0 : 0.0);
               double var13 = var10 == 0 ? -1.0 : (var10 == 2 ? 1.0 : 0.0);
               float var15 = (float)(-(var11 * Math.cos(var19) + var13 * Math.sin(var19)));
               float var16 = (float)(var11 * Math.sin(var19) - var13 * Math.cos(var19));
               var1.shadow(
                  Lang.t(var9[var10]), var5 + var15 * (var4 - 11.0F), var6 + var16 * (var4 - 11.0F), Hud.S, var10 == 0 ? -892868 : Theme.second(), 0.5F
               );
            }
         }

         if (mc.player != null) {
            Vec3 var20 = mc.player.getPosition(var1.partial);

            for (Entity var24 : mc.level.entitiesForRendering()) {
               Targets.Type var12 = Targets.type(var24);
               if (var24 != mc.player && var12 != Targets.Type.NONE && (var12 == Targets.Type.PLAYER || this.mobs.value)) {
                  Vec3 var27 = var24.getPosition(var1.partial).subtract(var20);
                  double var14 = var4 / this.range.get();
                  float var31 = (float)(-(var27.x * Math.cos(var19) + var27.z * Math.sin(var19)) * var14);
                  float var17 = (float)((var27.x * Math.sin(var19) - var27.z * Math.cos(var19)) * var14);
                  if (!(var31 * var31 + var17 * var17 > (var4 - 6.0F) * (var4 - 6.0F))) {
                     int var18 = var12 == Targets.Type.PLAYER
                        ? (Targets.friend(var24) ? this.cf.get() : this.cp.get())
                        : (var12 == Targets.Type.MONSTER ? this.cm.get() : this.ca.get());
                     var1.circle(var5 + var31, var6 + var17, var12 == Targets.Type.PLAYER ? this.dot.f() : this.dot.f() * 0.65F, var18);
                     if (this.names.value && var24 instanceof Player) {
                        var1.shadow(var24.getName().getString(), var5 + var31, var6 + var17 - 7.0F, Hud.S, var18, 0.5F);
                     }
                  }
               }
            }
         }

         float var21 = !this.turn.value && mc.player != null ? (float)Math.toRadians(mc.player.getViewYRot(var1.partial) + 180.0F) : 0.0F;
         float var23 = (float)Math.cos(var21);
         float var25 = (float)Math.sin(var21);
         float[] var26 = new float[]{0.0F, -5.0F, 3.4F, 3.6F, 0.0F, 1.8F, -3.4F, 3.6F};

         for (int var28 = 0; var28 < 8; var28 += 2) {
            float var29 = var26[var28];
            float var30 = var26[var28 + 1];
            var26[var28] = var5 + var29 * var23 - var30 * var25;
            var26[var28 + 1] = var6 + var29 * var25 + var30 * var23;
         }

         var1.poly(Theme.head(), var26);
      }
   }

   public static class Speedo extends Hud.Element {
      private final Setting.Num max;
      private final Setting.Num diameter = this.num("Durchmesser", 60.0, 30.0, 200.0, 2.0, "");
      private float cur;

      public Speedo() {
         super("Tacho", "Zeigt dein Tempo als Bogen.", 82.0, 97.0, false);
         this.max = this.num("Voll bei", 20.0, 5.0, 100.0, 1.0, "Blöcke/s");
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         float var3 = this.diameter.f();
         float var4 = var3 / 2.0F;
         float var5 = this.x + var4;
         float var6 = this.y + var4;
         double var7 = mc.player == null
            ? 0.0
            : Math.sqrt(
                  Math.pow(mc.player.getX() - mc.player.xo, 2.0)
                     + Math.pow(mc.player.getY() - mc.player.yo, 2.0)
                     + Math.pow(mc.player.getZ() - mc.player.zo, 2.0)
               )
               * 20.0;
         this.cur = this.cur + ((float)var7 - this.cur) * 0.15F;
         this.w = var3;
         this.h = var3;
         if (this.bg.value) {
            var1.circle(var5, var6, var4, Draw.fade(Theme.deep(), 0.8F));
         }

         var1.arc(var5, var6, var4 - 5.0F, 135.0F, 405.0F, 2.4F, Theme.line());
         float var9 = Math.min(1.0F, this.cur / this.max.f());
         if (var9 > 0.01F) {
            var1.arc(var5, var6, var4 - 5.0F, 135.0F, 135.0F + 270.0F * var9, 2.4F, Draw.mix(Theme.on(), -892868, Math.max(0.0F, var9 * 2.0F - 1.0F)));
         }

         double var10 = Math.toRadians(135.0F + 270.0F * var9);
         var1.pearl(var5 + (float)Math.cos(var10) * (var4 - 5.0F), var6 + (float)Math.sin(var10) * (var4 - 5.0F), 3.0F, Theme.on());
         this.txt(var1, Lang.num(this.cur, 1), var5, var6 - 1.0F, Hud.N, this.ink(), 0.5F);
         this.txt(var1, Lang.t("Blöcke/s"), var5, var6 + 9.0F, Hud.S, this.soft(), 0.5F);
      }
   }

   public static class Statistics extends Hud.Element {
      private final Setting.Bool time = this.bool("Spielzeit", true);
      private final Setting.Bool kd = this.bool("Kills und Tode", true);
      private final Setting.Bool hits = this.bool("Treffer", true);
      private final Setting.Bool crystals = this.bool("Serie", true);

      public Statistics() {
         super("Statistik", "Spielzeit, Kills, Tode und Treffer seit dem Start.", 99.2, 50.0, false);
         this.action("Statistik", "Zurücksetzen", Stats::reset);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList var3 = new ArrayList();
         long var4 = (System.currentTimeMillis() - Stats.start) / 1000L;
         if (this.time.value) {
            var3.add(
               row(
                  "Spielzeit",
                  var4 >= 3600L
                     ? var4 / 3600L + ":" + String.format("%02d:%02d", var4 / 60L % 60L, var4 % 60L)
                     : var4 / 60L + ":" + String.format("%02d", var4 % 60L)
               )
            );
         }

         if (this.kd.value) {
            var3.add(row("Kills", String.valueOf(Stats.kills)));
            var3.add(row("Tode", String.valueOf(Stats.deaths)));
         }

         if (this.crystals.value) {
            var3.add(row("Serie", String.valueOf(Stats.streak)));
         }

         if (this.hits.value) {
            var3.add(row("Treffer", String.valueOf(Stats.hits)));
         }

         if (var3.isEmpty()) {
            var3.add(new String[]{"", ""});
         }

         this.table(var1, var3);
      }
   }

   public static class TargetHud extends Hud.Element {
      private final Setting.Num keep;
      private final Setting.Num width;
      private final Setting.Bool items;
      private final Setting.Mode damage;
      private final Setting.Bool spear;
      private final Setting.Bool face;
      private final Setting.Bool dist;
      private final Setting.Bool pops;
      private final Setting.Bool players;
      private final Setting.Bool effects;
      private final Setting.Bool drawn;
      private final Setting.Mode where;
      private final Setting.Num near;
      private final Setting.Bool cDamage;
      private final Setting.Bool cHeal;
      private final Setting.Bool cFood;
      private LivingEntity target;
      private long seen;
      private float hp = 1.0F;
      private float show;

      public TargetHud() {
         super("Ziel-Anzeige", "Zeigt Leben und Ausrüstung deines Gegners.", 73.0, 61.0, false, false);
         this.words = "Target HUD Health Indicator";
         this.where = this.mode("Wo zeigen", 1, "Fester Platz", "Neben dem Spieler")
            .<Setting.Mode>main()
            .tip("Neben dem Spieler: die Anzeige klebt an ihm, solange er nah genug ist. Sonst steht sie am festen Platz. Den verschiebst du bei HUD verschieben");
         this.near = this.num("Daneben bis Abstand", 10.0, 2.0, 40.0, 1.0, "Blöcke").when(() -> this.where.is(1));
         this.width = this.num("Breite", 176.0, 130.0, 280.0, 2.0, "");
         this.face = this.bool("Figur zeigen", true);
         this.items = this.bool("Ausrüstung", true);
         this.damage = this.mode("Schaden zeigen", 3, "Aus", "Dein Schlag", "Crystal", "Schlag und Crystal")
            .tip("In Herzen, mit seiner Rüstung, Härte, Schutz und Resistenz gerechnet. Crystal: direkt vor seinen Füßen");
         this.spear = this.bool("Speer-Schaden", true)
            .<Setting>when(() -> !this.damage.is(0))
            .tip("Bester Speer aus deiner Hotbar. Bist du schnell genug für den Anlauf-Stoß, zählt dein jetziges Tempo mit");
         this.dist = this.bool("Entfernung", true);
         this.pops = this.bool("Verbrauchte Totems", true);
         this.effects = this.bool("Anzahl Trank-Effekte", false);
         this.players = this.bool("Nur Spieler", false);
         this.drawn = this.bool("Nur wenn der Spieler gerade gerendert wird", true);
         this.header("Mitzählen");
         this.cDamage = this.bool("Schaden", true);
         this.cHeal = this.bool("Heilung", true);
         this.cFood = this.bool("Gegessen", true);
         this.header("Wann");
         this.keep = this.num("Noch anzeigen für", 2.0, 0.0, 10.0, 0.5, "Sekunden");
      }

      @Override
      public void onTick() {
         LivingEntity var1 = Hud.current();
         if (var1 != null && (!this.players.value || var1 instanceof Player) && (!this.drawn.value || Seen.visible(var1))) {
            this.target = var1;
            this.seen = System.currentTimeMillis();
         }
      }

      @Override
      public void onDisable() {
         this.target = null;
      }

      @Override
      protected boolean live() {
         return this.where.is(1) && this.show > 0.02F;
      }

      /** Klebt die Anzeige rechts neben den Spieler, links wenn dort kein Platz ist. */
      private void beside(Draw d, LivingEntity e) {
         if (this.where.is(1) && mc.player != null && e != mc.player && mc.player.distanceTo(e) <= this.near.get()) {
            float[] r = d.rect2d(e.getBoundingBox().move(e.getPosition(d.partial).subtract(e.position())));
            float k = this.scale();
            if (r != null) {
               float x = r[2] + 8.0F;
               if (x + this.w * k > d.w - 4.0F) {
                  x = r[0] - 8.0F - this.w * k;
               }

               float nx = Math.max(4.0F, Math.min(d.w - 4.0F - this.w * k, x));
               float ny = Math.max(4.0F, Math.min(d.h - 4.0F - this.h * k, (r[1] + r[3]) / 2.0F - this.h * k / 2.0F));
               // Gezeichnet wird schon vergrößert um den festen Platz, darum umrechnen
               this.x += (nx - this.x) / k;
               this.y += (ny - this.y) / k;
            }
         }
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         LivingEntity var3 = var2 && this.target == null ? mc.player : this.target;
         boolean var4 = var2
            || var3 != null && var3.isAlive() && System.currentTimeMillis() - this.seen < this.keep.get() * 1000.0 && (!this.drawn.value || Seen.visible(var3));
         this.show = this.show + ((var4 ? 1 : 0) - this.show) * 0.18F;
         this.w = this.width.f();
         List<String> count = new ArrayList<>();
         List<Integer> tint = new ArrayList<>();
         boolean hurts = !this.damage.is(0) && mc.player != null && mc.level != null && var3 != mc.player;
         if (var3 != null) {
            Render.HealthIndicator.counts(var3, this.cDamage.value, this.cHeal.value, this.cFood.value, false, count, tint);
         }

         boolean first = this.dist.value || this.pops.value || this.effects.value;
         // Jede Angabe hat ihre eigene Zeile, damit nichts übereinander steht
         int rows = (first ? 1 : 0) + (hurts ? 1 : 0) + (count.isEmpty() ? 0 : 1);
         float list = 25.0F + rows * 10.0F;
         this.h = list + (this.items.value ? 19.0F : 3.0F);
         if (!var2 && var3 != null) {
            this.beside(var1, var3);
         }

         if (!(this.show < 0.02F) && var3 != null) {
            float var5 = var1.alpha;
            var1.alpha = var5 * this.show;
            this.panel(var1, this.w, this.h);
            float var6 = var3.getMaxHealth();
            float var7 = Math.max(0.0F, Math.min(1.0F, methodclient.util.Life.red(var3) / var6));
            float var8 = this.x + 10.0F;
            this.hp = this.hp + (var7 - this.hp) * 0.12F;
            if (this.face.value && this.show > 0.5F) {
               Hud.figure(var1, var3, this.x + 5.0F, this.y + 3.0F, 30.0F, this.h - 6.0F);
               var8 = this.x + 40.0F;
            }

            float var9 = this.x + this.w - 10.0F - var8;
            this.txt(
               var1,
               var1.clip(var3.getName().getString(), var9 - 34.0F, Hud.N),
               var8,
               this.y + 12.0F,
               Hud.N,
               Targets.friend(var3) ? -6501489 : Theme.head(),
               0.0F
            );
            this.txt(var1, Lang.num(Dmg.health(var3), 1), this.x + this.w - 10.0F, this.y + 12.0F, Hud.F, Render.healthColor(var7), 1.0F);
            var1.rect(var8, this.y + 21.0F, var9, 2.4F, Draw.fade(Theme.line(), 0.8F));
            var1.gradH(var8, this.y + 21.0F, var9 * this.hp, 2.4F, Draw.mix(Theme.on(), -16777216, 0.25F), Theme.second());
            var1.pearl(var8 + var9 * this.hp, this.y + 22.2F, 3.0F, Theme.on());
            float var10 = this.y + 30.0F;
            String var11 = this.dist.value && mc.player != null ? Lang.num(Act.distance(var3), 1) + " m" : "";
            int var12 = this.pops.value ? methodclient.util.Tally.of(var3).total : 0;
            if (var12 > 0) {
               var11 = var11 + (var11.isEmpty() ? "" : "   ") + Lang.f(var12 == 1 ? "%s Totem weg" : "%s Totems weg", var12);
            }

            if (this.effects.value && !var3.getActiveEffects().isEmpty()) {
               var11 = var11 + (var11.isEmpty() ? "" : "   ") + Lang.f("%s Effekte", var3.getActiveEffects().size());
            }

            this.txt(var1, var1.clip(var11, var9, Hud.S), var8, var10, Hud.S, this.soft(), 0.0F);
            if (first) {
               var10 += 10.0F;
            }

            if (hurts) {
               String var13 = "";
               if (this.damage.is(1) || this.damage.is(3)) {
                  var13 = Lang.f(
                     "Schlag %s",
                     Lang.num(
                        Dmg.weapon(
                              mc.player,
                              var3,
                              mc.player.getMainHandItem(),
                              mc.player.fallDistance,
                              mc.player.fallDistance > 0.0
                                 && !mc.player.onGround()
                                 && !mc.player.isSprinting()
                                 && !mc.player.onClimbable()
                                 && !mc.player.isInWater()
                                 && !mc.player.isPassenger()
                           )
                           / 2.0F,
                        1
                     )
                  );
               }

               if (this.damage.is(2) || this.damage.is(3)) {
                  var13 = var13 + (var13.isEmpty() ? "" : "  ") + Lang.f("Crystal %s", Lang.num(Dmg.crystalAtFeet(var3) / 2.0F, 1));
               }

               if (this.spear.value) {
                  ItemStack var14 = ItemStack.EMPTY;
                  float var15 = 0.0F;

                  for (int var16 = 0; var16 < 9; var16++) {
                     ItemStack var17 = Inv.get(var16);
                     if (var17.is(ItemTags.SPEARS)) {
                        float var18 = Dmg.spear(mc.player, var3, var17);
                        if (var18 > var15) {
                           var15 = var18;
                           var14 = var17;
                        }
                     }
                  }

                  if (!var14.isEmpty()) {
                     var13 = var13 + (var13.isEmpty() ? "" : "  ") + Lang.f("Speer %s", Lang.num(var15 / 2.0F, 1));
                  }
               }

               var13 = var13 + " " + Lang.t("Herzen");
               this.txt(var1, var1.clip(var13, var9, Hud.S), var8, var10, Hud.S, Draw.mix(Theme.on(), Theme.muted(), 0.2F), 0.0F);
               var10 += 10.0F;
            }

            float at = var8;

            for (int i = 0; i < count.size(); i++) {
               this.txt(var1, count.get(i), at, var10, Hud.S, tint.get(i), 0.0F);
               at += var1.width(count.get(i), Hud.S) + 7.0F;
            }

            if (this.items.value) {
               float var20 = var8 - 1.0F;

               for (EquipmentSlot var24 : new EquipmentSlot[]{
                  EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
               }) {
                  var1.item(var3.getItemBySlot(var24), var20, this.y + list + 1.0F, 13.0F);
                  var20 += 16.0F;
               }
            }

            var1.alpha = var5;
         } else {
            this.idle = true;
         }
      }
   }

   public static class Warnings extends Hud.Element {
      private final Setting.Num hp = this.num("Leben unter", 8.0, 0.0, 30.0, 0.5, "Leben").zero("Aus");
      private final Setting.Num armor;
      private final Setting.Num totems = this.num("Totems unter", 1.0, 0.0, 20.0, 1.0, "").zero("Aus");
      private final Setting.Num enemy;
      private final Setting.Num lag;
      private final Setting.Num food;
      private final Setting.Num rockets;
      private final Setting.Bool tone;
      private long beep;

      public Warnings() {
         super("Warnungen", "Große Warnung bei wenig Leben, kaputter Rüstung oder fehlenden Totems.", 50.0, 24.0, false, false);
         this.armor = this.num("Rüstung unter", 10.0, 0.0, 80.0, 1.0, "%").zero("Aus");
         this.food = this.num("Hunger unter", 0.0, 0.0, 19.0, 1.0, "").zero("Aus");
         this.rockets = this.num("Elytra-Haltbarkeit unter", 5.0, 0.0, 50.0, 1.0, "%").zero("Aus");
         this.enemy = this.num("Fremder Spieler näher als", 0.0, 0.0, 128.0, 4.0, "Blöcke").zero("Aus");
         this.lag = this.num("Server antwortet nicht seit", 3.0, 0.0, 20.0, 0.5, "Sekunden").zero("Aus");
         this.tone = this.bool("Warnton", false);
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList<String> var3 = new ArrayList<>();
         LocalPlayer var4 = mc.player;
         if (var4 != null && !var4.isCreative() && !var4.isSpectator()) {
            if (!this.hp.off() && Dmg.health(var4) < this.hp.get()) {
               var3.add(Lang.f("Nur noch %s Leben", Lang.num(Dmg.health(var4), 1)));
            }

            if (!this.totems.off() && Inv.count(Items.TOTEM_OF_UNDYING) < this.totems.get()) {
               var3.add(Lang.t(Inv.count(Items.TOTEM_OF_UNDYING) == 0 ? "Kein Totem mehr" : "Wenig Totems"));
            }

            if (!this.armor.off()) {
               for (EquipmentSlot var8 : Hud.ARMOR) {
                  ItemStack var9 = var4.getItemBySlot(var8);
                  if (var9.isDamageableItem() && !var9.is(Items.ELYTRA) && Inv.durability(var9) * 100.0 < this.armor.get()) {
                     var3.add(Lang.f("%s geht gleich kaputt", var9.getHoverName().getString()));
                     break;
                  }
               }
            }

            ItemStack var10 = var4.getItemBySlot(EquipmentSlot.CHEST);
            if (!this.rockets.off() && var10.is(Items.ELYTRA) && Inv.durability(var10) * 100.0 < this.rockets.get()) {
               var3.add(Lang.t("Elytra geht gleich kaputt"));
            }

            if (!this.food.off() && var4.getFoodData().getFoodLevel() < this.food.get()) {
               var3.add(Lang.t("Du hast Hunger"));
            }
         }

         if (var4 != null && !this.enemy.off()) {
            for (Player var14 : mc.level.players()) {
               if (Targets.enemy(var14) && var14.distanceTo(var4) < this.enemy.get()) {
                  var3.add(Lang.f("%s ist in der Nähe", var14.getName().getString()));
                  break;
               }
            }
         }

         if (var4 != null && !this.lag.off() && !ServerGate.singleplayer() && Hud.Info.lastTime != 0L) {
            double var12 = (System.nanoTime() - Hud.Info.lastTime) / 1.0E9;
            if (var12 > this.lag.get()) {
               var3.add(Lang.f("Server laggt seit %s s", Lang.num(var12, 1)));
            }
         }

         if (var3.isEmpty() && var2) {
            var3.add(Lang.t("Kein Totem mehr"));
         }

         this.w = 150.0F;
         this.h = 22.0F;
         if (var3.isEmpty()) {
            this.idle = true;
         } else {
            if (this.tone.value && !var2 && System.currentTimeMillis() - this.beep > 2500L) {
               this.beep = System.currentTimeMillis();
               mc.getSoundManager().play(Compat.ui(SoundEvents.BELL_BLOCK, 1.4F));
            }

            float var13 = 0.0F;

            for (String var17 : var3) {
               var13 = Math.max(var13, var1.width(var17, Hud.N));
            }

            this.panel(var1, var13 + 34.0F, var3.size() * 16 + 8);
            float var16 = 0.65F + 0.35F * (float)Math.sin(System.currentTimeMillis() / 160.0);

            for (int var18 = 0; var18 < var3.size(); var18++) {
               var1.pearl(this.x + 12.0F, this.y + 12.0F + var18 * 16, 2.8F, Draw.mix(-685462, -1, 0.4F * var16));
               this.txt(var1, (String)var3.get(var18), this.x + 21.0F, this.y + 12.0F + var18 * 16, Hud.N, Draw.mix(-685462, -7988, var16 * 0.5F), 0.0F);
            }
         }
      }
   }

   public static class Watermark extends Hud.Element {
      private final Setting.Bool server;
      private final Setting.Bool time;
      private final Setting.Bool fps;
      private final Setting.Bool ping;
      private final Setting.Bool name;
      private final Setting.Bool logo;
      private final Setting.Bool moving;
      private final Setting.Str title = this.str("Text", "Method Client", 40);

      public Watermark() {
         super("Wasserzeichen", "Das Method-Client-Logo oben im Bild.", 0.8, 1.4, true);
         this.logo = this.bool("Logo davor", true);
         this.fps = this.bool("FPS", true);
         this.ping = this.bool("Ping", false);
         this.server = this.bool("Server", true);
         this.name = this.bool("Mein Name", false);
         this.time = this.bool("Uhrzeit", true);
         this.moving = this.bool("Wandernder Farbverlauf", true);
      }

      /** Wer nichts eigenes eingetragen hat, sieht den Namen vom gewählten Stil. */
      private String brand() {
         return this.title.value.equals("Method Client") ? Theme.brand() : this.title.value;
      }

      @Override
      protected void paint(Draw var1, boolean var2) {
         ArrayList<String> var3 = new ArrayList<>();
         if (this.fps.value) {
            var3.add(mc.getFps() + " FPS");
         }

         if (this.ping.value) {
            var3.add(Hud.ping() + " ms");
         }

         if (this.server.value) {
            String var4 = ServerGate.address();
            var3.add(var4 != null && !ServerGate.singleplayer() ? var4 : Lang.t("Einzelspieler"));
         }

         if (this.name.value && mc.player != null) {
            var3.add(mc.player.getName().getString());
         }

         if (this.time.value) {
            var3.add(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
         }

         float var10 = var1.width(this.brand(), Hud.N);
         float var5 = 10 + (this.logo.value ? 18 : 0) + var10 + 9.0F;

         for (String var7 : var3) {
            var5 += 11.0F + var1.width(var7, Hud.B);
         }

         this.panel(var1, var5, 22.0F);
         float var11 = this.x + 9.0F;
         int var13 = this.moving.value ? Theme.wave(0.0F) : Theme.on();
         if (this.logo.value) {
            Icons.mark(var1, var11 - 1.0F, this.y + 2.5F, 16.0F, var13);
            var11 += 18.0F;
         }

         this.txt(var1, this.brand(), var11, this.y + 11.0F, Hud.N, Draw.mix(Theme.head(), var13, 0.35F), 0.0F);
         var11 += var10;

         for (String var9 : var3) {
            var1.pearl(var11 + 5.5F, this.y + 11.0F, 1.3F, Theme.on());
            this.txt(var1, var9, var11 + 11.0F, this.y + 11.0F, Hud.B, this.ink(), 0.0F);
            var11 += 11.0F + var1.width(var9, Hud.B);
         }
      }
   }
}

