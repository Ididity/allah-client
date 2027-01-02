package methodclient.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import methodclient.render.Draw;
import methodclient.render.Icons;
import methodclient.render.Path;
import methodclient.render.Theme;

/** Der Rahmen, das Sternmuster und die Reiter vom Menü im Stil Allah, genau wie vor dem neuen Aussehen. */
final class SandLook {
   private static final float[][] STAR = new float[16][];
   private static final Path ARCH = Path.of("M0 111V44C0 19.8 28.2 12.3 47 0C65.8 12.3 94 19.8 94 44V111Z");

   private SandLook() {
   }

   static void panel(Draw d, float ox, float oy, float see, boolean pattern) {
      float x = ox + 90.0F;
      float y = oy + 61.3F;
      float w = 780.0F;
      float h = 382.7F;
      float mid = x + w / 2.0F;
      float[][] o = crest(d, x, y, w, h, 14.7F, 0.0F);
      d.glow(x + 4.0F, y + 6.0F, w - 8.0F, h - 4.0F, 14.0F, 26.0F, 0x90000000);
      d.fill(mid, y + h / 2.0F, o, (px, py) -> Draw.fade(Draw.mix(Theme.bg(), Theme.deep(), (py - y) / h), see));
      if (pattern) {
         lattice(d, x, y, w, mid);
      }

      d.stroke(o, true, 1.15F, (px, py) -> Theme.metal((px - x + py - y) / (w + h)));
      int thin = Draw.fade(Draw.mix(Theme.on(), Theme.bg(), 0.2F), 0.42F);
      d.stroke(crest(d, x + 6.0F, y + 6.0F, w - 12.0F, h - 12.0F, 13.3F, 4.0F), true, 0.7F, (px, py) -> thin);
      Icons.mark(d, mid - 13.5F, oy + 28.5F, 27.0F, Theme.on());
      float l = x + 20.0F;
      float q = w - 40.0F;
      d.stroke(new float[][]{{l, oy + 105.3F}, {l + q / 2.0F, oy + 105.3F}, {l + q, oy + 105.3F}}, false, 0.8F, (px, py) -> Draw.fade(Theme.metal((px - l) / q), 0.5F));
      d.line(ox + 390.0F, oy + 117.3F, ox + 390.0F, oy + 427.0F, 0.7F, thin);
   }

   /** Ein Reiter: eine Nische mit spitzem Bogen. lit 0 bis 1: wie hell, on: angewählt. */
   static void niche(Draw d, float x, float y, float w, float h, float lit, boolean on) {
      float ky = 0.736F;
      float kx = ky * (w / 70.7F);
      float[][] o = Draw.normals(Path.at(open(ARCH.lines.getFirst()), x + 0.7F, y + 0.7F, kx, ky));
      d.fill(x + w / 2.0F, y + h * 0.55F, o, (px, py) -> Draw.mix(Draw.mix(Theme.bg(), Theme.raised(), lit), Theme.deep(), (py - y) / h * 0.8F) & 0xFFFFFF | 0xF6000000);
      if (lit > 0.02F) {
         d.ellipse(
            x + w / 2.0F, y + 36.0F, 26.0F, 24.0F, new float[]{0.0F, 0.5F, 1.0F}, new int[]{Draw.fade(Theme.on(), 0.3F * lit), Draw.fade(Theme.on(), 0.13F * lit), Theme.on() & 0xFFFFFF}
         );
      }

      d.stroke(o, true, on ? 1.4F : 0.9F, (px, py) -> Draw.mix(Draw.mix(Theme.on(), Theme.bg(), 0.42F), Theme.metal((px - x + py - y) / (w + h)), Math.max(lit, 0.15F)));
      float[][] in = Draw.normals(Path.at(open(ARCH.lines.getFirst()), x + 4.7F, y + 5.9F, kx * 0.873F, ky * 0.937F));
      d.stroke(in, true, 0.7F, (px, py) -> Draw.fade(Theme.on(), 0.2F + 0.4F * lit));
   }

   static float[][] star(float var0, float var1, float var2) {
      float[][] var3 = new float[10][];

      for (int var4 = 0; var4 < 10; var4++) {
         double var5 = (-Math.PI / 2) + var4 * Math.PI / 5.0;
         float var7 = var4 % 2 == 0 ? var2 : var2 * 0.45F;
         var3[var4] = new float[]{var0 + (float)(Math.cos(var5) * var7), var1 + (float)(Math.sin(var5) * var7)};
      }

      return Draw.normals(var3);
   }

   private static float[][] open(float[][] var0) {
      return Arrays.copyOf(var0, var0.length - 1);
   }

   private static float[][] crest(Draw d, float var1, float var2, float var3, float var4, float var5, float var6) {
      ArrayList<float[]> var7 = new ArrayList<>();
      float[][] var8 = d.outline(var1, var2, var3, var4, var5, Theme.corners());
      float var9 = var1 + var3 / 2.0F;
      boolean var10 = false;

      for (int var11 = 0; var11 < var8.length; var11++) {
         var7.add(var8[var11]);
         boolean var12 = !var10 && var8[var11][0] < var9 && var8[(var11 + 1) % var8.length][0] > var9 && Math.abs(var8[var11][1] - var2) < 0.6F;
         if (var12) {
            var10 = true;
            float var13 = var3 / 780.0F;
            float[][] var14 = new float[][]{
               {-166.7F, 0.0F}, {-103.3F, 0.0F}, {-83.3F, -3.9F}, {-56.7F, -16.2F}, {-33.3F, -27.8F}, {-13.3F, -28.6F}, {0.0F, -38.7F + var6}
            };
            ArrayList<float[]> var15 = new ArrayList<>();
            bez(var15, var14, 0);
            bez(var15, var14, 3);
            var15.add(var14[6]);

            for (float[] var17 : var15) {
               var7.add(new float[]{var9 + var17[0] * var13, var2 + var17[1] * (1.0F - var6 * 0.02F)});
            }

            for (int var21 = var15.size() - 2; var21 >= 0; var21--) {
               var7.add(new float[]{var9 - ((float[])var15.get(var21))[0] * var13, var2 + ((float[])var15.get(var21))[1] * (1.0F - var6 * 0.02F)});
            }
         }
      }

      ArrayList<float[]> var18 = new ArrayList<>();

      for (float[] var20 : var7) {
         if (var18.isEmpty() || Math.hypot(var20[0] - ((float[])var18.getLast())[0], var20[1] - ((float[])var18.getLast())[1]) > 0.05) {
            var18.add(var20);
         }
      }

      if (Math.hypot(((float[])var18.getFirst())[0] - ((float[])var18.getLast())[0], ((float[])var18.getFirst())[1] - ((float[])var18.getLast())[1]) < 0.05) {
         var18.removeLast();
      }

      return Draw.normals(var18.toArray(new float[0][]));
   }

   private static void bez(List<float[]> var0, float[][] var1, int var2) {
      for (int var3 = 0; var3 < 12; var3++) {
         float var4 = var3 / 12.0F;
         float var5 = 1.0F - var4;
         float var6 = var5 * var5 * var5;
         float var7 = 3.0F * var5 * var5 * var4;
         float var8 = 3.0F * var5 * var4 * var4;
         float var9 = var4 * var4 * var4;
         var0.add(
            new float[]{
               var6 * var1[var2][0] + var7 * var1[var2 + 1][0] + var8 * var1[var2 + 2][0] + var9 * var1[var2 + 3][0],
               var6 * var1[var2][1] + var7 * var1[var2 + 1][1] + var8 * var1[var2 + 2][1] + var9 * var1[var2 + 3][1]
            }
         );
      }
   }

   private static void lattice(Draw d, float var1, float var2, float var3, float var4) {
      float var5 = 30.67F;
      int var6 = Draw.mix(Theme.on(), Theme.second(), 0.15F);

      for (int var7 = 0; var7 < 26; var7++) {
         for (int var8 = -2; var8 < 4; var8++) {
            float var9 = var4 + (var7 - 12.5F) * var5;
            float var10 = var2 + (var8 + 0.35F) * var5;

            for (int var11 = 0; var11 < 16; var11++) {
               float[] var12 = STAR[var11];
               float[] var13 = STAR[(var11 + 1) % 16];
               float var14 = var9 + var12[0] * var5;
               float var15 = var10 + var12[1] * var5;
               float var16 = var9 + var13[0] * var5;
               float var17 = var10 + var13[1] * var5;
               if (!(var14 < var1 + 16.0F)
                  && !(var16 < var1 + 16.0F)
                  && !(var14 > var1 + var3 - 16.0F)
                  && !(var16 > var1 + var3 - 16.0F)
                  && !(var15 < roof(var14, var4, var2) + 5.0F)
                  && !(var17 < roof(var16, var4, var2) + 5.0F)) {
                  float var18 = 0.26F * Math.max(0.0F, 1.0F - ((var15 + var17) / 2.0F - var2 + 38.0F) / 112.0F);
                  if (var18 > 0.01F) {
                     d.line(var14, var15, var16, var17, 0.7F, Draw.fade(var6, var18));
                  }
               }
            }
         }
      }
   }

   private static float roof(float var0, float var1, float var2) {
      float var3 = Math.abs(var0 - var1);
      return var3 > 150.0F ? var2 : (var3 > 56.7F ? var2 - 16.2F * (150.0F - var3) / 93.3F : var2 - 16.2F - 22.5F * (56.7F - var3) / 56.7F);
   }

   static {
      for (int i = 0; i < 16; i++) {
         double a = i * Math.PI / 8.0;
         double r = i % 2 == 0 ? 0.5 : 0.5 * Math.cos(Math.PI / 4) / Math.cos(Math.PI / 8);
         STAR[i] = new float[]{(float)(Math.cos(a) * r), (float)(Math.sin(a) * r)};
      }
   }
}
