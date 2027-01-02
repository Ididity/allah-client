package methodclient.mixin;

import methodclient.core.Modules;
import methodclient.modules.Client;
import methodclient.modules.Hud;
import methodclient.modules.Movement;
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
   private void method$status(ClientboundEntityEventPacket p, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (p.getEventId() == 35 && mc.level != null && p.getEntity(mc.level) instanceof LivingEntity l) {
         Modules.pop(l);
      }
   }

   // Genau mitbekommen, wo ein Gegner auf dem Server ist: jede Meldung einzeln, nicht erst das geglättete Bild
   @Inject(method = "handleMoveEntity", at = @At("TAIL"))
   private void method$moved(net.minecraft.network.protocol.game.ClientboundMoveEntityPacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
      Minecraft mc = Minecraft.getInstance();
      if (p.hasPosition() && mc.level != null) {
         int n = 0;
//#if >=26.3
         if (p.getPositionDelta() instanceof net.minecraft.network.protocol.game.VecDelta.Stepped d) {
            for (net.minecraft.network.protocol.game.VecDelta.Stepped.DeltaStep x : d.steps()) {
               n += x.ticks();
            }
         }
//#endif

         methodclient.util.Spots.moved(p.getEntity(mc.level), n, p.isOnGround());
      }
   }

   @Inject(method = "handleEntityPositionSync", at = @At("TAIL"))
   private void method$synced(net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         int n = 0;
//#if >=26.3
         if (p.position() instanceof net.minecraft.world.entity.PositionPath.Stepped d) {
            for (net.minecraft.world.entity.PositionStep x : d.steps()) {
               n += x.tickOffset();
            }
         }
//#endif

         methodclient.util.Spots.moved(mc.level.getEntity(p.id()), n, p.onGround());
      }
   }

   @Inject(method = "handleSetEntityMotion", at = @At("TAIL"))
   private void method$pushed(net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
//#if >=26.0
         methodclient.util.Spots.pushed(mc.level.getEntity(p.id()), p.movement());
//#else
         methodclient.util.Spots.pushed(mc.level.getEntity(p.getId()), p.getMovement());
//#endif
      }
   }

   // Welcher Treffer wirklich gezählt hat und wann, sagt nur der Server
   @Inject(method = "handleDamageEvent", at = @At("TAIL"))
   private void method$felt(net.minecraft.network.protocol.game.ClientboundDamageEventPacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
      methodclient.util.Spots.felt(p.entityId(), p.sourceCauseId(), p.sourceDirectId());
   }

   @Inject(method = "handleBlockChangedAck", at = @At("TAIL"))
   private void method$answered(net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
      methodclient.util.Spots.answered(p.sequence());
   }

   @Inject(method = "handleHurtAnimation", at = @At("TAIL"))
   private void method$red(net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
      methodclient.util.Spots.felt(p.id(), -1, -1);
   }

   @Inject(method = "handleExplosion", at = @At("TAIL"))
   private void method$boom(net.minecraft.network.protocol.game.ClientboundExplodePacket p, CallbackInfo ci) {
      methodclient.util.Beat.on(p);
//#if >=26.4
      net.minecraft.sounds.SoundEvent s = p.explosionSound().map(h -> h.value()).orElse(null);
//#else
      net.minecraft.sounds.SoundEvent s = p.explosionSound().value();
//#endif
      // Windkugeln melden sich genauso, machen aber keinen Schaden
      if (s == null || s == net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value()) {
         methodclient.util.Dmg.heard(p.center(), p.radius());
      }
   }

   @Inject(method = "handleRemoveEntities", at = @At("TAIL"))
   private void method$removed(net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket p, CallbackInfo ci) {
//#if >=26.3
      methodclient.util.Gone.removed(p.entityIds());
//#else
      methodclient.util.Gone.removed(p.getEntityIds());
//#endif
   }

   @Inject(method = "handleLevelEvent", at = @At("TAIL"))
   private void method$splash(net.minecraft.network.protocol.game.ClientboundLevelEventPacket p, CallbackInfo ci) {
      if (p.getType() == 2007) {
         methodclient.util.Life.splash(p.getPos(), p.getData());
      }
   }

   /** Vorher, denn danach ist das Item schon weg. */
   @Inject(method = "handleTakeItemEntity", at = @At("HEAD"))
   private void method$took(net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket p, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (!mc.isSameThread() || mc.level == null) {
         return;
      }

//#if >=26.4
      int item = p.itemId(), by = p.playerId(), n = p.amount();
//#else
      int item = p.getItemId(), by = p.getPlayerId(), n = p.getAmount();
//#endif
      if (mc.level.getEntity(item) instanceof net.minecraft.world.entity.item.ItemEntity i && mc.level.getEntity(by) instanceof net.minecraft.world.entity.player.Player who) {
         methodclient.util.Seen.picked(who, i.getItem(), n);
      }
   }

   @Inject(method = "handleTeleportEntity", at = @At("TAIL"))
   private void method$jumped(net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket p, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         methodclient.util.Spots.jumped(mc.level.getEntity(p.id()));
      }
   }

   @Inject(method = "handleSetTime", at = @At("TAIL"))
   private void method$time(ClientboundSetTimePacket p, CallbackInfo ci) {
      Hud.Info.timePacket();
      methodclient.util.Pace.heard(p.gameTime());
   }

   @Inject(method = "handleLogin", at = @At("TAIL"))
   private void method$join(ClientboundLoginPacket p, CallbackInfo ci) {
      Hud.Info.lastTime = 0L;
      methodclient.util.Pace.reset();
      Client.Profiles c = Modules.get(Client.Profiles.class);
      if (c != null) {
         c.join();
      }
   }

//#if >=26.4
   // Ab 26.4 steckt der Explosions-Rückstoß in einem eigenen Paket
   @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
      method = "handleAddEntityMotion",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpMotion(Lnet/minecraft/world/phys/Vec3;)V")
   )
   private void method$explosion(net.minecraft.world.entity.Entity e, Vec3 v, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> op) {
      Movement.Velocity m = Modules.get(Movement.Velocity.class);
      if (e == net.minecraft.client.Minecraft.getInstance().player && m != null && m.active()) {
         Vec3 now = e.getDeltaMovement();
         if (m.explosions.value) {
            v = now.add(m.explosion(v.subtract(now)));
         }

         Movement.Velocity.skip = true;
         try {
            op.call(e, v);
         } finally {
            Movement.Velocity.skip = false;
         }
      } else {
         op.call(e, v);
      }
   }
//#else
   @ModifyExpressionValue(
      method = "handleExplosion",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;playerKnockback()Ljava/util/Optional;")
   )
   private Optional<Vec3> method$explosion(Optional<Vec3> v) {
      Movement.Velocity m = Modules.get(Movement.Velocity.class);
      return m != null && m.active() && m.explosions.value ? v.map(m::explosion) : v;
   }
//#endif
}
