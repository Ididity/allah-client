package methodbench.mixin;

import methodbench.Bench;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mein Spiel schickt einen Schlag los. */
@Mixin(MultiPlayerGameMode.class)
public class SwingMixin {
   @Inject(method = "attack", at = @At("HEAD"))
   private void bench$swing(Player p, Entity e, CallbackInfo ci) {
      Bench.swung(Minecraft.getInstance(), e);
   }
}
