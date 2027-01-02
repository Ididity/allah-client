package methodclient.live;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Nur für das Einweben. */
@Mixin(Screen.class)
interface ScreenAccess {
   @Invoker("rebuildWidgets")
   void live$rebuildAll();

   @Invoker("addRenderableWidget")
   GuiEventListener live$addWidget(GuiEventListener w);
}
