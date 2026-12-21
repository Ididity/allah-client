package allahclient.mixin;

import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BaseSpawner.class)
public interface MobSpawnerLogicAccessor {
   @Accessor("spawnDelay")
   int allah$delay();

   @Accessor("spawnRange")
   int allah$range();

   @Accessor("requiredPlayerRange")
   int allah$player();
}
