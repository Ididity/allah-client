package methodclient.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseAccessor {
   @Accessor("xpos")
   double method$x();

   @Accessor("ypos")
   double method$y();
}
