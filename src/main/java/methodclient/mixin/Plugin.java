package methodclient.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public class Plugin implements IMixinConfigPlugin {
   private static final String SKIP = "," + System.getProperty("method.skip", "") + ",";

   @Override
   public boolean shouldApplyMixin(String target, String mixin) {
      String n = mixin.substring(mixin.lastIndexOf(46) + 1);
      boolean off = SKIP.contains(",ALL,") && !n.endsWith("Accessor") || SKIP.contains("," + n.replace("Mixin", "") + ",");
      if (off) {
         System.out.println("[TEST] ohne " + n);
      }

      return !off;
   }

   @Override
   public void onLoad(String p) {
   }

   @Override
   public String getRefMapperConfig() {
      return null;
   }

   @Override
   public void acceptTargets(Set<String> mine, Set<String> other) {
   }

   @Override
   public List<String> getMixins() {
      return null;
   }

   @Override
   public void preApply(String t, ClassNode c, String m, IMixinInfo i) {
   }

   @Override
   public void postApply(String t, ClassNode c, String m, IMixinInfo i) {
   }
}
