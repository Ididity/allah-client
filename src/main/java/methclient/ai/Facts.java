package methclient.ai;

import methclient.core.Lang;
import methclient.core.Module;
import methclient.core.Modules;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;

/** Sucht zu einer Frage heraus, was sicher stimmt: Rezepte aus den Spieldateien, Module vom Client und kurze Merksätze. Kleine Sprachmodelle raten so etwas sonst. */
public final class Facts {
   /** Was hinter einem Namen steckt. german: So hat es der Spieler genannt. */
   private record Hit(char kind, String id, boolean german) {
   }

   private static final class Index {
      final Map<String, Hit> names = new HashMap<>();
      final Map<String, List<JsonObject>> recipes = new HashMap<>();
      final Map<String, String> de = new HashMap<>(), en = new HashMap<>();
      final Map<String, List<Integer>> keys = new HashMap<>();
      /** Tiere und Monster nach Namen. */
      final Map<String, String> mobs = new HashMap<>();
      /** Was ein Block fallen lässt, und umgekehrt, woraus man etwas bekommt. */
      final Map<String, Set<String>> drops = new HashMap<>(), from = new HashMap<>();
      final List<String> notes = new ArrayList<>();
   }

   private static final int WORDS = 5;
   /** Wie Spieler die Sachen nennen, wenn sie nicht den Namen aus dem Spiel sagen. */
   private static final String[] ALIAS = {
      "goldapfel=golden_apple", "gapple=golden_apple", "golden apple=golden_apple", "notch apfel=enchanted_golden_apple", "op apfel=enchanted_golden_apple", "zauberapfel=enchanted_golden_apple", "end crystal=end_crystal", "crystal=end_crystal",
      "kristall=end_crystal", "endkristall=end_crystal", "anchor=respawn_anchor", "anker=respawn_anchor", "seelenanker=respawn_anchor", "mace=mace", "totem=totem_of_undying", "obi=obsidian", "obby=obsidian", "elytra=elytra", "elytren=elytra",
      "perle=ender_pearl", "werkbank=crafting_table", "enchanting table=enchanting_table", "verzauberungstisch=enchanting_table", "beacon=beacon", "leuchtfeuer=beacon", "shulker=shulker_box", "shulkerkiste=shulker_box", "netherit=netherite_ingot",
      "netherite=netherite_ingot", "enderkiste=ender_chest", "endertruhe=ender_chest", "ec=ender_chest", "rakete=firework_rocket", "feuerwerk=firework_rocket", "hopper=hopper", "trichter=hopper", "amboss=anvil", "braustand=brewing_stand",
      "bett=white_bed", "bed=white_bed", "tür=oak_door", "door=oak_door", "falltür=oak_trapdoor", "trapdoor=oak_trapdoor", "boot=oak_boat", "boat=oak_boat", "zaun=oak_fence", "fence=oak_fence", "treppe=oak_stairs", "stairs=oak_stairs", "stufe=oak_slab", "slab=oak_slab",
      "knopf=stone_button", "button=stone_button", "druckplatte=stone_pressure_plate", "pressure plate=stone_pressure_plate", "kiste=chest", "wolle=white_wool", "wool=white_wool", "teppich=white_carpet", "carpet=white_carpet", "sign=oak_sign"
   };
   /** Gruppen von Sachen, die im Rezept gleich viel zählen. */
   private static final String[] GROUPS = {
      "planks=Holzbretter=wooden planks", "logs=Baumstämme=logs", "logs_that_burn=Baumstämme=logs", "coals=Kohle oder Holzkohle=coal or charcoal", "stone_crafting_materials=Bruchstein=cobblestone", "stone_tool_materials=Bruchstein=cobblestone",
      "wooden_tool_materials=Holzbretter=wooden planks", "iron_tool_materials=Eisenbarren=iron ingots", "gold_tool_materials=Goldbarren=gold ingots", "diamond_tool_materials=Diamanten=diamonds", "copper_tool_materials=Kupferbarren=copper ingots",
      "netherite_tool_materials=Netheritbarren=netherite ingot", "wooden_slabs=Holzstufen=wooden slabs", "wool=Wolle=wool", "eggs=Ei=egg", "leaves=Laub=leaves", "sand=Sand=sand", "soul_fire_base_blocks=Seelensand oder Seelenerde=soul sand or soul soil"
   };
   private static volatile Index index;

   private Facts() {
   }

   private static String fold(String s) {
      return s.toLowerCase(Locale.ROOT).replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace("ß", "ss").replace('é', 'e');
   }

   static String stem(String w) {
      return Book.stem(w);
   }

   static List<String> stems(String s) {
      List<String> l = new ArrayList<>();
      for (String w : fold(s).split("[^\\p{L}\\p{N}]+")) {
         if (!w.isEmpty()) {
            l.add(stem(w));
         }
      }

      return l;
   }

   static String key(String s) {
      return String.join("", stems(s));
   }

   /** Lädt Namen, Rezepte und Merksätze. Dauert beim ersten Mal kurz, darum nie auf dem Spiel-Thread. */
   private static synchronized Index index() {
      if (index == null) {
         Index i = new Index();
         lang(i.en, "en_us");
         lang(i.de, "de_de");
         for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals("minecraft") && !id.getPath().equals("air")) {
               name(i, i.en, id, false);
               name(i, i.de, id, true);
            }
         }

         for (String a : ALIAS) {
            int e = a.indexOf('=');
            i.names.put(key(a.substring(0, e)), new Hit('i', a.substring(e + 1), true));
         }

         try {
            recipes(i);
         } catch (RuntimeException e) {
            // dann eben ohne Rezepte
         }

         for (Identifier id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            for (Map<String, String> l : List.of(i.de, i.en)) {
               String n = l.get("entity.minecraft." + id.getPath());
               if (n != null && id.getNamespace().equals("minecraft")) {
                  i.mobs.putIfAbsent(key(n), id.getPath());
               }
            }
         }

         try {
            drops(i);
         } catch (RuntimeException e) {
            // dann kennt er nur die Blöcke selbst
         }

         notes(i);
         index = i;
      }

      return index;
   }

   private static void name(Index i, Map<String, String> lang, Identifier id, boolean german) {
      String n = lang.get("item.minecraft." + id.getPath());
      n = n == null ? lang.get("block.minecraft." + id.getPath()) : n;
      if (n != null) {
         i.names.putIfAbsent(key(n), new Hit('i', id.getPath(), german));
      }
   }

   private static void lang(Map<String, String> to, String code) {
      try {
         for (net.minecraft.server.packs.resources.Resource r : Minecraft.getInstance().getResourceManager().getResourceStack(Identifier.withDefaultNamespace("lang/" + code + ".json"))) {
            try (InputStreamReader in = new InputStreamReader(r.open(), StandardCharsets.UTF_8)) {
               JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
               for (String k : o.keySet()) {
                  if ((k.startsWith("item.minecraft.") || k.startsWith("block.minecraft.") || k.startsWith("entity.minecraft.")) && k.indexOf('.', 17) < 0) {
                     to.put(k, o.get(k).getAsString());
                  }
               }
            }
         }
      } catch (IOException | RuntimeException e) {
         // diese Sprache fehlt eben
      }
   }

   private static PackResources files() {
      //#if >=26.3
      return Minecraft.getInstance().getVanillaPackResources().fullResources();
      //#else
      return Minecraft.getInstance().getVanillaPackResources();
      //#endif
   }

   private static JsonObject read(IoSupplier<InputStream> s) {
      if (s != null) {
         try (InputStreamReader in = new InputStreamReader(s.get(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
         } catch (IOException | RuntimeException e) {
            // kaputt oder etwas ganz anderes
         }
      }

      return null;
   }

   private static void recipes(Index i) {
      files().listResources(PackType.SERVER_DATA, "minecraft", "recipe", (id, s) -> {
         JsonObject o = read(s);
         String r = o == null ? null : result(o);
         if (r != null) {
            i.recipes.computeIfAbsent(r, k -> new ArrayList<>()).add(o);
         }
      });
      for (List<JsonObject> l : i.recipes.values()) {
         l.sort(java.util.Comparator.comparingInt(o -> order(o) + (packed(o) ? 10 : 0)));
      }
   }

   private static void drops(Index i) {
      files().listResources(PackType.SERVER_DATA, "minecraft", "loot_table/blocks", (id, s) -> {
         JsonObject o = read(s);
         if (o != null) {
            String b = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace(".json", "");
            Set<String> l = new LinkedHashSet<>();
            names(o, l);
            i.drops.put(b, l);
            for (String x : l) {
               i.from.computeIfAbsent(x, k -> new LinkedHashSet<>()).add(b);
            }
         }
      });
   }

   /** Alle Items, die irgendwo in dieser Beutetabelle stehen. */
   private static void names(JsonElement e, Set<String> to) {
      if (e.isJsonArray()) {
         e.getAsJsonArray().forEach(x -> names(x, to));
      } else if (e.isJsonObject()) {
         JsonObject o = e.getAsJsonObject();
         if (o.has("type") && o.has("name") && o.get("type").getAsString().endsWith("item") && o.get("name").isJsonPrimitive()) {
            to.add(path(o.get("name").getAsString()));
         }

         o.entrySet().forEach(x -> names(x.getValue(), to));
      }
   }

   /** Der Name aus dem Spiel oder wie ihn Spieler nennen, als id. null: gibt es nicht. */
   static String id(String name) {
      Hit h = index().names.get(key(name));
      return h == null ? null : h.id;
   }

   static String mob(String name) {
      return index().mobs.get(key(name));
   }

   static Set<String> drops(String block) {
      return index().drops.getOrDefault(block, Set.of());
   }

   /** Aus welchen Blöcken man das bekommt. Nichts mit Inhalt, sonst wären bei Obsidian auch Enderkisten dabei. */
   static Set<String> sources(String item) {
      Set<String> l = new LinkedHashSet<>(index().from.getOrDefault(item, Set.of()));
      l.removeIf(b -> {
         Identifier id = Identifier.withDefaultNamespace(b);
         return !BuiltInRegistries.BLOCK.containsKey(id) || BuiltInRegistries.BLOCK.getValue(id).defaultBlockState().hasBlockEntity();
      });
      return l;
   }

   /** Trägt ins Wörterbuch ein, was es an Items, Blöcken und Mobs gibt. */
   static void fill(Book b) {
      Index i = index();
      i.names.forEach((k, h) -> b.items.put(k, h.id));
      b.mobs.putAll(i.mobs);
      i.recipes.forEach((id, l) -> {
         if (l.stream().anyMatch(o -> (order(o) == 0 || order(o) == 2) && !packed(o))) {
            b.craftable.add(id);
         }
      });
      b.minable.addAll(i.from.keySet());
      b.minable.addAll(i.drops.keySet());
   }

   /** Alle Rezepte für die Werkbank oder das Inventar, das einfachste zuerst. */
   static List<JsonObject> crafts(String id) {
      return index().recipes.getOrDefault(id, List.of()).stream().filter(o -> (order(o) == 0 || order(o) == 2) && !packed(o)).toList();
   }

   static String name(String id, boolean german) {
      return name(index(), id, german);
   }

   /** Sind Namen und Rezepte schon eingelesen? */
   public static boolean ready() {
      return index != null;
   }

   private static String type(JsonObject o) {
      return o.has("type") ? path(o.get("type").getAsString()) : "";
   }

   private static String path(String id) {
      return id.substring(id.indexOf(':') + 1);
   }

   private static int order(JsonObject o) {
      return switch (type(o)) {
         case "crafting_shaped" -> 0;
         case "smithing_transform" -> 1;
         case "crafting_shapeless" -> 2;
         case "smelting" -> 3;
         default -> 9;
      };
   }

   /** Nur umgepackt, zum Beispiel ein Block in neun Barren: Danach fragt selten jemand. */
   private static boolean packed(JsonObject o) {
      int in = 0;
      Set<String> kinds = new java.util.HashSet<>();
      if (o.has("pattern") && o.has("key")) {
         for (JsonElement r : o.getAsJsonArray("pattern")) {
            in += r.getAsString().replace(" ", "").length();
         }

         kinds.addAll(o.getAsJsonObject("key").keySet());
      } else if (o.has("ingredients")) {
         for (JsonElement e : o.getAsJsonArray("ingredients")) {
            in++;
            kinds.add(e.toString());
         }
      }

      JsonObject r = o.getAsJsonObject("result");
      int out = r.has("count") ? r.get("count").getAsInt() : 1;
      return kinds.size() == 1 && (in == 9 && out == 1 || in == 1 && out == 9);
   }

   private static String result(JsonObject o) {
      if (order(o) > 3 || !o.has("result") || !o.get("result").isJsonObject() || !o.getAsJsonObject("result").has("id")) {
         return null;
      }

      return path(o.getAsJsonObject("result").get("id").getAsString());
   }

   private static void notes(Index i) {
      try (InputStream in = Facts.class.getResourceAsStream("/assets/methclient/ki/wissen.txt"); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
         for (String l; (l = r.readLine()) != null; ) {
            int e = l.indexOf('|');
            if (e > 0 && !l.startsWith("//")) {
               for (String k : l.substring(0, e).split(",")) {
                  if (!k.isBlank()) {
                     i.keys.computeIfAbsent(key(k), x -> new ArrayList<>()).add(i.notes.size());
                  }
               }

               i.notes.add(l.substring(e + 1).strip());
            }
         }
      } catch (IOException | RuntimeException e) {
         // dann eben ohne Merksätze
      }
   }

   /** Alles Passende zu dieser Frage, eine Zeile je Punkt. Leer: nichts gefunden. */
   public static String find(String question) {
      Index i = index();
      Map<String, Module> mods = modules();
      List<String> w = stems(question);
      Set<String> out = new LinkedHashSet<>(), late = new LinkedHashSet<>();
      boolean[] used = new boolean[w.size()];
      for (int n = Math.min(WORDS, w.size()); n > 0; n--) {
         for (int a = 0; a + n <= w.size(); a++) {
            String k = String.join("", w.subList(a, a + n));
            for (int x : i.keys.getOrDefault(k, List.of())) {
               out.add(i.notes.get(x));
            }

            if (free(used, a, n)) {
               Module m = mods.get(k);
               // "Wie crafte ich ..." meint nicht den Block Crafter
               Hit h = n == 1 && w.size() > 2 && CRAFT.contains(k) ? null : i.names.get(k);
               if (m != null) {
                  out.add(tell(m));
                  java.util.Arrays.fill(used, a, a + n, true);
               } else if (h != null) {
                  // Kurze Wörter wie Ei oder Ton stecken oft zufällig im Satz, die Rezepte dazu kommen zuletzt
                  (k.length() > 4 ? out : late).addAll(recipes(i, h));
                  java.util.Arrays.fill(used, a, a + n, true);
               }
            }
         }
      }

      out.addAll(late);
      StringBuilder b = new StringBuilder();
      for (String s : out) {
         if (b.length() + s.length() > 1500) {
            break;
         }

         b.append("- ").append(s).append('\n');
      }

      return b.toString();
   }

   /** Wörter um den Namen herum, wenn jemand nur nach einem Rezept fragt. */
   private static final Set<String> ASK = Set.copyOf(stems("wie was baue bau bauen baut baust man ich du wir crafte craften craftet craftest crafting mache machen macht machst mach stelle stellt stellen her hin herstellen herstellt "
      + "ein eine einen einem eines der die das den dem rezept rezepte rezeptur für fuer von vom brauche brauchst braucht brauchen brauch kann kannst können bitte mal mir sag sage zeig zeige erklär erkläre eigentlich nochmal noch jetzt "
      + "in minecraft und denn zum zur geht bekomme kriege how do does you i to craft make build create a an the recipe for of what is whats need please can me tell show"));
   /** Eins davon muss dabei sein, sonst ging es um etwas anderes. */
   private static final Set<String> CRAFT = Set.copyOf(stems("baue bau bauen baut baust crafte craften craftet craftest crafting craft mache machen macht machst make build create herstellen herstellt stelle stellt rezept rezepte rezeptur recipe"));

   /** Wollte jemand nur wissen, wie man eine Sache baut? Dann genau das Rezept, zum Vorlesen. Sonst null. */
   public static String recipe(String question, boolean german) {
      List<String> w = stems(question);
      if (w.size() > 14 || w.stream().noneMatch(CRAFT::contains)) {
         return null;
      }

      Index i = index();
      for (int n = Math.min(WORDS, w.size()); n > 0; n--) {
         for (int a = 0; a + n <= w.size(); a++) {
            Hit h = i.names.get(String.join("", w.subList(a, a + n)));
            if (h == null || !i.recipes.containsKey(h.id)) {
               continue;
            }

            List<String> rest = new ArrayList<>(w.subList(0, a));
            rest.addAll(w.subList(a + n, w.size()));
            if (rest.stream().noneMatch(CRAFT::contains) || !ASK.containsAll(rest)) {
               continue;
            }

            JsonObject o = i.recipes.get(h.id).get(0);
            return name(i, h.id, german) + ": " + recipe(i, o, german);
         }
      }

      return null;
   }

   private static boolean free(boolean[] used, int a, int n) {
      for (int k = a; k < a + n; k++) {
         if (used[k]) {
            return false;
         }
      }

      return true;
   }

   static Map<String, Module> modules() {
      Map<String, Module> l = new HashMap<>();
      for (Module m : Modules.ALL) {
         l.put(key(m.name), m);
         l.putIfAbsent(key(m.title()), m);
      }

      return l;
   }

   private static String tell(Module m) {
      return "Modul " + m.title() + " im Meth Client: " + m.text() + (m.switchable ? m.enabled() ? " (gerade an)" : " (gerade aus)" : "");
   }

   private static List<String> recipes(Index i, Hit h) {
      List<String> l = new ArrayList<>();
      Set<String> kinds = new LinkedHashSet<>();
      for (JsonObject o : i.recipes.getOrDefault(h.id, List.of())) {
         if (l.size() < 3 && (kinds.add(type(o)) || l.size() < 2)) {
            l.add("Rezept " + name(i, h.id, h.german) + ": " + recipe(i, o, h.german));
         }
      }

      return l;
   }

   private static String name(Index i, String id, boolean german) {
      String n = null;
      for (Map<String, String> m : german ? List.of(i.de, i.en) : List.of(i.en, i.de)) {
         n = n == null ? m.get("item.minecraft." + id) : n;
         n = n == null ? m.get("block.minecraft." + id) : n;
      }

      return n == null ? id.replace('_', ' ') : n;
   }

   private static String part(Index i, JsonElement e, boolean german) {
      if (e.isJsonArray()) {
         Set<String> l = new LinkedHashSet<>();
         for (JsonElement x : e.getAsJsonArray()) {
            if (l.size() < 4) {
               l.add(part(i, x, german));
            }
         }

         return String.join(german ? " oder " : " or ", l);
      }

      if (e.isJsonObject()) {
         JsonObject o = e.getAsJsonObject();
         return o.has("item") ? part(i, o.get("item"), german) : (o.has("tag") ? group(i, path(o.get("tag").getAsString()), german) : "?");
      }

      String s = e.getAsString();
      return s.startsWith("#") ? group(i, path(s), german) : name(i, path(s), german);
   }

   private static String group(Index i, String tag, boolean german) {
      for (String g : GROUPS) {
         String[] p = g.split("=");
         if (p[0].equals(tag)) {
            return p[german ? 1 : 2];
         }
      }

      JsonObject o = read(files().getResource(PackType.SERVER_DATA, Identifier.withDefaultNamespace("tags/item/" + tag + ".json")));
      if (o == null || !o.has("values")) {
         return tag.replace('_', ' ');
      }

      JsonArray v = new JsonArray();
      for (JsonElement x : o.getAsJsonArray("values")) {
         if (v.size() < 3 && x.isJsonPrimitive()) {
            v.add(x);
         }
      }

      return part(i, v, german);
   }

   private static String recipe(Index i, JsonObject o, boolean german) {
      String t = type(o);
      StringBuilder b = new StringBuilder();
      if (t.equals("crafting_shaped")) {
         JsonObject key = o.getAsJsonObject("key");
         Map<String, Integer> count = new LinkedHashMap<>();
         List<List<String>> rows = new ArrayList<>();
         for (JsonElement r : o.getAsJsonArray("pattern")) {
            List<String> row = new ArrayList<>();
            for (char c : r.getAsString().toCharArray()) {
               JsonElement e = key.get(String.valueOf(c));
               String n = e == null ? (german ? "leer" : "empty") : part(i, e, german);
               row.add(n);
               if (e != null) {
                  count.merge(n, 1, Integer::sum);
               }
            }

            rows.add(row);
         }

         sum(b, count, german);
         b.append(". ").append(rows(rows, count.size(), german));
      } else if (t.equals("crafting_shapeless")) {
         Map<String, Integer> count = new LinkedHashMap<>();
         for (JsonElement e : o.getAsJsonArray("ingredients")) {
            count.merge(part(i, e, german), 1, Integer::sum);
         }

         sum(b, count, german);
         b.append(german ? ", Anordnung egal" : ", in any order");
      } else if (t.equals("smelting")) {
         b.append(part(i, o.get("ingredient"), german)).append(german ? " im Ofen schmelzen" : " smelted in a furnace");
      } else {
         b.append(german ? "am Schmiedetisch: " : "at a smithing table: ");
         for (String k : new String[]{"template", "base", "addition"}) {
            if (o.has(k)) {
               b.append(b.toString().endsWith(": ") ? "" : " + ").append(part(i, o.get(k), german));
            }
         }
      }

      JsonObject r = o.getAsJsonObject("result");
      int n = r.has("count") ? r.get("count").getAsInt() : 1;
      return b + (n > 1 ? (german ? ". Ergibt " : ". Makes ") + n : "") + ".";
   }

   /** Wo was hinkommt, so wie man es sagen würde. */
   private static String rows(List<List<String>> rows, int kinds, boolean german) {
      String none = german ? "leer" : "empty";
      if (kinds == 1 && rows.stream().noneMatch(r -> r.contains(none))) {
         int h = rows.size(), w = rows.get(0).size();
         return h * w == 1 ? (german ? "Einfach hineinlegen" : "Just put it in") : h == 3 && w == 3 ? (german ? "Alle neun Felder voll" : "Fill all nine slots")
            : (german ? w + " nebeneinander" + (h > 1 ? " und " + h + " übereinander" : "") : w + " wide" + (h > 1 ? " and " + h + " high" : ""));
      }

      String[] at = rows.size() == 1 ? new String[]{german ? "Nebeneinander" : "Side by side"} : rows.size() == 2 ? new String[]{german ? "Oben" : "Top", german ? "darunter" : "below"}
         : new String[]{german ? "Oben" : "Top", german ? "in der Mitte" : "middle", german ? "unten" : "bottom"};
      List<String> l = new ArrayList<>();
      for (int i = 0; i < rows.size(); i++) {
         List<String> r = rows.get(i);
         String first = r.get(0);
         boolean same = r.stream().allMatch(first::equals);
         String s = r.size() == 1 ? first : same ? r.size() + (german ? " mal " : " times ") + first
            : r.size() == 3 && first.equals(none) && r.get(2).equals(none) ? (german ? "nur im mittleren Feld " : "only the center slot ") + r.get(1) : String.join(", ", r);
         l.add(at[Math.min(i, at.length - 1)] + (rows.size() == 1 ? ": " : " ") + s);
      }

      return String.join("; ", l);
   }

   private static void sum(StringBuilder b, Map<String, Integer> count, boolean german) {
      int k = 0;
      for (Map.Entry<String, Integer> e : count.entrySet()) {
         b.append(k == 0 ? "" : (k == count.size() - 1 ? (german ? " und " : " and ") : ", ")).append(e.getValue()).append(german ? " mal " : " ").append(e.getKey());
         k++;
      }
   }

   /** Fertig zum Vorladen im Hintergrund. */
   public static void warm() {
      index();
   }

   static boolean german() {
      return Lang.german();
   }
}
