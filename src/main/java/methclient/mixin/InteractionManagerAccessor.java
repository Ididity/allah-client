package methclient.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiPlayerGameMode.class)
public interface InteractionManagerAccessor {
   @Accessor("destroyDelay")
   int meth$breakCooldown();

   @Accessor("destroyDelay")
   void meth$setBreakCooldown(int var1);

   @Invoker("ensureHasSentCarriedItem")
   void meth$sync();
}
