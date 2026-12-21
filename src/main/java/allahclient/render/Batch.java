package allahclient.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class Batch {
   private float[] xy = new float[1024];
   private int[] col = new int[512];
   private int n;

   public boolean isEmpty() {
      return this.n == 0;
   }

   private void v(float x, float y, int c) {
      if (this.n * 2 + 2 > this.xy.length) {
         this.xy = Arrays.copyOf(this.xy, this.xy.length * 2);
         this.col = Arrays.copyOf(this.col, this.col.length * 2);
      }

      this.xy[this.n * 2] = x;
      this.xy[this.n * 2 + 1] = y;
      this.col[this.n++] = c;
   }

   public void quad(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4) {
      if ((c1 | c2 | c3 | c4) >>> 24 != 0) {
         float area = x1 * y2 - x2 * y1 + (x2 * y3 - x3 * y2) + (x3 * y4 - x4 * y3) + (x4 * y1 - x1 * y4);
         if (area <= 0.0F) {
            this.v(x1, y1, c1);
            this.v(x2, y2, c2);
            this.v(x3, y3, c3);
            this.v(x4, y4, c4);
         } else {
            this.v(x1, y1, c1);
            this.v(x4, y4, c4);
            this.v(x3, y3, c3);
            this.v(x2, y2, c2);
         }
      }
   }

   public void flush(GuiGraphicsExtractor ctx) {
      if (this.n != 0) {
         Matrix3x2f pose = new Matrix3x2f(ctx.pose());
         float x0 = Float.MAX_VALUE;
         float y0 = Float.MAX_VALUE;
         float x1 = -Float.MAX_VALUE;
         float y1 = -Float.MAX_VALUE;

         for (int i = 0; i < this.n; i++) {
            x0 = Math.min(x0, this.xy[i * 2]);
            x1 = Math.max(x1, this.xy[i * 2]);
            y0 = Math.min(y0, this.xy[i * 2 + 1]);
            y1 = Math.max(y1, this.xy[i * 2 + 1]);
         }

         x0 = Math.max(x0, -20000.0F);
         y0 = Math.max(y0, -20000.0F);
         x1 = Math.min(x1, 20000.0F);
         y1 = Math.min(y1, 20000.0F);
         if (x1 > x0 || y1 > y0) {
            int bx = (int)Math.floor(x0);
            int by = (int)Math.floor(y0);
            ScreenRectangle b = new ScreenRectangle(bx, by, Math.max(1, (int)Math.ceil(x1) - bx), Math.max(1, (int)Math.ceil(y1) - by))
               .transformMaxBounds(pose);
            ScreenRectangle sc = ctx.scissorStack.peek();
            if (sc != null) {
               b = sc.intersection(b);
            }

            if (b != null) {
               ctx.guiRenderState.addGuiElement(new Batch.Element(pose, Arrays.copyOf(this.xy, this.n * 2), Arrays.copyOf(this.col, this.n), sc, b));
            }
         }

         this.n = 0;
      }
   }

   private record Element(Matrix3x2fc pose, float[] xy, int[] col, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer vc) {
         for (int i = 0; i < this.col.length; i++) {
            vc.addVertexWith2DPose(this.pose, this.xy[i * 2], this.xy[i * 2 + 1]).setColor(this.col[i]);
         }
      }

      @Override
//#if >=26.4
      public GuiPipeline pipeline() {
         return GuiPipeline.DEFAULT;
//#else
      public RenderPipeline pipeline() {
         return RenderPipelines.GUI;
//#endif
      }

      @Override
      public TextureSetup textureSetup() {
         return TextureSetup.noTexture();
      }
   }
}
