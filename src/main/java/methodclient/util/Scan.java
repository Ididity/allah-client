package methodclient.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Sucht Blöcke rundherum, von innen nach außen und über mehrere Ticks verteilt, damit nichts ruckelt. */
public final class Scan {
   private static final Minecraft mc = Minecraft.getInstance();
   private final ArrayDeque<int[]> todo = new ArrayDeque<>();
   private List<BlockPos> next = new ArrayList<>();
   private List<BlockPos> found = List.of();
   private BlockPos from = BlockPos.ZERO;
   private int range;
   private boolean ready;

   public void clear() {
      this.todo.clear();
      this.next.clear();
      this.found = List.of();
      this.ready = false;
   }

   /** Fängt bei jedem Durchgang neu um mich herum an. Wahr, wenn gerade ein Durchgang fertig geworden ist. */
   public boolean run(Predicate<BlockState> want, int range, int most, long nanos) {
      if (this.todo.isEmpty()) {
         this.from = mc.player.blockPosition();
         this.range = range;
         this.next = new ArrayList<>();
         int x0 = this.from.getX() - range >> 4, x1 = this.from.getX() + range >> 4, z0 = this.from.getZ() - range >> 4, z1 = this.from.getZ() + range >> 4;
         int y0 = Math.max(mc.level.getMinSectionY(), this.from.getY() - range >> 4), y1 = Math.min(mc.level.getMaxSectionY(), this.from.getY() + range >> 4);
         ArrayList<int[]> l = new ArrayList<>();

         for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
               for (int y = y0; y <= y1; y++) {
                  l.add(new int[]{x, y, z});
               }
            }
         }

         l.sort(java.util.Comparator.comparingDouble(this::far));
         this.todo.addAll(l);
      }

      long end = System.nanoTime() + nanos;

      while (!this.todo.isEmpty() && this.next.size() < most) {
         this.section(this.todo.poll(), want);
         if (System.nanoTime() > end) {
            break;
         }
      }

      if (!this.todo.isEmpty() && this.next.size() < most) {
         return false;
      }

      this.todo.clear();
      this.next.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(this.from)));
      this.found = this.next.size() > most ? new ArrayList<>(this.next.subList(0, most)) : this.next;
      this.next = new ArrayList<>();
      this.ready = true;
      return true;
   }

   private double far(int[] s) {
      double x = (s[0] << 4) + 8 - this.from.getX(), y = (s[1] << 4) + 8 - this.from.getY(), z = (s[2] << 4) + 8 - this.from.getZ();
      return x * x + y * y + z * z;
   }

   private void section(int[] s, Predicate<BlockState> want) {
      if (!mc.level.hasChunk(s[0], s[2])) {
         return;
      }

      LevelChunk c = mc.level.getChunk(s[0], s[2]);
      int i = c.getSectionIndexFromSectionY(s[1]);
      if (i < 0 || i >= c.getSections().length) {
         return;
      }

      LevelChunkSection q = c.getSections()[i];
      if (q == null || q.hasOnlyAir() || !q.maybeHas(want)) {
         return;
      }

      int bx = s[0] << 4, by = s[1] << 4, bz = s[2] << 4;

      for (int y = 0; y < 16; y++) {
         for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
               if (Math.abs(bx + x - this.from.getX()) <= this.range
                  && Math.abs(by + y - this.from.getY()) <= this.range
                  && Math.abs(bz + z - this.from.getZ()) <= this.range
                  && want.test(q.getBlockState(x, y, z))) {
                  this.next.add(new BlockPos(bx + x, by + y, bz + z));
               }
            }
         }
      }
   }

   /** Das Ergebnis vom letzten vollen Durchgang, die nächsten zuerst. */
   public List<BlockPos> found() {
      return this.found;
   }

   /** War schon ein Durchgang fertig? */
   public boolean ready() {
      return this.ready;
   }
}
