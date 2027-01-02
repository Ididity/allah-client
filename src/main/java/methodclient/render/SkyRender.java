package methodclient.render;

import methodclient.modules.Visual;
import methodclient.util.Day;
import methodclient.util.Perf;
//#if >=26.0
import com.mojang.blaze3d.PrimitiveTopology;
//#endif
import com.mojang.blaze3d.pipeline.BlendFunction;
//#if >=26.0
import com.mojang.blaze3d.pipeline.ColorTargetState;
//#endif
//#if >=26.0
import com.mojang.blaze3d.pipeline.DepthStencilState;
//#endif
import com.mojang.blaze3d.pipeline.RenderPipeline;
//#if >=26.0
import com.mojang.blaze3d.platform.CompareOp;
//#endif
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class SkyRender {
//#if <26.4
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
         .withLocation(Identifier.fromNamespaceAndPath("methodclient", "pipeline/sky"))
//#if >=26.0
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withCull(false)
         .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
//#else
         .withBlend(BlendFunction.TRANSLUCENT)
         .withCull(false)
         .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)
//#endif
         .build()
   );
//#endif
//#if <26.4
   private static final RenderPipeline ADD = RenderPipelines.register(textured("pipeline/sky_add", BlendFunction.OVERLAY));
   private static final RenderPipeline MIX = RenderPipelines.register(textured("pipeline/sky_mix", BlendFunction.TRANSLUCENT));
//#endif
//#if >=26.4
   private static RenderPipeline ADD;
   private static RenderPipeline MIX;
//#endif
   private static RenderType layer;
   private static final Map<String, RenderType> LAYERS = new HashMap<>();
   private static final SkyDome.Cache CACHE = new SkyDome.Cache();

   private SkyRender() {
   }

   /** Bild mit Farbe, prüft die Tiefe, schreibt sie aber nicht. */
   private static RenderPipeline textured(String name, BlendFunction blend) {
//#if >=26.4
      return RenderPipeline.builder(net.minecraft.client.renderer.pipeline.RenderPipelines.GLOBALS_SNIPPET)
         .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
//#else
      return RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
//#endif
         .withLocation(Identifier.fromNamespaceAndPath("methodclient", name))
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
//#if >=26.0
         .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0)
         .withColorTargetState(new ColorTargetState(blend))
         .withCull(false)
         .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
//#else
         .withSampler("Sampler0")
         .withBlend(blend)
         .withCull(false)
         .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)
//#endif
         .build();
   }

   private static RenderType type(Identifier tex, boolean add) {
      if (LAYERS.size() > 64) {
         LAYERS.clear();
      }

      return LAYERS.computeIfAbsent(tex + (add ? "+" : "="), k -> {
//#if >=26.4
         if (ADD == null) {
            ADD = textured("pipeline/sky_add", BlendFunction.OVERLAY);
            MIX = textured("pipeline/sky_mix", BlendFunction.TRANSLUCENT);
         }

         RenderPipeline p = add ? ADD : MIX;
         return RenderType.create("method_sky_bild", RenderSetup.builder(stage -> stage != null ? null : p)
//#else
         return RenderType.create("method_sky_bild", RenderSetup.builder(add ? ADD : MIX)
//#endif
            .withTexture("Sampler0", tex, () -> com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR)).createRenderSetup());
      });
   }

   /** Himmel aus einem Texturenpaket: Hintergrund, dann die Schichten, dann Sonne und Mond. */
   private static void pack(SkyPacks.Sky s, SkyDome.Look look, boolean end, float r, com.mojang.blaze3d.vertex.PoseStack stack, net.minecraft.client.renderer.SubmitNodeCollector out) {
      int order = -100000;
      float bright = Math.min(1.0F, look.bright);
      out.order(order++).submitCustomGeometry(stack, layer, (pose, vc) -> back(look, end, bright, (x, y, z, c) -> vc.addVertex(pose, x * r, y * r, z * r).setColor(c)));
      double t = (Day.time() % 24000L + 24000L) % 24000L;
      double f = t / 24000.0 - 0.25;
      f -= Math.floor(f);
      // so läuft auch die normale Sonne
      float angle = (float)((f + (0.5 - Math.cos(f * Math.PI) / 2.0 - f) / 3.0) * 360.0);
      // Würfelecken müssen noch vor der Sichtgrenze liegen
      float k = r * 0.57F;

      for (SkyPacks.Layer l : end ? s.end : s.day) {
         float a = l.show(t) * (end ? 1.0F : 1.0F - look.rain);
         if (a <= 0.004F || l.tex == null || l.tex.length == 0 || l.tex[0] == null) {
            continue;
         }

         int c = (int)(a * 255.0F) << 24 | gray(bright);
         Matrix4f m = new Matrix4f().rotateY((float)Math.toRadians(-90.0));
         if (l.rotate && !end) {
            m.rotate((float)Math.toRadians(angle * l.speed), l.axis[0], l.axis[1], l.axis[2]);
         }

         if (l.tex.length == 6) {
            m = new Matrix4f();
            if (l.rotate && !end) {
               m.rotate((float)Math.toRadians(angle * l.speed), 0.0F, 0.0F, -1.0F);
            }

            for (int i = 0; i < 6; i++) {
               if (l.tex[i] != null) {
                  quad(out, order, stack, type(l.tex[i], l.add), m, SIX[i], k, 0.0F, 0.0F, 1.0F, 1.0F, c);
               }
            }
         } else {
            for (int i = 0; i < 6; i++) {
               Matrix4f q = new Matrix4f(m).mul(SIDES[i]);
               float u = l.repeat > 1 ? 0.0F : i % 3 / 3.0F;
               float v = l.repeat > 1 ? 0.0F : i / 3 / 2.0F;
               float w = l.repeat > 1 ? l.repeat : 1.0F / 3.0F;
               float h = l.repeat > 1 ? l.repeat : 0.5F;
               // Ein Hauch nach innen, sonst sieht man an den Kanten das Nachbarfeld
               float e = l.repeat > 1 ? 0.0F : 0.0004F;
               quad(out, order, stack, type(l.tex[0], l.add), q, DOWN, k, u + e, v + e, u + w - e, v + h - e, c);
            }
         }

         order++;
      }

      if (end) {
         return;
      }

      Matrix4f m = new Matrix4f().rotateY((float)Math.toRadians(-90.0)).rotateX((float)Math.toRadians(angle));
      int c = (int)((1.0F - look.rain) * 255.0F) << 24 | gray(bright);
      Identifier sun = s.sun != null ? s.sun : Identifier.withDefaultNamespace("textures/environment/celestial/sun.png");
      ball(out, order, stack, type(sun, true), m, k, 0.3F * look.sun, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F, c);
      int phase = (int)((Day.time() / 24000L % 8L + 8L) % 8L);
      if (s.moon != null) {
         float u = phase % 4 / 4.0F;
         float v = phase / 4 / 2.0F;
         ball(out, order, stack, type(s.moon, true), m, k, 0.2F * look.moon, -1.0F, u, v, u + 0.25F, v + 0.5F, c);
      } else {
         ball(out, order, stack, type(Identifier.withDefaultNamespace("textures/environment/celestial/moon/" + SkyPacks.MOONS[phase] + ".png"), true), m, k, 0.2F * look.moon, -1.0F, 0.0F, 0.0F, 1.0F, 1.0F, c);
      }
   }

   private static int gray(float b) {
      int g = (int)(b * 255.0F);
      return g << 16 | g << 8 | g;
   }

   private static final float[][] DOWN = {{-1, -1, -1}, {-1, -1, 1}, {1, -1, 1}, {1, -1, -1}};
   // links oben, links unten, rechts unten, rechts oben, von innen gesehen
   private static final float[][][] SIX = {
      {{-1, 1, -1}, {-1, -1, -1}, {1, -1, -1}, {1, 1, -1}},
      {{1, 1, -1}, {1, -1, -1}, {1, -1, 1}, {1, 1, 1}},
      {{1, 1, 1}, {1, -1, 1}, {-1, -1, 1}, {-1, 1, 1}},
      {{-1, 1, 1}, {-1, -1, 1}, {-1, -1, -1}, {-1, 1, -1}},
      {{-1, 1, 1}, {-1, 1, -1}, {1, 1, -1}, {1, 1, 1}},
      {{-1, -1, -1}, {-1, -1, 1}, {1, -1, 1}, {1, -1, -1}}
   };
   // Anordnung der 3x2 Felder wie bei OptiFine
   private static final Matrix4f[] SIDES = sides();

   private static Matrix4f[] sides() {
      float q = (float)(Math.PI / 2.0);
      Matrix4f m = new Matrix4f().rotateX(q).rotateZ(-q);
      Matrix4f[] out = new Matrix4f[6];
      out[4] = new Matrix4f(m);
      out[1] = new Matrix4f(m).rotateX(q);
      out[0] = new Matrix4f(m).rotateX(-q);
      m.rotateZ(q);
      out[5] = new Matrix4f(m);
      m.rotateZ(q);
      out[2] = new Matrix4f(m);
      m.rotateZ(q);
      out[3] = new Matrix4f(m);
      return out;
   }

   private static void quad(net.minecraft.client.renderer.SubmitNodeCollector out, int order, com.mojang.blaze3d.vertex.PoseStack stack, RenderType type, Matrix4f m, float[][] p, float k, float u0, float v0, float u1, float v1, int c) {
      Vector3f[] at = new Vector3f[4];

      for (int i = 0; i < 4; i++) {
         at[i] = m.transformPosition(new Vector3f(p[i][0] * k, p[i][1] * k, p[i][2] * k));
      }

      out.order(order).submitCustomGeometry(stack, type, (pose, vc) -> {
         vc.addVertex(pose, at[0].x, at[0].y, at[0].z).setUv(u0, v0).setColor(c);
         vc.addVertex(pose, at[1].x, at[1].y, at[1].z).setUv(u0, v1).setColor(c);
         vc.addVertex(pose, at[2].x, at[2].y, at[2].z).setUv(u1, v1).setColor(c);
         vc.addVertex(pose, at[3].x, at[3].y, at[3].z).setUv(u1, v0).setColor(c);
      });
   }

   private static void ball(net.minecraft.client.renderer.SubmitNodeCollector out, int order, com.mojang.blaze3d.vertex.PoseStack stack, RenderType type, Matrix4f m, float k, float size, float y, float u0, float v0, float u1, float v1, int c) {
      quad(out, order, stack, type, m, new float[][]{{-size, y, -size}, {-size, y, size}, {size, y, size}, {size, y, -size}}, k, u0, v0, u1, v1, c);
   }

   private static void back(SkyDome.Look l, boolean end, float bright, SkyDome.Sink o) {
      float[] el = {-90.0F, 0.0F, 6.0F, 14.0F, 26.0F, 45.0F, 90.0F};

      for (int j = 0; j + 1 < el.length; j++) {
         int c0 = tone(l, end, bright, el[j]);
         int c1 = tone(l, end, bright, el[j + 1]);

         for (int i = 0; i < 24; i++) {
            corner(o, i, el[j], c0);
            corner(o, i + 1, el[j], c0);
            corner(o, i + 1, el[j + 1], c1);
            corner(o, i, el[j + 1], c1);
         }
      }

      float stars = end ? 0.0F : l.night * (1.0F - l.rain) * Math.min(1.0F, l.stars);
      if (stars > 0.02F) {
         Random q = new Random(10842L);
         int n = (int)(700.0F * Math.min(2.0F, Math.max(0.3F, l.stars)));

         for (int i = 0; i < n; i++) {
            float y = q.nextFloat() * 2.0F - 1.0F;
            float w = q.nextFloat() * 6.2831855F;
            float s = 0.0011F + q.nextFloat() * 0.0014F;
            int c = (int)(stars * (110.0F + q.nextFloat() * 145.0F)) << 24 | gray(bright);
            float h = (float)Math.sqrt(1.0F - y * y);
            float dx = (float)Math.cos(w) * h;
            float dz = (float)Math.sin(w) * h;
            float ax = (float)-Math.sin(w) * s;
            float az = (float)Math.cos(w) * s;
            float bx = -y * (float)Math.cos(w) * s;
            float by = h * s;
            float bz = -y * (float)Math.sin(w) * s;
            o.v((dx - ax - bx) * 0.99F, (y - by) * 0.99F, (dz - az - bz) * 0.99F, c);
            o.v((dx + ax - bx) * 0.99F, (y - by) * 0.99F, (dz + az - bz) * 0.99F, c);
            o.v((dx + ax + bx) * 0.99F, (y + by) * 0.99F, (dz + az + bz) * 0.99F, c);
            o.v((dx - ax + bx) * 0.99F, (y + by) * 0.99F, (dz - az + bz) * 0.99F, c);
         }
      }
   }

   private static int tone(SkyDome.Look l, boolean end, float bright, float el) {
      int c = end ? 0xFF0A0710 : Draw.mix(SkyPacks.back(l.day, l.dawn, el / 90.0F), Draw.mix(0xFF0B0D12, 0xFF6F7B8C, l.day), l.rain * 0.8F);
      return 0xFF000000 | Draw.mix(0xFF000000, c, bright);
   }

   private static void corner(SkyDome.Sink o, int i, float el, int c) {
      double w = i / 24.0 * Math.PI * 2.0;
      double e = Math.toRadians(el);
      o.v((float)(Math.cos(w) * Math.cos(e)), (float)Math.sin(e), (float)(Math.sin(w) * Math.cos(e)), c);
   }

   public static void init() {
   }

   public static void draw(com.mojang.blaze3d.vertex.PoseStack stack, net.minecraft.client.renderer.SubmitNodeCollector out) {
      Visual.OwnSky s = Visual.OwnSky.on();
      if (s != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer.mainCamera().getFluidInCamera() == FogType.NONE) {
            if (layer == null) {
//#if >=26.4
               // Ohne Sortieren und ohne OIT: die Flächen liegen gewollt in Malreihenfolge übereinander.
               layer = net.minecraft.client.renderer.rendertype.RenderType.create("method_sky", net.minecraft.client.renderer.rendertype.RenderSetup.builder(stage -> stage != null ? null
                  : net.minecraft.client.renderer.pipeline.RenderPipelines.debugPrimitive(new net.minecraft.client.renderer.pipeline.RenderPipelines.DebugPrimitiveParameters(net.minecraft.client.renderer.pipeline.variant.DebugPrimitiveRenderPipelineVariant.QUADS, null))).createRenderSetup());
//#else
               layer = RenderType.create("method_sky", RenderSetup.builder(PIPELINE).createRenderSetup());
//#endif
            }

            float far = Math.max(mc.options.getEffectiveRenderDistance() * 64.0F, mc.options.cloudRange().get().intValue() * 16.0F);
            float r = far * 0.9F;
            SkyDome.Look look = s.look();
            if (s.packed()) {
               SkyPacks.Sky p = SkyPacks.sky(s.pack.value);
               if (p != null) {
                  boolean end = mc.level.dimension() == net.minecraft.world.level.Level.END;
                  if (!end || !p.end.isEmpty()) {
                     pack(p, look, end, r, stack, out);
                  }
               }

               return;
            }

            SkyPacks.free();
            // Ganz zuerst, sonst liegt der Himmel über Namensschildern, Texten und Schatten
            out.order(-100000).submitCustomGeometry(stack, layer, (pose, vc) -> {
               long t = Perf.start();
               Matrix4f m = pose.pose();
               float ax = m.m00() * r, ay = m.m01() * r, az = m.m02() * r;
               float bx = m.m10() * r, by = m.m11() * r, bz = m.m12() * r;
               float cx = m.m20() * r, cy = m.m21() * r, cz = m.m22() * r;
               float dx = m.m30(), dy = m.m31(), dz = m.m32();
               org.joml.Vector3fc f = mc.gameRenderer.mainCamera().forwardVector();
               SkyDome.draw(
                  look, (x, y, z, c) -> vc.addVertex(x * ax + y * bx + z * cx + dx, x * ay + y * by + z * cy + dy, x * az + y * bz + z * cz + dz).setColor(c), CACHE,
                  f.x(), f.y(), f.z(), Projector.half() + 0.17F
               );
               Perf.end(0, t);
            });
         }
      }
   }
}
