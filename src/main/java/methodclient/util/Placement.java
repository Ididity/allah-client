package methodclient.util;

import methodclient.mixin.BlockItemAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class Placement {
   private static final Set<String> SET = Set.of(
      "facing", "axis", "half", "type", "face", "orientation", "rotation", "hinge", "hanging", "attachment", "vertical_direction", "part"
   );
   private static final Set<String> CLICK = Set.of("delay", "mode", "open", "note", "inverted");
   private static final Set<String> COUNT = Set.of("candles", "pickles", "eggs", "layers", "flower_amount", "segment_amount");

   private Placement() {
   }

   private static boolean same(BlockState a, BlockState b, Set<String> names) {
      for (Property<?> p : b.getProperties()) {
         if (names.contains(p.getName())
            && a.hasProperty(p)
            && (!p.getName().equals("type") || b.getBlock() instanceof SlabBlock)
            && !a.getValue(p).equals(b.getValue(p))) {
            return false;
         }
      }

      return true;
   }

   public static boolean done(BlockState is, BlockState want) {
      return is.getBlock() == want.getBlock() && same(is, want, SET) && same(is, want, CLICK) && same(is, want, COUNT);
   }

   public static boolean needsClick(BlockState is, BlockState want) {
      return is.getBlock() == want.getBlock() && same(is, want, SET) && !same(is, want, CLICK)
         ? !is.is(Blocks.IRON_DOOR)
            && !is.is(Blocks.IRON_TRAPDOOR)
            && (
               !is.hasProperty(BlockStateProperties.POWERED)
                  || !is.getValue(BlockStateProperties.POWERED)
                  || !(is.getBlock() instanceof DoorBlock) && !(is.getBlock() instanceof TrapDoorBlock) && !(is.getBlock() instanceof FenceGateBlock)
            )
         : false;
   }

   public static boolean secondHalf(BlockState s) {
      return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
         || s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD
         || s.is(Blocks.PISTON_HEAD)
         || s.is(Blocks.MOVING_PISTON);
   }

   private static boolean interactive(BlockPos p) {
      BlockState s = Act.state(p);
      return s.hasBlockEntity()
         || s.getBlock() instanceof DoorBlock
         || s.getBlock() instanceof TrapDoorBlock
         || s.getBlock() instanceof FenceGateBlock
         || s.is(Blocks.CRAFTING_TABLE)
         || s.is(Blocks.ANVIL)
         || s.is(Blocks.REPEATER)
         || s.is(Blocks.COMPARATOR)
         || s.is(Blocks.LEVER)
         || s.is(Blocks.NOTE_BLOCK)
         || s.is(Blocks.CARTOGRAPHY_TABLE)
         || s.is(Blocks.STONECUTTER)
         || s.is(Blocks.LOOM)
         || s.is(Blocks.GRINDSTONE);
   }

   private static List<BlockHitResult> hits(BlockPos pos, BlockState is, BlockState want) {
      List<BlockHitResult> l = new ArrayList<>();
      if (is.getBlock() == want.getBlock() && !is.canBeReplaced()) {
         for (Direction d : new Direction[]{Direction.UP, Direction.DOWN}) {
            l.add(new BlockHitResult(Vec3.atCenterOf(pos), d, pos, true));
         }

         return l;
      } else {
         for (int pass = 0; pass < 2; pass++) {
            for (Direction d : Direction.values()) {
               BlockPos n = pos.relative(d);
               BlockState s = Act.state(n);
               if (!s.canBeReplaced() && !s.getShape(Minecraft.getInstance().level, n).isEmpty() && interactive(n) == (pass == 1)) {
                  Vec3 c = Vec3.atCenterOf(pos).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
                  double[] o = new double[]{0.25, -0.25};
                  if (!d.getAxis().isVertical()) {
                     for (double y : o) {
                        l.add(new BlockHitResult(c.add(0.0, y, 0.0), d.getOpposite(), n, false));
                     }
                  } else {
                     l.add(new BlockHitResult(c, d.getOpposite(), n, false));

                     for (double x : o) {
                        for (double z : o) {
                           l.add(new BlockHitResult(c.add(x, 0.0, z), d.getOpposite(), n, false));
                        }
                     }
                  }
               }
            }
         }

         return l;
      }
   }

   /**
    * So wie von Hand: Der Blick geht genau dorthin, wo geklickt wird. Zuerst der, den ich schon habe, dann jede Stelle, die man von hier aus wirklich
    * anklicken kann. Passt keiner, geht es von hier aus nicht, und man muss einen Schritt weiter.
    */
   public static Placement.Plan find(BlockPos pos, BlockState want, ItemStack stack, double range) {
      LocalPlayer p = Minecraft.getInstance().player;
      if (!(stack.getItem() instanceof BlockItem item)) {
         return null;
      }

      float yaw = p.getYRot(), pitch = p.getXRot(), oy = p.yRotO, op = p.xRotO;
      List<BlockHitResult> hits = new ArrayList<>();
      // Zweite Stufe, noch eine Kerze: Da klickt man auf den Block selbst
      BlockHitResult now = Act.state(pos).canBeReplaced() ? Act.aimed(pos, false) : Act.under(pos);
      if (now != null) {
         hits.add(now);
      }

      for (BlockHitResult h : hits(pos, Act.state(pos), want)) {
         BlockHitResult r = Act.touch(h);
         if (r != null) {
            hits.add(r);
         }
      }

      hits.removeIf(h -> h.getLocation().distanceTo(p.getEyePosition()) > range);
      Placement.Plan best = null;
      double near = Double.MAX_VALUE;

      try {
         for (BlockHitResult h : hits) {
            float[] v = h == now ? new float[]{yaw, pitch} : Rot.angles(h.getLocation());
            // Die kleinste Drehung, und nichts anklicken, das sich dabei öffnet, wenn es auch anders geht
            double turn = h == now ? 0.0 : Math.hypot(net.minecraft.util.Mth.wrapDegrees(v[0] - yaw), v[1] - pitch);
            double cost = turn + (interactive(h.getBlockPos()) ? 1000.0 : 0.0);
            if (cost >= near) {
               continue;
            }

            if (fits(item, pos, want, stack, h, v[0], v[1])) {
               near = cost;
               // Wie herum der Block steht, richtet sich nach dem Blick, den der Server zuletzt bekommen hat
               best = new Placement.Plan(h, h != now, interactive(h.getBlockPos()), h == now && Act.known(h) && fits(item, pos, want, stack, h, Rot.sent(), Rot.sentPitch()));
            }
         }
      } finally {
         p.setYRot(yaw);
         p.setXRot(pitch);
         p.yRotO = oy;
         p.xRotO = op;
      }

      return best;
   }

   /** Kommt mit diesem Klick und diesem Blick genau der gewünschte Block heraus, und zwar an dieser Stelle? */
   private static boolean fits(BlockItem item, BlockPos pos, BlockState want, ItemStack stack, BlockHitResult h, float yaw, float pitch) {
      LocalPlayer p = Minecraft.getInstance().player;
      p.setYRot(yaw);
      p.setXRot(pitch);
      BlockPlaceContext c = new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, h);
      if (!c.getClickedPos().equals(pos)) {
         return false;
      }

      BlockState got = ((BlockItemAccessor)item).method$state(c);
      boolean twice = want.getBlock() instanceof SlabBlock && want.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
      return got != null && got.getBlock() == want.getBlock() && (twice || same(got, want, SET));
   }

   /** Egal wie herum: irgendein sauberer Klick für diese Stelle. */
   public static Placement.Plan any(BlockPos pos, double range) {
      BlockHitResult now = Act.aimed(pos, false), h = now != null ? now : Act.legitHit(pos);
      if (h == null || h.getLocation().distanceTo(Minecraft.getInstance().player.getEyePosition()) > range) {
         return null;
      }

      return new Placement.Plan(h, now == null, interactive(h.getBlockPos()), now != null && Act.known(now));
   }

   /** turn: Die Kamera muss erst noch dorthin. sneak: Ohne Schleichen ginge dabei etwas auf. ready: Auch der Server kennt den Blick schon, es kann geklickt werden. */
   public record Plan(BlockHitResult hit, boolean turn, boolean sneak, boolean ready) {
   }
}
