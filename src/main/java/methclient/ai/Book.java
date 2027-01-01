package methclient.ai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Alle Namen, die in einem Auftrag vorkommen können: Module, Einstellungen, Items, Blöcke, Mobs, Spieler, Orte. Das Spiel füllt sie, die Tests auch. */
class Book implements Grammar.Finder {
   /** Eine Einstellung. kind: n Zahl, b an oder aus, m Auswahl, t Text, k Taste, l Liste, c Farbe. options: je Auswahl alle Schreibweisen mit | dazwischen. */
   record Conf(String name, char kind, boolean main, List<String> options) {
   }

   /** Alle Namen aller Module, so wie man sie sagt. */
   final Map<String, String> modules = new LinkedHashMap<>();
   final Map<String, Map<String, Conf>> settings = new HashMap<>();
   private final Set<String> confs = new HashSet<>();
   private int longest;
   final Map<String, String> items = new HashMap<>();
   final Map<String, String> mobs = new HashMap<>();
   final Set<String> craftable = new HashSet<>();
   /** Alles, was es als Block gibt oder aus einem Block kommt. */
   final Set<String> minable = new HashSet<>();
   Map<String, String> players = Map.of();
   Map<String, String> places = Map.of();
   Map<String, String> profiles = Map.of();

   void module(String name, String... also) {
      this.modules.put(Wish.key(name), name);
      for (String a : also) {
         this.modules.putIfAbsent(Wish.key(a), name);
      }
   }

   void setting(String module, Conf c, String... also) {
      Map<String, Conf> m = this.settings.computeIfAbsent(module, k -> new LinkedHashMap<>());
      List<String> all = new ArrayList<>(List.of(also));
      all.add(0, c.name);
      for (String a : all) {
         String k = Wish.key(a);
         if (!k.isEmpty()) {
            m.putIfAbsent(k, c);
            this.confs.add(k);
            this.longest = Math.max(this.longest, a.split("[^\\p{L}\\p{N}]+").length);
         }
      }
   }

   private static final String[] ENDS = {"ern", "en", "er", "em", "es", "e", "n", "s"};

   /** Ohne Endung, damit Fackeln und Fackel gleich sind. */
   static String stem(String w) {
      for (String e : ENDS) {
         if (w.length() - e.length() >= 4 && w.endsWith(e)) {
            return w.substring(0, w.length() - e.length());
         }
      }

      return w;
   }

   private static List<Grammar.Hit> one(Object v, int n) {
      return v == null ? List.of() : List.of(new Grammar.Hit(v, n));
   }

   private static String join(List<Grammar.Tok> w, int i, int n) {
      StringBuilder b = new StringBuilder();
      for (int k = i; k < i + n; k++) {
         b.append(w.get(k).w());
      }

      return b.toString().replaceAll("[^\\p{L}\\p{N}]+", "");
   }

   @Override
   public List<Grammar.Hit> find(String kind, List<Grammar.Tok> w, int i) {
      String t = w.get(i).w();
      int left = w.size() - i;
      switch (kind) {
         case "module": {
            List<String> words = w.stream().map(x -> x.w().replaceAll("[^\\p{L}\\p{N}]+", "")).toList();
            List<Grammar.Hit> l = new ArrayList<>(), near = new ArrayList<>();
            for (int n = Math.min(5, left); n > 0; n--) {
               String hit = this.modules.get(join(w, i, n));
               if (hit != null) {
                  l.add(new Grammar.Hit(hit, n));
               } else if ((hit = Wish.span(words, i, n, this.modules)) != null) {
                  near.add(new Grammar.Hit(hit, n));
               }
            }

            l.addAll(near);
            return l;
         }
         case "setting": {
            List<Grammar.Hit> l = new ArrayList<>();
            for (int n = Math.min(this.longest, left); n > 0; n--) {
               String k = join(w, i, n);
               if (this.confs.contains(k) || SHORT.containsKey(k)) {
                  l.add(new Grammar.Hit(k, n));
               }
            }

            // Ungenau: Reichweite statt Reichweite beim Schlagen
            for (int n = Math.min(4, left); n > 0; n--) {
               String k = join(w, i, n);
               if (k.length() >= 4 && !this.confs.contains(k) && this.confs.stream().anyMatch(c -> c.contains(k))) {
                  l.add(new Grammar.Hit(k, n));
               }
            }

            return l;
         }
         case "level":
            return one(LEVELS.get(t), 1);
         case "more":
            return one(MORE.contains(t) ? "+" : LESS.contains(t) ? "-" : null, 1);
         case "theme":
            return one(THEMES.get(t), 1);
         case "dir":
            return one(DIRS.get(t), 1);
         case "home":
            return one(HOME.contains(t) ? "home" : null, 1);
         case "daytime":
            return one(TIMES.get(t), 1);
         case "key":
            return key(w, i);
         case "screen": {
            List<Grammar.Hit> l = new ArrayList<>();
            for (int n = Math.min(3, left); n > 0; n--) {
               String s = SCREENS.get(join(w, i, n));
               if (s != null) {
                  l.add(new Grammar.Hit(s, n));
               }
            }

            return l;
         }
         case "player":
            return this.player(t);
         case "place":
            return named(this.places, w, i);
         case "profile":
            return named(this.profiles, w, i);
         case "mob": {
            List<Grammar.Hit> l = new ArrayList<>();
            for (int n = Math.min(3, left); n > 0; n--) {
               String s = this.mobs.get(stems(w, i, n));
               if (s != null) {
                  l.add(new Grammar.Hit(s, n));
               }
            }

            return l;
         }
         case "item", "craftable", "block":
            return this.item(kind, w, i);
         default:
            return List.of();
      }
   }

   static String stems(List<Grammar.Tok> w, int i, int n) {
      StringBuilder b = new StringBuilder();
      for (int k = i; k < i + n; k++) {
         b.append(stem(w.get(k).w()));
      }

      return b.toString();
   }

   private List<Grammar.Hit> item(String kind, List<Grammar.Tok> w, int i) {
      List<Grammar.Hit> l = new ArrayList<>();
      for (int n = Math.min(5, w.size() - i); n > 0; n--) {
         String k = stems(w, i, n), id = GROUPS.get(k);
         id = id == null ? this.items.get(k) : id;
         if (id == null && k.length() >= 7) {
            id = this.close(k);
         }

         if (id != null && (kind.equals("item") || (kind.equals("block") ? id.startsWith("#") ? DIG.contains(id) : this.minable.contains(id) : this.craftable.contains(id.startsWith("#") ? CRAFT.getOrDefault(id, "") : id)))) {
            l.add(new Grammar.Hit(kind.equals("craftable") && id.startsWith("#") ? CRAFT.get(id) : id, n));
         }
      }

      return l;
   }

   /** Ein Buchstabe falsch ist noch derselbe Name, solange kein zweiter genauso gut passt. */
   private String close(String k) {
      String hit = null;
      for (Map.Entry<String, String> e : this.items.entrySet()) {
         if (Math.abs(e.getKey().length() - k.length()) < 2 && Wish.distance(e.getKey(), k) < 2) {
            if (hit != null && !hit.equals(e.getValue())) {
               return null;
            }

            hit = e.getValue();
         }
      }

      return hit;
   }

   private List<Grammar.Hit> player(String t) {
      String n = this.players.get(t);
      if (n != null) {
         return one(n, 1);
      }

      // Nur der Anfang vom Namen reicht, wenn er eindeutig ist
      if (t.length() >= 3 && !Grammar.filler(t) && !COMMON.contains(t)) {
         for (Map.Entry<String, String> e : this.players.entrySet()) {
            if (e.getKey().replaceAll("^[^\\p{L}\\p{N}]+", "").startsWith(t)) {
               if (n != null) {
                  return List.of();
               }

               n = e.getValue();
            }
         }
      }

      return one(n, 1);
   }

   private static final Set<String> COMMON = Set.of("spieler", "player", "nachste", "nachsten", "jemand", "nearest", "someone", "alle", "everyone");

   private static List<Grammar.Hit> named(Map<String, String> m, List<Grammar.Tok> w, int i) {
      List<Grammar.Hit> l = new ArrayList<>();
      for (int n = Math.min(5, w.size() - i); n > 0; n--) {
         String s = m.get(join(w, i, n));
         if (s != null) {
            l.add(new Grammar.Hit(s, n));
         }
      }

      return l;
   }

   private static List<Grammar.Hit> key(List<Grammar.Tok> w, int i) {
      String t = w.get(i).w(), next = i + 1 < w.size() ? w.get(i + 1).w() : "";
      if ((t.equals("maus") || t.equals("mouse") || t.equals("maustaste")) && next.matches("\\d")) {
         return one(-99.0 - Integer.parseInt(next), 2);
      }

      Integer two = KEYS.get(t + next), k = KEYS.get(t);
      if (two != null && !next.isEmpty()) {
         return one((double)two, 2);
      } else if (k != null) {
         return one((double)k, 1);
      } else if (t.length() == 1 && t.charAt(0) >= 'a' && t.charAt(0) <= 'z') {
         return one((double)(t.charAt(0) - 32), 1);
      } else if (t.matches("f([1-9]|1[0-2])")) {
         return one(289.0 + Integer.parseInt(t.substring(1)), 1);
      } else if (t.matches("\\d") && i > 0 && (w.get(i - 1).w().startsWith("tast") || w.get(i - 1).w().equals("key"))) {
         // Eine Zahl allein ist meistens ein Wert und keine Taste
         return one(48.0 + Integer.parseInt(t), 1);
      } else {
         return List.of();
      }
   }

   // ---------------------------------------------------------------- Passt das zusammen?

   Conf conf(String module, String key) {
      Map<String, Conf> m = this.settings.get(module);
      if (m == null) {
         return null;
      }

      key = Wish.key(key);
      Conf c = m.get(key);
      if (c == null && SHORT.containsKey(key)) {
         for (String s : SHORT.get(key).split(" ")) {
            c = c == null ? m.get(s) : c;
         }
      }

      if (c == null && key.length() >= 4) {
         // Der kürzeste Name, in dem das Wort steckt. Die Hauptsachen zuerst
         String k = key;
         c = m.entrySet().stream().filter(e -> e.getKey().contains(k)).min(java.util.Comparator.comparingInt(e -> (e.getValue().main ? 0 : 100) + (e.getKey().startsWith(k) ? 0 : 40) + e.getKey().length())).map(Map.Entry::getValue).orElse(null);
      }

      return c;
   }

   static Boolean onOff(String v) {
      String t = Wish.fold(v).strip().replaceAll("[.!?]+$", "");
      return ON.contains(t) ? Boolean.TRUE : OFF.contains(t) ? Boolean.FALSE : null;
   }

   /** Welche Auswahl ist gemeint? -1: keine davon. */
   static int pick(Conf c, String v) {
      String k = Wish.key(v.replaceAll("(?iu)^(den|die|das|the|nur|only)\\s+", ""));
      int in = -1, many = 0;
      for (int i = 0; i < c.options.size(); i++) {
         for (String o : c.options.get(i).split("\\|")) {
            String x = Wish.key(o);
            if (x.equals(k)) {
               return i;
            }

            if (k.length() >= 3 && (x.startsWith(k) || k.length() >= 5 && (x.contains(k) || Wish.distance(x, k) < 2)) && in != i) {
               in = i;
               many++;
            }
         }
      }

      return many == 1 ? in : -1;
   }

   private boolean value(Conf c, String v) {
      return switch (c.kind) {
         case 'n' -> numeric(v) != null || onOff(v) != null || v.matches("(?iu)(max|maximal|maximum|min|minimal|minimum|normal|standard|default|ganz hoch|ganz runter)[.!]?");
         case 'b' -> onOff(v) != null;
         case 'm' -> pick(c, v) >= 0;
         case 'k' -> true;
         case 't', 'l', 'c' -> true;
         default -> false;
      };
   }

   /** Die Zahl am Anfang, die Einheit dahinter ist egal. */
   static Double numeric(String v) {
      List<Grammar.Tok> w = Grammar.cut(v);
      if (w.isEmpty()) {
         return null;
      }

      List<Grammar.Hit> h = Numbers.number(w, 0);
      return h.isEmpty() || w.size() > h.get(0).words() + 2 ? null : (Double)h.get(0).value();
   }

   /** Manches passt zwar ins Muster, ergibt aber keinen Sinn. Dabei bekommen Einstellungen auch ihren richtigen Namen. */
   boolean fits(String what, Map<String, Object> a) {
      switch (what) {
         case "set": {
            Conf c = this.conf((String)a.get("m"), (String)a.get("s"));
            if (c == null || !this.value(c, (String)a.get("v"))) {
               return false;
            }

            a.put("s", c.name);
            return true;
         }
         case "more": {
            Conf c = this.conf((String)a.get("m"), (String)a.get("s"));
            if (c == null || c.kind != 'n') {
               return false;
            }

            a.put("s", c.name);
            return true;
         }
         case "option": {
            String v = (String)a.get("v");
            Map<String, Conf> m = this.settings.getOrDefault((String)a.get("m"), Map.of());
            Set<Conf> all = new java.util.LinkedHashSet<>(m.values());
            for (Conf c : all) {
               if (c.kind == 'm' && pick(c, v) >= 0) {
                  a.put("s", c.name);
                  return true;
               }
            }

            List<Conf> num = all.stream().filter(c -> c.kind == 'n').toList();
            if (numeric(v) != null && (num.size() == 1 || num.stream().filter(Conf::main).count() == 1L)) {
               a.put("s", (num.size() == 1 ? num.get(0) : num.stream().filter(Conf::main).findFirst().get()).name);
               return true;
            }

            return false;
         }
         case "chat": {
            String t = Wish.fold((String)a.get("t"));
            return !t.matches("(mir|me|uns|us)\\b.*") && !t.matches("(ein|eine|einen|a|an) .*(gedicht|geschichte|text|brief|poem|story|essay|lied|song|rap)\\b.*");
         }
         case "toplayer", "togo", "follow":
            return true;
         case "friend":
            return !a.containsKey("p") || !Grammar.filler(Wish.fold((String)a.get("p")));
         case "pick":
            return ((String)a.get("t")).matches("(?is).*(\\b(oder|or|und|and)\\b|,).*");
         default:
            return true;
      }
   }

   /** Module, die man nicht an- und ausschalten kann. */
   final Set<String> fixed = new HashSet<>();

   /** Sind in dem Satz Module zum Schalten? */
   Map<String, Boolean> switches(String s) {
      Map<String, String> names = new LinkedHashMap<>(this.modules);
      names.values().removeAll(this.fixed);
      return Wish.read(s, names);
   }

   // ---------------------------------------------------------------- Feste Wörter

   static final Set<String> ON = Set.of("an", "on", "ein", "ja", "yes", "true", "wahr", "aktiv", "aktiviert", "enabled", "eingeschaltet");
   static final Set<String> OFF = Set.of("aus", "off", "nein", "no", "false", "falsch", "inaktiv", "deaktiviert", "disabled", "ausgeschaltet", "ab");
   private static final Set<String> MORE = Set.of("grosser", "hoher", "mehr", "schneller", "heller", "weiter", "lauter", "langer", "starker", "bigger", "higher", "more", "faster", "brighter", "further", "louder", "longer", "stronger", "hoch", "up", "rauf");
   private static final Set<String> LESS = Set.of("kleiner", "niedriger", "weniger", "langsamer", "dunkler", "naher", "leiser", "kurzer", "schwacher", "smaller", "lower", "less", "slower", "darker", "closer", "quieter", "shorter", "weaker", "runter", "down");
   private static final Set<String> HOME = Set.of("zuhause", "haus", "basis", "base", "home", "house", "heim", "bude");
   private static final Map<String, String> LEVELS = words("ruhig=0 calm=0 langsam=0 slow=0 schnell=1 fast=1 maximum=2 max=2 maximal=2 vanilla=3 normal=3");
   private static final Map<String, String> THEMES = words("eiskristall=0 kristall=0 crystal=0 eis=0 blau=0 blue=0 ice=0 smaragd=1 emerald=1 grun=1 green=1 rubin=2 ruby=2 rot=2 red=2 amethyst=3 lila=3 violett=3 purple=3 violet=3 frost=4 weiss=4 white=4 hell=4 nacht=5 night=5 grau=5 grey=5 gray=5 dunkel=5 dark=5 schwarz=5 black=5");
   private static final Map<String, String> DIRS = words("vorne=f geradeaus=f vorwarts=f vor=f forward=f forwards=f ahead=f straight=f hinten=b zuruck=b ruckwarts=b back=b backwards=b backward=b links=l left=l rechts=r right=r norden=n nord=n nordlich=n north=n osten=e ost=e ostlich=e east=e "
      + "suden=s sud=s sudlich=s south=s westen=w west=w westlich=w west=w oben=u hoch=u rauf=u up=u himmel=u unten=d runter=d down=d boden=d floor=d sky=u nordosten=ne northeast=ne nordwesten=nw northwest=nw sudosten=se southeast=se sudwesten=sw southwest=sw");
   private static final Map<String, String> TIMES = words("tag=day tags=day day=day mittag=noon noon=noon nacht=night nachts=night night=night mitternacht=midnight midnight=midnight morgen=morning morgens=morning morning=morning sonnenaufgang=morning sunrise=morning abend=evening abends=evening evening=evening sonnenuntergang=evening sunset=evening");
   private static final Map<String, String> SCREENS = words("menu=menu einstellungen=menu settings=menu clickgui=menu gui=menu methmenu=menu clientmenu=menu ubersicht=quick overview=quick hud=hud hudeditor=hud hudverschieben=hud himmel=sky sky=sky himmelauswahl=sky skyselector=sky skyselektor=sky itemmixer=mixer mixer=mixer "
      + "snake=Snake schlange=Snake blackjack=Blackjack glucksrad=Wheel wheel=Wheel giveaway=Giveaway coinflip=Coinflip munzwurf=Coinflip duell=Duel duel=Duel minispiele=games minispiel=games minigames=games minigame=games spiele=games games=games "
      + "freunde=m:Freunde friends=m:Freunde profile=m:Profile profiles=m:Profile makros=c:MACRO macros=c:MACRO kampf=c:COMBAT combat=c:COMBAT crystal=c:CRYSTAL welt=c:WORLD world=c:WORLD render=c:RENDER bewegung=c:MOVEMENT movement=c:MOVEMENT inventar=inv inventory=inv chat=chat favoriten=c:FAVORITES favorites=c:FAVORITES");
   private static final Map<String, Integer> KEYS = new HashMap<>();
   /** Kurz gesagt, lang gemeint. */
   private static final Map<String, String> SHORT = words("range=reichweiteschlagen~reichweite reach=reichweiteschlagen~reichweite reichweite=reichweiteschlagen~reichweite distance=abstand tempo=tempo~dreh-tempo speed=tempo~geschwindigkeit geschwindigkeit=tempo~geschwindigkeit farbe=farbe color=farbe fov=sichtfeld~winkel art=art~stil stil=stil~art style=stil~art modus=modus~art mode=modus~art grosse=grosse size=grosse taste=taste key=taste");
   /** Gruppen von Items, die man mit einem Wort meint. */
   static final Map<String, String> GROUPS = new HashMap<>();
   private static final Set<String> DIG = Set.of("#logs", "#ores", "#wool", "#leaves", "#stone", "#dirt", "#flowers", "#sand", "#diamond", "#iron", "#gold", "#coal", "#copper", "#lapis", "#redstone", "#emerald", "#quartz", "#debris");
   /** Was man baut, wenn man nur die Gruppe sagt. */
   static final Map<String, String> CRAFT = Map.ofEntries(Map.entry("#planks", "oak_planks"), Map.entry("#sword", "diamond_sword"), Map.entry("#pickaxe", "diamond_pickaxe"), Map.entry("#axe", "diamond_axe"), Map.entry("#shovel", "diamond_shovel"), Map.entry("#hoe", "diamond_hoe"),
      Map.entry("#helmet", "diamond_helmet"), Map.entry("#chestplate", "diamond_chestplate"), Map.entry("#leggings", "diamond_leggings"), Map.entry("#boots", "diamond_boots"), Map.entry("#bed", "white_bed"), Map.entry("#boat", "oak_boat"), Map.entry("#door", "oak_door"), Map.entry("#wool", "white_wool"));

   private static Map<String, String> words(String s) {
      Map<String, String> m = new HashMap<>();
      for (String p : s.split(" ")) {
         int e = p.indexOf('=');
         m.put(p.substring(0, e), p.substring(e + 1).replace('~', ' ').replace("-", ""));
      }

      return m;
   }

   private static void group(String id, String names) {
      for (String n : names.split(",")) {
         StringBuilder b = new StringBuilder();
         for (String w : Wish.fold(n.strip()).split(" ")) {
            b.append(stem(w));
         }

         GROUPS.put(b.toString(), id);
      }
   }

   static {
      String k = "space=32 leertaste=32 leer=32 enter=257 return=257 tab=258 tabulator=258 esc=256 backspace=259 entf=261 delete=261 del=261 einfg=260 insert=260 pos1=268 home=268 ende=269 end=269 bildauf=266 pageup=266 bildab=267 pagedown=267 capslock=280 feststelltaste=280 "
         + "shift=340 umschalt=340 linksshift=340 leftshift=340 rechtsshift=344 rightshift=344 rshift=344 strg=341 ctrl=341 control=341 steuerung=341 linksstrg=341 rechtsstrg=345 rightctrl=345 alt=342 leftalt=342 linksalt=342 altgr=346 rightalt=346 rechtsalt=346 "
         + "pfeilhoch=265 pfeiloben=265 pfeilrunter=264 pfeilunten=264 pfeillinks=263 pfeilrechts=262 arrowup=265 arrowdown=264 arrowleft=263 arrowright=262 uparrow=265 downarrow=264 leftarrow=263 rightarrow=262 mittelklick=-102 mausrad=-102 middleclick=-102 middlemouse=-102 komma=44 punkttaste=46 minustaste=45 raute=92";
      for (String p : k.split(" ")) {
         int e = p.indexOf('=');
         KEYS.put(p.substring(0, e), Integer.parseInt(p.substring(e + 1)));
      }

      group("#logs", "holz,wood,baum,bäume,tree,trees,log,logs,baumstamm,baumstämme,stamm,holzstamm,holzstämme");
      group("#planks", "bretter,holzbretter,planks,plank,wooden planks,brett");
      group("#ores", "erz,erze,ore,ores");
      group("#stone", "stein,steine,stone,bruchstein,cobblestone,cobble,pflasterstein");
      group("#dirt", "erde,dirt,dreck");
      group("#sand", "sand");
      group("#wool", "wolle,wool");
      group("#leaves", "blätter,laub,leaves");
      group("#flowers", "blume,blumen,flower,flowers");
      group("#diamond", "diamant,diamanten,diamond,diamonds,dias,dia,diamanterz,diamond ore");
      group("#iron", "eisen,iron,eisenerz,iron ore,roheisen,raw iron");
      group("#gold", "gold,golderz,gold ore,rohgold,raw gold");
      group("#coal", "kohle,coal,kohleerz,coal ore");
      group("#copper", "kupfer,copper,kupfererz,copper ore");
      group("#lapis", "lapis,lapislazuli,lapiserz,lapis ore");
      group("#redstone", "redstone,redstoneerz,redstone ore");
      group("#emerald", "smaragd,smaragde,emerald,emeralds,smaragderz,emerald ore");
      group("#quartz", "quarz,quartz,netherquarz,nether quartz,quarzerz");
      group("#debris", "antiker schrott,ancient debris,debris,schrott,netherit schrott,antike trümmer");
      group("#sword", "schwert,sword,schwerter");
      group("#pickaxe", "spitzhacke,pickaxe,pick,pic,spitzhacken");
      group("#axe", "axt,axe,äxte,beil");
      group("#shovel", "schaufel,shovel,schippe");
      group("#hoe", "feldhacke,hoe");
      group("#helmet", "helm,helmet");
      group("#chestplate", "brustplatte,brustpanzer,chestplate");
      group("#leggings", "hose,leggings,beinschutz,pants");
      group("#boots", "stiefel,schuhe,boots,shoes");
      group("#armor", "rüstung,armor,armour");
      group("#food", "essen,food,nahrung,futter,etwas zu essen,was zu essen");
      group("#block", "blöcke,block,blocks,blocke,irgendein block");
      group("#weapon", "waffe,weapon,beste waffe");
      group("#gapple", "goldapfel,goldäpfel,gapple,gapples,golden apple,golden apples,goldener apfel");
      group("#heal", "heiltrank,heiltränke,healtrank,heal pot,heal pots,healing potion,healing potions,pots,pot,instant health");
      group("#potion", "trank,tränke,potion,potions");
      group("#bed", "bett,bed,betten,beds");
      group("#boat", "boot,boat,boote");
      group("#door", "tür,door,türen");
      group("#trash", "müll,mull,trash,garbage,junk,schrottzeug,abfall");
      group("end_crystal", "crystal,crystals,kristall,kristalle,end crystal,end crystals,endkristall,endkristalle,enderkristall,enderkristalle");
      group("respawn_anchor", "anker,anchor,anchors,seelenanker");
      group("totem_of_undying", "totem,totems,toten,totem der unsterblichkeit");
      group("ender_pearl", "perle,perlen,pearl,pearls,enderperle,enderperlen,ender pearl,ender pearls");
      group("experience_bottle", "xp,xp flasche,xp flaschen,xp bottle,xp bottles,erfahrungsfläschchen");
      group("obsidian", "obsidian,obi,obby");
      group("wind_charge", "windkugel,windkugeln,wind charge,wind charges,windcharge");
      group("firework_rocket", "rakete,raketen,rocket,rockets,feuerwerk,feuerwerksrakete,feuerwerksraketen,firework");
      group("mace", "mace,streitkolben");
      group("bow", "bogen,bow");
      group("shield", "schild,shield");
      group("torch", "fackel,fackeln,torch,torches");
      group("crafting_table", "werkbank,crafting table,workbench,crafter tisch");
      group("furnace", "ofen,furnace,öfen");
      group("chest", "kiste,truhe,chest,kisten,truhen,chests");
      group("stick", "stock,stöcke,stick,sticks");
      group("water_bucket", "wassereimer,water bucket,wasser,water");
      group("lava_bucket", "lavaeimer,lava bucket,lava");
      group("bucket", "eimer,bucket");
      group("cooked_beef", "steak,steaks,gebratenes rindfleisch");
   }
}
