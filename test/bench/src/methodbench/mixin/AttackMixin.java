package methodbench.mixin;

import methodbench.Bench;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mein Schlag kommt beim Server an. */
@Mixin(Player.class)
public class AttackMixin {
   @Inject(method = "attack", at = @At("HEAD"))
   private void bench$attack(Entity e, CallbackInfo ci) {
      if ((Object)this instanceof ServerPlayer p) {
         Bench.arrived(p, e);
      }
   }
}
