package methodclient.mixer;

import methodclient.util.Compat;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;

public final class Packs {
   public static final String VANILLA = "vanilla";
   static final int SHARED = 8;
   private static final Map<String, String> OLD = Map.ofEntries(
      Map.entry("totem_of_undying", "totem"),
      Map.entry("golden_apple", "apple_golden"),
      Map.entry("enchanted_golden_apple", "apple_golden"),
      Map.entry("potion", "potion_bottle_drinkable"),
      Map.entry("splash_potion", "potion_bottle_splash"),
      Map.entry("lingering_potion", "potion_bottle_lingering"),
      Map.entry("cooked_beef", "beef_cooked"),
      Map.entry("cooked_porkchop", "porkchop_cooked"),
      Map.entry("cooked_chicken", "chicken_cooked"),
      Map.entry("fishing_rod", "fishing_rod_uncast"),
      Map.entry("bow", "bow_standby"),
      Map.entry("fire_charge", "fireball"),
      Map.entry("golden_sword", "gold_sword"),
      Map.entry("golden_axe", "gold_axe"),
      Map.entry("golden_pickaxe", "gold_pickaxe"),
      Map.entry("golden_shovel", "gold_shovel"),
      Map.entry("golden_hoe", "gold_hoe"),
      Map.entry("golden_helmet", "gold_helmet"),
      Map.entry("golden_chestplate", "gold_chestplate"),
      Map.entry("golden_leggings", "gold_leggings"),
      Map.entry("golden_boots", "gold_boots"),
      Map.entry("wooden_sword", "wood_sword"),
      Map.entry("wooden_axe", "wood_axe"),
      Map.entry("wooden_pickaxe", "wood_pickaxe"),
      Map.entry("wooden_shovel", "wood_shovel"),
      Map.entry("wooden_hoe", "wood_hoe")
   );

   private Packs() {
   }

   public static List<Packs.Source> open(Minecraft mc, String skipId) {
      List<Packs.Source> out = new ArrayList<>();
      Set<String> slugs = new HashSet<>();
      slugs.add("original");

      for (Pack p : mc.getResourcePackRepository().getAvailablePacks()) {
         String id = p.getId();
         if (id.startsWith("file/") && !id.equals(skipId)) {
            try {
               PackResources r = Compat.pack(p);
               if (r.getRootResource("itemmixer.json") != null) {
                  r.close();
               } else {
                  String name = p.getTitle().getString();
                  if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                     name = name.substring(0, name.length() - 4);
                  }

                  Packs.Source src = new Packs.Source(id, name, slug(name, slugs), r, false);
                  src.builtIn = !id.startsWith("file/");
                  out.add(src);
               }
            } catch (Exception ex) {
               ItemMixer.LOG.warn("Pack {} lässt sich nicht öffnen", id, ex);
            }
         }
      }

      return out;
   }

   public static Packs.Source vanilla(Minecraft mc) {
      return new Packs.Source("vanilla", "Minecraft", "original", Compat.vanilla(), true);
   }

   public static void close(List<Packs.Source> l) {
      for (Packs.Source s : l) {
         s.close();
      }
   }

   static String slug(String name, Set<String> used) {
      String s = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
      if (s.isEmpty()) {
         s = "pack";
      }

      if (s.length() > 24) {
         s = s.substring(0, 24);
      }

      String r = s;

      for (int i = 2; !used.add(r); i++) {
         r = s + "_" + i;
      }

      return r;
   }

   static Identifier itemFile(Identifier item) {
      return Identifier.fromNamespaceAndPath(item.getNamespace(), "items/" + item.getPath() + ".json");
   }

   static Identifier modelFile(Identifier m) {
      return Identifier.fromNamespaceAndPath(m.getNamespace(), "models/" + m.getPath() + ".json");
   }

   public static Identifier texFile(Identifier t) {
      return Identifier.fromNamespaceAndPath(t.getNamespace(), "textures/" + t.getPath() + ".png");
   }

   static boolean bad(Identifier id) {
      String p = id.getPath();
      return p.isEmpty() || p.contains("..") || p.startsWith("/");
   }

   static JsonObject model(Packs.Source s, Identifier m) {
      return bad(m) ? null : s.json(modelFile(m));
   }

   static Identifier legacy(Identifier t) {
      String p = t.getPath();
      if (p.startsWith("item/")) {
         String n = p.substring(5);
         return Identifier.tryBuild(t.getNamespace(), "textures/items/" + OLD.getOrDefault(n, n) + ".png");
      } else {
         return p.startsWith("block/") ? Identifier.tryBuild(t.getNamespace(), "textures/blocks/" + p.substring(6) + ".png") : null;
      }
   }

   static byte[] png(Packs.Source s, Identifier t) {
      if (bad(t)) {
         return null;
      }

      byte[] b = s.bytes(texFile(t));
      if (b == null && !s.vanilla) {
         Identifier l = legacy(t);
         if (l != null) {
            b = s.bytes(l);
         }
      }

      return b;
   }

   public static Packs.Tex texture(Packs.Source s, Identifier t) {
      if (bad(t)) {
         return null;
      }

      Identifier f = texFile(t);
      byte[] b = s.bytes(f);
      if (b == null && !s.vanilla) {
         f = legacy(t);
         b = f == null ? null : s.bytes(f);
      }

      return b == null ? null : new Packs.Tex(b, s.bytes(Identifier.fromNamespaceAndPath(f.getNamespace(), f.getPath() + ".mcmeta")));
   }

   static void models(JsonElement e, Consumer<String> out) {
      if (e != null) {
         if (e.isJsonObject()) {
            for (Map.Entry<String, JsonElement> x : e.getAsJsonObject().entrySet()) {
               JsonElement v = x.getValue();
               if (isRef(x.getKey(), v)) {
                  out.accept(v.getAsString());
               } else {
                  models(v, out);
               }
            }
         } else if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) {
               models(c, out);
            }
         }
      }
   }

   static void rewriteModels(JsonElement e, UnaryOperator<String> f) {
      if (e != null) {
         if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();

            for (String k : new ArrayList<>(o.keySet())) {
               JsonElement v = o.get(k);
               if (isRef(k, v)) {
                  o.addProperty(k, f.apply(v.getAsString()));
               } else {
                  rewriteModels(v, f);
               }
            }
         } else if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) {
               rewriteModels(c, f);
            }
         }
      }
   }

   private static boolean isRef(String key, JsonElement v) {
      return (key.equals("model") || key.equals("base")) && v.isJsonPrimitive() && v.getAsJsonPrimitive().isString();
   }

   static boolean special(JsonElement e) {
      if (e == null) {
         return false;
      }

      if (e.isJsonObject()) {
         for (Map.Entry<String, JsonElement> x : e.getAsJsonObject().entrySet()) {
            JsonElement v = x.getValue();
            if (x.getKey().equals("type") && v.isJsonPrimitive() && v.getAsString().endsWith("special")) {
               return true;
            }

            if (special(v)) {
               return true;
            }
         }
      } else if (e.isJsonArray()) {
         for (JsonElement c : e.getAsJsonArray()) {
            if (special(c)) {
               return true;
            }
         }
      }

      return false;
   }

   static String sprite(JsonElement v) {
      if (v == null) {
         return null;
      } else if (v.isJsonPrimitive()) {
         return v.getAsString();
      } else {
         return v.isJsonObject() && v.getAsJsonObject().has("sprite") && v.getAsJsonObject().get("sprite").isJsonPrimitive()
            ? v.getAsJsonObject().get("sprite").getAsString()
            : null;
      }
   }

   static Packs.Chain chain(JsonObject def, Packs.Source src, Packs.Source v) {
      Packs.Chain c = new Packs.Chain();
      Deque<Identifier> q = new ArrayDeque<>();
      models(def, sx -> {
         Identifier mx = Identifier.tryParse(sx);
         if (mx != null) {
            q.add(mx);
         }
      });
      Set<Identifier> seen = new HashSet<>();

      while (!q.isEmpty() && seen.size() < 96) {
         Identifier m = q.poll();
         if (seen.add(m) && !bad(m)) {
            JsonObject j = model(src, m);
            if (j == null && src != v) {
               j = model(v, m);
            }

            if (j != null) {
               c.models.add(m);
               JsonElement par = j.get("parent");
               if (par != null && par.isJsonPrimitive()) {
                  Identifier p = Identifier.tryParse(par.getAsString());
                  if (p != null) {
                     q.add(p);
                  }
               }

               JsonElement tx = j.get("textures");
               if (tx != null && tx.isJsonObject()) {
                  JsonObject t = tx.getAsJsonObject();
                  List<String> keys = new ArrayList<>(t.keySet());
                  keys.sort(Comparator.comparingInt(kx -> kx.equals("layer0") ? 0 : (kx.startsWith("layer") ? 1 : (kx.equals("particle") ? 3 : 2))));

                  for (String k : keys) {
                     String s = sprite(t.get(k));
                     if (s != null && !s.startsWith("#")) {
                        Identifier ti = Identifier.tryParse(s);
                        if (ti != null && !c.textures.contains(ti)) {
                           c.textures.add(ti);
                        }
                     }
                  }
               }
            }
         }
      }

      return c;
   }

   static Identifier armorAsset(Item item, Identifier id) {
      if (item.builtInRegistryHolder().areComponentsBound()) {
         try {
            Equippable eq = item.components().get(DataComponents.EQUIPPABLE);
            return eq != null && !eq.assetId().isEmpty() ? eq.assetId().get().identifier() : null;
         } catch (Exception var8) {
         }
      }

      String p = id.getPath();
      String m = null;

      for (String part : new String[]{"_helmet", "_chestplate", "_leggings", "_boots", "_horse_armor"}) {
         if (p.endsWith(part)) {
            m = p.substring(0, p.length() - part.length());
         }
      }

      if (p.equals("elytra")) {
         m = "elytra";
      }

      if (p.equals("wolf_armor")) {
         m = "armadillo_scute";
      }

      if (m == null) {
         return null;
      }

      if (m.equals("golden")) {
         m = "gold";
      }

      if (m.equals("turtle")) {
         m = "turtle_scute";
      }

      return Identifier.tryBuild(id.getNamespace(), m);
   }

   static List<Identifier> armorFiles(Item item, Identifier id, Packs.Source v) {
      List<Identifier> out = new ArrayList<>();
      Identifier a = armorAsset(item, id);
      if (a == null) {
         return out;
      }

      JsonObject j = v.json(Identifier.fromNamespaceAndPath(a.getNamespace(), "equipment/" + a.getPath() + ".json"));
      if (j != null && j.has("layers") && j.get("layers").isJsonObject()) {
         String p = id.getPath();

         for (Map.Entry<String, JsonElement> layer : j.getAsJsonObject("layers").entrySet()) {
            if (layer.getValue().isJsonArray() && fits(p, layer.getKey())) {
               for (JsonElement l : layer.getValue().getAsJsonArray()) {
                  if (l.isJsonObject() && l.getAsJsonObject().has("texture")) {
                     Identifier t = Identifier.tryParse(l.getAsJsonObject().get("texture").getAsString());
                     if (t != null && !bad(t)) {
                        Identifier f = Identifier.tryBuild(t.getNamespace(), "textures/entity/equipment/" + layer.getKey() + "/" + t.getPath() + ".png");
                        if (f != null && !out.contains(f)) {
                           out.add(f);
                        }
                     }
                  }
               }
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static boolean fits(String item, String layer) {
      if (item.endsWith("_leggings")) {
         return layer.equals("humanoid_leggings");
      } else if (item.endsWith("_helmet") || item.endsWith("_chestplate") || item.endsWith("_boots")) {
         return layer.equals("humanoid");
      } else if (item.equals("elytra")) {
         return layer.equals("wings");
      } else if (!layer.equals("humanoid") && !layer.equals("humanoid_leggings") && !layer.equals("wings")) {
         int i = layer.indexOf("_body");
         return i <= 0 || item.contains(layer.substring(0, i));
      } else {
         return false;
      }
   }

   static boolean entityMatch(Identifier item, Identifier file) {
      String p = file.getPath();
      if (p.startsWith("textures/entity/") && !bad(file)) {
         String rest = p.substring("textures/entity/".length());
         String key = item.getPath();
         return rest.contains(key) || key.endsWith("chest") && rest.startsWith("chest/");
      } else {
         return false;
      }
   }

   static Identifier oldArmor(Identifier f) {
      String p = f.getPath();
      String pre = "textures/entity/equipment/";
      if (!p.startsWith(pre)) {
         return null;
      }

      String[] parts = p.substring(pre.length()).split("/", 2);
      if (parts.length < 2) {
         return null;
      }

      String name = parts[1].substring(0, parts[1].length() - 4);
      int layer = parts[0].equals("humanoid") ? 1 : (parts[0].equals("humanoid_leggings") ? 2 : 0);
      return layer == 0 ? null : Identifier.tryBuild(f.getNamespace(), "textures/models/armor/" + name + "_layer_" + layer + ".png");
   }

   static byte[] armorPng(Packs.Source s, Identifier f) {
      byte[] b = s.bytes(f);
      if (b == null && !s.vanilla) {
         Identifier o = oldArmor(f);
         if (o != null) {
            b = s.bytes(o);
         }
      }

      return b;
   }

   public static Packs.Index scan(Packs.Source v, List<Packs.Source> packs) {
      long t0 = System.currentTimeMillis();
      List<Packs.Entry> entries = new ArrayList<>();
      Map<Identifier, JsonObject> vdef = new HashMap<>();
      Map<Identifier, Integer> modelUse = new HashMap<>();

      for (Item item : BuiltInRegistries.ITEM) {
         if (item != Items.AIR) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            JsonObject def = v.json(itemFile(id));
            if (def != null) {
               Packs.Entry e = new Packs.Entry(item, id);
               Packs.Chain c = chain(def, v, v);
               vdef.put(id, def);

               for (Identifier m : c.models) {
                  modelUse.merge(m, 1, Integer::sum);
               }

               e.original = new Packs.Variant(v, c.textures.isEmpty() ? null : c.textures.getFirst(), v);

               try {
                  e.armor.addAll(armorFiles(item, id, v));
               } catch (Exception ex) {
                  ItemMixer.LOG.debug("Rüstung von {} unbekannt", id, ex);
               }

               if (special(def)) {
                  for (Identifier f : v.entityTextures()) {
                     if (entityMatch(id, f)) {
                        e.entity.add(f);
                     }
                  }
               }

               entries.add(e);
            }
         }
      }

      List<Packs.Source> order = new ArrayList<>(packs);
      order.sort(Comparator.comparing(x -> x.builtIn));

      for (Packs.Source p : order) {
         int n = 0;

         for (Packs.Entry e : entries) {
            try {
               Packs.Variant var = changes(e, p, v, vdef.get(e.id), modelUse);
               if (var != null) {
                  e.variants.add(var);
                  n++;
               }
            } catch (Exception ex) {
               ItemMixer.LOG.warn("Item {} in Pack {} nicht lesbar", e.id, p.id, ex);
            }
         }

         ItemMixer.LOG.info("Pack {} ändert {} Items", p.name, n);
      }

      entries.sort(Comparator.comparing(x -> x.block));
      ItemMixer.LOG.info("{} Packs in {} ms gelesen", packs.size(), System.currentTimeMillis() - t0);
      return new Packs.Index(v, packs, entries);
   }

   private static Packs.Variant changes(Packs.Entry e, Packs.Source p, Packs.Source v, JsonObject vdef, Map<Identifier, Integer> modelUse) {
      boolean changed = false;
      JsonObject pdef = p.json(itemFile(e.id));
      if (pdef != null && !pdef.equals(vdef)) {
         changed = true;
      }

      Packs.Chain c = chain(pdef != null ? pdef : vdef, p, v);
      if (!changed) {
         for (Identifier m : c.models) {
            JsonObject pj = model(p, m);
            if (pj != null && !pj.equals(model(v, m))) {
               Integer use = modelUse.get(m);
               if (use == null || use <= 8 || pdef != null) {
                  changed = true;
                  break;
               }
            }
         }
      }

      Identifier preview = null;
      Packs.Source from = v;

      for (Identifier t : c.textures) {
         byte[] pb = png(p, t);
         if (pb != null) {
            byte[] vb = png(v, t);
            if (vb == null || !Arrays.equals(pb, vb)) {
               changed = true;
               preview = t;
               from = p;
               break;
            }
         }
      }

      if (!changed) {
         for (Identifier f : e.armor) {
            byte[] pb = armorPng(p, f);
            if (pb != null && !Arrays.equals(pb, v.bytes(f))) {
               changed = true;
               break;
            }
         }
      }

      if (!changed) {
         for (Identifier f : e.entity) {
            byte[] pb = p.bytes(f);
            if (pb != null && !Arrays.equals(pb, v.bytes(f))) {
               changed = true;
               String q = f.getPath();
               preview = Identifier.tryBuild(f.getNamespace(), q.substring("textures/".length(), q.length() - 4));
               from = p;
               break;
            }
         }
      }

      if (!changed) {
         return null;
      }

      if (preview == null) {
         for (Identifier t : c.textures) {
            if (png(p, t) != null) {
               preview = t;
               from = p;
               break;
            }

            if (png(v, t) != null) {
               preview = t;
               from = v;
               break;
            }
         }
      }

      return new Packs.Variant(p, preview, from);
   }

   static final class Chain {
      final List<Identifier> models = new ArrayList<>();
      final List<Identifier> textures = new ArrayList<>();
   }

   public static final class Entry {
      public final Item item;
      public final Identifier id;
      public final boolean block;
      public Packs.Variant original;
      public final List<Packs.Variant> variants = new ArrayList<>();
      final List<Identifier> armor = new ArrayList<>();
      final List<Identifier> entity = new ArrayList<>();

      Entry(Item item, Identifier id) {
         this.item = item;
         this.id = id;
         this.block = item instanceof BlockItem;
      }

      public Packs.Variant variant(String src) {
         if ("vanilla".equals(src)) {
            return this.original;
         }

         for (Packs.Variant v : this.variants) {
            if (v.src().id.equals(src)) {
               return v;
            }
         }

         return null;
      }
   }

   public static final class Index {
      public final Packs.Source vanilla;
      public final List<Packs.Source> packs;
      public final List<Packs.Entry> entries;
      public final Map<Identifier, Packs.Entry> byId = new HashMap<>();

      Index(Packs.Source vanilla, List<Packs.Source> packs, List<Packs.Entry> entries) {
         this.vanilla = vanilla;
         this.packs = packs;
         this.entries = entries;

         for (Packs.Entry e : entries) {
            this.byId.put(e.id, e);
         }
      }

      public Packs.Source source(String id) {
         if ("vanilla".equals(id)) {
            return this.vanilla;
         }

         for (Packs.Source s : this.packs) {
            if (s.id.equals(id)) {
               return s;
            }
         }

         return null;
      }

      public void close() {
         Packs.close(this.packs);
      }
   }

   public static final class Source {
      public final String id;
      public final String name;
      public final String slug;
      public final boolean vanilla;
      public boolean builtIn;
      final PackResources res;
      private final Map<Identifier, Optional<JsonObject>> json = new HashMap<>();
      private final Map<Identifier, Optional<byte[]>> cache = new HashMap<>();
      private List<Identifier> entity;

      Source(String id, String name, String slug, PackResources res, boolean vanilla) {
         this.id = id;
         this.name = name;
         this.slug = slug;
         this.res = res;
         this.vanilla = vanilla;
      }

      public byte[] bytes(Identifier file) {
         if (!this.vanilla) {
            return this.read(file);
         }

         synchronized (this.cache) {
            Optional<byte[]> o = this.cache.get(file);
            if (o != null) {
               return o.orElse(null);
            }
         }

         byte[] b = this.read(file);
         synchronized (this.cache) {
            this.cache.put(file, Optional.ofNullable(b));
            return b;
         }
      }

      private byte[] read(Identifier file) {
         try {
            IoSupplier<InputStream> s = this.res.getResource(PackType.CLIENT_RESOURCES, file);
            if (s == null) {
               return null;
            }

            try (InputStream in = s.get()) {
               return in.readAllBytes();
            }
         } catch (Exception e) {
            return null;
         }
      }

      public JsonObject json(Identifier file) {
         synchronized (this.json) {
            Optional<JsonObject> o = this.json.get(file);
            if (o != null) {
               return o.orElse(null);
            }
         }

         JsonObject j = null;
         byte[] b = this.bytes(file);
         if (b != null) {
            try {
               String s = new String(b, StandardCharsets.UTF_8);
               if (s.startsWith("\ufeff")) {
                  s = s.substring(1);
               }

               JsonElement e = JsonParser.parseString(s);
               if (e.isJsonObject()) {
                  j = e.getAsJsonObject();
               }
            } catch (Exception var8) {
            }
         }

         synchronized (this.json) {
            this.json.put(file, Optional.ofNullable(j));
            return j;
         }
      }

      synchronized List<Identifier> entityTextures() {
         if (this.entity == null) {
            List<Identifier> l = new ArrayList<>();

            try {
               for (String ns : this.res.getNamespaces(PackType.CLIENT_RESOURCES)) {
                  this.res.listResources(PackType.CLIENT_RESOURCES, ns, "textures/entity", (id, s) -> {
                     if (id.getPath().endsWith(".png")) {
                        l.add(id);
                     }
                  });
               }
            } catch (Exception var4) {
            }

            this.entity = l;
         }

         return this.entity;
      }

      void close() {
         if (!this.vanilla) {
            try {
               this.res.close();
            } catch (Exception var2) {
            }
         }
      }
   }

   public record Tex(byte[] png, byte[] meta) {
   }

   public record Variant(Packs.Source src, Identifier tex, Packs.Source from) {
   }
}
