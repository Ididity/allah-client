package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;

/** Das Bild bleibt, wo der Spieler hinschaut, auch wenn der Kopf gerade woanders hinschaut. Maus und Lauftasten gelten weiter fürs Bild. */
public final class Sight {
   private static final Minecraft mc = Minecraft.getInstance();
   private static boolean on;
   private static float yaw;
   private static float pitch;
   private static float drift;
   private static int ttl;
   private static Object world;

   private Sight() {
   }

   public static boolean split() {
      return on;
   }

   public static float yaw() {
      return on ? yaw : mc.player.getYRot();
   }

   public static float pitch() {
      return on ? pitch : mc.player.getXRot();
   }

   /** Trennt Bild und Kopf. Muss jeden Tick neu verlangt werden, danach dreht sich der Kopf wieder zum Bild. */
   public static void hold() {
      if (!on) {
         float[] o = Rot.offset();
         yaw = mc.player.getYRot() + o[0];
         pitch = mc.player.getXRot() + o[1];
         drift = 0.0F;
         world = mc.level;
         on = true;
      }

      ttl = 2;
   }

   public static void turn(double dx, double dy) {
      yaw += (float)(dx * 0.15);
      pitch = Compat.clamp(pitch + (float)(dy * 0.15), -90.0F, 90.0F);
   }

   public static void tick() {
      if (!on) {
         return;
      }

      if (mc.player == null || mc.level != world) {
         on = false;
      } else if (ttl > 0) {
         ttl--;
      } else if (Math.hypot(Mth.wrapDegrees(yaw - mc.player.getYRot()), pitch - mc.player.getXRot()) < 2.0) {
         on = false;
         Rot.glide(yaw, pitch);
      } else {
         Rot.look(() -> Rot.far(yaw, pitch), 900.0, 0.0, 1);
      }
   }

   /** Sofort wieder zusammen, zum Beispiel beim Beenden. */
   public static void drop() {
      if (on && mc.player != null && mc.level == world) {
         mc.player.setYRot(mc.player.getYRot() + Rot.notched(Mth.wrapDegrees(yaw - mc.player.getYRot())));
         mc.player.setXRot(Compat.clamp(mc.player.getXRot() + Rot.notched(pitch - mc.player.getXRot()), -90.0F, 90.0F));
      }

      on = false;
   }

   /** Die Lauftasten so umgesetzt, dass es vom Kopf aus in die Richtung geht, die im Bild gemeint ist. */
   public static Input keys(Input i) {
      int f = (i.forward() ? 1 : 0) - (i.backward() ? 1 : 0), s = (i.right() ? 1 : 0) - (i.left() ? 1 : 0);
      if (f == 0 && s == 0) {
         drift = 0.0F;
         return i;
      }

      float turn = Mth.wrapDegrees(yaw + (float)Math.toDegrees(Math.atan2(s, f)) - mc.player.getYRot());
      // Es gibt nur acht Richtungen: was eine zu weit links liegt, gleicht die nächste rechts wieder aus
      float a = 45.0F * Math.round(turn / 45.0F), other = a + (turn > a ? 45.0F : -45.0F), miss = drift + turn;
      if (Math.abs(miss - other) < Math.abs(miss - a)) {
         a = other;
      }

      drift = Compat.clamp(miss - a, -45.0F, 45.0F) * 0.8F;
      a = Mth.wrapDegrees(a);
      float b = Math.abs(a);
      return new Input(b < 67.5F, b > 112.5F, a < -22.5F && a > -157.5F, a > 22.5F && a < 157.5F, i.jump(), i.shift(), i.sprint() && b < 67.5F);
   }
}
