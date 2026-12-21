package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Client;
import allahclient.modules.Hud;
import allahclient.modules.Movement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPlayNetworkHandlerMixin {
   @Inject(method = "handleEntityEvent", at = @At("TAIL"))
   private void allah$status(ClientboundEntityEventPacket p, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (p.getEventId() == 35 && mc.level != null && p.getEntity(mc.level) instanceof LivingEntity l) {
         Modules.pop(l);
      }
   }

   @Inject(method = "handleSetTime", at = @At("TAIL"))
   private void allah$time(ClientboundSetTimePacket p, CallbackInfo ci) {
      Hud.Info.timePacket();
   }

   @Inject(method = "handleLogin", at = @At("TAIL"))
   private void allah$join(ClientboundLoginPacket p, CallbackInfo ci) {
      Hud.Info.lastTime = 0L;
      Client.Profiles c = Modules.get(Client.Profiles.class);
      if (c != null) {
         c.join();
      }
   }

   @ModifyExpressionValue(
      method = "handleExplosion",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;playerKnockback()Ljava/util/Optional;")
   )
   private Optional<Vec3> allah$explosion(Optional<Vec3> v) {
      Movement.Velocity m = Modules.get(Movement.Velocity.class);
      return m != null && m.active() && m.explosions.value ? v.map(m::explosion) : v;
   }
}
