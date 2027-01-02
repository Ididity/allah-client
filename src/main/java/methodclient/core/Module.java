package methodclient.core;

import methodclient.util.Act;
import methodclient.util.Compat;
import methodclient.util.Rot;
import methodclient.MethodClient;
import methodclient.render.Draw;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public abstract class Module {
   protected static final Minecraft mc = Minecraft.getInstance();
   public final String name;
   public final String desc;
   public String words = "";
   public final Category category;
   public final boolean harmless;
   public final List<Setting> settings = new ArrayList<>();
   public final List<Setting> general = new ArrayList<>();
   public final Rules rules = new Rules(this.general);
   public final Setting.Key key = new Setting.Key("Taste", -1);
   private boolean enabled;
   private boolean running;
   public boolean switchable = true;
   public float switchAnim;
   public float listAnim;
   public float hoverAnim;
   public boolean more;
   public boolean favorite;
   private Set<Setting> hidden;

   protected Module(String var1, Category var2, boolean var3, String var4) {
      this.name = var1;
      this.category = var2;
      this.harmless = var3;
      this.desc = var4;
   }

   public String title() {
      return Lang.t(this.name);
   }

   public String text() {
      return Lang.t(this.desc);
   }

   protected <T extends Setting> T add(T var1) {
      this.settings.add(var1);
      this.hidden = null;
      return (T)var1;
   }

   /** Genaue Zeiten und alles rund ums Drehen: das regeln schon die Knöpfe oben, darum erst unter "Mehr Einstellungen". */
   private static boolean fine(Setting s) {
      return s instanceof Setting.Num n && (n.unit.equals("Ticks") || n.unit.equals("°/s")) || TURN.contains(s.name);
   }

   private static final Set<String> TURN = Set.of("Kamera drehen", "Kamera mitdrehen", "Weichheit", "Blick zurückdrehen");

   public Set<Setting> hidden() {
      if (this.hidden != null) {
         return this.hidden;
      }

      HashSet var1 = new HashSet();
      int var2 = 0;
      int var3 = 0;
      boolean var4 = false;

      for (Setting var6 : this.settings) {
         if (var6 instanceof Setting.Header) {
            if (var4) {
               var2++;
            }
         } else {
            var4 = true;
            var3++;
            if (var6.more == 1 || var6.more == 0 && (var2 > 0 && !(var6 instanceof Setting.Key) || fine(var6))) {
               var1.add(var6);
            }
         }
      }

      if (var1.size() <= 2 || var3 <= 6) {
         var1.clear();
      }

      for (int var10 = 0; var10 < this.settings.size(); var10++) {
         if (this.settings.get(var10) instanceof Setting.Header var11) {
            boolean var12 = true;
            boolean var8 = false;

            for (int var9 = var10 + 1; var9 < this.settings.size() && !(this.settings.get(var9) instanceof Setting.Header); var9++) {
               var8 = true;
               var12 &= var1.contains(this.settings.get(var9));
            }

            if (var8 && var12) {
               var1.add(var11);
            }
         }
      }

      return this.hidden = var1;
   }

   protected Setting.Header header(String var1) {
      return this.add(new Setting.Header(var1));
   }

   protected Setting.Bool bool(String var1, boolean var2) {
      return this.add(new Setting.Bool(var1, var2));
   }

   protected Setting.Num num(String var1, double var2, double var4, double var6, double var8, String var10) {
      return this.add(new Setting.Num(var1, var2, var4, var6, var8, var10));
   }

   protected Setting.Mode mode(String var1, int var2, String... var3) {
      return this.add(new Setting.Mode(var1, var2, var3));
   }

   protected Setting.Color color(String var1, int var2) {
      return this.add(new Setting.Color(var1, var2));
   }

   protected Setting.Str str(String var1, String var2, int var3) {
      return this.add(new Setting.Str(var1, var2, var3));
   }

   protected Setting.Key bind(String var1, int var2) {
      return this.add(new Setting.Key(var1, var2));
   }

   protected Setting.Listing list(String var1, Setting.Kind var2, String... var3) {
      return this.add(new Setting.Listing(var1, var2, var3));
   }

   protected Setting.Action action(String var1, String var2, Runnable var3) {
      return this.add(new Setting.Action(var1, var2, var3));
   }

   public boolean enabled() {
      return this.enabled;
   }

   public boolean active() {
      return this.running;
   }

   public boolean allowed() {
      return this.harmless || ServerGate.allowed();
   }

   /** Öffnet einen Bildschirm, statt an und aus zu gehen. So etwas ist nie eingeschaltet und geht dafür auch ohne Welt. */
   public boolean opens() {
      return false;
   }

   protected void launch() {
   }

   public void toggle() {
      if (this.switchable) {
         this.set(!this.enabled, true);
      }
   }

   public void set(boolean var1, boolean var2) {
      if (this.opens()) {
         if (var1) {
            this.launch();
         }

         return;
      }

      if (this.enabled != var1) {
         this.enabled = var1;
         this.update();
         if (var2) {
            if (this.rules.sound.value) {
               mc.getSoundManager().play(Compat.ui(SoundEvents.AMETHYST_BLOCK_CHIME, var1 ? 1.2F : 0.8F));
            }

            if (var1 && mc.level != null && !this.allowed()) {
               Notify.warn(this.name, "Läuft auf diesem Server nicht");
            } else if (this.rules.message.value) {
               if (var1) {
                  Notify.good(this.name, "Eingeschaltet");
               } else {
                  Notify.bad(this.name, "Ausgeschaltet");
               }
            }
         }

         Config.markDirty();
      }
   }

   protected void defaultOn() {
      this.enabled = true;
      this.switchAnim = 1.0F;
   }

   void loadEnabled(boolean var1) {
      this.enabled = var1 && !this.opens();
   }

   final void update() {
      boolean var1 = mc.player != null && mc.level != null;
      boolean var2 = this.enabled && var1 && this.allowed() && (!this.switchable || this.rules.ok());
      if (var2 != this.running) {
         this.running = var2;

         try {
            if (var2) {
               this.onEnable();
            } else {
               this.onDisable();
               // Sofort ganz aus: keine Drehung und kein vorgemerkter Schlag läuft nach
               Rot.drop(this);
               Act.drop(this);
            }
         } catch (NullPointerException var4) {
            if (var1) {
               MethodClient.LOG.error("Fehler in {}", this.name, var4);
            }
         } catch (Exception var5) {
            MethodClient.LOG.error("Fehler in {}", this.name, var5);
         }
      }
   }

   /** Schaltet aus, ohne den gespeicherten Zustand zu vergessen. */
   public final void shutdown() {
      boolean was = this.enabled;
      this.enabled = false;
      this.update();
      this.enabled = was;
   }

   public boolean hasLevels() {
      for (Setting var2 : this.settings) {
         if (var2.levels != null) {
            return true;
         }
      }

      return false;
   }

   /** Gibt es hier etwas, das im normalen Spiel anders wäre? */
   public boolean hasVanilla() {
      for (Setting s : this.settings) {
         if (!Double.isNaN(s.vanilla)) {
            return true;
         }
      }

      return false;
   }

   public boolean atLevel(int i) {
      for (Setting s : this.settings) {
         if (!s.atLevel(i)) {
            return false;
         }
      }

      return true;
   }

   /** Ändert diese Stufe gegenüber der davor überhaupt etwas? Sonst braucht sie keinen eigenen Knopf. */
   public boolean differs(int i) {
      for (Setting s : this.settings) {
         if (s.differs(i)) {
            return true;
         }
      }

      return false;
   }

   public void level(int var1) {
      for (Setting var3 : this.settings) {
         var3.level(var1);
      }

      Config.markDirty();
   }

   public void reset() {
      for (Setting var2 : this.settings) {
         var2.reset();
      }

      for (Setting var4 : this.general) {
         var4.reset();
      }

      Config.markDirty();
   }

   public void late() {
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void onTick() {
   }

   public void onWorldDraw(Draw var1) {
   }

   public void onAttack(Entity var1) {
   }

   public void afterAttack(Entity var1) {
   }

   public void onTotemPop(LivingEntity var1) {
   }

   public void onRelease(ItemStack var1, int var2) {
   }

   public boolean needsKey() {
      return false;
   }

   public String info() {
      return "";
   }
}
