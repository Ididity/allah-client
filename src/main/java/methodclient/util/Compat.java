package methodclient.util;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
//#if >=26.3
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
//#else
import org.lwjgl.glfw.GLFW;
//#endif

/** Alles, was sich zwischen den Minecraft-Versionen unterscheidet und nicht in renames.txt passt. */
public final class Compat {
   private static final Minecraft mc = Minecraft.getInstance();

   private Compat() {
   }

   // ---- Eingabe. Die Mod rechnet und speichert immer mit GLFW-Codes; ab 26.3 liefert Minecraft SDL-Scancodes.
   //#if >=26.3
   private static final int[][] KEYS = {
      {48, 39}, {49, 30}, {50, 31}, {51, 32}, {52, 33}, {53, 34}, {54, 35}, {55, 36}, {56, 37}, {57, 38},
      {334, 87}, {39, 52}, {92, 49}, {259, 42}, {280, 57}, {44, 54}, {261, 76}, {264, 81}, {269, 77}, {61, 46}, {256, 41},
      {96, 53}, {268, 74}, {260, 73}, {342, 226}, {91, 47}, {341, 224}, {263, 80}, {340, 225}, {343, 227}, {45, 45}, {332, 85},
      {282, 83}, {320, 98}, {321, 89}, {322, 90}, {323, 91}, {324, 92}, {325, 93}, {326, 94}, {327, 95}, {328, 96}, {329, 97},
      {330, 99}, {331, 84}, {333, 86}, {335, 88}, {336, 103}, {267, 78}, {266, 75}, {284, 72}, {46, 55}, {283, 70}, {346, 230},
      {93, 48}, {345, 228}, {257, 40}, {347, 231}, {262, 79}, {344, 229}, {281, 71}, {59, 51}, {47, 56}, {32, 44}, {258, 43},
      {265, 82}, {161, 100}, {348, 101}
   };
   private static final int UNKNOWN = 10000;
   private static final java.util.Map<Integer, Integer> IN = new java.util.HashMap<>();
   private static final java.util.Map<Integer, Integer> OUT = new java.util.HashMap<>();

   static {
      for (int[] k : KEYS) {
         pair(k[0], k[1]);
      }

      for (int i = 0; i < 26; i++) {
         pair(65 + i, 4 + i);
      }

      for (int i = 0; i < 12; i++) {
         pair(290 + i, 58 + i);
         pair(302 + i, 104 + i);
      }
   }

   private static void pair(int glfw, int sdl) {
      IN.put(sdl, glfw);
      OUT.put(glfw, sdl);
   }

   public static int keyIn(int sdl) {
      return sdl <= 0 ? -1 : IN.getOrDefault(sdl, UNKNOWN + sdl);
   }

   public static int keyOut(int glfw) {
      return glfw >= UNKNOWN ? glfw - UNKNOWN : OUT.getOrDefault(glfw, 0);
   }

   /** SDL zählt 1 = links, 2 = Mitte, 3 = rechts; die Mod 0 = links, 1 = rechts, 2 = Mitte. */
   public static int buttonIn(int sdl) {
      return sdl == 3 ? 1 : sdl == 2 ? 2 : sdl - 1;
   }

   public static boolean keyDown(int glfw) {
      int k = keyOut(glfw);
      return k > 0 && InputConstants.isKeyDown(k);
   }

   public static boolean buttonDown(int button) {
      int sdl = button == 1 ? 3 : button == 2 ? 2 : button + 1;
      return (org.lwjgl.sdl.SDLMouse.nSDL_GetMouseState(0L, 0L) & 1 << sdl - 1) != 0;
   }
   //#else
   public static int keyIn(int key) {
      return key;
   }

   public static int keyOut(int key) {
      return key;
   }

   public static int buttonIn(int button) {
      return button;
   }

   public static boolean keyDown(int key) {
      return key > 0 && InputConstants.isKeyDown(mc.getWindow(), key); // 0 ist „keine Taste“, danach zu fragen schreibt jedes Mal einen Fehler ins Protokoll
   }

   public static boolean buttonDown(int button) {
      return GLFW.glfwGetMouseButton(mc.getWindow().handle(), button) == 1;
   }
   //#endif

   public static double mouseX() {
      //#if >=26.4
      return ((methodclient.mixin.MouseAccessor)mc.mouseHandler).method$x();
      //#else
      return mc.mouseHandler.xpos();
      //#endif
   }

   public static double mouseY() {
      //#if >=26.4
      return ((methodclient.mixin.MouseAccessor)mc.mouseHandler).method$y();
      //#else
      return mc.mouseHandler.ypos();
      //#endif
   }

   // ---- Schwingen
   /** Schlag: Angriff oder Abbauen. Ab 26.3 meldet swing() nichts mehr an den Server. */
   public static void punch() {
      //#if >=26.3
      mc.player.swing(InteractionHand.MAIN_HAND, mc.player.getMainHandItem().getAttackAnimation(), false);
      mc.player.connection.send(ServerboundPunchPacket.INSTANCE);
      //#else
      mc.player.swing(InteractionHand.MAIN_HAND);
      //#endif
   }

   /**
    * Schwung nach dem Benutzen, aber nur wenn Minecraft selbst dabei die Hand bewegt: beim Spannen, Essen oder Blocken tut es das nicht.
    * Ab 26.3 kennt der Server ihn schon, er ist nur noch Anzeige.
    */
   public static void swingUse(InteractionHand hand, InteractionResult how) {
      //#if >=26.3
      if (how instanceof InteractionResult.Success s && s.swingSource() == InteractionResult.SwingSource.PREDICTED) {
         mc.player.swing(hand, mc.player.getItemInHand(hand).getInteractAnimation(), false);
      }
      //#else
      if (how instanceof InteractionResult.Success s && s.swingSource() == InteractionResult.SwingSource.CLIENT) {
         mc.player.swing(hand);
      }
      //#endif
   }

   // ---- Ton
   public static SimpleSoundInstance ui(SoundEvent e, float pitch) {
      return ui(e, pitch, 0.25F);
   }

   public static SimpleSoundInstance ui(SoundEvent e, float pitch, float volume) {
      //#if >=26.4
      return SimpleSoundInstance.forUI(Holder.direct(e), pitch, volume);
      //#else
      return SimpleSoundInstance.forUI(e, pitch, volume);
      //#endif
   }

   // ---- Widgets
   public static void visible(boolean v, AbstractWidget... widgets) {
      for (AbstractWidget w : widgets) {
         //#if >=26.4
         w.setVisible(v);
         //#else
         w.visible = v;
         //#endif
      }
   }

   // ---- Rechnen
   public static float clamp(float v, float lo, float hi) {
      return v < lo ? lo : Math.min(v, hi);
   }

   public static double clamp(double v, double lo, double hi) {
      return v < lo ? lo : Math.min(v, hi);
   }

   public static boolean isVisible(AbstractWidget w) {
      //#if >=26.4
      return w.isVisible();
      //#else
      return w.visible;
      //#endif
   }

   // ---- Welt
   public static float swingAnim(net.minecraft.world.entity.LivingEntity p, float partial) {
      //#if >=26.3
      return p.getSwingAnimation(partial);
      //#else
      return p.getAttackAnim(partial);
      //#endif
   }

   public static void drop() {
      //#if >=26.3
      mc.gameMode.dropItem(mc.player, false);
      //#else
      mc.player.drop(false);
      //#endif
   }

   public static net.minecraft.world.phys.Vec3 target(net.minecraft.world.entity.InterpolationHandler h) {
      //#if >=26.3
      return h.target().position();
      //#else
      return h.position();
      //#endif
   }

   //#if >=26.0
   public static long ticks(Holder<net.minecraft.world.clock.WorldClock> h) {
      //#if >=26.3
      return mc.level.clockManager().getInstance(h).totalTicks();
      //#else
      return mc.level.clockManager().getTotalTicks(h);
      //#endif
   }
   //#endif

   // ---- Dateien und Texturen
   public static void open(java.nio.file.Path p) {
      //#if >=26.3
      com.mojang.blaze3d.Blaze3D.openPath(p);
      //#else
      net.minecraft.util.Util.getPlatform().openPath(p);
      //#endif
   }

   public static net.minecraft.server.packs.PackResources vanilla() {
      //#if >=26.3
      return mc.getVanillaPackResources().fullResources();
      //#else
      return mc.getVanillaPackResources();
      //#endif
   }

   //#if >=26.4
   private static final java.util.Map<net.minecraft.resources.Identifier, net.minecraft.client.renderer.texture.TextureResources> TEX = new java.util.HashMap<>();
   //#endif

   public static void texture(net.minecraft.resources.Identifier id, String name, com.mojang.blaze3d.platform.NativeImage img) {
      //#if >=26.4
      try (img) {
         var r = net.minecraft.client.renderer.texture.TextureResources.from2dImage(() -> name, img);
         TEX.put(id, r);
         mc.getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(r));
      }
      //#else
      mc.getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(() -> name, img));
      //#endif
   }

   public static void release(net.minecraft.resources.Identifier id) {
      mc.getTextureManager().release(id);
      //#if >=26.4
      var r = TEX.remove(id);
      if (r != null) {
         r.close();
      }
      //#endif
   }

   //#if >=26.3
   /** Ab 26.3 liefert ein Pack seine Overlays als einzelne Ebenen; hier wieder zu einem Paket gestapelt (letzte Ebene gewinnt). */
   private record Layers(java.util.List<net.minecraft.server.packs.PackResources> list) implements net.minecraft.server.packs.PackResources {
      @Override
      public net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream> getResource(net.minecraft.server.packs.PackType t, net.minecraft.resources.Identifier id) {
         for (var r : this.list.reversed()) {
            var s = r.getResource(t, id);
            if (s != null) {
               return s;
            }
         }

         return null;
      }

      @Override
      public void listResources(net.minecraft.server.packs.PackType t, String ns, String dir, net.minecraft.server.packs.PackResources.ResourceOutput out) {
         var all = new java.util.LinkedHashMap<net.minecraft.resources.Identifier, net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream>>();
         for (var r : this.list) {
            r.listResources(t, ns, dir, all::put);
         }

         all.forEach(out);
      }

      @Override
      public java.util.Set<String> getNamespaces(net.minecraft.server.packs.PackType t) {
         var all = new java.util.HashSet<String>();
         this.list.forEach(r -> all.addAll(r.getNamespaces(t)));
         return all;
      }

      @Override
      public net.minecraft.server.packs.PackLocationInfo location() {
         return this.list.getFirst().location();
      }

      @Override
      public net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream> getRootResource(String... path) {
         return this.list.getFirst().getRootResource(path);
      }

      @Override
      public <T> T getMetadataSection(net.minecraft.server.packs.metadata.MetadataSectionType<T> type) throws java.io.IOException {
         return this.list.getFirst().getMetadataSection(type);
      }

      @Override
      public void close() {
         this.list.forEach(net.minecraft.server.packs.PackResources::close);
      }
   }
   //#endif

   public static net.minecraft.server.packs.PackResources pack(net.minecraft.server.packs.repository.Pack p) {
      //#if >=26.3
      var l = p.open().toList();
      return l.size() == 1 ? l.getFirst() : new Layers(l);
      //#else
      return p.open();
      //#endif
   }

   //#if >=26.4
   /** Wie EntityPortraitWidget, aber mit fester Blickrichtung statt echter Maus. */
   public static void figure(net.minecraft.client.gui.GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float size, float mx, float my, net.minecraft.world.entity.LivingEntity e) {
      var s = mc.getEntityRenderDispatcher().getRenderer(e).createRenderState(e, 1.0F);
      s.shadowPieces.clear();
      s.outlineColor = 0;
      float ax = (float)Math.atan(((x0 + x1) / 2.0F - mx) / 40.0F);
      float ay = (float)Math.atan(((y0 + y1) / 2.0F - my) / 40.0F);
      var rot = new org.joml.Quaternionf().rotateZ((float)Math.PI);
      var tilt = new org.joml.Quaternionf().rotateX(ay * 20.0F * (float)(Math.PI / 180.0));
      rot.mul(tilt);
      if (s instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState l) {
         l.bodyRot = 180.0F + ax * 20.0F;
         l.yRot = ax * 20.0F;
         l.xRot = l.pose == net.minecraft.world.entity.Pose.FALL_FLYING ? 0.0F : -ay * 20.0F;
         l.boundingBoxWidth /= l.scale;
         l.boundingBoxHeight /= l.scale;
         l.scale = 1.0F;
      }

      g.entity(s, size, new org.joml.Vector3f(0.0F, s.boundingBoxHeight / 2.0F + 0.0625F, 0.0F), rot, tilt, x0, y0, x1, y1);
   }
   //#endif

   //#if >=26.4
   private static java.lang.reflect.Field tree;
   //#endif

   /** Die Befehle, die der Server geschickt hat. */
   public static com.mojang.brigadier.tree.CommandNode<?> commands() {
      //#if >=26.4
      try {
         if (tree == null) {
            tree = net.minecraft.commands.CommandBox.class.getDeclaredField("dispatcher");
            tree.setAccessible(true);
         }

         return ((com.mojang.brigadier.CommandDispatcher<?>)tree.get(mc.getConnection().commandSuggestions())).getRoot();
      } catch (ReflectiveOperationException e) {
         return new com.mojang.brigadier.tree.RootCommandNode<Object>();
      }
      //#else
      return mc.getConnection().getCommands().getRoot();
      //#endif
   }

   public static void message(net.minecraft.network.chat.Component c) {
      //#if >=26.0
      mc.player.sendSystemMessage(c);
      //#else
      mc.player.displayClientMessage(c, false);
      //#endif
   }
}
