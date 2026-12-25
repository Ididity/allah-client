package allahclient.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class Seen {
   private static final Map<UUID, Map<Item, Seen.Entry>> ALL = new HashMap<>();
   private static final Map<UUID, int[]> LAST = new HashMap<>();
   private static final Map<Integer, Long> DRAWN = new HashMap<>();

   private Seen() {
   }

   public static void drawn(Entity e) {
      DRAWN.put(e.getId(), System.currentTimeMillis());
   }

   public static boolean visible(Entity e) {
      Long t = DRAWN.get(e.getId());
      return t != null && System.currentTimeMillis() - t < 250L;
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         ALL.clear();
         LAST.clear();
         DRAWN.clear();
      } else {
         long now = System.currentTimeMillis();

         for (Player p : mc.level.players()) {
            if (p != mc.player) {
               Map<Item, Seen.Entry> m = ALL.computeIfAbsent(p.getUUID(), u -> new LinkedHashMap<>());
               int[] last = LAST.computeIfAbsent(p.getUUID(), u -> new int[4]);
               int i = 0;

               for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
                  ItemStack st = p.getItemBySlot(s);
                  int id = BuiltInRegistries.ITEM.getId(st.getItem());
                  if (!st.isEmpty()) {
                     Seen.Entry e = m.computeIfAbsent(st.getItem(), k -> new Seen.Entry(st.copy()));
                     if (last[i] == id && st.getCount() < last[i + 1]) {
                        e.used = e.used + (last[i + 1] - st.getCount());
                     }

                     e.stack = st.copy();
                     e.time = now;
                  }

                  last[i] = id;
                  last[i + 1] = st.getCount();
                  i += 2;
               }
            }
         }
      }
   }

   public static List<Seen.Entry> of(Player p, double maxSeconds) {
      List<Seen.Entry> l = new ArrayList<>();
      Map<Item, Seen.Entry> m = ALL.get(p.getUUID());
      if (m == null) {
         return l;
      }

      long now = System.currentTimeMillis();

      for (Seen.Entry e : m.values()) {
         if (maxSeconds <= 0.0 || now - e.time < maxSeconds * 1000.0) {
            l.add(e);
         }
      }

      l.sort((a, b) -> Long.compare(b.time, a.time));
      return l;
   }

   /** Alles, was er schon gezeigt oder aufgehoben hat, in der Reihenfolge, in der es zuerst zu sehen war. */
   public static List<Seen.Entry> first(Player p) {
      Map<Item, Seen.Entry> m = ALL.get(p.getUUID());
      return m == null ? new ArrayList<>() : new ArrayList<>(m.values());
   }

   /** Er hat etwas vom Boden aufgehoben. Wie viel, sagt der Server. */
   public static void picked(Player p, ItemStack s, int amount) {
      if (s.isEmpty() || p == Minecraft.getInstance().player) {
         return;
      }

      Seen.Entry e = ALL.computeIfAbsent(p.getUUID(), u -> new LinkedHashMap<>()).get(s.getItem());
      if (e == null) {
         ALL.get(p.getUUID()).put(s.getItem(), e = new Seen.Entry(s.copyWithCount(amount)));
      } else {
         // Mehr als ein Stapel passt nicht auf ein Bild, die Zahl darf trotzdem stimmen
         e.stack = e.stack.copyWithCount(e.stack.getCount() + amount);
      }

      e.time = System.currentTimeMillis();
   }

   public static void clear() {
      ALL.clear();
      LAST.clear();
   }

   public static final class Entry {
      public ItemStack stack;
      public long time;
      public int used;

      Entry(ItemStack s) {
         this.stack = s;
      }
   }
}
