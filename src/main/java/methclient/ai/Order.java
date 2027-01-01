package methclient.ai;

import java.util.Map;
import java.util.TreeMap;

/** Ein Auftrag: was zu tun ist und womit. said ist der Teil vom Satz, in dem er stand. */
public record Order(String what, Map<String, Object> with, String said) {
   String text(String k) {
      Object o = this.with.get(k);
      return o == null ? "" : o.toString();
   }

   boolean has(String k) {
      return this.with.containsKey(k);
   }

   double num(String k, double other) {
      return this.with.get(k) instanceof Double d ? d : other;
   }

   int whole(String k, int other) {
      return (int)Math.round(this.num(k, other));
   }

   @Override
   public String toString() {
      StringBuilder b = new StringBuilder(this.what);
      new TreeMap<>(this.with).forEach((k, v) -> b.append(' ').append(k).append('=').append(v instanceof Double d && d == Math.rint(d) ? String.valueOf(d.longValue()) : v));
      return b.toString();
   }
}
