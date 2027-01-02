package methodclient.render;

import methodclient.util.Rot;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class Projector {
   private static final float NEAR = 0.05F;
   private static final Matrix4f VP = new Matrix4f();
   public static Vec3 cam = Vec3.ZERO;
   private static float half = 1.4F;
   private static long at = Long.MIN_VALUE;

   private Projector() {
   }

   public static void capture(Vec3 camera, Matrix4f view, Matrix4f projection) {
      cam = camera;
      at = Rot.clock.getAsLong();
      VP.set(projection).mul(view);
      // Von der Bildmitte bis in die Ecke
      float x = 1.0F / Math.max(0.05F, Math.abs(projection.m00()));
      float y = 1.0F / Math.max(0.05F, Math.abs(projection.m11()));
      half = (float)Math.atan(Math.sqrt(x * x + y * y));
   }

   /** Halber Öffnungswinkel vom letzten Bild, von der Mitte bis in die Ecke. */
   public static float half() {
      return half;
   }

   /** Wird das Spiel gerade gezeichnet? Bei verkleinertem Fenster nicht. */
   public static boolean fresh() {
      long ago = Rot.clock.getAsLong() - at;
      return at != Long.MIN_VALUE && ago >= 0L && ago < 500000000L;
   }

   /** Liegt diese Stelle im letzten Bild? Was davor steht, ist hier egal. */
   public static boolean shows(Vec3 p) {
      Vector4f v = clip(p.x, p.y, p.z);
      return v.w > 0.05F && Math.abs(v.x) <= v.w && Math.abs(v.y) <= v.w;
   }

   private static Vector4f clip(double x, double y, double z) {
      return clip(new Vector4f(), x, y, z);
   }

   private static Vector4f clip(Vector4f into, double x, double y, double z) {
      return VP.transform(into.set((float)(x - cam.x), (float)(y - cam.y), (float)(z - cam.z), 1.0F));
   }

   private static float[] screen(Vector4f v, float w, float h) {
      return new float[]{(v.x / v.w + 1.0F) / 2.0F * w, (1.0F - v.y / v.w) / 2.0F * h};
   }

   public static float[] project(double x, double y, double z, float w, float h) {
      Vector4f v = clip(x, y, z);
      return v.w < 0.05F ? null : screen(v, w, h);
   }

   private static final Vector4f A = new Vector4f(), B = new Vector4f();

   /** Wie project(), schreibt aber ab at in out. Falsch: hinter mir. Nur auf dem Zeichen-Thread. */
   public static boolean project(double x, double y, double z, float w, float h, float[] out, int at) {
      Vector4f v = clip(A, x, y, z);
      if (v.w < 0.05F) {
         return false;
      }

      out[at] = (v.x / v.w + 1.0F) / 2.0F * w;
      out[at + 1] = (1.0F - v.y / v.w) / 2.0F * h;
      return true;
   }

   /** Vor dem Teilen: x, y und w in out ab at. Unter 0.05 ist w hinter mir. Nur auf dem Zeichen-Thread. */
   static void raw(double x, double y, double z, float[] out, int at) {
      Vector4f v = clip(A, x, y, z);
      out[at] = v.x;
      out[at + 1] = v.y;
      out[at + 2] = v.w;
   }

   /** Eine Linie auf dem Bildschirm: x1, y1, x2, y2 in out. Falsch: nichts davon zu sehen. Nur auf dem Zeichen-Thread. */
   public static boolean line(double x1, double y1, double z1, double x2, double y2, double z2, float w, float h, float[] out) {
      Vector4f a = clip(A, x1, y1, z1);
      Vector4f b = clip(B, x2, y2, z2);
      if (a.w < 0.05F && b.w < 0.05F) {
         return false;
      }

      if (a.w < 0.05F) {
         a.lerp(b, (0.05F - a.w) / (b.w - a.w));
      } else if (b.w < 0.05F) {
         b.lerp(a, (0.05F - b.w) / (a.w - b.w));
      }

      float px = (a.x / a.w + 1.0F) / 2.0F * w, py = (1.0F - a.y / a.w) / 2.0F * h;
      float qx = (b.x / b.w + 1.0F) / 2.0F * w, qy = (1.0F - b.y / b.w) / 2.0F * h;
      out[0] = px;
      out[1] = py;
      out[2] = qx;
      out[3] = qy;
      return !(Math.max(px, qx) < 0.0F) && !(Math.max(py, qy) < 0.0F) && !(Math.min(px, qx) > w) && !(Math.min(py, qy) > h);
   }
}
