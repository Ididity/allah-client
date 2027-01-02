package methodclient.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Player;

public class HiddenInventory extends InventoryScreen {
   public HiddenInventory(Player var1) {
      super(var1);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent var1) {
      return true;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
      return true;
   }

   @Override
   public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent var1) {
      Minecraft var2 = Minecraft.getInstance();
      if (var2.options.keyInventory.matches(var1)) {
         var2.gui.setScreen(new InventoryScreen(var2.player));
         return true;
      } else {
         return var1.key() == 256 ? super.keyPressed(var1) : true;
      }
   }
}
