package methodclient.mixin;

import methodclient.core.Modules;
import methodclient.modules.Render;
import methodclient.util.Seen;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
   @Inject(method = "getNameTag", at = @At("HEAD"), cancellable = true)
   private void method$name(Entity e, CallbackInfoReturnable<Component> cir) {
      Render.Nametags n = Modules.get(Render.Nametags.class);
      if (Render.NoRender.on(x -> x.tags) || n != null && n.shows(e)) {
         cir.setReturnValue(null);
      }
   }

   @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
   private boolean method$hide(boolean v, Entity e, Frustum f, double x, double y, double z) {
      Render.NoRender n = Modules.get(Render.NoRender.class);
      Render.HideMobs h = Modules.get(Render.HideMobs.class);
      boolean show = v && (n == null || !n.hides(e)) && (h == null || !h.hides(e));
      if (show) {
         Seen.drawn(e);
      }

      return show;
   }
}
