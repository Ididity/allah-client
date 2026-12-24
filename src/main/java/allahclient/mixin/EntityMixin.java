package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Movement;
import allahclient.modules.Render;
import allahclient.modules.Visual;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
   private boolean allah$me() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && (Object)this == mc.player;
   }

   @ModifyVariable(method = "lerpMotion", at = @At("HEAD"), argsOnly = true)
   private Vec3 allah$knockback(Vec3 v) {
      if (this.allah$me()) {
         allahclient.modules.Pvp.JumpReset.knocked(v);
      }

      Movement.Velocity m = this.allah$me() ? Modules.get(Movement.Velocity.class) : null;
      return m != null && m.active() ? m.change(v) : v;
   }

   @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
   private void allah$turn(double dx, double dy, CallbackInfo ci) {
      if (this.allah$me()) {
         Movement.Freecam f = Modules.get(Movement.Freecam.class);
         Visual.FreeLook l = Modules.get(Visual.FreeLook.class);
         if (f.active()) {
            f.turn(dx, dy);
            ci.cancel();
         } else if (l.looking()) {
            l.turn(dx, dy);
            ci.cancel();
         } else if (allahclient.util.Sight.split()) {
            allahclient.util.Sight.turn(dx, dy);
            ci.cancel();
         }
      }
   }

   @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private double allah$zoomX(double v) {
      return this.allah$me() ? v * Modules.get(Render.Zoom.class).mouse() : v;
   }

   @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 1)
   private double allah$zoomY(double v) {
      return this.allah$me() ? v * Modules.get(Render.Zoom.class).mouse() : v;
   }

   @ModifyVariable(method = "makeStuckInBlock", at = @At("HEAD"), argsOnly = true)
   private Vec3 allah$slow(Vec3 v, BlockState state) {
      Movement.NoSlow n = this.allah$me() ? Modules.get(Movement.NoSlow.class) : null;
      return n != null && n.active() ? n.soften(state, v) : v;
   }

   @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
   private void allah$push(Entity other, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.player != null && (this.allah$me() || other == mc.player) && Movement.NoPush.entities()) {
         ci.cancel();
      }
   }

   @ModifyReturnValue(method = "isInvisibleTo", at = @At("RETURN"))
   private boolean allah$ghost(boolean v) {
      return v && (!((Object)this instanceof Player) || !Render.AntiVanish.reveal());
   }

   @ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
   private int allah$glowColor(int v) {
      Render.Esp e = Modules.get(Render.Esp.class);
      return e != null && e.glows((Entity)(Object)this) ? e.glowColor((Entity)(Object)this) : v;
   }
}
