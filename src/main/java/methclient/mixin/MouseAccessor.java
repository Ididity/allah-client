package methclient.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseAccessor {
   @Accessor("xpos")
   double meth$x();

   @Accessor("ypos")
   double meth$y();
}
