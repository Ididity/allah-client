package allahclient.render;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class Projector {
   private static final float NEAR = 0.05F;
   private static final Matrix4f VP = new Matrix4f();
   public static Vec3 cam = Vec3.ZERO;

   private Projector() {
   }

   public static void capture(Vec3 camera, Matrix4f view, Matrix4f projection) {
      cam = camera;
      VP.set(projection).mul(view);
   }

   private static Vector4f clip(double x, double y, double z) {
      return VP.transform(new Vector4f((float)(x - cam.x), (float)(y - cam.y), (float)(z - cam.z), 1.0F));
   }

   private static float[] screen(Vector4f v, float w, float h) {
      return new float[]{(v.x / v.w + 1.0F) / 2.0F * w, (1.0F - v.y / v.w) / 2.0F * h};
   }

   public static float[] project(double x, double y, double z, float w, float h) {
      Vector4f v = clip(x, y, z);
      return v.w < 0.05F ? null : screen(v, w, h);
   }

   public static float[] line(double x1, double y1, double z1, double x2, double y2, double z2, float w, float h) {
      Vector4f a = clip(x1, y1, z1);
      Vector4f b = clip(x2, y2, z2);
      if (a.w < 0.05F && b.w < 0.05F) {
         return null;
      }

      if (a.w < 0.05F) {
         a.lerp(b, (0.05F - a.w) / (b.w - a.w));
      } else if (b.w < 0.05F) {
         b.lerp(a, (0.05F - b.w) / (a.w - b.w));
      }

      float[] p = screen(a, w, h);
      float[] q = screen(b, w, h);
      return !(Math.max(p[0], q[0]) < 0.0F) && !(Math.max(p[1], q[1]) < 0.0F) && !(Math.min(p[0], q[0]) > w) && !(Math.min(p[1], q[1]) > h)
         ? new float[]{p[0], p[1], q[0], q[1]}
         : null;
   }
}
