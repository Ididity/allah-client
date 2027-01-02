package methodclient.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Nimmt der Server einen Klick nicht an, steht der Block nur bei mir. Meist kannte er meinen Blick noch nicht. Dann schaue ich eine Weile immer erst
 * hin und klicke einen Tick später: So passt der Klick auch für ihn, und er nimmt wieder alles an.
 */
final class Care {
   /** So viele saubere Klicks lang. */
   private static final int AFTER = 12;
   /** Auch die ersten Klicks auf einem Server: Der braucht für den allerersten viel länger und rechnet ihn sonst noch mit dem alten Blick. */
   private static final int FIRST = 5;
   private static final List<Laid> laid = new ArrayList<>();
   private static int left;
   private static Object server;
   /** Nur für Tests: immer vorsichtig. */
   private static final boolean ALWAYS = Boolean.getBoolean("methodclient.vorsicht");

   private Care() {
   }

   private record Laid(BlockPos at, BlockState is, int click, long tick) {
   }

   /** Erst hinschauen, dann klicken? */
   static boolean on() {
      return left > 0 || ALWAYS;
   }

   static void doubt() {
      left = AFTER;
   }

   /** Ein Klick mit einem Blick, den der Server schon kannte. */
   static void clean() {
      if (left > 0) {
         left--;
      }
   }

   /** Hier steht bei mir jetzt ein Block, den der Server noch bestätigen muss. */
   static void laid(BlockPos p, BlockState is) {
      laid.add(new Laid(p.immutable(), is, Spots.click(), Inv.now()));
   }

   static void tick() {
      Object now = Minecraft.getInstance().getConnection();
      if (now != server) {
         server = now;
         laid.clear();
         left = FIRST;
      }

      laid.removeIf(l -> {
         if (Spots.done(l.click)) {
            if (Act.state(l.at).canBeReplaced() && !l.is.canBeReplaced()) {
               doubt();
            }

            return true;
         }

         return Inv.now() - l.tick > 40L;
      });
   }
}
