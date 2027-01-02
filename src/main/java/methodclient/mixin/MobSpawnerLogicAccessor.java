package methodclient.mixin;

import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BaseSpawner.class)
public interface MobSpawnerLogicAccessor {
   @Accessor("spawnDelay")
   int method$delay();

   @Accessor("spawnRange")
   int method$range();

   @Accessor("requiredPlayerRange")
   int method$player();
}
