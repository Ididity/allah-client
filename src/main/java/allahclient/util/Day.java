package allahclient.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;

public final class Day {
   public static long fake = -1L;

   private Day() {
   }

   public static long time() {
      Minecraft mc = Minecraft.getInstance();
      return mc.level == null
         ? 6000L
         : mc.level.dimensionType().defaultClock().map(h -> mc.level.clockManager().getTotalTicks((Holder<WorldClock>)h)).orElse(6000L);
   }
}
