package methodclient.gui;

import methodclient.util.Compat;
import methodclient.core.Lang;
import methodclient.core.Modules;
import methodclient.modules.Client;
import methodclient.render.Draw;
import methodclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public class IntroScreen extends Screen {
   /** Schrift im Stil Allah. */
   static final int IVORY = 0xFFFFF3D9, HONEY = 0xFFE9CFA0;
   public static float freeze = -1.0F;
   private final Screen parent;
   private final Scene scene = new Scene();
   private long start;
   private int sounds;

   public IntroScreen(Screen parent) {
      super(Component.literal(Theme.brand()));
      this.parent = parent;
   }

   private static Client.StartAnimation look() {
      return Modules.get(Client.StartAnimation.class);
   }

   private static void sound(String id, float pitch, float volume) {
      sound(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id)), pitch, volume);
   }

   private static void sound(SoundEvent e, float pitch, float volume) {
      Client.StartAnimation s = look();
      if (s.sound.value) {
         Minecraft.getInstance().getSoundManager().play(Compat.ui(e, pitch, volume * s.volume.f() / 100.0F));
      }
   }

   private void sounds(float p) {
      this.sounds = play(this.sounds, p);
   }

   /** Spielt den nächsten fälligen Ton und gibt den neuen Stand zurück. */
   static int play(int n, float p) {
      if (Theme.cyber()) {
         return hum(n, p);
      }

      if (Theme.sand()) {
         return bells(n, p);
      }

      if (n == 0 && p > 0.03F) {
         sound(SoundEvents.ELYTRA_FLYING, 0.5F, 0.08F);
         n++;
      }

      // Jeder Buchstabe klirrt, während er sich aus Splittern zusammensetzt
      while (n >= 1 && n <= 6 && p > 0.17F + 0.055F * (n - 1)) {
         sound("block.amethyst_cluster.place", 0.72F + 0.085F * n, 0.65F);
         n++;
      }

      if (n == 7 && p > 0.56F) {
         sound("block.amethyst_block.resonate", 0.6F, 0.9F);
         n++;
      }

      if (n == 8 && p > 0.73F) {
         sound("block.amethyst_block.chime", 0.8F, 0.9F);
         n++;
      }

      return n;
   }

   /** Im Stil Allah: Wind und Glocken, wie früher. */
   private static int bells(int n, float p) {
      if (n == 0 && p > 0.03F) {
         sound(SoundEvents.ELYTRA_FLYING, 0.5F, 0.1F);
         n++;
      }

      if (n == 1 && p > 0.5F) {
         sound(SoundEvents.BELL_RESONATE, 0.7F, 0.8F);
         n++;
      }

      if (n == 2 && p > 0.6F) {
         sound(SoundEvents.BELL_BLOCK, 0.5F, 0.5F);
         n++;
      }

      if (n == 3 && p > 0.73F) {
         sound("block.amethyst_block.chime", 0.8F, 0.9F);
         n++;
      }

      return n;
   }

   /** Im Cyber-Stil: Strom geht an, ein Buchstabe nach dem anderen leuchtet auf, dann der volle Klang. */
   private static int hum(int n, float p) {
      if (n == 0 && p > 0.03F) {
         sound(SoundEvents.BEACON_AMBIENT, 0.5F, 0.7F);
         n++;
      }

      while (n >= 1 && n <= 5 && p > 0.42F + 0.035F * (n - 1)) {
         sound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.6F + 0.15F * n, 0.35F);
         n++;
      }

      if (n == 6 && p > 0.6F) {
         sound(SoundEvents.BEACON_ACTIVATE, 1.15F, 0.8F);
         n++;
      }

      if (n == 7 && p > 0.73F) {
         sound("block.amethyst_block.chime", 1.2F, 0.9F);
         n++;
      }

      return n;
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
      Minecraft mc = Minecraft.getInstance();
      if (this.start == 0L && mc.gui.overlay() == null) {
         this.start = System.currentTimeMillis();
      }

      float length = look().time.f();
      float p = freeze >= 0.0F ? freeze : (this.start == 0L ? 0.0F : (float)(System.currentTimeMillis() - this.start) / (length * 1000.0F));
      if (freeze < 0.0F) {
         this.sounds(p);
         if (p >= 1.0F) {
            this.finish();
            return;
         }
      }

      Draw d = new Draw(ctx, delta);
      scene(d, this.scene, p, p * length);
      float end = Scene.ss(Scene.seg(p, 0.94F, 1.0F));
      if (end > 0.0F) {
         d.rect(0.0F, 0.0F, d.w, d.h, Draw.fade(Theme.pick(0xFF0B0908, 0xFF03040E, 0xFF060403), end));
      }

      d.end();
   }

   static void scene(Draw d, Scene scene, float p, float time) {
      scene.p = Math.min(0.999F, p);
      scene.time = time;
      scene.dust = look().wind.value;
      scene.paint(d);
      float in = Scene.seg(p, 0.72F, 0.84F);
      if (in > 0.0F) {
         String t = "CLIENT";
         float gap = 17.0F + 12.0F * (1.0F - Scene.out(in));
         float total = gap * 5.0F;
         float[] cw = new float[6];

         for (int i = 0; i < 6; i++) {
            total += cw[i] = d.width(t.substring(i, i + 1), Draw.Font.SUB);
         }

         float x = (d.w - total) / 2.0F;
         float y = scene.base + d.h * 0.108F;

         for (int i = 0; i < 6; i++) {
            float a = Scene.out(Scene.seg(p, 0.72F + i * 0.012F, 0.83F + i * 0.012F));
            d.text(t.substring(i, i + 1), x, y + (1.0F - a) * 5.0F, Draw.Font.SUB, Draw.fade(Theme.pick(Draw.mix(Theme.facet(0.96F), Theme.facet(0.7F), i / 5.0F), Draw.mix(0xFF9FE9FF, 0xFFC9A8FF, i / 5.0F), IVORY), a));
            x += cw[i] + gap;
         }

         if (Minecraft.getInstance().gui.screen() instanceof IntroScreen) {
            String key = Modules.get(Client.Menu.class).open.text();
            d.text(Lang.f("Menü: %s", key), d.w / 2.0F, d.h - 28.0F, Draw.Font.BODY, Draw.fade(Theme.pick(Theme.second(), 0xFF8FDFFF, HONEY), Scene.seg(p, 0.8F, 0.88F) * 0.85F), 0.5F);
         }
      }
   }

   private void finish() {
      Minecraft.getInstance().gui.setScreen(this.parent);
   }

   private boolean skip() {
      if (freeze < 0.0F && look().skip.value) {
         this.finish();
      }

      return true;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
      return this.skip();
   }

   @Override
   public boolean keyPressed(KeyEvent input) {
      return this.skip();
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return false;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
