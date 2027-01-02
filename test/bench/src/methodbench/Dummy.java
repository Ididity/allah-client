package methodbench;

import com.mojang.authlib.GameProfile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Ein Gegner, den der Server für einen richtigen Spieler hält.
 * BOT: wie die Übungs-Bots auf Servern, der Server selbst bewegt ihn. HUMAN: wie ein echter Mensch, sein eigenes Spiel
 * bewegt ihn und meldet nur die Position, mit Ping dazwischen.
 */
final class Dummy extends ServerPlayer {
   final boolean human;
   /** So viele Ticks später bekommt sein Spiel etwas mit, und so viele später sieht der Server seine Position. */
   final int in;
   final int out;
   /** Seine Meldung kommt erst nach meinen Paketen beim Server an. */
   final boolean late;
   final boolean refill;
   float forward;
   float side;
   boolean jump;
   boolean run;
   boolean wall;
   /** Er hält ein Schwert statt eines zweiten Totems. */
   boolean armed;
   final List<Hurt> hurts = new ArrayList<>();
   private final Wire wire;
   private final Ghost ghost;
   private final ArrayDeque<Mail> inbox = new ArrayDeque<>();
   private final ArrayDeque<Mail> outbox = new ArrayDeque<>();
   private Vec3 knocked;

   record Mail(long at, Object what) {
   }

   record Hurt(long tick, boolean blast, float raw, float before, float after, boolean pop, boolean dead, int cool, String with, double fallen) {
   }

   private Dummy(MinecraftServer s, ServerLevel l, GameProfile p, Wire w, boolean human, int in, int out, boolean late, boolean refill) {
      super(s, l, p, ClientInformation.createDefault());
      this.wire = w;
      this.human = human;
      this.in = in;
      this.out = out;
      this.late = late;
      this.refill = refill;
      this.ghost = human ? new Ghost(l, p) : null;
   }

   static Dummy join(MinecraftServer s, ServerLevel l, GameProfile p, Vec3 at, float yaw, boolean human, int in, int out, boolean late, boolean refill) {
      Wire w = new Wire();
      Dummy d = new Dummy(s, l, p, w, human, in, out, late, refill);
      w.to = d;
      d.snapTo(at.x, at.y, at.z, yaw, 0.0F);
      if (d.ghost != null) {
         d.ghost.snapTo(at.x, at.y, at.z, yaw, 0.0F);
      }

      s.getPlayerList().placeNewPlayer(w, d, CommonListenerCookie.createInitial(p, false));
      if (human) {
         s.getConnection().getConnections().add(w);
      }

      d.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
      d.connection.resetPosition();
      d.deliver();
      return d;
   }

   void leave() {
      this.level().getServer().getConnection().getConnections().remove(this.wire);
      this.level().getServer().getPlayerList().remove(this);
   }

   void received(Packet<?> p) {
      if (p instanceof ClientboundPlayerPositionPacket || p instanceof ClientboundKeepAlivePacket) {
         this.inbox.add(new Mail(p instanceof ClientboundPlayerPositionPacket ? -1L : Sync.time, p));
      } else if (p instanceof ClientboundSetEntityMotionPacket m && m.id() == this.getId()) {
         if (this.human) {
            this.inbox.add(new Mail(Sync.time, m));
         } else if (this.syncVelocity) {
            // Wie bei Übungs-Bots: der Rückstoß bleibt beim Server, statt nur an sein Spiel zu gehen
            this.knocked = m.movement();
         }
      } else if (p instanceof ClientboundAddEntityMotionPacket m && m.id() == this.getId() && this.human) {
         this.inbox.add(new Mail(Sync.time, m));
      }
   }

   private void deliver() {
      for (int n = this.inbox.size(); n > 0 && this.inbox.peek().at() + (this.human ? this.in : 0) <= Sync.time; n--) {
         Object p = this.inbox.poll().what();
         if (p instanceof ClientboundPlayerPositionPacket t) {
            Vec3 at = t.change().position();
            if (this.ghost != null) {
               this.ghost.setPos(at);
               this.ghost.setDeltaMovement(t.change().deltaMovement());
               this.outbox.clear();
            }

            this.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.id(), at.x, at.y, at.z, this.getYRot(), this.getXRot()));
         } else if (p instanceof ClientboundKeepAlivePacket k) {
            this.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
         } else if (p instanceof ClientboundSetEntityMotionPacket m) {
            this.ghost.setDeltaMovement(m.movement());
         } else if (p instanceof ClientboundAddEntityMotionPacket m) {
            this.ghost.push(m.impulse());
         }
      }
   }

   /** Vor jedem Server-Tick: sein Spiel macht seinen Tick und schickt die Position ab. */
   void before() {
      if (this.refill && this.isAlive()) {
         ItemStack t = new ItemStack(Items.TOTEM_OF_UNDYING);
         if (!this.armed && !this.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) this.setItemInHand(InteractionHand.MAIN_HAND, t.copy());
         if (!this.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) this.setItemInHand(InteractionHand.OFF_HAND, t.copy());
      }

      this.deliver();
      if (this.ghost != null && this.isAlive()) {
         this.ghost.step(this.forward, this.side, this.jump, this.run, this.getYRot());
         this.outbox.add(new Mail(Sync.time, new ServerboundMovePlayerPacket.PosRot(this.ghost.position(), this.getYRot(), this.getXRot(), this.ghost.onGround(), this.ghost.horizontalCollision)));
         this.setSprinting(this.run && this.forward > 0.0F);
         if (!this.late && !Sync.lame) {
            this.report();
         }
      }
   }

   /** Der Server bekommt die Meldungen, die jetzt da sind. */
   void report() {
      while (!this.outbox.isEmpty() && this.outbox.peek().at() + this.out <= Sync.time) {
         this.connection.handleMovePlayer((ServerboundMovePlayerPacket)this.outbox.poll().what());
         this.connection.handleClientTickEnd(ServerboundClientTickEndPacket.INSTANCE);
      }
   }

   /** Eine Wirkung, die auch sein eigenes Spiel kennt. */
   void effect(net.minecraft.world.effect.MobEffectInstance e) {
      this.addEffect(e);
      if (this.ghost != null) {
         this.ghost.addEffect(new net.minecraft.world.effect.MobEffectInstance(e));
      }
   }

   void sneak() {
      this.setShiftKeyDown(true);
      if (this.ghost != null) {
         this.ghost.setShiftKeyDown(true);
         this.ghost.setPose(net.minecraft.world.entity.Pose.CROUCHING);
      }
   }

   void yaw(float y) {
      this.setYRot(y);
      this.setYHeadRot(y);
   }

   @Override
   public void tick() {
      if (this.human) {
         super.tick();
         return;
      }

      if (this.tickCount % 10 == 0) {
         this.connection.resetPosition();
         this.level().getChunkSource().move(this);
      }

      if (this.knocked != null) {
         this.setDeltaMovement(this.knocked);
         this.syncVelocity = true;
         this.knocked = null;
      }

      this.setSprinting(this.run && this.forward > 0.0F);
      this.zza = this.forward;
      this.xxa = this.side;
      this.setJumping(this.jump);
      super.tick();
      this.doTick();
   }

   /** Der Mensch wird wie jeder Mitspieler am Ende des Server-Ticks bewegt. */
   void connectionTick() {
      if (this.human) {
         this.connection.tick();
      }
   }

   String ghost() {
      if (this.ghost == null) return "";

      Vec3 p = this.ghost.position(), m = this.ghost.getDeltaMovement();
      return String.format(java.util.Locale.ROOT, "spiel %.3f %.3f %.3f v %.3f %.3f %.3f", p.x, p.y, p.z, m.x, m.y, m.z);
   }

   private int totems() {
      return (this.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0) + (this.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 1 : 0);
   }

   @Override
   public boolean hurtServer(ServerLevel l, DamageSource s, float raw) {
      if (s.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
         // Manche Server stellen den Schaden von Crystals anders ein
         raw *= Float.parseFloat(System.getProperty("bench.schaden", "1"));
      }

      float before = this.getHealth() + this.getAbsorptionAmount();
      int t = this.totems(), cool = this.damageCooldownTime;
      String with = s.getWeaponItem() == null ? "-" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getWeaponItem().getItem()).getPath();
      double fallen = s.getEntity() == null ? 0.0 : s.getEntity().fallDistance;
      if (Boolean.getBoolean("bench.trace")) {
         net.minecraft.world.phys.Vec3 at = s.getSourcePosition();
         System.out.println(String.format(java.util.Locale.ROOT, "[BENCH] TREFFER %s roh %.1f, Schild %s seit %d, Kopf %.0f, er %.2f %.2f %.2f, Quelle %s, Schutz %d, letzter %.1f", with, raw, this.getItemBlockingWith(), this.getTicksUsingItem(), this.getYHeadRot(), this.getX(), this.getY(), this.getZ(), at == null ? "-" : String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", at.x, at.y, at.z), cool, this.lastHurt));
      }

      boolean ok = super.hurtServer(l, s, raw);
      if (Boolean.getBoolean("bench.trace")) System.out.println("[BENCH] TREFFER danach " + ok + " Leben " + before + " > " + (this.getHealth() + this.getAbsorptionAmount()) + ", gezählt " + this.lastHurt + ", Wirkung " + this.getActiveEffects() + ", Schutz " + this.damageCooldownTime);
      Bench.struck(s.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION));
      this.hurts.add(new Hurt(Sync.cycle, s.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION), raw, before, this.getHealth() + this.getAbsorptionAmount(), this.totems() < t, !this.isAlive(), cool, with, fallen));
      return ok;
   }
}
