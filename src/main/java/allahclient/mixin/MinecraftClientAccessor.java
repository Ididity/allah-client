package allahclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftClientAccessor {
   @Accessor("rightClickDelay")
   int allah$useCooldown();

   @Accessor("rightClickDelay")
   void allah$setUseCooldown(int var1);

   @Accessor("missTime")
   int allah$attackCooldown();

   @Accessor("missTime")
   void allah$setAttackCooldown(int var1);

   @Invoker("startAttack")
   boolean allah$attack();

   @Invoker("startUseItem")
   void allah$use();
}
