package allahclient.render;

import allahclient.modules.Visual;
import allahclient.util.Perf;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;

public final class SkyRender {
//#if <26.4
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
         .withLocation(Identifier.fromNamespaceAndPath("allahclient", "pipeline/sky"))
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withCull(false)
         .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
//#endif
   private static RenderType layer;
   private static final SkyDome.Cache CACHE = new SkyDome.Cache();

   private SkyRender() {
   }

   public static void init() {
   }

   public static void draw(LevelRenderContext ctx) {
      Visual.DesertSky s = Visual.DesertSky.on();
      if (s != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer.mainCamera().getFluidInCamera() == FogType.NONE) {
            if (layer == null) {
//#if >=26.4
               layer = net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads();
//#else
               layer = RenderType.create("allah_sky", RenderSetup.builder(PIPELINE).createRenderSetup());
//#endif
            }

            float far = Math.max(mc.options.getEffectiveRenderDistance() * 64.0F, mc.options.cloudRange().get().intValue() * 16.0F);
            float r = far * 0.9F;
            SkyDome.Look look = s.look();
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), layer, (pose, vc) -> {
               long t = Perf.start();
               SkyDome.draw(look, (x, y, z, c) -> vc.addVertex(pose, x * r, y * r, z * r).setColor(c), CACHE);
               Perf.end(0, t);
            });
         }
      }
   }
}
