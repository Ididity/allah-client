package methodclient.modules;

import methodclient.util.Compat;
import methodclient.core.Category;
import methodclient.core.Config;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Notify;
import methodclient.core.ServerGate;
import methodclient.core.Setting;
import methodclient.gui.ClickGui;
import methodclient.gui.HudEditor;
import methodclient.gui.IntroScreen;
import methodclient.live.Live;
import methodclient.render.Draw;
import methodclient.render.Theme;
import methodclient.util.Dmg;
import com.mojang.authlib.GameProfile;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Client {
   private Client() {
   }

   static void say(String s) {
      ClientPacketListener n = Minecraft.getInstance().getConnection();
      if (n != null && !s.isBlank()) {
         if (s.startsWith("/")) {
            n.sendCommand(s.substring(1));
         } else {
            n.sendChat(s);
         }
      }
   }

   public static class Timing extends Module {
      public final Setting.Num most;
      public final Setting.Bool combos;
      public final Setting.Bool lazy;
      public final Setting.Num often;

      public Timing() {
         super("Menschliches Timing", Category.CLIENT, true, "Schläge, Crits, Crystals und Anker kommen zufällig ein bisschen später statt immer im perfekten Moment. In einer Crit-Kette kommt ab dem zweiten Crit jeder sofort.");
         this.words = "Zufall Verzögerung Random Delay Legit Human";
         this.most = this.num("Höchstens später", 2.0, 1.0, 5.0, 1.0, "Ticks")
            .tip("Ein Tick ist eine Zwanzigstelsekunde. Würde der Treffer oder Crit dabei verloren gehen, kommt der Schlag sofort");
         this.combos = this.bool("Auch mitten in Dtap und T-Tap", true)
            .tip("Dort höchstens ein Tick pro Schritt, und nur wenn der nächste Tick laut Vorschau genauso gut ist");
         this.lazy = this.bool("Kamera dreht nicht immer von selbst", true)
            .tip("Manchmal fängt eine Drehung gar nicht erst an oder läuft auf halbem Weg aus, dann musst du kurz selbst hinschauen. D-Tap, T-Tap, das Laufen von selbst und alles, was dich vor dem Tod rettet, drehen immer");
         this.often = this.num("So oft nicht", 20.0, 5.0, 60.0, 5.0, "%").when(() -> this.lazy.value);
         this.defaultOn();
      }
   }

   public static class AutoMessage extends Module {
      private final Setting.Bool kill = this.bool("Nach einem Sieg", true);
      private final Setting.Bool death;
      private final Setting.Bool join;
      private final Setting.Str killText = this.str("Text nach einem Sieg", "GG {name}", 200).when(() -> this.kill.value);
      private final Setting.Str deathText;
      private final Setting.Str joinText;
      private final Setting.Num pause;
      private long last;
      private boolean dead;
      private boolean joined;

      public AutoMessage() {
         super("Auto-Nachricht", Category.CLIENT, false, "Schreibt automatisch etwas in den Chat, zum Beispiel GG nach einem Kampf.");
         this.death = this.bool("Nach meinem Tod", false);
         this.deathText = this.str("Text nach meinem Tod", "gg", 200).when(() -> this.death.value);
         this.join = this.bool("Beim Betreten", false);
         this.joinText = this.str("Text beim Betreten", "Moin!", 200).when(() -> this.join.value);
         this.pause = this.num("Mindestens Abstand", 5.0, 1.0, 120.0, 1.0, "Sekunden");
      }

      private void send(String s) {
         if (!(System.currentTimeMillis() - this.last < this.pause.get() * 1000.0)) {
            this.last = System.currentTimeMillis();
            Client.say(s);
         }
      }

      public static void killed(LivingEntity e) {
         Visual.HitEffects.killed(e);
         Client.AutoMessage a = Modules.get(Client.AutoMessage.class);
         if (a != null && a.active() && a.kill.value && e instanceof Player) {
            a.send(a.killText.value.replace("{name}", e.getName().getString()));
         }
      }

      @Override
      public void onEnable() {
         this.joined = mc.player.tickCount > 100;
      }

      @Override
      public void onTick() {
         if (!this.joined && mc.player.tickCount > 20) {
            this.joined = true;
            if (this.join.value) {
               this.send(this.joinText.value);
            }
         }

         if (mc.player.isDeadOrDying() && !this.dead && this.death.value) {
            this.send(this.deathText.value);
         }

         this.dead = mc.player.isDeadOrDying();
      }
   }

   public static class AutoReconnect extends Module {
      private final Setting.Num seconds;
      private final Setting.Num tries;
      private ServerData info;
      private int timer = -1;
      private int count;

      public AutoReconnect() {
         super("Auto Reconnect", Category.CLIENT, true, "Verbindet dich nach einem Rauswurf von alleine wieder.");
         this.seconds = this.num("Warten", 5.0, 1.0, 120.0, 1.0, "Sekunden");
         this.tries = this.num("Höchstens", 5.0, 1.0, 50.0, 1.0, "Versuche");
      }

      public void always() {
         if (mc.level != null) {
            if (mc.getCurrentServer() != null) {
               this.info = mc.getCurrentServer();
            }

            this.count = mc.player != null && mc.player.tickCount > 200 ? 0 : this.count;
            this.timer = -1;
         } else if (this.enabled() && this.info != null && mc.gui.screen() instanceof DisconnectedScreen) {
            if (this.timer < 0) {
               if (this.count >= this.tries.i()) {
                  return;
               }

               this.timer = this.seconds.i() * 20;
            }

            if (--this.timer <= 0) {
               this.count++;
               this.timer = -1;
               ServerGate.reconnecting = true;
               ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(this.info.ip), this.info, false, null);
            }
         } else {
            if (!(mc.gui.screen() instanceof ConnectScreen)) {
               this.timer = -1;
            }
         }
      }

      public String status() {
         return this.timer < 0 ? "" : Lang.f("Verbinde neu in %s s", this.timer / 20 + 1);
      }
   }

   public static class Chat extends Module {
      private final Setting.Bool time;
      private final Setting.Bool repeat;
      private final Setting.Bool mention;
      private final Setting.Bool sound;
      private final Setting.Bool longer;
      private final Setting.Listing filter;
      private String lastText = "";
      private long lastTime;

      public Chat() {
         super("Besserer Chat", Category.CLIENT, true, "Uhrzeit vor Nachrichten, Wiederholungen ausblenden, Filter und Hinweis bei deinem Namen.");
         this.time = this.bool("Uhrzeit davor", true);
         this.repeat = this.bool("Gleiche Nachrichten hintereinander ausblenden", true);
         this.longer = this.bool("Viel längerer Verlauf", true);
         this.mention = this.bool("Mein Name wird hervorgehoben", true);
         this.sound = this.bool("Ton, wenn mein Name fällt", true).when(() -> this.mention.value);
         this.filter = this.list("Nachrichten mit diesen Wörtern ausblenden", Setting.Kind.TEXT);
      }

      private static Client.Chat on() {
         Client.Chat c = Modules.get(Client.Chat.class);
         return c != null && c.active() ? c : null;
      }

      public static boolean hide(Component t) {
         Client.Chat c = on();
         if (c == null) {
            return false;
         }

         String s = t.getString();
         String low = s.toLowerCase(Locale.ROOT);

         for (String f : c.filter.ids) {
            if (!f.isBlank() && low.contains(f.toLowerCase(Locale.ROOT))) {
               return true;
            }
         }

         long now = System.currentTimeMillis();
         boolean same = c.repeat.value && s.equals(c.lastText) && now - c.lastTime < 15000L;
         c.lastText = s;
         c.lastTime = now;
         return same;
      }

      public static Component change(Component t) {
         Client.Chat c = on();
         if (c == null) {
            return t;
         }

         MutableComponent out = Component.empty();
         if (c.time.value) {
            out.append(Component.literal(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + " ").withStyle(ChatFormatting.DARK_GRAY));
         }

         boolean me = c.mention.value
            && mc.player != null
            && t.getString().contains(mc.player.getGameProfile().name())
            && !t.getString().startsWith("<" + mc.player.getGameProfile().name());
         if (me) {
            out.append(Component.literal("★ ").withStyle(ChatFormatting.GOLD));
            if (c.sound.value) {
               mc.getSoundManager().play(Compat.ui(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.8F));
            }
         }

         return out.append(t);
      }

      public static int history(int v) {
         Client.Chat c = on();
         return c != null && c.longer.value ? 5000 : v;
      }
   }

   public static class ChatMacros extends Module {
      private static final int N = 8;
      private final Setting.Key[] keys = new Setting.Key[8];
      private final Setting.Str[] texts = new Setting.Str[8];
      private final boolean[] was = new boolean[8];

      public ChatMacros() {
         super("Chat-Makros", Category.CLIENT, false, "Schreibt mit einer Taste einen Text oder Befehl, zum Beispiel /home.");

         for (int i = 0; i < 8; i++) {
            this.keys[i] = this.bind("Taste " + (i + 1), -1);
            this.texts[i] = this.str("Text " + (i + 1), "", 200);
         }
      }

      @Override
      public void onTick() {
         for (int i = 0; i < 8; i++) {
            boolean d = this.keys[i].down();
            if (d && !this.was[i] && !this.texts[i].value.isBlank()) {
               Client.say(this.texts[i].value.trim());
            }

            this.was[i] = d;
         }
      }
   }

   public static class FakePlayer extends Module {
      private RemotePlayer fake;
      private final Setting.Str name;
      private final Setting.Bool armor;
      private final Setting.Bool totem;
      private final Setting.Bool walk;
      private final Setting.Bool heal;
      private final Setting.Num health;
      private final Map<Integer, Vec3> crystals = new HashMap<>();
      private double angle;
      private Vec3 home;

      public FakePlayer() {
         super("Übungsgegner", Category.CLIENT, false, "Stellt eine Puppe vor dich, an der du Crystals, Mace und Kombos üben kannst. Nur du siehst sie.");
         this.name = this.str("Name", "Puppe", 16);
         this.health = this.num("Leben", 20.0, 1.0, 40.0, 1.0, "Leben");
         this.armor = this.bool("Trägt meine Rüstung", true);
         this.totem = this.bool("Hält ein Totem", true);
         this.heal = this.bool("Heilt sich langsam", true);
         this.walk = this.bool("Läuft im Kreis", false);
      }

      @Override
      public void onEnable() {
         this.fake = new RemotePlayer(
            mc.level, new GameProfile(UUID.fromString("a11a0c11-0000-4000-8000-000000000001"), this.name.value.isBlank() ? "Puppe" : this.name.value)
         );
         this.home = mc.player.position().add(Vec3.directionFromRotation(0.0F, mc.player.getYRot()).scale(2.5));
         this.fake.snapTo(this.home.x, this.home.y, this.home.z, mc.player.getYRot() + 180.0F, 0.0F);
         this.fake.yHeadRot = this.fake.yBodyRot = mc.player.getYRot() + 180.0F;
         this.fake.setId(-66000);

         for (EquipmentSlot s : Hud.ARMOR) {
            if (this.armor.value) {
               this.fake.setItemSlot(s, mc.player.getItemBySlot(s).copy());
            }
         }

         this.fake.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
         if (this.totem.value) {
            this.fake.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         }

         for (Holder<Attribute> a : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) {
            AttributeInstance i = this.fake.getAttribute(a);
            if (i != null) {
               i.setBaseValue(mc.player.getAttributeValue(a));
            }
         }

         AttributeInstance m = this.fake.getAttribute(Attributes.MAX_HEALTH);
         if (m != null) {
            m.setBaseValue(Math.max(1.0, this.health.get()));
         }

         this.fake.setHealth(this.health.f());
         mc.level.addEntity(this.fake);
      }

      @Override
      public void onDisable() {
         this.crystals.clear();
         if (this.fake != null && mc.level != null) {
            mc.level.removeEntity(this.fake.getId(), RemovalReason.DISCARDED);
         }

         this.fake = null;
      }

      private void hurt(float dmg) {
         if (this.fake.hurtTime <= 0 && !(dmg <= 0.1F)) {
            this.fake.hurtTime = this.fake.hurtDuration = 10;
            mc.level.playLocalSound(this.fake.getX(), this.fake.getY(), this.fake.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0F, 1.0F, false);
            float h = this.fake.getHealth() - dmg;
            if (h > 0.0F) {
               this.fake.setHealth(h);
            } else {
               this.fake.setHealth(this.totem.value ? 1.0F : this.health.f());
               Modules.pop(this.fake);
               mc.particleEngine.createTrackingEmitter(this.fake, ParticleTypes.TOTEM_OF_UNDYING, 30);
               mc.level.playLocalSound(this.fake.getX(), this.fake.getY(), this.fake.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F, false);
            }
         }
      }

      @Override
      public void afterAttack(Entity e) {
         if (e == this.fake && this.fake != null) {
            double d = Dmg.weapon(mc.player);
            ItemStack s = mc.player.getMainHandItem();
            if (s.is(Items.MACE)) {
               d = Pvp.maceDamage(s, mc.player.fallDistance, this.fake);
            } else {
               d *= 1.0 - Math.min(20, this.fake.getArmorValue()) / 25.0 * 0.8;
            }

            if (Combat.critNow()) {
               d *= 1.5;
            }

            this.hurt((float)d);
         }
      }

      @Override
      public void onTick() {
         if (this.fake != null && !this.fake.isRemoved()) {
            if (this.fake.hurtTime > 0) {
               this.fake.hurtTime--;
            }

            if (this.heal.value && this.fake.tickCount % 20 == 0 && this.fake.getHealth() < this.health.get()) {
               this.fake.setHealth(Math.min(this.health.f(), this.fake.getHealth() + 1.0F));
            }

            Map<Integer, Vec3> now = new HashMap<>();

            for (Entity e : mc.level.entitiesForRendering()) {
               if (e instanceof EndCrystal && e.distanceTo(this.fake) < 13.0F) {
                  now.put(e.getId(), e.position());
               }
            }

            for (Entry<Integer, Vec3> e : this.crystals.entrySet()) {
               if (!now.containsKey(e.getKey())) {
                  this.hurt(Dmg.explosion(this.fake, e.getValue(), 6.0F));
               }
            }

            this.crystals.clear();
            this.crystals.putAll(now);
            if (this.walk.value) {
               this.angle += 0.09;
               Vec3 p = this.home.add(Math.cos(this.angle) * 2.0, 0.0, Math.sin(this.angle) * 2.0);
               this.fake.xo = this.fake.getX();
               this.fake.yo = this.fake.getY();
               this.fake.zo = this.fake.getZ();
               this.fake.setPos(p);
               this.fake.setYRot((float)Math.toDegrees(this.angle));
               this.fake.yBodyRot = this.fake.yHeadRot = this.fake.getYRot();
            }
         } else {
            this.onEnable();
         }
      }
   }

   public static class Friends extends Module {
      private final Setting.Listing list;
      private final Setting.Bool middle;
      private final Setting.Bool message;
      private boolean was;

      public Friends() {
         super("Freunde", Category.CLIENT, true, "Freunde werden nie angegriffen und grün angezeigt.");
         this.defaultOn();
         this.list = this.list("Freunde", Setting.Kind.TEXT);
         this.middle = this.bool("Mittelklick fügt hinzu oder entfernt", true);
         this.message = this.bool("Meldung", true);
      }

      public boolean is(Player p) {
         return this.enabled() && this.list.has(p.getGameProfile().name().toLowerCase(Locale.ROOT));
      }

      public Set<String> names() {
         return this.list.ids;
      }

      @Override
      public void onTick() {
         boolean d = mc.gui.screen() == null && mc.options.keyPickItem.isDown();
         if (d && !this.was && this.middle.value && mc.hitResult instanceof EntityHitResult h && h.getEntity() instanceof Player p) {
            String n = p.getGameProfile().name();
            this.list.toggle(n.toLowerCase(Locale.ROOT));
            if (this.message.value) {
               if (this.is(p)) {
                  Notify.good(n, "Ist jetzt dein Freund");
               } else {
                  Notify.bad(n, "Kein Freund mehr");
               }
            }
         }

         this.was = d;
      }
   }

   public static class Menu extends Module {
      /** Weiter zum nächsten Stil. */
      public void swap() {
         this.style.value = (this.style.value + 1) % this.style.options.length;
         Config.markDirty();
      }

      public final Setting.Key open;
      public final Setting.Key quick;
      public final Setting.Mode language;
      public final Setting.Mode style;
      /** Die Farbe im Stil Method, daraus wird alles andere gerechnet. */
      public final Setting.Mode tint;
      public final Setting.Color paint;
      public final Setting.Mode theme;
      public final Setting.Mode neon;
      public final Setting.Mode corners;
      public final Setting.Mode back;
      public final Setting.Color base;
      public final Setting.Color color1;
      public final Setting.Color color2;
      public final Setting.Num size;
      public final Setting.Num hudSize;
      public final Setting.Num speed;
      public final Setting.Num dark;
      public final Setting.Num opacity;
      public final Setting.Bool blur;
      public final Setting.Bool ornament;
      public final Setting.Bool tips;
      public final Setting.Bool numbers;
      public final Setting.Bool sounds;
      public final Setting.Bool remember;
      public final Setting.Bool live;
      public final Setting.Bool dodge;
      public final Setting.Bool shatter;

      public Menu() {
         super("Menü und Design", Category.CLIENT, true, "Sprache, Farben, Form und Größe des ganzen Clients.");
         this.switchable = false;
         this.style = this.mode("Stil", 0, Theme.STYLES).tip("Ändert den ganzen Client auf einmal: Farben, Schrift, Menüs, Startbild, Himmel und Namen");
         this.tint = this.mode("Farbe", 0, Theme.TINTS).<Setting.Mode>when(() -> this.style.is(Theme.METHOD)).tip("Der ganze Client richtet sich danach: Menü, Anzeigen, Startbild und Himmel");
         this.paint = this.color("Eigene Farbe", 0xFF6D3301).when(() -> false);
         this.open = this.bind("Menü öffnen", 344);
         // 92 ist auf der deutschen Tastatur die Raute-Taste
         this.quick = this.bind("Übersicht öffnen", 92).tip("Suche über alle Module, Favoriten stehen oben. Auf der deutschen Tastatur die Taste #");
         this.language = this.mode("Sprache", 0, "Wie in Minecraft", "Deutsch", "English", "Eigene Datei");
         this.action("Vorlage für eine eigene Sprache", "Erstellen", Lang::writeTemplate);
         this.action("HUD verschieben", "Öffnen", () -> mc.gui.setScreen(new HudEditor()));
         this.action("Alle Module auf normale Minecraft-Werte", "Vanilla", Modules::vanilla)
            .tip("Reichweite, Wände, Hitboxen und Rückstoß wie im normalen Spiel, nur das Tempo ist schneller. Einzeln geht das bei jedem Modul oben unter Stil");
         this.action("Vanilla-Werte wieder zurücknehmen", "Zurück", Modules::unvanilla).when(Modules::changed);
         this.action("Injizieren rückgängig", "Entfernen", Live::remove)
            .<Setting>when(() -> Live.leave != null)
            .tip("Nimmt den Client sofort aus dem laufenden Spiel. In der App kannst du ihn wieder injizieren");
         this.header("Farben");
         this.theme = this.mode("Design", 0, Theme.NAMES).when(() -> this.style.is(Theme.SAND));
         this.neon = this.mode("Neon-Farben", 0, Theme.NEON).when(() -> this.style.is(Theme.CYBER));
         this.base = this.color("Grundfarbe", -14805490).when(this::own);
         this.color1 = this.color("Hauptfarbe", -1855413).when(this::own);
         this.color2 = this.color("Zweite Farbe", -927325).when(this::own);
         this.corners = this.mode("Ecken", 0, "Passend zum Stil", "Facetten", "Rund", "Eckig");
         this.ornament = this.bool("Muster im Menü", true).tip("Method: geschliffene Flächen, über die ein Licht wandert. Cyber: Waben. Allah: Sterne");
         this.header("Größe");
         this.size = this.num("Menü-Größe", 100.0, 70.0, 140.0, 5.0, "%");
         this.hudSize = this.num("Größe aller Anzeigen im Spiel", 100.0, 60.0, 200.0, 5.0, "%");
         this.dodge = this.bool("Anzeigen weichen sich gegenseitig aus", true).tip("Auch dem Chat, der Hotbar und den Trank-Symbolen");
         this.header("Menü");
         this.back = this.mode("Hintergrund", 0, "Spiel abgedunkelt", "Landschaft", "Nichts");
         this.dark = this.num("Abdunkeln", 45.0, 0.0, 90.0, 5.0, "%").when(() -> !this.back.is(2));
         this.blur = this.bool("Hintergrund unscharf", true).when(() -> this.back.is(0));
         this.opacity = this.num("Deckkraft vom Menü", 97.0, 50.0, 100.0, 1.0, "%");
         this.speed = this.num("Animations-Tempo", 100.0, 30.0, 300.0, 10.0, "%");
         this.shatter = this.bool("Zerspringt beim Schließen", true).when(() -> this.style.is(Theme.METHOD));
         this.tips = this.bool("Erklärungen anzeigen", true);
         this.sounds = this.bool("Klick-Töne", true);
         this.numbers = this.bool("Tasten 1 bis 8 wechseln die Kategorie", true);
         this.remember = this.bool("Letzte Seite merken", true);
         this.live = this.bool("Anzeigen im Spiel hinter dem Menü zeigen", false);
      }

      private boolean own() {
         return this.style.is(Theme.SAND) ? this.theme.is(6) : this.style.is(Theme.CYBER) && this.neon.is(3);
      }

      private static Client.Menu me() {
         return Modules.get(Client.Menu.class);
      }

      public static boolean dodge() {
         Client.Menu m = me();
         return m != null && m.dodge.value;
      }

      public static double scale() {
         Client.Menu m = me();
         return m == null ? 1.0 : m.hudSize.get() / 100.0;
      }

      public static double menuScale() {
         Client.Menu m = me();
         return m == null ? 1.0 : m.size.get() / 100.0;
      }
   }

   public static class NameProtect extends Module {
      private final Setting.Str alias;
      private final Setting.Str friend;
      private final Setting.Mode mode = this.mode("Ersetzen durch", 0, "Eigener Text", "Sternchen", "Erster Buchstabe");
      private final Setting.Bool friends;
      private final Setting.Bool server;

      public NameProtect() {
         super("Name Protect", Category.CLIENT, true, "Versteckt deinen Namen auf deinem Bildschirm: in F5, in der Tab-Liste und im Chat. Gut für Videos.");
         this.alias = this.str("Angezeigter Name", "Method", 24).when(() -> this.mode.is(0));
         this.friends = this.bool("Auch Namen von Freunden", false);
         this.friend = this.str("Name für Freunde", "Freund", 24).when(() -> this.friends.value);
         this.server = this.bool("Auch die Server-Adresse", false);
      }

      private String cover(String n) {
         return this.mode.is(0) ? this.alias.value : (this.mode.is(1) ? "*".repeat(n.length()) : n.charAt(0) + "*".repeat(n.length() - 1));
      }

      public static String change(String s) {
         Client.NameProtect p = Modules.get(Client.NameProtect.class);
         if (p != null && p.enabled() && s.length() >= 3) {
            String n = mc.getUser().getName();
            if (s.contains(n)) {
               s = s.replace(n, p.cover(n));
            }

            if (p.friends.value) {
               for (String f : Modules.get(Client.Friends.class).names()) {
                  int i = f.length() < 3 ? -1 : s.toLowerCase(Locale.ROOT).indexOf(f);
                  if (i >= 0 && i + f.length() <= s.length()) {
                     s = s.substring(0, i) + p.friend.value + s.substring(i + f.length());
                  }
               }
            }

            if (p.server.value) {
               String a = ServerGate.address();
               if (a != null && s.contains(a)) {
                  s = s.replace(a, "••••••");
               }
            }

            return s;
         } else {
            return s;
         }
      }
   }

   public static class Notifications extends Module {
      private final Setting.Num time;
      private final Setting.Num width;
      private final Setting.Num size;
      private final Setting.Mode place;
      private final Setting.Bool sound;
      private final Setting.Bool line;
      private long newest;

      public Notifications() {
         super("Meldungen", Category.CLIENT, true, "Kleine Meldungen am Bildschirmrand.");
         this.defaultOn();
         this.time = this.num("Anzeigen für", 2.0, 0.5, 10.0, 0.5, "Sekunden");
         this.place = this.mode("Position", 0, "Unten rechts", "Oben rechts", "Oben Mitte", "Unten links");
         this.size = this.num("Größe", 100.0, 60.0, 180.0, 5.0, "%");
         this.width = this.num("Mindest-Breite", 130.0, 80.0, 300.0, 10.0, "");
         this.line = this.bool("Zeit-Balken", true);
         this.sound = this.bool("Ton", false);
      }

      public void draw(Draw d) {
         if (!Notify.LIST.isEmpty()) {
            long now = System.currentTimeMillis();
            long life = (long)(this.time.get() * 1000.0) + 500L;
            Notify.LIST.removeIf(ex -> now - ex.start > life);
            if (this.sound.value && !Notify.LIST.isEmpty() && Notify.LIST.getLast().start > this.newest) {
               this.newest = Notify.LIST.getLast().start;
               mc.getSoundManager().play(Compat.ui(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, 0.5F));
            }

            float s = this.size.f() / 100.0F;
            float dw = d.w / s;
            float dh = d.h / s;
            float y = !this.place.is(0) && !this.place.is(3) ? (this.place.is(1) ? 40.0F : 26.0F) : dh - 62.0F;
            if (s != 1.0F) {
               d.zoom(0.0F, 0.0F, s);
            }

            for (int i = Notify.LIST.size() - 1; i >= 0; i--) {
               Notify.Entry e = Notify.LIST.get(i);
               float t = (float)(now - e.start);
               float in = Math.min(1.0F, t / 260.0F);
               float out = Math.min(1.0F, ((float)life - t) / 260.0F);
               float a = Math.max(0.0F, Math.min(in, out));
               a = 1.0F - (1.0F - a) * (1.0F - a) * (1.0F - a);
               float w = Math.max(this.width.f(), Math.max(d.width(e.title, Draw.Font.NAME), d.width(e.text, Draw.Font.BODY)) + (Theme.method() ? 42.0F : 34.0F));
               float x = this.place.is(2) ? (dw - w) / 2.0F : (this.place.is(3) ? -w + (w + 9.0F) * a : dw - (w + 9.0F) * a);
               float old = d.alpha;
               d.alpha = a;
               d.glow(x + 2.0F, y + 2.0F, w - 4.0F, 29.0F, 5.0F, 9.0F, 1879048192);
               d.roundV(x, y, w, 33.0F, 5.0F, Draw.fade(Theme.bg(), 0.96F), Draw.fade(Theme.deep(), 0.96F));
               if (Theme.method()) {
                  blade(d, x, y, w, t, e.color);
               }

               d.frame(x + 0.6F, y + 0.6F, w - 1.2F, 31.8F, 5.0F, 1.0F, 0.85F);
               float left = Theme.method() ? 32.0F : 25.0F;
               if (!Theme.method()) {
                  d.orb(x + 13.0F, y + 16.5F, 12.0F, Draw.fade(e.color, 0.35F));
                  d.pearl(x + 13.0F, y + 16.5F, 3.6F, e.color);
               }

               d.text(e.title, x + left, y + 11.0F, Draw.Font.NAME, Theme.head());
               d.text(e.text, x + left, y + 22.5F, Draw.Font.BODY, Theme.muted());
               if (this.line.value) {
                  float from = Theme.method() ? 22.0F : 8.0F;
                  d.rect(x + from, y + 30.2F, (w - from - 8.0F) * Math.max(0.0F, 1.0F - t / (float)life), 0.9F, Draw.fade(e.color, 0.8F));
               }

               d.alpha = old;
               y += (!this.place.is(0) && !this.place.is(3) ? 38 : -38) * a;
            }

            if (s != 1.0F) {
               d.unzoom(s);
            }
         }
      }
   }

   /** Meldung im Stil Method: links ein Feld in der gewählten Farbe, darauf ein Stein, der sich beim Erscheinen einmal dreht. Danach läuft ein Glanz darüber. */
   private static void blade(Draw d, float x, float y, float w, float t, int c) {
      int a = Draw.mix(Theme.plate(), Theme.on(), 0.18F), b = Theme.plate();
      d.quad(x + 5.0F, y, a, x + 26.0F, y, a, x + 19.0F, y + 33.0F, b, x + 5.0F, y + 33.0F, b);
      d.quad(x, y + 5.0F, a, x + 5.0F, y, a, x + 5.0F, y + 33.0F, b, x, y + 28.0F, b);
      d.line(x + 26.0F, y, x + 19.0F, y + 33.0F, 0.9F, Draw.fade(Theme.on(), 0.8F), Draw.fade(Theme.on(), 0.3F));
      float turn = Math.min(1.0F, t / 620.0F);
      float flat = Math.max(0.16F, Math.abs((float)Math.cos((1.0F - turn) * (1.0F - turn) * Math.PI * 1.5)));
      d.orb(x + 11.4F, y + 16.5F, 13.0F, Draw.fade(c, 0.34F));
      d.gem(x + 11.4F, y + 16.5F, 5.2F * flat, 7.0F, c);
      float run = (t - 180.0F) / 560.0F;
      if (run > 0.0F && run < 1.0F) {
         float at = x + 24.0F + (w + 30.0F) * run;
         int shine = Draw.fade(Theme.facet(0.95F), 0.2F * (float)Math.sin(run * Math.PI)), none = shine & 0xFFFFFF;
         float l = Math.max(x + 26.0F, at - 42.0F), m = Math.max(x + 26.0F, Math.min(x + w - 1.0F, at)), r = Math.min(x + w - 1.0F, at + 9.0F);
         d.quad(l, y + 1.0F, none, Math.max(x + 20.0F, l - 7.0F), y + 32.0F, none, Math.max(x + 20.0F, m - 7.0F), y + 32.0F, shine, m, y + 1.0F, shine);
         if (r > m) {
            d.quad(m, y + 1.0F, shine, m - 7.0F, y + 32.0F, shine, r - 7.0F, y + 32.0F, none, r, y + 1.0F, none);
         }
      }
   }

   public static class Panic extends Module {
      private final Setting.Bool hud = this.bool("Auch Anzeigen ausschalten", false);

      public Panic() {
         super("Alles aus", Category.CLIENT, true, "Schaltet mit einem Klick alle Cheat-Module ab. Leg dir dafür eine Taste an.");
         this.action(
            "Alle Module",
            "Auf Standard zurücksetzen",
            () -> ClickGui.confirm(
               Lang.t("Alles zurücksetzen?"), Lang.t("Alle Module gehen auf die Standardwerte. Freunde und Server bleiben."), Lang.t("Zurücksetzen"), () -> {
                  for (Module m : new ArrayList<>(Modules.ALL)) {
                     if (m.category != Category.CLIENT) {
                        m.set(false, false);
                        m.reset();
                     }
                  }

                  Notify.good("Alles aus", "Alles auf Standard");
               }
            )
         );
      }

      @Override
      public void set(boolean on, boolean notify) {
         if (on) {
            int n = 0;

            for (Module m : Modules.ALL) {
               if (m.enabled() && (!m.harmless || this.hud.value && m.category == Category.HUD)) {
                  m.set(false, false);
                  n++;
               }
            }

            Notify.bad(this.name, Lang.f("%s Module ausgeschaltet", n));
         }
      }
   }

   public static class Profiles extends Module {
      private final Setting.Str name;
      private final Setting.Pick pick;
      private final Setting.Listing auto;
      private String last = "";

      public Profiles() {
         super("Profile", Category.CLIENT, true, "Speichert alle Module und Einstellungen unter einem Namen, zum Beispiel für jeden Server eins.");
         this.switchable = false;
         this.pick = this.add(new Setting.Pick("Gespeicherte Profile (Klick lädt)", Config::profiles, this::load));
         this.name = this.str("Name für ein neues Profil", "", 24);
         this.action("Jetzige Einstellungen", "Speichern", () -> {
            String n = this.name.value.isBlank() ? (this.pick.last.isEmpty() ? Lang.t("Mein Profil") : this.pick.last) : this.name.value.trim();
            Config.saveProfile(n);
            this.pick.last = n;
            this.name.value = "";
            Notify.good(n, "Profil gespeichert");
         });
         this.action("Zuletzt geladenes Profil", "Löschen", () -> {
            if (!this.pick.last.isEmpty()) {
               String n = this.pick.last;
               ClickGui.confirm(Lang.t("Profil löschen?"), n, Lang.t("Löschen"), () -> {
                  Config.deleteProfile(n);
                  this.pick.last = "";
                  Notify.bad(n, "Profil gelöscht");
               });
            }
         });
         this.header("Automatisch laden");
         this.auto = this.list("Server = Profil", Setting.Kind.TEXT);
         this.action("Zuletzt geladenes Profil", "Für diesen Server merken", () -> {
            String a = ServerGate.singleplayer() ? "einzelspieler" : ServerGate.address();
            if (a != null && !this.pick.last.isEmpty()) {
               this.auto.ids.removeIf(s -> s.startsWith(a + " = "));
               this.auto.toggle(a + " = " + this.pick.last);
               Notify.good(a, this.pick.last);
            } else {
               Notify.warn("Profile", "Erst ein Profil laden und einem Server beitreten");
            }
         });
      }

      private void load(String n) {
         if (Config.loadProfile(n)) {
            this.pick.last = n;
            Notify.good(n, "Profil geladen");
         }
      }

      public void join() {
         String a = ServerGate.singleplayer() ? "einzelspieler" : ServerGate.address();
         if (a != null && !a.equals(this.last)) {
            this.last = a;

            for (String s : this.auto.ids) {
               if (s.startsWith(a + " = ")) {
                  this.load(s.substring(a.length() + 3));
                  return;
               }
            }
         }
      }
   }

   public static class Servers extends Module {
      public Setting.Bool always;
      public final Setting.Listing locked;
      public final Setting.Listing known;

      public Servers() {
         super(
            "Server-Warnung",
            Category.CLIENT,
            true,
            "Auf 2b2t laufen alle Module sofort. Auf anderen Servern musst du vor dem Beitritt eine Warnung bestätigen, dann laufen sie auch dort. Auf HugoSMP, HugoPvP und den Servern in der Liste bleiben Cheat-Module aus."
         );
         this.switchable = false;
         this.words = "Server Gesperrt Blacklist Hugo Warnung";
         this.always = this.bool("Bei jedem Server warnen", true)
            .tip("Aus = die Warnung kommt nur beim ersten Mal, danach gilt der Server als bestätigt");
         this.locked = this.list("Weitere Server mit Warnung", Setting.Kind.TEXT).tip("Hier bleiben Cheat-Module aus. Ein Teil der Adresse reicht, zum Beispiel: hypixel");
         this.known = this.list("Bestätigte Server", Setting.Kind.TEXT).tip("Nur wichtig, wenn nicht bei jedem Server gewarnt wird. Entfernen = die Warnung kommt wieder");
         this.action("Aktueller Server", "Hinzufügen", () -> {
            String a = ServerGate.address();
            if (!ServerGate.singleplayer() && a != null) {
               if (!this.locked.has(a)) {
                  this.locked.toggle(a);
               }

               Notify.bad(a, "Cheat-Module bleiben hier jetzt aus");
            } else {
               Notify.warn("Server-Warnung", "Du bist auf keinem Server");
            }
         });
      }
   }

   public static class StartAnimation extends Module {
      public final Setting.Num time;
      public final Setting.Num volume;
      public final Setting.Bool sound;
      public final Setting.Bool skip;
      public final Setting.Bool wind;
      public final Setting.Bool join;

      public StartAnimation() {
         super("Start-Animation", Category.CLIENT, true, "Beim Start von Minecraft setzt sich METHOD aus geschliffenen Splittern zusammen.");
         this.defaultOn();
         this.time = this.num("Länge", 6.5, 2.0, 15.0, 0.5, "Sekunden");
         this.join = this.bool("Auch beim Beitreten", true)
            .tip("Läuft, solange du einem Server oder einer Welt beitrittst, und wird genau dann fertig");
         this.sound = this.bool("Ton", true);
         this.volume = this.num("Lautstärke", 70.0, 5.0, 100.0, 5.0, "%").when(() -> this.sound.value);
         this.wind = this.bool("Glitzer in der Luft", true);
         this.skip = this.bool("Mit Klick überspringen", true);
         this.action("Vorschau", "Abspielen", () -> mc.gui.setScreen(new IntroScreen(mc.gui.screen())));
      }
   }

   public static class TitleLook extends Module {
      public final Setting.Bool title;
      public final Setting.Bool others;
      public final Setting.Bool logo;
      public final Setting.Bool buttons;
      public final Setting.Bool move;
      public final Setting.Bool wind;
      public final Setting.Bool splash;
      public final Setting.Bool texts;
      public final Setting.Bool brand;
      public final Setting.Mode time;
      public final Setting.Num letters;

      public TitleLook() {
         super("Minecraft-Menüs", Category.CLIENT, true, "Eine Landschaft in deiner Farbe mit METHOD aus geschliffenem Stein als Hintergrund im Startbildschirm und in den anderen Menüs.");
         this.defaultOn();
         this.title = this.bool("Im Startbildschirm", true);
         this.others = this.bool("In allen anderen Menüs", true);
         this.time = this.mode("Tageszeit", 0, "Sonnenaufgang", "Nacht", "Nach der echten Uhrzeit");
         this.letters = this.num("Größe der Buchstaben", 100.0, 40.0, 140.0, 5.0, "%");
         this.logo = this.bool("Minecraft-Schriftzug ausblenden", true);
         this.brand = this.bool("Als Method Client beschriften", true)
            .tip("Macht aus \"Minecraft Java Edition\" unten links \"Method Client\" und aus dem gelben Spruch einen Cheat-Spruch");
         this.splash = this.bool("Gelben Spruch ausblenden", false).when(() -> !this.brand.value);
         this.texts = this.bool("Texte unten ausblenden", false).<Setting>when(() -> !this.brand.value).tip("Version und Copyright im Startbildschirm");
         this.buttons = this.bool("Geschliffene Knöpfe", true);
         this.move = this.bool("Kamera bewegt sich leicht mit der Maus", true);
         this.wind = this.bool("Glitzer in der Luft", true);
      }

      private static Client.TitleLook me() {
         return Modules.get(Client.TitleLook.class);
      }

      public static boolean background(boolean titleScreen) {
         Client.TitleLook t = me();
         return t != null && t.enabled() && (titleScreen ? t.title.value : t.others.value);
      }

      private static final String[] SPRUECHE = {
         "Meteor on Crack!", "DUPE!!!", "Better than PrestigeClient", "100% undetected*", "crystal diff", "skid proof",
         "made by Ididity", "totem pop simulator", "there is a method to this madness", "free bans included",
         "your anticheat is a joke", "32k enjoyer", "trust the method", "fly hack go brrr",
         "no cap fr fr", "ratio + you fell off", "we do a little trolling", "patched? never heard of it",
         "hypixel watchdog sleeping", "anchor diff", "self destruct in 3..2..1", "it just works",
         "better than lunar btw", "autocrystal on steroids", "they call it hacking, we call it skill",
         "touch grass? i touch obsidian", "server owner is crying rn"
      };
      /** Die gibt es nur im Cyber-Stil. */
      private static final String[] CYBER = {
         "now in 4K neon", "wake up, crystal samurai", "running on 1.21 gigawatts", "ping: 0 ms (source: trust me)", "neon lights, totem fights",
         "have you tried turning it off and on?", "loading skill... 1%", "hacking the mainframe", "powered by RGB", "beep boop, you got popped"
      };
      /** Die Virus-Sprüche glitchen grün. */
      private static final String[] VIREN = {
         "Got a Rat?", "totally not a virus", "trojan horse, but shiny", "free RAM inside", "installing 1 of 9999 viruses...",
         "your antivirus is jealous", "System32 says hi", "mining bitcoin... jk", "trust me bro.exe", "rat free since today",
         "this is fine.exe", "404: skill not found"
      };

      public static String versionText() {
         Client.TitleLook t = me();
         return t != null && t.enabled() && t.title.value && t.brand.value ? Theme.brand() : null;
      }

      public static net.minecraft.network.chat.Component splashText() {
         Client.TitleLook t = me();
         if (t == null || !t.enabled() || !t.title.value || !t.brand.value) {
            return null;
         }

         java.util.List<String> all = new java.util.ArrayList<>(java.util.List.of(SPRUECHE));
         all.addAll(java.util.List.of(VIREN));
         if (Theme.cyber()) {
            all.addAll(java.util.List.of(CYBER));
         }

         spruch = all.get(new java.util.Random().nextInt(all.size()));
         virus = java.util.List.of(VIREN).contains(spruch);
         return glitch();
      }

      private static String spruch;
      private static boolean virus;
      /** Verläufe für die übrigen Sprüche im Stil Allah: Gold, Bernstein, Koralle, Himmelblau, Flieder. */
      private static final int[][] SAND = {
         {0xFFFFE9A8, 0xFFF0B63C}, {0xFFFFD08A, 0xFFFF8A3D}, {0xFFFFC2B0, 0xFFFF6B6B}, {0xFFC8F1FF, 0xFF4FC3F7}, {0xFFEBD3FF, 0xFFB388FF}
      };
      private static final int[][] NEON = {
         {0xFFC8F6FF, 0xFF45C8FF}, {0xFF7DE4FF, 0xFFA678FF}, {0xFFE2D2FF, 0xFF9A6BFF}, {0xFFB9C8FF, 0xFF5C86FF}
      };
      private static final String STOER = "#$%&/01<>|\\_=+*";

      /** Der Spruch mit Farbe. Viren-Sprüche in Hacker-Grün: flackern leicht, ab und zu springt ein Buchstabe. null, wenn der eigene Spruch aus ist. */
      public static net.minecraft.network.chat.Component glitch() {
         Client.TitleLook t = me();
         if (spruch == null || t == null || !t.enabled() || !t.title.value || !t.brand.value) {
            return null;
         }

         long now = System.currentTimeMillis();
         java.util.Random r = new java.util.Random(now / 70L);
         // Meistens ruhig, alle paar Sekunden ein kurzer Aussetzer
         boolean burst = now % 2600L < 260L;
         net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.empty();

         if (!virus) {
            // Im Stil Method laufen die Sprüche von hell nach satt in der gewählten Farbe
            int on = Theme.on(), second = Theme.second();
            int[][] all = Theme.pick(new int[][]{{Draw.mix(second, -1, 0.6F), on}, {second, Draw.mix(on, -1, 0.1F)}, {on, Draw.mix(second, -1, 0.3F)}}, NEON, SAND);
            int[] f = all[Math.floorMod(spruch.hashCode(), all.length)];

            for (int i = 0; i < spruch.length(); i++) {
               int color = methodclient.render.Draw.mix(f[0], f[1], i / (float)Math.max(1, spruch.length() - 1));
               out.append(net.minecraft.network.chat.Component.literal(String.valueOf(spruch.charAt(i))).withColor(color & 0xFFFFFF));
            }

            return out;
         }

         for (int i = 0; i < spruch.length(); i++) {
            char c = spruch.charAt(i);
            float wave = 0.5F + 0.5F * (float)Math.sin(now / 180.0 - i * 0.55);
            int color = methodclient.render.Draw.mix(0xFF0FA83A, 0xFF5CFF7A, wave);
            if (c != ' ' && r.nextFloat() < (burst ? 0.3F : 0.015F)) {
               c = STOER.charAt(r.nextInt(STOER.length()));
               color = r.nextBoolean() ? 0xFFD8FFE0 : 0xFF00FF41;
            }

            out.append(net.minecraft.network.chat.Component.literal(String.valueOf(c)).withColor(color & 0xFFFFFF));
         }

         return out;
      }

      public static boolean noLogo() {
         Client.TitleLook t = me();
         return t != null && t.enabled() && t.title.value && t.logo.value;
      }

      public static boolean noSplash() {
         Client.TitleLook t = me();
         return t != null && t.enabled() && t.title.value && !t.brand.value && t.splash.value;
      }

      public static boolean noTexts() {
         Client.TitleLook t = me();
         return t != null && t.enabled() && t.title.value && !t.brand.value && t.texts.value;
      }

      public static boolean gold() {
         Client.TitleLook t = me();
         return t != null && t.enabled() && t.buttons.value;
      }
   }
}
