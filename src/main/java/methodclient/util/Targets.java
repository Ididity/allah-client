package methodclient.util;

import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.modules.Client;
import methodclient.modules.Combat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;

public final class Targets {
   public static final List<Targets> ALL = new ArrayList<>();
   public final Setting.Bool players;
   public final Setting.Bool monsters;
   public final Setting.Bool animals;
   public final Setting.Bool others;
   public final Setting.Bool friends;
   public final Setting.Bool invisible;
   public final Setting.Bool tamed;
   public final Setting.Bool babies;
   public final Setting.Bool team;
   public final Setting.Bool naked;
   public final Setting.Bool bots;
   public final Setting.Bool sleeping;
   public final Setting.Bool named;
   public final Setting.Bool neutral;
   public final Setting.Bool armed;
   public final Setting.Bool creative;
   public final Setting.Num fresh;
   public final Setting.Num hpMax;
   public final Setting.Listing only;
   public final Setting.Listing never;

   public Targets(Module m, boolean mobs) {
      ALL.add(this);
      m.settings.add(new Setting.Header("Ziele").closed());
      this.players = b(m, "Spieler", true);
      this.monsters = b(m, "Monster", true);
      this.animals = b(m, "Tiere", false);
      this.others = b(m, "Andere (Dorfbewohner, Golems …)", false);
      m.settings.add(new Setting.Header("Ziele: Spieler").closed());
      this.friends = b(m, "Freunde verschonen", true);
      this.team = b(m, "Eigenes Team verschonen", true);
      this.naked = b(m, "Spieler ohne Rüstung verschonen", false);
      this.armed = b(m, "Nur Spieler mit Waffe in der Hand", false);
      this.bots = b(m, "Nur echte Spieler aus der Tab-Liste", false);
      this.sleeping = b(m, "Auch schlafende Spieler", true);
      this.creative = b(m, "Auch Spieler im Kreativmodus", false);
      this.fresh = n(m, "Neue Spieler ignorieren für", 0.0, 0.0, 200.0, 5.0, "Ticks");
      m.settings.add(new Setting.Header("Ziele: Mobs").closed());
      this.neutral = b(m, "Endermen, Wölfe usw. nur wenn sie wütend sind", true);
      this.tamed = b(m, "Auch Gezähmte", false);
      this.named = b(m, "Auch Mobs mit Namensschild", true);
      this.babies = b(m, "Auch Babys", true);
      this.only = new Setting.Listing("Nur diese Mobs (leer = alle)", Setting.Kind.ENTITY);
      this.never = new Setting.Listing("Nie diese Mobs", Setting.Kind.ENTITY);
      m.settings.add(this.only);
      m.settings.add(this.never);
      m.settings.add(new Setting.Header("Ziele: Sonstiges").closed());
      this.invisible = b(m, "Auch Unsichtbare", false);
      this.invisible.tip("Aus: Es zählen nur Spieler, die du in den letzten fünf Sekunden wirklich auf dem Bildschirm gesehen hast. Keine unsichtbaren, keine hinter Wänden und keine Fake-Spieler");
      this.hpMax = n(m, "Nur Ziele unter", 0.0, 0.0, 100.0, 1.0, "Leben");
   }

   private static Setting.Bool b(Module m, String n, boolean v) {
      Setting.Bool s = new Setting.Bool(n, v);
      m.settings.add(s);
      return s;
   }

   private static Setting.Num n(Module m, String n, double v, double a, double b, double st, String u) {
      Setting.Num s = new Setting.Num(n, v, a, b, st, u).zero("Aus");
      m.settings.add(s);
      return s;
   }

   public static Targets.Type type(Entity e) {
      if (e instanceof Player) {
         return Targets.Type.PLAYER;
      }

      if (e instanceof LivingEntity && !(e instanceof ArmorStand)) {
         MobCategory g = e.getType().getCategory();
         if (g == MobCategory.MONSTER) {
            return Targets.Type.MONSTER;
         } else {
            return g == MobCategory.MISC ? Targets.Type.OTHER : Targets.Type.ANIMAL;
         }
      } else {
         return Targets.Type.NONE;
      }
   }

   public static boolean friend(Entity e) {
      return e instanceof Player p && Modules.get(Client.Friends.class).is(p);
   }

   public static boolean enemy(Entity e) {
      return e instanceof Enemy && e instanceof LivingEntity l
         ? l.isAlive() && !e.isInvisible()
         : e instanceof Player p && p != Minecraft.getInstance().player && p.isAlive() && !p.isSpectator() && !p.isCreative() && !friend(p);
   }

   /** Wie enemy(), aber nur, wer für mich wirklich zu sehen ist. Für alles, was von selbst zielt, schlägt oder beim Gegner etwas setzt. */
   public static boolean foe(Entity e) {
      return enemy(e) && Seen.real(e);
   }

   public boolean ok(Entity e) {
      Minecraft mc = Minecraft.getInstance();
      if (e != mc.player && e != mc.player.getVehicle() && e instanceof LivingEntity l && e.isAlive() && !l.isDeadOrDying() && !e.isSpectator()) {
         Targets.Type t = type(e);

         boolean type = switch (t) {
            case PLAYER -> this.players.value;
            case MONSTER -> this.monsters.value;
            case ANIMAL -> this.animals.value;
            case OTHER -> this.others.value;
            case NONE -> false;
         };
         boolean hidden = t == Targets.Type.PLAYER ? !Seen.real(e) : e.isInvisible();
         if (!type || !this.invisible.value && hidden || !this.hpMax.off() && Dmg.health(l) > this.hpMax.get()) {
            return false;
         }

         if (t == Targets.Type.PLAYER) {
            Player p = (Player)e;
            if (this.friends.value && friend(e) || this.team.value && mc.player.isAlliedTo(e) || !this.creative.value && p.isCreative()) {
               return false;
            } else if (!this.sleeping.value && p.isSleeping() || !this.fresh.off() && p.tickCount < this.fresh.get()) {
               return false;
            } else if (this.bots.value && mc.getConnection() != null && mc.getConnection().getPlayerInfo(p.getUUID()) == null) {
               return false;
            } else {
               return this.naked.value && p.getArmorValue() == 0 ? false : !this.armed.value || Combat.weapon(p.getMainHandItem());
            }
         } else if (!this.only.ids.isEmpty() && !this.only.has(e.getType()) || this.never.has(e.getType())) {
            return false;
         } else if (!this.tamed.value && e instanceof TamableAnimal ta && ta.isTame()) {
            return false;
         } else {
            return !this.neutral.value || !(t == Targets.Type.MONSTER && e instanceof NeutralMob a) || a.isAngry() || e instanceof Mob m && m.isAggressive()
               ? (this.named.value || !e.hasCustomName()) && (this.babies.value || !l.isBaby())
               : false;
         }
      } else {
         return false;
      }
   }

   public static boolean blast(LivingEntity e) {
      for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         if (Inv.enchant(e.getItemBySlot(s), Enchantments.BLAST_PROTECTION) > 0) {
            return true;
         }
      }

      return false;
   }

   public enum Type {
      PLAYER,
      MONSTER,
      ANIMAL,
      OTHER,
      NONE;
   }
}
