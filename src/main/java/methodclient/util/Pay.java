package methodclient.util;

import methodclient.core.Lang;
import methodclient.core.Notify;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** Zahlt mit /pay. Bestätigt wird nur, wenn der Server im Chat danach fragt, und dann genau mit dem Befehl, den er nennt. */
public final class Pay {
   private static final Pattern NUMBER = Pattern.compile("([0-9][0-9.,]*)(k|m|mio|b|mrd|t)?");
   private static final Pattern ASK = Pattern.compile("confirm|bestätig|bestaetig", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
   private static final Pattern YES = Pattern.compile("confirm|bestätigen|bestaetigen|accept|yes", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
   private static final Pattern COMMAND = Pattern.compile("/([\\p{L}0-9_:-]+)");
   private static final Pattern NUMMER = Pattern.compile("[0-9a-fA-F-]{4,40}");
   /** So lange wartet er auf die Nachfrage. */
   private static final long WAIT = 10000L;
   private static String name = "";
   private static String amount = "";
   private static String answer = "";
   private static long start;
   private static boolean open;

   private Pay() {
   }

   /** Betrag so, wie ihn /pay versteht: "1.000 $" wird 1000, "2,5k" wird 2.5k. Leer, wenn es keiner ist, zum Beispiel "3 Totems". */
   public static String amount(String s) {
      Matcher m = NUMBER.matcher(s.toLowerCase(Locale.ROOT).replaceAll("[\\s$€_']", ""));
      if (!m.matches()) {
         return "";
      }

      String n = m.group(1);
      String k = m.group(2) == null ? "" : m.group(2);
      if (k.isEmpty() && n.matches("[0-9]{1,3}([.,][0-9]{3})+")) {
         n = n.replaceAll("[.,]", "");
      } else if (n.matches("[0-9]{1,3}(\\.[0-9]{3})+,[0-9]+")) {
         n = n.replace(".", "").replace(',', '.');
      } else if (n.matches("[0-9]{1,3}(,[0-9]{3})+\\.[0-9]+")) {
         n = n.replace(",", "");
      } else {
         n = n.replace(',', '.');
      }

      if (!n.matches("[0-9]+(\\.[0-9]+)?") || n.matches("0+(\\.0+)?")) {
         return "";
      }

      return n + (k.equals("mio") ? "m" : (k.equals("mrd") ? "b" : k));
   }

   public static void send(String who, String much) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() != null) {
         name = who;
         amount = much;
         answer = "";
         start = System.currentTimeMillis();
         open = true;
         mc.getConnection().sendCommand("pay " + who + " " + much);
      }
   }

   /** Was gerade los ist, für den Bildschirm. Leer, wenn noch nichts gezahlt wurde. */
   public static String status() {
      if (start == 0L) {
         return "";
      }

      if (!answer.isEmpty()) {
         return Lang.f("Bestätigt mit %s", "/" + answer);
      }

      return open && System.currentTimeMillis() - start < WAIT
         ? Lang.f("%s an %s geschickt, fragt der Server nach?", amount, name)
         : Lang.f("%s an %s geschickt, keine Bestätigung nötig", amount, name);
   }

   /** Jede Zeile, die der Server in den Chat schreibt. */
   public static void chat(Component c) {
      if (!open) {
         return;
      }

      if (System.currentTimeMillis() - start > WAIT) {
         open = false;
         return;
      }

      String s = c.getString().replaceAll("§.", "");
      if (!ASK.matcher(s).find()) {
         // "Du hast Steve 1000 gezahlt": fertig, danach wird nichts mehr bestätigt
         if (paid(s, name)) {
            open = false;
         }

         return;
      }

      String a = clicked(c);
      if (a == null) {
         a = answer(s, name, amount, false);
      }

      Minecraft mc = Minecraft.getInstance();
      if (a != null && mc.getConnection() != null) {
         open = false;
         answer = a;
         mc.getConnection().sendCommand(a);
         Notify.good(Lang.t("Duell"), Lang.f("Bestätigt mit %s", "/" + a));
      }
   }

   /** Der Befehl hinter einem anklickbaren Text wie [BESTÄTIGEN]. */
   private static String clicked(Component c) {
      List<String> all = new ArrayList<>();
      FormattedText.StyledContentConsumer<Object> look = (s, x) -> {
         ClickEvent e = s.getClickEvent();
         String k = e instanceof ClickEvent.RunCommand r ? r.command() : (e instanceof ClickEvent.SuggestCommand q ? q.command() : null);
         if (k != null) {
            all.add(k.startsWith("/") ? k : "/" + k);
         }

         return Optional.empty();
      };
//#if >=26.4
      c.visitUnbounded(look, Style.EMPTY);
//#else
      c.visit(look, Style.EMPTY);
//#endif

      for (String k : all) {
         String a = answer(k, name, amount, true);
         // Hinter einem Klick muss wirklich alles dazugehören
         if (a != null && a.length() == k.trim().length() - 1) {
            return a;
         }
      }

      return null;
   }

   static boolean paid(String s, String who) {
      String l = s.toLowerCase(Locale.ROOT);
      return !who.isEmpty() && l.contains(who.toLowerCase(Locale.ROOT)) && l.matches("(?s).*(paid|sent|gezahlt|bezahlt|gesendet|geschickt|überwiesen|gegeben).*");
   }

   /**
    * Sucht im Text den Befehl zum Bestätigen, ohne Schrägstrich. Er darf nur aus /pay oder confirm, dem eigenen Empfänger und dem eigenen
    * Betrag bestehen. So kann niemand über den Chat eine andere Zahlung auslösen. number: auch eine Nummer hinter confirm erlauben.
    */
   static String answer(String text, String who, String much, boolean number) {
      Matcher m = COMMAND.matcher(text);

      while (m.find()) {
         if (m.start() > 0 && Character.isLetterOrDigit(text.charAt(m.start() - 1))) {
            continue;
         }

         String c = m.group(1).replaceAll("[:_-]+$", "");
         String bare = c.substring(c.indexOf(':') + 1).toLowerCase(Locale.ROOT);
         boolean yes = ASK.matcher(bare).find();
         if (!yes && !bare.contains("pay") && !bare.contains("zahl")) {
            continue;
         }

         StringBuilder out = new StringBuilder(c);
         boolean him = false;
         boolean sum = false;
         int at = m.end();

         while (at < text.length() && text.charAt(at) == ' ') {
            int to = text.indexOf(' ', at + 1);
            String raw = text.substring(at + 1, to < 0 ? text.length() : to);
            String w = raw.replaceAll("^[\"'`«»„“”‚‘’()\\[\\]<>{}]+|[\"'`«»„“”‚‘’()\\[\\]<>{}.,!?:;]+$", "");
            boolean ok = YES.matcher(w).matches();
            yes |= ok;
            if (!ok && !him && w.equalsIgnoreCase(who)) {
               ok = him = true;
            } else if (!ok && !sum && !w.isEmpty() && same(w, much)) {
               ok = sum = true;
            } else if (!ok && number && yes && NUMMER.matcher(w).matches()) {
               ok = true;
            }

            if (!ok || raw.indexOf(w) > 0) {
               break;
            }

            out.append(' ').append(w);
            if (raw.length() > w.length()) {
               break;
            }

            at = to < 0 ? text.length() : to;
         }

         if (yes || him && sum) {
            return out.toString();
         }
      }

      return null;
   }

   private static boolean same(String a, String b) {
      String x = amount(a);
      return !x.isEmpty() && worth(x) == worth(amount(b));
   }

   private static double worth(String s) {
      if (s.isEmpty()) {
         return -1.0;
      }

      double f = switch (s.charAt(s.length() - 1)) {
         case 'k' -> 1.0E3;
         case 'm' -> 1.0E6;
         case 'b' -> 1.0E9;
         case 't' -> 1.0E12;
         default -> 1.0;
      };
      return Math.round(Double.parseDouble(f == 1.0 ? s : s.substring(0, s.length() - 1)) * f * 100.0) / 100.0;
   }
}
