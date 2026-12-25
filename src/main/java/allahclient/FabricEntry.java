package allahclient;

import allahclient.core.Config;
import allahclient.render.SkyRender;
import allahclient.modules.Visual;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.resources.Identifier;

/** Anmeldung als normale Fabric-Mod. Live injiziert übernimmt das {@link allahclient.live.Live}. */
public class FabricEntry implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      AllahClient.init();
      ClientTickEvents.END_CLIENT_TICK.register(mc -> AllahClient.tick());
      ClientEntityEvents.ENTITY_LOAD.register((e, l) -> AllahClient.spawned(e));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.save());
      Identifier world = Identifier.fromNamespaceAndPath("allahclient", "world");
      Identifier hud = Identifier.fromNamespaceAndPath("allahclient", "hud");
//#if >=26.4
      HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, world, g -> AllahClient.world(g, g.deltaTracker().getGameTimeDeltaPartialTick(true)));
      HudElementRegistry.addLast(hud, g -> AllahClient.hud(g, g.deltaTracker().getGameTimeDeltaPartialTick(true)));
//#else
      HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, world, (g, t) -> AllahClient.world(g, t.getGameTimeDeltaPartialTick(true)));
      HudElementRegistry.addLast(hud, (g, t) -> AllahClient.hud(g, t.getGameTimeDeltaPartialTick(true)));
//#endif
      ItemTooltipCallback.EVENT.register((s, c, t, l) -> Visual.Tooltips.append(s, l));
//#if >=26.0
      LevelRenderEvents.COLLECT_SUBMITS.register(c -> SkyRender.draw(c.poseStack(), c.submitNodeCollector()));
      LevelExtractionEvents.END_EXTRACTION.register(c -> AllahClient.captured(c.levelState()));
//#else
      LevelRenderEvents.COLLECT_SUBMITS.register(c -> SkyRender.draw(c.matrices(), c.commandQueue()));
//#endif
      LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((c, o) -> AllahClient.outline());
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
         var b = AllahClient.button(s);
         if (b != null) {
            Screens.getWidgets(s).add(b);
         }
      });
      ClientCommandRegistrationCallback.EVENT.register((d, a) -> {
         for (String s : new String[]{"allah", "cyber"}) {
            d.register(ClientCommands.literal(s).requires(c -> AllahClient.opens(s)).executes(c -> {
               AllahClient.openMenu();
               return 1;
            }));
         }
      });
//#if >=26.4
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterExtract(s).register((x, g) -> AllahClient.over(x, g, g.partialTicks())));
//#else
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterExtract(s).register((x, g, mx, my, pt) -> AllahClient.over(x, g, pt)));
//#endif
   }
}
