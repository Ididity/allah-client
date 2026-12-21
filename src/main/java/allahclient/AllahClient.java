package allahclient;

import allahclient.core.Config;
import allahclient.core.Keys;
import allahclient.core.Module;
import allahclient.core.Modules;
import allahclient.core.Notify;
import allahclient.core.ServerGate;
import allahclient.gui.ClickGui;
import allahclient.gui.HudEditor;
import allahclient.gui.IntroScreen;
import allahclient.modules.Client;
import allahclient.modules.Crystal;
import allahclient.modules.Hud;
import allahclient.modules.Pvp;
import allahclient.modules.Visual;
import allahclient.render.Draw;
import allahclient.render.Projector;
import allahclient.render.SkyRender;
import allahclient.render.Theme;
import allahclient.util.Act;
import allahclient.util.Inv;
import allahclient.util.Perf;
import allahclient.util.Rot;
import allahclient.util.Seen;
import allahclient.util.Spots;
import allahclient.util.Stats;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AllahClient implements ClientModInitializer {
   public static final Logger LOG = LoggerFactory.getLogger("Allah Client");
   private static final Minecraft mc = Minecraft.getInstance();
   private static final boolean TEST = Boolean.getBoolean("allahclient.test") || System.getProperty("fabric.client.gametest") != null;
   private static boolean started;
   private static boolean openMenu;
   private static boolean menuKeyHeld;
   public static long menuClosed;
   public static final String VERSION = FabricLoader.getInstance()
      .getModContainer("allahclient")
      .map(var0 -> var0.getMetadata().getVersion().getFriendlyString())
      .orElse("?");
   private static boolean onServer;

   @Override
   public void onInitializeClient() {
      Modules.init();
      Config.load();
      if (System.getProperty("allah.noinit") == null) {
         SkyRender.init();
         ClientTickEvents.END_CLIENT_TICK.register(var0 -> tick());
         ClientEntityEvents.ENTITY_LOAD.register((var0, var1x) -> {
            Crystal.CrystalAura var2x = Modules.get(Crystal.CrystalAura.class);
            if (var2x != null) {
               var2x.spawned(var0);
            }
         });
         ClientLifecycleEvents.CLIENT_STOPPING.register(var0 -> Config.save());
         Identifier var1 = Identifier.fromNamespaceAndPath("allahclient", "world");
         Identifier var2 = Identifier.fromNamespaceAndPath("allahclient", "hud");
//#if >=26.4
         HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, var1, var0 -> world(var0, var0.deltaTracker().getGameTimeDeltaPartialTick(true)));
//#else
         HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, var1, (var0, var1x) -> world(var0, var1x.getGameTimeDeltaPartialTick(true)));
//#endif
//#if >=26.4
         HudElementRegistry.addLast(var2, var0 -> hud(var0, var0.deltaTracker().getGameTimeDeltaPartialTick(true)));
//#else
         HudElementRegistry.addLast(var2, (var0, var1x) -> hud(var0, var1x.getGameTimeDeltaPartialTick(true)));
//#endif
         ItemTooltipCallback.EVENT.register((var0, var1x, var2x, var3) -> Visual.Tooltips.append(var0, var3));
         LevelRenderEvents.COLLECT_SUBMITS.register(SkyRender::draw);
//#if >=26.0
         LevelExtractionEvents.END_EXTRACTION.register(var0 -> {
//#if >=26.3
            Visual.DesertSky sky = Visual.DesertSky.on();
            if (sky != null && sky.clouds.value) {
               var0.levelState().cloudColor = 0;
            }

//#endif
            CameraRenderState var1x = var0.levelState().cameraRenderState;
            Projector.capture(var1x.pos, var1x.viewRotationMatrix, var1x.projectionMatrix);
         });
//#endif
         LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((var0, var1x) -> {
            Visual.BlockOutline var2x = Modules.get(Visual.BlockOutline.class);
            return !var2x.active() || !var2x.hide.value;
         });
         ScreenEvents.AFTER_INIT
            .register(
               (var0, var1x, var2x, var3) -> {
                  if (var1x instanceof TitleScreen || var1x instanceof PauseScreen) {
                     Screens.getWidgets(var1x)
                        .add(
                           Button.builder(Component.literal("Allah Client"), var1xx -> mc.gui.setScreen(new ClickGui(var1x)))
                              .bounds(6, var3 - 26, 100, 20)
                              .build()
                        );
                  }
               }
            );
         ClientCommandRegistrationCallback.EVENT.register((var0, var1x) -> var0.register(ClientCommands.literal("allah").executes(var0x -> {
            openMenu = true;
            return 1;
         })));
//#if >=26.4
         ScreenEvents.AFTER_INIT.register((var0, var1x, var2x, var3) -> ScreenEvents.afterExtract(var1x).register((var0x, var1xx) -> { float var4 = var1xx.partialTicks();
//#else
         ScreenEvents.AFTER_INIT.register((var0, var1x, var2x, var3) -> ScreenEvents.afterExtract(var1x).register((var0x, var1xx, var2xx, var3x, var4) -> {
//#endif
            if (var0x instanceof DisconnectedScreen) {
               reconnect(var1xx);
            }

            notes(var1xx, var4);
         }));
         LOG.info("{} Module geladen", Modules.ALL.size());
      }
   }

   private static void world(GuiGraphicsExtractor var0, float var1) {
      if (mc.player != null && mc.level != null && !mc.gui.hud.isHidden()) {
         long var2 = Perf.start();
         Draw var4 = new Draw(var0, var1);

         try {
            Modules.worldDraw(var4);
         } finally {
            var4.end();
            Perf.end(1, var2);
         }
      }
   }

   private static void hud(GuiGraphicsExtractor var0, float var1) {
      if (mc.player != null && mc.level != null && !mc.gui.hud.isHidden()) {
         boolean var2 = mc.gui.screen() instanceof ClickGui;
         if (!(mc.gui.screen() instanceof HudEditor) && (!var2 || Modules.get(Client.Menu.class).live.value)) {
            long var3 = Perf.start();
            Draw var5 = new Draw(var0, var1);

            try {
               Hud.renderAll(var5);
            } finally {
               var5.end();
               Perf.end(2, var3);
            }
         }

         if (mc.gui.screen() == null) {
            notes(var0, var1);
         }
      }
   }

   private static void notes(GuiGraphicsExtractor var0, float var1) {
      Client.Notifications var2 = Modules.get(Client.Notifications.class);
      if (var2.enabled() && !Notify.LIST.isEmpty()) {
         long var3 = Perf.start();
         Draw var5 = new Draw(var0, var1);

         try {
            var2.draw(var5);
         } finally {
            var5.end();
            Perf.end(3, var3);
         }
      }
   }

   private static void reconnect(GuiGraphicsExtractor var0) {
      String var1 = Modules.get(Client.AutoReconnect.class).status();
      if (!var1.isEmpty()) {
         Draw var2 = new Draw(var0, 0.0F);
         var2.text(var1, var2.w / 2.0F, var2.h - 40.0F, Draw.Font.NAME, Theme.head(), 0.5F);
         var2.end();
      }
   }

   private static void pollMenuKey() {
      boolean var0 = false;

      for (int[] var2 : Modules.get(Client.Menu.class).open.binds) {
         boolean var3 = true;

         for (int var7 : var2) {
            var3 &= Keys.raw(var7);
         }

         var0 |= var3;
      }

      Screen var8 = mc.gui.screen();
      if (var0
         && !menuKeyHeld
         && (var8 == null || var8 instanceof TitleScreen || var8 instanceof PauseScreen)
         && System.currentTimeMillis() - menuClosed > 400L) {
         openMenu = true;
      }

      menuKeyHeld = var0;
   }

   private static void tick() {
      pollMenuKey();
      if (openMenu) {
         openMenu = false;
         if (mc.gui.overlay() == null && !(mc.gui.screen() instanceof ClickGui)) {
            mc.gui.setScreen(new ClickGui(mc.gui.screen()));
         }
      }

      Rot.tick();
      Act.flush();
      if (Pvp.busy > 0) {
         Pvp.busy--;
      }

      Stats.tick();
      Seen.tick();
      Modules.get(Client.AutoReconnect.class).always();
      Spots.tick();
      long var0 = Perf.start();
      Modules.tick();
      Perf.end(4, var0);
      Inv.tick();
      Config.tick();
      boolean var2 = mc.level != null && !ServerGate.singleplayer();
      if (var2 && !onServer) {
         int var3 = 0;

         for (Module var5 : Modules.ALL) {
            if (var5.switchable && var5.enabled() && !var5.harmless) {
               var3++;
            }
         }

         if (var3 > 0 && !ServerGate.allowed()) {
            Notify.warn("Allah Client", "Auf diesem Server laufen nur Design und Anzeigen");
         }
      }

      onServer = var2;
      if (!started && mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) {
         started = true;
         if (!TEST && Modules.get(Client.StartAnimation.class).enabled()) {
            mc.gui.setScreen(new IntroScreen(mc.gui.screen()));
         }
      }
   }

   public static void input(int var0, boolean var1) {
      if (!var1) {
         Modules.key(var0, false);
      } else {
         Screen var2 = mc.gui.screen();
         if ((var2 == null || var2 instanceof TitleScreen || var2 instanceof PauseScreen) && Modules.get(Client.Menu.class).open.hit(var0) > 0) {
            openMenu = true;
         } else if (var2 == null) {
            Modules.key(var0, true);
         }
      }
   }
}
