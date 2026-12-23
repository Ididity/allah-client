package allahclient.core;

import java.util.Locale;

public enum Category {
   COMBAT("Combat", "Kämpfen und überleben"),
   CRYSTAL("Crystal", "Crystals, Anker und Löcher"),
   MACRO("Makros", "Mace, Lunge, Cart und andere Kombos"),
   MOVEMENT("Movement", "Laufen, fliegen, springen"),
   BARITONE("Baritone", "Wege, Abbauen und Suchen"),
   MINIGAMES("Minigames", "Spiele und Duelle"),
   WORLD("Welt", "Bauen, abbauen, Inventar"),
   RENDER("Render", "Alles, was du siehst"),
   HUD("HUD", "Anzeigen auf dem Bildschirm"),
   ACTIVE("Aktiv", "Alles, was gerade an ist"),
   CLIENT("Client", "Aussehen, Freunde, Server"),
   FAVORITES("Favoriten", "Deine markierten Module");

   private final String title;
   private final String desc;

   Category(String nullxx, String nullxxx) {
      this.title = nullxx;
      this.desc = nullxxx;
   }

   public String title() {
      return Lang.t(this.title);
   }

   public String desc() {
      return Lang.t(this.desc);
   }

   public String image() {
      return this.name().toLowerCase(Locale.ROOT);
   }
}
