package allahclient.util;

import allahclient.mixin.BlockItemAccessor;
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

   public static Placement.Plan find(BlockPos pos, BlockState want, ItemStack stack, double range) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (!(stack.getItem() instanceof BlockItem item)) {
         return null;
      } else {
         BlockState var27 = Act.state(pos);
         BlockState goal = want;
         boolean twice = want.getBlock() instanceof SlabBlock && want.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
         float yaw0 = p.getYRot();
         float pitch0 = p.getXRot();
         float oy = p.yRotO;
         float op = p.xRotO;
         List<float[]> views = new ArrayList<>();
         views.add(new float[]{yaw0, pitch0});
         if (want.hasProperty(BlockStateProperties.ROTATION_16)) {
            float r = want.getValue(BlockStateProperties.ROTATION_16).intValue() * 22.5F;
            views.add(new float[]{r, 20.0F});
            views.add(new float[]{r + 180.0F, 20.0F});
         }

         for (float pi : new float[]{20.0F, 89.0F, -89.0F}) {
            for (float y : new float[]{0.0F, 90.0F, 180.0F, -90.0F}) {
               views.add(new float[]{y, pi});
            }
         }

         List<BlockHitResult> hits = hits(pos, var27, want);
         hits.removeIf(h -> h.getLocation().distanceTo(p.getEyePosition()) > range);

         try {
            for (float[] v : views) {
               p.setYRot(v[0]);
               p.setXRot(v[1]);

               for (BlockHitResult h : hits) {
                  BlockState got = ((BlockItemAccessor)item).allah$state(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, h));
                  if (got != null && got.getBlock() == goal.getBlock() && (twice || same(got, goal, SET))) {
                     return new Placement.Plan(h, v[0], v[1], v != views.getFirst(), interactive(h.getBlockPos()));
                  }
               }
            }
         } finally {
            p.setYRot(yaw0);
            p.setXRot(pitch0);
            p.yRotO = oy;
            p.xRotO = op;
         }

         return null;
      }
   }

   public record Plan(BlockHitResult hit, float yaw, float pitch, boolean turn, boolean sneak) {
   }
}
