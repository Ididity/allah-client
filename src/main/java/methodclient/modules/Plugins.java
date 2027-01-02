package methodclient.modules;

import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Notify;
import methodclient.core.ServerGate;
import methodclient.core.Setting;
import methodclient.util.Compat;
import methodclient.render.Theme;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Findet heraus, welche Plugins ein Server hat: aus seiner Befehlsliste und aus seinen Vorschlägen beim Tippen. */
public class Plugins extends Module {
   private static final String[] GUARDS = {
      "grim", "vulcan", "matrix", "spartan", "nocheatplus", "aac", "themis", "polar", "intave", "karhu", "verus", "negativity", "kauri", "horizon", "wraith",
      "godseye", "anticheat", "foxaddition", "warden", "sparky", "hawk", "medusa", "totemguard", "antiaura"
   };
   private static final Set<String> OWN = Set.of("minecraft", "bukkit", "spigot", "paper", "purpur", "brigadier", "fabric", "velocity", "bungeecord", "neoforge", "forge", "folia");
   private static final String[] ASK = {"/version ", "/bukkit:version ", "/ver ", "/about ", "/bukkit:help "};
   private final Setting.Bool ask;
   private final Setting.Bool auto;
   private final Set<String> found = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   private CompletableFuture<Suggestions> answer;
   private Object seen;
   private int step = -1;
   private int wait;
   private int joined;

   public Plugins() {
      super("Plugin-Scanner", Category.CLIENT, true, "Zeigt, welche Plugins und welches Anti-Cheat der Server hat, soweit er es verrät.");
      this.words = "Plugins Server Anticheat Scan Grim";
      this.defaultOn();
      this.action("Diesen Server", "Scannen", this::scan);
      this.ask = this.bool("Auch beim Server nachfragen", true)
         .tip("Fragt wie beim Tippen von /version nach Vorschlägen. Es wird kein Befehl ausgeführt. Aus: nur die Befehlsliste, die der Server von selbst schickt");
      this.auto = this.bool("Beim Beitreten still nachsehen", true).tip("Nur in der Befehlsliste, ohne den Server etwas zu fragen. Meldet sich nur, wenn etwas gefunden wurde");
   }

   private static boolean guard(String n) {
      String l = n.toLowerCase(Locale.ROOT);

      for (String g : GUARDS) {
         if (l.contains(g)) {
            return true;
         }
      }

      return false;
   }

   /** Befehle heißen oft „plugin:befehl“. Bekannte Anti-Cheats verraten sich auch durch ihren eigenen Befehl. */
   private void list() {
      for (CommandNode<?> c : Compat.commands().getChildren()) {
         String n = c.getName();
         int i = n.indexOf(':');
         if (i > 0) {
            this.add(n.substring(0, i));
         } else if (guard(n)) {
            this.add(n);
         }
      }
   }

   private void add(String n) {
      if (!n.isBlank() && n.length() < 48 && !OWN.contains(n.toLowerCase(Locale.ROOT))) {
         this.found.add(n);
      }
   }

   private void scan() {
      if (mc.getConnection() == null || mc.player == null) {
         Notify.warn(this.name, "Geh erst auf einen Server");
      } else {
         this.found.clear();
         this.list();
         this.answer = null;
         this.step = 0;
         this.wait = 0;
         if (this.ask.value) {
            Notify.good(this.name, "Suche läuft …");
         }
      }
   }

   private void result(boolean quiet) {
      List<String> bad = this.found.stream().filter(Plugins::guard).toList();
      if (this.found.isEmpty()) {
         if (!quiet) {
            Notify.warn(this.name, "Der Server verrät keine Plugins");
         }

         return;
      }

      Notify.push(
         this.name,
         bad.isEmpty() ? Lang.f("%s Plugins gefunden", this.found.size()) : Lang.f("%s Plugins, Anti-Cheat: %s", this.found.size(), String.join(", ", bad)),
         bad.isEmpty() ? -6501489 : -998308
      );
      if (!quiet) {
         MutableComponent c = Component.literal("[" + Theme.brand() + "] ").withStyle(Theme.cyber() ? ChatFormatting.AQUA : ChatFormatting.GOLD).append(Component.literal("Plugins (" + this.found.size() + "): ").withStyle(ChatFormatting.WHITE));
         int i = 0;

         for (String n : this.found) {
            c.append(Component.literal((i++ > 0 ? ", " : "") + n).withStyle(guard(n) ? ChatFormatting.RED : ChatFormatting.GREEN));
         }

         Compat.message(c);
      }
   }

   private static CompletableFuture<Suggestions> question(String s) {
      return mc.getConnection()
         .getSuggestionsProvider()
         .customSuggestion(new CommandContext<Object>(null, s, Map.of(), null, null, List.of(), StringRange.at(0), null, null, false));
   }

   @Override
   public void onTick() {
      if (mc.getConnection() == null) {
         return;
      }

      if (this.seen != mc.getConnection()) {
         this.seen = mc.getConnection();
         this.step = -1;
         this.answer = null;
         this.joined = 60;
      }

      if (this.joined > 0 && --this.joined == 0 && this.auto.value && this.step < 0 && !ServerGate.singleplayer()) {
         this.found.clear();
         this.list();
         this.result(true);
      }

      if (this.step >= 0) {
         if (this.answer != null) {
            if (this.answer.isDone()) {
               if (!this.answer.isCancelled() && !this.answer.isCompletedExceptionally()) {
                  for (Suggestion x : this.answer.join().getList()) {
                     String t = x.getText();
                     if (!t.startsWith("/") && mc.getConnection().getPlayerInfo(t) == null) {
                        int i = t.indexOf(':');
                        this.add(i > 0 ? t.substring(0, i) : t);
                     }
                  }

                  // /version hat geantwortet, mehr Fragen bringen nichts Neues
                  if (!this.answer.join().isEmpty()) {
                     this.step = ASK.length;
                  }
               }

               this.answer = null;
               this.wait = 10;
            } else if (--this.wait <= 0) {
               this.answer = null;
            }
         } else if (--this.wait <= 0) {
            if (!this.ask.value || this.step >= ASK.length) {
               this.step = -1;
               this.result(false);
            } else {
               this.answer = question(ASK[this.step++]);
               this.wait = 60;
            }
         }
      }
   }
}
