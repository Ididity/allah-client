package methclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftClientAccessor {
   @Accessor("rightClickDelay")
   int meth$useCooldown();

   @Accessor("rightClickDelay")
   void meth$setUseCooldown(int var1);

   @Accessor("missTime")
   int meth$attackCooldown();

   @Accessor("missTime")
   void meth$setAttackCooldown(int var1);

   @Invoker("startAttack")
   boolean meth$attack();

   @Invoker("startUseItem")
   void meth$use();
}
