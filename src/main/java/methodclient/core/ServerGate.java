package methodclient.core;

import methodclient.modules.Client;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class ServerGate {
   public static final List<String> NEVER = List.of("hugosmp", "hugopvp");
   public static final List<String> FREE = List.of("2b2t.org");
   /** Diese Spieler kommen mit dem Client gar nicht erst auf die Server aus NEVER. Nur Prüfsummen, damit hier keine Namen stehen. */
   private static final java.util.Set<String> OUT = java.util.Set.of(
      "34ce1301efec0f80d0601c78b1bcbb1e916e94112e54a9b03b72354088ede5da",
      "f78f4b50b3a7bb23928e76f9b6f7b992919a2044d5c415fc809c15a9d866f2ae",
      "ba9104e85050e1c704e9a40f42c2ce167899767a4067a1eca76e89bcf675988c"
   );
   public static final String OUT_TEXT = "Mit dem Client kommst du hier nicht drauf. Entferne ihn zuerst, dann geht es ganz normal.";
   /** Nur für Tests. */
   public static String pretendName;
   private static volatile boolean confirmed;
   private static String lastHost;
   /** AutoReconnect: derselbe, schon bestätigte Server fragt nicht noch einmal. */
   public static boolean reconnecting;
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

   private static boolean never(String text) {
      String t = text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[\\s_-]", "");
      return NEVER.stream().anyMatch(t::contains);
   }

   /** Darf dieser Spieler mit dem Client hier überhaupt nicht beitreten? */
   public static boolean noJoin(String host, ServerData info) {
      return (never(host) || info != null && (never(info.ip) || never(info.name)))
         && out(pretendName != null ? pretendName : Minecraft.getInstance().getUser().getName());
   }

   public static boolean out(String name) {
      try {
         byte[] b = java.security.MessageDigest.getInstance("SHA-256").digest(name.trim().toLowerCase(Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.UTF_8));
         return OUT.contains(java.util.HexFormat.of().formatHex(b));
      } catch (java.security.NoSuchAlgorithmException e) {
         return false;
      }
   }

   private static boolean hit(String text) {
      if (text == null) {
         return false;
      }

      if (never(text)) {
         return true;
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
      if (mc.level == null || singleplayer()) {
         return true;
      }

      ServerData s = mc.getCurrentServer();
      return confirmed && (pretend || s != null && !s.isRealm()) && !blockedHere();
   }

   /** Server, auf denen Clients geduldet werden: keine Warnung, alle Module laufen. */
   public static boolean free(String address) {
      if (address == null) {
         return false;
      }

      String a = clean(address);
      while (a.endsWith(".")) {
         a = a.substring(0, a.length() - 1);
      }

      for (String n : FREE) {
         if (a.equals(n) || a.endsWith("." + n)) {
            return true;
         }
      }

      return false;
   }

   /** Vor jedem Verbinden (auch bei Weiterleitungen): true, wenn erst die Warnung kommen muss. */
   public static boolean mustWarn(String host, ServerData info) {
      boolean again = reconnecting && clean(host).equals(lastHost);
      reconnecting = false;
      confirmed = false;
      cachedFor = null;
      cachedAt = 0L;
      if (blocked(host, info)) {
         return true;
      }

      Client.Servers s = Modules.get(Client.Servers.class);
      confirmed = again || free(host) || s != null && !s.always.value && s.known.ids.contains(clean(host));
      return !confirmed;
   }

   public static String warning(String host, ServerData info) {
      return blocked(host, info)
         ? "Auf diesem Server solltest du keinen Client benutzen. Cheat-Module bleiben hier aus. Ganz sicher bist du nur, wenn du die Mod vorher herausnimmst."
         : "Auf diesem Server laufen gleich alle eingeschalteten Module. Die meisten Server verbieten das, du kannst dauerhaft gebannt werden. Schalte vorher ab, was du dort nicht benutzen darfst.";
   }

   /** Der Spieler hat die Warnung bestätigt. Auf gesperrten Servern bleiben die Module trotzdem aus. */
   public static void confirm(String host, ServerData info) {
      confirmed = !blocked(host, info);
      lastHost = confirmed ? clean(host) : null;
      Client.Servers s = Modules.get(Client.Servers.class);
      if (confirmed && s != null && s.known.ids.add(clean(host))) {
         Config.markDirty();
      }
   }
}
