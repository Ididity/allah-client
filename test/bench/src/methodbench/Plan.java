package methodbench;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Eine Schematic für die Prüfung: Hier steht nur, welcher Block wohin soll. */
final class Plan extends ClientLevel {
   static final Map<BlockPos, BlockState> WANT = new HashMap<>();

   private Plan() {
      super(null, null, null, null, 0, 0, null, 0);
   }

   /** Ohne den Konstruktor: Eine echte Welt braucht das hier nicht. */
   static Level make() {
      try {
         java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
         f.setAccessible(true);
         return (Level)((sun.misc.Unsafe)f.get(null)).allocateInstance(Plan.class);
      } catch (ReflectiveOperationException e) {
         throw new IllegalStateException(e);
      }
   }

   static void want(int x, int y, int z, BlockState s) {
      WANT.put(new BlockPos(x, y, z), s);
   }

   @Override
   public BlockState getBlockState(BlockPos p) {
      return WANT.getOrDefault(p, Blocks.AIR.defaultBlockState());
   }

   @Override
   public boolean hasChunk(int x, int z) {
      return true;
   }
}
