package methodclient.util;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Wie viele Totems hat ein Spieler noch? In fremde Inventare lässt der Server niemanden schauen. Darum steht bei jeder Zahl, wie sicher sie ist:
 * In der eigenen Welt ist sie genau. Haben beide dasselbe Kit bekommen, bleibt übrig, was er davon noch nicht verbraucht hat. Sonst zählt nur, was er sicher noch hat.
 */
public final class Totems {
   private static final Minecraft mc = Minecraft.getInstance();
   /** So viele Ticks sehe ich das geplatzte Totem manchmal noch in seiner Hand. */
   private static final int STALE = 4;
   /** So viele Ticks nach meinem Kit darf er auftauchen: Dann habe ich alle seine Pops mitbekommen. */
   private static final int JOIN = 200;
   /** Weiter als mit jeder Perle: Dann hat mich der Server in eine andere Arena gesetzt. */
   private static final double AWAY = 100.0;
   private static final Map<UUID, Totems> ALL = new HashMap<>();
   /** Aus meiner eigenen Welt: wirklich im Inventar. */
   private static final Map<UUID, Integer> OPEN = new ConcurrentHashMap<>();
   /** Nur im Test: so tun, als wäre es ein fremder Server. */
   public static boolean blind;

   private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final Item[] slots = new Item[36];
   private static final ItemStack[] worn = new ItemStack[4];
   private static final Set<Item> kit = new HashSet<>();
   private static Object line, world;
   private static Vec3 stood = Vec3.ZERO;
   private static long login, given = -1L, fetch;
   private static int had, most, fetched;

   /** So viele hat er sicher noch, so viele hält er gerade, und so viele hielt er beim letzten Pop. */
   private int sure, holds, held;
   /** Seit meinem Kit verbraucht und aufgehoben. */
   private int lost, found;
   private long popped = -100L, since, last;
   /** Er hat etwas anderes als ich: Dann sagt mein Kit nichts über seins. */
   private boolean other;

   private Totems() {
   }

   public static void clear() {
      ALL.clear();
      OPEN.clear();
      kit.clear();
      line = world = null;
      given = -1L;
      had = most = fetched = 0;
   }

   public static void pop(Player p) {
      Totems t = of(p);
      t.sure = Math.max(0, t.sure - 1);
      t.lost++;
      t.held = t.holds;
      t.popped = Inv.now();
      open();
   }

   /** Vom Boden aufgehoben. */
   static void picked(Player p, ItemStack s, int amount) {
      if (s.is(Items.TOTEM_OF_UNDYING)) {
         if (p == mc.player) {
            fetched += amount;
            fetch = Inv.now();
         } else {
            Totems t = of(p);
            t.sure += amount;
            t.found += amount;
         }
      }
   }

   private static Totems of(Player p) {
      return ALL.computeIfAbsent(p.getUUID(), k -> {
         Totems t = new Totems();
         t.since = t.last = Inv.now();
         return t;
      });
   }

   private static int holds(Player p) {
      return (p.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0);
   }

   public static void tick() {
      if (mc.level == null || mc.player == null) {
         if (line != null) {
            clear();
         }

         return;
      }

      long now = Inv.now();
      mine(now);

      for (Player p : mc.level.players()) {
         if (p != mc.player) {
            of(p).watch(p, now);
         }
      }

      ALL.values().removeIf(t -> now - t.last > 40L || now < t.last);

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e.tickCount == 1 && e instanceof ItemEntity i && i.getItem().is(Items.TOTEM_OF_UNDYING)) {
            dropped(i);
         }
      }

      if (now % 5L == 0L) {
         open();
      }
   }

   /** Gerade weggeworfen: Der Nächste daneben hat eins weniger. Tote zählen nicht, bei denen fällt alles heraus. */
   private static void dropped(ItemEntity i) {
      Player by = null;

      for (Player p : mc.level.players()) {
         if (p.distanceTo(i) < 3.0F && (by == null || p.distanceTo(i) < by.distanceTo(i))) {
            by = p;
         }
      }

      if (by != null && by != mc.player && by.isAlive()) {
         Totems t = of(by);
         t.sure = Math.max(0, t.sure - i.getItem().getCount());
         t.found -= i.getItem().getCount();
      }
   }

   private void watch(Player p, long now) {
      this.last = now;
      int n = holds(p);
      if (!p.isAlive()) {
         this.sure = this.lost = this.found = this.holds = 0;
         return;
      }

      // Gleich nach einem Pop hält er bei mir noch das alte. Erst wenn es weg war oder genug Zeit vergangen ist, ist es ein neues
      if (now - this.popped >= STALE || n < this.held) {
         this.held = 99;
         this.sure = Math.max(this.sure, n);
      }

      this.holds = n;
      if (given >= 0L && now - given > 10L && !this.other) {
         for (EquipmentSlot s : EquipmentSlot.values()) {
            ItemStack i = p.getItemBySlot(s);
            this.other |= !i.isEmpty() && !kit.contains(i.getItem());
         }

         this.other |= most - this.lost + this.found < this.sure;
      }
   }

   /** Habe ich gerade ein Kit bekommen? Dann kommen viele Items auf einmal, darunter mehrere Totems, ohne dass ich etwas aufgehoben oder aus einer Kiste geholt habe. */
   private static void mine(long now) {
      int n = Inv.count(Items.TOTEM_OF_UNDYING), fresh = 0, gone = 0;

      for (int i = 0; i < slots.length; i++) {
         Item was = slots[i], is = Inv.get(i).getItem();
         fresh += is != was && is != Items.AIR ? 1 : 0;
         gone += is != was && is == Items.AIR ? 1 : 0;
         slots[i] = is;
      }

      if (line != mc.getConnection()) {
         line = mc.getConnection();
         login = now;
         given = -1L;
      }

      if (now - fetch > 5L) {
         fetched = 0;
      }

      boolean moved = world != mc.level || mc.player.position().distanceTo(stood) > AWAY;
      world = mc.level;
      stood = mc.player.position();
      if (now - login > 20L && fresh >= 4 && n - had - fetched >= 2 && !(mc.gui.screen() instanceof AbstractContainerScreen)) {
         given = now;
         most = n;
         ALL.values().forEach(t -> {
            t.lost = t.found = 0;
            t.other = false;
         });
      } else if (moved && given >= 0L && n == most) {
         // Nächste Runde mit demselben Kit, und ich habe noch alle
         given = now;
      } else if (gone >= 4) {
         // Auf einmal ist alles weg: gestorben oder die Runde ist vorbei. Dann gilt das Kit nicht mehr
         given = -1L;
      }

      if (given >= 0L && now - given <= 10L) {
         // Manche Server geben es in mehreren Teilen aus
         most = Math.max(most, n);
         kit.clear();

         for (int i = 0; i < 36; i++) {
            kit.add(Inv.get(i).getItem());
         }

         for (EquipmentSlot s : EquipmentSlot.values()) {
            kit.add(mc.player.getItemBySlot(s).getItem());
         }

         for (int i = 0; i < 4; i++) {
            worn[i] = mc.player.getItemBySlot(ARMOR[i]).copy();
         }
      }

      had = n;
   }

   /** In meiner eigenen Welt weiß mein Rechner es genau. */
   private static void open() {
      MinecraftServer s = blind ? null : mc.getSingleplayerServer();
      if (s == null) {
         OPEN.clear();
         return;
      }

      UUID[] who = ALL.keySet().toArray(new UUID[0]);
      s.execute(() -> {
         for (UUID u : who) {
            ServerPlayer p = s.getPlayerList().getPlayer(u);
            if (p != null) {
               OPEN.put(u, p.getInventory().countItem(Items.TOTEM_OF_UNDYING));
            }
         }
      });
   }

   /** Haben wir dasselbe Kit bekommen, und habe ich ihn seitdem immer gesehen? Dann ist auch die Rüstung bis auf die Verzauberungen gleich. */
   private boolean same(Player p) {
      if (given < 0L || this.other || Inv.now() - given <= 10L || this.since > given + JOIN || mc.getConnection().getPlayerInfo(p.getUUID()) == null) {
         return false;
      }

      for (int i = 0; i < 4; i++) {
         ItemStack his = p.getItemBySlot(ARMOR[i]);
         if (his.isEmpty() || !his.is(worn[i].getItem()) || !enchants(his).equals(enchants(worn[i]))) {
            return false;
         }
      }

      return true;
   }

   private static ItemEnchantments enchants(ItemStack s) {
      return s.getEnchantments();
   }

   /** So viele hat er noch: „5“ ist genau, „≈5“ ausgerechnet, „1+“ mindestens, „?“ heißt, ich weiß von keinem. */
   public static String left(Player p) {
      if (p == mc.player) {
         return String.valueOf(Inv.count(Items.TOTEM_OF_UNDYING));
      }

      Integer open = OPEN.get(p.getUUID());
      Totems t = ALL.get(p.getUUID());
      return open != null ? String.valueOf(open) : t == null ? "?" : t.same(p) ? "≈" + (most - t.lost + t.found) : t.sure > 0 ? t.sure + "+" : "?";
   }
}
