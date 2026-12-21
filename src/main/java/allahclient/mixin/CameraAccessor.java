package allahclient.mixin;
//#if >=26.0

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.Projection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Camera.class)
public interface CameraAccessor {
   @Accessor("projection")
   Projection allah$projection();
}
//#else
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(net.minecraft.client.Camera.class)
public interface CameraAccessor {
   @Accessor("detached")
   boolean allah$detached();
}
//#endif
