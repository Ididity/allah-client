package methodclient.gui;

import methodclient.render.Draw;
import methodclient.render.Theme;
import java.util.ArrayList;
import java.util.List;

/** Kamera und Ablauf für das Bild hinter den Menüs und für die Start-Animation. p läuft von 0 bis 1: erst nah am Wort entlang, dann zurück. */
public final class Scene {
   public float p = 1.0F;
   public float swayX;
   public float swayY;
   public float horizon = 0.56F;
   public float size = 1.0F;
   public float light = -1.0F;
   public double time;
   public boolean word = true;
   public boolean dust = true;
   public boolean vignette = true;
   public float base;
   /** Wo das Wort oben rechts aufhört, als Anteil vom Bild. */
   public float endX = 0.78F;
   public float endY = 0.16F;
   private static final float NEAR = 0.06F;
   // Kamera und Licht für CrystalScene, CyberScene und DesertScene
   Draw d;
   float camX;
   float camY;
   float camZ;
   float cosY;
   float sinY;
   float cosP;
   float sinP;
   float foc;
   float midY;
   float sun;
   float wake;
   float lightX;
   float k;

   static float cl(double x) {
      return (float)Math.max(0.0, Math.min(1.0, x));
   }

   static float seg(float p, float a, float b) {
      return cl((p - a) / (b - a));
   }

   static float ss(float x) {
      return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
   }

   static float out(float x) {
      float i = 1.0F - cl(x);
      return 1.0F - i * i * i * i;
   }

   static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   static float rnd(int i) {
      double x = Math.sin(i * 127.1 + 311.7) * 43758.5453;
      return (float)(x - Math.floor(x));
   }

   float[] view(float x, float y, float z) {
      x -= this.camX;
      y -= this.camY;
      z -= this.camZ;
      float a = x * this.cosY - z * this.sinY;
      float b = x * this.sinY + z * this.cosY;
      return new float[]{a, y * this.cosP - b * this.sinP, b * this.cosP + y * this.sinP};
   }

   float sx(float[] v) {
      return this.d.w / 2.0F + v[0] / v[2] * this.foc;
   }

   float sy(float[] v) {
      return this.midY - v[1] / v[2] * this.foc;
   }

   void end(float x, float y) {
      float[] v = this.view(x, y, 0.0F);
      if (v[2] > 0.1F) {
         this.endX = this.sx(v) / this.d.w;
         this.endY = this.sy(v) / this.d.h;
      }
   }

   void poly(float[][] pts, int[] cols) {
      int n = pts.length;
      float[][] v = new float[n][];
      boolean all = true;

      for (int i = 0; i < n; i++) {
         v[i] = this.view(pts[i][0], pts[i][1], pts[i][2]);
         all &= v[i][2] > NEAR;
      }

      if (!all) {
         List<float[]> o = new ArrayList<>();
         List<Integer> c = new ArrayList<>();

         for (int i = 0; i < n; i++) {
            float[] a = v[i];
            float[] b = v[(i + 1) % n];
            boolean in = a[2] > NEAR;
            boolean in2 = b[2] > NEAR;
            if (in) {
               o.add(new float[]{this.sx(a), this.sy(a)});
               c.add(cols[i]);
            }

            if (in != in2) {
               float t = (NEAR - a[2]) / (b[2] - a[2]);
               float[] m = new float[]{lerp(a[0], b[0], t), lerp(a[1], b[1], t), NEAR};
               o.add(new float[]{this.sx(m), this.sy(m)});
               c.add(Draw.mix(cols[i], cols[(i + 1) % n], t));
            }
         }

         if (o.size() > 2) {
            this.d.fan(o.toArray(new float[0][]), c.stream().mapToInt(Integer::intValue).toArray());
         }
      } else {
         float[][] o = new float[n][];

         for (int i = 0; i < n; i++) {
            o[i] = new float[]{this.sx(v[i]), this.sy(v[i])};
         }

         this.d.fan(o, cols);
      }
   }

   void edge(float ax, float ay, float az, float bx, float by, float bz, int c, float width) {
      if (c >>> 24 >= 3) {
         float[] p = this.view(ax, ay, az);
         float[] q = this.view(bx, by, bz);
         if (!(p[2] < NEAR) || !(q[2] < NEAR)) {
            if (p[2] < NEAR || q[2] < NEAR) {
               float t = (NEAR - p[2]) / (q[2] - p[2]);
               float[] m = new float[]{lerp(p[0], q[0], t), lerp(p[1], q[1], t), NEAR};
               if (p[2] < NEAR) {
                  p = m;
               } else {
                  q = m;
               }
            }

            this.d.line(this.sx(p), this.sy(p), this.sx(q), this.sy(q), width * this.k, c);
         }
      }
   }

   public void paint(Draw draw) {
      this.d = draw;
      this.k = this.d.h / 540.0F * 0.67F;
      float pull = ss(seg(this.p, 0.34F, 0.6F));
      float gl = seg(this.p, 0.0F, 0.68F);
      float post = seg(this.p, 0.6F, 1.0F);
      this.sun = this.light >= 0.0F ? this.light : ss(seg(this.p, 0.46F, 0.74F));
      this.wake = ss(seg(this.p, 0.01F, 0.16F));
      this.foc = this.d.h / 2.0F / (float)Math.tan(0.36);
      this.midY = this.d.h * this.horizon;
      this.camX = lerp(lerp(-2.9F, 0.9F, gl), 0.0F, pull) + this.swayX * 0.22F;
      this.camY = lerp(lerp(0.2F, 0.5F, gl), 0.43F, pull) + this.swayY * 0.05F;
      this.camZ = lerp(lerp(-0.75F, -1.25F, gl), (-5.75F + post * 0.45F) / this.size, pull);
      float yaw = lerp(lerp(1.08F, 0.6F, gl), 0.0F, pull) - this.swayX * 0.038F;
      float pit = lerp(lerp(0.1F, 0.07F, gl), 0.012F, pull);
      this.cosY = (float)Math.cos(yaw);
      this.sinY = (float)Math.sin(yaw);
      this.cosP = (float)Math.cos(pit);
      this.sinP = (float)Math.sin(pit);
      this.lightX = this.p < 0.5F
         ? lerp(-3.0F, 1.9F, ss(seg(this.p, 0.04F, 0.5F)))
         : (this.p < 1.0F ? lerp(-3.6F, 4.2F, ss(seg(this.p, 0.7F, 0.93F))) : -4.4F + (float)(this.time % 9.0) * 1.5F);
      if (Theme.cyber()) {
         CyberScene.paint(this);
      } else if (Theme.sand()) {
         DesertScene.paint(this);
      } else {
         CrystalScene.paint(this);
      }
   }

   static float[][] cutX(float[][] f, float k, int side) {
      return cut(f, k, side, 0);
   }

   static float[][] cutY(float[][] f, float k, int side) {
      return cut(f, k, side, 1);
   }

   private static float[][] cut(float[][] f, float k, int side, int ax) {
      List<float[]> o = new ArrayList<>(f.length + 2);

      for (int i = 0; i < f.length; i++) {
         float[] a = f[i];
         float[] b = f[(i + 1) % f.length];
         boolean in = (a[ax] - k) * side >= -1.0E-6F;
         boolean in2 = (b[ax] - k) * side >= -1.0E-6F;
         if (in) {
            o.add(a);
         }

         if (in != in2) {
            float t = (k - a[ax]) / (b[ax] - a[ax]);
            o.add(new float[]{lerp(a[0], b[0], t), lerp(a[1], b[1], t)});
         }
      }

      return o.toArray(new float[0][]);
   }

   /** Ein Buchstabe: Breite, Umrisse (außen gegen den Uhrzeigersinn, Löcher mit ihm) und geschliffene Flächen. Ecken mit dritter Zahl 1 liegen auf dem Grat. */
   record Glyph(float width, float[][][] outline, float[][][] faces) {
      Glyph(float width, float[][] outline, float[][][] faces) {
         this(width, new float[][][]{outline}, faces);
      }
   }
}
