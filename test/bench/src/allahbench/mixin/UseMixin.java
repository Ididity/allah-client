package allahbench.mixin;

import allahbench.Bench;
import allahbench.Box;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public class UseMixin {
   @Shadow
   public ServerPlayer player;

   @Inject(method = "handleUseItemOn", at = @At("HEAD"))
   private void bench$use(ServerboundUseItemOnPacket p, CallbackInfo ci) {
      if (this.player.level().getServer().isSameThread()) {
         Box.click(this.player, p.hitResult());
      }
   }

   @Inject(method = "handleAttack", at = @At("HEAD"))
   private void bench$attack(ServerboundAttackPacket p, CallbackInfo ci) {
      if (this.player.level().getServer().isSameThread() && this.player.level().getEntity(p.entityId()) instanceof EndCrystal) {
         Bench.burst(this.player);
      }
   }
}
