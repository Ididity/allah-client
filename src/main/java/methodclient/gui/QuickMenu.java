package methodclient.gui;

import methodclient.MethodClient;
import methodclient.core.Category;
import methodclient.core.Config;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.render.Draw;
import methodclient.render.Icons;
import methodclient.render.Path;
import methodclient.render.Theme;
import methodclient.util.Favorites;
import methodclient.mixer.MixerScreen;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Übersicht auf der Raute-Taste: Werkzeuge, Favoriten und alle Module als Kacheln. Ein Klick öffnet das Modul im großen Menü. */
public class QuickMenu extends UiScreen {
   private static final Draw.Font B = Draw.Font.BODY;
   private static final Draw.Font S = Draw.Font.SMALL;
   private static final Draw.Font N = Draw.Font.NAME;
   private static final float TILE = 34.0F;
   private static final float STEP = TILE + 5.0F;
   private static final float GAP = 10.0F;
   private static final float HEAD = 32.0F;
   private static final int FEW = 6;
   private static final Category[] ORDER = {
      Category.COMBAT, Category.CRYSTAL, Category.MACRO, Category.MOVEMENT, Category.WORLD, Category.RENDER,
      Category.HUD, Category.BARITONE, Category.CLIENT, Category.MINIGAMES
   };
   private static final Set<Category> OPENED = EnumSet.noneOf(Category.class);
   private final Map<String, ItemStack> icons = new HashMap<>();
   private final TextBox search = new TextBox(60);
   private final Scroll scroll = new Scroll();
   private List<Module> found = List.of();
   private String foundFor;
   private int sel;
   private int cols = 3;
   private boolean first = true;

   /** Name im Modul (klein geschrieben) und das passende Item. Das erste, das passt, gilt. */
   private static final String[][] ITEMS = {
      {"totem", "totem_of_undying"}, {"pop counter", "totem_of_undying"}, {"nebenhand", "totem_of_undying"}, {"crystal", "end_crystal"},
      {"t-tap", "end_crystal"}, {"dtap", "end_crystal"}, {"anchor", "respawn_anchor"}, {"bett", "red_bed"}, {"mace", "mace"},
      {"smash", "mace"}, {"stun slam", "mace"}, {"lunge", "netherite_spear"}, {"shield", "shield"}, {"block-", "grass_block"}, {"auto block", "shield"},
      {"elytra", "elytra"}, {"rakete", "firework_rocket"}, {"boat", "oak_boat"}, {"perle", "ender_pearl"}, {"pearl", "ender_pearl"},
      {"crossbow", "crossbow"}, {"bow", "bow"}, {"bogen", "bow"}, {"pfeil", "arrow"}, {"geschoss", "arrow"}, {"trajector", "arrow"},
      {"crosshair", "target"}, {"web", "cobweb"}, {"xp", "experience_bottle"}, {"enchant", "enchanted_book"}, {"pot", "splash_potion"},
      {"effekte", "potion"}, {"heal", "golden_apple"}, {"fast use", "golden_apple"}, {"armor", "netherite_chestplate"}, {"rüstung", "netherite_chestplate"},
      {"d-hand", "netherite_sword"}, {"box", "obsidian"}, {"surround", "obsidian"}, {"löcher", "obsidian"}, {"loch", "obsidian"}, {"hole", "obsidian"},
      {"tnt", "tnt_minecart"}, {"trap", "cobweb"}, {"wind", "wind_charge"}, {"clutch", "water_bucket"}, {"wasser", "water_bucket"}, {"swim", "trident"},
      {"fish", "fishing_rod"}, {"mine", "netherite_pickaxe"}, {"break", "netherite_pickaxe"}, {"nuker", "netherite_pickaxe"}, {"tool", "iron_pickaxe"},
      {"werkzeug", "iron_pickaxe"}, {"x-ray", "diamond_ore"}, {"place", "bricks"}, {"scaffold", "scaffolding"}, {"litematica", "bricks"},
      {"zucht", "wheat"}, {"farm", "wheat_seeds"}, {"schere", "shears"}, {"fackel", "torch"}, {"licht", "torch"}, {"fullbright", "glowstone"},
      {"lava", "lava_bucket"}, {"löschen", "water_bucket"}, {"chest", "chest"}, {"storage", "chest"}, {"lager", "chest"}, {"inv", "chest"}, {"refill", "hopper"},
      {"item-", "bundle"}, {"cleaner", "cactus"}, {"spawner", "spawner"}, {"mob", "zombie_head"}, {"tag", "name_tag"}, {"name", "name_tag"},
      {"log", "oak_door"}, {"reconnect", "oak_door"}, {"nachricht", "writable_book"}, {"chat", "writable_book"}, {"notiz", "writable_book"},
      {"protokoll", "writable_book"}, {"freunde", "player_head"}, {"spieler", "player_head"}, {"gegner", "armor_stand"}, {"figur", "armor_stand"},
      {"vanish", "ender_eye"}, {"esp", "ender_eye"}, {"freecam", "ender_eye"}, {"free look", "ender_eye"}, {"kamera", "spyglass"}, {"zoom", "spyglass"},
      {"kompass", "compass"}, {"weg", "compass"}, {"gehen", "compass"}, {"radar", "recovery_compass"}, {"uhr", "clock"}, {"zeit", "clock"}, {"timer", "clock"},
      {"timing", "clock"}, {"abkling", "clock"}, {"himmel", "sunflower"}, {"wetter", "snowball"}, {"spur", "blaze_powder"}, {"ring", "slime_ball"},
      {"schmuck", "diamond"}, {"sprint", "sugar"}, {"speed", "sugar"}, {"tempo", "sugar"}, {"tacho", "sugar"}, {"strafe", "sugar"}, {"walk", "leather_boots"},
      {"sneak", "leather_boots"}, {"step", "leather_boots"}, {"eagle", "leather_boots"}, {"spider", "string"}, {"climb", "ladder"}, {"jump", "rabbit_foot"},
      {"hop", "rabbit_foot"}, {"fall", "feather"}, {"fly", "feather"}, {"gleiten", "feather"}, {"slow", "soul_sand"}, {"knockback", "slime_block"},
      {"kb ", "slime_block"}, {"push", "piston"}, {"void", "end_portal_frame"}, {"rutsch", "ice"}, {"reach", "stick"}, {"reichweite", "stick"},
      {"hand", "stick"}, {"klick", "lever"}, {"click", "lever"}, {"taste", "lever"}, {"makro", "command_block"}, {"plugin", "command_block"}, {"profile", "command_block"},
      {"menü", "painting"}, {"statist", "map"}, {"stats", "map"}, {"verlauf", "map"}, {"info", "map"}, {"warn", "bell"}, {"meldung", "bell"},
      {"coinflip", "gold_nugget"}, {"glücksrad", "music_disc_cat"}, {"giveaway", "gold_block"}, {"blackjack", "paper"}, {"snake", "slime_ball"}, {"duell", "iron_sword"}
   };

   /** Eine Kachel aus der Werkzeug-Reihe. */
   private record Tool(String item, String title, String text, Runnable open) {
   }

   public QuickMenu(Screen parent) {
      super("Übersicht", parent);
   }

   private List<Tool> tools() {
      return List.of(
         new Tool("bundle", "Item Mixer", Lang.t("Texturen aus Paketen mischen"), () -> mc.gui.setScreen(new MixerScreen(this))),
         new Tool("sunflower", "Sky Selector", Lang.t("Himmel aus deinen Paketen"), () -> mc.gui.setScreen(new SkyScreen(this))),
         new Tool("jukebox", "Minigames", Lang.t("Spiele und Duelle"), () -> this.big(Category.MINIGAMES)),
         new Tool("item_frame", Lang.t("HUD verschieben"), Lang.t("Anzeigen anordnen"), () -> mc.gui.setScreen(new HudEditor(this))),
         new Tool("filled_map", "Stats Calculator", Lang.t("Zahlen vom Scoreboard verfolgen"), () -> this.settings(Modules.get(methodclient.modules.Hud.StatsCalc.class))),
         // Die Kachel zeigt, was als Nächstes kommt
         new Tool(Theme.pick("amethyst_shard", "sandstone", "copper_ingot"), Lang.t(Theme.pick("Cyber-Stil", "Allah-Stil", "Method-Stil")), Lang.t("Aussehen wechseln"), () -> {
            menu().swap();
            this.icons.keySet().removeIf(k -> k.startsWith("#"));
            this.open = 0.0F;
         })
      );
   }

   private List<Module> found() {
      String q = ClickGui.norm(this.search.text.trim());
      String key = q + Lang.german() + menu().language.value + Theme.style();
      if (key.equals(this.foundFor)) {
         return this.found;
      }

      this.foundFor = key;
      List<List<Module>> rank = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

      for (Module m : Modules.ALL) {
         String title = ClickGui.norm(m.title());
         String name = ClickGui.norm(m.name);
         if (title.startsWith(q) || name.startsWith(q)) {
            rank.get(0).add(m);
         } else if (title.contains(q) || name.contains(q)) {
            rank.get(1).add(m);
         } else if (ClickGui.norm(m.words).contains(q) || ClickGui.norm(m.category.title()).contains(q)) {
            rank.get(2).add(m);
         } else if (ClickGui.norm(m.text()).contains(q)) {
            rank.get(3).add(m);
         }
      }

      List<Module> all = new ArrayList<>();
      rank.forEach(all::addAll);
      this.sel = Math.max(0, Math.min(this.sel, all.size() - 1));
      return this.found = all;
   }

   private boolean searching() {
      return !this.search.text.isBlank();
   }

   /** Öffnet das große Menü bei dieser Art. */
   private void big(Category c) {
      ClickGui g = new ClickGui(this);
      ClickGui.show(c);
      mc.gui.setScreen(g);
   }

   /** Öffnet das große Menü genau bei diesem Modul. An- und ausgeschaltet wird hier nichts. */
   private void settings(Module m) {
      ClickGui g = new ClickGui(this);
      ClickGui.show(m);
      mc.gui.setScreen(g);
   }

   private ItemStack icon(Module m) {
      return this.icons.computeIfAbsent(m.name, k -> {
         String n = k.toLowerCase(java.util.Locale.ROOT);
         for (String[] i : ITEMS) {
            if (n.contains(i[0])) {
               return stack(i[1]);
            }
         }

         return stack(switch (m.category) {
            case COMBAT -> "netherite_sword";
            case CRYSTAL -> "end_crystal";
            case MACRO -> "mace";
            case MOVEMENT -> "leather_boots";
            case WORLD -> "grass_block";
            case RENDER -> "ender_eye";
            case HUD -> "item_frame";
            default -> "compass";
         });
      });
   }

   private static ItemStack stack(String id) {
      return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)));
   }

   @Override
   protected void paint() {
      float e = ease(this.open);
      this.d.alpha = e;
      float w = Math.min(this.d.w - 30.0F, 1040.0F);
      float x = (this.d.w - w) / 2.0F;
      float y = 14.0F + (1.0F - e) * 10.0F;
      this.header(x, y, w);
      float top = y + 38.0F;
      if (!this.searching()) {
         this.favorites(x, top, w);
         top += 34.0F;
      }

      float view = this.d.h - 38.0F - top;
      this.clip(x - 2.0F, top, w + 12.0F, view);
      float end = this.searching() ? this.results(x, top - this.scroll.pos, w) : this.page(x, top - this.scroll.pos, w);
      this.unclip();
      this.scroll.end(end - (top - this.scroll.pos), view, this.dt);
      this.scroll.bar(this.d, x + w + 5.0F, top, view);
      this.footer(x, this.d.h - 19.0F, w);
   }

   private void header(float x, float y, float w) {
      float cy = y + 13.0F;
      Icons.mark(this.d, x, cy - 11.0F, 22.0F, Theme.on());
      this.d.text(Theme.brand(), x + 28.0F, cy, N, Theme.head());
      float at = x + 38.0F + this.d.width(Theme.brand(), N);
      float vw = this.d.width(MethodClient.VERSION, S) + 14.0F;
      this.d.round(at, cy - 8.0F, vw, 16.0F, 5.0F, Theme.method() ? Theme.plate() : Theme.on());
      this.d.text(MethodClient.VERSION, at + vw / 2.0F, cy, S, Theme.method() ? Theme.onPlate() : Theme.ink(), 0.5F);
      at += vw + 8.0F;
      String where = mc.level == null ? Lang.t("Hauptmenü") : mc.getCurrentServer() == null ? Lang.t("Einzelspieler") : mc.getCurrentServer().name;
      where = this.d.clip(where, 110.0F, S);
      float ww = this.d.width(where, S) + 24.0F;
      this.box(at, cy - 9.0F, ww, 18.0F, 0.0F);
      this.d.circle(at + 9.0F, cy, 2.4F, mc.level == null ? Theme.muted() : Theme.GOOD);
      this.d.text(where, at + 16.0F, cy, S, Theme.text());

      String all = Lang.t("Alle Module");
      float bw = this.d.width(all, B) + 22.0F;
      float bx = x + w - bw;
      boolean over = this.hover(bx, y, bw, 26.0F);
      int ink = Theme.ink();
      if (Theme.method()) {
         ink = this.lead(bx, y, bw, 26.0F, 6.0F, over);
      } else {
         this.d.roundV(bx, y, bw, 26.0F, 6.0F, over ? Theme.head() : Theme.on(), Draw.mix(Theme.on(), -16777216, 0.18F));
      }

      this.d.text(all, bx + bw / 2.0F, cy, B, ink, 0.5F);
      this.click(bx, y, bw, 26.0F, (b, p, q) -> {
         sound(1.0F);
         mc.gui.setScreen(new ClickGui(this));
      });
      float sw = Math.min(300.0F, bx - at - ww - 24.0F);
      float sx = bx - sw - 10.0F;
      this.box(sx, y, sw, 26.0F, this.searching() ? 1.0F : 0.0F);
      this.d.icon(Icons.SEARCH, sx + 9.0F, cy - 6.0F, 12.0F, 1.0F, Theme.on());
      this.search.draw(this.d, sx + 28.0F, cy, sw - 38.0F, B, Theme.text(), this.searching(), Lang.t("Suchen … (einfach lostippen)"));
   }

   private void box(float x, float y, float w, float h, float on) {
      this.d.round(x, y, w, h, 6.0F, Draw.fade(Draw.mix(Theme.bg(), Theme.raised(), on), 0.86F));
      this.d.border(x, y, w, h, 6.0F, 0.8F, Draw.fade(Draw.mix(Theme.line(), Theme.on(), on), 0.7F + 0.3F * on));
   }

   private void favorites(float x, float y, float w) {
      float cy = y + 12.0F;
      this.d.fill(x + 7.0F, cy, ClickGui.star(x + 7.0F, cy, 6.0F), (a, c) -> Theme.on());
      String t = Lang.t("Favoriten");
      this.d.text(t, x + 18.0F, cy, B, Theme.on());
      float at = x + 28.0F + this.d.width(t, B);
      List<Module> list = Modules.ALL.stream().filter(m -> m.favorite).toList();

      for (int i = 0; i < list.size(); i++) {
         Module m = list.get(i);
         String title = m.title();
         float tw = this.d.width(title, S) + 30.0F;
         if (at + tw > x + w - 50.0F) {
            String more = "+" + (list.size() - i);
            float mw = this.d.width(more, S) + 16.0F;
            this.box(at, y, mw, 24.0F, this.hover(at, y, mw, 24.0F) ? 1.0F : 0.0F);
            this.d.text(more, at + mw / 2.0F, cy, S, Theme.head(), 0.5F);
            this.click(at, y, mw, 24.0F, (b, p, q) -> {
               sound(1.0F);
               this.big(Category.FAVORITES);
            });
            return;
         }

         this.box(at, y, tw, 24.0F, this.hover(at, y, tw, 24.0F) ? 1.0F : 0.0F);
         this.picture(m, at + 5.0F, y + 5.0F, 14.0F);
         this.d.text(title, at + 23.0F, cy, S, Theme.text());
         this.click(at, y, tw, 24.0F, (b, p, q) -> this.press(m, b));
         at += tw + 6.0F;
      }

      String hint = Lang.t("+ Stern auf einer Kachel");
      float hw = this.d.width(hint, S) + 18.0F;
      if (at + hw < x + w) {
         this.d.border(at, y, hw, 24.0F, 6.0F, 0.8F, Draw.fade(Theme.muted(), 0.35F));
         this.d.text(hint, at + hw / 2.0F, cy, S, Draw.fade(Theme.muted(), 0.8F), 0.5F);
      }
   }

   private void picture(Module m, float x, float y, float size) {
      if (mc.level == null) {
         // Ohne Welt gibt es noch keine fertigen Items
         Icons.category(this.d, m.category, x, y, size, 1.0F);
      } else {
         this.d.item(this.icon(m), x, y, size);
      }
   }

   private float page(float x, float y, float w) {
      // Werkzeuge
      List<Tool> tools = this.tools();
      float h = HEAD + TILE + 12.0F;
      this.card(x, y, w, h, true);
      this.d.text(Lang.t("Werkzeuge"), x + 14.0F, y + 17.0F, N, Theme.on());
      float tw = (w - 24.0F - (tools.size() - 1) * 8.0F) / tools.size();

      for (int i = 0; i < tools.size(); i++) {
         Tool t = tools.get(i);
         float tx = x + 12.0F + i * (tw + 8.0F);
         float ty = y + HEAD;
         boolean over = this.hover(tx, ty, tw, TILE);
         this.tile(tx, ty, tw, over, false);
         if (mc.level != null) {
            this.d.item(this.icons.computeIfAbsent("#" + t.item, k -> stack(t.item)), tx + 9.0F, ty + 9.0F, 16.0F);
         } else {
            Icons.category(this.d, Category.CLIENT, tx + 9.0F, ty + 9.0F, 16.0F, 1.0F);
         }

         this.d.text(this.d.clip(t.title, tw - 42.0F, B), tx + 34.0F, ty + 11.5F, B, Theme.head());
         this.d.text(this.d.clip(t.text, tw - 42.0F, S), tx + 34.0F, ty + 23.5F, S, Theme.muted());
         this.click(tx, ty, tw, TILE, (b, p, q) -> {
            sound(1.0F);
            t.open.run();
         });
      }

      // Alle Module, nach Art in Spalten. Die nächste Karte kommt immer in die kürzeste Spalte.
      this.cols = w > 700.0F ? 3 : 2;
      float cw = (w - (this.cols - 1) * GAP) / this.cols;
      float[] ends = new float[this.cols];
      java.util.Arrays.fill(ends, y + h + GAP);

      for (Category c : ORDER) {
         int best = 0;

         for (int i = 1; i < this.cols; i++) {
            if (ends[i] < ends[best] - 0.5F) {
               best = i;
            }
         }

         ends[best] = this.column(c, x + best * (cw + GAP), ends[best], cw) + GAP;
      }

      float end = 0.0F;

      for (float v : ends) {
         end = Math.max(end, v);
      }

      return end;
   }

   private float column(Category c, float x, float y, float w) {
      List<Module> list = Modules.ALL.stream().filter(m -> m.category == c).toList();
      boolean all = OPENED.contains(c) || list.size() <= FEW + 1;
      int n = all ? list.size() : FEW;
      boolean more = list.size() > FEW + 1;
      float h = HEAD + n * STEP + (more ? 25.0F : 0.0F) + 5.0F;
      if (!this.visible(y, h)) {
         return y + h;
      }

      this.card(x, y, w, h, false);
      boolean top = this.hover(x, y, w, HEAD);
      Icons.category(this.d, c, x + 11.0F, y + 7.0F, 19.0F, 1.0F);
      this.d.text(c.title(), x + 36.0F, y + 17.0F, N, top ? Theme.on() : Theme.head());
      long on = list.stream().filter(m -> m.switchable && m.enabled()).count();
      if (on > 0) {
         this.d.text(Lang.f("%s an", on), x + w - 14.0F, y + 17.0F, S, Draw.mix(Theme.on(), Theme.muted(), 0.45F), 1.0F);
      }

      this.click(x, y, w, HEAD, (b, p, q) -> {
         sound(1.0F);
         this.big(c);
      });

      for (int i = 0; i < n; i++) {
         float ty = y + HEAD + i * STEP;
         if (this.visible(ty, TILE)) {
            this.module(list.get(i), x + 10.0F, ty, w - 20.0F, false);
         }
      }

      if (more) {
         float by = y + HEAD + n * STEP;
         boolean over = this.hover(x + 10.0F, by, w - 20.0F, 20.0F);
         this.d.round(x + 10.0F, by, w - 20.0F, 20.0F, 5.0F, Draw.fade(Theme.field(), over ? 0.95F : 0.6F));
         String s = all ? Lang.t("Weniger") : Lang.f("%s weitere", list.size() - n);
         this.d.text(s, x + w / 2.0F, by + 10.0F, S, over ? Theme.head() : Theme.on(), 0.5F);
         this.click(x + 10.0F, by, w - 20.0F, 20.0F, (b, p, q) -> {
            sound(all ? 0.9F : 1.1F);
            if (!OPENED.remove(c)) {
               OPENED.add(c);
            }
         });
      }

      return y + h;
   }

   private float results(float x, float y, float w) {
      List<Module> list = this.found();
      this.cols = w > 700.0F ? 3 : 2;
      if (list.isEmpty()) {
         this.d.text(Lang.t("Nichts gefunden"), x + w / 2.0F, y + 40.0F, B, Theme.muted(), 0.5F);
         return y + 60.0F;
      }

      float cw = (w - (this.cols - 1) * 8.0F) / this.cols;

      for (int i = 0; i < list.size(); i++) {
         float ty = y + i / this.cols * STEP;
         if (this.visible(ty, TILE)) {
            this.module(list.get(i), x + i % this.cols * (cw + 8.0F), ty, cw, i == this.sel);
         }
      }

      return y + (list.size() + this.cols - 1) / this.cols * STEP;
   }

   private void card(float x, float y, float w, float h, boolean gold) {
      this.d.round(x, y, w, h, 9.0F, Draw.fade(Theme.bg(), 0.78F));
      this.d.border(x, y, w, h, 9.0F, 0.9F, gold ? Draw.fade(Theme.on(), 0.75F) : Draw.fade(Theme.line(), 0.75F));
   }

   private void tile(float x, float y, float w, boolean over, boolean chosen) {
      this.d.round(x, y, w, TILE, 6.0F, Draw.fade(over ? Theme.line() : Theme.raised(), 0.88F));
      this.d.border(x, y, w, TILE, 6.0F, 0.8F, chosen ? Theme.on() : Draw.fade(over ? Theme.on() : Theme.line(), over ? 0.7F : 0.6F));
      this.d.round(x + 5.0F, y + 5.0F, 24.0F, 24.0F, 5.0F, Draw.fade(Theme.deep(), 0.75F));
   }

   private void module(Module m, float x, float y, float w, boolean chosen) {
      boolean over = this.hover(x, y, w, TILE);
      boolean on = m.switchable && m.enabled();
      this.tile(x, y, w, over, chosen);
      if (on) {
         this.d.border(x + 5.0F, y + 5.0F, 24.0F, 24.0F, 5.0F, 0.9F, Theme.on());
      }

      this.picture(m, x + 9.0F, y + 9.0F, 16.0F);
      float max = w - 58.0F;
      this.d.text(this.d.clip(m.title(), max, B), x + 35.0F, y + 11.5F, B, on ? Theme.on() : Theme.head());
      this.d.text(this.d.clip(m.text(), max, S), x + 35.0F, y + 23.5F, S, Theme.muted());
      this.click(x, y, w, TILE, (b, p, q) -> this.press(m, b));
      float sx = x + w - 13.0F;
      float sy = y + TILE / 2.0F;
      boolean star = this.hover(sx - 10.0F, y, 23.0F, TILE);
      float[][] shape = ClickGui.star(sx, sy, star ? 5.8F : 5.0F);
      if (m.favorite) {
         this.d.fill(sx, sy, shape, (a, c) -> star ? Theme.head() : Theme.on());
      } else {
         this.d.stroke(shape, true, 0.9F, (a, c) -> Draw.fade(Theme.on(), star ? 0.95F : 0.35F));
      }

      this.click(sx - 10.0F, y, 23.0F, TILE, (b, p, q) -> {
         sound(m.favorite ? 0.85F : 1.15F);
         Favorites.toggle(m);
      });
   }

   /** Linksklick öffnet das Modul im großen Menü, Rechtsklick schaltet es an oder aus. Ein Spiel geht immer sofort los. */
   private void press(Module m, int button) {
      if ((button == 1 || m.opens()) && m.switchable) {
         sound(m.enabled() ? 0.85F : 1.15F);
         m.toggle();
      } else {
         sound(1.0F);
         this.settings(m);
      }
   }

   private void footer(float x, float cy, float w) {
      float at = this.button(x, cy, Icons.MOVE, "HUD", () -> mc.gui.setScreen(new HudEditor(this)));
      int l = menu().language.value;
      String lang = l == 0 ? (Lang.german() ? "Deutsch" : "English") + " (Auto)" : Lang.t(menu().language.options[l]);
      at = this.button(at, cy, Icons.GLOBE, lang, () -> {
         menu().language.value = (menu().language.value + 1) % 3;
         Config.markDirty();
      });
      float by = this.d.width("Ididity", B);
      this.d.shadow("Ididity", x + w, cy, B, Theme.on(), 1.0F);
      this.d.shadow("by ", x + w - by, cy, B, Theme.muted(), 1.0F);
      this.d
         .shadow(
            this.d.clip(Lang.t("Klick: öffnen · Rechtsklick: an/aus · Stern: Favorit"), x + w - by - 30.0F - at, S), at + 6.0F, cy, S, Theme.muted(), 0.0F
         );
   }

   private float button(float x, float cy, Path icon, String text, Runnable run) {
      float w = this.d.width(text, S) + 30.0F;
      boolean over = this.hover(x, cy - 10.0F, w, 20.0F);
      this.box(x, cy - 10.0F, w, 20.0F, over ? 1.0F : 0.0F);
      this.d.icon(icon, x + 7.0F, cy - 6.0F, 12.0F, 1.0F, Theme.on());
      this.d.text(text, x + 23.0F, cy, S, Theme.text());
      this.click(x, cy - 10.0F, w, 20.0F, (b, p, q) -> {
         sound(1.0F);
         run.run();
      });
      return x + w + 6.0F;
   }

   private void move(int by) {
      int n = this.found().size();
      if (this.searching() && n > 0) {
         int to = this.sel + by;
         if (to >= 0 && to < n) {
            this.sel = to;
            float at = this.sel / this.cols * STEP;
            float view = this.d.h - 90.0F;
            if (at < this.scroll.target) {
               this.scroll.to(at);
            } else if (at + STEP > this.scroll.target + view) {
               this.scroll.to(at + STEP - view);
            }
         }
      } else {
         this.scroll.to(Math.min(this.scroll.max, this.scroll.target + Integer.signum(by) * STEP));
      }
   }

   private void typed() {
      this.sel = 0;
      this.scroll.to(0.0F);
      this.scroll.pos = 0.0F;
   }

   @Override
   public boolean mouseScrolled(double x, double y, double dx, double dy) {
      this.scroll.wheel(dy);
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent k) {
      this.first = false;
      if (k.isEscape()) {
         if (this.search.text.isEmpty()) {
            this.onClose();
         } else {
            this.search.set("");
            this.typed();
         }
      } else if (k.isConfirmation()) {
         if (this.searching() && !this.found().isEmpty()) {
            this.press(this.found().get(this.sel), 0);
         }
      } else if (k.isDown() || k.isUp()) {
         this.move(k.isDown() ? this.cols : -this.cols);
      } else if (this.search.key(k)) {
         this.typed();
      }

      return true;
   }

   @Override
   public boolean charTyped(CharacterEvent c) {
      // Das Zeichen der Taste, die das Menü geöffnet hat, gehört nicht in die Suche
      if (this.first && c.codepointAsString().equals("#")) {
         this.first = false;
         return true;
      }

      this.first = false;
      this.search.type(c);
      this.typed();
      return true;
   }
}
