package methodclient.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;

/** Merkt sich, was eine Anzeige gezeichnet hat, und spielt es in den nächsten Bildern wieder ab. So muss sie nicht hunderte Male pro Sekunde neu rechnen. */
public final class Tape {
   private static final Tape.Recorder REC = new Tape.Recorder();
   private static GuiGraphicsExtractor out;
   private static int width;
   private static int height;
   private final List<Object> parts = new ArrayList<>();

   /** Was hier hineingezeichnet wird, landet auf dem Band, bis das nächste an der Reihe ist. */
   public GuiGraphicsExtractor record(GuiGraphicsExtractor like) {
      if (out == null || width != like.guiWidth() || height != like.guiHeight()) {
         width = like.guiWidth();
         height = like.guiHeight();
         out = new GuiGraphicsExtractor(Minecraft.getInstance(), REC, -1, -1);
      }

      this.parts.clear();
      REC.to = this.parts;
      Matrix3x2f m = out.pose();
      m.set(like.pose());
      return out;
   }

   public void play(GuiRenderState s) {
      for (Object o : this.parts) {
         switch (o) {
//#if >=26.0
            case GuiTextRenderState t -> s.addText(t);
            case GuiItemRenderState t -> s.addItem(t);
            case PictureInPictureRenderState t -> s.addPicturesInPictureState(t);
//#else
            case GuiTextRenderState t -> s.submitText(t);
            case GuiItemRenderState t -> s.submitItem(t);
            case PictureInPictureRenderState t -> s.submitPicturesInPictureState(t);
//#endif
            case GuiElementRenderState t -> s.addGuiElement(t);
            default -> {
            }
         }
      }
   }

   private static final class Recorder extends GuiRenderState {
      private List<Object> to;

      @Override
//#if >=26.0
      public void addText(GuiTextRenderState t) {
//#else
      public void submitText(GuiTextRenderState t) {
//#endif
         this.to.add(t);
      }

      @Override
//#if >=26.0
      public void addItem(GuiItemRenderState t) {
//#else
      public void submitItem(GuiItemRenderState t) {
//#endif
         this.to.add(t);
      }

      @Override
//#if >=26.0
      public void addPicturesInPictureState(PictureInPictureRenderState t) {
//#else
      public void submitPicturesInPictureState(PictureInPictureRenderState t) {
//#endif
         this.to.add(t);
      }

      @Override
      public void addGuiElement(GuiElementRenderState t) {
         this.to.add(t);
      }
   }
}
