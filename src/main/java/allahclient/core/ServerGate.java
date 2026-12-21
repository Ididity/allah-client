package allahclient.core;

import allahclient.modules.Client;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class ServerGate {
   public static final List<String> NEVER = List.of("hugosmp", "hugopvp");
   public static String pretendAddress;
   public static boolean pretend;
   private static String cachedFor;
   private static boolean cachedHere;
   private static long cachedAt;

   private ServerGate() {
   }

   public static String address() {
      if (pretend) {
         return pretendAddress == null ? null : clean(pretendAddress);
      }

      ServerData s = Minecraft.getInstance().getCurrentServer();
      return s == null ? null : clean(s.ip);
   }

   public static String clean(String a) {
      a = a.trim().toLowerCase(Locale.ROOT);
      if (a.endsWith(":25565")) {
         a = a.substring(0, a.length() - 6);
      }

      return a;
   }

   private static boolean hit(String text) {
      if (text == null) {
         return false;
      }

      String t = text.toLowerCase(Locale.ROOT).replaceAll("[\\s_-]", "");

      for (String n : NEVER) {
         if (t.contains(n)) {
            return true;
         }
      }

      Client.Servers s = Modules.get(Client.Servers.class);
      if (s != null) {
         for (String n : s.locked.ids) {
            if (!n.isBlank() && text.toLowerCase(Locale.ROOT).contains(n.trim().toLowerCase(Locale.ROOT))) {
               return true;
            }
         }
      }

      return false;
   }

   public static boolean blocked(String address, ServerData info) {
      return hit(address) || info != null && (hit(info.ip) || hit(info.name));
   }

   public static boolean singleplayer() {
      return !pretend && Minecraft.getInstance().hasSingleplayerServer();
   }

   public static boolean blockedHere() {
      String a = address();
      long now = System.currentTimeMillis();
      if (!Objects.equals(a, cachedFor) || now - cachedAt > 2000L) {
         cachedFor = a;
         cachedAt = now;
         cachedHere = blocked(a, pretend ? null : Minecraft.getInstance().getCurrentServer());
      }

      return cachedHere;
   }

   public static boolean allowed() {
      Minecraft mc = Minecraft.getInstance();
      return mc.level == null || singleplayer();
   }
}
