package methodclient;

import methodclient.core.Config;
import methodclient.render.SkyRender;
import methodclient.modules.Visual;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.resources.Identifier;

/** Anmeldung als normale Fabric-Mod. Live injiziert übernimmt das {@link methodclient.live.Live}. */
public class FabricEntry implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      MethodClient.init();
      ClientEntityEvents.ENTITY_LOAD.register((e, l) -> MethodClient.spawned(e));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.save());
      Identifier world = Identifier.fromNamespaceAndPath("methodclient", "world");
      Identifier hud = Identifier.fromNamespaceAndPath("methodclient", "hud");
//#if >=26.4
      HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, world, g -> MethodClient.world(g, g.deltaTracker().getGameTimeDeltaPartialTick(true)));
      HudElementRegistry.addLast(hud, g -> MethodClient.hud(g, g.deltaTracker().getGameTimeDeltaPartialTick(true)));
//#else
      HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, world, (g, t) -> MethodClient.world(g, t.getGameTimeDeltaPartialTick(true)));
      HudElementRegistry.addLast(hud, (g, t) -> MethodClient.hud(g, t.getGameTimeDeltaPartialTick(true)));
//#endif
      ItemTooltipCallback.EVENT.register((s, c, t, l) -> Visual.Tooltips.append(s, l));
//#if >=26.0
      LevelRenderEvents.COLLECT_SUBMITS.register(c -> SkyRender.draw(c.poseStack(), c.submitNodeCollector()));
      LevelExtractionEvents.END_EXTRACTION.register(c -> MethodClient.captured(c.levelState()));
//#else
      LevelRenderEvents.COLLECT_SUBMITS.register(c -> SkyRender.draw(c.matrices(), c.commandQueue()));
//#endif
      LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((c, o) -> MethodClient.outline());
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
         var b = MethodClient.button(s);
         if (b != null) {
            Screens.getWidgets(s).add(b);
         }
      });
      ClientCommandRegistrationCallback.EVENT.register((d, a) -> {
         for (String s : new String[]{"method", "cyber"}) {
            d.register(ClientCommands.literal(s).requires(c -> MethodClient.opens(s)).executes(c -> {
               MethodClient.openMenu();
               return 1;
            }));
         }
      });
//#if >=26.4
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterExtract(s).register((x, g) -> MethodClient.over(x, g, g.partialTicks())));
//#else
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterExtract(s).register((x, g, mx, my, pt) -> MethodClient.over(x, g, pt)));
//#endif
   }
}
