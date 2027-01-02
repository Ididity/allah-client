package methodclient.gui;

import methodclient.MethodClient;
import methodclient.core.Category;
import methodclient.core.Config;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.ServerGate;
import methodclient.core.Setting;
import methodclient.modules.Client;
import methodclient.render.Draw;
import methodclient.render.Facets;
import methodclient.render.Hue;
import methodclient.render.Icons;
import methodclient.render.Path;
import methodclient.render.Pen;
import methodclient.render.Theme;
import java.awt.Color;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;

public class ClickGui extends UiScreen {
   private static final Draw.Font S = Draw.Font.SMALL;
   private static final Draw.Font B = Draw.Font.BODY;
   private static final Draw.Font F = Draw.Font.BOLD;
   private static final Draw.Font N = Draw.Font.NAME;
   private static final Draw.Font H = Draw.Font.HEAD;
   private static Category cat = Category.COMBAT;
   private static Module sel;
   private static final Category[] ORDER = new Category[]{
      Category.FAVORITES,
      Category.COMBAT,
      Category.CRYSTAL,
      Category.MACRO,
      Category.MOVEMENT,
      Category.BARITONE,
      Category.MINIGAMES,
      Category.WORLD,
      Category.RENDER,
      Category.HUD,
      Category.ACTIVE,
      Category.CLIENT
   };
   private static final float[] NICHE = new float[ORDER.length];
   private final TextBox search = new TextBox(60);
   private boolean searching;
   private final Scroll list = new Scroll();
   private final Scroll detail = new Scroll();
   private ClickGui.Popup popup;
   private String note;
   private Object editing;
   private TextBox edit;
   private Runnable apply;
   private Setting.Key listen;
   private int slot;
   private final List<Integer> held = new ArrayList<>();
   private float ox;
   private float oy;
   private static final float WIDE = 780.0F;
   private static final float HIGH = 382.7F;
   /** Wie hell die acht Seiten der Kante im Licht liegen, von der Ecke links oben im Uhrzeigersinn. */
   private static final float[] BEVEL = new float[]{1.0F, 0.78F, 0.6F, 0.3F, 0.12F, 0.22F, 0.36F, 0.66F};
   /** Die Kristalle oben am Rahmen: Abstand von der Mitte, Richtung, Länge, halbe Breite, Spitze, Neigung der Spitze. Hinten zuerst. */
   private static final float[][] CROWN = new float[][]{
      {-88.0F, -128.0F, 19.0F, 4.0F, 8.0F, 0.3F}, {90.0F, -50.0F, 17.0F, 3.8F, 7.0F, -0.3F}, {-71.0F, -117.0F, 31.0F, 5.4F, 11.0F, -0.2F},
      {73.0F, -62.0F, 33.0F, 5.6F, 12.0F, 0.2F}, {-50.0F, -106.0F, 26.0F, 5.0F, 9.0F, 0.4F}, {52.0F, -73.0F, 24.0F, 4.8F, 9.0F, -0.4F},
      {-31.0F, -98.0F, 38.0F, 6.2F, 13.0F, -0.3F}, {33.0F, -83.0F, 35.0F, 6.0F, 12.0F, 0.3F}
   };
   /** Öffnen: 0 bis 1, langsamer als open, damit man das Zusammenwachsen sieht. */
   private float grow;
   /** Nach dem Wechsel von Reiter oder Modul: 0 bis 1, die neuen Zeilen schieben sich herein. */
   private float fresh = 1.0F;
   private float detailFresh = 1.0F;
   private List<ClickGui.Found> found = List.of();
   private String foundFor;
   private float cx0;
   private float cw;
   private float rowY;
   private float rowH;
   private int col;
   private static final float LINE = 11.5F;
   private static final int SHOW = 18;
   private static final int[] PRESETS = new int[]{0xE77F32, 0x6D3301, 0xF9C4A4, 0xEF7272, 0xE771A4, 0xAE86F0, 0x5E9EFD, 0x00B4BC, 0x4EB864, 0xF2C94C, 0xFFFFFF, 0x121110};
   private static final int[] SAND = new int[]{14921803, 15849891, 15884348, 16091754, 10275727, 6277560, 6082815, 8031487, 14264304, 16740264, 16777215, 1380620};
   private static final int[] NEON = new int[]{0x45C8FF, 0x9A6BFF, 0x5C86FF, 0x7DF0FF, 0x57E6B8, 0xC58BFF, 0xFF6FD0, 0xFF4F72, 0xFFC04F, 0xB9C8F2, 0xFFFFFF, 0x0A0E22};

   private static int[] presets() {
      return Theme.pick(PRESETS, NEON, SAND);
   }

   public static Module selected() {
      return sel;
   }

   public ClickGui() {
      this(null);
   }

   public ClickGui(Screen var1) {
      super(Theme.brand(), var1);
      if (!menu().remember.value) {
         cat = Category.COMBAT;
         sel = null;
      }

      if (sel == null) {
         sel = first(cat);
      }
   }

   private static Module first(Category var0) {
      for (Module var2 : Modules.ALL) {
         if (in(var2, var0)) {
            return var2;
         }
      }

      return Modules.ALL.getFirst();
   }

   private static boolean in(Module var0, Category var1) {
      return var1 == Category.ACTIVE ? var0.switchable && var0.enabled() : (var1 == Category.FAVORITES ? var0.favorite : var0.category == var1);
   }

   public static void openTab(Category var0) {
      ClickGui var1 = new ClickGui(null);
      Minecraft.getInstance().gui.setScreen(var1);
      var1.go(var0);
   }

   public static void show(Category var0) {
      cat = var0;
      sel = first(var0);
   }

   public static void show(Module var0) {
      cat = var0.category;
      sel = var0;
   }

   public static void confirm(String var0, String var1, String var2, Runnable var3) {
      mc.gui.setScreen(new ConfirmScreen(mc.gui.screen(), var0, var1, var2, Lang.t("Abbrechen"), var3, null));
   }

   @Override
   protected boolean modal() {
      return this.popup != null;
   }

   @Override
   protected void paint() {
      boolean fresh = Theme.method();
      this.grow = !fresh ? 1.0F : Math.min(1.0F, this.grow + this.dt * 2.6F * speed());
      this.fresh = Math.min(1.0F, this.fresh + this.dt * 4.0F * speed());
      this.detailFresh = Math.min(1.0F, this.detailFresh + this.dt * 5.0F * speed());
      float var1 = ease(this.open);
      float var2 = fresh ? 1.0F : 0.965F + 0.035F * var1;
      this.d.alpha = fresh ? 1.0F : var1;
      this.ox = (this.d.w - 960.0F) / 2.0F;
      this.oy = Math.max(-20.0F, (this.d.h - 513.0F) / 2.0F - 22.0F);
      boolean var3 = var2 < 0.999F;
      if (var3) {
         this.d.hold(true);
         this.d.zoom(this.d.w / 2.0F, this.d.h / 2.0F, var2);
      }

      this.panel();
      if (fresh) {
         // Erst wächst die Platte, dann erscheint, was darauf steht
         this.d.alpha = ease(this.grow * 1.9F - 0.9F);
      }

      this.header();
      this.modules();
      this.settings();
      if (fresh) {
         this.d.alpha = 1.0F;
      }

      this.niches(var1);
      this.footer();
      if (var3) {
         this.d.unzoom(var2);
         this.d.hold(false);
      }

      if (this.popup != null) {
         this.top();
         this.popup.paint();
      }
   }

   private void panel() {
      if (Theme.cyber()) {
         this.board();
         return;
      }

      if (Theme.sand()) {
         SandLook.panel(this.d, this.ox, this.oy, menu().opacity.f() / 100.0F, menu().ornament.value);
         return;
      }

      float x = this.ox + 90.0F;
      float y = this.oy + 61.3F;
      float w = WIDE;
      float h = HIGH;
      float mid = x + w / 2.0F;
      double time = System.nanoTime() / 1.0E9;
      float see = menu().opacity.f() / 100.0F;
      float done = Math.max(0.0F, Math.min(1.0F, this.grow * 2.2F - 1.2F));
      this.crown(mid, y, time);
      this.d.glow(x + 10.0F, y + 10.0F, w - 20.0F, h - 16.0F, 16.0F, 40.0F, Draw.fade(Theme.on(), 0.1F * this.grow));
      this.d.glow(x + 8.0F, y + 8.0F, w - 16.0F, h - 10.0F, 16.0F, 26.0F, Draw.fade(0xA0000000, this.grow));
      if (this.grow < 1.0F) {
         // Beim Öffnen wächst die Platte aus einzelnen Dreiecken zusammen
         Facets.paint(
            this.d, Facets.mesh(w, h, 62.0F, 5), x, y, w, h, this.grow, 0.0F, t -> Draw.fade(Draw.mix(Draw.mix(Theme.bg(), Theme.deep(), t.cy() / h), Theme.facet(t.tone()), 0.1F + 0.5F * (1.0F - this.grow)), see)
         );
      }

      if (done <= 0.0F) {
         return;
      }

      float old = this.d.alpha;
      this.d.alpha *= done;
      float[][] out = cut(x, y, w, h, 24.0F);
      float[][] in = cut(x + 6.5F, y + 6.5F, w - 13.0F, h - 13.0F, 21.3F);
      this.d.fill(mid, y + h / 2.0F, out, (px, py) -> Draw.fade(Draw.mix(Theme.bg(), Theme.deep(), (py - y) / h), see));
      if (menu().ornament.value) {
         // Ganz schwache große Flächen, damit die Platte nicht nur eine leere Fläche ist
         Facets.paint(this.d, Facets.mesh(w - 56.0F, h - 56.0F, 84.0F, 11), x + 28.0F, y + 28.0F, t -> {
            float shine = (float)Math.sin(time * 0.35 + t.lot() * 6.28F);
            return Draw.fade(Theme.facet(t.tone()), (0.02F + 0.024F * t.tone() + 0.008F * shine) * Math.min(1.0F, (1.06F - t.far()) * 3.0F));
         });
         // Das Kopfstück: kleine Dreiecke, über die langsam ein Licht wandert
         float band = this.oy + 105.3F - y - 8.0F;
         float run = (float)(time % 11.0 / 11.0) * (w + 700.0F) - 350.0F;
         Facets.paint(this.d, Facets.mesh(w - 60.0F, band, 19.0F, 3), x + 30.0F, y + 7.5F, t -> {
            float near = (t.cx() + t.cy() - run) / 90.0F;
            float glint = (float)Math.exp(-near * near);
            float side = Math.min(1.0F, Math.min(t.cx(), w - 60.0F - t.cx()) / 120.0F);
            float low = 1.0F - 0.62F * t.cy() / band;
            return Draw.fade(Theme.facet(Math.min(1.0F, t.tone() * 0.8F + 0.25F * glint)), (0.11F + 0.2F * t.tone() + 0.16F * glint) * side * low);
         });
      }

      // Die schräge Kante rundherum: jede Seite liegt anders im Licht
      for (int i = 0; i < 8; i++) {
         float[] a = out[i], b = out[(i + 1) % 8], c = in[(i + 1) % 8], e = in[i];
         int one = Draw.fade(Draw.mix(Theme.bg(), Theme.facet(BEVEL[i]), 0.62F), see), two = Draw.fade(Draw.mix(Theme.bg(), Theme.facet(BEVEL[(i + 1) % 8]), 0.4F), see);
         this.d.quad(a[0], a[1], one, e[0], e[1], one, c[0], c[1], two, b[0], b[1], two);
      }

      float run = (float)(time * 0.09 % 1.0);
      this.d.stroke(along(out), true, 1.2F, (px, py) -> {
         float t = (float)(Math.atan2(py - y - h / 2.0F, px - mid) / Math.PI / 2.0 + 1.0) - run;
         t = Math.abs(t - Math.round(t)) / 0.03F;
         return Draw.mix(Theme.metal((px - x + py - y) / (w + h)), -1, 0.85F * (float)Math.exp(-t * t));
      });
      this.d.stroke(in, true, 0.7F, (px, py) -> Draw.fade(Theme.metal((px - x + py - y) / (w + h)), 0.42F));

      // Trennlinien, in der Mitte ein Stein
      float line = this.oy + 105.3F;
      int soft = Draw.fade(Theme.on(), 0.55F), none = Theme.on() & 0xFFFFFF;
      this.d.gradH(x + 22.0F, line - 0.4F, w / 2.0F - 30.0F, 0.9F, none, soft);
      this.d.gradH(mid + 8.0F, line - 0.4F, w / 2.0F - 30.0F, 0.9F, soft, none);
      this.d.gem(mid, line, 5.0F, 3.2F, Theme.on());
      float split = this.ox + 389.6F;
      int thin = Draw.fade(Theme.on(), 0.34F);
      this.d.gradV(split, this.oy + 117.0F, 0.8F, 46.0F, none, thin);
      this.d.rect(split, this.oy + 163.0F, 0.8F, 218.0F, thin);
      this.d.gradV(split, this.oy + 381.0F, 0.8F, 46.0F, thin, none);
      this.d.alpha = old;
   }

   /** Kristalle, die oben aus dem Rahmen wachsen, in der Mitte das Zeichen. */
   private void crown(float mid, float y, double time) {
      this.d.ellipse(
         mid, y - 8.0F, 150.0F, 52.0F, new float[]{0.0F, 0.45F, 1.0F},
         new int[]{Draw.fade(Theme.on(), 0.24F * this.grow), Draw.fade(Theme.on(), 0.08F * this.grow), Theme.on() & 0xFFFFFF}
      );

      for (int i = 0; i < CROWN.length; i++) {
         float[] c = CROWN[i];
         float e = spring(this.grow * 1.7F - 0.1F - Math.abs(c[0]) * 0.0062F);
         float pulse = 0.5F + 0.5F * (float)Math.sin(time * 0.8 + i * 1.9);
         Facets.prism(this.d, mid + c[0], y + 5.0F, c[1], c[2] * e, c[3], c[4], c[5], Theme.on(), 0.16F + 0.2F * pulse, Math.min(1.0F, this.grow * 2.0F));
      }

      float e = spring(this.grow * 1.5F - 0.1F);
      if (e > 0.01F) {
         float old = this.d.alpha;
         this.d.alpha *= Math.min(1.0F, e);
         float s = 36.0F * (0.4F + 0.6F * e);
         this.d.orb(mid, y - 17.0F, 26.0F, Draw.fade(Theme.on(), 0.3F));
         Icons.mark(this.d, mid - s / 2.0F, y - 1.0F - s * 0.96F, s, Theme.on());
         this.d.alpha = old;
      }
   }

   /** Schwingt ein wenig über und kommt dann zur Ruhe. */
   private static float spring(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      float i = 1.0F - t;
      return 1.0F - i * i * i * (float)Math.cos(t * 5.2F);
   }

   /** Ein Achteck: Rechteck mit vier gleich angeschnittenen Ecken, links oben angefangen. */
   static float[][] cut(float x, float y, float w, float h, float c) {
      return Draw.normals(
         new float[][]{{x, y + c}, {x + c, y}, {x + w - c, y}, {x + w, y + c}, {x + w, y + h - c}, {x + w - c, y + h}, {x + c, y + h}, {x, y + h - c}}
      );
   }

   /** Dieselbe Linie in kurzen Stücken, damit ein Licht weich daran entlanglaufen kann. */
   private static float[][] along(float[][] p) {
      ArrayList<float[]> out = new ArrayList<>();

      for (int i = 0; i < p.length; i++) {
         float[] a = p[i];
         float[] b = p[(i + 1) % p.length];
         int n = Math.max(1, Math.round((float)Math.hypot(b[0] - a[0], b[1] - a[1]) / 22.0F));

         for (int k = 0; k < n; k++) {
            float t = (float)k / n;
            out.add(new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t});
         }
      }

      return Draw.normals(out.toArray(new float[0][]));
   }

   /** Der Rahmen im Cyber-Stil: eckig mit Kopfstück, Waben und Neonlinien. */
   private void board() {
      float x = this.ox + 90.0F;
      float y = this.oy + 61.3F;
      float w = 780.0F;
      float h = 382.7F;
      float mid = x + w / 2.0F;
      double time = System.nanoTime() / 1.0E9;
      float[][] edge = hull(x, y, w, h);
      this.d.glow(x + 8.0F, y + 8.0F, w - 16.0F, h - 14.0F, 34.0F, 44.0F, Draw.fade(Theme.second(), 0.3F));
      this.d.glow(x + 6.0F, y + 8.0F, w - 12.0F, h - 10.0F, 34.0F, 22.0F, 0x8A000000);
      float see = menu().opacity.f() / 100.0F;
      this.d.fill(mid, y + h / 2.0F, edge, (px, py) -> Draw.fade(Draw.mix(Theme.bg(), Theme.deep(), (py - y) / h), see));
      if (menu().ornament.value) {
         this.comb(x, y, w, time);
      }

      // Rand: weicher Schein, Linie und ein Licht, das langsam herumläuft
      this.d.stroke(edge, true, 5.5F, (px, py) -> Draw.fade(Theme.metal((px - x + py - y) / (w + h)), 0.13F));
      float run = (float)(time * 0.07 % 1.0);
      this.d
         .stroke(
            edge,
            true,
            1.3F,
            (px, py) -> {
               float t = (float)(Math.atan2(py - y - h / 2.0F, px - mid) / Math.PI / 2.0 + 1.0) - run;
               t = Math.abs(t - Math.round(t)) / 0.035F;
               return Draw.mix(Theme.metal((px - x + py - y) / (w + h)), -1, 0.75F * (float)Math.exp(-t * t));
            }
         );
      // Winkel in den Ecken
      int thin = Draw.fade(Theme.on(), 0.3F);
      this.d.stroke(Draw.normals(new float[][]{{x + 7.0F, y + 84.0F}, {x + 7.0F, y + 25.0F}, {x + 25.0F, y + 7.0F}, {x + 170.0F, y + 7.0F}}), false, 0.8F, (px, py) -> thin);
      this.d
         .stroke(
            Draw.normals(new float[][]{{x + w - 7.0F, y + h - 84.0F}, {x + w - 7.0F, y + h - 25.0F}, {x + w - 25.0F, y + h - 7.0F}, {x + w - 170.0F, y + h - 7.0F}}),
            false,
            0.8F,
            (px, py) -> thin
         );
      this.d.gradH(x + 34.0F, y - 1.2F, 78.0F, 2.6F, Theme.on(), Draw.fade(Theme.on(), 0.0F));
      this.d.gradH(x + w - 112.0F, y + h - 1.4F, 78.0F, 2.6F, Draw.fade(Theme.second(), 0.0F), Theme.second());

      for (int i = 0; i < 4; i++) {
         float at = x + w - 62.0F + i * 9.0F;
         this.d.poly(Draw.fade(Theme.second(), 0.3F + 0.18F * i), at, y + 12.0F, at + 4.4F, y + 12.0F, at + 1.4F, y + 17.0F, at - 3.0F, y + 17.0F);
      }

      this.d.ellipse(mid, this.oy + 58.0F, 118.0F, 42.0F, new float[]{0.0F, 0.5F, 1.0F}, new int[]{Draw.fade(Theme.on(), 0.2F), Draw.fade(Theme.second(), 0.08F), Theme.second() & 0xFFFFFF});
      this.d.orb(mid, this.oy + 45.5F, 20.0F, Draw.fade(Theme.on(), 0.16F));
      Icons.mark(this.d, mid - 13.5F, this.oy + 32.0F, 27.0F, Draw.mix(Theme.on(), -1, 0.2F));
      // Trennlinien
      float line = this.oy + 104.8F;
      this.d.gradH(x + 20.0F, line, w / 2.0F - 20.0F, 0.9F, Draw.fade(Theme.on(), 0.08F), Draw.fade(Theme.on(), 0.6F));
      this.d.gradH(mid, line, w / 2.0F - 20.0F, 0.9F, Draw.fade(Theme.second(), 0.6F), Draw.fade(Theme.second(), 0.08F));
      this.d.gradH(mid - 46.0F, line - 0.8F, 92.0F, 2.5F, Theme.on(), Theme.second());
      float split = this.ox + 389.6F;
      int soft = Draw.fade(Theme.on(), 0.4F);
      this.d.gradV(split, this.oy + 117.0F, 0.8F, 40.0F, Theme.on() & 0xFFFFFF, soft);
      this.d.rect(split, this.oy + 157.0F, 0.8F, 230.0F, soft);
      this.d.gradV(split, this.oy + 387.0F, 0.8F, 40.0F, soft, Theme.on() & 0xFFFFFF);
   }

   /** Umriss vom Cyber-Rahmen, in kurzen Stücken, damit der Verlauf am Rand weich ist. */
   private static float[][] hull(float x, float y, float w, float h) {
      float mid = x + w / 2.0F;
      float big = 22.0F;
      float small = 8.0F;
      float[][] p = new float[][]{
         {x + big, y}, {mid - 154.0F, y}, {mid - 120.0F, y - 36.0F}, {mid + 120.0F, y - 36.0F}, {mid + 154.0F, y}, {x + w - small, y}, {x + w, y + small},
         {x + w, y + h - big}, {x + w - big, y + h}, {mid + 102.0F, y + h}, {mid + 96.0F, y + h - 5.0F}, {mid - 96.0F, y + h - 5.0F}, {mid - 102.0F, y + h},
         {x + small, y + h}, {x, y + h - small}, {x, y + big}
      };
      return along(p);
   }

   /** Waben im Hintergrund, über die ab und zu ein Lichtstreifen läuft. */
   private void comb(float x, float y, float w, double time) {
      float r = 14.5F;
      float sx = r * 1.7320508F;
      float sy = r * 1.5F;
      float mid = x + w / 2.0F;
      float wave = (float)(time * 130.0 % (w + 900.0F)) - 200.0F;

      for (int row = -2; row < 7; row++) {
         float cy = y + row * sy;

         for (int i = 0; i <= w / sx; i++) {
            float cx = x + (i + (row & 1) * 0.5F) * sx;
            float deep = Math.max(0.0F, 1.0F - (cy - y + 34.0F) / 158.0F);
            float near = (cx - x + (cy - y) * 0.8F - wave) / 74.0F;
            float lit = (float)Math.exp(-near * near);
            float a = deep * (0.17F + 0.5F * lit);
            if (a < 0.01F) {
               continue;
            }

            int c = Draw.fade(Draw.mix(Theme.on(), Theme.second(), (cx - x) / w), a);
            float hx = sx / 2.0F;
            float hy = r / 2.0F;
            // Drei Kanten reichen, die anderen gehören den Nachbarn
            this.edge(cx, cy - r, cx + hx, cy - hy, c, x, y, w, mid);
            this.edge(cx + hx, cy - hy, cx + hx, cy + hy, c, x, y, w, mid);
            this.edge(cx + hx, cy + hy, cx, cy + r, c, x, y, w, mid);
            int id = i * 37 + row * 101;
            float lot = (float)Math.abs(Math.sin(id * 12.9898) * 43758.547 % 1.0);
            if (lot > 0.9F && row > 0 && cx > x + 30.0F && cx < x + w - 30.0F) {
               float pulse = 0.5F + 0.5F * (float)Math.sin(time * 0.9 + lot * 90.0F);
               this.d
                  .poly(
                     Draw.fade(c, 0.42F * pulse), cx, cy - r + 1.6F, cx + hx - 1.4F, cy - hy + 0.8F, cx + hx - 1.4F, cy + hy - 0.8F, cx, cy + r - 1.6F, cx - hx + 1.4F, cy + hy - 0.8F, cx - hx + 1.4F, cy - hy + 0.8F
                  );
            }
         }
      }
   }

   private void edge(float x0, float y0, float x1, float y1, int c, float x, float y, float w, float mid) {
      if (Math.min(x0, x1) > x + 10.0F && Math.max(x0, x1) < x + w - 10.0F && y0 > top(x0, mid, y) + 4.0F && y1 > top(x1, mid, y) + 4.0F) {
         this.d.line(x0, y0, x1, y1, 0.7F, c);
      }
   }

   /** Oberkante vom Cyber-Rahmen an dieser Stelle. */
   private static float top(float px, float mid, float y) {
      float q = Math.abs(px - mid);
      return q > 154.0F ? y : (q > 120.0F ? y - 36.0F * (154.0F - q) / 34.0F : y - 36.0F);
   }

   private void header() {
      if (Theme.cyber()) {
         float wide = this.d.neon("CYBER CLIENT", this.ox + 480.0F, this.oy + 77.0F, Draw.Font.TITLE, 2.0F) / 2.0F + 13.0F;

         for (int i = 0; i < 3; i++) {
            float at = wide + i * 8.0F;
            float cy = this.oy + 77.0F;
            float mid = this.ox + 480.0F;
            this.d.poly(Draw.fade(Theme.on(), 0.75F - 0.22F * i), mid - at + 2.0F, cy - 4.5F, mid - at + 5.6F, cy - 4.5F, mid - at + 1.2F, cy + 4.5F, mid - at - 2.4F, cy + 4.5F);
            this.d.poly(Draw.fade(Theme.second(), 0.75F - 0.22F * i), mid + at - 1.2F, cy - 4.5F, mid + at + 2.4F, cy - 4.5F, mid + at - 2.0F, cy + 4.5F, mid + at - 5.6F, cy + 4.5F);
         }
      } else if (Theme.sand()) {
         this.d.text(Theme.brand(), this.ox + 480.0F, this.oy + 76.0F, Draw.Font.TITLE, Theme.head(), 0.5F);
      } else {
         this.d.neon("METHOD CLIENT", this.ox + 480.0F, this.oy + 84.0F, Draw.Font.TITLE, 3.0F);
      }

      boolean var1 = ServerGate.allowed();
      boolean var2 = mc.level == null || ServerGate.singleplayer();
      String var3 = ServerGate.address();
      float var4 = this.ox + 112.0F;
      float var5 = this.oy + 84.0F;
      String var6 = mc.level == null
         ? Lang.t("Hauptmenü")
         : (
            var2
               ? Lang.t("Einzelspieler")
               : (var1 ? (var3 == null ? Lang.t("Server") : var3) : Lang.f("%s: nur Anzeigen", var3 == null ? Lang.t("Server") : var3))
         );
      int var7 = var1 ? -6501489 : -998308;
      this.d.orb(var4 + 3.0F, var5, 9.0F, Draw.fade(var7, 0.4F));
      this.d.pearl(var4 + 3.0F, var5, 2.8F, var7);
      var6 = this.d.clip(var6, 190.0F, B);
      float var8 = this.d.width(var6, B) + 14.0F;
      boolean var9 = this.hover(var4 - 4.0F, var5 - 10.0F, var8 + 8.0F, 20.0F);
      this.d.text(var6, var4 + 12.0F, var5, B, var9 ? Theme.text() : Draw.mix(Theme.text(), Theme.muted(), 0.45F));
      if (var9) {
         this.tip(
            Lang.t(
               var1
                  ? "Hier laufen alle Module. Auf 2b2t auch, auf anderen Servern nach der Warnung."
                  : "Auf diesem Server laufen nur Design und Anzeigen."
            )
         );
      }

      this.click(var4 - 4.0F, var5 - 10.0F, var8 + 8.0F, 20.0F, (var1x, var2x, var3x) -> {
         sound(1.0F);
         this.jump(Modules.get(Client.Servers.class));
      });
      float var10 = this.ox + 666.7F;
      float var11 = 181.3F;
      boolean var12 = this.hover(var10, var5 - 12.0F, var11, 24.0F);
      this.d.icon(Icons.SEARCH, var10, var5 - 6.0F, 12.0F, 1.0F, !this.searching && !var12 ? Theme.muted() : Theme.on());
      this.d
         .line(var10, this.oy + 94.7F, var10 + var11, this.oy + 94.7F, this.searching ? 1.1F : 0.8F, this.searching ? Theme.on() : Draw.fade(Theme.on(), 0.6F));
      this.search.draw(this.d, var10 + 18.0F, var5, var11 - 34.0F, B, Theme.text(), this.searching, Lang.t("Modul oder Einstellung suchen"));
      this.click(var10, var5 - 12.0F, var11, 24.0F, (var2x, var3x, var4x) -> {
         this.stop();
         if (var2x == 1) {
            this.query("");
         }

         this.searching = true;
         this.search.click(this.d, var3x - var10 - 18.0F, B);
      });
      if (!this.search.text.isEmpty()) {
         boolean var13 = this.hover(var10 + var11 - 14.0F, var5 - 7.0F, 14.0F, 14.0F);
         this.d.icon(Icons.CROSS, var10 + var11 - 12.0F, var5 - 5.5F, 11.0F, 1.0F, var13 ? Theme.on() : Theme.muted());
         this.click(var10 + var11 - 14.0F, var5 - 7.0F, 14.0F, 14.0F, (var1x, var2x, var3x) -> {
            sound(1.0F);
            this.query("");
         });
      }
   }

   static String norm(String var0) {
      return var0.toLowerCase(Locale.ROOT).replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss").replace("-", "").replace(" ", "");
   }

   private void query(String var1) {
      this.search.set(var1);
      this.list.to(0.0F);
   }

   private List<ClickGui.Found> found() {
      String var1 = norm(this.search.text.trim());
      String var2 = var1 + cat + Lang.german() + menu().language.value + Theme.style();
      if (var2.equals(this.foundFor)) {
         return this.found;
      }

      this.foundFor = var2;
      ArrayList var3 = new ArrayList();

      for (Module var5 : Modules.ALL) {
         if (!var1.isEmpty()) {
            String var6 = norm(var5.title());
            String var7 = norm(var5.name);
            if (var6.startsWith(var1) || var7.startsWith(var1)) {
               var3.add(new ClickGui.Found(var5, null, 0));
            } else if (var6.contains(var1) || var7.contains(var1)) {
               var3.add(new ClickGui.Found(var5, null, 1));
            } else if (norm(var5.words).contains(var1)) {
               var3.add(new ClickGui.Found(var5, null, 2));
            } else if (norm(var5.text()).contains(var1)) {
               var3.add(new ClickGui.Found(var5, null, 3));
            } else {
               String var8 = null;
               Iterator var9 = var5.settings.iterator();

               while (true) {
                  if (var9.hasNext()) {
                     Setting var10 = (Setting)var9.next();
                     if (var10 instanceof Setting.Header) {
                        continue;
                     }

                     if (!norm(var10.title()).contains(var1) && !norm(var10.name).contains(var1)) {
                        if (var10 instanceof Setting.Mode var11) {
                           for (String var15 : var11.options) {
                              if (norm(Lang.t(var15)).contains(var1)) {
                                 var8 = var10.title() + ": " + Lang.t(var15);
                                 break;
                              }
                           }
                        }

                        if (var8 == null) {
                           continue;
                        }
                     } else {
                        var8 = var10.title();
                     }
                  }

                  if (var8 != null) {
                     var3.add(new ClickGui.Found(var5, var8, 4));
                  }
                  break;
               }
            }
         } else if (in(var5, cat)) {
            var3.add(new ClickGui.Found(var5, null, 0));
         }
      }

      var3.sort(Comparator.comparingInt(ClickGui.Found::rank));
      return this.found = var3;
   }

   private void jump(Module var1) {
      this.stop();
      this.query("");
      cat = var1.category;
      sel = var1;
      this.detail.pos = this.detail.target = 0.0F;
   }

   private void modules() {
      boolean var1 = !this.search.text.isBlank();
      List<ClickGui.Found> var2 = this.found();
      float left = this.ox + 101.3F;
      float var4 = 282.7F;
      float var5 = this.oy + 145.3F;
      float var6 = 285.4F;
      float var7 = 34.67F;
      String var8 = var1 ? Lang.t("Suche") : cat.title();
      String var9 = var1 ? Lang.f(var2.size() == 1 ? "%s Treffer (einer)" : "%s Treffer", var2.size()) : cat.desc();
      this.d.text(var8, left + 10.7F, this.oy + 128.5F, H, Theme.head());
      float var10 = this.d.width(var8, H);
      this.d.text(this.d.clip(var9, var4 - var10 - 34.0F, B), left + 20.0F + var10, this.oy + 130.5F, B, Theme.muted());
      this.clip(left, var5, var4, var6);
      float var11 = var5 - this.list.pos;
      boolean var12 = ServerGate.allowed();
      float old = this.d.alpha;

      for (ClickGui.Found var14 : var2) {
         Module var15 = var14.m;
         var15.switchAnim = this.anim(var15.switchAnim, var15.enabled());
         if (this.visible(var11, var7)) {
            // Nach dem Wechsel schieben sich die Zeilen nacheinander herein
            float in = ease(this.fresh * 1.9F - Math.max(0.0F, (var11 - var5) / var7) * 0.1F);
            this.d.alpha = old * in;
            float var3 = left + (1.0F - in) * 20.0F;
            boolean var16 = this.hover(var3, var11, var4, var7);
            boolean var17 = var15.switchAnim > 0.5F;
            var15.hoverAnim = this.anim(var15.hoverAnim, var16);
            if (var15 == sel) {
               this.chosen(var3, var11, var4, var7);
            } else if (var15.hoverAnim > 0.0F) {
               this.d.gradH(var3, var11, var4, var7, Draw.fade(Theme.on(), 0.09F * var15.hoverAnim), Draw.fade(Theme.on(), 0.0F));
               if (Theme.method()) {
                  this.d.poly(Draw.fade(Theme.on(), 0.8F * var15.hoverAnim), var3, var11 + var7 * 0.28F, var3 + 3.0F * var15.hoverAnim, var11 + var7 * 0.5F, var3, var11 + var7 * 0.72F);
               }
            }

            this.flash(var3, var11, var4, var7, var15.switchAnim, var15.enabled());

            this.d.rect(var3 + 8.0F, var11 + var7 - 0.5F, var4 - 16.0F, 0.5F, Draw.fade(Theme.line(), 0.6F));
            float var18 = var3 + var4 - 12.0F;
            if (var15.switchable) {
               if (var15.opens()) {
                  this.play(var18 - 14.0F, var11 + var7 / 2.0F, this.hover(var18 - 33.0F, var11, 40.0F, var7) ? 1.0F : 0.45F * var15.hoverAnim);
               } else {
                  this.d.toggle(var18 - 28.0F, var11 + var7 / 2.0F, 28.0F, var15.switchAnim, Theme.on());
               }

               this.click(var18 - 33.0F, var11, 40.0F, var7, (var2x, var3x, var4x) -> {
                  if (var2x == 0) {
                     sound(var15.enabled() ? 0.85F : 1.15F);
                     var15.toggle();
                  } else {
                     this.pick(var15);
                  }
               });
               var18 -= 38.0F;
            }

            boolean var19 = var15.favorite;
            {
               float var20 = var18 - 6.0F;
               float var21 = var11 + var7 / 2.0F;
               boolean var22 = this.hover(var18 - 14.0F, var11, 16.0F, var7);
               float[][] var23 = star(var20, var21, var22 ? 5.6F : 5.0F);
               if (var19) {
                  this.d.fill(var20, var21, var23, (var1x, var2x) -> var22 ? Theme.head() : Theme.on());
               } else {
                  this.d.stroke(var23, true, 0.9F, (var1x, var2x) -> Draw.fade(Theme.on(), var22 ? 0.95F : (var16 ? 0.55F : 0.22F)));
               }

               if (var22) {
                  this.tip(Lang.t(var19 ? "Aus den Favoriten nehmen" : "Zu den Favoriten"));
               }
            }

            float starX = var18 - 14.0F;
            var18 -= 16.0F;
            if (!var15.key.none()) {
               String var25 = this.d.clip(var15.key.text(), 70.0F, S);
               this.d.text(var25, var18, var11 + var7 / 2.0F, S, Draw.mix(Theme.second(), Theme.muted(), 0.4F), 1.0F);
               var18 -= this.d.width(var25, S) + 8.0F;
            }

            if (!var15.harmless && !var12) {
               this.d.pearl(var18 - 3.0F, var11 + var7 / 2.0F, 2.4F, -998308);
               if (this.hover(var18 - 9.0F, var11, 12.0F, var7)) {
                  this.tip(Lang.t("Läuft auf diesem Server nicht"));
               }

               var18 -= 12.0F;
            }

            float var26 = var3 + 10.7F + 1.5F * var15.hoverAnim;
            this.d
               .text(this.d.clip(var15.title(), var18 - var26, N), var26, var11 + 12.2F, N, var17 ? Theme.head() : Draw.mix(Theme.text(), Theme.muted(), 0.5F));
            this.d
               .text(
                  this.d.clip(var14.why != null ? var14.why : var15.text(), var18 - var26 - 2.0F, S),
                  var26,
                  var11 + 24.6F,
                  S,
                  var14.why != null ? Draw.mix(Theme.on(), Theme.muted(), 0.35F) : Theme.muted()
               );
            this.click(var3, var11, var4 - (var15.switchable ? 46 : 0), var7, (var2x, var3x, var4x) -> {
               // Ein Spiel startet auch der zweite Klick auf seine Zeile
               if (var15.switchable && (var2x == 1 || var2x == 0 && var15.opens() && var15 == sel)) {
                  sound(var15.enabled() ? 0.85F : 1.15F);
                  var15.toggle();
               } else {
                  sound(1.0F);
                  this.pick(var15);
               }
            });
            // Nach der Zeile eintragen: der zuletzt eingetragene Bereich bekommt den Klick.
            this.click(starX, var11, 16.0F, var7, (var2x, var3x, var4x) -> {
               if (var2x == 0) {
                  sound(var15.favorite ? 0.85F : 1.15F);
                  methodclient.util.Favorites.toggle(var15);
                  this.foundFor = null;
               } else {
                  this.pick(var15);
               }
            });
         }

         var11 += var7;
      }

      this.d.alpha = old;
      this.unclip();
      if (var2.isEmpty() && !var1 && cat == Category.FAVORITES) {
         this.d.text(Lang.t("Noch keine Favoriten"), left + var4 / 2.0F, var5 + 60.0F, N, Theme.muted(), 0.5F);
         this.d.text(Lang.t("Fahr über ein Modul und klick auf den Stern"), left + var4 / 2.0F, var5 + 76.0F, B, Theme.dim(), 0.5F);
      } else if (var2.isEmpty()) {
         this.d.text(Lang.t("Nichts gefunden"), left + var4 / 2.0F, var5 + 60.0F, N, Theme.muted(), 0.5F);
         this.d.text(Lang.t("Probier ein anderes Wort, deutsch oder englisch"), left + var4 / 2.0F, var5 + 76.0F, B, Theme.dim(), 0.5F);
      }

      this.edges(left, var5, var4, var6, this.list);
      this.list.end(var2.size() * var7, var6, this.dt);
      this.list.bar(this.d, left + var4 + 1.0F, var5 + 2.0F, var6 - 4.0F);
   }

   /** Der kleine Knopf zum Starten, den ein Spiel statt des Schalters hat. */
   private void play(float x, float y, float lit) {
      this.d.round(x - 14.0F, y - 9.0F, 28.0F, 18.0F, 5.0F, Draw.mix(Theme.field(), Theme.on(), 0.1F + 0.75F * lit));
      this.d.border(x - 13.6F, y - 8.6F, 27.2F, 17.2F, 5.0F, 0.8F, Draw.fade(Theme.on(), 0.45F + 0.55F * lit));
      int c = lit > 0.7F ? Theme.on(Theme.on()) : Theme.on();
      this.d.poly(c, x - 3.4F, y - 4.8F, x + 5.2F, y, x - 3.4F, y + 4.8F);
   }

   /** Der große Knopf zum Starten bei einem Spiel. */
   private void start(Module m, float x, float y, float w) {
      float h = 38.0F;
      boolean over = this.hover(x, y, w, h);
      float wave = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() % 2400L / 2400.0 * Math.PI * 2.0);
      int a = Theme.method() ? Theme.plate() : Draw.mix(Theme.bg(), Theme.on(), 0.4F);
      int low = Draw.mix(a, Theme.on(), over ? 0.42F : 0.14F), high = Draw.mix(a, Theme.on(), over ? 0.66F : 0.34F);
      this.d.glow(x + 4.0F, y + 4.0F, w - 8.0F, h - 8.0F, 8.0F, 12.0F + 4.0F * wave, Draw.fade(Theme.on(), over ? 0.4F : 0.12F + 0.1F * wave));
      this.d.roundV(x, y, w, h, 8.0F, high, low);
      this.d.frame(x + 0.6F, y + 0.6F, w - 1.2F, h - 1.2F, 8.0F, 1.1F, over ? 1.0F : 0.8F);
      String t = Lang.t("Spielen");
      int c = Theme.on(low);
      float cx = x + w / 2.0F, cy = y + h / 2.0F, half = this.d.width(t, H) / 2.0F;
      this.d.text(t, cx + 9.0F, cy, H, c, 0.5F);
      this.d.poly(c, cx - half - 8.0F, cy - 6.5F, cx - half + 3.5F, cy, cx - half - 8.0F, cy + 6.5F);
      this.click(x, y, w, h, (b, p, q) -> {
         sound(1.15F);
         m.toggle();
      });
   }

   /** Das angewählte Modul: links eine Spitze, darüber zwei schräge helle Flächen. */
   private void chosen(float x, float y, float w, float h) {
      if (!Theme.method()) {
         this.d.gradH(x, y, w, h, Draw.fade(Theme.on(), 0.2F), Draw.fade(Theme.on(), 0.02F));
         this.d.gradV(x, y, 1.6F, h, Theme.metal(0.0F), Theme.metal(0.5F));
         return;
      }

      // Die gewählte Farbe selbst, nach rechts läuft sie aus
      this.d.gradH(x, y, w * 0.62F, h, Draw.fade(Theme.plate(), 0.92F), Draw.fade(Theme.plate(), 0.5F));
      this.d.gradH(x + w * 0.62F, y, w * 0.38F, h, Draw.fade(Theme.plate(), 0.5F), Draw.fade(Theme.plate(), 0.1F));

      this.d.poly(Draw.fade(Theme.facet(0.9F), 0.09F), x, y, x + 46.0F, y, x + 24.0F, y + h, x, y + h);
      this.d.poly(Draw.fade(Theme.facet(0.8F), 0.045F), x + 46.0F, y, x + 96.0F, y, x + 74.0F, y + h, x + 24.0F, y + h);
      this.d.glow(x - 1.0F, y + 6.0F, 2.0F, h - 12.0F, 1.0F, 9.0F, Draw.fade(Theme.on(), 0.4F));
      this.d.poly(Theme.facet(0.92F), x, y + 2.0F, x + 4.4F, y + h * 0.44F, x, y + h * 0.44F);
      this.d.poly(Theme.facet(0.52F), x, y + h * 0.44F, x + 4.4F, y + h * 0.44F, x, y + h - 2.0F);
   }

   /** Ein schräger Glanz läuft über die Zeile, während der Schalter umlegt. */
   private void flash(float x, float y, float w, float h, float t, boolean on) {
      float k = 4.0F * t * (1.0F - t);
      if (k > 0.03F && Theme.method()) {
         float at = x + w * (on ? t : 1.0F - t);
         int c = Draw.fade(Theme.facet(0.95F), 0.3F * k), z = c & 0xFFFFFF;
         float l = Math.max(x, at - 74.0F), m = Math.max(x, Math.min(x + w, at)), r = Math.min(x + w, at + 16.0F);
         this.d.quad(l, y, z, l, y + h, z, Math.max(x, m - 9.0F), y + h, c, m, y, c);
         this.d.quad(m, y, c, Math.max(x, m - 9.0F), y + h, c, Math.max(x, r - 9.0F), y + h, z, r, y, z);
      }
   }

   private void edges(float var1, float var2, float var3, float var4, Scroll var5) {
      float var6 = Math.min(1.0F, var5.pos / 12.0F);
      float var7 = Math.min(1.0F, (var5.max - var5.pos) / 12.0F);
      float var8 = this.oy + 61.3F;
      int var9 = Draw.mix(Theme.bg(), Theme.deep(), (var2 - var8) / 382.7F);
      int var10 = Draw.mix(Theme.bg(), Theme.deep(), (var2 + var4 - var8) / 382.7F);
      if (var6 > 0.01F) {
         this.d.gradV(var1, var2, var3, 14.0F, Draw.fade(var9, var6), Draw.fade(var9, 0.0F));
      }

      if (var7 > 0.01F) {
         this.d.gradV(var1, var2 + var4 - 16.0F, var3, 16.0F, Draw.fade(var10, 0.0F), Draw.fade(var10, var7));
      }
   }

   private void pick(Module var1) {
      if (sel != var1) {
         this.stop();
         sel = var1;
         this.detail.pos = this.detail.target = 0.0F;
         this.detailFresh = 0.0F;
      }
   }

   private void settings() {
      Module var1 = sel;
      float in = ease(this.detailFresh);
      float old = this.d.alpha;
      this.d.alpha *= in;
      float var2 = this.ox + 406.7F + (1.0F - in) * 16.0F;
      float var3 = 441.3F;
      float var4 = this.oy + 128.5F;
      boolean var5 = var1.allowed();
      String var6 = !var1.switchable || var1.opens()
         ? ""
         : (
            !var1.enabled()
               ? Lang.t("Aus")
               : (!var5 ? Lang.t("Hier gesperrt") : (mc.level != null && !var1.active() ? Lang.t("Wartet auf Bedingung") : Lang.t("Eingeschaltet")))
         );
      float var7 = this.d.width(var6, B);
      this.d.text(this.d.clip(var1.title(), var3 - var7 - 40.0F, H), var2, var4, H, Theme.head());
      boolean var8 = this.hover(var2 + var3 - 13.0F, var4 - 7.0F, 14.0F, 14.0F);
      this.d.icon(Icons.RESET, var2 + var3 - 12.0F, var4 - 5.5F, 11.0F, 1.0F, var8 ? Theme.on() : Theme.dim());
      if (var8) {
         this.tip(Lang.t("Alles in diesem Modul zurücksetzen"));
      }

      this.click(var2 + var3 - 13.0F, var4 - 7.0F, 14.0F, 14.0F, (var2x, var3x, var4x) -> {
         sound(0.8F);
         this.stop();
         var1.reset();
      });
      boolean var9 = var1.switchable && this.hover(var2 + var3 - 22.0F - var7, var4 - 8.0F, var7 + 4.0F, 16.0F);
      this.d.text(var6, var2 + var3 - 20.0F, var4 + 1.0F, B, var1.enabled() ? (var5 ? Theme.on() : -998308) : (var9 ? Theme.text() : Theme.muted()), 1.0F);
      if (var1.switchable && !var1.opens()) {
         this.click(var2 + var3 - 22.0F - var7, var4 - 8.0F, var7 + 4.0F, 16.0F, (var1x, var2x, var3x) -> {
            sound(var1.enabled() ? 0.85F : 1.15F);
            var1.toggle();
         });
      }

      var4 += 19.5F;
      List var10 = this.d.wrap(var1.text(), var3 - 6.0F, B);

      for (int var11 = 0; var11 < Math.min(3, var10.size()); var11++) {
         this.d.text((String)var10.get(var11), var2, var4, B, Draw.mix(Theme.muted(), Theme.text(), 0.25F));
         var4 += 12.5F;
      }

      var4 += 3.5F;
      float var22 = var2;
      if (var1.hasLevels() || var1.hasVanilla()) {
         String[] var13 = new String[]{"Ruhig", "Schnell", "Maximum", "Vanilla"};
         String[] var14 = new String[]{"Vorsichtige Werte, sieht normal aus", "Deutlich schneller", "Alles auf Anschlag, fällt sofort auf", "Reichweite und Co. wie im normalen Spiel, nur das Tempo ist schneller"};
         this.d.text(Lang.t("Stil"), var2, var4 + 10.5F, B, Theme.muted());
         var22 = var2 + (this.d.width(Lang.t("Stil"), B) + 8.0F);

         for (int var15 = var1.hasLevels() ? 0 : Setting.VANILLA; var15 < (var1.hasVanilla() ? 4 : 3); var15++) {
            int var16 = var15;
            if (!var1.differs(var15)) {
               continue;
            }

            var22 += this.chip(var22, var4, 21.0F, Lang.t(var13[var15]), F, var1.atLevel(var15) ? 2 : 0, var14[var15], (var2x, var3x, var4x) -> {
               sound(1.0F);
               var1.level(var16);
            }) + 6.0F;
         }
      }

      if (var1.switchable) {
         this.keys(var1.key, var2 + var3, var4, var3 - (var22 - var2) - 14.0F);
      }

      var4 += !var1.switchable && !var1.hasLevels() && !var1.hasVanilla() ? 0.0F : 28.0F;
      this.d.gradH(var2, var4, var3, 0.7F, Draw.fade(Theme.on(), 0.45F), Draw.fade(Theme.on(), 0.1F));
      var4++;
      if (var1.needsKey() && !var1.settings.isEmpty()) {
         boolean var23 = this.hover(var2, var4 + 5.0F, var3, 18.0F);
         this.d.round(var2, var4 + 5.0F, var3, 18.0F, 4.0F, Draw.fade(-998308, var23 ? 0.22F : 0.14F));
         this.d.pearl(var2 + 10.0F, var4 + 14.0F, 2.6F, -998308);
         this.d.text(Lang.t("Dieses Makro braucht noch eine Taste. Hier klicken zum Belegen."), var2 + 18.0F, var4 + 14.2F, B, Theme.text());
         this.click(var2, var4 + 5.0F, var3, 18.0F, (var2x, var3x, var4x) -> {
            for (Setting var6x : var1.settings) {
               if (var6x instanceof Setting.Key var7x) {
                  sound(1.0F);
                  this.listen(var7x, -1);
                  this.detail.to(0.0F);
                  break;
               }
            }
         });
         var4 += 24.0F;
      }

      float var24 = this.oy + 433.0F;
      float var25 = var24 - var4;
      this.clip(var2 - 4.0F, var4, var3 + 8.0F, var25);
      this.cx0 = var2;
      this.cw = (var3 - 9.0F - 24.0F) / 2.0F;
      this.rowY = var4 + 7.0F - this.detail.pos;
      this.rowH = 0.0F;
      this.col = 0;
      float var26 = this.rowY;
      boolean var27 = var1.more || !this.search.text.isBlank();
      if (var1.opens() && this.visible(this.rowY, 46.0F)) {
         this.start(var1, var2, this.rowY + 4.0F, var3 - 9.0F);
      }

      if (var1.opens()) {
         this.rowY += 56.0F;
         String best = var1.info();
         if (!best.isEmpty()) {
            this.d.text(best, var2 + (var3 - 9.0F) / 2.0F, this.rowY + 4.0F, B, Theme.muted(), 0.5F);
            this.rowY += 20.0F;
         }
      }

      boolean var28 = this.block(var1.settings, var3 - 9.0F, var27 ? null : var1.hidden());
      if (!var28 && !var1.opens()) {
         this.d.text(Lang.t("Dieses Modul hat keine eigenen Einstellungen."), var2, this.rowY + 8.0F, B, Theme.muted());
         this.rowY += 22.0F;
      }

      if (this.search.text.isBlank()) {
         this.moreRow(var1, var3 - 9.0F);
      }

      if (var1.switchable && !var1.opens() || var1.category == Category.HUD) {
         this.block(var1.general, var3 - 9.0F, null);
      }

      this.flush();
      float var17 = this.rowY - var26 + 14.0F;
      this.unclip();
      this.edges(var2 - 4.0F, var4, var3 + 2.0F, var25, this.detail);
      this.detail.end(var17, var25, this.dt);
      this.detail.bar(this.d, var2 + var3 - 1.0F, var4 + 4.0F, var25 - 8.0F);
      this.d.alpha = old;
   }

   private void flush() {
      if (this.col == 1) {
         this.rowY = this.rowY + this.rowH;
      }

      this.col = 0;
      this.rowH = 0.0F;
   }

   private boolean block(List<Setting> var1, float var2, Set<Setting> var3) {
      boolean var4 = false;
      boolean var5 = true;
      Object var6 = null;

      for (int var7 = 0; var7 < var1.size(); var7++) {
         Setting var8 = (Setting)var1.get(var7);
         if (var3 == null || !var3.contains(var8)) {
            if (var8 instanceof Setting.Header var9) {
               boolean var12 = false;

               for (int var14 = var7 + 1; var14 < var1.size() && !(var1.get(var14) instanceof Setting.Header); var14++) {
                  var12 |= ((Setting)var1.get(var14)).visible() && (var3 == null || !var3.contains(var1.get(var14)));
               }

               var5 = var9.open && var12;
               if (var12) {
                  this.flush();
                  var9.anim = this.anim(var9.anim, var9.open);
                  var4 = true;
                  this.header(var9, var2);
               }
            } else if (var8.visible()) {
               var4 = true;
               if (var5) {
                  boolean var10 = var8 instanceof Setting.Mode
                     || var8 instanceof Setting.Listing
                     || var8 instanceof Setting.Pick
                     || var8 instanceof Setting.Str
                     || var8 instanceof Setting.Key var11 && var11.binds.size() > 1;
                  if (var10) {
                     this.flush();
                     this.rowY = this.rowY + this.wide(var8, this.cx0, this.rowY, var2);
                  } else {
                     float var13 = this.small(var8, this.cx0 + this.col * (this.cw + 24.0F), this.rowY, this.cw);
                     this.rowH = Math.max(this.rowH, var13);
                     if (this.col == 1) {
                        this.rowY = this.rowY + this.rowH;
                        this.col = 0;
                        this.rowH = 0.0F;
                     } else {
                        this.col = 1;
                     }
                  }
               }
            }
         }
      }

      this.flush();
      return var4;
   }

   private void moreRow(Module var1, float var2) {
      int var3 = 0;

      for (Setting var5 : var1.hidden()) {
         if (!(var5 instanceof Setting.Header) && var5.visible()) {
            var3++;
         }
      }

      if (var3 != 0) {
         this.flush();
         float var11 = this.rowY + 4.0F;
         if (this.visible(var11, 20.0F)) {
            boolean var12 = this.hover(this.cx0 - 2.0F, var11, var2 + 4.0F, 19.0F);
            this.d.round(this.cx0 - 2.0F, var11, var2 + 4.0F, 19.0F, 5.0F, Draw.fade(Theme.on(), var12 ? 0.2F : 0.1F));
            int var6 = Draw.mix(Theme.on(), Theme.head(), var12 ? 0.75F : 0.4F);
            String var7 = var1.more ? Lang.t("Weniger Einstellungen") : Lang.f("Mehr Einstellungen (%s)", var3);
            float var8 = this.cx0 + 6.0F;
            float var9 = var11 + 10.0F;
            float var10 = var1.more ? -1.7F : 1.7F;
            this.d.stroke(new float[][]{{var8 - 3.2F, var9 - var10}, {var8, var9 + var10}, {var8 + 3.2F, var9 - var10}}, false, 1.1F, (var1x, var2x) -> var6);
            this.d.text(var7, this.cx0 + 15.0F, var11 + 10.0F, N, var6);
            this.click(this.cx0 - 2.0F, var11, var2 + 4.0F, 19.0F, (var1x, var2x, var3x) -> {
               sound(1.0F);
               var1.more = !var1.more;
            });
         }

         this.rowY += 27.0F;
      }
   }

   private void header(Setting.Header var1, float var2) {
      float var3 = this.rowY + 3.0F;
      if (this.visible(var3, 20.0F)) {
         boolean var4 = this.hover(this.cx0 - 2.0F, var3, var2 + 4.0F, 19.0F);
         String var5 = var1.title();
         int var6 = Draw.mix(Theme.on(), Theme.head(), var4 ? 0.7F : 0.2F);
         float var7 = -90.0F + 90.0F * var1.anim;
         float var8 = this.cx0 + 4.0F;
         float var9 = var3 + 10.0F;
         float var10 = (float)Math.cos(Math.toRadians(var7)) * 3.2F;
         float var11 = (float)Math.sin(Math.toRadians(var7)) * 3.2F;
         this.d
            .stroke(
               new float[][]{
                  {var8 - var10 + var11 * 0.55F, var9 - var11 - var10 * 0.55F},
                  {var8 - var11 * 0.55F, var9 + var10 * 0.55F},
                  {var8 + var10 + var11 * 0.55F, var9 + var11 - var10 * 0.55F}
               },
               false,
               1.1F,
               (var1x, var2x) -> var6
            );
         this.d.text(var5, this.cx0 + 13.0F, var3 + 10.0F, N, var6);
         float var12 = this.cx0 + 22.0F + this.d.width(var5, N);
         this.d.gradH(var12, var3 + 10.0F, Math.max(0.0F, this.cx0 + var2 - var12), 0.7F, Draw.fade(Theme.on(), 0.42F), Draw.fade(Theme.on(), 0.0F));
         this.click(this.cx0 - 2.0F, var3, var2 + 4.0F, 19.0F, (var1x, var2x, var3x) -> {
            sound(1.0F);
            var1.open = !var1.open;
         });
      }

      this.rowY += 25.0F;
   }

   private List<String> name(Setting var1, float var2) {
      String var3 = var1.title();
      if (this.d.width(var3, B) <= var2) {
         return List.of(var3);
      } else {
         List var4 = this.d.wrap(var3, var2, B);
         if (var4.size() <= 2) {
            return var4.size() == 1 ? List.of(this.d.clip(var3, var2, B)) : var4;
         } else {
            return List.of((String)var4.get(0), this.d.clip(String.join(" ", var4.subList(1, var4.size())), var2, B));
         }
      }
   }

   private void label(Setting var1, List<String> var2, float var3, float var4, float var5, float var6) {
      if (this.hover(var3, var4, var5, var6)) {
         this.tip(var1.desc.isEmpty() ? null : Lang.t(var1.desc));
      }

      for (int var7 = 0; var7 < var2.size(); var7++) {
         this.d.text((String)var2.get(var7), var3, var4 + 7.5F + var7 * 11.5F, B, this.matches(var1) ? Theme.on() : Theme.text());
      }
   }

   private void label(Setting var1, String var2, float var3, float var4, float var5, float var6) {
      if (this.hover(var3, var4, var5, var6)) {
         this.tip(var1.desc.isEmpty() ? null : Lang.t(var1.desc));
      }

      this.d.text(var2, var3, var4 + 7.5F, B, this.matches(var1) ? Theme.on() : Theme.text());
   }

   private boolean matches(Setting var1) {
      String var2 = norm(this.search.text.trim());
      return var2.length() > 1 && (norm(var1.title()).contains(var2) || norm(var1.name).contains(var2));
   }

   private void reset(Setting var1) {
      sound(0.8F);
      this.stop();
      var1.reset();
      Config.markDirty();
   }

   private float small(Setting var1, float var2, float var3, float var4) {
      String var5 = var1 instanceof Setting.Color var6
         ? (
            var6.rainbow
               ? Lang.t("Regenbogen")
               : String.format("#%06X", var6.shown() & 16777215) + (var6.value >>> 24 < 255 ? "  " + Math.round((var6.value >>> 24) / 2.55F) + " %" : "")
         )
         : "";
      String var19 = var1 instanceof Setting.Num var7 ? var7.text() : "";

      float var20 = switch (var1) {
         case Setting.Num var10 -> this.editing == var10 ? 54.0F : this.d.width(var19, F);
         case Setting.Color var11 -> 21.0F + this.d.width(var5, S);
         case Setting.Action var12 -> this.d.width(Lang.t(var12.label), F) + 18.0F;
         case Setting.Key var13 -> 70.0F;
         default -> 25.0F;
      };
      List var21 = this.name(var1, var4 - var20 - 8.0F);
      float var22 = (var21.size() - 1) * 11.5F;
      float var23 = (var1 instanceof Setting.Num ? 28 : 23) + var22;
      float var24 = var3 + 9.5F + var22 / 2.0F;
      if (!this.visible(var3, var23)) {
         return var23;
      }

      switch (var1) {
         case Setting.Num var14:
            this.label(var1, var21, var2, var3, var4 - var20 - 6.0F, 14.0F + var22);
            if (this.editing == var14) {
               this.d.rect(var2 + var4 - var20, var3 + 14.0F, var20, 0.8F, Theme.on());
               this.edit.draw(this.d, var2 + var4 - var20 + 2.0F, var3 + 7.5F, var20 - 4.0F, F, Theme.second(), true, "");
            } else {
               boolean var27 = this.hover(var2 + var4 - var20 - 3.0F, var3, var20 + 6.0F, 14.0F);
               this.d.text(var19, var2 + var4, var3 + 7.5F, F, var27 ? Theme.on() : Theme.second(), 1.0F);
               if (var27) {
                  this.tip(Lang.t("Klicken, um einen Wert einzutippen"));
               }

               this.click(var2 + var4 - var20 - 3.0F, var3, var20 + 6.0F, 14.0F, (var2x, var3x, var4x) -> {
                  if (var2x == 1) {
                     this.reset(var14);
                  } else {
                     this.number(var14);
                  }
               });
            }

            float var28 = (float)((var14.value - var14.min) / (var14.max - var14.min));
            float var29 = var3 + 19.5F + var22;
            boolean var31 = this.hover(var2 - 4.0F, var29 - 6.5F, var4 + 8.0F, 14.0F);
            this.d.line(var2, var29, var2 + var4, var29, 1.3F, Theme.line());
            if (var28 > 0.0F) {
               this.d
                  .stroke(
                     new float[][]{{var2, var29}, {var2 + var4 * var28 / 2.0F, var29}, {var2 + var4 * var28, var29}},
                     false,
                     1.4F,
                     (var3x, var4x) -> Draw.mix(Draw.mix(Theme.on(), Theme.bg(), 0.35F), Theme.on(), (var3x - var2) / Math.max(1.0F, var4 * var28))
                  );
            }

            if (var31) {
               this.d.orb(var2 + var4 * var28, var29, 12.0F, Draw.fade(Theme.on(), 0.4F));
            }

            this.d.pearl(var2 + var4 * var28, var29, var31 ? 5.2F : 4.6F, Theme.on());
            this.drag(var2 - 5.0F, var29 - 6.5F, var4 + 10.0F, 14.0F, (var4x, var5x, var6x) -> {
               if (var4x == 1) {
                  this.reset(var14);
               } else if (var4x == 0) {
                  this.stopEdit();
                  var14.set(var14.min + (var14.max - var14.min) * Math.max(0.0F, Math.min(1.0F, (var5x - var2) / var4)));
                  Config.markDirty();
               }
            });
            break;
         case Setting.Bool var15:
            var15.anim = this.anim(var15.anim, var15.value);
            this.label(var1, var21, var2, var3 + 2.0F, var4, 18.0F + var22);
            this.d.toggle(var2 + var4 - 25.0F, var24, 25.0F, var15.anim, Theme.on());
            this.click(var2 - 2.0F, var3, var4 + 4.0F, 20.0F + var22, (var2x, var3x, var4x) -> {
               if (var2x == 1) {
                  this.reset(var15);
               } else {
                  sound(var15.value ? 0.85F : 1.15F);
                  var15.value = !var15.value;
                  Config.markDirty();
               }
            });
            break;
         case Setting.Color var16:
            this.label(var1, var21, var2, var3 + 2.0F, var4, 18.0F + var22);
            this.d.text(var5, var2 + var4 - 21.0F, var24 + 0.2F, S, Theme.muted(), 1.0F);
            boolean var30 = this.hover(var2 - 2.0F, var3, var4 + 4.0F, 20.0F + var22);
            this.swatch(var2 + var4 - 8.0F, var24, var30 ? 7.8F : 7.0F, var16.get());
            this.click(var2 - 2.0F, var3, var4 + 4.0F, 20.0F + var22, (var5x, var6x, var7x) -> {
               if (var5x == 1) {
                  this.reset(var16);
               } else {
                  sound(1.0F);
                  this.stop();
                  this.popup = new ClickGui.ColorPopup(var16, var2 + var4, var3 + 20.0F);
               }
            });
            break;
         case Setting.Key var17:
            this.label(var1, var21, var2, var3 + 2.0F, Math.max(20.0F, var4 - 80.0F), 18.0F + var22);
            this.keys(var17, var2 + var4, var24 - 10.5F, var4 - (var21.size() > 1 ? var4 - 70.0F : this.d.width((String)var21.getFirst(), B)) - 8.0F);
            break;
         case Setting.Action var18:
            this.label(var1, var21, var2, var3 + 2.0F, var4 - var20 - 4.0F, 18.0F + var22);
            this.chip(var2 + var4 - var20, var24 - 9.5F, 19.0F, Lang.t(var18.label), F, 0, null, (var2x, var3x, var4x) -> {
               sound(1.0F);
               this.stop();
               var18.run.run();
            });
            break;
         default:
      }

      return var23;
   }

   private void swatch(float var1, float var2, float var3, int var4) {
      if (var4 >>> 24 < 250) {
         this.d.circle(var1, var2, var3, -7568009);
         this.d.poly(-10791606, var1, var2, var1 + var3 * 0.95F, var2, var1 + var3 * 0.67F, var2 + var3 * 0.67F, var1, var2 + var3 * 0.95F);
         this.d.poly(-10791606, var1, var2, var1 - var3 * 0.95F, var2, var1 - var3 * 0.67F, var2 - var3 * 0.67F, var1, var2 - var3 * 0.95F);
      }

      this.d.circle(var1, var2, var3, var4);
      this.d.ring(var1, var2, var3, 1.1F, Theme.metal(0.35F));
   }

   /** Ein kleines Logo in dieser Farbe. */
   private void plate(float x, float y, float size, int c, boolean letter) {
      this.d.form(x, y, size, size, size * 0.08F, c | 0xFF000000, 2);
      if (letter) {
         Pen.M.center(this.d, x + size * 0.505F, y + size * 0.5F, size * 0.6F, Hue.of(c)[0] < 0.27 ? 0xFFB0B0B0 : Hue.dark(c | 0xFF000000, 0.08F), 1.0F);
      }
   }

   /** Der Farbwähler: das Logo in jeder Farbe zum Anklicken, ganz rechts eine eigene. */
   private float tints(Setting.Mode m, float x, float y, float w) {
      float size = 30.0F, gap = 7.0F, top = y + 18.0F;
      if (this.visible(y, 15.0F)) {
         this.label(m, m.title(), x, y, w, 14.0F);
         this.d.text(Lang.t(m.options[m.value]) + "  " + String.format("#%06X", Theme.plate() & 0xFFFFFF), x + w, y + 7.5F, S, Theme.muted(), 1.0F);
      }

      if (this.visible(top - 4.0F, size + 8.0F)) {
         for (int i = 0; i < m.options.length; i++) {
            int k = i;
            float at = x + i * (size + gap);
            boolean own = i == Theme.OWN, on = m.value == i, over = this.hover(at, top, size, size);
            float g = over || on ? 1.5F : 0.0F;
            int c = Theme.seed(i);
            if (on) {
               this.d.glow(at, top, size, size, 3.0F, 9.0F, Draw.fade(Theme.on(), 0.45F));
            }

            if (own) {
               this.rainbow(at - g, top - g, size + g * 2.0F);
               this.plate(at - g + 4.5F, top - g + 4.5F, size + g * 2.0F - 9.0F, c, false);
               this.d.icon(Icons.PLUS, at + size / 2.0F - 6.0F, top + size / 2.0F - 6.0F, 12.0F, 1.3F, Theme.on(c));
            } else {
               this.plate(at - g, top - g, size + g * 2.0F, c, true);
            }

            if (on || over) {
               this.d.border(at - g - 1.6F, top - g - 1.6F, size + g * 2.0F + 3.2F, size + g * 2.0F + 3.2F, 3.4F, on ? 1.3F : 0.9F, Draw.fade(on ? Theme.second() : Theme.on(), on ? 1.0F : 0.7F), 2);
            }

            if (over) {
               this.tip(own ? Lang.t("Eigene Farbe aussuchen, auch als Code wie #6D3301") : Lang.t(m.options[i]));
            }

            this.click(at, top, size, size, (b, mx, my) -> {
               if (b == 1) {
                  this.reset(m);
                  return;
               }

               sound(1.0F);
               this.stop();
               if (own) {
                  this.popup = new ClickGui.ColorPopup(menu().paint, x + w, top + size + 6.0F);
               }

               m.value = k;
               Config.markDirty();
            });
         }
      }

      return size + 32.0F;
   }

   /** Alle Farben einmal herum, als Rahmen für die eigene Farbe. */
   private void rainbow(float x, float y, float size) {
      int n = 6;

      for (int i = 0; i < n; i++) {
         this.d.gradH(x + size * i / n, y, size / n + 0.1F, size, Hue.rgb(0.62, 0.17, i * Math.PI * 2.0 / n), Hue.rgb(0.62, 0.17, (i + 1) * Math.PI * 2.0 / n));
      }
   }

   private float wide(Setting var1, float var2, float var3, float var4) {
      float var5 = 15.0F;
      switch (var1) {
         case Setting.Mode var7 when var7 == menu().tint:
            return this.tints(var7, var2, var3, var4);
         case Setting.Mode var8:
            if (this.visible(var3, var5)) {
               this.label(var1, var1.title(), var2, var3, var4, 14.0F);
               this.click(var2, var3, var4, 14.0F, (var2x, var3x, var4x) -> {
                  if (var2x == 1) {
                     this.reset(var8);
                  }
               });
            }

            float var9 = var2;
            float var10 = var3 + var5 + 1.0F;

            for (int var19 = 0; var19 < var8.options.length; var19++) {
               String var20 = Lang.t(var8.options[var19]);
               float var21 = this.d.width(var20, B) + 18.0F;
               if (var9 + var21 > var2 + var4 && var9 > var2) {
                  var9 = var2;
                  var10 += 23.0F;
               }

               int var22 = var19;
               if (this.visible(var10, 20.0F)) {
                  this.chip(var9, var10, 20.0F, var20, B, var8.value == var19 ? 1 : 0, null, (var3x, var4x, var5x) -> {
                     if (var3x == 1) {
                        this.reset(var8);
                     } else {
                        sound(1.0F);
                        var8.value = var22;
                        Config.markDirty();
                     }
                  });
               }

               var9 += var21 + 5.0F;
            }

            return var10 - var3 + 27.0F;
         case Setting.Listing var11:
            return this.listing(var11, var2, var3, var4);
         case Setting.Pick var12:
            if (this.visible(var3, var5)) {
               this.label(var1, var1.title(), var2, var3, var4, 14.0F);
            }

            float var13 = var2;
            float var14 = var3 + var5 + 1.0F;
            List<String> var15 = var12.options.get();
            if (var15.isEmpty()) {
               this.d.text(Lang.t("Noch nichts gespeichert"), var2, var14 + 9.0F, B, Theme.dim());
               return var5 + 25.0F;
            } else {
               for (String var25 : var15) {
                  float var26 = this.d.width(var25, B) + 18.0F;
                  if (var13 + var26 > var2 + var4 && var13 > var2) {
                     var13 = var2;
                     var14 += 23.0F;
                  }

                  if (this.visible(var14, 20.0F)) {
                     this.chip(var13, var14, 20.0F, var25, B, var25.equals(var12.last) ? 1 : 0, null, (var3x, var4x, var5x) -> {
                        sound(1.0F);
                        this.stop();
                        var12.click.accept(var25);
                     });
                  }

                  var13 += var26 + 5.0F;
               }

               return var14 - var3 + 27.0F;
            }
         case Setting.Str var16:
            if (this.visible(var3, 36.0F)) {
               this.label(var1, var1.title(), var2, var3, var4, 14.0F);
               boolean var24 = this.editing == var16;
               boolean var18 = this.hover(var2, var3 + var5, var4, 20.0F);
               this.d.round(var2, var3 + var5, var4, 19.0F, 4.0F, var24 ? Theme.field() : Draw.mix(Theme.bg(), Theme.field(), var18 ? 0.8F : 0.5F));
               this.d.border(var2 + 0.4F, var3 + var5 + 0.4F, var4 - 0.8F, 18.2F, 4.0F, 0.8F, var24 ? Theme.on() : Theme.line());
               if (var24) {
                  this.edit.draw(this.d, var2 + 9.0F, var3 + var5 + 9.8F, var4 - 18.0F, B, Theme.text(), true, "");
               } else {
                  this.d
                     .text(
                        var16.value.isEmpty() ? Lang.t("Hier klicken und tippen") : this.d.clip(var16.value, var4 - 18.0F, B),
                        var2 + 9.0F,
                        var3 + var5 + 9.8F,
                        B,
                        var16.value.isEmpty() ? Theme.dim() : Theme.text()
                     );
               }

               this.click(var2, var3 + var5, var4, 20.0F, (var3x, var4x, var5x) -> {
                  if (var3x == 1) {
                     this.reset(var16);
                  } else {
                     if (this.editing != var16) {
                        this.stop();
                        this.editing = var16;
                        this.edit = new TextBox(var16.max).set(var16.value);
                        this.apply = () -> {
                           var16.value = this.edit.text;
                           Config.markDirty();
                        };
                     }

                     this.edit.click(this.d, var4x - var2 - 9.0F, B);
                  }
               });
            }

            return 41.0F;
         case Setting.Key var17:
            if (this.visible(var3, 23.0F)) {
               this.label(var1, var1.title(), var2, var3 + 2.0F, 120.0F, 18.0F);
               this.keys(var17, var2 + var4, var3 - 1.0F, var4 - this.d.width(var1.title(), B) - 12.0F);
            }

            return 24.0F;
         default:
            return 0.0F;
      }
   }

   private float listing(Setting.Listing var1, float var2, float var3, float var4) {
      boolean var5 = var1.kind == Setting.Kind.TEXT;
      if (this.visible(var3, 15.0F)) {
         this.label(var1, var1.title(), var2, var3, var4 - 40.0F, 14.0F);
         if (!var1.ids.isEmpty()) {
            this.d.text(String.valueOf(var1.ids.size()), var2 + var4, var3 + 7.5F, S, Theme.muted(), 1.0F);
         }

         this.click(var2, var3, var4, 14.0F, (var2x, var3x, var4x) -> {
            if (var2x == 1) {
               this.reset(var1);
            }
         });
      }

      float var6 = var2;
      float var7 = var3 + 16.0F;
      int var8 = 0;

      for (String var10 : new ArrayList<>(var1.ids)) {
         if (var8++ >= 18) {
            break;
         }

         ItemStack var11 = var5 ? ItemStack.EMPTY : Things.icon(var1.kind, var10);
         String var12 = var5 ? var10 : Things.name(var1.kind, var10);
         var12 = this.d.clip(var12, var4 - 60.0F, B);
         float var13 = var5 ? 0.0F : 15.0F;
         float var14 = this.d.width(var12, B) + 26.0F + var13;
         if (var6 + var14 > var2 + var4 && var6 > var2) {
            var6 = var2;
            var7 += 24.0F;
         }

         if (this.visible(var7, 21.0F)) {
            boolean var15 = this.hover(var6, var7, var14, 21.0F);
            this.d.round(var6, var7, var14, 21.0F, 4.4F, var15 ? Draw.mix(Theme.field(), Theme.on(), 0.14F) : Theme.field());
            if (!var5) {
               if (var11.isEmpty()) {
                  this.d.pearl(var6 + 13.0F, var7 + 10.5F, 3.4F, Things.color(var10));
               } else {
                  this.d.item(var11, var6 + 7.0F, var7 + 4.0F, 13.0F);
               }
            }

            this.d.text(var12, var6 + 8.0F + var13, var7 + 10.8F, B, Theme.second());
            this.d.icon(Icons.CROSS, var6 + var14 - 14.0F, var7 + 6.5F, 8.0F, 0.9F, var15 ? -685462 : Theme.dim());
            if (var15) {
               this.tip(Lang.t("Klicken zum Entfernen"));
            }

            this.click(var6, var7, var14, 21.0F, (var2x, var3x, var4x) -> {
               sound(0.85F);
               var1.toggle(var10);
            });
         }

         var6 += var14 + 5.0F;
      }

      if (var1.ids.size() > 18) {
         String var16 = Lang.f("%s weitere", var1.ids.size() - 18);
         float var19 = this.d.width(var16, B) + 18.0F;
         if (var6 + var19 > var2 + var4 && var6 > var2) {
            var6 = var2;
            var7 += 24.0F;
         }

         if (this.visible(var7, 21.0F)) {
            this.chip(var6, var7, 21.0F, var16, B, 3, null, (var2x, var3x, var4x) -> {
               sound(1.0F);
               this.choose(var1);
            });
         }

         var6 += var19 + 5.0F;
      }

      if (var5 && this.editing == var1) {
         float var18 = 150.0F;
         if (var6 + var18 > var2 + var4 && var6 > var2) {
            var6 = var2;
            var7 += 24.0F;
         }

         this.d.round(var6, var7, var18, 21.0F, 4.4F, Theme.field());
         this.d.border(var6 + 0.4F, var7 + 0.4F, var18 - 0.8F, 20.2F, 4.4F, 0.8F, Theme.on());
         this.edit.draw(this.d, var6 + 9.0F, var7 + 10.8F, var18 - 18.0F, B, Theme.text(), true, "");
         this.click(var6, var7, var18, 21.0F, (var0, var1x, var2x) -> {});
      } else {
         String var17 = Lang.t(var5 ? "Hinzufügen" : "Auswählen");
         float var20 = this.d.width(var17, F) + 30.0F;
         if (var6 + var20 > var2 + var4 && var6 > var2) {
            var6 = var2;
            var7 += 24.0F;
         }

         if (this.visible(var7, 21.0F)) {
            boolean var21 = this.hover(var6, var7, var20, 21.0F);
            this.d.border(var6 + 0.4F, var7 + 0.4F, var20 - 0.8F, 20.2F, 4.4F, 0.9F, Draw.fade(Theme.on(), var21 ? 1.0F : 0.65F));
            if (var21) {
               this.d.round(var6, var7, var20, 21.0F, 4.4F, Draw.fade(Theme.on(), 0.12F));
            }

            this.d.icon(Icons.PLUS, var6 + 8.0F, var7 + 5.5F, 10.0F, 1.1F, Theme.on());
            this.d.text(var17, var6 + 21.0F, var7 + 10.8F, F, Theme.on());
            this.click(
               var6,
               var7,
               var20,
               21.0F,
               (var3x, var4x, var5x) -> {
                  sound(1.0F);
                  if (!var5) {
                     this.choose(var1);
                  } else {
                     this.stop();
                     this.editing = var1;
                     this.edit = new TextBox(120);
                     this.apply = () -> {
                        String var2xx = this.edit.text.trim();
                        if (!var2xx.isEmpty() && !var1.has(var2xx)) {
                           var1.toggle(
                              var1.name.equals("Freunde") || var1.name.contains("Server") && !var2xx.contains(" = ") ? var2xx.toLowerCase(Locale.ROOT) : var2xx
                           );
                        }
                     };
                  }
               }
            );
         }
      }

      return var7 - var3 + 29.0F;
   }

   private void choose(Setting.Listing var1) {
      this.stop();
      this.popup = new ClickGui.PickPopup(var1);
   }

   private float chip(float var1, float var2, float var3, String var4, Draw.Font var5, int var6, String var7, UiScreen.On var8) {
      float var9 = this.d.width(var4, var5) + 18.0F;
      boolean var10 = this.hover(var1, var2, var9, var3);
      if (var6 == 2) {
         this.d.glow(var1 + 2.0F, var2 + 2.0F, var9 - 4.0F, var3 - 4.0F, 4.0F, 8.0F, Draw.fade(Theme.on(), 0.3F));
         this.d.roundV(var1, var2, var9, var3, 4.6F, Draw.mix(Theme.on(), -1, 0.5F), Draw.mix(Theme.on(), -16777216, 0.12F));
      } else {
         this.d
            .round(
               var1,
               var2,
               var9,
               var3,
               4.6F,
               var6 == 1
                  ? Theme.second()
                  : (
                     var6 == 3
                        ? Draw.mix(Theme.bg(), Theme.field(), var10 ? 0.9F : 0.5F)
                        : (var10 ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field())
                  )
            );
      }

      this.d
         .text(
            var4,
            var1 + 9.0F,
            var2 + var3 / 2.0F + 0.4F,
            var5,
            var6 == 1 || var6 == 2 ? Theme.ink() : (var6 == 3 ? Theme.muted() : Draw.mix(Theme.text(), Theme.second(), 0.4F))
         );
      if (var10 && var7 != null) {
         this.tip(Lang.t(var7));
      }

      this.click(var1, var2, var9, var3, var8);
      return var9;
   }

   private void keys(Setting.Key var1, float var2, float var3, float var4) {
      float var5 = 21.0F;
      float var6 = var2;
      boolean var7 = var1.binds.size() < 4 && !var1.none() && this.listen != var1;
      if (var7) {
         var6 = var2 - 19.0F;
         boolean var8 = this.hover(var6, var3, 19.0F, var5);
         this.d.icon(Icons.PLUS, var6 + 5.0F, var3 + 5.5F, 10.0F, 1.1F, var8 ? Theme.on() : Theme.muted());
         if (var8) {
            this.tip(Lang.t("Noch eine Taste belegen"));
         }

         this.click(var6, var3, 19.0F, var5, (var2x, var3x, var4x) -> {
            sound(1.0F);
            this.listen(var1, -1);
         });
      }

      int var16 = this.listen == var1 && this.slot < 0 ? var1.binds.size() + 1 : Math.max(1, var1.binds.size());

      for (int var9 = var16 - 1; var9 >= 0; var9--) {
         boolean var10 = this.listen == var1 && (this.slot == var9 || this.slot < 0 && var9 == var1.binds.size());
         String var11 = var10
            ? (this.held.isEmpty() ? Lang.t("Taste drücken …") : Setting.Key.text(this.held.stream().mapToInt(Integer::intValue).toArray()) + " …")
            : (var1.none() ? Lang.t("Keine") : Setting.Key.text(var1.binds.get(var9)));
         var11 = this.d.clip(var11, Math.max(40.0F, var4 / Math.max(1, Math.min(var16, 2)) - 18.0F), F);
         float var12 = Math.max(34.0F, this.d.width(var11, F) + 16.0F);
         var6 -= var12;
         boolean var13 = this.hover(var6, var3, var12, var5);
         if (var10) {
            float var14 = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() / 180.0);
            this.d.round(var6, var3, var12, var5, 4.6F, Draw.mix(Theme.field(), Theme.on(), 0.18F + 0.14F * var14));
            this.d.border(var6 + 0.4F, var3 + 0.4F, var12 - 0.8F, var5 - 0.8F, 4.6F, 0.9F, Theme.on());
         } else {
            this.d.round(var6, var3, var12, var5, 4.6F, var13 ? Draw.mix(Theme.field(), Theme.on(), 0.16F) : Theme.field());
         }

         this.d.text(var11, var6 + var12 / 2.0F, var3 + var5 / 2.0F + 0.4F, F, var1.none() && !var10 ? Theme.muted() : Theme.second(), 0.5F);
         if (var13) {
            this.tip(
               var10
                  ? Lang.t("Tasten gleichzeitig drücken für eine Kombination. Esc bricht ab, Entf löscht.")
                  : Lang.t("Klicken zum Ändern, Rechtsklick löscht die Belegung")
            );
         }

         int var18 = var9;
         this.click(var6, var3, var12, var5, (var3x, var4x, var5x) -> {
            if (var3x == 1) {
               sound(0.8F);
               if (var18 < var1.binds.size()) {
                  var1.binds.remove(var18);
               }

               this.listen = null;
               Config.markDirty();
            } else {
               sound(1.0F);
               this.listen(var1, var1.none() ? -1 : var18);
            }
         });
         var6 -= 5.0F;
      }

      if (var1 == sel.key) {
         this.d.text(Lang.t("Taste"), var6 - 3.0F, var3 + var5 / 2.0F + 0.4F, B, Theme.muted(), 1.0F);
      }
   }

   private void niches(float var1) {
      Category[] var2 = ORDER;
      boolean var3 = !this.search.text.isBlank();

      for (int var4 = 0; var4 < var2.length; var4++) {
         Category var5 = var2[var4];
         float var6 = !Theme.method() ? ease(this.open * 1.6F - var4 * 0.07F) : spring(this.grow * 1.9F - 0.3F - Math.abs(var4 - 5.5F) * 0.075F);
         if (var6 < 0.01F) {
            continue;
         }

         // Breite dynamisch, damit auch viele Tabs vor dem Sprache-Link passen
         float var4step = Math.min(65.4F, 655.0F / var2.length);
         float var7 = this.ox + 189.3F + var4 * var4step;
         float var8 = this.oy + 450.7F + (1.0F - var6) * (Theme.method() ? 64.0F : 26.0F);
         float var9 = var4step * 0.972F;
         float var10 = 83.0F;
         boolean var11 = var5 == cat && !var3;
         boolean var12 = this.hover(var7, var8, var9, var10);
         NICHE[var4] = this.anim(NICHE[var4], var11 || var12);
         float var13 = var11 ? 1.0F : NICHE[var4] * 0.45F;
         float var14 = this.d.alpha;
         this.d.alpha *= Math.min(1.0F, var6);
         if (Theme.cyber()) {
            this.plate(var7, var8, var9 * 0.985F, var10, var13, var11);
         } else if (Theme.sand()) {
            SandLook.niche(this.d, var7, var8, var9, var10, var13, var11);
         } else {
            this.crystal(var7, var8, var9, var10, var13, var4);
         }

         float var19 = (var11 ? 0.0F : NICHE[var4]) * 1.5F;
         float var20 = 39.0F;
         Icons.category(this.d, var5, var7 + (var9 - var20) / 2.0F, var8 + 14.7F - var19, var20, Math.max(var13, NICHE[var4]));
         int var21 = 0;

         for (Module var23 : Modules.ALL) {
            if (in(var23, var5) && var23.switchable && var23.enabled()) {
               var21++;
            }
         }

         this.d
            .text(
               var5.title(), var7 + var9 / 2.0F, var8 + 62.4F, F, var11 ? Theme.head() : Draw.mix(Theme.text(), Theme.muted(), 0.5F - 0.5F * NICHE[var4]), 0.5F
            );
         if (var21 > 0) {
            this.d.text(Lang.f("%s an", var21), var7 + var9 / 2.0F, var8 + 73.2F, S, Draw.mix(Theme.on(), Theme.muted(), 0.45F), 0.5F);
         }

         this.d.alpha = var14;
         this.click(var7, var8, var9, var10, (var2x, var3x, var4x) -> {
            sound(1.0F);
            this.go(var5);
         });
      }
   }

   /** Ein Reiter im Cyber-Stil: Ecken angeschnitten, oben ein Leuchtbalken, der beim Anwählen breiter wird. */
   private void plate(float x, float y, float w, float h, float lit, boolean on) {
      float c = 10.0F;
      float[][] o = Draw.normals(new float[][]{{x + c, y}, {x + w, y}, {x + w, y + h - c}, {x + w - c, y + h}, {x, y + h}, {x, y + c}});
      if (on) {
         this.d.glow(x + 3.0F, y + 3.0F, w - 6.0F, h - 6.0F, 12.0F, 14.0F, Draw.fade(Theme.on(), 0.3F));
      }

      int low = Draw.mix(Theme.deep(), Theme.on(), 0.26F * lit);
      this.d.fill(x + w / 2.0F, y + h / 2.0F, o, (px, py) -> Draw.fade(Draw.mix(Draw.mix(Theme.bg(), Theme.raised(), lit), low, (py - y) / h), 0.96F));
      this.d.stroke(o, true, on ? 1.4F : 0.9F, (px, py) -> Draw.mix(Theme.line(), Theme.metal((px - x + py - y) / (w + h)), Math.max(lit, 0.2F)));
      float b = (w - c - 10.0F) * (0.3F + 0.7F * lit);
      float at = x + (w + c * 0.4F - b) / 2.0F;
      this.d.gradH(at, y + 5.0F, b, 2.0F, Draw.mix(Theme.line(), Theme.on(), Math.max(lit, 0.25F)), Draw.mix(Theme.line(), Theme.second(), Math.max(lit, 0.25F)));
   }

   /** Ein Reiter im Kristall-Stil: ein stehender Kristall, der beim Anwählen höher wächst und von innen leuchtet. */
   private void crystal(float x, float y, float w, float h, float lit, int i) {
      float lot = (float)Math.abs(Math.sin(i * 12.9898 + 4.1) * 43758.547 % 1.0);
      float up = y + 3.0F + 5.0F * lot - 8.0F * lit;
      float l = x + 1.2F, r = x + w - 1.2F, bw = r - l, low = y + h;
      float a = l + bw * 0.2F, b = r - bw * 0.2F;
      float tip = l + bw * (0.34F + 0.32F * (float)Math.abs(Math.sin(i * 7.77)));
      float s0 = up + 15.0F, s1 = up + 17.5F, s2 = up + 16.5F, s3 = up + 13.5F, foot = low - 4.0F;
      float[][] o = Draw.normals(new float[][]{{l, s0}, {tip, up}, {r, s3}, {r, foot}, {b, low}, {a, low}, {l, foot}});
      if (lit > 0.02F) {
         this.d.glow(x + 5.0F, up + 12.0F, w - 10.0F, low - up - 16.0F, 8.0F, 15.0F, Draw.fade(Theme.on(), 0.34F * lit));
      }

      int on = Theme.on(), bg = Theme.bg(), deep = Theme.deep();
      // Drei Seiten: links im Licht, rechts im Schatten, in der Mitte die Fläche mit Bild und Schrift
      int lt = Draw.mix(bg, Theme.facet(on, 0.62F), 0.26F + 0.42F * lit), lb = Draw.mix(deep, Theme.facet(on, 0.5F), 0.1F + 0.3F * lit);
      int mt = Draw.mix(Theme.raised(), Theme.facet(on, 0.5F), 0.1F + 0.36F * lit), mb = Draw.mix(deep, Theme.facet(on, 0.4F), 0.02F + 0.16F * lit);
      int rt = Draw.mix(bg, Theme.facet(on, 0.3F), 0.2F + 0.34F * lit), rb = Draw.mix(deep, Theme.facet(on, 0.3F), 0.04F + 0.2F * lit);
      this.d.quad(l, s0, lt, l, foot, lb, a, low, lb, a, s1, lt);
      this.d.quad(a, s1, mt, a, low, mb, b, low, mb, b, s2, mt);
      this.d.quad(b, s2, rt, b, low, rb, r, foot, rb, r, s3, rt);
      // Die Spitze
      this.d.poly(Draw.mix(bg, Theme.facet(on, 0.92F), 0.42F + 0.46F * lit), l, s0, a, s1, tip, up);
      this.d.poly(Draw.mix(bg, Theme.facet(on, 0.7F), 0.34F + 0.44F * lit), a, s1, b, s2, tip, up);
      this.d.poly(Draw.mix(bg, Theme.facet(on, 0.4F), 0.34F + 0.4F * lit), b, s2, r, s3, tip, up);
      int thin = Draw.fade(Theme.facet(on, 0.86F), 0.1F + 0.26F * lit);
      this.d.line(a, s1, a, low, 0.5F, thin, thin & 0xFFFFFF);
      this.d.line(b, s2, b, low, 0.5F, thin, thin & 0xFFFFFF);
      this.d.stroke(o, true, 0.9F + 0.4F * lit, (px, py) -> Draw.fade(Draw.mix(Theme.metal((px - x + py - up) / (w + h)), -1, 0.2F * lit), 0.42F + 0.58F * lit));
   }

   /** Der Stern für Favoriten: im Stil Method vier Spitzen wie ein Funkeln auf Glas, sonst fünf. */
   static float[][] star(float cx, float cy, float r) {
      if (!Theme.method()) {
         return SandLook.star(cx, cy, r);
      }

      float[][] p = new float[8][];

      for (int i = 0; i < 8; i++) {
         double a = (i - 2) * Math.PI / 4.0;
         float q = i % 2 == 0 ? r * 1.16F : r * 0.42F;
         p[i] = new float[]{cx + (float)Math.cos(a) * q, cy + (float)Math.sin(a) * q};
      }

      return Draw.normals(p);
   }

   private void go(Category var1) {
      this.stop();
      this.query("");
      if (cat != var1 || sel.category != var1) {
         cat = var1;
         sel = first(var1);
         this.list.pos = this.list.target = 0.0F;
         this.detail.pos = this.detail.target = 0.0F;
         this.fresh = this.detailFresh = 0.0F;
      }
   }

   private void footer() {
      float var1 = this.oy + 510.0F;
      this.d.text(MethodClient.VERSION, this.ox + 848.0F, this.oy + 112.5F, S, Draw.fade(Theme.muted(), 0.75F), 1.0F);
      this.link(
         this.ox + 134.7F,
         var1,
         Icons.MOVE,
         Lang.t("HUD verschieben"),
         Lang.t("Alle Anzeigen im Spiel verschieben, vergrößern und einzeln gestalten"),
         () -> mc.gui.setScreen(new HudEditor(this))
      );
      String style = Theme.pick("Method", "Cyber", "Allah");
      this.link(
         this.ox + 866.0F + (this.d.width(style, B) + 20.0F) / 2.0F,
         var1 - 25.0F,
         Icons.STYLE,
         style,
         Lang.t("Stil wechseln: Method, Cyber oder Allah"),
         () -> {
            menu().swap();
            this.open = this.grow = 0.0F;
         }
      );
      if (Theme.method()) {
         // Der Farbwähler, direkt erreichbar ohne lange zu suchen
         String tint = Lang.t("Farbe");
         float x = this.ox + 134.7F - (this.d.width(Lang.t("HUD verschieben"), B) - this.d.width(tint, B)) / 2.0F, w = this.d.width(tint, B) + 20.0F;
         this.link(
            x, var1 - 25.0F, null, tint, Lang.t("Andere Farbe für den ganzen Client aussuchen"), () -> this.popup = new ClickGui.ColorPopup(menu().paint, x + 206.0F - w / 2.0F, var1 - 275.0F)
         );
         this.plate(x - w / 2.0F, var1 - 32.0F, 14.0F, Theme.plate(), true);
      }

      int var2 = menu().language.value;
      String var3 = var2 == 0 ? (Lang.german() ? "Deutsch" : "English") + " (Auto)" : Lang.t(menu().language.options[var2]);
      this.link(
         this.ox + 866.0F + (this.d.width(var3, B) + 20.0F) / 2.0F,
         var1,
         Icons.GLOBE,
         var3,
         Lang.t("Sprache wechseln. Auto folgt der Sprache von Minecraft"),
         () -> {
            menu().language.value = (menu().language.value + 1) % 3;
            Config.markDirty();
         }
      );
   }

   private void link(float var1, float var2, Path var3, String var4, String var5, Runnable var6) {
      float var7 = this.d.width(var4, B);
      float var8 = var7 + 20.0F;
      boolean var9 = this.hover(var1 - var8 / 2.0F - 6.0F, var2 - 12.0F, var8 + 12.0F, 24.0F);
      if (var9) {
         this.d.round(var1 - var8 / 2.0F - 8.0F, var2 - 12.0F, var8 + 16.0F, 24.0F, 5.0F, Draw.fade(Theme.bg(), 0.75F));
      }

      if (var3 != null) {
         this.d.icon(var3, var1 - var8 / 2.0F, var2 - 7.0F, 14.0F, 1.1F, var9 ? Theme.head() : Theme.on());
      }

      this.d.shadow(var4, var1 - var8 / 2.0F + 20.0F, var2, B, var9 ? Theme.head() : Draw.mix(Theme.text(), Theme.second(), 0.4F), 0.0F);
      if (var9) {
         this.tip(var5);
      }

      this.click(var1 - var8 / 2.0F - 6.0F, var2 - 12.0F, var8 + 12.0F, 24.0F, (var2x, var3x, var4x) -> {
         sound(1.0F);
         this.stop();
         var6.run();
      });
   }

   private void number(Setting.Num var1) {
      sound(1.0F);
      this.stop();
      this.editing = var1;
      this.edit = new TextBox(10).set(var1.value == Math.rint(var1.value) ? String.valueOf((long)var1.value) : Lang.num(var1.value, 2)).all();
      this.apply = () -> {
         try {
            var1.set(Double.parseDouble(this.edit.text.trim().replace(',', '.')));
            Config.markDirty();
         } catch (NumberFormatException var3) {
            sound(0.6F);
         }
      };
   }

   private void stopEdit() {
      if (this.editing != null) {
         Runnable var1 = this.apply;
         this.editing = null;
         var1.run();
      }
   }

   private void stop() {
      this.stopEdit();
      this.listen = null;
      this.held.clear();
      this.searching = false;
   }

   private void listen(Setting.Key var1, int var2) {
      this.stop();
      this.listen = var1;
      this.slot = var2;
   }

   private void commit() {
      if (this.listen != null && !this.held.isEmpty()) {
         int[] var1 = this.held.stream().mapToInt(Integer::intValue).toArray();
         Setting.Key var2 = this.listen;
         if (this.slot >= 0 && this.slot < var2.binds.size()) {
            var2.binds.set(this.slot, var1);
         } else {
            var2.add(var1);
         }

         this.listen = null;
         this.held.clear();
         Config.markDirty();
      }
   }

   private void press(int var1) {
      if (!this.held.contains(var1) && this.held.size() < 4) {
         this.held.add(var1);
      }
   }

   @Override
   protected void outside(int var1) {
      if (this.popup != null) {
         this.popup = null;
      } else if (this.listen == null || this.held.isEmpty()) {
         this.stop();
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
      if (this.listen == null || var1.button() <= 1 && this.held.isEmpty()) {
         if (this.editing == null && !this.searching) {
            return super.mouseClicked(var1, var2);
         }

         Object var3 = this.editing;
         boolean var4 = this.searching;
         super.mouseClicked(var1, var2);
         if (this.editing == var3 && var3 != null && !this.over(var3)) {
            this.stopEdit();
         }

         if (var4 && this.searching && this.my > this.oy + 100.0F) {
            this.searching = false;
         }

         return true;
      } else {
         this.press(-100 - var1.button());
         return true;
      }
   }

   private boolean over(Object var1) {
      return var1 instanceof Setting.Str || var1 instanceof Setting.Listing;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent var1) {
      if (this.listen != null && this.held.contains(-100 - var1.button())) {
         this.commit();
         return true;
      } else {
         return super.mouseReleased(var1);
      }
   }

   @Override
   public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
      if (this.popup != null) {
         this.popup.wheel(var7);
         return true;
      }

      if (this.mx < this.ox + 390.0F) {
         this.list.wheel(var7);
      } else {
         this.detail.wheel(var7);
      }

      return true;
   }

   @Override
   public boolean keyReleased(KeyEvent var1) {
      if (this.listen != null && this.held.contains(var1.key())) {
         this.commit();
      }

      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent var1) {
      int var2 = var1.key();
      if (this.listen != null) {
         if (var2 == 256) {
            this.listen = null;
            this.held.clear();
            return true;
         }

         if (var2 != 261 && var2 != 259) {
            if (var2 != -1) {
               this.press(var2);
            }

            return true;
         } else {
            if (this.slot >= 0 && this.slot < this.listen.binds.size()) {
               this.listen.binds.remove(this.slot);
            }

            this.listen = null;
            this.held.clear();
            Config.markDirty();
            return true;
         }
      } else if (this.popup != null) {
         if (!this.popup.key(var1) && (var1.isEscape() || var1.isConfirmation())) {
            this.popup = null;
         }

         return true;
      } else if (this.editing == null) {
         if (var1.isEscape()) {
            if (!this.search.text.isEmpty()) {
               this.query("");
               this.searching = false;
               return true;
            } else {
               this.onClose();
               return true;
            }
         } else {
            if (menu().open.hit(var2) > 0 && !this.searching) {
               MethodClient.menuClosed = System.currentTimeMillis();
               this.onClose();
               return true;
            }

            if (var1.isConfirmation()) {
               if (!this.found().isEmpty() && !this.search.text.isBlank()) {
                  Module var7 = this.found().getFirst().m;
                  this.pick(var7);
                  sound(1.15F);
                  var7.toggle();
               }

               return true;
            } else if (var1.isDown() || var1.isUp()) {
               List var6 = this.found();
               if (var6.isEmpty()) {
                  return true;
               }

               int var8 = 0;

               for (int var5 = 0; var5 < var6.size(); var5++) {
                  if (((ClickGui.Found)var6.get(var5)).m == sel) {
                     var8 = var5 + (var1.isDown() ? 1 : -1);
                  }
               }

               var8 = Math.floorMod(var8, var6.size());
               sel = ((ClickGui.Found)var6.get(var8)).m;
               this.detail.pos = this.detail.target = 0.0F;
               float var10 = var8 * 34.67F;
               if (var10 < this.list.target) {
                  this.list.to(var10);
               } else if (var10 + 34.67F > this.list.target + 285.0F) {
                  this.list.to(var10 + 34.67F - 285.0F);
               }

               return true;
            } else if (this.searching && this.search.key(var1)) {
               this.list.to(0.0F);
               return true;
            } else if (!this.searching && var1.isPaste()) {
               this.searching = true;
               this.search.key(var1);
               return true;
            } else {
               return true;
            }
         }
      } else {
         if (var1.isEscape()) {
            this.editing = null;
            return true;
         }

         if (!var1.isConfirmation() && !var1.isCycleFocus()) {
            this.edit.key(var1);
            return true;
         }

         boolean var3 = this.editing instanceof Setting.Listing && !this.edit.text.isBlank();
         Object var4 = this.editing;
         this.stopEdit();
         if (var3) {
            this.editing = var4;
            this.edit = new TextBox(120);
         }

         return true;
      }
   }

   @Override
   public boolean charTyped(CharacterEvent var1) {
      if (this.listen != null) {
         return true;
      }

      if (this.popup != null) {
         return this.popup.type(var1);
      }

      if (this.editing != null) {
         return this.edit.type(var1);
      }

      String var2 = var1.codepointAsString();
      if (!this.searching) {
         if (menu().numbers.value
            && var2.length() == 1
            && var2.charAt(0) >= '0'
            && var2.charAt(0) <= '9'
            && (var2.charAt(0) == '0' ? 9 : var2.charAt(0) - '1') < ORDER.length) {
            sound(1.0F);
            this.go(ORDER[var2.charAt(0) == '0' ? 9 : var2.charAt(0) - '1']);
            return true;
         }

         if (var2.isBlank()) {
            return true;
         }

         this.searching = true;
      }

      this.search.type(var1);
      this.list.to(0.0F);
      return true;
   }

   @Override
   public void onClose() {
      if (this.parent == null && mc.level != null && Theme.method() && this.d != null && menu().shatter.value) {
         Shatter.start(this.ox + 90.0F, this.oy + 61.3F, WIDE, HIGH, speed());
      }

      super.onClose();
   }

   @Override
   public void removed() {
      this.stop();
      this.popup = null;
      Config.markDirty();
   }

   private class ColorPopup extends ClickGui.Popup {
      private final Setting.Color c;
      private final float px;
      private final float py;
      private float hue;
      private float sat;
      private float val;
      private TextBox hex;
      private float rain;

      /** Die Farbe vom ganzen Client: hier zählen die fertigen Farben mit, und durchsichtig gibt es nicht. */
      private final boolean tint;

      ColorPopup(Setting.Color nullx, float nullxx, float nullxxx) {
         this.c = nullx;
         this.tint = nullx == menu().paint;
         this.from();
         this.px = Math.max(8.0F, Math.min(nullxx - 206.0F, ClickGui.this.d.w - 220.0F));
         this.py = Math.max(8.0F, Math.min(nullxxx, ClickGui.this.d.h - 232.0F));
      }

      private int shown() {
         return this.tint ? Theme.plate() : this.c.shown();
      }

      private void own() {
         if (this.tint) {
            menu().tint.value = Theme.OWN;
         }
      }

      private void from() {
         float[] var1 = Color.RGBtoHSB(this.shown() >> 16 & 0xFF, this.shown() >> 8 & 0xFF, this.shown() & 0xFF, null);
         if (var1[1] > 0.001F) {
            this.hue = var1[0];
         }

         this.sat = var1[1];
         this.val = var1[2];
      }

      private void put() {
         this.own();
         this.c.rainbow = false;
         this.c.value = this.c.value & 0xFF000000 | Color.HSBtoRGB(this.hue, this.sat, this.val) & 16777215;
         Config.markDirty();
      }

      @Override
      void paint() {
         float var1 = 206.0F;
         float var2 = this.tint ? 214.0F : 222.0F;
         float var3 = this.px;
         float var4 = this.py;
         ClickGui.this.d.glow(var3 + 4.0F, var4 + 4.0F, var1 - 8.0F, var2 - 8.0F, 8.0F, 18.0F, -1610612736);
         ClickGui.this.d.roundV(var3, var4, var1, var2, 8.0F, Theme.raised(), Theme.deep());
         ClickGui.this.d.frame(var3 + 0.6F, var4 + 0.6F, var1 - 1.2F, var2 - 1.2F, 8.0F, 1.0F, 1.0F);
         ClickGui.this.click(var3, var4, var1, var2, (var0, var1x, var2x) -> {});
         ClickGui.this.d.text(ClickGui.this.d.clip(this.tint ? Lang.t("Farbe") : this.c.title(), 120.0F, ClickGui.N), var3 + 12.0F, var4 + 15.0F, ClickGui.N, Theme.head());
         String var5 = this.hex != null ? null : String.format("#%06X", this.shown() & 16777215);
         if (this.hex != null) {
            this.hex.draw(ClickGui.this.d, var3 + var1 - 62.0F, var4 + 15.0F, 52.0F, ClickGui.F, Theme.second(), true, "");
            ClickGui.this.d.rect(var3 + var1 - 64.0F, var4 + 22.0F, 54.0F, 0.8F, Theme.on());
         } else {
            ClickGui.this.d.text(var5, var3 + var1 - 12.0F, var4 + 15.0F, ClickGui.F, Theme.second(), 1.0F);
            ClickGui.this.click(var3 + var1 - 66.0F, var4 + 6.0F, 58.0F, 18.0F, (var2x, var3x, var4x) -> this.hex = new TextBox(9).set(var5).all());
         }

         float var6 = var3 + 12.0F;
         float var7 = var4 + 28.0F;
         float var8 = 160.0F;
         float var9 = 104.0F;
         int var10 = Color.HSBtoRGB(this.hue, 1.0F, 1.0F) | 0xFF000000;
         ClickGui.this.d.grad(var6, var7, var8, var9, -1, var10, var10, -1);
         ClickGui.this.d.gradV(var6, var7, var8, var9, 0, -16777216);
         ClickGui.this.d.border(var6, var7, var8, var9, 0.0F, 0.8F, Draw.fade(Theme.on(), 0.6F), 3);
         float var11 = var6 + this.sat * var8;
         float var12 = var7 + (1.0F - this.val) * var9;
         ClickGui.this.d.circle(var11, var12, 4.6F, this.shown() | 0xFF000000);
         ClickGui.this.d.ring(var11, var12, 4.8F, 1.3F, -1);
         ClickGui.this.d.ring(var11, var12, 6.0F, 0.7F, -1879048192);
         ClickGui.this.drag(var6 - 3.0F, var7 - 3.0F, var8 + 6.0F, var9 + 6.0F, (var5x, var6x, var7x) -> {
            this.sat = Math.max(0.0F, Math.min(1.0F, (var6x - var6) / var8));
            this.val = 1.0F - Math.max(0.0F, Math.min(1.0F, (var7x - var7) / var9));
            this.put();
         });
         float var13 = var6 + var8 + 8.0F;
         float var14 = 12.0F;

         for (int var15 = 0; var15 < 12; var15++) {
            ClickGui.this.d
               .gradV(
                  var13,
                  var7 + var9 * var15 / 12.0F,
                  var14,
                  var9 / 12.0F + 0.2F,
                  Color.HSBtoRGB(var15 / 12.0F, 1.0F, 1.0F) | 0xFF000000,
                  Color.HSBtoRGB((var15 + 1) / 12.0F, 1.0F, 1.0F) | 0xFF000000
               );
         }

         ClickGui.this.d.border(var13, var7, var14, var9, 0.0F, 0.8F, Draw.fade(Theme.on(), 0.6F), 3);
         ClickGui.this.d.rect(var13 - 2.0F, var7 + this.hue * var9 - 1.2F, var14 + 4.0F, 2.4F, -1);
         ClickGui.this.drag(var13 - 3.0F, var7 - 3.0F, var14 + 8.0F, var9 + 6.0F, (var3x, var4x, var5x) -> {
            this.hue = Math.max(0.0F, Math.min(0.999F, (var5x - var7) / var9));
            if (this.sat == 0.0F) {
               this.sat = 1.0F;
            }

            if (this.val == 0.0F) {
               this.val = 1.0F;
            }

            this.put();
         });
         float var22 = var7 + var9 + 15.0F;
         if (this.tint) {
            this.seeds(var6, var22 - 3.0F);
            return;
         }

         float var16 = (this.c.value >>> 24) / 255.0F;
         ClickGui.this.d.text(Lang.t("Deckkraft"), var6, var22 - 4.0F, ClickGui.S, Theme.muted());
         ClickGui.this.d.text(Math.round(var16 * 100.0F) + " %", var6 + 180.0F, var22 - 4.0F, ClickGui.S, Theme.second(), 1.0F);
         ClickGui.this.d.gradH(var6, var22 + 4.0F, 180.0F, 3.0F, this.shown() & 16777215 | 536870912, this.shown() | 0xFF000000);
         ClickGui.this.d.pearl(var6 + var16 * 180.0F, var22 + 5.5F, 4.6F, Theme.on());
         ClickGui.this.drag(var6 - 4.0F, var22, 188.0F, 12.0F, (var2x, var3x, var4x) -> {
            int var5x = Math.round(Math.max(0.0F, Math.min(1.0F, (var3x - var6) / 180.0F)) * 255.0F);
            this.c.value = var5x << 24 | this.shown() & 16777215;
            Config.markDirty();
         });
         float var17 = var22 + 23.0F;

         for (int var18 = 0; var18 < ClickGui.presets().length; var18++) {
            float var19 = var6 + 6.0F + var18 * 15.3F;
            int var20 = ClickGui.presets()[var18];
            boolean var21 = ClickGui.this.hover(var19 - 7.0F, var17 - 7.0F, 14.0F, 14.0F);
            ClickGui.this.d.circle(var19, var17, var21 ? 6.2F : 5.4F, var20 | 0xFF000000);
            ClickGui.this.d.ring(var19, var17, var21 ? 6.2F : 5.4F, 0.8F, Theme.metal(0.3F));
            ClickGui.this.click(var19 - 7.0F, var17 - 7.0F, 14.0F, 14.0F, (var2x, var3x, var4x) -> {
               UiScreen.sound(1.0F);
               this.c.value = this.c.value & 0xFF000000 | var20;
               this.c.rainbow = false;
               this.from();
               Config.markDirty();
            });
         }

         this.cycle(var6, var17 + 12.0F);
      }

      /** Die fertigen Farben, jede als kleines Logo. */
      private void seeds(float x, float y) {
         float size = 18.0F, step = (180.0F - size) / (Theme.OWN - 1);

         for (int i = 0; i < Theme.OWN; i++) {
            int k = i, c = Theme.seed(i);
            float at = x + i * step;
            boolean on = menu().tint.value == i, over = ClickGui.this.hover(at, y, size, size);
            ClickGui.this.plate(at, y, size, c, true);
            if (on || over) {
               ClickGui.this.d.border(at - 1.4F, y - 1.4F, size + 2.8F, size + 2.8F, 2.6F, 1.1F, on ? Theme.second() : Theme.on(), 2);
            }

            ClickGui.this.click(at, y, size, size, (b, mx, my) -> {
               UiScreen.sound(1.0F);
               menu().tint.value = k;
               this.from();
               Config.markDirty();
            });
         }

         this.cycle(x, y + size + 7.0F);
      }

      private void cycle(float var6, float var23) {
         ClickGui.this.d.text(Lang.t("Regenbogen"), var6, var23 + 9.0F, ClickGui.B, Theme.text());
         boolean on = this.c.rainbow && (!this.tint || menu().tint.value == Theme.OWN);
         this.rain = ClickGui.this.anim(this.rain, on);
         ClickGui.this.d.toggle(var6 + 155.0F, var23 + 9.0F, 25.0F, this.rain, Theme.on());
         ClickGui.this.click(var6 - 2.0F, var23, 186.0F, 18.0F, (var1x, var2x, var3x) -> {
            UiScreen.sound(1.0F);
            this.own();
            this.c.rainbow = !on;
            Config.markDirty();
         });
      }

      private void apply() {
         if (this.hex != null) {
            try {
               String var1 = this.hex.text.trim().replace("#", "");
               long var2 = Long.parseLong(var1, 16);
               this.own();
               if (var1.length() == 6) {
                  this.c.value = this.c.value & 0xFF000000 | (int)var2;
               } else if (var1.length() == 8) {
                  this.c.value = (int)var2;
               }

               this.c.rainbow = false;
               this.from();
               Config.markDirty();
            } catch (NumberFormatException var4) {
               UiScreen.sound(0.6F);
            }

            this.hex = null;
         }
      }

      @Override
      boolean key(KeyEvent var1) {
         if (this.hex == null) {
            return false;
         }

         if (var1.isConfirmation()) {
            this.apply();
         } else if (var1.isEscape()) {
            this.hex = null;
         } else {
            this.hex.key(var1);
         }

         return true;
      }

      @Override
      boolean type(CharacterEvent var1) {
         return this.hex != null && this.hex.type(var1);
      }
   }

   private record Found(Module m, String why, int rank) {
   }

   private class PickPopup extends ClickGui.Popup {
      private final Setting.Listing l;
      private final TextBox q = new TextBox(40);
      private final Scroll s = new Scroll();
      private boolean only;
      private List<String> shown;
      private String shownFor;

      PickPopup(Setting.Listing nullx) {
         this.l = nullx;
      }

      private List<String> ids() {
         String var1 = ClickGui.norm(this.q.text);
         String var2 = var1 + this.only + (this.only ? this.l.ids.hashCode() : 0);
         if (var2.equals(this.shownFor)) {
            return this.shown;
         }

         this.shownFor = var2;
         ArrayList var3 = new ArrayList();

         for (String var5 : Things.all(this.l.kind)) {
            if ((!this.only || this.l.ids.contains(var5))
               && (
                  var1.isEmpty()
                     || ClickGui.norm(Things.name(this.l.kind, var5)).contains(var1)
                     || ClickGui.norm(var5).replace("_", "").contains(var1.replace("_", ""))
               )) {
               var3.add(var5);
            }
         }

         if (var1.isEmpty() && !this.only) {
            var3.sort(Comparator.comparingInt(var1x -> this.l.ids.contains(var1x) ? 0 : 1));
         }

         return this.shown = var3;
      }

      @Override
      void paint() {
         float var1 = 468.0F;
         float var2 = 330.0F;
         float var3 = (ClickGui.this.d.w - var1) / 2.0F;
         float var4 = (ClickGui.this.d.h - var2) / 2.0F;
         ClickGui.this.d.rect(0.0F, 0.0F, ClickGui.this.d.w, ClickGui.this.d.h, 2013660163);
         ClickGui.this.d.glow(var3 + 6.0F, var4 + 6.0F, var1 - 12.0F, var2 - 12.0F, 10.0F, 24.0F, -1342177280);
         ClickGui.this.d.roundV(var3, var4, var1, var2, 12.0F, Theme.bg(), Theme.deep());
         ClickGui.this.d.frame(var3 + 0.7F, var4 + 0.7F, var1 - 1.4F, var2 - 1.4F, 12.0F, 1.1F, 1.0F);
         ClickGui.this.click(var3, var4, var1, var2, (var0, var1x, var2x) -> {});
         ClickGui.this.d.text(ClickGui.this.d.clip(this.l.title(), 250.0F, ClickGui.H), var3 + 18.0F, var4 + 22.0F, ClickGui.H, Theme.head());
         float var5 = var3 + var1 - 168.0F;
         ClickGui.this.d.icon(Icons.SEARCH, var5, var4 + 16.0F, 12.0F, 1.0F, Theme.on());
         this.q.draw(ClickGui.this.d, var5 + 18.0F, var4 + 22.0F, 130.0F, ClickGui.B, Theme.text(), true, "");
         if (this.q.text.isEmpty()) {
            ClickGui.this.d.text(Lang.t("Suchen …"), var5 + 22.0F, var4 + 22.0F, ClickGui.B, Theme.dim());
         }

         ClickGui.this.d.line(var5, var4 + 33.0F, var3 + var1 - 18.0F, var4 + 33.0F, 0.8F, Draw.fade(Theme.on(), 0.7F));
         List<String> var6 = this.ids();
         boolean var7 = this.l.kind == Setting.Kind.ENTITY;
         float var8 = var3 + 16.0F;
         float var9 = var4 + 44.0F;
         float var10 = var1 - 32.0F;
         float var11 = var2 - 88.0F;
         float var12 = var7 ? 22.0F : 27.0F;
         int var13 = var7 ? 3 : (int)(var10 / var12);
         float var14 = var10 / var13;
         ClickGui.this.clip(var8, var9, var10, var11);

         for (int var15 = 0; var15 < var6.size(); var15++) {
            String var16 = (String)var6.get(var15);
            float var17 = var8 + var15 % var13 * var14;
            float var18 = var9 + var15 / var13 * var12 - this.s.pos;
            if (ClickGui.this.visible(var18, var12)) {
               boolean var19 = this.l.ids.contains(var16);
               boolean var20 = ClickGui.this.hover(var17, var18, var14, var12);
               if (var19 || var20) {
                  ClickGui.this.d
                     .round(
                        var17 + 1.0F,
                        var18 + 1.0F,
                        var14 - 2.0F,
                        var12 - 2.0F,
                        4.0F,
                        var19 ? Draw.fade(Theme.on(), var20 ? 0.42F : 0.3F) : Draw.fade(Theme.field(), 0.9F)
                     );
               }

               if (var19) {
                  ClickGui.this.d.border(var17 + 1.4F, var18 + 1.4F, var14 - 2.8F, var12 - 2.8F, 4.0F, 0.9F, Theme.on());
               }

               ItemStack var21 = Things.icon(this.l.kind, var16);
               float var22 = var7 ? 14.0F : 18.0F;
               float var23 = var7 ? var17 + 6.0F : var17 + (var14 - var22) / 2.0F;
               float var24 = var18 + (var12 - var22) / 2.0F;
               if (var21.isEmpty()) {
                  ClickGui.this.d.pearl(var23 + var22 / 2.0F, var24 + var22 / 2.0F, 4.0F, Things.color(var16));
               } else {
                  ClickGui.this.d.item(var21, var23, var24, var22);
               }

               if (var7) {
                  ClickGui.this.d
                     .text(
                        ClickGui.this.d.clip(Things.name(this.l.kind, var16), var14 - 30.0F, ClickGui.B),
                        var17 + 25.0F,
                        var18 + var12 / 2.0F + 0.3F,
                        ClickGui.B,
                        var19 ? Theme.head() : Draw.mix(Theme.text(), Theme.muted(), 0.4F)
                     );
               }

               if (var20 && !var7) {
                  ClickGui.this.tip(Things.name(this.l.kind, var16));
               }

               ClickGui.this.click(var17, var18, var14, var12, (var3x, var4x, var5x) -> {
                  UiScreen.sound(var19 ? 0.85F : 1.15F);
                  this.l.toggle(var16);
               });
            }
         }

         ClickGui.this.unclip();
         if (var6.isEmpty()) {
            ClickGui.this.d.text(Lang.t("Nichts gefunden"), var3 + var1 / 2.0F, var4 + var2 / 2.0F, ClickGui.N, Theme.muted(), 0.5F);
         }

         this.s.end((float)Math.ceil((double)var6.size() / var13) * var12, var11, ClickGui.this.dt);
         this.s.bar(ClickGui.this.d, var3 + var1 - 11.0F, var9 + 2.0F, var11 - 4.0F);
         float var25 = var4 + var2 - 33.0F;
         float var26 = var3 + 16.0F;
         ClickGui.this.d.text(Lang.f("%s ausgewählt", this.l.ids.size()), var26, var25 + 10.5F, ClickGui.B, Theme.muted());
         var26 += ClickGui.this.d.width(Lang.f("%s ausgewählt", this.l.ids.size()), ClickGui.B) + 12.0F;
         var26 += ClickGui.this.chip(var26, var25, 21.0F, Lang.t("Nur Ausgewählte"), ClickGui.B, this.only ? 1 : 0, null, (var1x, var2x, var3x) -> {
            UiScreen.sound(1.0F);
            this.only = !this.only;
            this.s.to(0.0F);
         }) + 5.0F;
         if (!this.q.text.isBlank() && var6.size() <= 400) {
            var26 += ClickGui.this.chip(
                  var26, var25, 21.0F, Lang.t("Alle Treffer"), ClickGui.B, 0, "Alle gefundenen hinzufügen oder entfernen", (var2x, var3x, var4x) -> {
                     UiScreen.sound(1.0F);
                     boolean var5x = this.l.ids.containsAll(var6);

                     for (String var7x : new ArrayList<>(var6)) {
                        if (this.l.ids.contains(var7x) == var5x) {
                           this.l.toggle(var7x);
                        }
                     }
                  }
               )
               + 5.0F;
         }

         var26 += ClickGui.this.chip(var26, var25, 21.0F, Lang.t("Leeren"), ClickGui.B, 0, null, (var1x, var2x, var3x) -> {
            UiScreen.sound(0.8F);
            this.l.clear();
         }) + 5.0F;
         ClickGui.this.chip(var26, var25, 21.0F, Lang.t("Standard"), ClickGui.B, 0, "Zurück auf die Auswahl vom Anfang", (var1x, var2x, var3x) -> {
            UiScreen.sound(0.8F);
            this.l.reset();
            Config.markDirty();
         });
         String var30 = Lang.t("Fertig");
         ClickGui.this.chip(
            var3 + var1 - 16.0F - ClickGui.this.d.width(var30, ClickGui.F) - 18.0F, var25, 21.0F, var30, ClickGui.F, 2, null, (var1x, var2x, var3x) -> {
               UiScreen.sound(1.0F);
               ClickGui.this.popup = null;
            }
         );
      }

      @Override
      void wheel(double var1) {
         this.s.wheel(var1);
      }

      @Override
      boolean key(KeyEvent var1) {
         if (var1.isEscape() && !this.q.text.isEmpty()) {
            this.q.set("");
            this.s.to(0.0F);
            return true;
         }

         boolean var2 = this.q.key(var1);
         if (var2) {
            this.s.to(0.0F);
         }

         return var2;
      }

      @Override
      boolean type(CharacterEvent var1) {
         this.s.to(0.0F);
         return this.q.type(var1);
      }
   }

   abstract class Popup {
      abstract void paint();

      boolean key(KeyEvent var1) {
         return false;
      }

      boolean type(CharacterEvent var1) {
         return false;
      }

      void wheel(double var1) {
      }
   }
}
