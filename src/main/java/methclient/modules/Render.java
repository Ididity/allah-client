package methclient.modules;

import methclient.util.Act;
import methclient.util.Bones;
import methclient.util.Compat;
import methclient.core.Category;
import methclient.core.Lang;
import methclient.core.Module;
import methclient.core.Modules;
import methclient.core.Notify;
import methclient.core.Setting;
import methclient.mixin.MobSpawnerLogicAccessor;
import methclient.render.Draw;
import methclient.render.Projector;
import methclient.render.Theme;
import methclient.util.Ballistics;
import methclient.util.Dmg;
import methclient.util.Hurt;
import methclient.util.Inv;
import methclient.util.Seen;
import methclient.util.Spots;
import methclient.util.Sweep;
import methclient.util.Tally;
import methclient.util.Targets;
import methclient.util.Rot;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Render {
   private Render() {
   }

   static AABB lerped(Entity e, float pt) {
      return e.getBoundingBox().move(e.getPosition(pt).subtract(e.position()));
   }

   static int healthColor(float f) {
      return f > 0.5F ? Draw.mix(-998308, -6501489, (f - 0.5F) * 2.0F) : Draw.mix(-1552326, -998308, f * 2.0F);
   }

   public static class AntiVanish extends Module {
      private final Setting.Bool ghosts;
      private final Setting.Bool watch;
      private final Setting.Bool noTab;
      private final Setting.Bool sound;
      private final Setting.Color color;
      private final Setting.Num wait;
      private final Map<UUID, String> known = new HashMap<>();
      private final Map<String, Integer> gone = new HashMap<>();
      private static final Map<String, Long> CHAT = new HashMap<>();

      public AntiVanish() {
         super("Anti Vanish", Category.RENDER, false, "Macht unsichtbare Spieler sichtbar und meldet, wenn jemand heimlich aus der Tab-Liste verschwindet.");
         this.ghosts = this.bool("Unsichtbare durchscheinend zeigen", true);
         this.color = this.color("Farbe der Umrandung", -2512912).when(() -> this.ghosts.value);
         this.watch = this.bool("Verschwinden aus der Tab-Liste melden", true);
         this.wait = this.num("Warten auf Abmelde-Nachricht", 2.0, 0.5, 10.0, 0.5, "Sekunden")
            .<Setting>when(() -> this.watch.value)
            .tip("Kommt keine Nachricht im Chat, war es vermutlich ein Vanish");
         this.noTab = this.bool("Spieler ohne Tab-Eintrag markieren", true);
         this.sound = this.bool("Warnton", false);
      }

      public static boolean reveal() {
         Render.AntiVanish a = Modules.get(Render.AntiVanish.class);
         return a != null && a.active() && a.ghosts.value;
      }

      public static void chat(String s) {
         CHAT.put(s, System.currentTimeMillis());
         CHAT.values().removeIf(t -> System.currentTimeMillis() - t > 20000L);
      }

      @Override
      public void onDisable() {
         this.known.clear();
         this.gone.clear();
      }

      @Override
      public void onTick() {
         if (this.watch.value && !mc.hasSingleplayerServer()) {
            Map<UUID, String> now = new HashMap<>();

            for (PlayerInfo e : mc.getConnection().getOnlinePlayers()) {
               now.put(e.getProfile().id(), e.getProfile().name());
            }

            for (Entry<UUID, String> e : this.known.entrySet()) {
               if (!now.containsKey(e.getKey())) {
                  this.gone.put(e.getValue(), (int)(this.wait.get() * 20.0));
               }
            }

            for (Entry<UUID, String> e : now.entrySet()) {
               this.gone.remove(e.getValue());
            }

            this.known.clear();
            this.known.putAll(now);
            this.gone.entrySet().removeIf(ex -> {
               if ((Integer)ex.getValue() > 0) {
                  ex.setValue((Integer)ex.getValue() - 1);
                  return false;
               }

               if (CHAT.keySet().stream().noneMatch(s -> s.contains((CharSequence)ex.getKey()))) {
                  Notify.warn((String)ex.getKey(), "Aus der Tab-Liste verschwunden, vielleicht unsichtbar");
                  if (this.sound.value) {
                     mc.getSoundManager().play(Compat.ui(SoundEvents.BELL_BLOCK, 0.8F));
                  }
               }

               return true;
            });
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Player p : mc.level.players()) {
            if (p != mc.player) {
               boolean inv = this.ghosts.value && p.isInvisible();
               boolean tab = this.noTab.value && mc.getConnection().getPlayerInfo(p.getUUID()) == null;
               if (inv || tab) {
                  float[] r = d.rect2d(Render.lerped(p, d.partial).inflate(0.05));
                  if (r != null) {
                     Render.Esp.frame(d, r[0], r[1], r[2] - r[0], r[3] - r[1], 1.2F, 0.28F, this.color.get());
                     d.shadow(
                        p.getName().getString() + "  " + Lang.t(inv ? "unsichtbar" : "nicht in der Tab-Liste"),
                        (r[0] + r[2]) / 2.0F,
                        r[1] - 7.0F,
                        Draw.Font.SMALL,
                        this.color.get() | 0xFF000000,
                        0.5F
                     );
                  }
               }
            }
         }
      }
   }

   public static class BlockEsp extends Module {
      private final Setting.Listing blocks;
      private final Setting.Num range;
      private final Setting.Num width;
      private final Setting.Num fill;
      private final Setting.Num max;
      private final Setting.Num speed;
      private final Setting.Mode colorMode;
      private final Setting.Color color;
      private final Setting.Bool tracer;
      private final Map<Long, List<Render.BlockEsp.Hit>> found = new HashMap<>();
      private final Deque<long[]> queue = new ArrayDeque<>();
      private int hash;
      private Object world;

      public BlockEsp() {
         super("Block ESP", Category.RENDER, false, "Sucht ausgewählte Blöcke und zeigt sie durch Wände.");
         this.blocks = this.list(
            "Blöcke", Setting.Kind.BLOCK, "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris", "minecraft:spawner"
         );
         this.range = this.num("Umkreis", 5.0, 1.0, 16.0, 1.0, "Chunks");
         this.colorMode = this.mode("Farbe", 0, "Kartenfarbe des Blocks", "Eine Farbe");
         this.color = this.color("Feste Farbe", -1855413).when(() -> this.colorMode.is(1));
         this.width = this.num("Linienbreite", 1.2, 0.5, 5.0, 0.1, "");
         this.fill = this.num("Füllung", 15.0, 0.0, 100.0, 1.0, "%");
         this.max = this.num("Höchstens anzeigen", 2000.0, 100.0, 10000.0, 100.0, "Blöcke");
         this.speed = this.num("Such-Tempo", 6.0, 1.0, 40.0, 1.0, "Chunks/Tick");
         this.tracer = this.bool("Linien dorthin", false);
      }

      @Override
      public String info() {
         return String.valueOf(this.found.values().stream().mapToInt(List::size).sum());
      }

      @Override
      public void onDisable() {
         this.found.clear();
         this.queue.clear();
      }

      @Override
      public void onTick() {
         if (this.blocks.ids.hashCode() != this.hash || this.world != mc.level) {
            this.hash = this.blocks.ids.hashCode();
            this.world = mc.level;
            this.found.clear();
            this.queue.clear();
         }

         int cx = mc.player.chunkPosition().x();
         int cz = mc.player.chunkPosition().z();
         int r = this.range.i();
         if (this.queue.isEmpty()) {
            this.found.keySet().removeIf(k -> Math.abs((int)(k >> 32) - cx) > r || Math.abs((int)k.longValue() - cz) > r);

            for (int ring = 0; ring <= r; ring++) {
               for (int x = -ring; x <= ring; x++) {
                  for (int z = -ring; z <= ring; z++) {
                     if (Math.max(Math.abs(x), Math.abs(z)) == ring) {
                        this.queue.add(new long[]{cx + x, cz + z});
                     }
                  }
               }
            }
         }

         long t0 = System.nanoTime();

         // Höchstens anderthalb Millisekunden pro Tick, sonst ruckelt es
         for (int i = 0; i < this.speed.i() && !this.queue.isEmpty() && System.nanoTime() - t0 < 1500000L; i++) {
            long[] c = this.queue.poll();
            this.scan((int)c[0], (int)c[1]);
         }
      }

      private void scan(int cx, int cz) {
         long key = (long)cx << 32 | cz & 4294967295L;
         LevelChunk ch = mc.level.getChunk(cx, cz);
         List<Render.BlockEsp.Hit> l = new ArrayList<>();
         LevelChunkSection[] secs = ch.getSections();

         for (int i = 0; i < secs.length; i++) {
            LevelChunkSection s = secs[i];
            if (s != null && !s.hasOnlyAir() && s.maybeHas(bx -> this.blocks.has(bx.getBlock()))) {
               int by = ch.getSectionYFromSectionIndex(i) << 4;

               for (int y = 0; y < 16; y++) {
                  for (int z = 0; z < 16; z++) {
                     for (int x = 0; x < 16; x++) {
                        BlockState b = s.getBlockState(x, y, z);
                        if (this.blocks.has(b.getBlock()) && l.size() <= 3000) {
                           BlockPos p = new BlockPos((cx << 4) + x, by + y, (cz << 4) + z);
                           l.add(new Render.BlockEsp.Hit(p, this.tint(b, p)));
                        }
                     }
                  }
               }
            }
         }

         if (l.isEmpty()) {
            this.found.remove(key);
         } else {
            this.found.put(key, l);
         }
      }

      private int tint(BlockState b, BlockPos p) {
         String id = BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
         if (id.contains("diamond")) {
            return -11671308;
         }

         if (id.contains("debris") || id.contains("netherite")) {
            return -4617361;
         }

         if (id.contains("emerald")) {
            return -13311878;
         }

         if (id.contains("gold")) {
            return -10163;
         }

         if (id.contains("redstone")) {
            return -50384;
         }

         if (id.contains("lapis")) {
            return -11698945;
         }

         if (id.contains("iron")) {
            return -1721958;
         }

         if (id.contains("copper")) {
            return -1538214;
         }

         if (id.contains("spawner")) {
            return -892868;
         }

         int c = b.getMapColor(mc.level, p).col;
         return c == 0 ? Theme.tone(-528675) : Draw.mix(0xFF000000 | c, -1, 0.2F);
      }

      @Override
      public void onWorldDraw(Draw d) {
         int n = 0;

         for (List<Render.BlockEsp.Hit> l : this.found.values()) {
            for (Render.BlockEsp.Hit h : l) {
               if (n++ > this.max.i()) {
                  return;
               }

               int c = this.colorMode.is(1) ? this.color.get() : h.color;
               d.box3d(new AABB(h.pos), this.width.f(), c, Draw.fade(c, this.fill.f() / 100.0F));
               if (this.tracer.value) {
                  float[] s = d.project(Vec3.atCenterOf(h.pos));
                  if (s != null) {
                     d.line(d.w / 2.0F, d.h / 2.0F, s[0], s[1], 1.0F, Draw.fade(c, 0.5F));
                  }
               }
            }
         }
      }

      private record Hit(BlockPos pos, int color) {
      }
   }

   public static class Breadcrumbs extends Module {
      private final Setting.Num length;
      private final Setting.Num width;
      private final Setting.Color color;
      private final List<Vec3> pts = new ArrayList<>();

      public Breadcrumbs() {
         super("Breadcrumbs", Category.RENDER, true, "Zeichnet den Weg, den du gelaufen bist.");
         this.length = this.num("Länge", 500.0, 50.0, 5000.0, 50.0, "Punkte");
         this.width = this.num("Linienbreite", 1.6, 0.5, 5.0, 0.1, "");
         this.color = this.color("Farbe", -1855413);
         this.action("Weg", "Löschen", this.pts::clear);
      }

      @Override
      public void onDisable() {
         this.pts.clear();
      }

      @Override
      public void onTick() {
         Vec3 p = mc.player.position().add(0.0, 0.1, 0.0);
         if (!this.pts.isEmpty() && this.pts.getLast().distanceTo(p) > 30.0) {
            this.pts.clear();
         }

         if (this.pts.isEmpty() || this.pts.getLast().distanceTo(p) > 0.3) {
            this.pts.add(p);
         }

         while (this.pts.size() > this.length.i()) {
            this.pts.removeFirst();
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (int i = 1; i < this.pts.size(); i++) {
            d.line3d(this.pts.get(i - 1), this.pts.get(i), this.width.f(), Draw.fade(this.color.get(), 0.25F + 0.75F * i / this.pts.size()));
         }
      }
   }

   public static class Crosshair extends Module {
      private final Setting.Mode shape = this.mode("Form", 0, "Kreuz", "Kreis", "Nur Punkt", "T-Form");
      private final Setting.Num size = this.num("Größe", 5.0, 1.0, 30.0, 0.5, "");
      private final Setting.Num gap = this.num("Lücke", 2.0, 0.0, 15.0, 0.5, "").when(() -> this.shape.is(0) || this.shape.is(3));
      private final Setting.Num width = this.num("Dicke", 1.2, 0.5, 6.0, 0.1, "");
      private final Setting.Color color;
      private final Setting.Color enemy;
      private final Setting.Bool dot = this.bool("Punkt in der Mitte", false);
      private final Setting.Bool outline = this.bool("Dunkler Rand", true);
      private final Setting.Bool cooldown = this.bool("Angriffs-Ladung als Ring", true);

      public Crosshair() {
         super("Crosshair", Category.RENDER, true, "Eigenes Fadenkreuz.");
         this.color = this.color("Farbe", -1);
         this.enemy = this.color("Farbe auf Gegner", -892868);
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (mc.options.getCameraType().isFirstPerson()) {
            float x = Math.round(d.w / 2.0F * d.ratio) / d.ratio;
            float y = Math.round(d.h / 2.0F * d.ratio) / d.ratio;
            boolean on = mc.hitResult instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity;
            if (this.outline.value) {
               this.shape(d, x, y, this.width.f() + 1.4F, -1610612736, 0.7F);
            }

            this.shape(d, x, y, this.width.f(), on ? this.enemy.get() : this.color.get(), 0.0F);
            float cd = mc.player.getAttackStrengthScale(d.partial);
            if (this.cooldown.value && cd < 1.0F) {
               d.arc(x, y, this.size.f() + this.gap.f() + 4.0F, -90.0F, -90.0F + 360.0F * cd, 1.2F, Draw.fade(this.color.get(), 0.8F));
            }
         }
      }

      private void shape(Draw d, float x, float y, float w, int c, float e) {
         float g = this.gap.f() - e;
         float s = this.gap.f() + this.size.f() + e;
         if (this.shape.is(0) || this.shape.is(3)) {
            d.line(x + g, y, x + s, y, w, c);
            d.line(x - g, y, x - s, y, w, c);
            d.line(x, y + g, x, y + s, w, c);
            if (this.shape.is(0)) {
               d.line(x, y - g, x, y - s, w, c);
            }
         }

         if (this.shape.is(1)) {
            d.arc(x, y, this.size.f(), 0.0F, 360.0F, w, c);
         }

         if (this.shape.is(2) || this.dot.value) {
            d.circle(x, y, (this.shape.is(2) ? this.size.f() / 2.0F : this.width.f() * 0.8F) + e, c);
         }
      }
   }

   public static class DamageNumbers extends Module {
      private final List<Render.DamageNumbers.Hit> hits = new ArrayList<>();
      private final Setting.Num life = this.num("Anzeigen für", 1.2, 0.3, 5.0, 0.1, "Sekunden");
      private final Setting.Num size = this.num("Schriftgröße", 100.0, 50.0, 250.0, 5.0, "%");
      private final Setting.Num range = this.num("Reichweite", 32.0, 4.0, 128.0, 4.0, "Blöcke");
      private final Setting.Bool apple = this.bool("Goldäpfel", true)
         .tip("Isst jemand einen Goldapfel, steht gelb daneben, wie viel Leben er bringt: 8 (gelbe Herzen und Regeneration), beim verzauberten 32");
      private final Setting.Bool self = this.bool("Auch mich selbst", false);
      private final Setting.Color color = this.color("Farbe", -927325);
      private final Setting.Color crit = this.color("Farbe bei viel Schaden", -892868);

      public DamageNumbers() {
         super("Schadens-Zahlen", Category.RENDER, false, "Zeigt neben dem Gegner, wie viel Schaden er bekommt. Ausgerechnet aus Waffe, Explosion, Rüstung und Verzauberungen. Lässt es sich nicht sicher ausrechnen, steht nichts da.");
         this.words = "Damage Indicator Schaden Anzeige Hit";
      }

      @Override
      public void onDisable() {
         this.hits.clear();
      }

      private boolean wanted(Entity e) {
         return (e != mc.player || this.self.value) && e.distanceTo(mc.player) <= this.range.get();
      }

      /** Kommt aus util/Hits: ausgerechneter Schaden. */
      public static void hurt(LivingEntity e, float amount) {
         DamageNumbers m = Modules.get(DamageNumbers.class);
         if (m != null && m.active() && m.wanted(e)) {
            m.hits.add(new Render.DamageNumbers.Hit(e, e.position(), amount, System.currentTimeMillis(), false));
         }
      }

      /** Goldapfel aufgegessen. */
      public static void healed(LivingEntity e, float amount) {
         DamageNumbers m = Modules.get(DamageNumbers.class);
         if (m != null && m.apple.value && m.active() && m.wanted(e)) {
            m.hits.add(new Render.DamageNumbers.Hit(e, e.position(), -amount, System.currentTimeMillis(), true));
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         long now = System.currentTimeMillis();
         this.hits.removeIf(hx -> now - hx.time > this.life.get() * 1000.0);
         Vec3 cam = mc.player.getEyePosition();

         for (int i = 0; i < this.hits.size(); i++) {
            Render.DamageNumbers.Hit h = this.hits.get(i);
            float t = (float)((now - h.time) / (this.life.get() * 1000.0));
            float k = this.size.f() / 100.0F * (1.0F + 0.4F * Math.max(0.0F, 1.0F - t * 6.0F));
            Vec3 at = h.e.isRemoved() ? h.pos : h.e.getPosition(d.partial);
            // rechts neben ihm, von mir aus gesehen
            Vec3 to = at.subtract(cam).multiply(1.0, 0.0, 1.0);
            Vec3 side = to.lengthSqr() < 1.0E-4 ? Vec3.ZERO : new Vec3(-to.z, 0.0, to.x).normalize().scale(h.e.getBbWidth() * 0.5 + 0.35);
            int newer = 0;

            for (int j = i + 1; j < this.hits.size(); j++) {
               newer += this.hits.get(j).e == h.e ? 1 : 0;
            }

            float[] s = d.project(at.add(side).add(0.0, h.e.getBbHeight() * 0.7 + t * 0.35, 0.0));
            if (s != null) {
               int c = h.gold ? -10948 : h.amount < 0.0F ? -6501489 : Draw.mix(this.color.get(), this.crit.get(), Math.min(1.0F, h.amount / 12.0F));
               float y = s[1] - newer * 13.0F * this.size.f() / 100.0F;
               d.zoom(s[0], y, k);
               d.shadow(
                  (h.amount < 0.0F ? "+" : "-") + (h.gold ? String.valueOf(Math.round(-h.amount)) : Lang.num(Math.abs(h.amount), 1)),
                  s[0],
                  y,
                  Draw.Font.NAME,
                  Draw.fade(c | 0xFF000000, Math.min(1.0F, (1.0F - t) * 2.5F)),
                  0.0F
               );
               d.unzoom(k);
            }
         }
      }

      private record Hit(Entity e, Vec3 pos, float amount, long time, boolean gold) {
      }
   }

   public static class Esp extends Module {
      private final Setting.Mode mode = this.mode("Art", 0, "Nur Ecken", "2D-Box", "3D-Box", "Leuchtender Umriss", "Keine Box", "Skelett", "Körper");
      private final Setting.Mode health;
      private final Setting.Mode names;
      private final Setting.Num width;
      private final Setting.Num fill;
      private final Setting.Num corner = this.num("Länge der Ecken", 28.0, 5.0, 50.0, 1.0, "%").when(() -> this.mode.is(0));
      private final Setting.Num textSize;
      private final Setting.Bool dark;
      private final Setting.Bool dist;
      private final Setting.Bool item;
      private final Setting.Bool armor;
      private final Setting.Bool look3d;
      private final Setting.Bool skeleton;
      private final Setting.Bool hp;
      private final Setting.Color bone;
      public final Render.Look look;

      public Esp() {
         super("ESP", Category.RENDER, false, "Zeigt Spieler, Mobs und Items durch Wände.");
         this.width = this.num("Linienbreite", 1.2, 0.5, 5.0, 0.1, "").when(() -> this.mode.value < 3 || this.mode.value > 4);
         this.fill = this.num("Füllung", 8.0, 0.0, 100.0, 1.0, "%").when(() -> this.mode.value < 3 || this.mode.is(6));
         this.dark = this.bool("Dunkler Rand", true).when(() -> this.mode.value < 2);
         this.skeleton = this.bool("Skelett von Spielern", false);
         this.bone = this.color("Farbe Skelett", -3114).when(() -> this.skeleton.value);
         this.look3d = this.bool("Blickrichtung", false);
         this.header("Beschriftung");
         this.health = this.mode("Balken für Leben", 0, "Aus", "Links", "Unten");
         this.hp = this.bool("Leben als Zahl", false);
         this.names = this.mode("Name", 0, "Aus", "Nur Spieler", "Alle");
         this.dist = this.bool("Entfernung", false);
         this.item = this.bool("Item in der Hand", false);
         this.armor = this.bool("Rüstung als Bilder", false);
         this.textSize = this.num("Schriftgröße", 100.0, 60.0, 200.0, 5.0, "%");
         this.look = new Render.Look(this, true);
      }

      public boolean glows(Entity e) {
         return this.active() && this.mode.is(3) && mc.player != null && this.look.color(e, mc) != 0;
      }

      public int glowColor(Entity e) {
         return this.look.color(e, mc) & 16777215;
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Entity e : mc.level.entitiesForRendering()) {
            int c = this.look.color(e, mc);
            if (c != 0) {
               AABB b = Render.lerped(e, d.partial).inflate(0.05);
               int f = Draw.fade(c | 0xFF000000, this.fill.f() / 100.0F);
               if (this.mode.is(2)) {
                  d.box3d(b, this.width.f(), c, f);
               }

               if (e instanceof LivingEntity le) {
                  if (this.mode.is(5)) {
                     Bones.skeleton(d, le, this.width.f(), c | 0xFF000000);
                  } else if (this.mode.is(6)) {
                     Bones.body(d, le, this.width.f(), c | 0xFF000000, f);
                  }

                  if (this.skeleton.value && !this.mode.is(5) && e instanceof Player) {
                     Bones.skeleton(d, le, this.width.f(), this.bone.get());
                  }
               }

               if (this.look3d.value && e instanceof LivingEntity) {
                  Vec3 eye = e.getEyePosition(d.partial);
                  d.line3d(eye, eye.add(e.getViewVector(d.partial).scale(1.5)), this.width.f(), -3114);
               }

               float[] r = d.rect2d(b);
               if (r != null) {
                  float x = r[0];
                  float y = r[1];
                  float w = r[2] - x;
                  float h = r[3] - y;
                  float t = this.width.f();
                  if (this.mode.value < 2) {
                     if (this.fill.get() > 0.0) {
                        d.rect(x, y, w, h, f);
                     }

                     float l = this.mode.is(1) ? 1.0F : this.corner.f() / 100.0F;
                     if (this.dark.value) {
                        frame(d, x, y, w, h, t + 1.4F, l, -1609430524);
                     }

                     frame(d, x, y, w, h, t, l, c);
                  }

                  float s = this.textSize.f() / 100.0F;
                  if (e instanceof LivingEntity le && h > 6.0F && !this.health.is(0)) {
                     float v = Math.max(0.0F, Math.min(1.0F, methclient.util.Life.red(le) / le.getMaxHealth()));
                     float bw = Math.max(1.2F, Math.min(2.6F, h * 0.04F));
                     if (this.health.is(1)) {
                        d.rect(x - bw - 3.0F, y - 0.5F, bw + 1.0F, h + 1.0F, -1609430524);
                        d.rect(x - bw - 2.5F, y + h * (1.0F - v), bw, h * v, Render.healthColor(v));
                     } else {
                        d.rect(x - 0.5F, y + h + 2.0F, w + 1.0F, bw + 1.0F, -1609430524);
                        d.rect(x, y + h + 2.5F, w * v, bw, Render.healthColor(v));
                     }
                  }

                  float cx = x + w / 2.0F;
                  float ty = y - 6.0F * s;
                  float by = y + h + (this.health.is(2) ? 12 : 7) * s;
                  if (this.names.is(2) || this.names.is(1) && e instanceof Player) {
                     label(
                        d,
                        e instanceof ItemEntity i
                           ? i.getItem().getHoverName().getString() + (i.getItem().getCount() > 1 ? " x" + i.getItem().getCount() : "")
                           : e.getName().getString(),
                        cx,
                        ty,
                        s,
                        c | 0xFF000000
                     );
                  }

                  if (this.armor.value && e instanceof LivingEntity le) {
                     float iy = ty - (this.names.is(0) ? 8 : 18) * s;
                     float ix = cx - 26.0F * s;

                     for (EquipmentSlot sl : Hud.ARMOR) {
                        d.item(le.getItemBySlot(sl), ix, iy, 12.0F * s);
                        ix += 13.0F * s;
                     }
                  }

                  if (this.hp.value && e instanceof LivingEntity le) {
                     label(d, Lang.num(Dmg.health(le), 1), cx, by, s, Render.healthColor(Math.min(1.0F, methclient.util.Life.red(le) / le.getMaxHealth())));
                     by += 9.0F * s;
                  }

                  if (this.item.value && e instanceof LivingEntity le && !le.getMainHandItem().isEmpty()) {
                     label(d, le.getMainHandItem().getHoverName().getString(), cx, by, s, Theme.tone(-528675));
                     by += 9.0F * s;
                  }

                  if (this.dist.value) {
                     label(d, Math.round(mc.player.distanceTo(e)) + " m", cx, by, s, Theme.tone(-2569556));
                  }
               }
            }
         }
      }

      private static void label(Draw d, String t, float x, float y, float s, int c) {
         if (s != 1.0F) {
            d.zoom(x, y, s);
         }

         d.shadow(t, x, y, Draw.Font.SMALL, c, 0.5F);
         if (s != 1.0F) {
            d.unzoom(s);
         }
      }

      static void frame(Draw d, float x, float y, float w, float h, float t, float l, int c) {
         float a = Math.min(w * l, 60.0F);
         float b = Math.min(h * l, 60.0F);
         if (l >= 1.0F) {
            a = w;
            b = h;
         }

         for (int i = 0; i < 2; i++) {
            float yy = i == 0 ? y : y + h;
            float xx = i == 0 ? x : x + w;
            d.line(x, yy, x + a, yy, t, c);
            d.line(xx, y, xx, y + b, t, c);
            if (l < 1.0F) {
               d.line(x + w - a, yy, x + w, yy, t, c);
               d.line(xx, y + h - b, xx, y + h, t, c);
            }
         }
      }
   }

   public static class Fullbright extends Module {
      private final Setting.Mode mode = this.mode("Art", 0, "Helligkeit", "Nachtsicht-Effekt");
      private final Setting.Color light = this.color("Lichtfarbe", -1).when(() -> this.mode.is(0));

      public Fullbright() {
         super("Fullbright", Category.RENDER, false, "Alles ist hell, auch nachts und in Höhlen.");
      }

      public static int light() {
         Render.Fullbright f = Modules.get(Render.Fullbright.class);
         Render.XRay x = Modules.get(Render.XRay.class);
         if (f != null && f.active() && f.mode.is(0)) {
            return f.light.get() | 0xFF000000;
         } else {
            return x != null && x.active() && x.bright() ? -1 : 0;
         }
      }

      @Override
      public void onTick() {
         if (!this.mode.is(0)) {
            MobEffectInstance e = mc.player.getEffect(MobEffects.NIGHT_VISION);
            if (e == null || e.getDuration() < 500 && !e.isInfiniteDuration()) {
               mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1000, 0, true, false, false));
            }
         }
      }

      @Override
      public void onDisable() {
         if (this.mode.is(1)) {
            mc.player.removeEffect(MobEffects.NIGHT_VISION);
         }
      }
   }

   public static class Incoming extends Module {
      private final Setting.Num width;
      private final Setting.Num range;
      private final Setting.Bool pearls = this.bool("Enderperlen", true);
      private final Setting.Bool arrows = this.bool("Pfeile und Dreizacke", true);
      private final Setting.Bool potions = this.bool("Tränke, XP-Flaschen, Schneebälle", false);
      private final Setting.Bool own = this.bool("Auch meine eigenen", true);
      private final Setting.Bool danger = this.bool("Rot, wenn es mich trifft", true);
      private final Setting.Color color;
      private final Setting.Color bad;

      public Incoming() {
         super("Geschoss-Vorhersage", Category.RENDER, false, "Zeigt, wo fliegende Perlen, Pfeile und Tränke von allen landen werden.");
         this.range = this.num("Reichweite", 96.0, 8.0, 256.0, 8.0, "Blöcke");
         this.width = this.num("Linienbreite", 1.4, 0.5, 5.0, 0.1, "");
         this.color = this.color("Farbe", -10499656);
         this.bad = this.color("Farbe bei Gefahr", -892868).when(() -> this.danger.value);
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof Projectile pr && !(e.distanceTo(mc.player) > this.range.get()) && !(pr.getDeltaMovement().lengthSqr() < 0.01)) {
               boolean arrow = e instanceof AbstractArrow;
               boolean pearl = e instanceof ThrownEnderpearl;
               if ((arrow ? this.arrows.value : (pearl ? this.pearls.value : this.potions.value && e instanceof ThrowableItemProjectile))
                  && (this.own.value || pr.getOwner() != mc.player)) {
                  double g = arrow ? 0.05 : (!pearl && e instanceof AbstractThrownPotion ? 0.05 : 0.03);
                  Ballistics.Flight f = Ballistics.fly(e.getPosition(d.partial), e.getDeltaMovement(), g, 0.99, !arrow, pr.getOwner() == null ? pr : pr.getOwner(), 160);
                  int c = this.danger.value && f.hit() == mc.player ? this.bad.get() : this.color.get();

                  for (int k = 1; k < f.points().size(); k++) {
                     d.line3d(f.points().get(k - 1), f.points().get(k), this.width.f(), Draw.fade(c, 0.85F));
                  }

                  if (f.landed()) {
                     Render.Trajectories.mark(d, f, this.width.f(), c, pearl);
                  }
               }
            }
         }
      }
   }

   public static class LightOverlay extends Module {
      private final Setting.Num radius;
      private final Setting.Num height;
      private final Setting.Color bad;
      private final Setting.Color maybe;
      private final Setting.Bool sky;
      private List<long[]> found = new ArrayList<>(), next = new ArrayList<>();
      private final Sweep sweep = new Sweep();

      public LightOverlay() {
         super("Licht-Anzeige", Category.RENDER, true, "Markiert Stellen, an denen Monster spawnen können.");
         this.radius = this.num("Umkreis", 14.0, 4.0, 40.0, 1.0, "Blöcke");
         this.height = this.num("Höhe", 5.0, 1.0, 20.0, 1.0, "Blöcke");
         this.bad = this.color("Farbe: immer", -892868);
         this.sky = this.bool("Auch Stellen, die nur nachts dunkel sind", true);
         this.maybe = this.color("Farbe: nur nachts", -998308).when(() -> this.sky.value);
      }

      @Override
      public void onTick() {
         if (this.sweep.step(mc.player.blockPosition(), this.radius.i(), this.height.i(), 10, this::look)) {
            List<long[]> old = this.found;
            this.found = this.next;
            this.next = old;
            old.clear();
         }
      }

      private void look(BlockPos p) {
         BlockState s = mc.level.getBlockState(p);
         if ((s.isAir() || s.getCollisionShape(mc.level, p).isEmpty() && s.getFluidState().isEmpty()) && this.next.size() <= 1500) {
            this.under.setWithOffset(p, Direction.DOWN);
            if (mc.level.getBlockState(this.under).isFaceSturdy(mc.level, this.under, Direction.UP) && mc.level.getBrightness(LightLayer.BLOCK, p) <= 0) {
               boolean night = mc.level.getBrightness(LightLayer.SKY, p) > 7;
               if (!night || this.sky.value) {
                  this.next.add(new long[]{p.asLong(), night ? 1L : 0L});
               }
            }
         }
      }

      private final BlockPos.MutableBlockPos under = new BlockPos.MutableBlockPos();

      @Override
      public void onDisable() {
         this.found.clear();
         this.next.clear();
         this.sweep.reset();
      }

      @Override
      public void onWorldDraw(Draw d) {
         int always = Draw.fade(this.bad.get(), 0.8F), night = Draw.fade(this.maybe.get(), 0.8F);

         for (long[] f : this.found) {
            int c = f[1] == 0L ? always : night;
            double x = BlockPos.getX(f[0]);
            double y = BlockPos.getY(f[0]) + 0.02;
            double z = BlockPos.getZ(f[0]);
            d.line3d(x + 0.2, y, z + 0.2, x + 0.8, y, z + 0.8, 1.1F, c);
            d.line3d(x + 0.8, y, z + 0.2, x + 0.2, y, z + 0.8, 1.1F, c);
         }
      }
   }

   public static class LogoutSpots extends Module {
      private final Map<UUID, Render.LogoutSpots.Spot> spots = new HashMap<>();
      private final Map<UUID, Render.LogoutSpots.Spot> last = new HashMap<>();
      private final Setting.Num minutes = this.num("Anzeigen für", 10.0, 1.0, 120.0, 1.0, "Minuten");
      private final Setting.Color color;
      private final Setting.Bool message = this.bool("Meldung", true);
      private final Setting.Bool items = this.bool("Leben beim Verlassen", true);
      private Object world;

      public LogoutSpots() {
         super("Logout-Orte", Category.RENDER, false, "Zeigt, wo andere Spieler den Server verlassen haben.");
         this.color = this.color("Farbe", -2512912);
      }

      @Override
      public void onDisable() {
         this.spots.clear();
         this.last.clear();
      }

      @Override
      public void onTick() {
         if (this.world != mc.level) {
            this.world = mc.level;
            this.spots.clear();
            this.last.clear();
         }

         long now = System.currentTimeMillis();

         for (Player p : mc.level.players()) {
            if (p != mc.player) {
               this.spots.remove(p.getUUID());
               this.last.put(p.getUUID(), new Render.LogoutSpots.Spot(p.getName().getString(), p.getBoundingBox(), Dmg.health(p), now));
            }
         }

         this.last.entrySet().removeIf(e -> {
            long gone = now - e.getValue().time;
            if (gone < 400L) {
               return false;
            }

            if (mc.getConnection().getPlayerInfo(e.getKey()) == null && gone < 3000L) {
               this.spots.put(e.getKey(), e.getValue());
               if (this.message.value) {
                  Notify.push(e.getValue().name, Lang.f("Hat sich ausgeloggt (%s Leben)", Lang.num(e.getValue().health, 0)), -2512912);
               }

               return true;
            } else {
               return gone > 3000L;
            }
         });
         this.spots.values().removeIf(s -> now - s.time > this.minutes.get() * 60000.0);
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Render.LogoutSpots.Spot s : this.spots.values()) {
            d.box3d(s.box, 1.3F, this.color.get(), Draw.fade(this.color.get(), 0.12F));
            float[] p = d.project(s.box.getCenter().add(0.0, 1.3, 0.0));
            if (p != null) {
               long sec = (System.currentTimeMillis() - s.time) / 1000L;
               d.shadow(s.name, p[0], p[1], Draw.Font.NAME, this.color.get() | 0xFF000000, 0.5F);
               d.shadow(
                  (this.items.value ? Lang.num(s.health, 0) + " " + Lang.t("Leben") + "   " : "") + (sec < 60L ? sec + " s" : sec / 60L + " min"),
                  p[0],
                  p[1] + 11.0F,
                  Draw.Font.SMALL,
                  Theme.muted(),
                  0.5F
               );
            }
         }
      }

      private record Spot(String name, AABB box, float health, long time) {
      }
   }

   public static final class Look {
      final Setting.Bool players;
      final Setting.Bool monsters;
      final Setting.Bool animals;
      final Setting.Bool others;
      final Setting.Bool items;
      final Setting.Bool crystals;
      final Setting.Bool projectiles;
      final Setting.Bool vehicles;
      final Setting.Bool self;
      final Setting.Bool invisible;
      final Setting.Color cp;
      final Setting.Color cf;
      final Setting.Color cm;
      final Setting.Color ca;
      final Setting.Color co;
      final Setting.Color ci;
      final Setting.Color cc;
      final Setting.Color cj;
      final Setting.Color cv;
      final Setting.Color near;
      final Setting.Listing only;
      final Setting.Listing itemList;
      final Setting.Num range;
      final Setting.Num min;
      final Setting.Mode tint;

      Look(Module m, boolean mobs) {
         m.settings.add(new Setting.Header("Was anzeigen"));
         this.players = b(m, "Spieler", true);
         this.cp = c(m, "Farbe Spieler", -892868, this.players);
         this.cf = c(m, "Farbe Freunde", -6501489, this.players);
         this.monsters = b(m, "Monster", mobs);
         this.cm = c(m, "Farbe Monster", -1458590, this.monsters);
         this.animals = b(m, "Tiere", false);
         this.ca = c(m, "Farbe Tiere", -7352152, this.animals);
         this.others = b(m, "Andere (Dorfbewohner, Golems …)", false);
         this.co = c(m, "Farbe Andere", -8407351, this.others);
         this.items = b(m, "Items am Boden", false);
         this.ci = c(m, "Farbe Items", -6232, this.items);
         this.itemList = new Setting.Listing("Nur diese Items (leer = alle)", Setting.Kind.ITEM).when(() -> this.items.value);
         m.settings.add(this.itemList);
         this.crystals = b(m, "Crystals", false);
         this.cc = c(m, "Farbe Crystals", -2512912, this.crystals);
         this.projectiles = b(m, "Pfeile, Perlen und andere Geschosse", false);
         this.cj = c(m, "Farbe Geschosse", -9824, this.projectiles);
         this.vehicles = b(m, "Boote und Loren", false);
         this.cv = c(m, "Farbe Boote und Loren", -3563414, this.vehicles);
         this.only = new Setting.Listing("Nur diese Mobs (leer = alle)", Setting.Kind.ENTITY);
         m.settings.add(this.only);
         m.settings.add(new Setting.Header("Grenzen").closed());
         this.range = new Setting.Num("Reichweite", 128.0, 8.0, 512.0, 8.0, "Blöcke");
         m.settings.add(this.range);
         this.min = new Setting.Num("Erst ab Abstand", 0.0, 0.0, 64.0, 1.0, "Blöcke").zero("Immer");
         m.settings.add(this.min);
         this.invisible = b(m, "Auch Unsichtbare", true);
         this.self = b(m, "Mich selbst (3. Person)", false);
         this.tint = new Setting.Mode("Farbe", 0, "Nach Art", "Nach Leben", "Nach Entfernung", "Team-Farbe");
         m.settings.add(this.tint);
         this.near = new Setting.Color("Farbe ganz nah", -1552326).when(() -> this.tint.is(2));
         m.settings.add(this.near);
      }

      private static Setting.Bool b(Module m, String n, boolean v) {
         Setting.Bool s = new Setting.Bool(n, v);
         m.settings.add(s);
         return s;
      }

      private static Setting.Color c(Module m, String n, int v, Setting.Bool on) {
         Setting.Color s = new Setting.Color(n, v).when(() -> on.value);
         m.settings.add(s);
         return s;
      }

      int color(Entity e, Minecraft mc) {
         int c = this.base(e, mc);
         if (c == 0 || this.tint.is(0)) {
            return c;
         } else if (this.tint.is(3)) {
            int t = e.getTeamColor();
            return t == 16777215 ? c : c & 0xFF000000 | t;
         } else if (this.tint.is(1)) {
            return e instanceof LivingEntity l
               ? c & 0xFF000000 | Render.healthColor(Math.max(0.0F, Math.min(1.0F, methclient.util.Life.red(l) / l.getMaxHealth()))) & 16777215
               : c;
         } else {
            return Draw.mix(c & 0xFF000000 | this.near.get() & 16777215, c, Math.min(1.0F, mc.player.distanceTo(e) / 32.0F));
         }
      }

      private int base(Entity e, Minecraft mc) {
         float dist = mc.player.distanceTo(e);
         if ((e != mc.player || this.self.value && !mc.options.getCameraType().isFirstPerson())
            && e.isAlive()
            && !(dist > this.range.get())
            && (e == mc.player || this.min.off() || !(dist < this.min.get()))
            && (this.invisible.value || !e.isInvisible())) {
            if (e instanceof ItemEntity i) {
               return !this.items.value || !this.itemList.ids.isEmpty() && !this.itemList.has(i.getItem().getItem()) ? 0 : this.ci.get();
            } else {
               if (e instanceof EndCrystal) {
                  return this.crystals.value ? this.cc.get() : 0;
               }

               if (e instanceof Projectile) {
                  return this.projectiles.value ? this.cj.get() : 0;
               }

               if (e instanceof VehicleEntity) {
                  return this.vehicles.value ? this.cv.get() : 0;
               }

               Targets.Type t = Targets.type(e);
               if (t == Targets.Type.PLAYER) {
                  return this.players.value ? (Targets.friend(e) ? this.cf.get() : this.cp.get()) : 0;
               }

               if (!this.only.ids.isEmpty() && !this.only.has(e.getType())) {
                  return 0;
               }

               return switch (t) {
                  case MONSTER -> this.monsters.value ? this.cm.get() : 0;
                  case ANIMAL -> this.animals.value ? this.ca.get() : 0;
                  case OTHER -> this.others.value ? this.co.get() : 0;
                  default -> 0;
               };
            }
         } else {
            return 0;
         }
      }
   }

   public static class Nametags extends Module {
      private final Setting.Bool mobs;
      private final Setting.Bool health = this.bool("Leben", true);
      private final Setting.Bool ping;
      private final Setting.Bool dist;
      private final Setting.Bool armor;
      private final Setting.Bool totems;
      private final Setting.Bool self;
      private final Setting.Bool bar = this.bool("Lebensbalken", true);
      private final Setting.Bool mode;
      private final Setting.Bool enchants;
      private final Setting.Bool hideVanilla;
      private final Setting.Bool team;
      private final Setting.Key markKey;
      private final Setting.Listing marked;
      private final Setting.Color markColor;
      private boolean was;
      private final Setting.Num range;
      private final Setting.Num opacity;
      private final Setting.Num size;
      private final Setting.Num grow;
      private final Setting.Num height;
      private static final String[] MODES = new String[]{"Überleben", "Kreativ", "Abenteuer", "Zuschauer"};

      public Nametags() {
         super("Nametags", Category.RENDER, false, "Bessere Namensschilder mit Leben, Ping und Ausrüstung. Immer zu sehen, auch durch Wände und bei Unsichtbaren.");
         this.defaultOn();
         this.ping = this.bool("Ping", true);
         this.mode = this.bool("Spielmodus", false);
         this.dist = this.bool("Entfernung", true);
         this.totems = this.bool("Verbrauchte Totems", true);
         this.armor = this.bool("Rüstung und Items", true);
         this.enchants = this.bool("Schutz-Stufen auf der Rüstung", false).when(() -> this.armor.value);
         this.team = this.bool("Team-Farbe im Namen", false);
         this.header("Wer");
         this.mobs = this.bool("Auch Mobs mit Namen", false);
         this.self = this.bool("Mich selbst (3. Person)", false);
         this.range = this.num("Reichweite", 128.0, 8.0, 512.0, 8.0, "Blöcke");
         this.hideVanilla = this.bool("Normale Schilder dafür ausblenden", true);
         this.header("Markieren");
         this.markKey = this.bind("Spieler markieren", 77).tip("Schau zu einem Spieler und drück die Taste, auch durch Wände. Noch einmal nimmt die Markierung weg");
         this.marked = this.list("Markierte Spieler", Setting.Kind.TEXT);
         this.markColor = this.color("Farbe der Markierung", -47032);
         this.header("Aussehen");
         this.size = this.num("Größe", 100.0, 40.0, 250.0, 5.0, "%");
         this.grow = this.num("Kleiner mit Abstand", 30.0, 0.0, 100.0, 5.0, "%");
         this.height = this.num("Höhe über dem Kopf", 0.45, 0.0, 1.5, 0.05, "Blöcke");
         this.opacity = this.num("Hintergrund", 80.0, 0.0, 100.0, 5.0, "%");
      }

      private boolean wants(Entity e) {
         return mc.player != null
               && (e != mc.player || this.self.value && !mc.options.getCameraType().isFirstPerson())
               && !(mc.player.distanceTo(e) > this.range.get())
            ? e instanceof Player || this.mobs.value && e instanceof LivingEntity && e.hasCustomName()
            : false;
      }

      public boolean shows(Entity e) {
         return this.active() && this.hideVanilla.value && this.wants(e);
      }

      @Override
      public void onWorldDraw(Draw d) {
         List<Entity> l = new ArrayList<>();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e.isAlive() && this.wants(e)) {
               l.add(e);
            }
         }

         // Markierte ganz oben
         l.sort((a, b) -> this.mark(a) != this.mark(b) ? (this.mark(a) ? 1 : -1) : Float.compare(mc.player.distanceTo(b), mc.player.distanceTo(a)));

         for (Entity e : l) {
            this.tag(d, (LivingEntity)e);
         }
      }

      private boolean mark(Entity e) {
         return e instanceof Player p && this.marked.has(p.getGameProfile().name().toLowerCase(Locale.ROOT));
      }

      @Override
      public void onTick() {
         boolean k = this.markKey.down();
         if (k && !this.was) {
            Player best = null;
            double angle = 8.0;

            for (Entity e : mc.level.entitiesForRendering()) {
               if (e instanceof Player p && p != mc.player && p.isAlive()) {
                  double a = Math.min(Rot.angleTo(p.getBoundingBox().getCenter()), Rot.angleTo(p.getEyePosition().add(0.0, 0.7, 0.0)));
                  if (a < angle) {
                     angle = a;
                     best = p;
                  }
               }
            }

            if (best == null) {
               Notify.warn(this.name, "Schau zu einem Spieler, um ihn zu markieren");
            } else {
               String n = best.getGameProfile().name();
               this.marked.toggle(n.toLowerCase(Locale.ROOT));
               if (this.mark(best)) {
                  Notify.good(n, "Ist jetzt markiert");
               } else {
                  Notify.warn(n, "Nicht mehr markiert");
               }
            }
         }

         this.was = k;
      }

      private void tag(Draw d, LivingEntity e) {
         boolean mark = this.mark(e);
         float[] s = d.project(e.getPosition(d.partial).add(0.0, e.getBbHeight() + this.height.get(), 0.0));
         if (s != null && !(s[0] < -100.0F) && !(s[1] < -50.0F) && !(s[0] > d.w + 100.0F) && !(s[1] > d.h + 50.0F)) {
            Draw.Font f = Draw.Font.BODY;
            List<String> t = new ArrayList<>();
            List<Integer> c = new ArrayList<>();
            int tc = e.getTeamColor();
            t.add(e.getName().getString());
            c.add(mark ? -1 : Targets.friend(e) ? -6501489 : (this.team.value && tc != 16777215 ? 0xFF000000 | tc : Theme.head()));
            PlayerInfo p = e instanceof Player && mc.getConnection() != null ? mc.getConnection().getPlayerInfo(e.getUUID()) : null;
            if (this.health.value) {
               t.add(Lang.num(Dmg.health(e), 1));
               c.add(Render.healthColor(Math.min(1.0F, methclient.util.Life.red(e) / e.getMaxHealth())));
            }

            if (this.mode.value && p != null && p.getGameMode() != null) {
               t.add(Lang.t(MODES[p.getGameMode().getId() & 3]));
               c.add(Theme.second());
            }

            if (this.ping.value && p != null) {
               t.add(p.getLatency() + "ms");
               c.add(Theme.muted());
            }

            if (this.dist.value && e != mc.player) {
               t.add(Math.round(mc.player.distanceTo(e)) + "m");
               c.add(Theme.muted());
            }

            int pops = this.totems.value ? methclient.util.Tally.of(e).total : 0;
            if (pops > 0) {
               t.add("-" + pops);
               c.add(-998308);
            }

            float k = this.size.f() / 100.0F * (1.0F - this.grow.f() / 100.0F * Math.min(1.0F, mc.player.distanceTo(e) / 48.0F));
            float w = 0.0F;
            if (k != 1.0F) {
               d.zoom(s[0], s[1], k);
            }

            for (String x : t) {
               w += d.width(x, f) + 6.0F;
            }

            w += 8.0F;
            float x = s[0] - w / 2.0F;
            float y = s[1] - 17.0F;
            if (mark) {
               int m = this.markColor.get();
               d.glow(x, y, w, 17.0F, 3.5F, 9.0F, Draw.fade(m, 0.7F));
               d.round(x, y, w, 17.0F, 3.5F, Draw.fade(Draw.mix(m, 0xFF000000, 0.45F), 0.95F));
               d.border(x + 0.5F, y + 0.5F, w - 1.0F, 16.0F, 3.5F, 1.4F, m);
            } else if (this.opacity.get() > 0.0) {
               d.round(x, y, w, 17.0F, 3.5F, Draw.fade(Theme.deep(), this.opacity.f() / 100.0F));
               d.border(x + 0.5F, y + 0.5F, w - 1.0F, 16.0F, 3.5F, 0.7F, Draw.fade(Targets.friend(e) ? -6501489 : Theme.on(), 0.6F * this.opacity.f() / 100.0F));
            }

            float hp = Math.max(0.0F, Math.min(1.0F, methclient.util.Life.red(e) / e.getMaxHealth()));
            float cx = x + 7.0F;
            if (this.bar.value) {
               d.rect(x + 5.0F, y + 14.0F, (w - 10.0F) * hp, 1.1F, Render.healthColor(hp));
            }

            for (int i = 0; i < t.size(); i++) {
               d.text(t.get(i), cx, y + (this.bar.value ? 7.6F : 8.5F), f, c.get(i));
               cx += d.width(t.get(i), f) + 6.0F;
            }

            if (this.armor.value) {
               List<ItemStack> items = new ArrayList<>();

               for (EquipmentSlot sl : new EquipmentSlot[]{
                  EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND
               }) {
                  ItemStack st = e.getItemBySlot(sl);
                  if (!st.isEmpty()) {
                     items.add(st);
                  }
               }

               float ix = s[0] - items.size() * 8;

               for (ItemStack st : items) {
                  d.item(st, ix, y - 17.0F, 14.0F, st.getCount() > 1);
                  if (st.isDamaged()) {
                     float du = (float)Inv.durability(st);
                     d.rect(ix + 1.0F, y - 2.4F, 12.0F, 1.2F, -1609430524);
                     d.rect(ix + 1.0F, y - 2.4F, 12.0F * du, 1.2F, Render.healthColor(du));
                  }

                  if (this.enchants.value) {
                     int a = Inv.enchant(st, Enchantments.PROTECTION);
                     int b = Inv.enchant(st, Enchantments.BLAST_PROTECTION);
                     if (a + b > 0) {
                        d.shadow(b > 0 ? "E" + b : "S" + a, ix + 7.0F, y - 21.0F, Draw.Font.SMALL, b > 0 ? -685462 : Theme.second(), 0.5F);
                     }
                  }

                  ix += 16.0F;
               }
            }

            if (k != 1.0F) {
               d.unzoom(k);
            }
         }
      }
   }

   public static class NoRender extends Module {
      public final Setting.Bool fire;
      public final Setting.Bool hurt;
      public final Setting.Bool totem;
      public final Setting.Bool wall;
      public final Setting.Bool water;
      public final Setting.Bool tags;
      public final Setting.Bool pumpkin;
      public final Setting.Bool snow;
      public final Setting.Bool portal;
      public final Setting.Bool vignette;
      public final Setting.Bool bossbar;
      public final Setting.Bool scoreboard;
      public final Setting.Bool effects;
      public final Setting.Bool fog;
      public final Setting.Bool particles;
      public final Setting.Bool explosions;
      public final Setting.Bool items;
      public final Setting.Bool stands;
      public final Setting.Bool frames;
      public final Setting.Bool falling;
      public final Setting.Bool bob;
      private final Setting.Bool blind;

      public NoRender() {
         super("No Render", Category.RENDER, false, "Blendet störende Effekte aus.");
         this.header("Im Bild");
         this.fire = this.bool("Feuer", true);
         this.hurt = this.bool("Wackeln bei Schaden", true);
         this.bob = this.bool("Wackeln beim Laufen", false);
         this.totem = this.bool("Totem-Animation", false);
         this.wall = this.bool("Block vor den Augen", true);
         this.water = this.bool("Wasser-Überlagerung", true);
         this.pumpkin = this.bool("Kürbis-Maske", true);
         this.snow = this.bool("Pulverschnee-Rand", true);
         this.portal = this.bool("Portal-Wirbel", true);
         this.vignette = this.bool("Dunkler Bildrand", true);
         this.blind = this.bool("Blindheit, Dunkelheit, Übelkeit", true);
         this.header("Anzeigen");
         this.bossbar = this.bool("Boss-Leiste", false);
         this.scoreboard = this.bool("Punkte-Tafel rechts", false);
         this.effects = this.bool("Effekt-Symbole oben rechts", false);
         this.tags = this.bool("Normale Namensschilder", false);
         this.header("In der Welt");
         this.fog = this.bool("Nebel", false);
         this.particles = this.bool("Alle Partikel", false);
         this.explosions = this.bool("Explosions-Partikel", false);
         this.items = this.bool("Items am Boden", false);
         this.stands = this.bool("Rüstungsständer", false);
         this.frames = this.bool("Bilder und Rahmen", false);
         this.falling = this.bool("Fallende Blöcke", false);
      }

      public static boolean on(Function<Render.NoRender, Setting.Bool> f) {
         Render.NoRender n = Modules.get(Render.NoRender.class);
         return n != null && n.active() && f.apply(n).value;
      }

      public boolean hides(Entity e) {
         return this.active()
            && (
               this.items.value && e instanceof ItemEntity
                  || this.stands.value && e instanceof ArmorStand
                  || this.frames.value && e instanceof HangingEntity
                  || this.falling.value && e instanceof FallingBlockEntity
            );
      }

      @Override
      public void onTick() {
         if (this.blind.value) {
            mc.player.removeEffect(MobEffects.BLINDNESS);
            mc.player.removeEffect(MobEffects.DARKNESS);
            mc.player.removeEffect(MobEffects.NAUSEA);
         }
      }
   }

   public static class HideMobs extends Module {
      private final Setting.Listing types = this.list("Welche Mobs ausblenden (leer = keine)", Setting.Kind.ENTITY);
      private final Setting.Bool aggro = this.bool("Zeigen, wenn sie dich angreifen", true)
         .tip("Sobald ein Mob dich als Ziel hat, wird er sichtbar");
      private final Setting.Bool baby = this.bool("Auch Jungtiere", true);
      private final Setting.Bool items = this.bool("Auch ihre Drops und Erfahrung", false)
         .tip("Items am Boden und Erfahrungskugeln von diesen Mobs ausblenden");
      private final Setting.Key reveal = this.bind("Taste zum kurz Zeigen", 0);

      public HideMobs() {
         super(
            "Mobs ausblenden",
            Category.RENDER,
            false,
            "Blendet ausgewählte Mobs aus dem Bild aus. Sie laufen ganz normal weiter, nur siehst du sie nicht \u2013 im Einzelspieler arbeiten Farmen also weiter. Sichtbar werden sie, wenn sie dich angreifen oder du die Taste drückst."
         );
         this.words = "No Entity Hide Mobs Farm Unsichtbar Verstecken";
      }

      @Override
      public String info() {
         return this.reveal.down() ? Lang.t("zeigt") : "";
      }

      /** Soll dieses Wesen gerade unsichtbar sein? */
      public boolean hides(Entity e) {
         if (!this.active() || e == mc.player || this.reveal.down() || this.types.ids.isEmpty()) {
            return false;
         }

         if (this.types.has(e.getType())) {
            if (this.aggro.value && e instanceof Mob m && m.getTarget() == mc.player) {
               return false;
            }

            if (!this.baby.value && e instanceof LivingEntity l && l.isBaby()) {
               return false;
            }

            return true;
         }

         // Drops und Erfahrung gehören keinem Typ aus der Liste an, darum nur grob am Ausschalter
         return this.items.value && (e instanceof ItemEntity || e instanceof ExperienceOrb);
      }
   }

   /** Eine kleine Zeile über dem Kopf, lift Pixel über dem Scheitel. */
   static void above(Draw d, LivingEntity e, float lift, float k, List<String> t, List<Integer> c) {
      float[] s = d.project(e.getPosition(d.partial).add(0.0, e.getBbHeight() + 0.45, 0.0));
      if (s == null || s[0] < -100.0F || s[1] < -50.0F || s[0] > d.w + 100.0F || s[1] > d.h + 50.0F) {
         return;
      }

      k *= 1.0F - 0.3F * Math.min(1.0F, Minecraft.getInstance().player.distanceTo(e) / 48.0F);
      Draw.Font f = Draw.Font.BODY;
      float w = 8.0F;

      for (String x : t) {
         w += d.width(x, f) + 6.0F;
      }

      d.zoom(s[0], s[1], k);
      float x = s[0] - w / 2.0F;
      float y = s[1] - lift;
      d.round(x, y, w, 15.0F, 3.5F, Draw.fade(Theme.deep(), 0.8F));
      d.border(x + 0.5F, y + 0.5F, w - 1.0F, 14.0F, 3.5F, 0.7F, Draw.fade(Theme.on(), 0.5F));
      float cx = x + 7.0F;

      for (int i = 0; i < t.size(); i++) {
         d.text(t.get(i), cx, y + 7.6F, f, c.get(i));
         cx += d.width(t.get(i), f) + 6.0F;
      }

      d.unzoom(k);
   }

   /** Zählt über dem Kopf mit, was ein Spieler im Kampf abbekommt und wieder gutmacht. */
   public static class HealthIndicator extends Module {
      private final Setting.Bool life;
      private final Setting.Bool damage;
      private final Setting.Bool heal;
      private final Setting.Bool food;
      private final Setting.Bool pops;
      private final Setting.Num fresh;
      private final Setting.Num range;
      private final Setting.Num size;

      public HealthIndicator() {
         super("Health Indicator", Category.RENDER, false, "Zählt über Spielern mit: ausgerechneter Schaden, Heilung durch Goldäpfel, Essen und Totems.");
         this.words = "Lebensanzeige Leben Zähler Damage Counter Heal";
         this.life = this.bool("Leben laut Server", false).tip("Die Zahlen beim Mitzählen sind ausgerechnet. Dieses hier wird nur abgelesen, manche Server schicken es falsch");
         this.header("Mitzählen");
         this.damage = this.bool("Schaden", true);
         this.heal = this.bool("Heilung", true);
         this.food = this.bool("Gegessen", true);
         this.pops = this.bool("Totems", true);
         this.fresh = this.num("Neu anfangen nach", 30.0, 0.0, 300.0, 5.0, "Sekunden ohne Schaden").zero("Nie");
         this.header("Aussehen");
         this.range = this.num("Reichweite", 48.0, 4.0, 128.0, 4.0, "Blöcke");
         this.size = this.num("Größe", 100.0, 50.0, 250.0, 5.0, "%");
      }

      /** Die Zählung als Texte mit Farben, für diese Anzeige und die Ziel-Anzeige. */
      static void counts(LivingEntity e, boolean damage, boolean heal, boolean food, boolean pops, List<String> t, List<Integer> c) {
         Tally n = Tally.of(e);
         if (damage && n.damage >= 0.05F) {
            t.add("-" + Lang.num(n.damage, 1));
            c.add(-1027990);
         }

         if (heal && n.heal >= 0.05F) {
            t.add("+" + Lang.num(n.heal, 1));
            c.add(-6501489);
         }

         if (food && n.food > 0) {
            t.add(Lang.f("%sx gegessen", n.food));
            c.add(Theme.second());
         }

         if (pops && n.pops > 0) {
            t.add(Lang.f(n.pops == 1 ? "%s Totem" : "%s Totems", n.pops));
            c.add(-998308);
         }
      }

      @Override
      public void onTick() {
         Tally.fresh = this.fresh.i() * 20;
      }

      @Override
      public void onWorldDraw(Draw d) {
         Render.Nametags tags = Modules.get(Render.Nametags.class);
         Render.PopCounter pc = Modules.get(Render.PopCounter.class);

         for (Player p : mc.level.players()) {
            if (p == mc.player || !p.isAlive() || mc.player.distanceTo(p) > this.range.get()) {
               continue;
            }

            List<String> t = new ArrayList<>();
            List<Integer> c = new ArrayList<>();
            boolean tag = tags != null && tags.shows(p);
            if (this.life.value) {
               t.add(Lang.num(Dmg.health(p), 1));
               c.add(Render.healthColor(Math.min(1.0F, methclient.util.Life.red(p) / p.getMaxHealth())));
            }

            boolean twice = pc != null && pc.active() && pc.above.value;
            counts(p, this.damage.value, this.heal.value, this.food.value, this.pops.value && !twice, t, c);
            if (!t.isEmpty()) {
               float lift = (tag ? 58.0F : 24.0F) + (twice && methclient.util.Tally.of(p).total > 0 ? 17.0F : 0.0F);
               Render.above(d, p, lift, this.size.f() / 100.0F, t, c);
            }
         }
      }
   }

   public static class PopCounter extends Module {
      private final Setting.Bool self = this.bool("Auch meine", false);
      private final Setting.Bool above = this.bool("Über dem Kopf zeigen", true);
      private final Setting.Num size = this.num("Größe", 100.0, 50.0, 250.0, 5.0, "%").when(() -> this.above.value);
      public final Setting.Bool message = this.bool("Meldung bei jedem Totem", true);

      public PopCounter() {
         super("Pop Counter", Category.RENDER, false, "Zählt, wie viele Totems andere verbraucht haben, und zeigt es über ihrem Kopf.");
         this.words = "Totem Pops";
         this.defaultOn();
      }

      @Override
      public void onWorldDraw(Draw d) {
         if (!this.above.value) {
            return;
         }

         Render.Nametags tags = Modules.get(Render.Nametags.class);

         for (Player p : mc.level.players()) {
            int n = methclient.util.Tally.of(p).total;
            if (n > 0 && p.isAlive() && (p != mc.player || this.self.value && !mc.options.getCameraType().isFirstPerson())) {
               Render.above(d, p, tags != null && tags.shows(p) ? 58.0F : 24.0F, this.size.f() / 100.0F, List.of(Lang.f(n == 1 ? "%s Totem" : "%s Totems", n)), List.of(-998308));
            }
         }
      }

      @Override
      public void onTotemPop(LivingEntity e) {
         if (e instanceof Player && (e != mc.player || this.self.value)) {
            int n = methclient.util.Tally.of(e).total;
            if (this.message.value) Notify.warn(e.getName().getString(), Lang.f(n == 1 ? "%s Totem verbraucht" : "%s Totems verbraucht", n));
         }
      }

      @Override
      public void onTick() {
         for (Player p : mc.level.players()) {
            methclient.util.Tally t = methclient.util.Tally.of(p);
            if (t.fell > 0) {
               if (p != mc.player && this.message.value) {
                  Notify.good(p.getName().getString(), Lang.f(t.fell == 1 ? "Gestorben nach %s Totem" : "Gestorben nach %s Totems", t.fell));
               }

               t.fell = 0;
            }
         }
      }
   }

   /** Bei jedem Totem bleibt kurz eine Figur in der Haltung stehen, in der er war. */
   public static class PopGhost extends Module {
      private final Setting.Color color = this.color("Farbe", 0xE09A58FA);
      private final Setting.Num time = this.num("Bleibt sichtbar", 1.5, 0.3, 5.0, 0.1, "Sekunden");
      private final Setting.Bool self = this.bool("Auch bei mir", false);
      private final List<LivingEntity> fresh = new ArrayList<>();
      private final List<Ghost> ghosts = new ArrayList<>();

      private static final class Ghost {
         private final methclient.render.Figure figure;
         private final LivingEntity of;
         /** In Ticks: Ruckelt das Spiel, verpasst man die Figur trotzdem nicht. */
         private final double born;
         /** Eine Wand ist davor: dann nur ganz schwach. */
         private boolean hidden;

         private Ghost(methclient.render.Figure figure, LivingEntity of, double born) {
            this.figure = figure;
            this.of = of;
            this.born = born;
         }
      }

      public PopGhost() {
         super("Totem-Geist", Category.RENDER, true, "Wenn ein Totem platzt, bleibt dort kurz eine farbige Figur vom Spieler stehen.");
         this.words = "Pop Chams Ghost Geist Figur Totem Pops Schatten";
         this.defaultOn();
      }

      @Override
      public void onDisable() {
         this.fresh.clear();
         this.ghosts.clear();
      }

      @Override
      public void onTotemPop(LivingEntity e) {
         if (e instanceof Player && (e != mc.player || this.self.value)) {
            this.fresh.add(e);
         }
      }

      @Override
      public void onTick() {
         for (Ghost g : this.ghosts) {
            g.hidden = Act.blocked(g.figure.middle);
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         double now = Inv.now() + d.partial, stay = this.time.value * 20.0;

         // Erst beim Zeichnen: So steht die Figur genau da, wo er in diesem Bild zu sehen ist
         for (LivingEntity e : this.fresh) {
            methclient.render.Figure f = e.level() == mc.level ? methclient.util.Bones.figure(e, d.partial, 0.6F) : null;
            if (f != null) {
               this.ghosts.add(new Ghost(f, e, now));
            }
         }

         this.fresh.clear();
         this.ghosts.removeIf(g -> g.of.level() != mc.level || now - g.born > stay);

         for (Ghost g : this.ghosts) {
            // Die letzten vier Zehntel blendet sie aus
            float left = 1.0F - (float)((now - g.born) / stay), k = Math.min(1.0F, left / 0.4F) * (g.hidden ? 0.3F : 1.0F);
            // Steht er selbst näher an mir, bleibt er davor gut zu sehen
            boolean before = g.of.isAlive() && !g.of.isRemoved() && g.of.getBoundingBox().getCenter().distanceTo(methclient.render.Projector.cam) < g.figure.middle.distanceTo(methclient.render.Projector.cam);
            g.figure.draw(d, Draw.fade(this.color.get(), k), before ? methclient.util.Bones.figure(g.of, d.partial, 0.6F) : null);
         }
      }
   }

   public static class SpawnerEsp extends Module {
      private final Setting.Listing mobs;
      private final Setting.Bool normal;
      private final Setting.Bool trial;
      private final Setting.Bool name;
      private final Setting.Bool count;
      private final Setting.Bool area;
      private final Setting.Bool circle;
      private final Setting.Bool tracer;
      private final Setting.Bool active;
      private final Setting.Bool dist;
      private final Setting.Color color;
      private final Setting.Color cTrial;
      private final Setting.Color cNear;
      private final Setting.Num range;
      private final Setting.Num width;
      private final Setting.Num fill;
      private final Setting.Num show;
      private List<Render.SpawnerEsp.Spot> found = new ArrayList<>();
      private int timer;

      public SpawnerEsp() {
         super("Spawner ESP", Category.RENDER, false, "Zeigt Spawner, ihren Mob, den Spawn-Bereich und die Zeit bis zum nächsten Spawn.");
         this.normal = this.bool("Normale Spawner", true);
         this.trial = this.bool("Trial Spawner", true);
         this.mobs = this.list("Nur Spawner mit diesen Mobs (leer = alle)", Setting.Kind.ENTITY);
         this.range = this.num("Umkreis", 8.0, 1.0, 24.0, 1.0, "Chunks");
         this.header("Anzeigen");
         this.name = this.bool("Welcher Mob", true);
         this.dist = this.bool("Entfernung", true);
         this.count = this.bool("Zeit bis zum nächsten Spawn", true);
         this.area = this.bool("Spawn-Bereich zeigen", true);
         this.circle = this.bool("Aktivierungs-Kreis zeigen", true).tip("Nur wenn ein Spieler so nah ist, arbeitet der Spawner");
         this.show = this.num("Bereich und Kreis nur bis Abstand", 48.0, 8.0, 160.0, 4.0, "Blöcke").when(() -> this.area.value || this.circle.value);
         this.tracer = this.bool("Linien dorthin", false);
         this.active = this.bool("Nur Spawner, die gerade aktiv sind", false);
         this.header("Farben");
         this.color = this.color("Farbe Spawner", -892868);
         this.cTrial = this.color("Farbe Trial Spawner", -10499656).when(() -> this.trial.value);
         this.cNear = this.color("Farbe, wenn er aktiv ist", -6501489);
         this.width = this.num("Linienbreite", 1.4, 0.5, 5.0, 0.1, "");
         this.fill = this.num("Füllung", 18.0, 0.0, 100.0, 1.0, "%");
      }

      @Override
      public String info() {
         return String.valueOf(this.found.size());
      }

      @Override
      public void onDisable() {
         this.found = new ArrayList<>();
      }

      @Override
      public void onTick() {
         if (this.timer-- <= 0) {
            this.timer = 10;
            List<Render.SpawnerEsp.Spot> n = new ArrayList<>();
            int cx = mc.player.chunkPosition().x();
            int cz = mc.player.chunkPosition().z();
            int r = this.range.i();

            for (int x = cx - r; x <= cx + r; x++) {
               for (int z = cz - r; z <= cz + r; z++) {
                  for (BlockEntity b : mc.level.getChunk(x, z).getBlockEntities().values()) {
                     if (b instanceof SpawnerBlockEntity m && this.normal.value) {
                        Entity e = m.getSpawner().getOrCreateDisplayEntity(mc.level, b.getBlockPos());
                        if (this.mobs.ids.isEmpty() || e != null && this.mobs.has(e.getType())) {
                           n.add(
                              new Render.SpawnerEsp.Spot(
                                 b.getBlockPos(),
                                 e == null ? Lang.t("Leer") : e.getType().getDescription().getString(),
                                 e == null ? null : e.getType(),
                                 false,
                                 m
                              )
                           );
                        }
                     } else if (b instanceof TrialSpawnerBlockEntity && this.trial.value && this.mobs.ids.isEmpty()) {
                        n.add(new Render.SpawnerEsp.Spot(b.getBlockPos(), "Trial Spawner", null, true, null));
                     }
                  }
               }
            }

            this.found = n;
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Render.SpawnerEsp.Spot s : this.found) {
            Vec3 c = Vec3.atCenterOf(s.pos);
            double far = c.distanceTo(mc.player.position());
            MobSpawnerLogicAccessor l = s.block == null ? null : (MobSpawnerLogicAccessor)s.block.getSpawner();
            int near = l == null ? 14 : l.meth$player();
            int sr = l == null ? 4 : l.meth$range();
            boolean on = far <= near;
            if (!this.active.value || on) {
               int k = on ? this.cNear.get() : (s.trial ? this.cTrial.get() : this.color.get());
               d.box3d(new AABB(s.pos), this.width.f(), k, Draw.fade(k, this.fill.f() / 100.0F));
               if (far <= this.show.get()) {
                  if (this.area.value && !s.trial) {
                     BlockPos p = s.pos;
                     d.box3d(
                        new AABB(p.getX() - sr, p.getY() - 1, p.getZ() - sr, p.getX() + sr + 1, p.getY() + 2, p.getZ() + sr + 1),
                        1.0F,
                        Draw.fade(k, 0.6F),
                        Draw.fade(k, 0.04F)
                     );
                  }

                  if (this.circle.value) {
                     d.circle3d(c.x, s.pos.getY() + 0.02, c.z, near, 1.2F, Draw.fade(k, 0.7F));
                  }
               }

               float[] p = d.project(c.add(0.0, 0.95, 0.0));
               if (p != null) {
                  if (this.tracer.value) {
                     d.line(d.w / 2.0F, d.h / 2.0F, p[0], p[1], 1.0F, Draw.fade(k, 0.6F));
                  }

                  List<String> t = new ArrayList<>();
                  if (this.name.value) {
                     t.add(s.mob);
                  }

                  if (this.count.value && l != null && on) {
                     t.add(Lang.num(Math.max(0, l.meth$delay()) / 20.0, 1) + " s");
                  }

                  if (this.dist.value) {
                     t.add(Math.round(far) + " m");
                  }

                  if (!t.isEmpty()) {
                     d.shadow(String.join("   ", t), p[0], p[1], Draw.Font.BOLD, k | 0xFF000000, 0.5F);
                  }
               }
            }
         }
      }

      private record Spot(BlockPos pos, String mob, EntityType<?> type, boolean trial, SpawnerBlockEntity block) {
      }
   }

   public static class StorageEsp extends Module {
      private final Setting.Bool chests;
      private final Setting.Bool ender;
      private final Setting.Bool shulker;
      private final Setting.Bool barrels;
      private final Setting.Bool hoppers;
      private final Setting.Bool furnaces;
      private final Setting.Bool spawner;
      private final Setting.Bool tracer;
      private final Setting.Color cChest;
      private final Setting.Color cEnder;
      private final Setting.Color cShulker;
      private final Setting.Color cBarrel;
      private final Setting.Color cHopper;
      private final Setting.Color cFurnace;
      private final Setting.Color cSpawner;
      private final Setting.Num range;
      private final Setting.Num width;
      private final Setting.Num fill;
      private List<Render.StorageEsp.Found> found = new ArrayList<>();
      private int timer;

      public StorageEsp() {
         super("Storage ESP", Category.RENDER, false, "Zeigt Kisten, Shulker, Spawner und mehr durch Wände.");
         this.range = this.num("Umkreis", 8.0, 1.0, 24.0, 1.0, "Chunks");
         this.width = this.num("Linienbreite", 1.2, 0.5, 5.0, 0.1, "");
         this.fill = this.num("Füllung", 15.0, 0.0, 100.0, 1.0, "%");
         this.tracer = this.bool("Linien dorthin", false);
         this.chests = this.bool("Kisten", true);
         this.cChest = this.color("Farbe Kisten", -1458590).when(() -> this.chests.value);
         this.ender = this.bool("Endertruhen", true);
         this.cEnder = this.color("Farbe Endertruhen", -3759376).when(() -> this.ender.value);
         this.shulker = this.bool("Shulkerkisten", true);
         this.cShulker = this.color("Farbe Shulker", -1534582).when(() -> this.shulker.value);
         this.barrels = this.bool("Fässer", true);
         this.cBarrel = this.color("Farbe Fässer", -2710422).when(() -> this.barrels.value);
         this.hoppers = this.bool("Trichter und Werfer", false);
         this.cHopper = this.color("Farbe Trichter", -4215152).when(() -> this.hoppers.value);
         this.furnaces = this.bool("Öfen", false);
         this.cFurnace = this.color("Farbe Öfen", -2569556).when(() -> this.furnaces.value);
         this.spawner = this.bool("Spawner", true);
         this.cSpawner = this.color("Farbe Spawner", -892868).when(() -> this.spawner.value);
      }

      @Override
      public String info() {
         return String.valueOf(this.found.size());
      }

      private int kind(BlockEntity b) {
         if (b instanceof ShulkerBoxBlockEntity) {
            return this.shulker.value ? 2 : -1;
         } else if (b instanceof EnderChestBlockEntity) {
            return this.ender.value ? 1 : -1;
         } else if (b instanceof ChestBlockEntity) {
            return this.chests.value ? 0 : -1;
         } else if (b instanceof BarrelBlockEntity) {
            return this.barrels.value ? 3 : -1;
         } else if (b instanceof HopperBlockEntity || b instanceof DispenserBlockEntity) {
            return this.hoppers.value ? 4 : -1;
         } else if (b instanceof AbstractFurnaceBlockEntity) {
            return this.furnaces.value ? 5 : -1;
         } else if (b instanceof SpawnerBlockEntity) {
            return this.spawner.value ? 6 : -1;
         } else {
            return -1;
         }
      }

      @Override
      public void onTick() {
         if (this.timer-- <= 0) {
            this.timer = 10;
            List<Render.StorageEsp.Found> n = new ArrayList<>();
            int cx = mc.player.chunkPosition().x();
            int cz = mc.player.chunkPosition().z();
            int r = this.range.i();

            for (int x = cx - r; x <= cx + r; x++) {
               for (int z = cz - r; z <= cz + r; z++) {
                  for (BlockEntity b : mc.level.getChunk(x, z).getBlockEntities().values()) {
                     int k = this.kind(b);
                     if (k >= 0 && n.size() < 4000) {
                        n.add(new Render.StorageEsp.Found(new AABB(b.getBlockPos()).inflate(k < 2 ? -0.06 : 0.0), k));
                     }
                  }
               }
            }

            this.found = n;
         }
      }

      @Override
      public void onWorldDraw(Draw d) {
         int[] c = new int[]{
            this.cChest.get(), this.cEnder.get(), this.cShulker.get(), this.cBarrel.get(), this.cHopper.get(), this.cFurnace.get(), this.cSpawner.get()
         };

         for (Render.StorageEsp.Found f : this.found) {
            d.box3d(f.box, this.width.f(), c[f.kind], Draw.fade(c[f.kind], this.fill.f() / 100.0F));
            if (this.tracer.value) {
               float[] s = d.project(f.box.getCenter());
               if (s != null) {
                  d.line(d.w / 2.0F, d.h / 2.0F, s[0], s[1], 1.0F, Draw.fade(c[f.kind], 0.6F));
               }
            }
         }
      }

      private record Found(AABB box, int kind) {
      }
   }

   public static class Tracers extends Module {
      private final Setting.Num width;
      private final Setting.Num alpha;
      private final Setting.Mode from = this.mode("Start", 0, "Bildmitte", "Unten", "Oben");
      private final Setting.Mode to = this.mode("Ende", 0, "Körper", "Füße", "Kopf");
      private final Render.Look look;

      public Tracers() {
         super("Tracers", Category.RENDER, false, "Linien zu Spielern, Mobs und Items.");
         this.width = this.num("Linienbreite", 1.2, 0.5, 5.0, 0.1, "");
         this.alpha = this.num("Deckkraft", 70.0, 5.0, 100.0, 5.0, "%");
         this.look = new Render.Look(this, false);
      }

      @Override
      public void onWorldDraw(Draw d) {
         float sx = d.w / 2.0F;
         float sy = this.from.is(0) ? d.h / 2.0F : (this.from.is(1) ? d.h : 0.0F);

         for (Entity e : mc.level.entitiesForRendering()) {
            int c = this.look.color(e, mc);
            if (c != 0) {
               Vec3 p = e.getPosition(d.partial).add(0.0, e.getBbHeight() * (this.to.is(0) ? 0.5 : (this.to.is(1) ? 0.0 : 1.0)), 0.0);
               float[] s = d.project(p);
               if (s == null) {
                  Vec3 cam = Projector.cam;
                  Vec3 v = p.subtract(cam);
                  double yaw = Math.toRadians(mc.player.getViewYRot(d.partial));
                  double side = v.x * -Math.cos(yaw) + v.z * -Math.sin(yaw);
                  s = new float[]{side > 0.0 ? d.w : 0.0F, d.h * 0.75F};
               }

               d.line(sx, sy, s[0], s[1], this.width.f(), Draw.fade(c, this.alpha.f() / 100.0F));
            }
         }
      }
   }

   public static class Trajectories extends Module {
      private final Setting.Num width;
      private final Setting.Num steps;
      private final Setting.Color color;
      private final Setting.Color hit;
      private final Setting.Bool full = this.bool("Bogen auch ungespannt zeigen", false);
      private final Setting.Bool landing = this.bool("Landepunkt markieren", true);
      private final Setting.Bool dist = this.bool("Entfernung am Landepunkt", true);

      public Trajectories() {
         super("Trajectories", Category.RENDER, false, "Zeigt, wo Perlen, Pfeile und Tränke landen.");
         this.steps = this.num("Höchstens berechnen", 200.0, 20.0, 400.0, 10.0, "Ticks");
         this.width = this.num("Linienbreite", 1.6, 0.5, 5.0, 0.1, "");
         this.color = this.color("Farbe", -8032);
         this.hit = this.color("Farbe bei Treffer", -892868);
      }

      @Override
      public void onWorldDraw(Draw d) {
         ItemStack s = mc.player.getMainHandItem();
         Ballistics.Shot shot = Ballistics.shot(s, this.full.value);
         if (shot == null) {
            s = mc.player.getOffhandItem();
            shot = Ballistics.shot(s, false);
         }

         if (shot != null) {
            float yaw = mc.player.getViewYRot(d.partial);
            float pitch = mc.player.getViewXRot(d.partial);
            double ry = Math.toRadians(yaw);
            Vec3 eye = mc.player.getEyePosition(d.partial).add(0.0, -0.1, 0.0);
            Ballistics.Flight f = Ballistics.fly(eye, Ballistics.velocity(shot, yaw, pitch, true), shot.gravity(), 0.99, shot.thrown(), mc.player, this.steps.i());
            int c = f.hit() != null ? this.hit.get() : this.color.get();
            List<Vec3> p = f.points();
            Vec3 side = new Vec3(-Math.cos(ry), 0.0, -Math.sin(ry)).scale(0.25);

            for (int k = 1; k < p.size(); k++) {
               d.line3d(k == 1 ? p.get(0).add(side) : p.get(k - 1), p.get(k), this.width.f(), Draw.fade(c, Math.min(1.0F, k / 4.0F)));
            }

            if (f.landed() && this.landing.value) {
               mark(d, f, this.width.f(), c, this.dist.value);
            }
         }
      }

      static void mark(Draw d, Ballistics.Flight f, float w, int c, boolean dist) {
         Vec3 e = f.end();
         if (f.hit() != null) {
            d.box3d(Render.lerped(f.hit(), d.partial), w, c, Draw.fade(c, 0.2F));
         } else {
            d.circle3d(e.x, e.y + 0.02, e.z, 0.35, w, c);
            d.circle3d(e.x, e.y + 0.02, e.z, 0.12, w, c);
         }

         float[] s = dist ? d.project(e.add(0.0, 0.5, 0.0)) : null;
         if (s != null) {
            d.shadow(Math.round(e.distanceTo(d.camera())) + " m", s[0], s[1], Draw.Font.SMALL, c, 0.5F);
         }
      }
   }

   public static class Waypoints extends Module {
      private static final int[] COLORS = new int[]{-1855413, -10499656, -892868, -6501489, -2512912, -8407351};
      private final Setting.Listing list;
      private final Setting.Str label = this.str("Name für den nächsten Punkt", "", 24);
      private final Setting.Bool beam;
      private final Setting.Bool dist;
      private final Setting.Bool death;
      private final Setting.Num max;
      private final Setting.Num size;
      private boolean dead;

      public Waypoints() {
         super("Wegpunkte", Category.RENDER, true, "Merkt sich Orte und zeigt sie in der Welt und im Kompass.");
         this.action("Punkt", "Hier setzen", this::here0);
         this.list = this.list("Gemerkte Punkte", Setting.Kind.TEXT);
         this.death = this.bool("Todesort automatisch merken", true);
         this.beam = this.bool("Lichtstrahl", true);
         this.dist = this.bool("Entfernung", true);
         this.max = this.num("Nur bis Abstand", 0.0, 0.0, 10000.0, 100.0, "Blöcke").zero("Immer");
         this.size = this.num("Schriftgröße", 100.0, 60.0, 200.0, 5.0, "%");
      }

      private static String dim() {
         return mc.level.dimension().identifier().getPath();
      }

      private void here0() {
         if (mc.player != null) {
            this.set(this.label.value.isBlank() ? Lang.f("Punkt %s", this.list.ids.size() + 1) : this.label.value, mc.player.blockPosition());
         }

         this.label.value = "";
      }

      /** Die Namen aller gemerkten Orte. */
      public static List<String> names() {
         Render.Waypoints w = Modules.get(Render.Waypoints.class);
         return w == null ? List.of() : w.points().stream().map(Render.Waypoints.Point::name).toList();
      }

      /** Ein gemerkter Ort, egal in welcher Welt. null: gibt es nicht. */
      public static Render.Waypoints.Point find(String name) {
         return Modules.get(Render.Waypoints.class).points().stream().filter(p -> p.name.equalsIgnoreCase(name)).reduce((a, b) -> b).orElse(null);
      }

      public static void forget(String name) {
         Render.Waypoints w = Modules.get(Render.Waypoints.class);
         w.list.ids.removeIf(s -> s.startsWith(name + ";"));
         methclient.core.Config.markDirty();
      }

      public void set(String n, BlockPos p) {
         n = n.replace(';', ',');
         String name = n;
         this.list.ids.removeIf(s -> s.startsWith(name + ";"));
         this.list
            .toggle(
               n + ";" + p.getX() + ";" + p.getY() + ";" + p.getZ() + ";" + dim() + ";" + Integer.toHexString(COLORS[this.list.ids.size() % COLORS.length])
            );
         Notify.good(name, "Gemerkt");
      }

      private List<Render.Waypoints.Point> points() {
         List<Render.Waypoints.Point> l = new ArrayList<>();

         for (String s : this.list.ids) {
            String[] p = s.split(";");

            try {
               l.add(
                  new Render.Waypoints.Point(
                     p[0],
                     Integer.parseInt(p[1].trim()),
                     Integer.parseInt(p[2].trim()),
                     Integer.parseInt(p[3].trim()),
                     p.length > 4 ? p[4] : "overworld",
                     p.length > 5 ? Integer.parseUnsignedInt(p[5], 16) : COLORS[0]
                  )
               );
            } catch (RuntimeException var6) {
            }
         }

         return l;
      }

      public static List<Render.Waypoints.Point> here() {
         Render.Waypoints w = Modules.get(Render.Waypoints.class);
         List<Render.Waypoints.Point> l = new ArrayList<>();
         if (w != null && w.active()) {
            String d = dim();

            for (Render.Waypoints.Point p : w.points()) {
               if (p.dim.equals(d)) {
                  l.add(p);
               } else if (d.equals("the_nether") && p.dim.equals("overworld")) {
                  l.add(new Render.Waypoints.Point(p.name, p.x >> 3, (int)mc.player.getY(), p.z >> 3, d, p.color));
               } else if (d.equals("overworld") && p.dim.equals("the_nether")) {
                  l.add(new Render.Waypoints.Point(p.name, p.x * 8, (int)mc.player.getY(), p.z * 8, d, p.color));
               }
            }

            return l;
         } else {
            return l;
         }
      }

      @Override
      public void onTick() {
         boolean d = mc.player.isDeadOrDying();
         if (d && !this.dead && this.death.value) {
            this.set(Lang.t("Tod"), mc.player.blockPosition());
         }

         this.dead = d;
      }

      @Override
      public void onWorldDraw(Draw d) {
         for (Render.Waypoints.Point p : here()) {
            Vec3 v = new Vec3(p.x + 0.5, p.y + 1.2, p.z + 0.5);
            double far = v.distanceTo(mc.player.position());
            if (this.max.off() || !(far > this.max.get())) {
               if (this.beam.value) {
                  d.line3d(p.x + 0.5, p.y, p.z + 0.5, p.x + 0.5, p.y + 200, p.z + 0.5, 3.0F, Draw.fade(p.color, 0.22F));
                  d.line3d(p.x + 0.5, p.y, p.z + 0.5, p.x + 0.5, p.y + 200, p.z + 0.5, 1.0F, Draw.fade(p.color, 0.8F));
               }

               float[] s = d.project(v);
               if (s != null) {
                  float k = this.size.f() / 100.0F;
                  float w = d.width(p.name, Draw.Font.NAME) + 26.0F;
                  if (k != 1.0F) {
                     d.zoom(s[0], s[1], k);
                  }

                  d.round(s[0] - w / 2.0F, s[1] - 10.0F, w, this.dist.value ? 27.0F : 18.0F, 4.0F, Draw.fade(Theme.deep(), 0.8F));
                  d.border(s[0] - w / 2.0F + 0.5F, s[1] - 9.5F, w - 1.0F, this.dist.value ? 26.0F : 17.0F, 4.0F, 0.8F, Draw.fade(p.color, 0.7F));
                  d.pearl(s[0] - w / 2.0F + 10.0F, s[1] - 1.0F, 2.8F, p.color);
                  d.text(p.name, s[0] - w / 2.0F + 18.0F, s[1] - 1.0F, Draw.Font.NAME, Theme.head());
                  if (this.dist.value) {
                     d.text(
                        far >= 1000.0 ? Lang.num(far / 1000.0, 1) + " km" : Math.round(far) + " m", s[0], s[1] + 10.5F, Draw.Font.SMALL, Theme.muted(), 0.5F
                     );
                  }

                  if (k != 1.0F) {
                     d.unzoom(k);
                  }
               }
            }
         }
      }

      public record Point(String name, int x, int y, int z, String dim, int color) {
      }
   }

   public static class XRay extends Module {
      private final Setting.Listing blocks = this.list(
         "Sichtbare Blöcke",
         Setting.Kind.BLOCK,
         "minecraft:coal_ore",
         "minecraft:deepslate_coal_ore",
         "minecraft:iron_ore",
         "minecraft:deepslate_iron_ore",
         "minecraft:copper_ore",
         "minecraft:deepslate_copper_ore",
         "minecraft:gold_ore",
         "minecraft:deepslate_gold_ore",
         "minecraft:redstone_ore",
         "minecraft:deepslate_redstone_ore",
         "minecraft:lapis_ore",
         "minecraft:deepslate_lapis_ore",
         "minecraft:diamond_ore",
         "minecraft:deepslate_diamond_ore",
         "minecraft:emerald_ore",
         "minecraft:deepslate_emerald_ore",
         "minecraft:nether_gold_ore",
         "minecraft:nether_quartz_ore",
         "minecraft:ancient_debris",
         "minecraft:chest",
         "minecraft:trapped_chest",
         "minecraft:barrel",
         "minecraft:ender_chest",
         "minecraft:spawner",
         "minecraft:trial_spawner",
         "minecraft:vault",
         "minecraft:end_portal_frame",
         "minecraft:end_portal",
         "minecraft:nether_portal"
      );
      private final Setting.Bool fluids = this.bool("Lava und Wasser zeigen", true);
      private final Setting.Bool bright = this.bool("Alles hell machen", true);
      private int hash;

      public XRay() {
         super("X-Ray", Category.RENDER, false, "Nur ausgewählte Blöcke sind sichtbar, der Rest verschwindet. Läuft nicht zusammen mit Sodium.");
      }

      public boolean hides(BlockState s) {
         return !s.isAir() && !this.blocks.has(s.getBlock())
            ? !this.fluids.value || s.getFluidState().isEmpty() || !s.is(Blocks.WATER) && !s.is(Blocks.LAVA)
            : false;
      }

      public boolean bright() {
         return this.bright.value;
      }

      private int hash() {
         return this.blocks.ids.hashCode() * 2 + (this.fluids.value ? 1 : 0);
      }

      private void reload() {
         this.hash = this.hash();
         // Wie F3+A: nur so merkt sich das Spiel, dass es jeden Abschnitt der Welt neu bauen muss
//#if >=26.0
         if (mc.levelExtractor != null) {
            mc.levelExtractor.allChanged();
         }
//#else
         if (mc.levelRenderer != null) {
            mc.levelRenderer.allChanged();
         }
//#endif
      }

      @Override
      public void onEnable() {
         this.reload();
      }

      @Override
      public void onDisable() {
         this.reload();
      }

      @Override
      public void onTick() {
         if (this.hash != this.hash()) {
            this.reload();
         }
      }
   }

   public static class Zoom extends Module {
      private final Setting.Key macro;
      private final Setting.Num factor;
      private final Setting.Num smooth;
      private final Setting.Bool scroll;
      private final Setting.Bool slow;
      private float cur = 1.0F;
      private float wheel = 1.0F;
      private long last;

      public Zoom() {
         super("Zoom", Category.RENDER, true, "Taste halten zum Heranzoomen.");
         this.macro = this.bind("Zoom-Taste", 67);
         this.factor = this.num("Stärke", 4.0, 1.5, 20.0, 0.5, "x");
         this.smooth = this.num("Weichheit", 0.5, 0.0, 1.0, 0.05, "");
         this.scroll = this.bool("Mausrad ändert Zoom", true);
         this.slow = this.bool("Maus langsamer", true);
      }

      public float frame() {
         long now = System.nanoTime();
         float dt = Math.min(0.1F, (float)(now - this.last) / 1.0E9F);
         this.last = now;
         boolean on = this.active() && this.macro.down();
         if (!on) {
            this.wheel = 1.0F;
         }

         float goal = on ? Math.max(1.0F, this.factor.f() * this.wheel) : 1.0F;
         this.cur = this.cur + (goal - this.cur) * (this.smooth.get() == 0.0 ? 1.0F : 1.0F - (float)Math.exp(-dt * (30.0 - 24.0 * this.smooth.get())));
         if (Math.abs(this.cur - goal) < 0.005F) {
            this.cur = goal;
         }

         return this.cur;
      }

      public float mouse() {
         return this.slow.value && this.active() ? 1.0F / this.cur : 1.0F;
      }

      public boolean scroll(double v) {
         if (this.active() && this.scroll.value && this.macro.down()) {
            this.wheel = Math.max(0.3F, Math.min(8.0F, this.wheel * (v > 0.0 ? 1.15F : 0.86956525F)));
            return true;
         } else {
            return false;
         }
      }
   }
}
