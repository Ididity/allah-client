package methodclient.core;

import methodclient.MethodClient;
import methodclient.modules.Baritone;
import methodclient.modules.Build;
import methodclient.modules.Client;
import methodclient.modules.Combat;
import methodclient.modules.Crystal;
import methodclient.modules.Explosive;
import methodclient.modules.Fast;
import methodclient.modules.Fight;
import methodclient.modules.Hud;
import methodclient.modules.Ki;
import methodclient.modules.Macros;
import methodclient.modules.Minigames;
import methodclient.modules.Movement;
import methodclient.modules.Pvp;
import methodclient.modules.Render;
import methodclient.modules.Visual;
import methodclient.modules.World;
import methodclient.render.Draw;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class Modules {
   private static final Map<Class<?>, Module> MAP = new LinkedHashMap<>();
   public static final List<Module> ALL = new ArrayList<>();
   private static boolean dead;
   private static float health;

   private Modules() {
   }

   private static void add(Module... ms) {
      for (Module m : ms) {
         m.late();
         MAP.put(m.getClass(), m);
         ALL.add(m);
      }
   }

   public static <T extends Module> T get(Class<T> c) {
      return (T)MAP.get(c);
   }

   /** Was vor dem Vanilla-Knopf eingestellt war, damit man es zurücknehmen kann. */
   private static final Map<Setting, com.google.gson.JsonElement> before = new java.util.IdentityHashMap<>();

   /** Alle Module: Reichweite und Co. wie im normalen Spiel, nur das Tempo ist schneller. */
   public static void vanilla() {
      int n = 0;

      for (Module m : ALL) {
         if (m.hasVanilla() && !m.atLevel(Setting.VANILLA)) {
            for (Setting s : m.settings) {
               com.google.gson.JsonElement old = s.save();
               if (old != null) {
                  before.putIfAbsent(s, old);
               }
            }

            m.level(Setting.VANILLA);
            n++;
         }
      }

      Notify.good("Vanilla", n == 0 ? Lang.t("Alles ist schon normal eingestellt") : Lang.f("%s Module umgestellt", n));
   }

   public static void unvanilla() {
      before.forEach(Setting::load);
      before.clear();
      Config.markDirty();
      Notify.good("Vanilla", Lang.t("Deine alten Werte sind wieder da"));
   }

   public static boolean changed() {
      return !before.isEmpty();
   }

   public static boolean active(Class<? extends Module> c) {
      Module m = MAP.get(c);
      return m != null && m.active();
   }

   public static void init() {
      add(
         new Combat.KillAura(),
         new Combat.TriggerBot(),
         new Combat.AimAssist(),
         new Combat.AutoTotem(),
         new Pvp.DoubleHand(),
         new Combat.AutoWeapon(),
         new Fight.ShieldBreak(),
         new Combat.CritJump(),
         new Fight.FastBow(),
         new Combat.AutoBow(),
         new Fight.BowAim(),
         new Fight.AutoCrossbow(),
         new Fight.FullBox(),
         new Fight.SelfTrap(),
         new Combat.Surround(),
         new Combat.AutoArmor(),
         new Combat.AutoHeal(),
         new Fight.Offhand(),
         new Combat.ShieldGuard(),
         new Pvp.Reach(),
         new Combat.Hitboxes(),
         new Fight.AutoWeb(),
         new Fight.Reflect(),
         new Fight.ArrowDodge(),
         new Fight.KeepDistance(),
         new Fight.Extinguish()
      );
      add(
         new methodclient.modules.CrystalTiming(),
         new Crystal.CrystalAura(),
         new Crystal.CrystalMacro(),
         new Crystal.CrystalBreaker(),
         new Crystal.AutoDtap(),
         new Crystal.AutoTTap(),
         new Crystal.AnchorMacro(),
         new Explosive.AnchorAura(),
         new Explosive.BedAura(),
         new Fast.FastCrystal(),
         new Fast.FastXp(),
         new Crystal.AutoXp(),
         new Crystal.CrystalOptimizer(),
         new Crystal.HoleEsp(),
         new Explosive.HoleFill(),
         new Explosive.HoleSnap(),
         new Explosive.CityEsp(),
         new Explosive.DamagePreview(),
         new Explosive.TapText()
      );
      add(
         new Macros.Macro1(),
         new Macros.Macro2(),
         new Macros.Macro3(),
         new Macros.Macro4(),
         new Macros.Macro5(),
         new Macros.Macro6(),
         new Macros.AutoClicker(),
         new Pvp.KbReplace(),
         new Pvp.HitThrough(),
         new Pvp.MaceSwap(),
         new Pvp.StunSlam(),
         new Macros.ShieldDrain(),
         new Pvp.MaceDamage(),
         new Pvp.LungeSwap(),
         new Pvp.WindJump(),
         new Macros.PearlCatch(),
         new Macros.PearlChase(),
         new Pvp.TntCart(),
         new Pvp.TrapMacro(),
         new Pvp.WTap(),
         new Pvp.JumpReset(),
         new Macros.EnchantSwap(),
         new Pvp.QuickItems(),
         new Pvp.AutoPot(),
         new Pvp.ElytraSwap(),
         new Pvp.AutoClutch(),
         new Pvp.NoDelay()
      );
      add(
         new Movement.Sprint(),
         new Movement.Speed(),
         new Movement.Strafe(),
         new Movement.Fly(),
         new Movement.ElytraFly(),
         new Movement.AutoElytra(),
         new Movement.AutoRocket(),
         new Movement.AirJump(),
         new Movement.HighJump(),
         new Movement.LongJump(),
         new Movement.AutoJump(),
         new Movement.Step(),
         new Movement.ReverseStep(),
         new Movement.Spider(),
         new Movement.FastClimb(),
         new Movement.NoFall(),
         new Movement.Velocity(),
         new Movement.NoSlow(),
         new Movement.NoPush(),
         new Movement.SafeWalk(),
         new Movement.Eagle(),
         new Movement.AutoSneak(),
         new Movement.InvMove(),
         new Movement.AutoWalk(),
         new Movement.Jesus(),
         new Movement.SwimSpeed(),
         new Movement.Slippy(),
         new Movement.Glide(),
         new Movement.AntiVoid(),
         new Movement.TargetStrafe(),
         new Movement.BoatFly(),
         new Movement.RideSpeed(),
         new Movement.Timer(),
         new Movement.Freecam()
      );
      add(
         new Baritone.GoTo(),
         new Baritone.AutoMine(),
         new Baritone.Find(),
         new Baritone.Follow()
      );
      add(
         new Minigames.Coinflip(),
         new Minigames.Wheel(),
         new Minigames.Giveaway(),
         new Minigames.Blackjack(),
         new Minigames.Snake(),
         new Minigames.Falcon(),
         new Minigames.Duel()
      );
      add(
         new Build.LitematicaPlacer(),
         new Build.AreaMiner(),
         new World.Scaffold(),
         new World.AutoTool(),
         new World.ToolSaver(),
         new World.FastBreak(),
         new Fast.FastPlace(),
         new Fast.FastUse(),
         new Fast.FastThrow(),
         new World.Nuker(),
         new World.VeinMiner(),
         new Build.AutoFarm(),
         new Build.AutoBreed(),
         new Build.AutoShear(),
         new Build.AutoTorch(),
         new Build.AirPlace(),
         new Build.LiquidFill(),
         new World.GhostHand(),
         new World.ChestStealer(),
         new World.ChestFill(),
         new World.ChestAura(),
         new World.InvSort(),
         new World.AutoRefill(),
         new World.InvCleaner(),
         new World.AutoFish(),
         new World.Misclick(),
         new World.StashFinder(),
         new World.AntiAfk(),
         new World.AutoRespawn(),
         new World.AutoLog(),
         new World.Logout()
      );
      add(
         new Render.Esp(),
         new Render.Tracers(),
         new Render.Nametags(),
         new Render.StorageEsp(),
         new Render.SpawnerEsp(),
         new Render.BlockEsp(),
         new Render.XRay(),
         new Render.Trajectories(),
         new Render.Incoming(),
         new Render.AntiVanish(),
         new Render.LogoutSpots(),
         new Render.Waypoints(),
         new Render.Breadcrumbs(),
         new Render.LightOverlay(),
         new Render.DamageNumbers(),
         new Render.PopCounter(),
         new Render.PopGhost(),
         new methodclient.modules.PlaceView(),
         new Render.HealthIndicator(),
         new Render.Fullbright(),
         new Render.Zoom(),
         new Render.NoRender(),
         new Render.HideMobs(),
         new Render.Crosshair(),
         new Visual.OwnSky(),
         new Visual.TimeChanger(),
         new Visual.Weather(),
         new Visual.BlockOutline(),
         new Visual.ViewModel(),
         new Visual.CameraTweaks(),
         new Visual.FreeLook(),
         new Visual.RangeRings(),
         new Visual.HitEffects(),
         new Visual.Trail(),
         new Visual.Jewels(),
         new Visual.JumpRings(),
         new Visual.Tooltips()
      );
      add(
         new Hud.StatsCalc(),
         new Hud.Watermark(),
         new Hud.ModuleList(),
         new Hud.Info(),
         new Hud.TargetHud(),
         new Hud.InvScanner(),
         new methodclient.modules.Foe.Bar(),
         new methodclient.modules.Foe.Card(),
         new Hud.ArmorHud(),
         new Hud.ItemCounter(),
         new Hud.InventoryHud(),
         new Hud.Keystrokes(),
         new Hud.Cps(),
         new Hud.Combo(),
         new Hud.Effects(),
         new Hud.Cooldowns(),
         new Hud.Radar(),
         new Hud.NearPlayers(),
         new Hud.Compass(),
         new Hud.Warnings(),
         new Hud.FightLog(),
         new Hud.Statistics(),
         new Hud.BlockInfo(),
         new Hud.ItemInfo(),
         new Hud.PlayerModel(),
         new Hud.Clock(),
         new Hud.Speedo(),
         new Hud.Graph(),
         new Hud.Note()
      );
      add(
         new Client.Menu(),
         new Client.TitleLook(),
         new Client.StartAnimation(),
         new Client.Profiles(),
         new Client.Friends(),
         new Client.Servers(),
         new methodclient.modules.Plugins(),
         new Client.Notifications(),
         new Ki(),
         new Client.Chat(),
         new Client.ChatMacros(),
         new Client.Timing(),
         new Client.AutoMessage(),
         new Client.NameProtect(),
         new Client.AutoReconnect(),
         new Client.FakePlayer(),
         new Client.Panic()
      );
   }

   /** Das Modul, das gerade läuft. Ihm gehören Drehungen und vorgemerkte Schläge. */
   public static Module current;

   private static void each(Consumer<Module> c) {
      for (Module m : ALL) {
         if (m.active()) {
            Module outer = current;
            current = m;

            try {
               c.accept(m);
            } catch (Exception e) {
               MethodClient.LOG.error("Modul {} abgeschaltet", m.name, e);
               m.set(false, false);
               Notify.bad(m.name, "Fehler, wurde abgeschaltet");
            } finally {
               current = outer;
            }
         }
      }
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      boolean world = mc.player != null && mc.level != null && mc.gameMode != null;
      if (world) {
         boolean d = mc.player.isDeadOrDying();
         boolean hurt = mc.player.getHealth() < health - 0.01F;
         health = mc.player.getHealth();

         for (Module m : ALL) {
            if (m.enabled() && (d && !dead && m.rules.offDeath.value || hurt && m.rules.offHit.value)) {
               m.set(false, true);
            }
         }

         dead = d;
      } else if (health != 0.0F) {
         health = 0.0F;

         for (Module m : ALL) {
            if (m.enabled() && m.rules.offLeave.value) {
               m.set(false, false);
            }
         }
      }

      for (Module m : ALL) {
         m.update();
      }

      if (world) {
         each(Module::onTick);
      }
   }

   public static void worldDraw(Draw d) {
      each(m -> {
         float a = d.alpha;
         m.onWorldDraw(d);
         d.alpha = a;
      });
   }

   public static void attack(Entity e) {
      if (e instanceof net.minecraft.world.entity.LivingEntity) {
         methodclient.util.Human.struck(e, methodclient.modules.Combat.critNow() && net.minecraft.client.Minecraft.getInstance().player.getAttackStrengthScale(0.5F) > 0.9F);
      }

      methodclient.util.Hits.attack(e);
      each(m -> m.onAttack(e));
   }

   public static void afterAttack(Entity e) {
      each(m -> m.afterAttack(e));
   }

   public static void release(ItemStack s, int ticks) {
      each(m -> m.onRelease(s, ticks));
   }

   public static void pop(LivingEntity e) {
      methodclient.util.Tally.pop(e);
      each(m -> m.onTotemPop(e));
   }

   public static void key(int code, boolean press) {
      if (press) {
         int best = 0;

         for (Module m : ALL) {
            best = Math.max(best, m.key.hit(code));
         }

         if (best == 0) {
            return;
         }

         for (Module m : ALL) {
            if (m.key.hit(code) == best) {
               if (!m.rules.keyMode.is(0) && m.switchable) {
                  m.set(m.rules.keyMode.is(1), false);
               } else {
                  m.toggle();
               }
            }
         }
      } else {
         for (Module m : ALL) {
            if (!m.rules.keyMode.is(0) && m.switchable && m.key.uses(code)) {
               m.set(m.rules.keyMode.is(2), false);
            }
         }
      }
   }
}
