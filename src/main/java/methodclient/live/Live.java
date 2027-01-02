package methodclient.live;

import methodclient.MethodClient;
import methodclient.core.Config;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.ServerGate;
import methodclient.gui.ConfirmScreen;
import methodclient.util.Compat;
import de.itemmixer.ItemMixer;
import de.itemmixer.MixerScreen;
import java.lang.invoke.MethodHandles;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;

/** An und Aus für den live injizierten Client. Der Agent ruft prepare, webt ein, ruft start; zum Entfernen stop und webt zurück. */
public final class Live {
   public static volatile boolean on;
   private static boolean loaded;
   private static boolean mixerKey;
   public static FileSystem jar;
   /** Setzt der Agent: nimmt den Client wieder heraus. Fest als Mod installiert bleibt es null. */
   public static Runnable leave;

   private Live() {
   }

   public static void remove() {
      if (leave != null) {
         leave.run();
      }
   }

   private static void main(Runnable r) throws Exception {
      Minecraft.getInstance().submit(r).get(60L, TimeUnit.SECONDS);
   }

   /** Agent-Thread: wartet, bis das Spiel fertig geladen ist, und legt die Module an. */
   public static void prepare(MethodHandles.Lookup all, Path file) throws Exception {
      Boot.all = all;
      if (jar == null) {
         jar = FileSystems.newFileSystem(file, (ClassLoader)null);
      }

      Minecraft mc = Minecraft.getInstance();
      for (int i = 0; mc == null || mc.gui == null || mc.gui.overlay() != null; mc = Minecraft.getInstance()) {
         if (++i > 240) {
            throw new IllegalStateException("Minecraft lädt noch");
         }

         Thread.sleep(250L);
      }

      main(() -> {
         methodclient.util.Worker.open();
         if (loaded) {
            // In der Zwischenzeit hat niemand mitgezählt
            methodclient.util.Seen.clear();
            methodclient.util.Tally.clear();
            methodclient.util.Life.clear();
            methodclient.util.Totems.clear();
            methodclient.util.Marks.ALL.clear();
            methodclient.util.Pace.reset();
            Config.load();
         } else {
            MethodClient.init();
            loaded = true;
         }

         methodclient.util.LogClean.quiet();
      });
   }

   public static void start() throws Exception {
      main(() -> {
         Minecraft mc = Minecraft.getInstance();
         on = true;
         rebuild(mc.gui.screen());
         mc.reloadResourcePacks();
         gate(mc);
      });
   }

   /** Mitten auf einem Server injiziert: dieselbe Warnung wie sonst vor dem Beitritt. */
   private static void gate(Minecraft mc) {
      ServerData s = mc.getCurrentServer();
      if (mc.level != null && !ServerGate.singleplayer() && s != null) {
         String host = ServerAddress.parseString(s.ip).getHost();
         if (ServerGate.noJoin(host, s) && mc.getConnection() != null) {
            mc.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal(Lang.t(ServerGate.OUT_TEXT)));
         } else if (ServerGate.mustWarn(host, s)) {
            mc.gui.setScreen(new ConfirmScreen(null, Lang.t("Achtung!"), Lang.t(ServerGate.warning(host, s)), Lang.t("Zurück"), Lang.t("Trotzdem benutzen"),
               () -> {}, () -> ServerGate.confirm(host, s)));
         }
      }
   }

   /** Alles aus, ohne die gespeicherten Einstellungen zu ändern. Danach webt der Agent den Originalcode zurück. */
   public static void stop() throws Exception {
      main(() -> {
         Minecraft mc = Minecraft.getInstance();
         Config.saveBlocking();

         for (Module m : Modules.ALL) {
            m.shutdown();
         }

         methodclient.util.Day.fake = -1L;
         methodclient.util.Sight.drop();
         methodclient.modules.Ki.close();
         on = false;
         methodclient.util.LogClean.scrub();
         Screen s = mc.gui.screen();
         if (s != null && (s.getClass().getName().startsWith("methodclient.") || s.getClass().getName().startsWith("de.itemmixer."))) {
            mc.gui.setScreen(mc.level == null ? new TitleScreen() : null);
         }

         methodclient.util.Worker.stop();
      });
   }

   /** Nach dem Zurückweben: offenes Menü neu aufbauen, damit unsere Knöpfe verschwinden. */
   public static void clean() throws Exception {
      main(() -> rebuild(Minecraft.getInstance().gui.screen()));
   }

   private static void rebuild(Screen s) {
      if (s instanceof TitleScreen || s instanceof net.minecraft.client.gui.screens.PauseScreen || s instanceof net.minecraft.client.gui.screens.packs.PackSelectionScreen) {
         ((ScreenAccess)s).live$rebuildAll();
      }
   }

   static void tick() {
      boolean j = Compat.keyDown(74);
      Minecraft mc = Minecraft.getInstance();
      if (j && !mixerKey && mc.gui.screen() == null && mc.gui.overlay() == null) {
         mc.gui.setScreen(new MixerScreen(null));
      }

      mixerKey = j;
   }

   static void widgets(Screen s) {
      add(s, MethodClient.button(s));
      add(s, ItemMixer.button(s));
   }

   private static void add(Screen s, Button b) {
      if (b != null && s.children().stream().noneMatch(e -> e instanceof Button x && x.getMessage().equals(b.getMessage()))) {
         ((ScreenAccess)s).live$addWidget(b);
      }
   }

   static List<PackResources> packs(List<PackResources> l) {
      List<PackResources> out = new ArrayList<>(l);
      out.add(new PathPackResources(new PackLocationInfo("methodclient", Component.literal("Method Client"), PackSource.BUILT_IN, Optional.empty()), jar.getPath("/")));
      return out;
   }
}
