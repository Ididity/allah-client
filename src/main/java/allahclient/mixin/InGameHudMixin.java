package allahclient.mixin;

import allahclient.core.Modules;
import allahclient.modules.Render;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//#if >=26.0
@Mixin(Hud.class)
//#else
@Mixin(net.minecraft.client.gui.Gui.class)
//#endif
public class InGameHudMixin {
   @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
   private void allah$crosshair(GuiGraphicsExtractor c, DeltaTracker t, CallbackInfo ci) {
      if (Modules.active(Render.Crosshair.class)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
   private void allah$overlay(GuiGraphicsExtractor c, Identifier id, float a, CallbackInfo ci) {
      if (id.getPath().contains("powder_snow") ? Render.NoRender.on(n -> n.snow) : Render.NoRender.on(n -> n.pumpkin)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
   private void allah$portal(GuiGraphicsExtractor c, float s, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.portal)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true)
   private void allah$nausea(GuiGraphicsExtractor c, float s, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.portal)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
   private void allah$vignette(GuiGraphicsExtractor c, Entity e, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.vignette)) {
         ci.cancel();
      }
   }

   @Inject(
      method = "extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void allah$scoreboard(GuiGraphicsExtractor c, DeltaTracker t, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.scoreboard)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
   private void allah$effects(GuiGraphicsExtractor c, DeltaTracker t, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.effects)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractBossOverlay", at = @At("HEAD"), cancellable = true)
   private void allah$boss(GuiGraphicsExtractor c, DeltaTracker t, CallbackInfo ci) {
      if (Render.NoRender.on(n -> n.bossbar)) {
         ci.cancel();
      }
   }
}
