package methclient.ai;

import methclient.core.Config;
import methclient.core.Lang;
import methclient.core.Module;
import methclient.core.Modules;
import methclient.core.Setting;
import methclient.modules.Ki;
import methclient.modules.Render;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

/** Das Wörterbuch aus dem laufenden Spiel. */
final class Known {
   private static Book book;

   private Known() {
   }

   /** Das erste Mal dauert es kurz, darum nie auf dem Spiel-Thread. */
   static synchronized Book words() {
      if (book == null) {
         Book b = new Book();
         for (Module m : Modules.ALL) {
            if (!(m instanceof Ki)) {
               add(b, m);
            }
         }

         // Die meisten sagen einfach Totem oder Fullbox
         for (Module m : Modules.ALL) {
            if (m.switchable && m.name.startsWith("Auto ") && m.name.length() > 8) {
               b.modules.putIfAbsent(Wish.key(m.name.substring(5)), m.name);
            }
         }

         Facts.fill(b);
         book = b;
      }

      return book;
   }

   private static void add(Book b, Module m) {
      b.module(m.name, Lang.english(m.name));
      if (!m.switchable) {
         b.fixed.add(m.name);
      }

      List<Setting> all = new ArrayList<>(m.settings);
      all.addAll(m.general);
      for (Setting s : all) {
         char k = s instanceof Setting.Num ? 'n' : s instanceof Setting.Bool ? 'b' : s instanceof Setting.Mode ? 'm' : s instanceof Setting.Str ? 't' : s instanceof Setting.Key ? 'k' : s instanceof Setting.Listing ? 'l' : s instanceof Setting.Color ? 'c' : ' ';
         if (k != ' ') {
            List<String> o = new ArrayList<>();
            if (s instanceof Setting.Mode x) {
               for (String t : x.options) {
                  o.add(t + "|" + Lang.english(t));
               }
            }

            b.setting(m.name, new Book.Conf(s.name, k, s.more < 0, o), Lang.english(s.name));
         }
      }
   }

   /** Was sich dauernd ändert. Nur auf dem Spiel-Thread. */
   static void fresh(Book b) {
      Minecraft mc = Minecraft.getInstance();
      Map<String, String> l = new HashMap<>();
      if (mc.getConnection() != null) {
         for (PlayerInfo i : mc.getConnection().getOnlinePlayers()) {
            String n = i.getProfile().name();
            if (mc.player == null || !n.equals(mc.player.getGameProfile().name())) {
               l.put(Wish.fold(n), n);
            }
         }
      }

      b.players = l;
      Map<String, String> p = new HashMap<>();
      for (String n : Render.Waypoints.names()) {
         p.put(Wish.key(n), n);
      }

      b.places = p;
      Map<String, String> q = new HashMap<>();
      for (String n : Config.profiles()) {
         q.put(Wish.key(n), n);
      }

      b.profiles = q;
      // Eigene Makros heißen so, wie der Spieler sie genannt hat
      for (Module m : Modules.ALL) {
         if (!m.title().equals(m.name)) {
            b.modules.putIfAbsent(Wish.key(m.title()), m.name);
         }
      }
   }
}
