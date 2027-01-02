package methodclient.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public abstract class Setting {
   public final String name;
   public String desc = "";
   private BooleanSupplier visible = () -> true;
   public int more;
   public double[] levels;
   /** Der normale Wert in Minecraft, zum Beispiel 3 Blöcke Reichweite. NaN: damit hat es nichts zu tun. */
   public double vanilla = Double.NaN;
   public static final int VANILLA = 3;

   protected Setting(String name) {
      this.name = name;
   }

   public String title() {
      return Lang.t(this.name);
   }

   public boolean visible() {
      return this.visible.getAsBoolean();
   }

   public <T extends Setting> T when(BooleanSupplier s) {
      this.visible = s;
      return (T)this;
   }

   public <T extends Setting> T tip(String d) {
      this.desc = d;
      return (T)this;
   }

   public <T extends Setting> T more() {
      this.more = 1;
      return (T)this;
   }

   public <T extends Setting> T main() {
      this.more = -1;
      return (T)this;
   }

   public JsonElement save() {
      return null;
   }

   public void load(JsonElement e) {
   }

   public void reset() {
   }

   public <T extends Setting> T lv(double fast, double max) {
      this.levels = new double[]{fast, max};
      return (T)this;
   }

   public <T extends Setting> T van(double v) {
      this.vanilla = v;
      return (T)this;
   }

   /** 0 ruhig, 1 schnell, 2 Maximum, 3 Vanilla: so weit wie im normalen Spiel, nur das Tempo ist schnell. */
   public void level(int i) {
      if (i == VANILLA) {
         if (!Double.isNaN(this.vanilla)) {
            this.put(this.vanilla);
         } else if (this.levels != null) {
            this.put(this.levels[0]);
         }
      } else if (this.levels != null) {
         if (i == 0) {
            this.reset();
         } else {
            this.put(this.levels[i - 1]);
         }
      }
   }

   public boolean atLevel(int i) {
      if (i == VANILLA && !Double.isNaN(this.vanilla)) {
         return Math.abs(this.number() - this.vanilla) < 1.0E-4;
      }

      return this.levels == null || Math.abs(this.number() - (i == 0 ? this.numberDefault() : this.levels[i == VANILLA ? 0 : i - 1])) < 1.0E-4;
   }

   /** Hat diese Stufe hier einen anderen Wert als die davor? */
   boolean differs(int i) {
      return i <= 0 || i == VANILLA || this.levels != null && Math.abs(this.levels[i - 1] - (i == 1 ? this.numberDefault() : this.levels[i - 2])) >= 1.0E-4;
   }

   protected void put(double v) {
   }

   protected double number() {
      return 0.0;
   }

   protected double numberDefault() {
      return 0.0;
   }

   public static class Action extends Setting {
      public final String label;
      public final Runnable run;

      public Action(String name, String label, Runnable run) {
         super(name);
         this.label = label;
         this.run = run;
      }
   }

   public static class Bool extends Setting {
      private final boolean def;
      public boolean value;
      public float anim;

      public Bool(String name, boolean v) {
         super(name);
         this.def = this.value = v;
         this.anim = v ? 1.0F : 0.0F;
      }

      public boolean on() {
         return this.value;
      }

      @Override
      protected void put(double v) {
         this.value = v > 0.5;
      }

      @Override
      protected double number() {
         return this.value ? 1.0 : 0.0;
      }

      @Override
      protected double numberDefault() {
         return this.def ? 1.0 : 0.0;
      }

      @Override
      public JsonElement save() {
         return new JsonPrimitive(this.value);
      }

      @Override
      public void load(JsonElement e) {
         this.value = e.getAsBoolean();
      }

      @Override
      public void reset() {
         this.value = this.def;
      }
   }

   public static class Color extends Setting {
      private final int def;
      public int value;
      public boolean rainbow;

      public Color(String name, int argb) {
         super(name);
         this.def = this.value = argb;
      }

      /** Noch die Voreinstellung? Die passt sich dem Stil an. */
      public boolean same() {
         return this.value == this.def && !this.rainbow;
      }

      /** Die eingestellte Farbe, ohne Regenbogen. */
      public int shown() {
         return this.value == this.def ? methodclient.render.Theme.tone(this.value) : this.value;
      }

      public int get() {
         if (!this.rainbow) {
            return this.shown();
         }

         float h = (float)(System.currentTimeMillis() % 6000L) / 6000.0F;
         return this.value & 0xFF000000 | java.awt.Color.HSBtoRGB(h, 0.6F, 1.0F) & 16777215;
      }

      @Override
      public JsonElement save() {
         JsonObject o = new JsonObject();
         o.addProperty("c", this.value);
         o.addProperty("r", this.rainbow);
         return o;
      }

      @Override
      public void load(JsonElement e) {
         JsonObject o = e.getAsJsonObject();
         this.value = o.get("c").getAsInt();
         this.rainbow = o.get("r").getAsBoolean();
      }

      @Override
      public void reset() {
         this.value = this.def;
         this.rainbow = false;
      }
   }

   public static class Header extends Setting {
      public boolean open = true;
      public float anim = 1.0F;

      public Header(String name) {
         super(name);
      }

      public Setting.Header closed() {
         this.open = false;
         this.anim = 0.0F;
         return this;
      }
   }

   public static class Key extends Setting {
      public static final int MAX = 4;
      private final int def;
      public final List<int[]> binds = new ArrayList<>();

      public Key(String name, int v) {
         super(name);
         this.def = v;
         this.reset();
      }

      public boolean none() {
         return this.binds.isEmpty();
      }

      private static boolean held(int[] b, int except) {
         for (int k : b) {
            if (k != except && !Keys.raw(k)) {
               return false;
            }
         }

         return true;
      }

      public boolean down() {
         if (Minecraft.getInstance().gui.screen() != null) {
            return false;
         }

         for (int[] b : this.binds) {
            if (held(b, -1)) {
               return true;
            }
         }

         return false;
      }

      public int hit(int code) {
         int n = 0;

         for (int[] b : this.binds) {
            for (int k : b) {
               if (k == code && held(b, code)) {
                  n = Math.max(n, b.length);
               }
            }
         }

         return n;
      }

      public boolean uses(int code) {
         for (int[] b : this.binds) {
            for (int k : b) {
               if (k == code) {
                  return true;
               }
            }
         }

         return false;
      }

      public void add(int[] b) {
         if (b.length != 0) {
            this.binds.removeIf(o -> Arrays.equals(o, b));
            this.binds.add(b);

            while (this.binds.size() > 4) {
               this.binds.removeFirst();
            }

            Config.markDirty();
         }
      }

      public static String text(int[] b) {
         StringBuilder s = new StringBuilder();

         for (int k : b) {
            s.append(s.isEmpty() ? "" : " + ").append(Keys.name(k));
         }

         return s.toString();
      }

      public String text() {
         if (this.binds.isEmpty()) {
            return Lang.t("Keine");
         }

         StringBuilder s = new StringBuilder();

         for (int[] b : this.binds) {
            s.append(s.isEmpty() ? "" : ", ").append(text(b));
         }

         return s.toString();
      }

      @Override
      public JsonElement save() {
         JsonArray a = new JsonArray();

         for (int[] b : this.binds) {
            JsonArray c = new JsonArray();

            for (int k : b) {
               c.add(k);
            }

            a.add(c);
         }

         return a;
      }

      @Override
      public void load(JsonElement e) {
         this.binds.clear();

         for (JsonElement x : e.getAsJsonArray()) {
            JsonArray c = x.getAsJsonArray();
            int[] b = new int[c.size()];

            for (int i = 0; i < b.length; i++) {
               b[i] = c.get(i).getAsInt();
            }

            this.binds.add(b);
         }
      }

      @Override
      public void reset() {
         this.binds.clear();
         if (this.def != -1) {
            this.binds.add(new int[]{this.def});
         }
      }
   }

   public enum Kind {
      BLOCK,
      ITEM,
      ENTITY,
      TEXT;
   }

   public static class Listing extends Setting {
      public final Setting.Kind kind;
      private final Set<String> def;
      public final Set<String> ids = new LinkedHashSet<>();
      private Set<Object> cache;

      public Listing(String name, Setting.Kind kind, String... defaults) {
         super(name);
         this.kind = kind;
         this.def = new LinkedHashSet<>(Arrays.asList(defaults));
         this.ids.addAll(this.def);
      }

      public Registry<?> registry() {
         return switch (this.kind) {
            case BLOCK -> BuiltInRegistries.BLOCK;
            case ITEM -> BuiltInRegistries.ITEM;
            default -> BuiltInRegistries.ENTITY_TYPE;
         };
      }

      private Set<Object> cache() {
         if (this.cache == null) {
            this.cache = new HashSet<>();

            for (String id : this.ids) {
               Identifier i = Identifier.tryParse(id);
               if (i != null && this.registry().containsKey(i)) {
                  this.cache.add(this.registry().getValue(i));
               }
            }
         }

         return this.cache;
      }

      public boolean has(Block b) {
         return this.cache().contains(b);
      }

      public boolean has(Item i) {
         return this.cache().contains(i);
      }

      public boolean has(EntityType<?> t) {
         return this.cache().contains(t);
      }

      public boolean has(String s) {
         return this.ids.contains(s);
      }

      public void toggle(String id) {
         if (!this.ids.remove(id)) {
            this.ids.add(id);
         }

         this.cache = null;
         Config.markDirty();
      }

      public void clear() {
         this.ids.clear();
         this.cache = null;
         Config.markDirty();
      }

      @Override
      public JsonElement save() {
         JsonArray a = new JsonArray();
         this.ids.forEach(a::add);
         return a;
      }

      @Override
      public void load(JsonElement e) {
         this.ids.clear();
         this.cache = null;

         for (JsonElement x : e.getAsJsonArray()) {
            this.ids.add(x.getAsString());
         }
      }

      @Override
      public void reset() {
         this.ids.clear();
         this.ids.addAll(this.def);
         this.cache = null;
      }
   }

   public static class Mode extends Setting {
      private final int def;
      public final String[] options;
      public int value;

      public Mode(String name, int v, String... options) {
         super(name);
         this.def = this.value = v;
         this.options = options;
      }

      public boolean is(int i) {
         return this.value == i;
      }

      @Override
      protected void put(double v) {
         this.value = (int)v;
      }

      @Override
      protected double number() {
         return this.value;
      }

      @Override
      protected double numberDefault() {
         return this.def;
      }

      public String text() {
         return Lang.t(this.options[this.value]);
      }

      @Override
      public JsonElement save() {
         return new JsonPrimitive(this.value);
      }

      @Override
      public void load(JsonElement e) {
         this.value = Math.floorMod(e.getAsInt(), this.options.length);
      }

      @Override
      public void reset() {
         this.value = this.def;
      }
   }

   public static class Num extends Setting {
      private final double def;
      public final double min;
      public final double max;
      public final double step;
      public final String unit;
      public double value;
      private String zero;
      private static final Map<String, String> ONE = Map.of(
         "Blöcke", "Block", "Ticks", "Tick", "Sekunden", "Sekunde", "Punkte", "Punkt", "Chunks", "Chunk", "Minuten", "Minute"
      );

      public Num(String name, double v, double min, double max, double step, String unit) {
         super(name);
         this.def = this.value = v;
         this.min = min;
         this.max = max;
         this.step = step;
         this.unit = unit;
      }

      public double get() {
         return this.value;
      }

      @Override
      protected void put(double v) {
         this.set(v);
      }

      @Override
      protected double number() {
         return this.value;
      }

      @Override
      protected double numberDefault() {
         return this.def;
      }

      public float f() {
         return (float)this.value;
      }

      public int i() {
         return (int)Math.round(this.value);
      }

      public void set(double v) {
         v = Math.round((v - this.min) / this.step) * this.step + this.min;
         this.value = Math.max(this.min, Math.min(this.max, Math.round(v * 1000.0) / 1000.0));
      }

      public Setting.Num zero(String t) {
         this.zero = t;
         return this;
      }

      public boolean off() {
         return this.zero != null && this.value <= this.min;
      }

      public String text() {
         if (this.off()) {
            return Lang.t(this.zero);
         }

         String s = this.value == Math.rint(this.value)
            ? String.valueOf((long)this.value)
            : Lang.num(this.value, this.step < 0.1 && Math.abs(this.value * 10.0 - Math.rint(this.value * 10.0)) > 1.0E-6 ? 2 : 1);
         if (this.unit.isEmpty()) {
            return s;
         }

         String u = this.value == 1.0 && ONE.containsKey(this.unit) ? ONE.get(this.unit) : this.unit;
         return this.unit.startsWith("°") ? s + u : s + " " + Lang.t(u);
      }

      @Override
      public JsonElement save() {
         return new JsonPrimitive(this.value);
      }

      @Override
      public void load(JsonElement e) {
         this.value = Math.max(this.min, Math.min(this.max, e.getAsDouble()));
      }

      @Override
      public void reset() {
         this.value = this.def;
      }
   }

   public static class Pick extends Setting {
      public final Supplier<List<String>> options;
      public final Consumer<String> click;
      public String last = "";

      public Pick(String name, Supplier<List<String>> options, Consumer<String> click) {
         super(name);
         this.options = options;
         this.click = click;
      }
   }

   public static class Str extends Setting {
      private final String def;
      public String value;
      public final int max;

      public Str(String name, String v, int max) {
         super(name);
         this.def = this.value = v;
         this.max = max;
      }

      @Override
      public JsonElement save() {
         return new JsonPrimitive(this.value);
      }

      @Override
      public void load(JsonElement e) {
         this.value = e.getAsString();
      }

      @Override
      public void reset() {
         this.value = this.def;
      }
   }
}
