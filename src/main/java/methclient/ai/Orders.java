package methclient.ai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Versteht Aufträge in ganzen Sätzen, auf Deutsch und Englisch, ganz ohne Sprachmodell.
 * Jede Zeile in TABLE: Name des Auftrags, feste Angaben, Doppelpunkt, Muster. Die erste passende Zeile gilt.
 */
public final class Orders {
   private static final String GO = "geh|gehe|gehen|lauf|laufe|laufen|renn|renne|komm|fahr|beweg|bring|fuhr|fuhre|schick|go|walk|run|move|travel|head|come|take";
   private static final String SET = "stell|stelle|stellen|setz|setze|setzen|mach|mache|machen|ander|andere|dreh|drehe|schalt|schalte|nimm|set|change|put|make|turn|switch";
   private static final String BLOCKS = "[blocke|block|blocken|blocks|meter|meters|m|schritte|schritt|steps|step]";
   private static final String SHOW = "offne|offnen|zeig|zeige|zeigen|open|show";
   private static final String DEL = "losch|losche|loschen|entfern|entferne|entfernen|vergiss|delete|remove|forget|clear";
   private static final String MANY = "(wie viele|wieviele|wie viel|wieviel|how many|how much)";
   private static final String IHAVE = "(habe ich|hab ich|ich habe|ich hab|hab|do i have|have i got|i have)";

   private static final String[] TABLE = {
      // ---- Anhalten
      "stop: stop|stopp|stoppe|halt|anhalten|stehenbleiben|warte|abbrechen|abbruch|aufhoren|cancel|wait|freeze|genug|enough [it|das|es|alles|everything|moving|walking|damit|that|mining|laufen|digging|graben]",
      "stop: bleib|bleibe [stehen|da|stand]",
      "stop: hor|hore|horen auf [<x:text>]",
      "stop: brich|breche [das|es|alles] ab",
      "stop: lass [das|es|gut] [sein]",
      "stop: stay [there|here|still]",
      "stop: stand still",
      // ---- Gehen
      "goto: " + GO + " [dich] [zu|nach|to|hin|zur|zum|auf] [koordinaten|koordinate|position|stelle|coordinates|coords|xyz|punkt] [x] [=|:] <x:int> [y] [=|:] <y:int> [z] [=|:] <z:int> [hin]",
      "goto: " + GO + " [dich] [zu|nach|to|hin|zur|zum|auf] [koordinaten|koordinate|position|stelle|coordinates|coords|xz|punkt] [x] [=|:] <x:int> [z] [=|:] <z:int> [hin]",
      "step: " + GO + " <n:num> " + BLOCKS + " [nach|to|towards|in richtung|richtung|weiter] <d:dir>",
      "step: " + GO + " [nach|richtung|in richtung|to|towards] <d:dir> <n:num> " + BLOCKS,
      "step: " + GO + " [stuck|bisschen|etwas|ein stuckchen|bit|little] [weiter] [nach|richtung|in richtung|to|towards] <d:dir>",
      "togo p=home: " + GO + " [zuruck|back] (nach hause|heim|home|zur basis|zu basis|zu base|to base|zuhause|zu hause)",
      "togo p=home: bring mich (heim|nach hause|home)",
      "togo p=death: " + GO + " [zuruck|back] [zu|zum|to|dahin] (todesort|todespunkt|tod|grab|death point|death|grave|wo ich gestorben bin|where i died)",
      "togo: " + GO + " [zuruck|back] [zu|zum|zur|nach|to|hin] [wegpunkt|punkt|ort|waypoint|place|point] <p:place>",
      "toplayer: " + GO + " [zu|zum|to|hin|ruber] [spieler|player] <p:player>",
      "toblock: " + GO + " [zu|zum|zur|to] [nachste|nachsten|nachster|nachstem|nearest|closest|next] <b:block>",
      "follow: folg|folge|folgen|verfolg|verfolge|follow|chase [spieler|player] <p:player>",
      "follow: " + GO + " [spieler|player] <p:player> (hinterher|nach|after)",
      "follow: folg|folge|folgen|verfolg|verfolge|follow|chase [nachste|nachsten|nachstem|nearest|closest|irgendeinem|jemandem|jemand] [spieler|player|somebody|someone]",
      // ---- Abbauen, suchen, bauen
      "craft: craft|crafte|craften|crafting|bastel|bastle|basteln [<n:num>] [stuck|mal|x] <i:craftable>",
      "craft: stell|stelle|stellen|produzier [<n:num>] [stuck|mal|x] <i:craftable> her",
      "craft: " + SET + "|bau|baue|bauen|build [<n:num>] [stuck|mal|x] <i:craftable>",
      "mine: bau|baue|bauen|grab|grabe|graben|hack|hacke|mine|dig|schurf|schurfe|abbauen|mining|farm|farme [<n:num>] [stuck|mal|x|pieces|alle|alles|all|viel|viele|some|etwas] <b:block> [ab|aus|weg|out|up]",
      "mine: hol|hole|holen|besorg|besorge|besorgen|sammel|sammle|sammeln|get|collect|gather|fetch|bring|brauch|brauche|need [<n:num>] [stuck|mal|x|pieces|alle|alles|all|viel|viele|some|etwas] <b:block> [ab|ein|zusammen|her]",
      "find: such|suche|suchen|find|finde|finden|search|locate|look [for|nach] [nachste|nachsten|nachstes|nearest|closest|next] <b:block>",
      "find: (wo ist|wo sind|where is|where are) (nachste|nachsten|nachster|nachstes|nearest|closest|next) <b:block>",
      // ---- Inventar und Hände
      "offhand: nimm|nehme|nehmen|pack|packe|leg|lege|tu|steck|stecke|put|take|hold|halt|halte <i:item> [in|into|to] (nebenhand|zweite hand|linke hand|offhand|off hand|left hand|andere hand|other hand|second hand)",
      "slot: nimm|wechsel|wechsle|select|switch|geh|nehme [zu|auf|to] (platz|slot|hotbar platz|hotbar slot) <n:num>",
      "wear: zieh|ziehe|ziehen [beste|besten|best] (rustung|alles|sachen) an",
      "wear: (put on|wear|equip) [best] (armor|armour)",
      "wear: zieh|ziehe|ziehen <i:item> an",
      "wear: (put on|wear) <i:item>",
      "drop: wirf|werf|werfe|werfen|schmeiss|schmeisse|throw|toss [<n:num>|alle|alles|all|ganze|ganzen|jede|jeden] <i:item> (weg|raus|away|out|auf den boden|on the ground)",
      "drop: drop|dump|entsorg|entsorge [<n:num>|alle|alles|all|ganze|ganzen] <i:item>",
      "throw: wirf|werf|werfe|werfen|throw <i:item>",
      "throw: (benutz|benutze|nutz|nutze|use|trink|drink|zund|zunde) <i:item> [an]",
      "eat: iss|esse|essen|eat|futter [was|etwas|something|anything|food|essen|mal]",
      "eat: (heil|heile|heilen|heal) [dich|mich|me|myself]",
      "eat: iss|esse|essen|eat|futter <i:item>",
      "equip: nimm|nehme|nehmen|halt|halte|wechsel|wechsle|equip|hold|take|grab|select|switch|rust|ruste [zu|zum|zur|to] <i:item> [in die hand|in hand|in hande|in haupthand|raus|her|aus|aus dem inventar|from inventory]",
      "equip: hol|hole|zieh|ziehe|pull|get <i:item> (raus|in die hand|in hand|out|in my hand)",
      "put: setz|setze|setzen|platzier|platziere|stell|stelle|leg|lege|place|put <i:item> [hin|ab|vor mich|unter mich|down|here|there|hierhin|da hin|dahin]",
      "put: setz|setze|platzier|platziere|stell|stelle|place|put [es|ihn|sie|it|block|that] [hin|down|there]",
      "sort: sortier|sortiere|sortieren|raum|raume|ordne|sort|clean|tidy inventar|inventory|inv|sachen [auf|up]",
      // ---- Bewegungen
      "use: rechtsklick|rechtsklicke|rechtsklicken|rightclick|benutz|benutze|use [es|das|it|that]",
      "use: right click",
      "hit: linksklick|linksklicke|linksklicken|leftclick|attack|hit|swing [it|that]",
      "hit: left click",
      "hit: (hau|haue|schlag|schlage) [drauf|zu]",
      "jump: spring|springe|springen|hupf|hupfe|jump|hop [hoch|einmal|once|up]",
      "sneak on=0: (hor auf zu (schleichen|ducken)|steh auf|stop sneaking|stop crouching|stand up|nicht mehr schleichen)",
      "sneak on=1: schleich|schleiche|schleichen|duck|ducke|ducken|sneak|crouch [dich]",
      "turn: (dreh|drehe) [dich] um",
      "turn: turn around",
      "look: schau|schaue|guck|gucke|kuck|blick|blicke|dreh|drehe|look|turn|face [dich] [nach|zu|in richtung|richtung|to|towards|at|um] <d:dir>",
      "look: schau|schaue|guck|gucke|kuck|blick|blicke|dreh|drehe|look|turn|face [dich] [um] <n:num> [grad|degrees|degree|°] [nach|to] <d:dir>",
      "look: schau|schaue|guck|gucke|kuck|blick|blicke|dreh|drehe|look|turn|face [dich] [nach|zu|zum|in richtung|richtung|to|towards|at] [an] [spieler|player] <p:player> [an]",
      // ---- Chat
      "chat: schreib|schreibe|schreiben|sag|sage|send|sende|schick|schicke|say|write|type (in den chat|im chat|in chat|into chat|in the chat|an alle|allen|to everyone|to all) [:] <t:text>",
      "chat: schreib|schreibe|schreiben|sag|sage|send|sende|schick|schicke|say|write|type <t:text> (in den chat|im chat|in chat|into chat|into the chat|in the chat|an alle|allen|to everyone|to all)",
      "msg: schreib|schreibe|schreiben|sag|sage|schick|schicke|fluster|flustere|tell|msg|message|whisper|write|send [an|to|nachricht an|message to|spieler|player] <p:player> [:|dass|that|folgendes] <t:text>",
      "cmd: (fuhr|fuhre|gib|gebe|mach|mache|run|execute|do|nutz|nutze|schreib|benutz|benutze|use) (befehl|command|kommando) [/] <t:text> [aus|ein]",
      "chat: schreib|schreibe|write|type [:] <t:text>",
      // ---- Erinnern und Wecken
      "remind: erinner|erinnere|erinnern|remind in <t:time> [daran|an|dass|to|that|about|of] <x:text>",
      "remind: erinner|erinnere|erinnern|remind [daran|an|dass|to|that|about|of] <x:text> in <t:time>",
      "timer: " + SET + "|start|starte [timer|wecker|alarm|countdown] [auf|fur|von|for|of|to|in] <t:time> [timer|wecker|alarm|countdown]",
      "timer: [timer|wecker|alarm|countdown] [auf|fur|von|for|of|in] <t:time> [timer|wecker|alarm|countdown]",
      "timer: (weck|wecke|wake|sag|sage|meld|melde|gib|ping|tell|erinner|erinnere|remind) [dich|up|bescheid] in <t:time> [bescheid]",
      // ---- Makros
      "macrodel: " + DEL + " makro|macro [nummer|number] <n:num>",
      "macrodel: " + DEL + " makro|macro [auf|von|on|of|for] [taste|key] <k:key>",
      "macro: " + SET + "|erstell|erstelle|bau|baue|create|build makro|macro [auf|fur|on|for|with] [taste|key] <k:key> [:|das|that|which|welches|und zwar] <s:text>",
      "macro: " + SET + "|erstell|erstelle|bau|baue|create|build makro|macro [das|that|:] <s:text> (auf|on) [taste|key] <k:key>",
      // ---- Regeln
      "rules: (welche|was fur|which|what|zeig|zeige|list|show) [alle|all|deine|your] (regeln|regel|rules|aufpasser) [hast du|gibt es|do you have|are there|hab ich|habe ich]",
      "rulesdel: " + DEL + " [alle|all] (regeln|rules)",
      "rulesdel: " + DEL + " (regel|rule) [nummer|number] <n:num>",
      // ---- Orte
      "forget: " + DEL + " [wegpunkt|ort|punkt|waypoint|place|point] <p:place>",
      "places: (welche|was fur|which|what|zeig|zeige|list|show) [alle|all] (orte|wegpunkte|punkte|places|waypoints) [kennst du|gibt es|hast du|habe ich|hab ich|do you know|do i have|are there|you know]",
      "save: merk|merke|merken|remember|save|speicher|speichere [dir] [diesen|this|hier] (ort|platz|punkt|stelle|position|hier|place|spot|location|wegpunkt|waypoint) [hier] [als|unter|namens|as|called|named|mit dem namen] <v:text>",
      "save: merk|merke|merken|remember|save|speicher|speichere [dir] [diesen|this] (ort|platz|punkt|stelle|position|hier|place|spot|location|wegpunkt|waypoint) [hier]",
      "save: " + SET + "|mark|markier|markiere|erstell|erstelle|create (wegpunkt|waypoint|punkt) [hier|here] [namens|als|mit dem namen|as|called|named|name] <v:text>",
      "save: " + SET + "|mark|markier|markiere|erstell|erstelle|create (wegpunkt|waypoint|punkt) [hier|here]",
      "save: das (hier ist|ist hier|ist) (meine|mein) <v:home>",
      "save: this is my <v:home>",
      "far: (wie weit|how far) [ist|is|sind|is it|ist es] [bis|nach|zu|zum|zur|to|es] [weg|away|entfernt] <p:place> [weg|away|entfernt]",
      "far: (wie weit|how far) [ist|is|sind|is it|ist es] [bis|nach|zu|zum|zur|to|es] <x:int> [<y:int>] <z:int> [weg|away|entfernt]",
      "whereis: (wo ist|wo steht|where is|wie weit ist|how far is|how far away is) [spieler|player] <p:player> [weg|entfernt|gerade|away]",
      // ---- Auskunft aus dem Spiel
      "pos: (wo (bin|steh|stehe) ich|wo ich bin|wo sind wir|where am i|where i am|where are we) [gerade|hier]",
      "pos: [(was|wie|what|sag|sage|zeig|zeige|tell|show) [sind|ist|lauten|are|is]] (koordinaten|coords|kords|coordinates|position)",
      "biome: (welches biom|in welchem biom|was fur ein biom|was ist das fur ein biom|what biome|which biome|in which biome) [bin ich|ist das|is this|am i in|ist hier|are we in|is it|sind wir|am i]",
      "clock: (wie spat|wie viel uhr|wieviel uhr|what time|what is the time|whats the time|uhrzeit) [ist es|is it|haben wir|im spiel|ingame|in game|in minecraft|ist es im spiel|is it in game]",
      "clock: (wann wird es|wie lange [dauert es] [noch] bis|when is it|how long until) [es] (nacht|tag|dunkel|hell|night|day|dark|morgen|morning) [wird|ist]",
      "ping: [(wie|was|welchen|what|how|sag|zeig) [gut|hoch|schlecht|high|bad|good] [ist|is]] ping [habe ich|hab ich|do i have|gerade|ist das]",
      "tps: [(wie|was|what|how|wie viele|how many|sag|zeig) [gut|hoch|schlecht|high|bad|good] [ist|is|sind|are]] (tps|tickrate|lag|lags|laggt) [hat|has|server|habe ich|gibt es|der server|the server] [have|haben|does]",
      "tps: (laggt der server|ist der server lahm|is the server lagging|does the server lag)",
      "fps: [(wie|was|wie viele|wieviele|what|how many) [ist|is|sind|are]] fps [habe ich|hab ich|do i have|ist das]",
      "online: (wer|wie viele|wieviele|who|how many|welche) [spieler|leute|players|people] (ist|sind|is|are|spielen) [alles|alle] [online|da|auf dem server|on the server|on|hier]",
      "near: (wer|was|who|what) (ist|sind|is|are) [alles] (in der nahe|in meiner nahe|nahe|nah|neben mir|um mich herum|near|nearby|close|around|around me|near me|next to me)",
      "near: (ist|is) (jemand|einer|wer|anyone|anybody|someone) [in der nahe|in meiner nahe|nahe|nah|near|nearby|close|around|da|hier|near me|around me]",
      "health: " + MANY + " (leben|herzen|herz|hp|health|hearts) (hat|does|has) <p:player> [have|noch|left]",
      "health: [" + MANY + "|wie|how] (leben|herzen|hp|health|hearts) [" + IHAVE + "] [noch|left]",
      "food: (" + MANY + " (hunger|essen|food) [" + IHAVE + "]|habe ich hunger|hab ich hunger|bin ich hungrig|am i hungry|wie hungrig bin ich)",
      "hand: (was (habe|hab|halte) ich (in der hand|in hand|da in der hand|da)|was ist (in meiner hand|das fur ein item|in der hand)|what am i holding|what is (in my hand|this item|in hand)|whats in my hand)",
      "armor: (wie|was|how|what|zustand) [gut|kaputt|ganz|good|broken|ist mit|lange halt|lang halt] [ist|is|sind] (rustung|armor|armour) [noch|still|haltbar]",
      "effects: (welche|was fur|what|which) (effekte|tranke|effects|potions) " + IHAVE + " [gerade|active|aktiv]",
      "effects: (welche|was fur|what|which) (effekte|effects) [wirken|sind|are] [aktiv|active|an]",
      "xp: (" + MANY + "|welches|what|which) (level|xp|erfahrung|levels|erfahrungspunkte) [" + IHAVE + "|bin ich|am i]",
      "count: " + MANY + " <i:item> [" + IHAVE + "|sind|sind es|are|are there|gibt es] [im inventar|in inventory|left|dabei|ubrig|insgesamt|in my inventory|in der tasche]",
      "count: (habe ich|hab ich|do i have|have i got) [genug|noch|any|enough|irgendwo|genugend] <i:item> [dabei|im inventar|left|in my inventory|in der tasche]",
      "target: (was ist das|was ist (dies|das da|dieser block|dieses ding|dieses tier)|was schau ich [da] an|was schaue ich [da] an|was ist das (fur ein|da fur ein) (block|tier|mob|ding|vieh|monster)|what is (this|that|this block|that block|this thing)|whats (this|that)|what am i looking at)",
      // ---- Rechnen
      "stacks: " + MANY + " (stacks|stapel) (sind|are|ist|machen|is|geben) <n:num> [<i:item>]",
      "stacks: <n:num> (in|als|as) (stacks|stapel)",
      "nether: (nether|im nether|in the nether|nether koordinaten|netherkoordinaten|nether coordinates|nether coords) [von|fur|for|of] <x:int> <z:int>",
      "nether: (rechne|was ist|was sind|wo ist|wo ware|convert|what is|where is) [x] <x:int> [z] <z:int> [im|in den|in the|ins|to] nether [um]",
      "nether: (was sind|wie sind|wo bin ich|where am i|what are|wo ware ich|wo ware das) [meine|my] [nether koordinaten|netherkoordinaten|nether coordinates|nether coords|im nether|in the nether]",
      "coin: (wirf|werf|werfe|flip|toss|throw) (munze|coin|munzwurf|geldstuck)",
      "coin: (kopf oder zahl|heads or tails|munzwurf|coin flip)",
      "dice: wurfel|wurfle|wurfeln|roll [dice|eine zahl|number|zahl] [bis|von 1 bis|zwischen 1 und|1 bis|up to|from 1 to|between 1 and|w|d] [<n:num>]",
      "dice: (zufallszahl|random number|zahl) [bis|von 1 bis|zwischen 1 und|1 bis|up to|from 1 to|between 1 and] [<n:num>]",
      "pick: (wahl|wahle|entscheid|entscheide|choose|pick|decide|such) [dich|aus|one] [zwischen|between|:|fur] <t:text>",
      // ---- Client
      "profile do=list: (welche|was fur|which|what|zeig|zeige|list|show) [alle|all] (profile|profiles) [gibt es|habe ich|hab ich|hast du|do i have|are there]",
      "profile do=load: lad|lade|laden|load|nimm|wechsel|wechsle|switch [zu|zum|auf|to] (profil|profile) <v:text>",
      "profile do=load: lad|lade|laden|load|nimm|wechsel|wechsle|switch [zu|zum|auf|to] <v:profile> [profil|profile]",
      "profile do=save: speicher|speichere|speichern|sicher|sichere|save [alles|das|einstellungen|settings|config|this|everything] [als|as|unter|under|im|in] (profil|profile) [namens|named|called|als|as] <v:text>",
      "profile do=del: " + DEL + " (profil|profile) <v:profile>",
      "friend do=list: (wer|welche|who|which|zeig|zeige|list|show) [sind|are] [alle|all|meine|my] (freunde|friends) [habe ich|hab ich|do i have]",
      "friend do=add: fug|fuge|add|nimm <p:word> [als|zu|to|as|zum|bei] (freund|freunden|freundin|friend|friends|freunde|freundesliste|friend list) [hinzu|auf]",
      "friend do=add: <p:word> (ist|is) (freund|friend|freundin|kumpel)",
      "friend do=del: (" + DEL + "|unfriend) <p:word> [als|von|aus|from|as] [freund|freunden|freunde|friends|friend|freundesliste|friend list]",
      "friend do=del: <p:word> (ist|is) (kein freund|not friend|no friend|nicht freund|kein freund mehr)",
      "style v=1: " + SET + "|wechsel|wechsle|geh|use|activate|aktivier|aktiviere [zu|zum|auf|in|to] (cyber|neon) [stil|style|look|design|client|modus|mode|aussehen]",
      "style v=0: " + SET + "|wechsel|wechsle|geh|use|activate|aktivier|aktiviere [zu|zum|auf|in|to] (kristall|crystal|meth|eis|ice|normal|normalen|normales) (stil|style|look|design|modus|mode|aussehen)",
      "theme: " + SET + "|wechsel|wechsle|use|farb|farbe [alles|client|menu|design|farbe|farben|color|colour|colors|theme|hud|everything|all] [auf|in|to|zu] <c:theme> [als|as] [farbe|farben|thema|theme|design|color|colour]",
      "lang v=1: " + SET + "|wechsel|wechsle [client|sprache|language|menu|alles|everything] [auf|in|to|zu] (deutsch|german)",
      "lang v=2: " + SET + "|wechsel|wechsle [client|sprache|language|menu|alles|everything] [auf|in|to|zu] (englisch|english)",
      "lang v=1: (red|rede|sprich|speak|talk|antworte|answer) [auf|in] (deutsch|german)",
      "lang v=2: (red|rede|sprich|speak|talk|antworte|answer) [auf|in] (englisch|english)",
      "time: " + SET + " [es|it|zeit|time|uhrzeit|tageszeit] [auf|zu|to] <v:daytime>",
      "screen: " + SHOW + "|start|starte|spiel|spiele|play|mach|geh|go [ins|in|into|to|zu|zum|ein] <s:screen> [auf|spielen]",
      "active: (welche|was fur|which|what) [module|modul|modules|hacks|cheats|mods] (sind|laufen|habe ich|hab ich|are|do i have) [alles|alle] [an|aktiv|eingeschaltet|on|enabled|active|running]",
      "active: was (ist|lauft|hab ich|habe ich) [alles] (an|aktiv|eingeschaltet)",
      "reset: " + SET + "|reset <m:module> (zuruck|auf standard|auf normal|to default|to normal|auf anfang|zurucksetzen)",
      "reset: reset <m:module> [settings|einstellungen]",
      "unbind: (" + DEL + "|nimm|unbind) [taste|key|tasten|bind|keybind] [von|bei|fur|for|of|from] <m:module> [weg|taste|key]",
      "level: " + SET + " <m:module> [auf|to|stufe|stil|style|level] <v:level>",
      "level: <m:module> (auf|to|stufe|stil|style|level) <v:level>",
      "set: " + SET + " [bei|von|in|im|vom|of|for|on|at] <m:module> [bei|von|of] <s:setting> [auf|to|=|ist|gleich|bis|an|nach] <v:text>",
      "set: " + SET + " <s:setting> [von|bei|in|im|vom|of|for|on|at|fur] <m:module> [auf|to|=|ist|gleich|bis|nach] <v:text>",
      "set: <m:module> <s:setting> [auf|to|=|:] <v:text>",
      "set: <s:setting> [von|bei|of|for|fur|vom] <m:module> [auf|to|=|:] <v:text>",
      "more: erhoh|erhohe|vergrosser|vergrossere|steiger|steigere|increase|raise|verringer|verringere|verkleiner|verkleinere|senk|senke|reduzier|reduziere|decrease|lower|reduce <s:setting> [von|bei|of|for|fur|vom|in] <m:module> [um|by] [<n:num>]",
      "more: erhoh|erhohe|vergrosser|vergrossere|steiger|steigere|increase|raise|verringer|verringere|verkleiner|verkleinere|senk|senke|reduzier|reduziere|decrease|lower|reduce [bei|von|of|for] <m:module> <s:setting> [um|by] [<n:num>]",
      "more: " + SET + " <s:setting> [von|bei|of|for|fur|vom|in] <m:module> [viel|etwas|bisschen|much|bit|little] <w:more>",
      "more: " + SET + " [bei|von|of|for|in] <m:module> <s:setting> [viel|etwas|bisschen|much|bit|little] <w:more>",
      "bind: leg|lege|legen|pack|packe|bind|binde|binden|tu|map|" + SET + " <m:module> [auf|to|on] [taste|key|die] <k:key>",
      "bind: leg|lege|legen|pack|packe|bind|binde|binden|tu|map|" + SET + " [taste|key] <k:key> [auf|fur|for|to] <m:module>",
      "bind: <m:module> (auf|to|on) [taste|key] <k:key>",
      "bind: [taste|key] <k:key> (fur|for|ist|is) <m:module>",
      "option: " + SET + "|wechsel|wechsle <m:module> [auf|to|=|zu|in|nach] <v:text>",
      "option: <m:module> (auf|to|=) <v:text>",
      "about: (was (ist|macht|kann|bringt|tut|heisst|bedeutet)|wofur ist|wozu ist|wozu dient|erklar|erklare|what (is|does|can)|explain|tell about|wie (geht|funktioniert)|how does|whats) [modul|module] <m:module> [do|gut|da|work|eigentlich|mean|genau]",
      "open: " + SHOW + "|mach [einstellungen|settings|optionen|options] [von|of|for|zu] <m:module> [einstellungen|settings|auf|optionen|options]",
      // ---- Reden
      "undo: (ruckgangig|undo|revert) [that|das|it|es|machen|bitte]",
      "undo: (mach|mache|nimm|nehme) [das|es|alles] (ruckgangig|zuruck|wieder zuruck|ungeschehen)",
      "again: (nochmal|noch einmal|noch mal|again|one more time|once more|do it again|do that again|repeat|wiederhole|wiederhol) [das|es|that|it|bitte]",
      "again: (mach|mache) [das|es] (nochmal|noch einmal|noch mal|wieder)",
      "doing: (was machst du|was tust du|what are you doing|woran arbeitest du) [gerade|da|now|right now]",
      "help: (was kannst du|was konntest du|what can you do|hilfe|help|befehle|commands|was geht alles|was kann ich [dir] sagen|what can i say|wobei kannst du helfen) [alles|machen|tun|all|for me|so]",
      "who: (wer bist du|was bist du|wie heisst du|who are you|what are you|what is your name|whats your name|stell dich vor)",
      "maker: (wer hat dich (gemacht|programmiert|gebaut|erfunden|erschaffen)|who (made|created|built) you)",
      "joke: [erzahl|erzahle|tell|mach|sag|kennst] [noch] (witz|joke|einen witz|joke|was lustiges|something funny)",
      "thanks: (danke|dankeschon|vielen dank|thanks|thank you|thx|merci|ty) [dir|schon|sehr|a lot|so much|very much|man|dir methy]",
      "thanks: (super|perfekt|nice|geil|cool|toll|gut gemacht|well done|good job|great|perfect|stark|krass|stabil) [danke|gemacht|thanks|job]",
      "fine: (wie gehts|wie geht es|wie geht es dir|how are you|alles gut|alles klar|was geht|whats up|what is up|wie laufts) [dir|heute|today|so|bei dir]",
      "hello: (hallo|hallochen|hi|hey|moin|moinsen|servus|hello|guten (morgen|tag|abend)|good (morning|evening)|sup|salam|salut|huhu) [methy|du|da|there|zusammen]",
      "bye: (tschuss|ciao|bye|gute nacht|good night|bis dann|bis spater|see you|auf wiedersehen|cya) [methy|du]"
   };

   /** Worauf sie aufpassen kann: wenn das eintritt, passiert der Rest vom Satz. */
   private static final String[] WHEN = {
      "key: ich [taste|auf taste|auf die taste] <k:key> (drucke|drucken|drucke|presse|klicke)",
      "key: (i press|i hit|pressing) [key] <k:key>",
      "health: ich [nur noch|weniger als|unter|noch] <n:num> (herzen|herz|leben|hp) [oder weniger|habe|hab|bin|leben|falle|komme]",
      "health: (leben|gesundheit|hp|health) [ist|sind|is|are|sinkt|fallt|fallen|drops|goes|falls|geht] (unter|below|under|less than|weniger als) <n:num> [herzen|herz|leben|hp|hearts|health|fallt|sinkt|ist|sind|geht|gehen|fallen]",
      "health: (i have|im|i am|i drop|i fall|i get) [less than|under|below|only|to] <n:num> (hearts|heart|hp|health) [left|or less]",
      "food: ich (hunger habe|hunger hab|hungrig bin|hunger bekomme)",
      "food: (i am hungry|im hungry|i get hungry)",
      "food: (hunger|essen|food) (unter|below|under) <n:num> [ist|sinkt|fallt]",
      "player: <p:player> [in die nahe|in meine nahe|naher|nah|in der nahe] (kommt|ist|auftaucht|comes|is|gets) [close|near|nearby|closer|in der nahe|in range|naher|nah]",
      "player: (jemand|einer|wer|spieler|gegner|someone|somebody|anyone|anybody|player|enemy|leute) [in die nahe|in meine nahe|naher|nah|in der nahe|in meiner nahe|hier] (kommt|ist|auftaucht|sind|kommen|comes|is|gets|shows) [close|near|nearby|closer|in der nahe|in range|naher|nah|up|here]",
      "mob: <e:mob> [in die nahe|in meine nahe|naher|nah|in der nahe|hier] (kommt|ist|auftaucht|sind|kommen|comes|is|gets|shows) [close|near|nearby|closer|in der nahe|in range|naher|nah|up|here]",
      "full: (inventar|inventory|inv) (voll|full) [ist|is|wird]",
      "full: (inventar|inventory|inv) (ist|is|wird|gets) (voll|full)",
      "less: ich [nur noch|weniger als|unter] <n:num> <i:item> [habe|hab|dabei habe]",
      "less: (i have|i got) [less than|under|below|only|fewer than] <n:num> <i:item> [left]",
      "less n=1: ich (keine|keinen|kein) <i:item> [mehr] [habe|hab|dabei habe]",
      "less n=1: i (have no|have no more|run out of|am out of|dont have any|have no) <i:item> [left|more]",
      "have: ich <n:num> <i:item> (habe|hab|gesammelt habe|zusammen habe)",
      "have: i have <n:num> <i:item>",
      "night: es (nacht|dunkel|abend) (wird|ist)",
      "night: (it is|it gets|its|it becomes|it turns) (night|dark)",
      "day: es (tag|hell|morgen) (wird|ist)",
      "day: (it is|it gets|its|it becomes) (day|light|bright|morning)",
      "rain: (es regnet|es anfangt zu regnen|it rains|it starts raining|it is raining|regen kommt)",
      "fire: (ich brenne|ich in brand gerate|i am burning|im burning|i burn|i am on fire|im on fire|i catch fire)",
      "hurt: (ich (getroffen werde|schaden bekomme|geschlagen werde|angegriffen werde|schaden nehme)|mich (jemand|einer|wer) (schlagt|trifft|angreift|haut)|i (get hit|take damage|am attacked|get attacked)|someone hits me)",
      "dead: (ich (sterbe|gestorben bin|tot bin)|i (die|am dead|died))",
      "there: (ich (da bin|angekommen bin|dort bin|da angekommen bin)|i (arrive|am there|get there))",
      "said: (jemand|einer|wer|someone|somebody|im chat|in chat) <t:text> (schreibt|sagt|writes|says|steht)",
      "said: (jemand|einer|wer|someone|somebody) (schreibt|sagt|writes|says) <t:text>",
      "said: <p:player> <t:text> (schreibt|sagt|writes|says)",
      "said: <p:player> (schreibt|sagt|writes|says) <t:text>"
   };
   private static final Set<String> IF = Set.of("wenn", "falls", "sobald", "if", "when", "whenever", "once");

   /** Handgriffe für ein Makro. */
   private static final String[] STEPS = {
      "rechts: (rechtsklick|rechtsklicke|rechtsklicken|rightclick|right click|benutz|benutze|benutzen|use|use it) [<n:num>] [mal|times|x]",
      "rechts: <n:num> [mal|times|x] (rechtsklick|rechtsklicke|rechtsklicken|rightclick|right click)",
      "links: (linksklick|linksklicke|linksklicken|leftclick|left click|schlag|schlage|schlagen|hau|hit|attack|swing) [zu|drauf|it] [<n:num>] [mal|times|x]",
      "links: <n:num> [mal|times|x] (linksklick|linksklicke|linksklicken|leftclick|left click|schlagen|hit)",
      "halten: (halt|halte|halten|hold) (rechtsklick|rechte maustaste|right click|rechts|use) [fur|for] <t:time>",
      "halten: (halt|halte|halten|hold) [fur|for] <t:time> (rechtsklick|rechte maustaste|right click|rechts) [gedruckt]",
      "halten: (rechtsklick|right click) (halten|hold) [fur|for] [<t:time>]",
      "platz: [nimm|wechsel|wechsle|select|switch|geh] [zu|auf|to] (platz|slot|hotbar) <n:num>",
      "item: [nimm|nehme|nehmen|wechsel|wechsle|halt|halte|take|select|switch|hold|equip|grab] [zu|zum|to] <i:item> [in die hand|in hand]",
      "item2: (setz|setze|setzen|platzier|platziere|place|put|benutz|benutze|use|wirf|werf|throw|iss|eat|trink|drink) <i:item> [hin|down|ab]",
      "spring: (spring|springe|springen|jump|hupf|hupfe)",
      "schleich: (schleich|schleiche|schleichen|sneak|crouch|duck|ducken) [an|on]",
      "steh: (schleichen aus|aufstehen|steh auf|nicht mehr schleichen|hor auf zu schleichen|stop sneaking|unsneak|stand up)",
      "sprint: (sprint|sprinte|sprinten|renn|rennen|run)",
      "dreh: (dreh|drehe|drehen|turn|schau|look) [dich] [um] <n:num> [grad|degrees|°] [nach|to] <d:dir>",
      "schau: (schau|schaue|guck|blick|look) [nach|to] <d:dir>",
      "gegner: (schau|schaue|guck|blick|ziel|ziele|look|aim) [auf|zu|zum|at|to] (gegner|gegner an|enemy|spieler|player)",
      "tausch: (tausch|tausche|swap|wechsel|wechsle) (nebenhand|hande|hands|offhand|hand)",
      "weg: (wirf|werf|drop|throw) [es|das|it] [weg|away]",
      "zuruck: (zuruck|back|vorheriger platz|wechsel zuruck|switch back|alter platz|previous slot) [zum alten platz|to the old slot|wechseln]",
      "warte: (warte|warten|wait|pause) [<t:time>]",
      "warte: (warte|warten|wait|pause) <n:num> (ticks|tick)",
      "text: (schreib|schreibe|schreiben|sag|sage|say|write|type) [in den chat|im chat] [:] <x:text>"
   };

   private record Line(String what, Map<String, Object> fixed, Grammar g) {
   }

   private static final List<Line> MAIN = lines(TABLE);
   private static final List<Line> CONDS = lines(WHEN);
   private static final List<Line> HANDS = lines(STEPS);

   private Orders() {
   }

   private static List<Line> lines(String[] all) {
      List<Line> l = new ArrayList<>();
      for (String s : all) {
         int e = s.indexOf(": ");
         String[] head = s.substring(0, e).split(" ");
         Map<String, Object> fixed = new HashMap<>();
         for (int i = 1; i < head.length; i++) {
            int q = head[i].indexOf('=');
            String v = head[i].substring(q + 1);
            fixed.put(head[i].substring(0, q), v.matches("\\d+") ? (Object)Double.valueOf(v) : v);
         }

         l.add(new Line(head[0], fixed, Grammar.of(s.substring(e + 2))));
      }

      return l;
   }

   private static Order first(List<Line> l, String raw, Book book) {
      List<Grammar.Tok> w = Grammar.cut(raw);
      if (w.isEmpty() || w.size() > 60) {
         return null;
      }

      for (Line x : l) {
         Map<String, Object> m = x.g.match(raw, w, book, a -> book.fits(x.what, a));
         if (m != null) {
            m.putAll(x.fixed);
            return new Order(x.what, m, raw.strip());
         }
      }

      return null;
   }

   /** Ein einzelner Auftrag, ohne ihn zu zerteilen. null: keiner. */
   static Order one(String s, Book book) {
      String raw = Grammar.tidy(s.strip());
      if (raw.startsWith("/") && raw.length() > 1) {
         return new Order("cmd", Map.of("t", raw.substring(1).strip()), raw);
      }

      List<Grammar.Tok> w = Grammar.cut(raw);
      if (w.isEmpty()) {
         return null;
      }

      // Nur nette Wörter: Hey Methy
      if (w.stream().allMatch(t -> Grammar.filler(t.w()))) {
         return w.stream().anyMatch(t -> t.w().startsWith("met") || t.w().equals("hey") || t.w().equals("yo") || t.w().equals("na")) ? new Order("hello", Map.of(), raw) : null;
      }

      Order o = when(raw, w, book);
      if (o != null) {
         return o;
      }

      o = every(raw, w, book);
      if (o != null) {
         return o;
      }

      Double v = Numbers.calc(ASK.matcher(raw).replaceFirst(""));
      if (v != null) {
         return new Order("calc", Map.of("v", v), raw);
      }

      o = first(MAIN, raw, book);
      return o != null && !o.what().isEmpty() ? o : null;
   }

   private static final java.util.regex.Pattern ASK = java.util.regex.Pattern.compile("(?iu)^\\s*((hey|ey|sag mal|methy|bitte|was|wie|wieviel|viel|ist|sind|macht|ergibt|gibt|rechne|berechne|mir|mal|aus|what|what's|is|are|calculate|how|much)[\\s,:]+)+");

   /** Wenn X, dann Y. Oder andersherum: Y, wenn X. */
   private static Order when(String raw, List<Grammar.Tok> w, Book book) {
      int at = -1;
      for (int i = 0; i < w.size() && at < 0; i++) {
         if (IF.contains(w.get(i).w()) || w.get(i).w().equals("as") && i + 2 < w.size() && w.get(i + 1).w().equals("soon")) {
            at = i;
         }
      }

      if (at < 0) {
         return null;
      }

      int skip = w.get(at).w().equals("as") ? 3 : 1;
      boolean front = true;
      for (int i = 0; i < at; i++) {
         front &= Grammar.filler(w.get(i).w()) || w.get(i).w().equals("immer") || w.get(i).w().equals("always");
      }

      if (front) {
         // Wo hört das Wenn auf? Die erste Stelle, an der beide Hälften einen Sinn ergeben
         for (int i = at + skip + 1; i < w.size(); i++) {
            String a = raw.substring(w.get(at + skip).from(), w.get(i - 1).to()), b = raw.substring(w.get(i).from());
            Order o = join(a, b, raw, book);
            if (o != null) {
               return o;
            }
         }
      } else if (at + skip < w.size()) {
         return join(raw.substring(w.get(at + skip).from()), raw.substring(0, w.get(at - 1).to()), raw, book);
      }

      return null;
   }

   private static final java.util.regex.Pattern TELL = java.util.regex.Pattern.compile("(?iu)^(dann\\s+|then\\s+)?(bitte\\s+)?(sag|sage|gib|meld|melde|warn|warne|tell|warn|let|notify|alert)\\s*(mir|dich|mich|me)?\\s*(bitte)?\\s*(bescheid|know)?$");

   private static Order join(String cond, String then, String raw, Book book) {
      Order c = first(CONDS, cond, book);
      if (c == null) {
         return null;
      }

      then = then.strip();
      if (c.what().equals("key")) {
         return steps(then, book) == null ? null : new Order("macro", Map.of("k", c.with().get("k"), "s", then), raw);
      }

      if (!TELL.matcher(then).matches() && split(then, book) == null) {
         return null;
      }

      Map<String, Object> m = new HashMap<>(c.with());
      m.put("if", c.what());
      m.put("do", TELL.matcher(then).matches() ? "" : then);
      m.put("cond", cond.strip());
      return new Order("when", m, raw);
   }

   /** Alle fünf Minuten irgendetwas. */
   private static Order every(String raw, List<Grammar.Tok> w, Book book) {
      for (int i = 0; i < w.size(); i++) {
         String t = w.get(i).w();
         if (t.equals("alle") || t.equals("every") || t.equals("jede") || t.equals("jeden")) {
            List<Grammar.Hit> h = Numbers.time(w, i + 1);
            double sec = h.isEmpty() ? unit(w, i + 1) : (Double)h.get(0).value();
            int end = i + 1 + (h.isEmpty() ? 1 : h.get(0).words());
            if (sec <= 0.0) {
               continue;
            }

            String rest = (raw.substring(0, w.get(i).from()) + (end < w.size() ? raw.substring(w.get(end).from()) : "")).strip();
            return rest.isEmpty() || split(rest, book) == null ? null : new Order("every", Map.of("t", sec, "do", rest), raw);
         }
      }

      return null;
   }

   private static double unit(List<Grammar.Tok> w, int i) {
      String s = i < w.size() ? w.get(i).w() : "";
      return s.startsWith("minute") ? 60.0 : s.startsWith("stunde") || s.startsWith("hour") ? 3600.0 : s.startsWith("sekunde") || s.startsWith("second") ? 1.0 : 0.0;
   }

   // ---------------------------------------------------------------- Mehrere Aufträge in einem Satz

   private static final java.util.regex.Pattern HARD = java.util.regex.Pattern.compile("(?iu)\\s*(?:;|,?\\s+(?:und\\s+)?(?:danach|anschließend|anschliessend|daraufhin)\\s+|,?\\s+(?:und|and)\\s+(?:dann|then)\\s+|,\\s*(?:dann|then)\\s+|\\s+dann\\s+|\\s+(?:after that|afterwards)\\s+)\\s*");
   private static final java.util.regex.Pattern SOFT = java.util.regex.Pattern.compile("(?iu)\\s+(?:und|and|sowie)\\s+|\\s*,\\s+|(?<=[.!?])\\s+");

   /** Alle Aufträge aus dem Satz, der Reihe nach. null: Da war etwas dabei, das ich nicht verstehe. */
   static List<Order> split(String s, Book book) {
      s = s.strip();
      if (s.isEmpty()) {
         return null;
      }

      // Ein Wenn gilt für den ganzen Rest
      List<Grammar.Tok> w = Grammar.cut(Grammar.tidy(s));
      if (!w.isEmpty()) {
         Order o = when(Grammar.tidy(s), w, book);
         if (o != null) {
            return List.of(o);
         }
      }

      String[] hard = HARD.split(s);
      if (hard.length > 1) {
         List<Order> l = new ArrayList<>();
         for (String p : hard) {
            List<Order> x = p.isBlank() ? List.of() : split(p, book);
            if (x == null) {
               l = null;
               break;
            }

            l.addAll(x);
         }

         if (l != null && !l.isEmpty()) {
            return l;
         }
      }

      Order whole = one(s, book);
      if (whole != null) {
         return List.of(whole);
      }

      List<Order> l = soft(s, book, 0);
      if (l != null) {
         return l;
      }

      Map<String, Boolean> m = book.switches(s);
      return m.isEmpty() ? null : List.of(new Order("switch", new HashMap<>(m), s));
   }

   /** Teilt an einem Und oder Komma, wenn danach jeder Teil für sich einen Sinn ergibt. */
   private static List<Order> soft(String s, Book book, int depth) {
      java.util.regex.Matcher m = SOFT.matcher(s);
      while (depth < 6 && m.find()) {
         String a = s.substring(0, m.start()).strip(), b = s.substring(m.end()).strip();
         if (a.isEmpty() || b.isEmpty()) {
            continue;
         }

         List<Order> x = single(a, book);
         if (x == null) {
            continue;
         }

         List<Order> y = single(b, book);
         y = y == null ? soft(b, book, depth + 1) : y;
         if (y != null) {
            List<Order> l = new ArrayList<>(x);
            l.addAll(y);
            // Nur Module: das versteht das Schalten am Stück besser
            return l.stream().allMatch(o -> o.what().equals("switch")) ? null : l;
         }
      }

      return null;
   }

   private static List<Order> single(String s, Book book) {
      Order o = one(s, book);
      if (o != null) {
         return List.of(o);
      }

      Map<String, Boolean> m = book.switches(s);
      return m.isEmpty() ? null : List.of(new Order("switch", new HashMap<>(m), s));
   }

   // ---------------------------------------------------------------- Makros

   private static final java.util.regex.Pattern NEXT = java.util.regex.Pattern.compile("(?iu)\\s*(?:[;,]|\\s(?:und|and)\\s+(?:dann|then|danach)\\s|\\s(?:und|and)\\s|\\s(?:dann|then|danach|anschließend|anschliessend)\\s)\\s*(?:(?:und|and)\\s+)?(?:(?:dann|then|danach)\\s+)?");

   /** Die Handgriffe für ein Makro, der Reihe nach. Was kein Handgriff ist, aber ein Auftrag, wird einer vom Typ order. null: nicht verstanden. */
   static List<Order> steps(String s, Book book) {
      List<Order> l = new ArrayList<>();
      String[] p = NEXT.split(" " + s.strip().replaceAll("[.!]+$", "") + " ");
      for (int i = 0; i < p.length; i++) {
         if (p[i].isBlank()) {
            continue;
         }

         Order o = first(HANDS, Grammar.tidy(p[i].strip()), book);
         // Ein Auftrag darf auch über mehrere Kommas gehen, darum erst lang, dann kurz
         if (o == null) {
            for (int n = Math.min(p.length, i + 3); n > i && o == null; n--) {
               String t = String.join(", ", java.util.Arrays.copyOfRange(p, i, n)).strip();
               if (split(t, book) != null) {
                  o = new Order("order", Map.of("x", t), t);
                  i = n - 1;
               }
            }
         }

         if (o == null) {
            return null;
         }

         l.add(o);
      }

      return l.isEmpty() ? null : l;
   }
}
