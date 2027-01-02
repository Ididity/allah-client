package methodclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftClientAccessor {
   @Accessor("rightClickDelay")
   int method$useCooldown();

   @Accessor("rightClickDelay")
   void method$setUseCooldown(int var1);

   @Accessor("missTime")
   int method$attackCooldown();

   @Accessor("missTime")
   void method$setAttackCooldown(int var1);

   @Invoker("startAttack")
   boolean method$attack();

   @Invoker("startUseItem")
   void method$use();
}
