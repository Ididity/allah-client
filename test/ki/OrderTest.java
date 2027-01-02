package methodclient.ai;
public final class OrderTest {
   static int bad;
   static void ok(boolean is, boolean want, String t) { if (is != want) { bad++; System.out.println("FALSCH (soll " + want + "): " + t); } }
   public static void main(String[] a) {
      for (String t : new String[]{"Mach das Licht an", "Turn on the lights", "Mach Magiel Aura aus", "Schalte den Fernseher aus!", "Kannst du bitte Gurkensalat ausschalten", "Deaktiviere Schlem", "enable the thing"}) ok(Wish.order(t), true, "order " + t);
      for (String t : new String[]{"Fang an", "Hör dir das an", "Zieh Netherite an", "Start telling me a story", "Mach mir ein Rezept für eine Spitzhacke", "Erzähl mir eine Geschichte, fang an", "Was macht Kill Aura an?", "Stell dir vor, du bist aus Holz", "Mach das nicht an", "Wie geht es dir", "Greif ihn an", "Mach mal eine Liste mit allen Mobs", "Schau dir das an und sag was dazu"}) ok(Wish.order(t), false, "order " + t);
      for (String t : new String[]{"Magiel aura ist jetzt aus und die Vollbox ist aktiviert.", "Okay, Fullbright ist an.", "Ich habe Kill Aura ausgeschaltet.", "Kill Aura is now on.", "I've turned it off for you.", "I turned on Fullbright.", "I just turned off Kill Aura", "Kill Aura ist jetzt aus und Fullbox ist an", "Ich hab das für dich angemacht!", "Alles klar, das Licht wurde angemacht."}) ok(Wish.claims(t), true, "claims " + t);
      for (String t : new String[]{"Das kann ich nicht.", "Dafür brauchst du drei Diamanten.", "I can not do that.", "Zieh zuerst die Rüstung an, dann den Helm.", "Das hängt von vielen Faktoren ab.", "Greif ihn an, wenn er landet.", "Das ist ein Angebot an dich.", "Ein Schwert ist aus Holz und Stein gebaut.", "I can't turn it on.", "The chest is on the left side.", "Ich habe viel aus der Zeit gelernt", "Ich habe keine Möglichkeit, Kill Aura auszuschalten."}) ok(Wish.claims(t), false, "claims " + t);
      for (String t : new String[]{"Magiel aura aus und voll box an", "Licht an", "Mach bitte die komische Sache aus dem Menü an", "turn on the thing", "Schalt das aus"}) ok(Wish.maybe(t), true, "maybe " + t);
      for (String t : new String[]{"Wie geht es dir", "Was ist an Netherite so gut?", "Erzähl mir einen Witz", "Erzähl mir was aus deinem Leben", "Ich komme aus Berlin", "Gib mir ein paar Tipps aus deiner Erfahrung"}) ok(Wish.maybe(t), false, "maybe " + t);
      for (String t : new String[]{"Ich habe das jetzt für dich aktiviert. Es sollte jetzt funktionieren.", "Okay, das habe ich ausgemacht.", "I've turned it on.", "I just enabled Fullbright"}) ok(Wish.boasts(t), true, "boasts " + t);
      for (String t : new String[]{"Kill Aura ist an, weil du es angemacht hast.", "Ich habe keine Ahnung.", "I can't turn it on.", "Mach es im Menü an.", "Ich habe leider keinen Zugriff darauf."}) ok(Wish.boasts(t), false, "boasts " + t);
      for (String t : new String[]{"Ya, benar.", "Ya, claro.", "Ja genau", "Ja", "Yes please", "Jap", "Ja, mach das"}) ok(Wish.yes(t), true, "yes " + t);
      for (String t : new String[]{"Nein", "Ja nicht", "No", "Was meinst du"}) ok(Wish.yes(t), false, "yes " + t);
      System.out.println(bad + " falsch");
   }
}
