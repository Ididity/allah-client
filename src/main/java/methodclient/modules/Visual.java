package methodclient.modules;

import methodclient.util.Compat;
import methodclient.core.Category;
import methodclient.core.Lang;
import methodclient.core.Module;
import methodclient.core.Modules;
import methodclient.core.Setting;
import methodclient.render.Draw;
import methodclient.render.SkyDome;
import methodclient.render.Theme;
import methodclient.util.Act;
import methodclient.util.Day;
import methodclient.util.Targets;
import com.mojang.blaze3d.vertex.PoseStack;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
//#if >=26.0
import net.minecraft.world.item.ItemStackTemplate;
//#endif
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Quaternionf;

public final class Visual {
   private Visual() {
   }

   public static class BlockOutline extends Module {
      private final Setting.Num width;
      private final Setting.Num fill;
      private final Setting.Num grow;
      private final Setting.Color color = this.color("Farbe", -1458590);
      private final Setting.Bool pulse;
      private final Setting.Bool full;
      public final Setting.Bool hide;

      public BlockOutline() {
         super("Block-Auswahl", Category.RENDER, true, "Leuchtender Rahmen um den Block, den du anschaust.");
         this.width = this.num("Linienbreite", 1.6, 0.5, 6.0, 0.1, "");
         this.fill = this.num("Füllung", 10.0, 0.0, 100.0, 1.0, "%");
         this.grow = this.num("Größer als der Block", 0.002, 0.0, 0.1, 0.002, "Blöcke");
         this.full = this.bool("Immer ein ganzer Würfel", false);
         this.pulse = this.bool("Pulsieren", true);
         this.hide = this.bool("Normalen Rahmen ausblenden", true);
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (mc.hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK) {
            BlockPos p = h.getBlockPos();
            float a = this.pulse.value ? 0.75F + 0.25F * (float)Math.sin(System.currentTimeMillis() / 300.0) : 1.0F;
            int c = Draw.fade(this.color.get(), a);
            int f = Draw.fade(this.color.get(), a * this.fill.f() / 100.0F);
            if (this.full.value) {
               d.box3d(new AABB(p).inflate(this.grow.get()), this.width.f(), c, f);
            } else {
               List<AABB> boxes = Act.state(p).getShape(mc.level, p, CollisionContext.of(mc.player)).toAabbs();

               for (AABB b : boxes.size() > 12 ? List.of(Act.state(p).getShape(mc.level, p).bounds()) : boxes) {
                  d.box3d(b.move(p).inflate(this.grow.get()), this.width.f(), c, f);
               }
            }
         }
      }
   }

   public static class CameraTweaks extends Module {
      public final Setting.Bool clip = this.bool("Kamera geht durch Blöcke", true).tip("Nicht auf gesperrten Servern");
      public final Setting.Num distance = this.num("Abstand in der 3. Person", 4.0, 1.0, 20.0, 0.5, "Blöcke");
      public final Setting.Num stretch = this.num("Bild strecken", 100.0, 50.0, 200.0, 1.0, "%").tip("100 = normal, mehr = breitere Figuren");
      public final Setting.Num fov = this.num("Sichtfeld", 0.0, 0.0, 160.0, 1.0, "°").zero("Wie eingestellt");

      public CameraTweaks() {
         super("Kamera", Category.RENDER, true, "Abstand in der 3. Person, Blick durch Wände, gestrecktes Bild und Sichtfeld.");
      }

      public static float fov(float v) {
         Visual.CameraTweaks c = on();
         if (c != null && !c.fov.off()) {
            v = Math.max(20.0F, methodclient.core.ServerGate.allowed() ? c.fov.f() : Math.min(110.0F, c.fov.f()));
         }

         Render.Zoom z = Modules.get(Render.Zoom.class);
         return z == null ? v : v / z.frame();
      }

      public static Visual.CameraTweaks on() {
         Visual.CameraTweaks c = Modules.get(Visual.CameraTweaks.class);
         return c != null && c.active() ? c : null;
      }
   }

   public static class OwnSky extends Module {
      private Setting.Mode quality;
      public final Setting.Mode scene;
      public final Setting.Num bright;
      public final Setting.Num turn;
      public final Setting.Num spin;
      public final Setting.Num peaks;
      public final Setting.Num stars;
      public final Setting.Num sun;
      public final Setting.Num moon;
      public final Setting.Num cirrus;
      public final Setting.Bool fog;
      public final Setting.Bool clouds;
      public final Setting.Bool nether;
      public final Setting.Bool end;
      public final Setting.Bool lights;
      public final Setting.Bool meteors;
      public final Setting.Bool storm;
      /** Dateiname im Texturenpaket-Ordner, leer = der vom Client. */
      public final Setting.Str pack;

      public OwnSky() {
         super("Kristall-Himmel", Category.RENDER, true, "Eigener Himmel im Kristall-Stil: Kristallkämme am Horizont, Polarlicht und eine Sonne mit Eisring.");
         this.words = "Sky Skybox Himmel Selector Texturenpaket";
         this.action("Himmel aussuchen", "Sky Selector", () -> mc.gui.setScreen(new methodclient.gui.SkyScreen(mc.gui.screen())));
         this.pack = this.str("Himmel aus Paket", "", 200).when(() -> false);
         this.defaultOn();
         this.scene = this.mode("Motiv", 0, "Passend zur Tageszeit", "Sonnenaufgang", "Heller Tag", "Polarnacht");
         this.bright = this.num("Helligkeit", 100.0, 20.0, 150.0, 5.0, "%");
         this.header("Landschaft");
         this.peaks = this.num("Höhe der Kristalle", 100.0, 0.0, 300.0, 10.0, "%");
         this.quality = this.mode("Qualität", 1, "Leicht", "Normal", "Schön")
            .tip("Leicht: ohne Polarlicht, Funkeln und Milchstraße. Normal: ohne Glitzer in der Luft. Schön: alles, kostet am meisten FPS");
         this.lights = this.bool("Polarlicht und Funkeln", true);
         this.turn = this.num("Landschaft drehen um", 0.0, 0.0, 360.0, 5.0, "°");
         this.spin = this.num("Langsam weiterdrehen", 0.0, 0.0, 10.0, 0.5, "°/min").zero("Aus");
         this.header("Himmel");
         this.sun = this.num("Größe der Sonne", 100.0, 20.0, 400.0, 10.0, "%");
         this.moon = this.num("Größe vom Mond", 100.0, 20.0, 400.0, 10.0, "%");
         this.stars = this.num("Sterne", 100.0, 0.0, 200.0, 10.0, "%");
         this.meteors = this.bool("Sternschnuppen", true);
         this.cirrus = this.num("Schleierwolken", 100.0, 0.0, 250.0, 10.0, "%");
         this.storm = this.bool("Bei Regen trüber Himmel", true);
         this.header("Wo und wie");
         this.fog = this.bool("Nebel in Himmelsfarbe", true);
         this.clouds = this.bool("Minecraft-Wolken ausblenden", true);
         this.nether = this.bool("Auch im Nether", false);
         this.end = this.bool("Auch im Ende", true);
      }

      private static float ramp(double t, double a, double b) {
         double k = Math.max(0.0, Math.min(1.0, (t - a) / (b - a)));
         return (float)(k * k * (3.0 - 2.0 * k));
      }

      public SkyDome.Look look() {
         SkyDome.Look l = new SkyDome.Look();
         double t = (float)(Day.time() % 24000L) + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         if (t < 0.0) {
            t += 24000.0;
         }

         if (!this.scene.is(0)) {
            t = this.scene.is(1) ? 23550.0 : (this.scene.is(2) ? 4200.0 : 17000.0);
         }

         l.day = ramp(t, 700.0, 3000.0) * (1.0F - ramp(t, 9800.0, 11900.0));
         l.night = ramp(t, 12900.0, 14100.0) * (1.0F - ramp(t, 22000.0, 23300.0));
         l.dawn = Math.max(0.0F, 1.0F - l.day - l.night);
         double f = t / 24000.0 - 0.25;
         f -= Math.floor(f);
         double g = 0.5 - Math.cos(f * Math.PI) / 2.0;
         double a = (f + (g - f) / 3.0) * Math.PI * 2.0;
         l.sx = (float)(-Math.sin(a) * 0.97);
         l.sy = (float)(Math.cos(a) * 0.97);
         l.sz = 0.243F;
         l.bright = this.bright.f() / 100.0F;
         l.rain = this.storm.value ? mc.level.getRainLevel(1.0F) : 0.0F;
         l.peaks = this.peaks.f() / 100.0F;
         l.sun = this.sun.f() / 100.0F;
         l.moon = this.moon.f() / 100.0F;
         l.stars = this.stars.f() / 100.0F;
         l.clouds = this.cirrus.f() / 100.0F;
         l.lights = this.lights.value;
         l.meteors = this.meteors.value;
         l.cyber = Theme.cyber();
         SkyDome.detail = this.quality.value;
         l.time = System.currentTimeMillis() % 86400000L / 1000.0;
         l.turn = (float)Math.toRadians((this.turn.get() + this.spin.get() * l.time / 60.0) % 360.0);
         return l;
      }

      public boolean here() {
         ResourceKey<Level> d = mc.level.dimension();
         return d == Level.NETHER ? this.nether.value : d != Level.END || this.end.value;
      }

      public boolean packed() {
         return !this.pack.value.isEmpty();
      }

      public int horizon() {
         return SkyDome.horizon(this.look());
      }

      public static Visual.OwnSky on() {
         Visual.OwnSky s = Modules.get(Visual.OwnSky.class);
         return s != null && s.active() && s.here() ? s : null;
      }
   }

   public static class FreeLook extends Module {
      private final Setting.Key look = this.bind("Umschau-Taste", 342);
      private final Setting.Mode view = this.mode("Ansicht dabei", 0, "Von hinten", "Wie gerade");
      private final Setting.Num sens = this.num("Maus-Tempo", 100.0, 10.0, 300.0, 5.0, "%");
      public float yaw;
      public float pitch;
      private boolean on;
      private CameraType before;

      public FreeLook() {
         super("Free Look", Category.RENDER, false, "Taste halten: du schaust dich um, ohne die Laufrichtung zu ändern.");
      }

      public boolean looking() {
         return this.on && this.active();
      }

      public void frame() {
         boolean d = this.active() && this.look.down();
         if (d && !this.on) {
            this.yaw = methodclient.util.Sight.yaw();
            this.pitch = methodclient.util.Sight.pitch();
            this.before = mc.options.getCameraType();
            if (this.view.is(0)) {
               mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
         }

         if (!d && this.on && this.before != null) {
            mc.options.setCameraType(this.before);
         }

         this.on = d;
      }

      public void turn(double dx, double dy) {
         this.yaw = this.yaw + (float)(dx * 0.15 * this.sens.get() / 100.0);
         this.pitch = Compat.clamp(this.pitch + (float)(dy * 0.15 * this.sens.get() / 100.0), -90.0F, 90.0F);
      }

      @Override
      public void onDisable() {
         if (this.on && this.before != null) {
            mc.options.setCameraType(this.before);
         }

         this.on = false;
      }
   }

   public static class HitEffects extends Module {
      private final Setting.Mode hit = this.mode("Bei jedem Treffer", 1, "Nichts", "Eissplitter", "Seelenfeuer", "Krit-Sterne", "Glut");
      private final Setting.Mode kill;
      private final Setting.Mode tone;
      private final Setting.Num amount = this.num("Menge", 10.0, 1.0, 60.0, 1.0, "").when(() -> !this.hit.is(0));
      private final Setting.Num volume;
      private final Setting.Num pitch;
      private final Setting.Bool players;

      public HitEffects() {
         super("Treffer-Effekte", Category.RENDER, true, "Funken und Töne bei deinen Treffern, Blitz oder Splitterregen bei einem Sieg.");
         this.tone = this.mode("Ton bei jedem Treffer", 0, "Keiner", "Glocke", "Kristall", "Erfahrung", "Amboss");
         this.volume = this.num("Lautstärke", 60.0, 5.0, 100.0, 5.0, "%").when(() -> !this.tone.is(0));
         this.pitch = this.num("Tonhöhe", 120.0, 50.0, 200.0, 5.0, "%").when(() -> !this.tone.is(0));
         this.kill = this.mode("Bei einem Sieg", 1, "Nichts", "Blitz", "Splitterregen", "Beides");
         this.players = this.bool("Sieg nur bei Spielern", true);
      }

      private ParticleOptions p() {
         return switch (this.hit.value) {
            case 1 -> ParticleTypes.WAX_ON;
            case 2 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 3 -> ParticleTypes.CRIT;
            default -> ParticleTypes.LAVA;
         };
      }

      private void burst(Entity e, ParticleOptions p, int n, double speed) {
         RandomSource r = mc.level.getRandom();

         for (int i = 0; i < n; i++) {
            mc.level
               .addParticle(
                  p,
                  e.getX() + (r.nextDouble() - 0.5) * e.getBbWidth(),
                  e.getY() + r.nextDouble() * e.getBbHeight(),
                  e.getZ() + (r.nextDouble() - 0.5) * e.getBbWidth(),
                  (r.nextDouble() - 0.5) * speed,
                  r.nextDouble() * speed,
                  (r.nextDouble() - 0.5) * speed
               );
         }
      }

      @Override
      public void afterAttack(Entity e) {
         if (e instanceof LivingEntity) {
            if (!this.hit.is(0)) {
               this.burst(e, this.p(), this.amount.i(), 0.4);
            }

            if (!this.tone.is(0)) {
               float pi = this.pitch.f() / 100.0F;
               float v = this.volume.f() / 100.0F;

               mc.getSoundManager().play(switch (this.tone.value) {
                  case 1 -> Compat.ui(SoundEvents.BELL_BLOCK, pi, v);
                  case 2 -> Compat.ui(SoundEvents.AMETHYST_BLOCK_CHIME, pi, v);
                  case 3 -> Compat.ui(SoundEvents.EXPERIENCE_ORB_PICKUP, pi, v);
                  default -> Compat.ui(SoundEvents.ANVIL_LAND, pi, v * 0.5F);
               });
            }
         }
      }

      public static void killed(LivingEntity e) {
         Visual.HitEffects h = Modules.get(Visual.HitEffects.class);
         if (h != null && h.active() && !h.kill.is(0) && (!h.players.value || e instanceof Player)) {
            if (h.kill.is(1) || h.kill.is(3)) {
               LightningBolt l = new LightningBolt(EntityTypes.LIGHTNING_BOLT, mc.level);
               l.setPos(e.getX(), e.getY(), e.getZ());
               l.setVisualOnly(true);
               l.setId(-70000 - mc.level.getRandom().nextInt(10000));
               mc.level.addEntity(l);
            }

            if (h.kill.value >= 2) {
               h.burst(e, ParticleTypes.WAX_ON, 80, 2.0);
            }
         }
      }
   }

   public static class Jewels extends Module {
      private final Setting.Mode look = this.mode("Art", 0, "Kreisende Perlen", "Ring über dem Kopf", "Spirale", "Kleine Sonne");
      private final Setting.Num size = this.num("Durchmesser", 1.1, 0.3, 4.0, 0.1, "Blöcke");
      private final Setting.Num height = this.num("Höhe", 100.0, 0.0, 150.0, 5.0, "% vom Körper");
      private final Setting.Num speed;
      private final Setting.Num count = this.num("Anzahl Perlen", 6.0, 1.0, 24.0, 1.0, "").when(() -> !this.look.is(1));
      private final Setting.Bool friends;
      private final Setting.Bool first;
      private final Setting.Color color;

      public Jewels() {
         super("Schmuck", Category.RENDER, true, "Kreisende Kristalle oder ein Ring um deine Figur (siehst nur du).");
         this.speed = this.num("Tempo", 1.0, 0.0, 5.0, 0.1, "x");
         this.friends = this.bool("Auch bei Freunden", false);
         this.first = this.bool("Auch in der Ich-Ansicht", false);
         this.color = this.color("Farbe", -1855413);
      }

      @Override
      public void onWorldDraw(Draw d) {
         double t = System.currentTimeMillis() % 1000000L / 1000.0 * this.speed.get();

         for (Player p : mc.level.players()) {
            if ((p == mc.player || this.friends.value && Targets.friend(p))
               && !p.isInvisible()
               && (p != mc.player || !mc.options.getCameraType().isFirstPerson() || this.first.value)) {
               Vec3 v = p.getPosition(d.partial);
               double r = this.size.get() / 2.0;
               double y = v.y + p.getBbHeight() * this.height.get() / 100.0;
               if (this.look.is(1)) {
                  d.circle3d(v.x, y + 0.25, v.z, r * 0.6, 2.4F, this.color.get());
                  d.circle3d(v.x, y + 0.25, v.z, r * 0.6 + 0.04, 5.0F, Draw.fade(this.color.get(), 0.2F));
               } else {
                  for (int i = 0; i < this.count.i(); i++) {
                     double a = t * 1.6 + i * Math.PI * 2.0 / this.count.i();
                     double yy = this.look.is(2)
                        ? v.y + p.getBbHeight() * ((i / this.count.get() + t * 0.15) % 1.0)
                        : (this.look.is(3) ? y + 0.5 : y - 0.5 + 0.12 * Math.sin(t * 2.0 + i));
                     double rr = this.look.is(3) ? 0.22 : r;
                     float[] s = d.project(v.x + Math.cos(a) * rr, yy, v.z + Math.sin(a) * rr);
                     if (s != null) {
                        float k = (float)Math.max(1.2, 34.0 / Math.max(1.0, d.camera().distanceTo(v)) * 0.6);
                        d.orb(s[0], s[1], k * 3.0F, Draw.fade(this.color.get(), 0.3F));
                        d.pearl(s[0], s[1], k, this.color.get());
                     }
                  }

                  if (this.look.is(3)) {
                     float[] s = d.project(v.x, y + 0.5, v.z);
                     if (s != null) {
                        float k = (float)Math.max(2.0, 60.0 / Math.max(1.0, d.camera().distanceTo(v)));
                        d.orb(s[0], s[1], k * 2.4F, Draw.fade(this.color.get(), 0.5F));
                        d.pearl(s[0], s[1], k * 0.6F, -6232);
                     }
                  }
               }
            }
         }
      }
   }

   public static class JumpRings extends Module {
      private final List<Visual.JumpRings.R> rings = new ArrayList<>();
      private final Map<Integer, Boolean> ground = new HashMap<>();
      private final Setting.Num size = this.num("Größe", 1.4, 0.4, 5.0, 0.1, "Blöcke");
      private final Setting.Num life = this.num("Dauer", 0.7, 0.2, 3.0, 0.1, "Sekunden");
      private final Setting.Num width = this.num("Linienbreite", 2.0, 0.5, 6.0, 0.1, "");
      private final Setting.Bool others;
      private final Setting.Bool landing = this.bool("Auch beim Landen", false);
      private final Setting.Color color;

      public JumpRings() {
         super("Sprung-Ringe", Category.RENDER, true, "Ein leuchtender Ring breitet sich aus, wenn du springst.");
         this.others = this.bool("Auch bei anderen", false);
         this.color = this.color("Farbe", -1458590);
      }

      @Override
      public void onTick() {
         for (Player p : mc.level.players()) {
            if (p == mc.player || this.others.value) {
               Boolean was = this.ground.put(p.getId(), p.onGround());
               if (was != null && (was && !p.onGround() && p.getY() > p.yo || this.landing.value && !was && p.onGround())) {
                  this.rings.add(new Visual.JumpRings.R(new Vec3(p.getX(), Math.floor(p.yo * 2.0 + 0.01) / 2.0 + 0.03, p.getZ()), System.currentTimeMillis()));
               }
            }
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         long now = System.currentTimeMillis();
         this.rings.removeIf(rx -> now - rx.time > this.life.get() * 1000.0);

         for (Visual.JumpRings.R r : this.rings) {
            double t = (now - r.time) / (this.life.get() * 1000.0);
            double k = 1.0 - Math.pow(1.0 - t, 3.0);
            int c = Draw.fade(this.color.get(), (float)(1.0 - t));
            d.circle3d(r.pos.x, r.pos.y, r.pos.z, this.size.get() * k, this.width.f(), c);
            d.circle3d(r.pos.x, r.pos.y, r.pos.z, this.size.get() * k * 0.72, this.width.f() * 0.5F, Draw.fade(c, 0.6F));
         }
      }

      private record R(Vec3 pos, long time) {
      }
   }

   public static class RangeRings extends Module {
      private final Setting.Num mine = this.num("Meine Reichweite", 3.0, 0.0, 8.0, 0.1, "Blöcke").zero("Aus");
      private final Setting.Num theirs;
      private final Setting.Num show;
      private final Setting.Num width;
      private final Setting.Bool enemies = this.bool("Kreis um Gegner", true);
      private final Setting.Color color;
      private final Setting.Color bad;

      public RangeRings() {
         super("Reichweiten-Kreise", Category.RENDER, false, "Zeigt als Kreis am Boden, wie weit du und deine Gegner schlagen können.");
         this.theirs = this.num("Reichweite der Gegner", 3.0, 1.0, 8.0, 0.1, "Blöcke").when(() -> this.enemies.value);
         this.show = this.num("Gegner zeigen bis", 16.0, 4.0, 64.0, 1.0, "Blöcke").when(() -> this.enemies.value);
         this.width = this.num("Linienbreite", 1.6, 0.5, 5.0, 0.1, "");
         this.color = this.color("Farbe", -1458590);
         this.bad = this.color("Farbe in Reichweite", -892868);
      }

      @Override
      public void onWorldDraw(Draw d) {
         Vec3 me = mc.player.getPosition(d.partial);
         boolean near = false;
         if (this.enemies.value) {
            for (Player p : mc.level.players()) {
               if (Targets.enemy(p) && !(p.distanceTo(mc.player) > this.show.get())) {
                  boolean in = Act.distance(p) <= this.theirs.get();
                  near |= Act.distance(p) <= this.mine.get();
                  Vec3 v = p.getPosition(d.partial);
                  d.circle3d(v.x, v.y + 0.03, v.z, this.theirs.get(), this.width.f(), in ? this.bad.get() : Draw.fade(this.color.get(), 0.6F));
               }
            }
         }

         if (!this.mine.off()) {
            d.circle3d(me.x, me.y + 0.03, me.z, this.mine.get(), this.width.f(), near ? this.bad.get() : this.color.get());
         }
      }
   }

   public static class TimeChanger extends Module {
      private final Setting.Num time;
      private final Setting.Num speed;
      private final Setting.Mode mode = this.mode("Art", 0, "Feste Uhrzeit", "Schneller Wechsel", "Echte Uhrzeit");
      private double run;

      public TimeChanger() {
         super("Tageszeit", Category.RENDER, true, "Ändert die Uhrzeit nur auf deinem Bildschirm.");
         this.time = this.num("Uhrzeit", 18.0, 0.0, 23.5, 0.5, "Uhr").when(() -> this.mode.is(0));
         this.speed = this.num("Ein Tag dauert", 60.0, 5.0, 1200.0, 5.0, "Sekunden").when(() -> this.mode.is(1));
      }

      @Override
      public void onDisable() {
         Day.fake = -1L;
      }

      @Override
      public void onTick() {
         double h;
         if (this.mode.is(0)) {
            h = this.time.get();
         } else if (this.mode.is(1)) {
            this.run = (this.run + 24.0 / (this.speed.get() * 20.0)) % 24.0;
            h = this.run;
         } else {
            LocalTime t = LocalTime.now();
            h = t.getHour() + t.getMinute() / 60.0;
         }

         long day = (long)((h - 6.0 + 24.0) % 24.0 * 1000.0);
         Day.fake = day;
      }
   }

   public static class Tooltips extends Module {
      private final Setting.Bool durability;
      private final Setting.Bool food;
      private final Setting.Bool id;
      private final Setting.Bool box;
      private final Setting.Bool enchant;
      private final Setting.Num lines;

      public Tooltips() {
         super("Item-Beschreibung", Category.RENDER, true, "Mehr Infos, wenn du mit der Maus auf ein Item zeigst: Haltbarkeit, Sättigung, Inhalt von Shulkern.");
         this.defaultOn();
         this.durability = this.bool("Haltbarkeit", true);
         this.food = this.bool("Hunger und Sättigung", true);
         this.box = this.bool("Inhalt von Shulkern und Bündeln", true);
         this.lines = this.num("Höchstens", 12.0, 3.0, 27.0, 1.0, "Zeilen").when(() -> this.box.value);
         this.enchant = this.bool("Reparatur-Kosten am Amboss", false);
         this.id = this.bool("Technischer Name", false);
      }

      private static Component line(String s) {
         return Component.literal(s).withStyle(ChatFormatting.GOLD);
      }

      public static void append(ItemStack s, List<Component> l) {
         Visual.Tooltips t = Modules.get(Visual.Tooltips.class);
         if (t != null && t.enabled() && !s.isEmpty()) {
            if (t.durability.value && s.isDamageableItem() && s.isDamaged()) {
               l.add(line(Lang.f("Haltbarkeit: %s / %s", s.getMaxDamage() - s.getDamageValue(), s.getMaxDamage())));
            }

            FoodProperties f = s.get(DataComponents.FOOD);
            if (t.food.value && f != null) {
               l.add(line(Lang.f("Hunger: %s   Sättigung: %s", f.nutrition(), Lang.num(f.saturation(), 1))));
            }

            ItemContainerContents c = s.get(DataComponents.CONTAINER);
            if (t.box.value && c != null) {
               Map<String, Integer> m = new LinkedHashMap<>();

               for (ItemStackTemplate it : c.nonEmptyItems()) {
//#if >=26.0
                  ItemStack i = it.create();
//#endif
                  m.merge(i.getHoverName().getString(), i.getCount(), Integer::sum);
               }

               int n = 0;
               if (!m.isEmpty()) {
                  l.add(line(Lang.t("Inhalt:")));
               }

               for (Entry<String, Integer> e : m.entrySet()) {
                  if (n++ >= t.lines.i()) {
                     l.add(line("… +" + (m.size() - n + 1)));
                     break;
                  }

                  l.add(Component.literal(" " + e.getValue() + "x " + e.getKey()).withStyle(ChatFormatting.GRAY));
               }
            }

            Integer cost = s.get(DataComponents.REPAIR_COST);
            if (t.enchant.value && cost != null && cost > 0) {
               l.add(line(Lang.f("Amboss-Kosten: %s", cost)));
            }

            if (t.id.value) {
               l.add(Component.literal(BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).withStyle(ChatFormatting.DARK_GRAY));
            }
         }
      }
   }

   public static class Trail extends Module {
      private final Map<Integer, Deque<Visual.Trail.P>> trails = new HashMap<>();
      private final Setting.Num life;
      private final Setting.Num height;
      private final Setting.Bool friends;
      private final Setting.Bool all;
      private final Setting.Bool first;
      private final Setting.Mode look = this.mode("Art", 0, "Breites Band", "Feine Linie am Boden", "Zwei Linien");
      private final Setting.Color a;
      private final Setting.Color b;

      public Trail() {
         super("Spur", Category.RENDER, true, "Zieht ein leuchtendes Band hinter dir her.");
         this.life = this.num("Länge", 0.8, 0.1, 5.0, 0.1, "Sekunden");
         this.height = this.num("Höhe", 100.0, 5.0, 120.0, 5.0, "% vom Körper").when(() -> this.look.is(0));
         this.friends = this.bool("Auch bei Freunden", true);
         this.all = this.bool("Auch bei allen anderen", false);
         this.first = this.bool("Auch in der Ich-Ansicht", false);
         this.a = this.color("Farbe unten", -1855413);
         this.b = this.color("Farbe oben", -3639);
      }

      @Override
      public void onDisable() {
         this.trails.clear();
      }

      @Override
      public void onWorldDraw(Draw d) {
         long now = System.currentTimeMillis();

         for (Player p : mc.level.players()) {
            if ((p == mc.player || this.friends.value && Targets.friend(p) || this.all.value) && !p.isInvisible()) {
               Deque<Visual.Trail.P> t = this.trails.computeIfAbsent(p.getId(), k -> new ArrayDeque<>());
               Vec3 v = p.getPosition(d.partial);
               if (t.isEmpty() || t.peekLast().pos.distanceToSqr(v) > 0.0016) {
                  if (!t.isEmpty() && t.peekLast().pos.distanceTo(v) > 8.0) {
                     t.clear();
                  }

                  t.add(new Visual.Trail.P(v, p.getBbHeight(), now));
               }
            }
         }

         for (Entry<Integer, Deque<Visual.Trail.P>> e : this.trails.entrySet()) {
            Deque<Visual.Trail.P> t = e.getValue();

            while (!t.isEmpty() && now - t.peek().time > this.life.get() * 1000.0) {
               t.poll();
            }

            if (e.getKey() != mc.player.getId() || !mc.options.getCameraType().isFirstPerson() || this.first.value) {
               Visual.Trail.P o = null;

               for (Visual.Trail.P p : t) {
                  if (o != null) {
                     float f0 = 1.0F - (float)(now - o.time) / (this.life.f() * 1000.0F);
                     float f1 = 1.0F - (float)(now - p.time) / (this.life.f() * 1000.0F);
                     double h = this.height.get() / 100.0;
                     if (this.look.is(0)) {
                        float[] q = d.project(o.pos.add(0.0, 0.05, 0.0));
                        float[] r = d.project(p.pos.add(0.0, 0.05, 0.0));
                        float[] s = d.project(p.pos.add(0.0, p.h * h, 0.0));
                        float[] u = d.project(o.pos.add(0.0, o.h * h, 0.0));
                        if (q != null && r != null && s != null && u != null) {
                           d.quad(
                              q[0],
                              q[1],
                              Draw.fade(this.a.get(), f0 * 0.55F),
                              r[0],
                              r[1],
                              Draw.fade(this.a.get(), f1 * 0.55F),
                              s[0],
                              s[1],
                              Draw.fade(this.b.get(), f1 * 0.12F),
                              u[0],
                              u[1],
                              Draw.fade(this.b.get(), f0 * 0.12F)
                           );
                        }
                     }

                     d.line3d(o.pos.add(0.0, 0.05, 0.0), p.pos.add(0.0, 0.05, 0.0), 1.6F, Draw.fade(this.a.get(), f0));
                     if (this.look.is(2)) {
                        d.line3d(o.pos.add(0.0, o.h, 0.0), p.pos.add(0.0, p.h, 0.0), 1.6F, Draw.fade(this.b.get(), f0));
                     }
                  }

                  o = p;
               }
            }
         }

         this.trails.values().removeIf(Collection::isEmpty);
      }

      private record P(Vec3 pos, float h, long time) {
      }
   }

   public static class ViewModel extends Module {
      public final Setting.Num x;
      public final Setting.Num y;
      public final Setting.Num z;
      public final Setting.Num size;
      public final Setting.Num rx;
      public final Setting.Num ry;
      public final Setting.Num rz;
      public final Setting.Num ox;
      public final Setting.Num oy;
      public final Setting.Num oz;
      public final Setting.Num osize;
      public final Setting.Num swing;
      public final Setting.Num equip;
      public final Setting.Bool off;
      public final Setting.Bool noSwing;

      public ViewModel() {
         super("Hand-Ansicht", Category.RENDER, true, "Verschiebt, dreht und vergrößert die Items in deiner Hand.");
         this.header("Haupthand");
         this.x = this.num("Links/Rechts", 0.0, -1.5, 1.5, 0.05, "");
         this.y = this.num("Hoch/Runter", 0.0, -1.5, 1.5, 0.05, "");
         this.z = this.num("Vor/Zurück", 0.0, -2.0, 2.0, 0.05, "");
         this.size = this.num("Größe", 100.0, 20.0, 250.0, 5.0, "%");
         this.rx = this.num("Drehen X", 0.0, -180.0, 180.0, 5.0, "°");
         this.ry = this.num("Drehen Y", 0.0, -180.0, 180.0, 5.0, "°");
         this.rz = this.num("Drehen Z", 0.0, -180.0, 180.0, 5.0, "°");
         this.header("Nebenhand");
         this.off = this.bool("Gleich wie die Haupthand", false);
         this.ox = this.num("Links/Rechts", 0.0, -1.5, 1.5, 0.05, "").when(() -> !this.off.value);
         this.oy = this.num("Hoch/Runter", -0.1, -1.5, 1.5, 0.05, "").when(() -> !this.off.value);
         this.oz = this.num("Vor/Zurück", 0.0, -2.0, 2.0, 0.05, "").when(() -> !this.off.value);
         this.osize = this.num("Größe", 90.0, 20.0, 250.0, 5.0, "%").when(() -> !this.off.value);
         this.header("Schlagen");
         this.swing = this.num("Schlag-Animation", 100.0, 25.0, 400.0, 5.0, "%").tip("Nur die Anzeige: 200 = halb so schnell");
         this.noSwing = this.bool("Gar keine Schlag-Animation", false);
         this.equip = this.num("Wechsel-Animation", 100.0, 0.0, 100.0, 10.0, "%").tip("0 = Items tauchen sofort auf");
      }

      public void apply(PoseStack m, InteractionHand hand, boolean right) {
         boolean main = hand == InteractionHand.MAIN_HAND || this.off.value;
         float s = right ? 1.0F : -1.0F;
         float k = (main ? this.size : this.osize).f() / 100.0F;
         m.translate((main ? this.x : this.ox).f() * s, (main ? this.y : this.oy).f(), (main ? this.z : this.oz).f());
         if (k != 1.0F) {
            m.translate(0.5F * s, -0.4F, -0.8F);
            m.scale(k, k, k);
            m.translate(-0.5F * s, 0.4F, 0.8F);
         }

         if (main && (this.rx.get() != 0.0 || this.ry.get() != 0.0 || this.rz.get() != 0.0)) {
            m.translate(0.5F * s, -0.4F, -0.8F);
            //#if >=26.3
            m.rotate(
//#else
            m.mulPose(
//#endif
               new Quaternionf()
                  .rotationXYZ((float)Math.toRadians(this.rx.get()), (float)Math.toRadians(this.ry.get() * s), (float)Math.toRadians(this.rz.get() * s))
            );
            m.translate(-0.5F * s, 0.4F, 0.8F);
         }
      }

      public static Visual.ViewModel on() {
         Visual.ViewModel v = Modules.get(Visual.ViewModel.class);
         return v != null && v.active() ? v : null;
      }
   }

   public static class Weather extends Module {
      private final Setting.Mode mode = this.mode("Wetter", 0, "Immer klar", "Regen", "Gewitter");
      private float rain;
      private float thunder;

      public Weather() {
         super("Wetter", Category.RENDER, true, "Ändert das Wetter nur auf deinem Bildschirm.");
      }

      @Override
      public void onEnable() {
         this.rain = mc.level.getRainLevel(1.0F);
         this.thunder = mc.level.getThunderLevel(1.0F);
      }

      @Override
      public void onDisable() {
         mc.level.setRainLevel(this.rain);
         mc.level.setThunderLevel(this.thunder);
      }

      @Override
      public void onTick() {
         mc.level.setRainLevel(this.mode.is(0) ? 0.0F : 1.0F);
         mc.level.setThunderLevel(this.mode.is(2) ? 1.0F : 0.0F);
      }
   }
}
