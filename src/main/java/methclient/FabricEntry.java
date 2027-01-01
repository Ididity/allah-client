package methclient;

import methclient.core.Config;
import methclient.render.SkyRender;
import methclient.modules.Visual;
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

/** Anmeldung als normale Fabric-Mod. Live injiziert übernimmt das {@link methclient.live.Live}. */
public class FabricEntry implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      MethClient.init();
      ClientEntityEvents.ENTITY_LOAD.register((e, l) -> MethClient.spawned(e));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Config.save());
      Identifier world = Identifier.fromNamespaceAndPath("methclient", "world");
      Identifier hud = Identifier.fromNamespaceAndPath("methclient", "hud");
//#if >=26.4
      HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, world, g -> MethClient.world(g, g.deltaTracker().getGameTimeDeltaPartialTick(true)));
      HudElementRegistry.addLast(hud, g -> MethClient.hud(g, g.deltaTracker().getGameTimeDeltaPartialTick(true)));
//#else
      HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, world, (g, t) -> MethClient.world(g, t.getGameTimeDeltaPartialTick(true)));
      HudElementRegistry.addLast(hud, (g, t) -> MethClient.hud(g, t.getGameTimeDeltaPartialTick(true)));
//#endif
      ItemTooltipCallback.EVENT.register((s, c, t, l) -> Visual.Tooltips.append(s, l));
//#if >=26.0
      LevelRenderEvents.COLLECT_SUBMITS.register(c -> SkyRender.draw(c.poseStack(), c.submitNodeCollector()));
      LevelExtractionEvents.END_EXTRACTION.register(c -> MethClient.captured(c.levelState()));
//#else
      LevelRenderEvents.COLLECT_SUBMITS.register(c -> SkyRender.draw(c.matrices(), c.commandQueue()));
//#endif
      LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((c, o) -> MethClient.outline());
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
         var b = MethClient.button(s);
         if (b != null) {
            Screens.getWidgets(s).add(b);
         }
      });
      ClientCommandRegistrationCallback.EVENT.register((d, a) -> {
         for (String s : new String[]{"meth", "cyber"}) {
            d.register(ClientCommands.literal(s).requires(c -> MethClient.opens(s)).executes(c -> {
               MethClient.openMenu();
               return 1;
            }));
         }
      });
//#if >=26.4
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterExtract(s).register((x, g) -> MethClient.over(x, g, g.partialTicks())));
//#else
      ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterExtract(s).register((x, g, mx, my, pt) -> MethClient.over(x, g, pt)));
//#endif
   }
}
