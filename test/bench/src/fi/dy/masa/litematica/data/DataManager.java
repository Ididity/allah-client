package fi.dy.masa.litematica.data;

import net.minecraft.core.BlockPos;

/** Nur für die Prüfung am Prüfstand: alle Ebenen sind sichtbar. */
public final class DataManager {
   private DataManager() {
   }

   public static final class Range {
      public boolean isPositionWithinRange(BlockPos p) {
         return true;
      }
   }

   public static Range getRenderLayerRange() {
      return new Range();
   }
}
