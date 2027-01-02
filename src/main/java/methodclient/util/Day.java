package methodclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
//#if >=26.0
import net.minecraft.world.clock.WorldClock;
//#endif

public final class Day {
   public static long fake = -1L;

   private Day() {
   }

   public static long time() {
      Minecraft mc = Minecraft.getInstance();
      return mc.level == null
         ? 6000L
//#if >=26.0
         : mc.level.dimensionType().defaultClock().map(h -> Compat.ticks((Holder<WorldClock>)h)).orElse(6000L);
//#else
         : mc.level.getDayTime();
//#endif
   }
}
