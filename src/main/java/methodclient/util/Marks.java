package methodclient.util;

import methodclient.render.Hull;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

/** Merkt sich, wo Module gleich etwas hinsetzen und was gerade gesetzt wurde. Gezeichnet wird es von der Platzier-Anzeige. */
public final class Marks {
   public static final int OBSIDIAN = 0, CRYSTAL = 1, BLOCK = 2;
   /** Alles, was gerade zu sehen ist. Ausgeblendetes nimmt die Anzeige selbst heraus. */
   public static final List<Mark> ALL = new ArrayList<>();
   /** Ist die Anzeige aus, wird auch nichts gesammelt. */
   public static boolean on;
   private static final Minecraft mc = Minecraft.getInstance();

   private Marks() {
   }

   /**
    * So lange das jeden Tick kommt, steht die Form da. by und number: wessen Plan und der wievielte Schritt.
    * Ändern sich die Felder, blendet die alte Form aus und die neue ein.
    */
   public static void plan(Object by, int kind, int number, Collection<BlockPos> cells) {
      if (!on || cells.isEmpty()) {
         return;
      }

      Set<BlockPos> want = new HashSet<>();
      cells.forEach(p -> want.add(p.immutable()));
      Mark m = null;

      for (Mark o : ALL) {
         if (o.by == by && o.kind == kind && o.number == number && !o.done) {
            if (o.cells.equals(want)) {
               m = o;
            } else {
               o.done = true;
            }
         }
      }

      if (m == null) {
         ALL.add(m = new Mark(by, kind, number, want));
      }

      m.seen = Inv.now();
   }

   public static void plan(Object by, int kind, int number, BlockPos cell) {
      if (on) {
         plan(by, kind, number, List.of(cell));
      }
   }

   /** Hier wurde gerade geklickt. Vor dem Klick rufen, danach ist das Item vielleicht schon weg. */
   public static Mark click(ItemStack s, InteractionHand hand, BlockHitResult hit) {
      if (!on || s.isEmpty()) {
         return null;
      }

      if (s.is(Items.END_CRYSTAL)) {
         return Act.crystalBase(hit.getBlockPos()) ? new Mark(null, CRYSTAL, 0, Set.of(hit.getBlockPos().above().immutable())) : null;
      }

      if (s.getItem() instanceof BlockItem b) {
         BlockPos p = new BlockPlaceContext(mc.player, hand, s, hit).getClickedPos().immutable();
         Mark m = new Mark(null, s.is(Items.OBSIDIAN) || s.is(Items.CRYING_OBSIDIAN) ? OBSIDIAN : BLOCK, 0, Set.of(p));
         m.block = b.getBlock();
         return m;
      }

      return null;
   }

   /** Was der Spieler selbst setzt, bleibt ganz normal: Nur Klicks vom Client leuchten nach. */
   public static void placed(Mark m) {
      // Mit dem Block in der Hand kann man auch nur eine Truhe geöffnet haben
      if (m != null && Act.clicking && (m.block == null || m.cells.stream().anyMatch(p -> Act.state(p).is(m.block)))) {
         ALL.removeIf(o -> o.by == null && o.kind == m.kind && o.cells.equals(m.cells));
         m.seen = Inv.now();
         m.done = true;
         m.shown = 1.0F;
         ALL.add(m);
      }
   }

   /** Fertig gebaut: noch eine Weile stehen lassen, auch wenn das Modul schon aus ist, mit dem Schriftzug darin. */
   public static void closed(Object by, int ticks) {
      for (Mark m : ALL) {
         if (m.by == by && !m.done) {
            m.seen = Inv.now() + ticks;
            m.closed = System.nanoTime();
         }
      }
   }

   public static void tick() {
      long now = Inv.now();
      if (mc.level == null) {
         ALL.clear();
         return;
      }

      for (Mark m : ALL) {
         m.done |= now - m.seen > 2L;
      }

      while (ALL.size() > 96) {
         ALL.remove(0);
      }
   }

   public static final class Mark {
      /** Wessen Plan. Null: wurde gerade gesetzt und leuchtet nur noch nach. */
      public final Object by;
      public final int kind, number;
      public final Set<BlockPos> cells;
      public float shown;
      public boolean done;
      /** Seit wann alles steht, 0: noch nicht. */
      public long closed;
      Block block;
      long seen;
      private Hull hull;

      Mark(Object by, int kind, int number, Set<BlockPos> cells) {
         this.by = by;
         this.kind = kind;
         this.number = number;
         this.cells = cells;
      }

      public Hull hull() {
         return this.hull == null ? this.hull = new Hull(this.cells) : this.hull;
      }
   }
}
