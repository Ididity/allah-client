package allahclient.render;

import allahclient.modules.Client;
import com.mojang.blaze3d.platform.Window;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
   private static final Map<String, Style> STYLES = new HashMap<>();
   private static final Map<String, Identifier> IMAGES = new HashMap<>();
   public final GuiGraphicsExtractor ctx;
   private final Batch batch = new Batch();
   public final float w;
   public final float h;
   public float ratio;
   private float px;
   public float alpha = 1.0F;
   public final float partial;
   private static final float[][] EDGE_N = new float[][]{{-1.0F, 0.0F}, {0.0F, -1.0F}, {1.0F, 0.0F}, {0.0F, 1.0F}};
   private float held;
   private static final Map<String, Draw.Letter[]> LETTERS = new HashMap<>();
   private static long lettersAt;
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
      this.form(x, y, w, h, r, (a, b) -> c, Theme.corners());
   }

   public void roundH(float x, float y, float w, float h, float r, int l, int rr) {
      this.form(x, y, w, h, r, (a, b) -> mix(l, rr, (a - x) / w), Theme.corners());
   }

   public void roundV(float x, float y, float w, float h, float r, int t, int b) {
      this.form(x, y, w, h, r, (a, c) -> mix(t, b, (c - y) / h), Theme.corners());
   }

   public void pill(float x, float y, float w, float h, int l, int r) {
      this.form(x, y, w, h, h / 2.0F, (a, b) -> mix(l, r, (a - x) / w), 2);
   }

   public void form(float x, float y, float w, float h, float r, Draw.Paint p, int style) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         this.fill(x + w / 2.0F, y + h / 2.0F, this.outline(x, y, w, h, r, style), p);
      }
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
      r = Math.min(r, Math.min(w, h) / 2.0F);
      if (style == 3) {
         r = 0.0F;
      }

      List<float[]> o = new ArrayList<>();
      int seg = style != 1 && !(r < 0.4F) ? Math.max(3, Math.min(16, Math.round((float)Math.sqrt(r * this.ratio) * 2.4F))) : 1;

      for (int k = 0; k < 4; k++) {
         boolean right = k == 1 || k == 2;
         boolean low = k >= 2;
         float X = right ? x + w : x;
         float Y = low ? y + h : y;
         if (style != 0) {
            float cx = right ? X - r : X + r;
            float cy = low ? Y - r : Y + r;

            for (int s = 0; s <= seg; s++) {
               double t = Math.PI + k * Math.PI / 2.0 + s * Math.PI / 2.0 / seg;
               float nx = (float)Math.cos(t);
               float ny = (float)Math.sin(t);
               o.add(new float[]{cx + nx * r, cy + ny * r, nx, ny});
            }
         } else {
            o.add(new float[]{X + (k == 1 ? -r : (k == 3 ? r : 0.0F)), Y + (k == 0 ? r : (k == 2 ? -r : 0.0F)), EDGE_N[k][0], EDGE_N[k][1]});

            for (int s = 0; s <= seg; s++) {
               double t = (Math.PI / 2) * (k + 1) - (Math.PI / 2) * s / seg;
               float c = (float)Math.cos(t);
               float i = (float)Math.sin(t);
               o.add(new float[]{X + c * r, Y + i * r, -c, -i});
            }

            int e = (k + 1) % 4;
            o.add(new float[]{X + (k == 0 ? r : (k == 2 ? -r : 0.0F)), Y + (k == 1 ? r : (k == 3 ? -r : 0.0F)), EDGE_N[e][0], EDGE_N[e][1]});
         }
      }

      return o.toArray(new float[0][]);
   }

   public void border(float x, float y, float w, float h, float r, float t, int c) {
      this.border(x, y, w, h, r, t, c, Theme.corners());
   }

   public void border(float x, float y, float w, float h, float r, float t, int c, int style) {
      this.stroke(this.outline(x, y, w, h, r, style), true, t, (a, b) -> c);
   }

   public void frame(float x, float y, float w, float h, float r, float t, float opacity) {
      this.stroke(this.outline(x, y, w, h, r, Theme.corners()), true, t, (a, b) -> fade(Theme.metal((a - x + b - y) / (w + h)), opacity));
   }

   public void glow(float x, float y, float w, float h, float r, float size, int c) {
      float[][] o = this.outline(x, y, w, h, Math.max(1.0F, r), 2);
      int full = this.a(c);
      float[] d = new float[]{0.0F, 0.2F, 0.45F, 0.7F, 1.0F};
      float[] s = new float[]{1.0F, 0.58F, 0.26F, 0.08F, 0.0F};

      for (int i = 0; i < o.length; i++) {
         float[] p = o[i];
         float[] q = o[(i + 1) % o.length];

         for (int k = 0; k < 4; k++) {
            float f0 = d[k] * size;
            float f1 = d[k + 1] * size;
            int c0 = fade(full, s[k]);
            int c1 = fade(full, s[k + 1]);
            this.batch
               .quad(
                  p[0] + p[2] * f0,
                  p[1] + p[3] * f0,
                  c0,
                  p[0] + p[2] * f1,
                  p[1] + p[3] * f1,
                  c1,
                  q[0] + q[2] * f1,
                  q[1] + q[3] * f1,
                  c1,
                  q[0] + q[2] * f0,
                  q[1] + q[3] * f0,
                  c0
               );
         }
      }
   }

   public void circle(float cx, float cy, float r, int c) {
      this.form(cx - r, cy - r, r * 2.0F, r * 2.0F, r, (a, b) -> c, 2);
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

      for (int i = 0; i < n; i++) {
         double t0 = i * Math.PI * 2.0 / n;
         double t1 = (i + 1) * Math.PI * 2.0 / n;
         float x0 = (float)Math.cos(t0) * rx;
         float y0 = (float)Math.sin(t0) * ry;
         float x1 = (float)Math.cos(t1) * rx;
         float y1 = (float)Math.sin(t1) * ry;

         for (int k = 0; k + 1 < stops.length; k++) {
            float f = stops[k];
            float g = stops[k + 1];
            this.batch
               .quad(cx + x0 * f, cy + y0 * f, c[k], cx + x0 * g, cy + y0 * g, c[k + 1], cx + x1 * g, cy + y1 * g, c[k + 1], cx + x1 * f, cy + y1 * f, c[k]);
         }
      }
   }

   public void pearl(float cx, float cy, float r, int c) {
      int light = mix(c, -1, 0.82F);
      int dark = mix(c, -16777216, 0.34F);
      float hx = cx - r * 0.3F;
      float hy = cy - r * 0.36F;
      this.fill(hx, hy, this.outline(cx - r, cy - r, r * 2.0F, r * 2.0F, r, 2), (x, y) -> {
         if (x == hx && y == hy) {
            return light;
         }

         float t = ((x - cx) * 0.55F + (y - cy) * 0.83F) / r;
         return t < 0.0F ? mix(c, light, -t * 0.55F) : mix(c, dark, t);
      });
   }

   public void ring(float cx, float cy, float r, float width, int c) {
      this.stroke(this.outline(cx - r, cy - r, r * 2.0F, r * 2.0F, r, 2), true, width, (x, y) -> c);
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

   public void stroke(float[][] pts, boolean closed, float width, Draw.Paint p) {
      List<float[]> l = new ArrayList<>();

      for (float[] q : pts) {
         if (l.isEmpty() || Math.hypot(q[0] - l.getLast()[0], q[1] - l.getLast()[1]) > 0.001) {
            l.add(q);
         }
      }

      if (closed && l.size() > 2 && Math.hypot(l.getFirst()[0] - l.getLast()[0], l.getFirst()[1] - l.getLast()[1]) < 0.001) {
         l.removeLast();
      }

      int n = l.size();
      if (n >= 2) {
         float[][] m = new float[n][];

         for (int i = 0; i < n; i++) {
            float[] a = !closed && i <= 0 ? null : l.get((i + n - 1) % n);
            float[] b = l.get(i);
            float[] c = !closed && i >= n - 1 ? null : l.get((i + 1) % n);
            float[] u = a == null ? null : normal(a, b);
            float[] v = c == null ? null : normal(b, c);
            if (u == null) {
               u = v;
            }

            if (v == null) {
               v = u;
            }

            float mx = u[0] + v[0];
            float my = u[1] + v[1];
            float len = mx * mx + my * my;
            float k = len < 0.2F ? 1.0F : Math.min(2.2F, 2.0F / len);
            m[i] = len < 0.2F ? u : new float[]{mx * k, my * k};
         }

         float in = Math.max(0.0F, width / 2.0F - this.px / 2.0F);
         float out = in + this.px;

         for (int i = 0; i < (closed ? n : n - 1); i++) {
            int j = (i + 1) % n;
            float[] s = l.get(i);
            float[] e = l.get(j);
            float[] ns = m[i];
            float[] ne = m[j];
            int c1 = this.a(p.at(s[0], s[1]));
            int c2 = this.a(p.at(e[0], e[1]));
            int z1 = c1 & 16777215;
            int z2 = c2 & 16777215;
            this.batch
               .quad(
                  s[0] - ns[0] * in,
                  s[1] - ns[1] * in,
                  c1,
                  s[0] + ns[0] * in,
                  s[1] + ns[1] * in,
                  c1,
                  e[0] + ne[0] * in,
                  e[1] + ne[1] * in,
                  c2,
                  e[0] - ne[0] * in,
                  e[1] - ne[1] * in,
                  c2
               );
            this.batch
               .quad(
                  s[0] + ns[0] * in,
                  s[1] + ns[1] * in,
                  c1,
                  s[0] + ns[0] * out,
                  s[1] + ns[1] * out,
                  z1,
                  e[0] + ne[0] * out,
                  e[1] + ne[1] * out,
                  z2,
                  e[0] + ne[0] * in,
                  e[1] + ne[1] * in,
                  c2
               );
            this.batch
               .quad(
                  s[0] - ns[0] * in,
                  s[1] - ns[1] * in,
                  c1,
                  s[0] - ns[0] * out,
                  s[1] - ns[1] * out,
                  z1,
                  e[0] - ne[0] * out,
                  e[1] - ne[1] * out,
                  z2,
                  e[0] - ne[0] * in,
                  e[1] - ne[1] * in,
                  c2
               );
         }
      }
   }

   private static float[] normal(float[] a, float[] b) {
      float dx = b[0] - a[0];
      float dy = b[1] - a[1];
      float l = (float)Math.sqrt(dx * dx + dy * dy);
      return new float[]{-dy / l, dx / l};
   }

   public void icon(Path p, float x, float y, float size, float width, int c) {
      float k = size / 24.0F;

      for (float[][] l : p.lines) {
         this.stroke(Path.at(l, x, y, k, k), false, width, (a, b) -> c);
      }
   }

   public void image(String name, float x, float y, float size, int tint) {
      this.batch.flush(this.ctx);
      float need = size * this.ratio;
      int res = need <= 72.0F ? 64 : (need <= 144.0F ? 128 : 192);
      Identifier id = IMAGES.computeIfAbsent(name + "_" + res, n -> Identifier.fromNamespaceAndPath("allahclient", "textures/gui/icons/" + n + ".png"));
      Matrix3x2fStack m = this.ctx.pose();
      m.pushMatrix();
      m.translate(x, y).scale(size / res, size / res);
      this.ctx.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, res, res, res, res, this.a(tint));
      m.popMatrix();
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

   private Style style(Draw.Font f) {
      int r = Math.round(step(this.held > 0.0F ? this.held : this.ratio) * 100.0F);
      return STYLES.computeIfAbsent(f.id + "_" + r, k -> Style.EMPTY.withFont(new Resource(Identifier.fromNamespaceAndPath("allahclient", k))));
   }

   public Component styled(String s, Draw.Font f) {
      return Component.literal(s).setStyle(this.style(f));
   }

   public float width(String s, Draw.Font f) {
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
      long now = System.currentTimeMillis();
      if (now - lettersAt > 3000L) {
         LETTERS.clear();
         lettersAt = now;
      }

      Draw.Letter[] l = LETTERS.computeIfAbsent(f.id + step(this.ratio), k -> new Draw.Letter[384]);
      if (ch < l.length && l[ch] != null) {
         return l[ch];
      }

      FormattedCharSequence t = this.styled(String.valueOf(ch), f).getVisualOrderText();
      Draw.Letter n = new Draw.Letter(t, mc.font.getSplitter().stringWidth(t));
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

      this.ctx.text(mc.font, this.styled(s, f), 0, 0, c, false);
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

   public String clip(String s, float max, Draw.Font f) {
      if (this.width(s, f) <= max) {
         return s;
      }

      while (s.length() > 1 && this.width(s.stripTrailing() + "…", f) > max) {
         s = s.substring(0, s.length() - 1);
      }

      return s.stripTrailing() + "…";
   }

   public List<String> wrap(String s, float max, Draw.Font f) {
      List<String> out = new ArrayList<>();
      StringBuilder line = new StringBuilder();

      for (String word : s.split(" ")) {
         String next = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && this.width(next, f) > max) {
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

   public void line3d(Vec3 a, Vec3 b, float width, int c) {
      this.line3d(a.x, a.y, a.z, b.x, b.y, b.z, width, c);
   }

   public void line3d(double x1, double y1, double z1, double x2, double y2, double z2, float width, int c) {
      float[] l = Projector.line(x1, y1, z1, x2, y2, z2, this.w, this.h);
      if (l != null) {
         this.line(l[0], l[1], l[2], l[3], width, c);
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
      double[][] p = new double[8][];

      for (int i = 0; i < 8; i++) {
         p[i] = new double[]{(i & 1) == 0 ? b.minX : b.maxX, (i & 4) == 0 ? b.minY : b.maxY, (i & 2) == 0 ? b.minZ : b.maxZ};
      }

      if (fill >>> 24 > 0) {
         float[][] s = new float[8][];
         boolean ok = true;

         for (int i = 0; i < 8 && ok; i++) {
            ok = (s[i] = this.project(p[i][0], p[i][1], p[i][2])) != null;
         }

         Vec3 cam = Projector.cam;
         boolean[] vis = new boolean[]{cam.y < b.minY, cam.y > b.maxY, cam.z < b.minZ, cam.z > b.maxZ, cam.x < b.minX, cam.x > b.maxX};
         if (ok) {
            for (int i = 0; i < 6; i++) {
               if (vis[i]) {
                  int[] f = FACES[i];
                  int c = this.a(fill);
                  this.batch.quad(s[f[0]][0], s[f[0]][1], c, s[f[1]][0], s[f[1]][1], c, s[f[2]][0], s[f[2]][1], c, s[f[3]][0], s[f[3]][1], c);
               }
            }
         }
      }

      if (line >>> 24 > 0) {
         for (int[] e : EDGES) {
            this.line3d(p[e[0]][0], p[e[0]][1], p[e[0]][2], p[e[1]][0], p[e[1]][1], p[e[1]][2], width, line);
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

      Font(String id, float size, float cap) {
         this.id = id;
         this.size = size;
         this.half = cap * size / 2.0F;
      }
   }

   private record Letter(FormattedCharSequence text, float width) {
   }

   public interface Paint {
      int at(float var1, float var2);
   }
}
