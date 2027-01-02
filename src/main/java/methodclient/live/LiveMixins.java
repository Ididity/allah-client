package methodclient.live;

import methodclient.MethodClient;
import methodclient.core.Config;
import methodclient.modules.Visual;
import methodclient.render.SkyRender;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Was sonst die Fabric API meldet. Nur für das Einweben; Fabric selbst lädt diese Mixins nie. */
public final class LiveMixins {
   @Mixin(Minecraft.class)
   static class Game {
      @Inject(method = "tick", at = @At("TAIL"))
      private void live$tick(CallbackInfo ci) {
         Live.tick();
      }

      @Inject(method = "stop", at = @At("HEAD"))
      private void live$stop(CallbackInfo ci) {
         Config.save();
      }
   }

   @Mixin(ClientLevel.class)
   static class Level {
      @Inject(method = "addEntity", at = @At("TAIL"))
      private void live$add(Entity e, CallbackInfo ci) {
         MethodClient.spawned(e);
      }
   }

   //#if >=26.0
   @Mixin(net.minecraft.client.gui.Hud.class)
   //#else
   @Mixin(net.minecraft.client.gui.Gui.class)
   //#endif
   static class Overlay {
      //#if >=26.4
      @Inject(method = "extractCameraOverlays", at = @At("HEAD"))
      private void live$world(GuiGraphicsExtractor g, CallbackInfo ci) {
         MethodClient.world(g, g.deltaTracker().getGameTimeDeltaPartialTick(true));
      }

      @Inject(method = "extractRenderState", at = @At("TAIL"))
      private void live$hud(GuiGraphicsExtractor g, CallbackInfo ci) {
         MethodClient.hud(g, g.deltaTracker().getGameTimeDeltaPartialTick(true));
      }
      //#else
      //#if >=26.0
      @Inject(method = "extractCameraOverlays", at = @At("HEAD"))
      //#else
      @Inject(method = "renderCameraOverlays", at = @At("HEAD"))
      //#endif
      private void live$world(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
         MethodClient.world(g, d.getGameTimeDeltaPartialTick(true));
      }

      @Inject(method = "extractRenderState", at = @At("TAIL"))
      private void live$hud(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
         MethodClient.hud(g, d.getGameTimeDeltaPartialTick(true));
      }
      //#endif
   }

   @Mixin(ItemStack.class)
   static class Stack {
      @ModifyReturnValue(method = "getTooltipLines", at = @At("RETURN"))
      private List<Component> live$lines(List<Component> l) {
         List<Component> out = new java.util.ArrayList<>(l);
         Visual.Tooltips.append((ItemStack)(Object)this, out);
         return out;
      }
   }

   @Mixin(LevelRenderer.class)
   static class World {
      @Inject(method = "submitEntities", at = @At("TAIL"))
      //#if >=26.0
      private void live$sky(PoseStack m, LevelRenderState s, SubmitNodeCollector out, CallbackInfo ci) {
      //#else
      private void live$sky(PoseStack m, net.minecraft.client.renderer.state.LevelRenderState s, SubmitNodeCollector out, CallbackInfo ci) {
      //#endif
         SkyRender.draw(m, out);
      }

      //#if >=26.0
      @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
      //#else
      @Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true)
      //#endif
      private void live$outline(CallbackInfo ci) {
         if (!MethodClient.outline()) {
            ci.cancel();
         }
      }
   }

   //#if >=26.0
   @Mixin(net.minecraft.client.renderer.extract.LevelExtractor.class)
   static class Extract {
      @Shadow
      private LevelRenderState levelRenderState;

      @Inject(method = "extract(Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/Camera;F)V", at = @At("RETURN"))
      private void live$captured(CallbackInfo ci) {
         MethodClient.captured(this.levelRenderState);
      }
   }
   //#endif

   @Mixin(Screen.class)
   static class Menu {
      @Inject(method = "init(II)V", at = @At("TAIL"))
      private void live$init(CallbackInfo ci) {
         Live.widgets((Screen)(Object)this);
      }

      @Inject(method = "rebuildWidgets", at = @At("TAIL"))
      private void live$rebuild(CallbackInfo ci) {
         Live.widgets((Screen)(Object)this);
      }

      //#if >=26.4
      @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
      private void live$over(GuiGraphicsExtractor g, CallbackInfo ci) {
         MethodClient.over((Screen)(Object)this, g, g.partialTicks());
      }
      //#else
      //#if >=26.0
      @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
      //#else
      @Inject(method = "renderWithTooltipAndSubtitles", at = @At("TAIL"))
      //#endif
      private void live$over(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
         MethodClient.over((Screen)(Object)this, g, pt);
      }
      //#endif
   }

   @Mixin(ClientPacketListener.class)
   static class Net {
      @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
      private void live$command(String s, CallbackInfo ci) {
         if (MethodClient.opens(s.trim())) {
            MethodClient.openMenu();
            ci.cancel();
         }
      }
   }

   @Mixin(PackRepository.class)
   static class Packs {
      @ModifyReturnValue(method = "openAllSelected", at = @At("RETURN"))
      private List<PackResources> live$packs(List<PackResources> l) {
         return (Object)this == Minecraft.getInstance().getResourcePackRepository() ? Live.packs(l) : l;
      }
   }
}
