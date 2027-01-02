package methodclient;

import methodclient.core.Config;
import methodclient.core.Keys;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Notify;
import methodclient.core.ServerGate;
import methodclient.gui.ClickGui;
import methodclient.gui.HudEditor;
import methodclient.gui.IntroScreen;
import methodclient.gui.JoinAnimation;
import methodclient.modules.Client;
import methodclient.modules.Crystal;
import methodclient.modules.Hud;
import methodclient.modules.Ki;
import methodclient.modules.Pvp;
import methodclient.modules.Visual;
import methodclient.render.Draw;
import methodclient.render.Projector;
import methodclient.render.SkyRender;
import methodclient.render.Theme;
import methodclient.util.Act;
import methodclient.util.Inv;
import methodclient.util.Perf;
import methodclient.util.Rot;
import methodclient.util.Seen;
import methodclient.util.Spots;
import methodclient.util.Stats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MethodClient {
   public static final Logger LOG = LoggerFactory.getLogger("Method Client");
   private static final Minecraft mc = Minecraft.getInstance();
   private static final boolean TEST = Boolean.getBoolean("methodclient.test") || System.getProperty("fabric.client.gametest") != null;
   private static boolean started;
   private static boolean openMenu;
   private static boolean openQuick;
   private static boolean menuKeyHeld;
   public static long menuClosed;
   public static final String VERSION = methodclient.util.Env.version();
   private static boolean onServer;

   public static void init() {
      methodclient.core.Umzug.run();
      Modules.init();
      Config.load();
      SkyRender.init();
      LOG.info("{} Module geladen", Modules.ALL.size());
   }

   public static void spawned(net.minecraft.world.entity.Entity e) {
      Crystal.CrystalAura a = Modules.get(Crystal.CrystalAura.class);
      if (a != null) {
         a.spawned(e);
      }
   }

   public static void captured(net.minecraft.client.renderer.state.level.LevelRenderState s) {
//#if >=26.3
      Visual.OwnSky sky = Visual.OwnSky.on();
      if (sky != null && sky.clouds.value) {
         s.cloudColor = 0;
      }

//#endif
//#if >=26.0
      CameraRenderState c = s.cameraRenderState;
      Projector.capture(c.pos, c.viewRotationMatrix, c.projectionMatrix);
//#endif
   }

   public static boolean outline() {
      Visual.BlockOutline o = Modules.get(Visual.BlockOutline.class);
      return !o.active() || !o.hide.value;
   }

   /** Knopf für Startbildschirm und Pausenmenü, sonst null. */
   public static Button button(Screen s) {
      return s instanceof TitleScreen || s instanceof PauseScreen
         ? Button.builder(Component.literal(Theme.brand()), b -> mc.gui.setScreen(new ClickGui(s))).bounds(6, s.height - (s instanceof TitleScreen ? 36 : 26), 100, 20).build()
         : null;
   }

   /** Öffnet dieser Befehl das Menü? /cyber geht nur im Cyber-Stil. */
   public static boolean opens(String command) {
      return command.equals("method") || command.equals("cyber") && Theme.cyber();
   }

   public static void openMenu() {
      openMenu = true;
   }

   public static void over(Screen s, GuiGraphicsExtractor g, float pt) {
      if (s instanceof DisconnectedScreen) {
         reconnect(g);
      }

      JoinAnimation.over(s, g);
      notes(g, pt);
   }

   public static void world(GuiGraphicsExtractor var0, float var1) {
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

   public static void hud(GuiGraphicsExtractor var0, float var1) {
      if (JoinAnimation.running() && mc.player != null) {
         JoinAnimation.world(var0);
         if (JoinAnimation.running()) {
            return;
         }
      }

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
            methodclient.gui.Shatter.paint(var0);
            notes(var0, var1);
         }
      }
   }

   private static void notes(GuiGraphicsExtractor var0, float var1) {
      Ki ki = Modules.get(Ki.class);
      if (ki.visible() && !(mc.gui.screen() instanceof methodclient.gui.AiScreen)) {
         Draw d = new Draw(var0, var1);

         try {
            ki.draw(d);
         } finally {
            d.end();
         }
      }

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

   /** Am Anfang vom Tick, genau da, wo Minecraft selbst die Tasten liest. */
   public static void tick() {
      methodclient.util.Takt.begin();
      pollMenuKey();
      if (openMenu) {
         openMenu = false;
         if (mc.gui.overlay() == null && !(mc.gui.screen() instanceof ClickGui)) {
            mc.gui.setScreen(new ClickGui(mc.gui.screen()));
         }
      }

      if (openQuick) {
         openQuick = false;
         Screen now = mc.gui.screen();
         if (mc.gui.overlay() == null && (now == null || now instanceof TitleScreen || now instanceof PauseScreen)) {
            mc.gui.setScreen(new methodclient.gui.QuickMenu(now));
         }
      }

      methodclient.util.Eat.before();
      Rot.tick();
      methodclient.util.Fallen.tick();
      Act.flush();
      Inv.settle();
      if (Pvp.busy > 0) {
         Pvp.busy--;
      }

      Stats.tick();
      methodclient.util.Hits.tick();
      methodclient.util.Tally.tick();
      methodclient.util.Life.tick();
      methodclient.util.Totems.tick();
      Seen.tick();
      methodclient.util.Marks.tick();
      Modules.get(Client.AutoReconnect.class).always();
      methodclient.util.Pace.tick();
      Spots.tick();
      methodclient.util.Gone.tick();
      Act.care();
      methodclient.util.Learn.tick();
      methodclient.util.Human.tick();
      long var0 = Perf.start();
      Modules.tick();
      methodclient.util.Eat.after();
      methodclient.util.Sight.tick();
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
            Notify.warn(Theme.brand(), "Auf diesem Server laufen nur Design und Anzeigen");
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
         } else if ((var2 == null || var2 instanceof TitleScreen || var2 instanceof PauseScreen) && Modules.get(Client.Menu.class).quick.hit(var0) > 0) {
            openQuick = true;
         } else if (var2 == null) {
            Modules.key(var0, true);
         }
      }
   }
}
