package methodclient.mixer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;

public final class Builder {
   public static final String MARKER = "itemmixer.json";
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

   private Builder() {
   }

   public static Builder.Result build(Packs.Index idx, String name, Map<Identifier, String> choices, Path dir) throws IOException {
      String folder = Config.cleanName(name);
      Path out = dir.resolve(folder);
      if (Files.exists(out) && !Files.exists(out.resolve("itemmixer.json"))) {
         throw new IOException("Es gibt schon einen Pack „" + folder + "“, der nicht vom Item Mixer ist. Nimm einen anderen Namen.");
      }

      Builder.Out files = new Builder.Out();
      List<String> notes = new ArrayList<>();
      List<Packs.Variant> icons = new ArrayList<>();
      int n = 0;

      for (Entry<Identifier, String> c : new TreeMap<>(choices).entrySet()) {
         Packs.Entry e = idx.byId.get(c.getKey());
         Packs.Source s = idx.source(c.getValue());
         if (e != null && s != null) {
            if (new Builder.ItemWriter(idx.vanilla, s, files).write(e)) {
               n++;
            }

            Packs.Variant v = e.variant(s.id);
            if (v != null && v.tex() != null && icons.size() < 4 && !s.vanilla) {
               icons.add(v);
            }
         } else {
            notes.add(c.getKey().toString());
         }
      }

      if (n == 0) {
         throw new IOException("Keins der gewählten Items ließ sich übernehmen.");
      }

      files.put("pack.mcmeta", GSON.toJson(meta(n)).getBytes(StandardCharsets.UTF_8));
      JsonObject mark = new JsonObject();
      mark.addProperty("name", folder);
      JsonObject ch = new JsonObject();
      new TreeMap<>(choices).forEach((k, v) -> ch.addProperty(k.toString(), v));
      mark.add("choices", ch);
      files.put("itemmixer.json", GSON.toJson(mark).getBytes(StandardCharsets.UTF_8));
      Files.createDirectories(dir);
      Path tmp = dir.resolve(folder + ".itemmixer-neu");
      deleteTree(tmp);
      Files.createDirectories(tmp);

      for (Entry<String, byte[]> f : files.files.entrySet()) {
         Path p = tmp.resolve(f.getKey()).normalize();
         if (p.startsWith(tmp)) {
            Files.createDirectories(p.getParent());
            Files.write(p, f.getValue());
         }
      }

      icon(icons, tmp.resolve("pack.png"));
      deleteTree(out);

      try {
         Files.move(tmp, out);
      } catch (IOException ex) {
         copyTree(tmp, out);
         deleteTree(tmp);
      }

      ItemMixer.LOG.info("Pack {} gebaut: {} Items, {} Dateien", folder, n, files.files.size());
      return new Builder.Result(folder, "file/" + folder, n, notes);
   }

   static JsonObject meta(int n) {
      PackFormat f = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES);
      JsonObject pack = new JsonObject();
      pack.addProperty("description", "Item Mixer: " + n + (n == 1 ? " Item" : " Items"));
      if (f.major() <= PackFormat.lastPreMinorVersion(PackType.CLIENT_RESOURCES)) {
         pack.addProperty("pack_format", f.major());
      }

      pack.addProperty("min_format", f.major());
      pack.addProperty("max_format", f.major());
      JsonObject root = new JsonObject();
      root.add("pack", pack);
      return root;
   }

   static byte[] json(JsonElement e) {
      return GSON.toJson(e).getBytes(StandardCharsets.UTF_8);
   }

   static void icon(List<Packs.Variant> vs, Path file) {
      if (!vs.isEmpty()) {
         try (NativeImage img = new NativeImage(64, 64, true)) {
            int cells = vs.size() == 1 ? 1 : 2;
            int size = 64 / cells;

            for (int k = 0; k < vs.size(); k++) {
               Packs.Tex tx = Packs.texture(vs.get(k).from(), vs.get(k).tex());
               if (tx != null) {
                  try (NativeImage src = NativeImage.read(Format.RGBA, new ByteArrayInputStream(tx.png()))) {
                     int s = Math.min(src.getWidth(), src.getHeight());
                     int ox = k % cells * size;
                     int oy = k / cells * size;

                     for (int y = 0; y < size; y++) {
                        for (int x = 0; x < size; x++) {
                           img.setPixel(ox + x, oy + y, src.getPixel(x * s / size, y * s / size));
                        }
                     }
                  }
               }
            }

            img.writeToFile(file);
         } catch (Exception ex) {
            ItemMixer.LOG.warn("Pack-Bild ließ sich nicht bauen", ex);
         }
      }
   }

   static void deleteTree(Path p) throws IOException {
      if (Files.exists(p)) {
         try (Stream<Path> w = Files.walk(p)) {
            for (Path x : w.sorted(Comparator.reverseOrder()).toList()) {
               Files.deleteIfExists(x);
            }
         }
      }
   }

   static void copyTree(Path from, Path to) throws IOException {
      try (Stream<Path> w = Files.walk(from)) {
         for (Path x : w.toList()) {
            Path t = to.resolve(from.relativize(x).toString());
            if (Files.isDirectory(x)) {
               Files.createDirectories(t);
            } else {
               Files.createDirectories(t.getParent());
               Files.copy(x, t, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      }
   }

   static final class ItemWriter {
      private final Packs.Source v;
      private final Packs.Source s;
      private final Builder.Out out;
      private final String slug;
      private final Deque<Identifier> queue = new ArrayDeque<>();
      private final Set<Identifier> done = new HashSet<>();

      ItemWriter(Packs.Source v, Packs.Source s, Builder.Out out) {
         this.v = v;
         this.s = s;
         this.out = out;
         this.slug = s.slug;
      }

      boolean write(Packs.Entry e) {
         Identifier x = e.id;
         JsonObject def = this.s.vanilla ? null : this.s.json(Packs.itemFile(x));
         if (def == null) {
            def = this.v.json(Packs.itemFile(x));
         }

         if (def == null) {
            return false;
         }

         def = def.deepCopy();
         Packs.rewriteModels(def, this::model);
         this.out.put("assets/" + x.getNamespace() + "/items/" + x.getPath() + ".json", Builder.json(def));

         while (!this.queue.isEmpty()) {
            this.writeModel(this.queue.poll());
         }

         if (!this.s.vanilla && Packs.special(def)) {
            this.entity(x);
         }

         this.armor(e);
         return true;
      }

      private String model(String ref) {
         Identifier m = Identifier.tryParse(ref);
         if (m == null || Packs.bad(m)) {
            return ref;
         }

         if (Packs.model(this.s, m) == null && Packs.model(this.v, m) == null) {
            return ref;
         }

         if (this.done.add(m)) {
            this.queue.add(m);
         }

         return "itemmixer:" + this.slug + "/" + m.getNamespace() + "/" + m.getPath();
      }

      private void writeModel(Identifier m) {
         JsonObject j = Packs.model(this.s, m);
         if (j == null) {
            j = Packs.model(this.v, m);
         }

         if (j != null) {
            j = j.deepCopy();
            JsonElement par = j.get("parent");
            if (par != null && par.isJsonPrimitive()) {
               j.addProperty("parent", this.model(par.getAsString()));
            }

            JsonElement tx = j.get("textures");
            if (tx != null && tx.isJsonObject()) {
               JsonObject t = tx.getAsJsonObject();

               for (String k : new ArrayList<>(t.keySet())) {
                  JsonElement val = t.get(k);
                  if (val.isJsonPrimitive()) {
                     t.addProperty(k, this.texture(val.getAsString()));
                  } else if (val.isJsonObject() && val.getAsJsonObject().has("sprite") && val.getAsJsonObject().get("sprite").isJsonPrimitive()) {
                     val.getAsJsonObject().addProperty("sprite", this.texture(val.getAsJsonObject().get("sprite").getAsString()));
                  }
               }
            }

            this.out.put("assets/itemmixer/models/" + this.slug + "/" + m.getNamespace() + "/" + m.getPath() + ".json", Builder.json(j));
         }
      }

      private String texture(String ref) {
         if (ref.startsWith("#")) {
            return ref;
         }

         Identifier t = Identifier.tryParse(ref);
         if (t != null && !Packs.bad(t)) {
            Packs.Tex tx = Packs.texture(this.s, t);
            boolean own = tx != null;
            if (tx == null && !this.s.vanilla) {
               tx = Packs.texture(this.v, t);
            }

            if (tx == null) {
               return ref;
            }

            String p = t.getPath();
            int i = p.indexOf(47);
            String first = i > 0 ? p.substring(0, i) : "";
            if (!first.equals("item") && !first.equals("block")) {
               if (own && !this.s.vanilla) {
                  String file = "assets/" + t.getNamespace() + "/textures/" + p + ".png";
                  this.out.shared(file, tx.png(), 2);
                  if (tx.meta() != null) {
                     this.out.shared(file + ".mcmeta", tx.meta(), 2);
                  }
               }

               return ref;
            } else {
               String np = first + "/itemmixer/" + this.slug + "/" + p.substring(i + 1);
               String file = "assets/" + t.getNamespace() + "/textures/" + np + ".png";
               this.out.put(file, tx.png());
               if (tx.meta() != null) {
                  this.out.put(file + ".mcmeta", tx.meta());
               }

               return t.getNamespace() + ":" + np;
            }
         } else {
            return ref;
         }
      }

      private void entity(Identifier x) {
         for (Identifier f : this.s.entityTextures()) {
            if (Packs.entityMatch(x, f)) {
               byte[] b = this.s.bytes(f);
               if (b != null) {
                  String file = "assets/" + f.getNamespace() + "/" + f.getPath();
                  this.out.shared(file, b, 2);
                  byte[] meta = this.s.bytes(Identifier.fromNamespaceAndPath(f.getNamespace(), f.getPath() + ".mcmeta"));
                  if (meta != null) {
                     this.out.shared(file + ".mcmeta", meta, 2);
                  }
               }
            }
         }
      }

      private void armor(Packs.Entry e) {
         for (Identifier f : e.armor) {
            byte[] b = this.s.vanilla ? this.v.bytes(f) : Packs.armorPng(this.s, f);
            if (b != null) {
               this.out.shared("assets/" + f.getNamespace() + "/" + f.getPath(), b, this.s.vanilla ? 1 : 2);
            }
         }
      }
   }

   static final class Out {
      final Map<String, byte[]> files = new TreeMap<>();
      private final Map<String, Integer> level = new HashMap<>();

      void put(String path, byte[] data) {
         this.files.put(path, data);
         this.level.put(path, 3);
      }

      void shared(String path, byte[] data, int lvl) {
         Integer old = this.level.get(path);
         if (old == null || old <= lvl) {
            this.files.put(path, data);
            this.level.put(path, lvl);
         }
      }
   }

   public record Result(String folder, String packId, int items, List<String> notes) {
   }
}
