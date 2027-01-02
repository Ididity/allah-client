package methodclient.gui;

import methodclient.core.Lang;
import methodclient.core.Modules;
import methodclient.modules.Client;
import methodclient.render.Draw;
import methodclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;

/** Die Start-Animation beim Beitreten. Sie läuft so schnell, wie das Beitreten dauert, und blendet in die Welt über. */
public final class JoinAnimation {
   private static final Minecraft mc = Minecraft.getInstance();
   private static final Scene SCENE = new Scene();
   /** Bis hierhin läuft sie, solange noch geladen wird. Der Rest kommt, wenn man drin ist. */
   private static final float HOLD = 0.92F;
   private static final float REST = 0.9F;
   private static boolean on;
   private static boolean joined;
   private static float p;
   private static float time;
   private static float rate;
   private static float shown = 4.0F;
   private static int sounds;
   private static long start;
   private static long last;

   private JoinAnimation() {
   }

   public static boolean running() {
      return on;
   }

   private static boolean loading(Screen s) {
      return s instanceof ConnectScreen
         || s instanceof LevelLoadingScreen
         || s instanceof GenericMessageScreen
         || s instanceof ProgressScreen
         || s instanceof ServerReconfigScreen;
   }

   /** Über dem Bildschirm s zeichnen. */
   public static void over(Screen s, GuiGraphicsExtractor g) {
      Client.StartAnimation a = Modules.get(Client.StartAnimation.class);
      if (!loading(s) || !a.enabled() || !a.join.value) {
         if (on && !loading(s)) {
            on = false;
         }

         return;
      }

      long now = System.nanoTime();
      if (!on) {
         // Nicht bei Portalen und nicht beim Verlassen: da gibt es noch einen Spieler oder man kommt aus der Welt
         if (mc.player != null || !(s instanceof ConnectScreen) && !(s instanceof LevelLoadingScreen)) {
            return;
         }

         on = true;
         p = 0.0F;
         time = 0.0F;
         sounds = 0;
         start = now;
         last = now;
      }

      joined = false;
      float dt = step(now);
      // So schnell wie das letzte Beitreten gedauert hat. Dauert es länger, wird sie sanft langsamer.
      rate = HOLD / Math.max(0.8F, shown);
      p = Math.min(HOLD, p + dt * (p < 0.7F ? rate : Math.min(rate, (HOLD + 0.004F - p) * rate * 4.5F)));
      paint(g, 1.0F, s instanceof ConnectScreen ? "Verbinde …" : "Lade Welt …");

      for (GuiEventListener c : s.children()) {
         if (c instanceof AbstractButton w) {
            Backdrop.button(g, w);
            Draw d = new Draw(g, 0.0F, Draw.ratio());
            float k = Backdrop.unit(g, d);
            d.text(w.getMessage().getString(), (w.getX() + w.getWidth() / 2.0F) * k, (w.getY() + w.getHeight() / 2.0F) * k, Draw.Font.BOLD, Theme.pick(Theme.text(), 0xFFDFF5FF, IntroScreen.IVORY), 0.5F);
            d.end();
         }
      }
   }

   /** In der Welt: Rest zügig zu Ende spielen und ausblenden. */
   public static void world(GuiGraphicsExtractor g) {
      if (!on || mc.gui.screen() != null && loading(mc.gui.screen())) {
         return;
      }

      long now = System.nanoTime();
      if (!joined) {
         joined = true;
         float took = (now - start) / 1.0E9F;
         shown = Math.max(0.8F, Math.min(12.0F, took));
         rate = Math.max(1.0F - p, 0.08F) / (p > 0.8F ? 0.45F : REST);
      }

      p += step(now) * rate;
      if (p >= 1.0F || mc.gui.screen() != null) {
         on = false;
         return;
      }

      paint(g, 1.0F - Scene.ss(Scene.seg(p, HOLD - 0.04F, 1.0F)), null);
   }

   private static float step(long now) {
      float dt = Math.max(0.0F, Math.min(0.25F, (now - last) / 1.0E9F));
      last = now;
      time += dt;
      return dt;
   }

   private static void paint(GuiGraphicsExtractor g, float alpha, String note) {
      Client.StartAnimation a = Modules.get(Client.StartAnimation.class);
      sounds = IntroScreen.play(sounds, p);
      Draw d = new Draw(g, 0.0F);
      d.alpha = alpha;
      SCENE.dust = a.wind.value;
      IntroScreen.scene(d, SCENE, Math.min(0.999F, p), time);
      if (note != null) {
         d.text(Lang.t(note), d.w / 2.0F, d.h - 22.0F, Draw.Font.BODY, Draw.fade(Theme.pick(Theme.second(), 0xFF8FDFFF, IntroScreen.HONEY), 0.85F), 0.5F);
      }

      d.end();
   }
}
