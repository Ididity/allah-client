package methodclient.core;

import methodclient.MethodClient;
import java.util.ArrayList;
import java.util.List;

public final class Notify {
   public static final List<Notify.Entry> LIST = new ArrayList<>();

   private Notify() {
   }

   public static void push(String title, String text, int color) {
      title = Lang.t(title);
      text = Lang.t(text);
      MethodClient.LOG.info("[{}] {}", title, text);
      String t = title;
      LIST.removeIf(e -> e.title.equals(t));
      LIST.add(new Notify.Entry(title, text, color));

      while (LIST.size() > 6) {
         LIST.removeFirst();
      }
   }

   public static void good(String title, String text) {
      push(title, text, -6501489);
   }

   public static void warn(String title, String text) {
      push(title, text, -998308);
   }

   public static void bad(String title, String text) {
      push(title, text, -685462);
   }

   public static final class Entry {
      public final String title;
      public final String text;
      public final int color;
      public final long start = System.currentTimeMillis();

      Entry(String title, String text, int color) {
         this.title = title;
         this.text = text;
         this.color = color;
      }
   }
}
