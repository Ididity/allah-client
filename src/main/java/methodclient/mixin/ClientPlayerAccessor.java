package methodclient.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LocalPlayer.class)
public interface ClientPlayerAccessor {
   /** Was der Server zuletzt über meinen Sprint gehört hat. */
   @Accessor("wasSprinting")
   boolean method$toldSprint();

   @Accessor("wasSprinting")
   void method$setToldSprint(boolean on);
}
