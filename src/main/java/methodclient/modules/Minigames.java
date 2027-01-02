package methodclient.modules;

import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.gui.FalconScreen;
import methodclient.gui.Minigame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Der Minigames-Tab: jedes Spiel ist ein Modul, das statt eines Schalters einen Bildschirm öffnet. */
public final class Minigames {
   static final Minecraft mc = Minecraft.getInstance();

   private Minigames() {
   }

   /** Öffnet den Spiel-Bildschirm, auch im Startbildschirm ohne Welt. Ein- oder ausgeschaltet ist so ein Modul nie. */
   public abstract static class Launcher extends Module {
      protected Launcher(String name, String desc) {
         super(name, Category.MINIGAMES, true, desc);
      }

      protected abstract Screen screen();

      @Override
      public boolean opens() {
         return true;
      }

      @Override
      protected void launch() {
         mc.gui.setScreen(this.screen());
      }
   }

   public static class Coinflip extends Launcher {
      public Coinflip() {
         super("Coinflip", "Münzwurf: Kopf oder Zahl.");
         this.words = "Coin Flip Münze Kopf Zahl";
      }

      @Override
      protected Screen screen() {
         return new Minigame.Coinflip(this);
      }
   }

   public static class Wheel extends Launcher {
      public Wheel() {
         super("Glücksrad", "Dreh am Rad, es bleibt auf einem Feld stehen.");
         this.words = "Wheel Glücksrad Rad Fortune";
      }

      @Override
      protected Screen screen() {
         return new Minigame.Wheel(this);
      }
   }

   public static class Giveaway extends Launcher {
      public Giveaway() {
         super("Giveaway", "Zieht aus den Namen einen zufälligen Gewinner.");
         this.words = "Giveaway Verlosung Gewinner";
      }

      @Override
      protected Screen screen() {
         return new Minigame.Giveaway(this);
      }
   }

   public static class Blackjack extends Launcher {
      public Blackjack() {
         super("Blackjack", "17 und 4 gegen den Dealer.");
         this.words = "Blackjack 17 und 4 Karten";
      }

      @Override
      protected Screen screen() {
         return new Minigame.Blackjack(this);
      }
   }

   public static class Snake extends Launcher {
      public Snake() {
         super("Snake", "Die Schlange wächst mit jedem Apfel.");
         this.words = "Snake Schlange";
      }

      @Override
      protected Screen screen() {
         return new Minigame.Snake(this);
      }
   }

   public static class Falcon extends Launcher {
      public Falcon() {
         super("Flappy Falke", "Flattere mit dem Falken durch die Lücken zwischen den Säulen. Jede Säule gibt einen Punkt.");
         this.words = "Flappy Bird Flappybird Vogel Falcon Falkenflug Flight fliegen";
      }

      @Override
      protected Screen screen() {
         return new FalconScreen(this);
      }

      @Override
      public String info() {
         return FalconScreen.best() > 0 ? Lang.f("Bestes: %s", FalconScreen.best()) : "";
      }
   }

   public static class Duel extends Launcher {
      public Duel() {
         super("Duell", "Fordere jemanden heraus, spiele und zahle den Gewinner automatisch aus.");
         this.words = "Duel Duell Wette 1v1 Pay";
      }

      @Override
      protected Screen screen() {
         return new Minigame.Duel(this);
      }
   }
}
