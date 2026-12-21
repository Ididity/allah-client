package allahclient.util;

import allahclient.AllahClient;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class LitematicaLink {
   private static boolean tried;
   private static Method world;
   private static Method range;
   private static Method within;

   private LitematicaLink() {
   }

   public static boolean installed() {
      return FabricLoader.getInstance().isModLoaded("litematica");
   }

   private static void init() {
      if (!tried) {
         tried = true;

         try {
            world = Class.forName("fi.dy.masa.litematica.world.SchematicWorldHandler").getMethod("getSchematicWorld");
            range = Class.forName("fi.dy.masa.litematica.data.DataManager").getMethod("getRenderLayerRange");
            within = range.getReturnType().getMethod("isPositionWithinRange", BlockPos.class);
         } catch (ReflectiveOperationException e) {
            AllahClient.LOG.warn("Litematica hat sich geändert, der Placer kann nicht alles lesen: {}", e.toString());
         }
      }
   }

   public static Level world() {
      if (!installed()) {
         return null;
      }

      init();

      try {
         return world == null ? null : (Level)world.invoke(null);
      } catch (ReflectiveOperationException e) {
         return null;
      }
   }

   public static boolean inLayer(BlockPos p) {
      if (within == null) {
         return true;
      }

      try {
         return (Boolean)within.invoke(range.invoke(null), p);
      } catch (ReflectiveOperationException e) {
         return true;
      }
   }
}
