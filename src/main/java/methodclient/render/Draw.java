package methodclient.render;

import methodclient.modules.Client;
import com.mojang.blaze3d.platform.Window;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

public final class Draw {
   private static final Minecraft mc = Minecraft.getInstance();
   public final GuiGraphicsExtractor ctx;
   private final Batch batch = new Batch();
   public final float w;
   public final float h;
   public float ratio;
   private float px;
   public float alpha = 1.0F;
   public final float partial;
   private float held;
   private final long now = System.currentTimeMillis();
   /** Jeder Stil hat eine eigene Schrift und eigene Formen. */
   private final boolean neon = Theme.cyber();
   private final boolean sand = Theme.sand();
   private static final float[][] EDGE_N = new float[][]{{-1.0F, 0.0F}, {0.0F, -1.0F}, {1.0F, 0.0F}, {0.0F, 1.0F}};
   private static final int[][] EDGES = new int[][]{{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
   private static final int[][] FACES = new int[][]{{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};

   public Draw(GuiGraphicsExtractor ctx, float partial) {
      this(ctx, partial, ratio());
   }

   public Draw(GuiGraphicsExtractor ctx, float partial, float ratio) {
      this.ctx = ctx;
      this.partial = partial;
      this.ratio = ratio;
      this.w = mc.getWindow().getWidth() / ratio;
      this.h = mc.getWindow().getHeight() / ratio;
      this.px = 1.0F / ratio;
      ctx.pose().pushMatrix();
      float k = ratio * ctx.guiWidth() / mc.getWindow().getWidth();
      ctx.pose().scale(k, k);
   }

   /** Zeichnet genau wie like, nur woanders hin. Der Maßstab steckt in der übernommenen Matrix schon drin. */
   public Draw(GuiGraphicsExtractor ctx, Draw like) {
      this.ctx = ctx;
      this.partial = like.partial;
      this.ratio = like.ratio;
      this.w = like.w;
      this.h = like.h;
      this.px = 1.0F / this.ratio;
      this.alpha = like.alpha;
      ctx.pose().pushMatrix();
   }

   private static float base() {
      Window win = mc.getWindow();
      return Math.min(win.getHeight() / 540.0F, win.getWidth() / 800.0F);
   }

   private static float round(float r, float max) {
      return Math.max(0.5F, Math.min(max, Math.round(r * 4.0F) / 4.0F));
   }

   public static float ratio() {
      return round(base() * (float)Client.Menu.scale(), 8.0F);
   }

   public static float menuRatio() {
      Window win = mc.getWindow();
      float max = (float)Math.floor(Math.min(win.getHeight() / 520.0F, win.getWidth() / 800.0F) * 4.0F) / 4.0F;
      return round(base() * (float)Client.Menu.menuScale(), Math.max(0.5F, max));
   }

   public void end() {
      this.batch.flush(this.ctx);
      this.ctx.pose().popMatrix();
   }

   public void flush() {
      this.batch.flush(this.ctx);
   }

   public void zoom(float x, float y, float s) {
      this.batch.flush(this.ctx);
      this.ctx.pose().pushMatrix();
      this.ctx.pose().translate(x, y).scale(s, s).translate(-x, -y);
      this.ratio *= s;
      this.px = 1.0F / this.ratio;
   }

   public void unzoom(float s) {
      this.batch.flush(this.ctx);
      this.ctx.pose().popMatrix();
      this.ratio /= s;
      this.px = 1.0F / this.ratio;
   }

   /** Ab hier gedreht (Bogenmaß) und gestaucht um x/y zeichnen, bis back() kommt. */
   public void turn(float x, float y, float angle, float sx, float sy) {
      this.batch.flush(this.ctx);
      this.ctx.pose().pushMatrix();
      this.ctx.pose().translate(x, y).rotate(angle).scale(sx, sy).translate(-x, -y);
   }

   public void back() {
      this.batch.flush(this.ctx);
      this.ctx.pose().popMatrix();
   }

   private int a(int c) {
      return this.alpha >= 1.0F ? c : Math.round((c >>> 24) * Math.max(0.0F, this.alpha)) << 24 | c & 16777215;
   }

   public static int fade(int c, float f) {
      return Math.round((c >>> 24) * Math.max(0.0F, Math.min(1.0F, f))) << 24 | c & 16777215;
   }

   public static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = 0;

      for (int s = 0; s < 32; s += 8) {
         r |= Math.round((a >>> s & 0xFF) + ((b >>> s & 0xFF) - (a >>> s & 0xFF)) * t) << s;
      }

      return r;
   }

   public void rect(float x, float y, float w, float h, int c) {
      this.grad(x, y, w, h, c, c, c, c);
   }

   public void gradH(float x, float y, float w, float h, int l, int r) {
      this.grad(x, y, w, h, l, r, r, l);
   }

   public void gradV(float x, float y, float w, float h, int t, int b) {
      this.grad(x, y, w, h, t, t, b, b);
   }

   public void grad(float x, float y, float w, float h, int tl, int tr, int br, int bl) {
      this.batch.quad(x, y, this.a(tl), x, y + h, this.a(bl), x + w, y + h, this.a(br), x + w, y, this.a(tr));
   }

   public void round(float x, float y, float w, float h, float r, int c) {
      this.form(x, y, w, h, r, c, Theme.corners());
   }

   public void roundH(float x, float y, float w, float h, float r, int l, int rr) {
      this.form(x, y, w, h, r, (a, b) -> mix(l, rr, (a - x) / w), Theme.corners());
   }

   public void roundV(float x, float y, float w, float h, float r, int t, int b) {
      this.form(x, y, w, h, r, (a, c) -> mix(t, b, (c - y) / h), Theme.corners());
   }

   public void pill(float x, float y, float w, float h, int l, int r) {
      this.form(x, y, w, h, h / 2.0F, (a, b) -> mix(l, r, (a - x) / w), this.neon ? 4 : (this.sand ? 2 : 1));
   }

   public void form(float x, float y, float w, float h, float r, Draw.Paint p, int style) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         this.fill(this.shape(w, h, r, style, false), x, y, x + w / 2.0F, y + h / 2.0F, p);
      }
   }

   /** Einfarbig: der häufigste Fall. */
   public void form(float x, float y, float w, float h, float r, int c, int style) {
      int full = this.a(c);
      if (!(w <= 0.0F) && !(h <= 0.0F) && full >>> 24 != 0) {
         Draw.Shape s = this.shape(w, h, r, style, false);
         int n = s.x.length;
         float cx = x + w / 2.0F;
         float cy = y + h / 2.0F;

         for (int i = 0; i < n; i += 2) {
            int j = (i + 1) % n;
            int k = Math.min(i + 2, n) % n;
            this.batch.quad(cx, cy, full, x + s.x[i], y + s.y[i], full, x + s.x[j], y + s.y[j], full, x + s.x[k], y + s.y[k], full);
         }

         int z = full & 16777215;

         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            this.edge(s, x, y, i, j, full, full, z, z);
         }
      }
   }

   /** Der weiche Rand, einen Bildpunkt breit. */
   private void edge(Draw.Shape s, float x, float y, int i, int j, int ci, int cj, int zi, int zj) {
      float xi = x + s.x[i];
      float yi = y + s.y[i];
      float xj = x + s.x[j];
      float yj = y + s.y[j];
      this.batch
         .quad(xi, yi, ci, xi + s.nx[i] * this.px, yi + s.ny[i] * this.px, zi, xj + s.nx[j] * this.px, yj + s.ny[j] * this.px, zj, xj, yj, cj);
   }

   private void fill(Draw.Shape s, float x, float y, float cx, float cy, Draw.Paint p) {
      int mid = this.a(p.at(cx, cy));
      int n = s.x.length;
      int[] c = new int[n];

      for (int i = 0; i < n; i++) {
         c[i] = this.a(p.at(x + s.x[i], y + s.y[i]));
      }

      for (int i = 0; i < n; i += 2) {
         int j = (i + 1) % n;
         int k = Math.min(i + 2, n) % n;
         this.batch.quad(cx, cy, mid, x + s.x[i], y + s.y[i], c[i], x + s.x[j], y + s.y[j], c[j], x + s.x[k], y + s.y[k], c[k]);
      }

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         this.edge(s, x, y, i, j, c[i], c[j], c[i] & 16777215, c[j] & 16777215);
      }
   }

   private static final HashMap<Draw.Size, Draw.Shape> SHAPES = new HashMap<>();
   private static final HashMap<Draw.Icon, Draw.Line[]> ICONS = new HashMap<>();

   /** Der Umriss für diese Größe. Gleiche Kästen kommen jedes Bild wieder, darum bleibt er liegen. coarse: für weiche Schatten reichen halb so viele Ecken. */
   private Draw.Shape shape(float w, float h, float r, int style, boolean coarse) {
      r = style == 3 ? 0.0F : Math.min(r, Math.min(w, h) / 2.0F);
      int seg = this.steps(r, style);
      if (coarse) {
         seg = Math.max(Math.min(seg, 3), seg / 2);
      }

      Draw.Size k = new Draw.Size(w, h, r, style, seg);
      Draw.Shape s = SHAPES.get(k);
      if (s == null) {
         if (SHAPES.size() > 900) {
            SHAPES.clear();
         }

         s = new Draw.Shape(outline(0.0F, 0.0F, w, h, r, style, seg));
         SHAPES.put(k, s);
      }

      return s;
   }

   private int steps(float r, int style) {
      return style != 1 && style != 4 && !(r < 0.4F) ? Math.max(3, Math.min(16, Math.round((float)Math.sqrt(r * this.ratio) * 2.4F))) : 1;
   }

   public void fill(float cx, float cy, float[][] o, Draw.Paint p) {
      int mid = this.a(p.at(cx, cy));
      int n = o.length;
      int[] c = new int[n];

      for (int i = 0; i < n; i++) {
         c[i] = this.a(p.at(o[i][0], o[i][1]));
      }

      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         this.batch.quad(cx, cy, mid, o[i][0], o[i][1], c[i], o[j][0], o[j][1], c[j], cx, cy, mid);
         float[] s = o[i];
         float[] e = o[j];
         this.batch
            .quad(
               s[0],
               s[1],
               c[i],
               s[0] + s[2] * this.px,
               s[1] + s[3] * this.px,
               c[i] & 16777215,
               e[0] + e[2] * this.px,
               e[1] + e[3] * this.px,
               c[j] & 16777215,
               e[0],
               e[1],
               c[j]
            );
      }
   }

   public float[][] outline(float x, float y, float w, float h, float r, int style) {
      r = style == 3 ? 0.0F : Math.min(r, Math.min(w, h) / 2.0F);
      return outline(x, y, w, h, r, style, this.steps(r, style));
   }

   private static float[][] outline(float x, float y, float w, float h, float r, int style, int seg) {
      List<float[]> o = new ArrayList<>();

      for (int k = 0; k < 4; k++) {
         boolean right = k == 1 || k == 2;
         boolean low = k >= 2;
         float X = right ? x + w : x;
         float Y = low ? y + h : y;
         if (style == 0) {
            // Nach innen geschwungen wie ein alter Bilderrahmen
            o.add(new float[]{X + (k == 1 ? -r : (k == 3 ? r : 0.0F)), Y + (k == 0 ? r : (k == 2 ? -r : 0.0F)), EDGE_N[k][0], EDGE_N[k][1]});

            for (int s = 0; s <= seg; s++) {
               double t = Math.PI / 2.0 * (k + 1) - Math.PI / 2.0 * s / seg;
               float c = (float)Math.cos(t);
               float i = (float)Math.sin(t);
               o.add(new float[]{X + c * r, Y + i * r, -c, -i});
            }

            int e = (k + 1) % 4;
            o.add(new float[]{X + (k == 0 ? r : (k == 2 ? -r : 0.0F)), Y + (k == 1 ? r : (k == 3 ? -r : 0.0F)), EDGE_N[e][0], EDGE_N[e][1]});
            continue;
         }

         // 4: nur links oben und rechts unten angeschnitten
         float q = style != 4 ? r : ((k & 1) == 0 ? Math.min(r * 1.3F, Math.min(w, h) * 0.6F) : 0.0F);
         float cx = right ? X - q : X + q;
         float cy = low ? Y - q : Y + q;

         for (int s = 0; s <= seg; s++) {
            double t = Math.PI + k * Math.PI / 2.0 + s * Math.PI / 2.0 / seg;
            float nx = (float)Math.cos(t);
            float ny = (float)Math.sin(t);
            o.add(new float[]{cx + nx * q, cy + ny * q, nx, ny});
         }
      }

      return o.toArray(new float[0][]);
   }

   public void border(float x, float y, float w, float h, float r, float t, int c) {
      this.border(x, y, w, h, r, t, c, Theme.corners());
   }

   public void border(float x, float y, float w, float h, float r, float t, int c, int style) {
      this.stroke(this.shape(w, h, r, style, false).line, x, y, t, c);
   }

   public void frame(float x, float y, float w, float h, float r, float t, float opacity) {
      this.stroke(this.shape(w, h, r, Theme.corners(), false).line, x, y, t, (a, b) -> fade(Theme.metal((a - x + b - y) / (w + h)), opacity));
   }

   private static final float[] FAR = new float[]{0.0F, 0.2F, 0.45F, 0.7F, 1.0F};
   private static final float[] DIM = new float[]{1.0F, 0.58F, 0.26F, 0.08F, 0.0F};

   public void glow(float x, float y, float w, float h, float r, float size, int c) {
      int full = this.a(c);
      if (full >>> 24 == 0) {
         return;
      }

      Draw.Shape s = this.shape(w, h, Math.max(1.0F, r), 2, true);
      int n = s.x.length;

      for (int k = 0; k < 4; k++) {
         float f0 = FAR[k] * size;
         float f1 = FAR[k + 1] * size;
         int c0 = fade(full, DIM[k]);
         int c1 = fade(full, DIM[k + 1]);

         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float px = x + s.x[i];
            float py = y + s.y[i];
            float qx = x + s.x[j];
            float qy = y + s.y[j];
            this.batch
               .quad(
                  px + s.nx[i] * f0,
                  py + s.ny[i] * f0,
                  c0,
                  px + s.nx[i] * f1,
                  py + s.ny[i] * f1,
                  c1,
                  qx + s.nx[j] * f1,
                  qy + s.ny[j] * f1,
                  c1,
                  qx + s.nx[j] * f0,
                  qy + s.ny[j] * f0,
                  c0
               );
         }
      }
   }

   public void circle(float cx, float cy, float r, int c) {
      this.form(cx - r, cy - r, r * 2.0F, r * 2.0F, r, c, 2);
   }

   public void orb(float cx, float cy, float r, int c) {
      this.ellipse(cx, cy, r, r, new float[]{0.0F, 0.45F, 1.0F}, new int[]{c, fade(c, 0.28F), c & 16777215});
   }

   public void ellipse(float cx, float cy, float rx, float ry, float[] stops, int[] cols) {
      int n = Math.max(20, Math.min(72, (int)(Math.max(rx, ry) * this.ratio / 4.0F)));
      int[] c = new int[cols.length];

      for (int i = 0; i < c.length; i++) {
         c[i] = this.a(cols[i]);
      }

      float[] turn = turn(n);

      for (int i = 0; i < n; i++) {
         float x0 = turn[i * 2] * rx;
         float y0 = turn[i * 2 + 1] * ry;
         float x1 = turn[i * 2 + 2] * rx;
         float y1 = turn[i * 2 + 3] * ry;

         for (int k = 0; k + 1 < stops.length; k++) {
            float f = stops[k];
            float g = stops[k + 1];
            this.batch
               .quad(cx + x0 * f, cy + y0 * f, c[k], cx + x0 * g, cy + y0 * g, c[k + 1], cx + x1 * g, cy + y1 * g, c[k + 1], cx + x1 * f, cy + y1 * f, c[k]);
         }
      }
   }

   private static final float[][] TURNS = new float[73][];

   /** Einmal im Kreis herum in n Schritten: Kosinus und Sinus. */
   private static float[] turn(int n) {
      float[] t = TURNS[n];
      if (t == null) {
         t = new float[n * 2 + 2];

         for (int i = 0; i <= n; i++) {
            t[i * 2] = (float)Math.cos(i * Math.PI * 2.0 / n);
            t[i * 2 + 1] = (float)Math.sin(i * Math.PI * 2.0 / n);
         }

         TURNS[n] = t;
      }

      return t;
   }

   public void pearl(float cx, float cy, float r, int c) {
      if (this.neon) {
         // Ein Leuchtpunkt statt einer Perle
         this.circle(cx, cy, r, c);
         this.circle(cx, cy, r * 0.5F, mix(c, -1, 0.78F));
         return;
      }

      if (this.sand) {
         int light = mix(c, -1, 0.82F);
         int dark = mix(c, -16777216, 0.34F);
         float hx = cx - r * 0.3F;
         float hy = cy - r * 0.36F;
         this.fill(this.shape(r * 2.0F, r * 2.0F, r, 2, false), cx - r, cy - r, hx, hy, (x, y) -> {
            if (x == hx && y == hy) {
               return light;
            }

            float t = ((x - cx) * 0.55F + (y - cy) * 0.83F) / r;
            return t < 0.0F ? mix(c, light, -t * 0.55F) : mix(c, dark, t);
         });
         return;
      }

      this.gem(cx, cy, r * 1.14F, r * 1.26F, c);
   }

   /** Ein kleiner geschliffener Stein: vier Flächen, links oben am hellsten. */
   public void gem(float cx, float cy, float rx, float ry, int c) {
      float a = (c >>> 24) / 255.0F;
      int one = fade(Theme.facet(c, 0.92F), a), two = fade(Theme.facet(c, 0.66F), a), three = fade(Theme.facet(c, 0.5F), a), four = fade(Theme.facet(c, 0.28F), a);
      float mx = cx - rx * 0.1F, my = cy - ry * 0.14F;
      this.poly(one, mx, my, cx - rx, cy, cx, cy - ry);
      this.poly(two, mx, my, cx, cy - ry, cx + rx, cy);
      this.poly(three, mx, my, cx, cy + ry, cx - rx, cy);
      this.poly(four, mx, my, cx + rx, cy, cx, cy + ry);
      this.line(cx - rx, cy, cx, cy - ry, 0.6F, one);
      this.line(cx, cy - ry, cx + rx, cy, 0.6F, two);
      this.line(cx + rx, cy, cx, cy + ry, 0.6F, four);
      this.line(cx, cy + ry, cx - rx, cy, 0.6F, three);
   }

   public void ring(float cx, float cy, float r, float width, int c) {
      this.stroke(this.shape(r * 2.0F, r * 2.0F, r, 2, false).line, cx - r, cy - r, width, c);
   }

   public void arc(float cx, float cy, float r, float from, float to, float width, int c) {
      int n = Math.max(2, (int)(Math.abs(to - from) / 5.0F));
      float[][] p = new float[n + 1][];

      for (int i = 0; i <= n; i++) {
         double t = Math.toRadians(from + (to - from) * i / n);
         p[i] = new float[]{cx + (float)Math.cos(t) * r, cy + (float)Math.sin(t) * r};
      }

      this.stroke(p, false, width, (x, y) -> c);
   }

   public void toggle(float x, float cy, float w, float t, int onColor) {
      if (this.neon) {
         this.lever(x, cy, w, t, onColor);
         return;
      }

      if (this.sand) {
         this.bead(x, cy, w, t, onColor);
         return;
      }

      // Eine schmale Schiene mit spitzen Enden, darauf ein Stein, der beim Umlegen aufblitzt und sich einmal dreht
      float h = 4.2F, e = 4.0F;
      int lit = onColor | 0xFF000000;
      float flash = 4.0F * t * (1.0F - t);
      float[][] o = normals(new float[][]{{x, cy}, {x + e, cy - h}, {x + w - e, cy - h}, {x + w, cy}, {x + w - e, cy + h}, {x + e, cy + h}});
      int low = mix(Theme.deep(), mix(Theme.bg(), lit, 0.2F), t), high = mix(Theme.deep(), mix(Theme.bg(), lit, 0.62F), t);
      this.fill(x + w / 2.0F, cy, o, (a, b) -> mix(low, high, (a - x) / w));
      this.stroke(o, true, 0.8F, (a, b) -> mix(mix(Theme.line(), Theme.muted(), 0.2F), mix(mix(lit, Theme.bg(), 0.3F), lit, (a - x) / w), t));
      float kx = x + 5.0F + (w - 10.0F) * t;
      if (t > 0.02F) {
         this.orb(kx, cy, 11.0F + 6.0F * flash, fade(lit, 0.42F * t + 0.3F * flash));
      }

      float turn = (float)Math.cos(t * Math.PI * 2.0);
      float wide = 6.0F * Math.max(0.22F, Math.abs(turn));
      this.gem(kx, cy, wide, 7.2F, mix(mix(mix(Theme.dim(), Theme.muted(), 0.4F), lit, t), -1, 0.45F * flash));
   }

   public void line(float x1, float y1, float x2, float y2, float width, int c) {
      this.line(x1, y1, x2, y2, width, c, c);
   }

   public void line(float x1, float y1, float x2, float y2, float width, int c1, int c2) {
      float dx = x2 - x1;
      float dy = y2 - y1;
      float len = (float)Math.sqrt(dx * dx + dy * dy);
      if (!(len < 1.0E-4F)) {
         float nx = -dy / len;
         float ny = dx / len;
         float i = Math.max(0.0F, width / 2.0F - this.px / 2.0F);
         float o = i + this.px;
         c1 = this.a(c1);
         c2 = this.a(c2);
         int z1 = c1 & 16777215;
         int z2 = c2 & 16777215;
         this.batch.quad(x1 - nx * i, y1 - ny * i, c1, x1 + nx * i, y1 + ny * i, c1, x2 + nx * i, y2 + ny * i, c2, x2 - nx * i, y2 - ny * i, c2);
         this.batch.quad(x1 + nx * i, y1 + ny * i, c1, x1 + nx * o, y1 + ny * o, z1, x2 + nx * o, y2 + ny * o, z2, x2 + nx * i, y2 + ny * i, c2);
         this.batch.quad(x1 - nx * i, y1 - ny * i, c1, x1 - nx * o, y1 - ny * o, z1, x2 - nx * o, y2 - ny * o, z2, x2 - nx * i, y2 - ny * i, c2);
      }
   }

   /**
    * Ein Strich mit dem Stift: an jeder Stelle so dick wie angegeben, an beiden Enden rund. n: wie viele Punkte, part: wie weit das letzte Stück schon ist.
    * Die Punkte werden mal k genommen und nach ox und oy geschoben.
    */
   void pen(float[] x, float[] y, float[] w, int n, float part, float ox, float oy, float k, int c) {
      int full = this.a(c);
      if (full >>> 24 == 0 || n < 2) {
         return;
      }

      int z = full & 0xFFFFFF;
      float half = this.px / 2.0F, lx = 0.0F, ly = 0.0F, lnx = 0.0F, lny = 0.0F, lw = 0.0F;

      for (int i = 0; i < n; i++) {
         float X = x[i], Y = y[i], W = w[i];
         int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
         float dx = x[b] - x[a], dy = y[b] - y[a];
         if (i == n - 1 && part < 1.0F) {
            X = x[i - 1] + (X - x[i - 1]) * part;
            Y = y[i - 1] + (Y - y[i - 1]) * part;
            W = w[i - 1] + (W - w[i - 1]) * part;
         }

         float l = (float)Math.max(1.0E-5, Math.hypot(dx, dy)), nx = -dy / l, ny = dx / l;
         X = ox + X * k;
         Y = oy + Y * k;
         W = W * k / 2.0F;
         if (i > 0) {
            float in = Math.max(0.0F, W - half), out = W + half, lin = Math.max(0.0F, lw - half), lout = lw + half;
            this.batch.quad(lx - lnx * lin, ly - lny * lin, full, lx + lnx * lin, ly + lny * lin, full, X + nx * in, Y + ny * in, full, X - nx * in, Y - ny * in, full);
            this.batch.quad(lx + lnx * lin, ly + lny * lin, full, lx + lnx * lout, ly + lny * lout, z, X + nx * out, Y + ny * out, z, X + nx * in, Y + ny * in, full);
            this.batch.quad(lx - lnx * lin, ly - lny * lin, full, lx - lnx * lout, ly - lny * lout, z, X - nx * out, Y - ny * out, z, X - nx * in, Y - ny * in, full);
         }

         if (i == 0 || i == n - 1) {
            this.cap(X, Y, i == 0 ? nx : -nx, i == 0 ? ny : -ny, W, half, full, z);
         }

         lx = X;
         ly = Y;
         lnx = nx;
         lny = ny;
         lw = W;
      }
   }

   /** Das runde Ende: ein halber Kreis von der einen Seite zur anderen. */
   private void cap(float x, float y, float nx, float ny, float r, float half, int full, int z) {
      float in = Math.max(0.0F, r - half), out = r + half, a = nx, b = ny;
      int n = 7;

      for (int i = 1; i <= n; i++) {
         double t = Math.PI * i / n;
         float c = (float)Math.cos(t), s = (float)Math.sin(t);
         float e = nx * c - ny * s, f = nx * s + ny * c;
         this.batch.quad(x, y, full, x + a * in, y + b * in, full, x + e * in, y + f * in, full, x, y, full);
         this.batch.quad(x + a * in, y + b * in, full, x + a * out, y + b * out, z, x + e * out, y + f * out, z, x + e * in, y + f * in, full);
         a = e;
         b = f;
      }
   }

   public void stroke(float[][] pts, boolean closed, float width, Draw.Paint p) {
      this.stroke(new Draw.Line(pts, closed), 0.0F, 0.0F, width, p);
   }

   private void stroke(Draw.Line l, float x, float y, float width, Draw.Paint p) {
      int[] c = new int[l.n];

      for (int i = 0; i < l.n; i++) {
         c[i] = this.a(p.at(x + l.x[i], y + l.y[i]));
      }

      float in = Math.max(0.0F, width / 2.0F - this.px / 2.0F);

      for (int i = 0; i < (l.closed ? l.n : l.n - 1) && l.n > 1; i++) {
         int j = (i + 1) % l.n;
         this.piece(l, x, y, i, j, in, c[i], c[j]);
      }
   }

   private void stroke(Draw.Line l, float x, float y, float width, int c) {
      int full = this.a(c);
      if (full >>> 24 != 0) {
         float in = Math.max(0.0F, width / 2.0F - this.px / 2.0F);

         for (int i = 0; i < (l.closed ? l.n : l.n - 1) && l.n > 1; i++) {
            this.piece(l, x, y, i, (i + 1) % l.n, in, full, full);
         }
      }
   }

   /** Ein Stück Linie: der Kern und auf beiden Seiten der weiche Rand. */
   private void piece(Draw.Line l, float x, float y, int i, int j, float in, int c1, int c2) {
      float out = in + this.px;
      float sx = x + l.x[i];
      float sy = y + l.y[i];
      float ex = x + l.x[j];
      float ey = y + l.y[j];
      float ax = l.mx[i];
      float ay = l.my[i];
      float bx = l.mx[j];
      float by = l.my[j];
      int z1 = c1 & 16777215;
      int z2 = c2 & 16777215;
      this.batch
         .quad(sx - ax * in, sy - ay * in, c1, sx + ax * in, sy + ay * in, c1, ex + bx * in, ey + by * in, c2, ex - bx * in, ey - by * in, c2);
      this.batch
         .quad(sx + ax * in, sy + ay * in, c1, sx + ax * out, sy + ay * out, z1, ex + bx * out, ey + by * out, z2, ex + bx * in, ey + by * in, c2);
      this.batch
         .quad(sx - ax * in, sy - ay * in, c1, sx - ax * out, sy - ay * out, z1, ex - bx * out, ey - by * out, z2, ex - bx * in, ey - by * in, c2);
   }

   /** Der Schalter im Stil Allah: eine Perle auf einem Faden. */
   private void bead(float x, float cy, float w, float t, int onColor) {
      this.line(x, cy, x + w, cy, 1.3F, mix(Theme.line(), mix(onColor, Theme.bg(), 0.2F), t));
      float r = 5.2F;
      float kx = x + r + (w - r * 2.0F) * t;
      if (t > 0.02F) {
         this.orb(kx, cy, 13.0F, fade(onColor, 0.42F * t));
      }

      if (t < 0.98F) {
         this.circle(kx, cy, r - 0.5F, Theme.deep());
         this.ring(kx, cy, r - 0.5F, 1.0F, mix(Theme.dim(), onColor, t));
      }

      if (t > 0.02F) {
         float old = this.alpha;
         this.alpha *= t;
         this.pearl(kx, cy, r, onColor);
         this.alpha = old;
      }
   }

   /** Der Schalter im Cyber-Stil: eckige Schiene, eckiger Riegel. */
   private void lever(float x, float cy, float w, float t, int onColor) {
      float h = 11.0F;
      float y = cy - h / 2.0F;
      int lit = onColor | 0xFF000000;
      if (t > 0.02F) {
         this.glow(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, 3.0F, 6.0F, fade(lit, 0.34F * t));
      }

      this.form(x, y, w, h, 3.4F, mix(Theme.deep(), mix(Theme.bg(), lit, 0.34F), t), 4);
      this.border(x + 0.4F, y + 0.4F, w - 0.8F, h - 0.8F, 3.2F, 0.9F, mix(Theme.line(), lit, t), 4);
      float k = Math.min(9.0F, w * 0.42F);
      float kx = x + 2.2F + (w - 4.4F - k) * t;
      this.form(kx, y + 2.4F, k, h - 4.8F, 2.0F, mix(Theme.dim(), mix(lit, -1, 0.55F), t), 4);
   }

   public void icon(Path p, float x, float y, float size, float width, int c) {
      Draw.Icon k = new Draw.Icon(p, size / 24.0F);
      Draw.Line[] l = ICONS.get(k);
      if (l == null) {
         if (ICONS.size() > 400) {
            ICONS.clear();
         }

         l = new Draw.Line[p.lines.size()];

         for (int i = 0; i < l.length; i++) {
            l[i] = new Draw.Line(Path.at(p.lines.get(i), 0.0F, 0.0F, k.k, k.k), false);
         }

         ICONS.put(k, l);
      }

      for (Draw.Line q : l) {
         this.stroke(q, x, y, width, c);
      }
   }

   private static final HashMap<String, Identifier> IMAGES = new HashMap<>();

   /** Die gezeichneten Bilder der Reiter im Stil Allah. */
   public void image(String name, float x, float y, float size, int tint) {
      this.batch.flush(this.ctx);
      float need = size * this.ratio;
      int res = need <= 72.0F ? 64 : (need <= 144.0F ? 128 : 192);
      Identifier id = IMAGES.computeIfAbsent(name + "_" + res, n -> Identifier.fromNamespaceAndPath("methodclient", "textures/gui/icons/" + n + ".png"));
      Matrix3x2fStack m = this.ctx.pose();
      m.pushMatrix();
      m.translate(x, y).scale(size / res, size / res);
      this.ctx.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, res, res, res, res, this.a(tint));
      m.popMatrix();
   }

   /** Der Kopf eines Spielers von vorne, mit Haar- und Helmschicht vom Skin. */
   public void face(net.minecraft.world.entity.player.Player p, float x, float y, float size) {
      if (p instanceof net.minecraft.client.player.AbstractClientPlayer c) {
         Identifier id = c.getSkin().body().texturePath();
         this.batch.flush(this.ctx);
         Matrix3x2fStack m = this.ctx.pose();
         m.pushMatrix();
         m.translate(x, y).scale(size / 8.0F, size / 8.0F);
         this.ctx.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 8.0F, 8.0F, 8, 8, 64, 64, this.a(-1));
         this.ctx.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 40.0F, 8.0F, 8, 8, 64, 64, this.a(-1));
         m.popMatrix();
      }
   }

   /** Ganzes Bild (tw x th Pixel) in das Rechteck gelegt. */
   public void picture(Identifier id, float x, float y, float w, float h, int tw, int th) {
      this.batch.flush(this.ctx);
      Matrix3x2fStack m = this.ctx.pose();
      m.pushMatrix();
      m.translate(x, y).scale(w / tw, h / th);
      this.ctx.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, tw, th, tw, th, this.a(-1));
      m.popMatrix();
   }

   public static float[][] normals(float[][] pts) {
      int n = pts.length;
      float[][] o = new float[n][];

      for (int i = 0; i < n; i++) {
         float[] a = pts[(i + n - 1) % n];
         float[] b = pts[i];
         float[] c = pts[(i + 1) % n];
         float dx = c[0] - a[0];
         float dy = c[1] - a[1];
         float l = (float)Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy));
         o[i] = new float[]{b[0], b[1], dy / l, -dx / l};
      }

      return o;
   }

   public void fan(float[][] p, int[] c) {
      for (int i = 1; i + 1 < p.length; i++) {
         this.batch
            .quad(p[0][0], p[0][1], this.a(c[0]), p[i][0], p[i][1], this.a(c[i]), p[i + 1][0], p[i + 1][1], this.a(c[i + 1]), p[0][0], p[0][1], this.a(c[0]));
      }
   }

   public void quad(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4) {
      this.batch.quad(x1, y1, this.a(c1), x2, y2, this.a(c2), x3, y3, this.a(c3), x4, y4, this.a(c4));
   }

   public void poly(int c, float... p) {
      for (int i = 2; i + 3 < p.length; i += 2) {
         this.batch.quad(p[0], p[1], this.a(c), p[i], p[i + 1], this.a(c), p[i + 2], p[i + 3], this.a(c), p[0], p[1], this.a(c));
      }
   }

   public void hold(boolean on) {
      this.held = on ? this.ratio : 0.0F;
   }

   private static int whole(float r) {
      return Math.max(1, (int)Math.ceil(r / 4.0F - 0.001));
   }

   private static float step(float r) {
      return Math.max(0.5F, Math.min(4.0F, Math.round(r / whole(r) * 4.0F) / 4.0F));
   }

   private float fit() {
      float r = this.held > 0.0F ? this.held : this.ratio;
      return step(r) * whole(r) / r;
   }

   /** Welche der fertigen Schriftgrößen passt, in Vierteln: 2 bis 16. Dazu 17 im Cyber-Stil und 34 im Stil Allah. */
   private int grade() {
      return Math.round(step(this.held > 0.0F ? this.held : this.ratio) * 4.0F) + (this.neon ? 17 : (this.sand ? 34 : 0));
   }

   private static Style style(Draw.Font f, int g) {
      Style s = f.styles[g];
      if (s == null) {
         String id = new String[]{"", "neon_", "sand_"}[g / 17] + f.id + "_" + g % 17 * 25;
         s = f.styles[g] = Style.EMPTY.withFont(new Resource(Identifier.fromNamespaceAndPath("methodclient", id)));
      }

      return s;
   }

   public Component styled(String s, Draw.Font f) {
      return Component.literal(s).setStyle(style(f, this.grade()));
   }

   /** Dieselben Texte kommen jedes Bild wieder: fertig samt Breite aufheben. Ab und zu neu, falls die Schrift erst später geladen war. */
   private Draw.Word word(String s, Draw.Font f) {
      int g = this.grade();
      HashMap<String, Draw.Word> m = f.words[g];
      if (m == null) {
         m = f.words[g] = new HashMap<>();
      }

      Draw.Word w = m.get(s);
      if (w == null || w.until < this.now || w.until > this.now + 5000L) {
         if (m.size() > 800) {
            m.clear();
         }

         Component t = Component.literal(s).setStyle(style(f, g));
         w = new Draw.Word(t, mc.font.width(t), this.now + 3000L + (s.hashCode() & 1023));
         m.put(s, w);
      }

      return w;
   }

   public float width(String s, Draw.Font f) {
      return this.word(s, f).width * this.fit();
   }

   /** Wie width(), aber ohne es sich zu merken: für alles, was nur zum Kürzen und Umbrechen ausprobiert wird. */
   private float measure(String s, Draw.Font f) {
      return mc.font.width(this.styled(s, f)) * this.fit();
   }

   public void text(String s, float x, float cy, Draw.Font f, int c, float align) {
      c = this.a(c);
      if (c >>> 24 >= 5 && !s.isEmpty()) {
         this.batch.flush(this.ctx);
         float k = this.fit();
         if (align != 0.0F) {
            x -= this.width(s, f) * align;
         }

         if (this.held == 0.0F && this.ratio < 1.75F && mc.gui.screen() != null && s.indexOf(167) < 0) {
            this.letters(s, x, cy, f, c, k);
         } else {
            this.whole(s, x, cy, f, c, k);
         }
      }
   }

   private Draw.Letter letter(char ch, Draw.Font f) {
      int g = this.grade();
      Draw.Letter[] l = f.letters[g];
      if (l == null) {
         l = f.letters[g] = new Draw.Letter[384];
      }

      Draw.Letter o = ch < l.length ? l[ch] : null;
      if (o != null && o.until >= this.now && o.until <= this.now + 5000L) {
         return o;
      }

      FormattedCharSequence t = this.styled(String.valueOf(ch), f).getVisualOrderText();
      Draw.Letter n = new Draw.Letter(t, mc.font.getSplitter().stringWidth(t), this.now + 3000L + ch * 3L);
      if (ch < l.length) {
         l[ch] = n;
      }

      return n;
   }

   private void letters(String s, float x, float cy, Draw.Font f, int c, float k) {
      for (int i = 0; i < s.length(); i++) {
         if (Character.isSurrogate(s.charAt(i))) {
            this.whole(s, x, cy, f, c, k);
            return;
         }
      }

      float pos = x * this.ratio;
      float y = Math.round((cy + (f.half - 7.0F) * k) * this.ratio) / this.ratio;
      Matrix3x2fStack m = this.ctx.pose();

      for (int i = 0; i < s.length(); i++) {
         Draw.Letter l = this.letter(s.charAt(i), f);
         if (s.charAt(i) != ' ') {
            m.pushMatrix();
            m.translate(Math.round(pos) / this.ratio, y);
            if (k != 1.0F) {
               m.scale(k, k);
            }

            this.ctx.text(mc.font, l.text, 0, 0, c, false);
            m.popMatrix();
         }

         pos += l.width * k * this.ratio;
      }
   }

   private void whole(String s, float x, float cy, Draw.Font f, int c, float k) {
      Matrix3x2fStack m = this.ctx.pose();
      m.pushMatrix();
      m.translate(Math.round(x * this.ratio) / this.ratio, Math.round((cy + (f.half - 7.0F) * k) * this.ratio) / this.ratio);
      if (k != 1.0F) {
         m.scale(k, k);
      }

      this.ctx.text(mc.font, this.word(s, f).text, 0, 0, c, false);
      m.popMatrix();
   }

   public void text(String s, float x, float cy, Draw.Font f, int c) {
      this.text(s, x, cy, f, c, 0.0F);
   }

   public void shadow(String s, float x, float cy, Draw.Font f, int c, float align) {
      float o = Math.max(this.px, 0.6F);
      this.text(s, x + o, cy + o, f, fade(-939524096, (c >>> 24) / 255.0F), align);
      this.text(s, x, cy, f, c, align);
   }

   public void spaced(String s, float x, float cy, Draw.Font f, int c, float gap) {
      float w = -gap;

      for (int i = 0; i < s.length(); i++) {
         w += this.width(s.substring(i, i + 1), f) + gap;
      }

      x -= w / 2.0F;

      for (int i = 0; i < s.length(); i++) {
         String k = s.substring(i, i + 1);
         this.text(k, x, cy, f, c, 0.0F);
         x += this.width(k, f) + gap;
      }
   }

   /** Überschrift mit Verlauf, jeder Buchstabe einzeln gesetzt, mittig um x. Ab und zu läuft ein Glanz darüber. Gibt die Breite zurück. */
   public float neon(String s, float x, float cy, Draw.Font f, float gap) {
      float w = -gap;

      for (int i = 0; i < s.length(); i++) {
         w += this.width(s.substring(i, i + 1), f) + gap;
      }

      int from = this.neon ? mix(Theme.on(), -1, 0.35F) : mix(Theme.second(), -1, 0.55F);
      int to = this.neon ? mix(Theme.second(), -1, 0.18F) : mix(Theme.on(), -1, 0.12F);
      this.ellipse(x, cy, w * 0.62F, 24.0F, new float[]{0.0F, 0.5F, 1.0F}, new int[]{fade(Theme.on(), 0.16F), fade(Theme.second(), 0.07F), Theme.second() & 0xFFFFFF});
      float at = x - w / 2.0F;
      float run = x - w / 2.0F - 40.0F + (this.now % 5200L) / 1500.0F * (w + 80.0F);

      for (int i = 0; i < s.length(); i++) {
         String k = s.substring(i, i + 1);
         float q = this.width(k, f);
         float near = (at + q / 2.0F - run) / 17.0F;
         this.text(k, at, cy, f, mix(mix(from, to, (at + q / 2.0F - x + w / 2.0F) / w), -1, 0.9F * (float)Math.exp(-near * near)), 0.0F);
         at += q + gap;
      }

      return w;
   }

   public String clip(String s, float max, Draw.Font f) {
      if (this.width(s, f) <= max) {
         return s;
      }

      while (s.length() > 1 && this.measure(s.stripTrailing() + "…", f) > max) {
         s = s.substring(0, s.length() - 1);
      }

      return s.stripTrailing() + "…";
   }

   public List<String> wrap(String s, float max, Draw.Font f) {
      List<String> out = new ArrayList<>();
      StringBuilder line = new StringBuilder();

      for (String word : s.split(" ")) {
         String next = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && this.measure(next, f) > max) {
            out.add(line.toString());
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(next);
         }
      }

      if (!line.isEmpty()) {
         out.add(line.toString());
      }

      return out;
   }

   public void item(ItemStack st, float x, float y, float size) {
      this.item(st, x, y, size, false);
   }

   public void item(ItemStack st, float x, float y, float size, boolean bar) {
      if (!st.isEmpty() && !(this.alpha < 0.3F)) {
         this.batch.flush(this.ctx);
         Matrix3x2fStack m = this.ctx.pose();
         m.pushMatrix();
         m.translate(x, y);
         m.scale(size / 16.0F, size / 16.0F);
         this.ctx.item(st, 0, 0);
         if (bar) {
            this.ctx.itemDecorations(mc.font, st, 0, 0);
         }

         m.popMatrix();
      }
   }

   public void scissor(float x, float y, float w, float h) {
      this.batch.flush(this.ctx);
      this.ctx.enableScissor((int)Math.floor(x), (int)Math.floor(y), (int)Math.ceil(x + w), (int)Math.ceil(y + h));
   }

   public void unscissor() {
      this.batch.flush(this.ctx);
      this.ctx.disableScissor();
   }

   public float[] project(double x, double y, double z) {
      return Projector.project(x, y, z, this.w, this.h);
   }

   public float[] project(Vec3 v) {
      return this.project(v.x, v.y, v.z);
   }

   public Vec3 camera() {
      return Projector.cam;
   }

   private static final float[] ENDS = new float[4], CORNERS = new float[16];

   public void line3d(Vec3 a, Vec3 b, float width, int c) {
      this.line3d(a.x, a.y, a.z, b.x, b.y, b.z, width, c);
   }

   public void line3d(double x1, double y1, double z1, double x2, double y2, double z2, float width, int c) {
      if (Projector.line(x1, y1, z1, x2, y2, z2, this.w, this.h, ENDS)) {
         this.line(ENDS[0], ENDS[1], ENDS[2], ENDS[3], width, c);
      }
   }

   public void circle3d(double x, double y, double z, double r, float width, int c) {
      int n = Math.max(24, Math.min(72, (int)(r * 16.0)));

      for (int i = 0; i < n; i++) {
         double a = i * Math.PI * 2.0 / n;
         double b = (i + 1) * Math.PI * 2.0 / n;
         this.line3d(x + Math.cos(a) * r, y, z + Math.sin(a) * r, x + Math.cos(b) * r, y, z + Math.sin(b) * r, width, c);
      }
   }

   public void box3d(AABB b, float width, int line, int fill) {
      if (fill >>> 24 > 0) {
         float[] s = CORNERS;
         boolean ok = true;

         for (int i = 0; i < 8 && ok; i++) {
            ok = Projector.project((i & 1) == 0 ? b.minX : b.maxX, (i & 4) == 0 ? b.minY : b.maxY, (i & 2) == 0 ? b.minZ : b.maxZ, this.w, this.h, s, i * 2);
         }

         Vec3 cam = Projector.cam;
         int c = this.a(fill);

         for (int i = 0; i < 6 && ok; i++) {
            // Nur die Seiten, die ich von hier aus sehe
            if (i == 0 ? cam.y < b.minY : i == 1 ? cam.y > b.maxY : i == 2 ? cam.z < b.minZ : i == 3 ? cam.z > b.maxZ : i == 4 ? cam.x < b.minX : cam.x > b.maxX) {
               int f = FACES[i][0] * 2, g = FACES[i][1] * 2, k = FACES[i][2] * 2, m = FACES[i][3] * 2;
               this.batch.quad(s[f], s[f + 1], c, s[g], s[g + 1], c, s[k], s[k + 1], c, s[m], s[m + 1], c);
            }
         }
      }

      if (line >>> 24 > 0) {
         for (int[] e : EDGES) {
            int i = e[0], j = e[1];
            this.line3d((i & 1) == 0 ? b.minX : b.maxX, (i & 4) == 0 ? b.minY : b.maxY, (i & 2) == 0 ? b.minZ : b.maxZ, (j & 1) == 0 ? b.minX : b.maxX, (j & 4) == 0 ? b.minY : b.maxY, (j & 2) == 0 ? b.minZ : b.maxZ, width, line);
         }
      }
   }

   public float[] rect2d(AABB b) {
      float x0 = Float.MAX_VALUE;
      float y0 = Float.MAX_VALUE;
      float x1 = -Float.MAX_VALUE;
      float y1 = -Float.MAX_VALUE;

      for (int i = 0; i < 8; i++) {
         float[] s = this.project((i & 1) == 0 ? b.minX : b.maxX, (i & 4) == 0 ? b.minY : b.maxY, (i & 2) == 0 ? b.minZ : b.maxZ);
         if (s == null) {
            return null;
         }

         x0 = Math.min(x0, s[0]);
         y0 = Math.min(y0, s[1]);
         x1 = Math.max(x1, s[0]);
         y1 = Math.max(y1, s[1]);
      }

      return !(x1 < 0.0F) && !(y1 < 0.0F) && !(x0 > this.w) && !(y0 > this.h) ? new float[]{x0, y0, x1, y1} : null;
   }

   public enum Font {
      SMALL("small", 9.0F, 0.633F),
      BODY("body", 10.5F, 0.633F),
      BOLD("bold", 10.5F, 0.633F),
      NAME("name", 12.0F, 0.66F),
      HEAD("head", 19.0F, 0.66F),
      TITLE("title", 24.0F, 0.66F),
      SUB("sub", 22.5F, 0.66F);

      final String id;
      public final float size;
      final float half;
      final Style[] styles = new Style[51];
      @SuppressWarnings("unchecked")
      final HashMap<String, Draw.Word>[] words = new HashMap[51];
      final Draw.Letter[][] letters = new Draw.Letter[51][];

      Font(String id, float size, float cap) {
         this.id = id;
         this.size = size;
         this.half = cap * size / 2.0F;
      }
   }

   private record Letter(FormattedCharSequence text, float width, long until) {
   }

   private record Word(Component text, int width, long until) {
   }

   private record Size(float w, float h, float r, int style, int seg) {
   }

   private record Icon(Path path, float k) {
   }

   /** Ein Umriss, von der linken oberen Ecke aus: die Punkte und wo es dort nach außen geht. */
   private static final class Shape {
      final float[] x;
      final float[] y;
      final float[] nx;
      final float[] ny;
      final Draw.Line line;

      Shape(float[][] o) {
         int n = o.length;
         this.x = new float[n];
         this.y = new float[n];
         this.nx = new float[n];
         this.ny = new float[n];

         for (int i = 0; i < n; i++) {
            this.x[i] = o[i][0];
            this.y[i] = o[i][1];
            this.nx[i] = o[i][2];
            this.ny[i] = o[i][3];
         }

         this.line = new Draw.Line(o, true);
      }
   }

   /** Ein Linienzug ohne doppelte Punkte, mit der Richtung, in der die Linie überall gleich dick wird. */
   private static final class Line {
      final int n;
      final boolean closed;
      final float[] x;
      final float[] y;
      final float[] mx;
      final float[] my;

      Line(float[][] pts, boolean closed) {
         float[] x = new float[pts.length];
         float[] y = new float[pts.length];
         int n = 0;

         for (float[] q : pts) {
            if (n == 0 || Math.hypot(q[0] - x[n - 1], q[1] - y[n - 1]) > 0.001) {
               x[n] = q[0];
               y[n++] = q[1];
            }
         }

         if (closed && n > 2 && Math.hypot(x[0] - x[n - 1], y[0] - y[n - 1]) < 0.001) {
            n--;
         }

         this.n = n;
         this.closed = closed;
         this.x = x;
         this.y = y;
         this.mx = new float[n];
         this.my = new float[n];

         for (int i = 0; i < n && n > 1; i++) {
            boolean a = closed || i > 0;
            boolean c = closed || i < n - 1;
            int p = (i + n - 1) % n;
            int q = (i + 1) % n;
            float ux = a ? normalX(x, y, p, i) : normalX(x, y, i, q);
            float uy = a ? normalY(x, y, p, i) : normalY(x, y, i, q);
            float vx = c ? normalX(x, y, i, q) : ux;
            float vy = c ? normalY(x, y, i, q) : uy;
            float sx = ux + vx;
            float sy = uy + vy;
            float len = sx * sx + sy * sy;
            float k = len < 0.2F ? 1.0F : Math.min(2.2F, 2.0F / len);
            this.mx[i] = len < 0.2F ? ux : sx * k;
            this.my[i] = len < 0.2F ? uy : sy * k;
         }
      }

      private static float normalX(float[] x, float[] y, int a, int b) {
         float dx = x[b] - x[a];
         float dy = y[b] - y[a];
         return -dy / (float)Math.sqrt(dx * dx + dy * dy);
      }

      private static float normalY(float[] x, float[] y, int a, int b) {
         float dx = x[b] - x[a];
         float dy = y[b] - y[a];
         return dx / (float)Math.sqrt(dx * dx + dy * dy);
      }
   }

   public interface Paint {
      int at(float var1, float var2);
   }
}
