package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Meine Fallhöhe so, wie der Server sie zählt: Sobald ich höher komme oder eine Perle mich versetzt, fängt er wieder bei 0 an. Das Spiel selbst lässt die alte Zahl stehen. */
public final class Fallen {
   private static LocalPlayer me;
   private static Vec3 last = Vec3.ZERO;

   private Fallen() {
   }

   public static void tick() {
      LocalPlayer p = Minecraft.getInstance().player;
      if (p != null) {
         Vec3 at = p.position();
         // So weit kommt niemand in einem Tick, das war eine Perle
         if (p == me && (at.y > last.y || at.distanceToSqr(last) > 100.0)) {
            p.fallDistance = 0.0;
         }

         last = at;
      }

      me = p;
   }
}
