package methodclient.util;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;

/** Sucht die Umgebung Stück für Stück ab: jeden Tick nur ein paar Spalten, damit kein Bild hängen bleibt. */
public final class Sweep {
   private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
   private BlockPos mid;
   private int x, r, h;
   private boolean once;

   /** Ein Teil von allem um mich herum, die ganze Runde dauert so viele Ticks. Nur die erste geht sofort. Wahr: Jetzt ist eine Runde fertig. */
   public boolean step(BlockPos me, int radius, int height, int ticks, Consumer<BlockPos> look) {
      if (this.mid == null) {
         this.mid = me.immutable();
         this.r = radius;
         this.h = height;
         this.x = -radius;
      }

      int n = this.once ? (2 * this.r + ticks) / ticks : 2 * this.r + 1;

      for (; n > 0 && this.x <= this.r; n--, this.x++) {
         for (int z = -this.r; z <= this.r; z++) {
            for (int y = -this.h; y <= this.h; y++) {
               look.accept(this.at.set(this.mid.getX() + this.x, this.mid.getY() + y, this.mid.getZ() + z));
            }
         }
      }

      if (this.x <= this.r) {
         return false;
      }

      this.mid = null;
      this.once = true;
      return true;
   }

   /** Beim nächsten Mal wieder ganz von vorne und gleich alles. */
   public void reset() {
      this.mid = null;
      this.once = false;
   }
}
