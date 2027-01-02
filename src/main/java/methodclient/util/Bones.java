package methodclient.util;

import methodclient.render.Draw;
import methodclient.render.Figure;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Zeichnet Skelett oder Körper in der Haltung, in der Minecraft das Modell gerade zeigt. */
public final class Bones {
   private Bones() {
   }

   private static float rad(float deg) {
      return deg * Mth.DEG_TO_RAD;
   }

   /** Modell in Haltung bringen. null, wenn es kein normales Modell hat. */
   @SuppressWarnings({"unchecked", "rawtypes"})
   private static EntityModel<?> pose(LivingEntity e, float partial, Matrix4f m) {
      if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e) instanceof LivingEntityRenderer r)) {
         return null;
      }

      if (!(r.createRenderState(e, partial) instanceof LivingEntityRenderState s)) {
         return null;
      }

      EntityModel model = r.getModel();
      model.setupAnim(s);
      Vec3 o = e.getPosition(partial);
      Vec3 cam = methodclient.render.Projector.cam;
      m.translation((float)(o.x - cam.x), (float)(o.y - cam.y), (float)(o.z - cam.z));
      // Gleiche Reihenfolge wie beim Zeichnen der Figur
      if (s.hasPose(Pose.SLEEPING) && s.bedOrientation != null) {
         float off = s.eyeHeight - 0.1F;
         m.translate(-s.bedOrientation.getStepX() * off, 0.0F, -s.bedOrientation.getStepZ() * off);
      }

      m.scale(s.scale);
      if (!s.hasPose(Pose.SLEEPING)) {
         m.rotateY(rad(180.0F - s.bodyRot));
      }

      if (s.deathTime > 0.0F) {
         m.rotateZ(rad(90.0F * Math.min(1.0F, Mth.sqrt(Math.max(0.0F, (s.deathTime - 1.0F) / 20.0F * 1.6F)))));
      } else if (s.isAutoSpinAttack) {
         m.rotateX(rad(-90.0F - s.xRot)).rotateY(rad(s.ageInTicks * -75.0F));
      } else if (s.hasPose(Pose.SLEEPING)) {
         m.rotateY(rad(s.bedOrientation == null ? s.bodyRot : bed(s.bedOrientation))).rotateZ(rad(90.0F)).rotateY(rad(270.0F));
      } else if (s.isUpsideDown) {
         m.translate(0.0F, (s.boundingBoxHeight + 0.1F) / s.scale, 0.0F).rotateZ(rad(180.0F));
      }

      if (s instanceof AvatarRenderState a) {
         if (a.isFallFlying) {
            if (!a.isAutoSpinAttack) {
               m.rotateX(rad(a.fallFlyingScale() * (-90.0F - a.xRot)));
            }

            if (a.shouldApplyFlyingYRot) {
               m.rotateY(a.flyingYRot);
            }
         } else if (a.swimAmount > 0.0F) {
            m.rotateX(rad(a.swimAmount * (a.isInWater ? -90.0F - a.xRot : -90.0F)));
            if (a.isVisuallySwimming) {
               m.translate(0.0F, -1.0F, 0.3F);
            }
         }

         if (a.isCrouching) {
            m.translateLocal(0.0F, -2.0F * s.scale / 16.0F, 0.0F);
         }

         m.scale(-0.9375F, -0.9375F, 0.9375F);
      } else {
         m.scale(-1.0F, -1.0F, 1.0F);
      }

      m.translate(0.0F, -1.501F, 0.0F);
      return model;
   }

   private static float bed(Direction d) {
      return switch (d) {
         case SOUTH -> 90.0F;
         case NORTH -> 270.0F;
         case EAST -> 180.0F;
         default -> 0.0F;
      };
   }

   private static Vec3 at(Matrix4f m, float x, float y, float z) {
      Vector3f v = m.transformPosition(new Vector3f(x / 16.0F, y / 16.0F, z / 16.0F));
      Vec3 cam = methodclient.render.Projector.cam;
      return new Vec3(cam.x + v.x, cam.y + v.y, cam.z + v.z);
   }

   private static Matrix4f part(Matrix4f m, ModelPart root, ModelPart p) {
      PoseStack s = new PoseStack();
      s.last().pose().set(m);
      root.translateAndRotate(s);
      p.translateAndRotate(s);
      return new Matrix4f(s.last().pose());
   }

   public static void skeleton(Draw d, LivingEntity e, float width, int c) {
      Matrix4f m = new Matrix4f();
      EntityModel<?> model = pose(e, d.partial, m);
      if (model == null) {
         return;
      }

      if (!(model instanceof HumanoidModel<?> h)) {
         // Tiere und andere Mobs: eine Linie durch jedes Körperteil
         for (Piece p : pieces(model, m)) {
            float x = p.x1 - p.x0;
            float y = p.y1 - p.y0;
            float z = p.z1 - p.z0;
            float mx = (p.x0 + p.x1) / 2.0F;
            float my = (p.y0 + p.y1) / 2.0F;
            float mz = (p.z0 + p.z1) / 2.0F;
            boolean ax = x >= y && x >= z;
            boolean ay = !ax && y >= z;
            d.line3d(at(p.m, ax ? p.x0 : mx, ay ? p.y0 : my, ax || ay ? mz : p.z0), at(p.m, ax ? p.x1 : mx, ay ? p.y1 : my, ax || ay ? mz : p.z1), width, c);
         }

         return;
      }

      ModelPart root = model.root();
      Matrix4f body = part(m, root, h.body);
      Vec3 neck = at(body, 0.0F, 0.5F, 0.0F);
      Vec3 hip = at(body, 0.0F, 11.5F, 0.0F);
      d.line3d(neck, hip, width, c);
      Matrix4f head = part(m, root, h.head);
      Vec3 mid = at(head, 0.0F, -4.0F, 0.0F);
      float[] a = d.project(mid);
      float[] b = d.project(at(head, 0.0F, -7.5F, 0.0F));
      float[] n = d.project(neck);
      if (a != null && b != null && n != null) {
         float r = Math.max((float)Math.hypot(a[0] - b[0], a[1] - b[1]), size(d, mid) * 0.2F);
         float l = (float)Math.hypot(n[0] - a[0], n[1] - a[1]);
         d.ring(a[0], a[1], r, width, c);
         if (l > r) {
            d.line(n[0], n[1], a[0] + (n[0] - a[0]) * r / l, a[1] + (n[1] - a[1]) * r / l, width, c);
         }
      }

      limb(d, part(m, root, h.rightArm), neck, -1.0F, 9.5F, width, c);
      limb(d, part(m, root, h.leftArm), neck, 1.0F, 9.5F, width, c);
      limb(d, part(m, root, h.rightLeg), hip, 0.0F, 11.5F, width, c);
      limb(d, part(m, root, h.leftLeg), hip, 0.0F, 11.5F, width, c);
   }

   /** Wie viele Pixel ein Block dort groß ist. */
   private static float size(Draw d, Vec3 p) {
      float[] a = d.project(p);
      float[] b = d.project(p.add(0.0, 0.5, 0.0));
      return a == null || b == null ? 0.0F : (float)Math.hypot(a[0] - b[0], a[1] - b[1]) * 2.0F;
   }

   private static void limb(Draw d, Matrix4f m, Vec3 from, float x, float len, float width, int c) {
      Vec3 joint = at(m, x, 0.0F, 0.0F);
      d.line3d(from, joint, width, c);
      d.line3d(joint, at(m, x, len, 0.0F), width, c);
   }

   /** Seine Haltung von jetzt, fest an dieser Stelle in der Welt und um grow Pixel dicker. null, wenn er kein normales Modell hat. */
   public static Figure figure(LivingEntity e, float partial, float grow) {
      Matrix4f m = new Matrix4f();
      EntityModel<?> model = pose(e, partial, m);
      if (model == null) {
         return null;
      }

      List<double[]> boxes = new ArrayList<>();

      for (Piece p : pieces(model, m)) {
         double[] b = new double[24];

         for (int i = 0; i < 8; i++) {
            Vec3 v = at(p.m, (i & 1) == 0 ? p.x0 - grow : p.x1 + grow, (i & 2) == 0 ? p.y0 - grow : p.y1 + grow, (i & 4) == 0 ? p.z0 - grow : p.z1 + grow);
            b[i * 3] = v.x;
            b[i * 3 + 1] = v.y;
            b[i * 3 + 2] = v.z;
         }

         boxes.add(b);
      }

      return boxes.isEmpty() ? null : new Figure(boxes);
   }

   /** Füllt jedes Körperteil als Fläche mit Rand. */
   public static void body(Draw d, LivingEntity e, float width, int line, int fill) {
      Matrix4f m = new Matrix4f();
      EntityModel<?> model = pose(e, d.partial, m);
      if (model == null) {
         return;
      }

      for (Piece p : pieces(model, m)) {
         List<float[]> pts = new ArrayList<>();

         for (int i = 0; i < 8; i++) {
            float[] q = d.project(at(p.m, (i & 1) == 0 ? p.x0 : p.x1, (i & 2) == 0 ? p.y0 : p.y1, (i & 4) == 0 ? p.z0 : p.z1));
            if (q == null) {
               pts.clear();
               break;
            }

            pts.add(q);
         }

         List<float[]> o = hull(pts);
         if (o.size() < 3) {
            continue;
         }

         float[] flat = new float[o.size() * 2];

         for (int i = 0; i < o.size(); i++) {
            flat[i * 2] = o.get(i)[0];
            flat[i * 2 + 1] = o.get(i)[1];
         }

         d.poly(fill, flat);

         for (int i = 0; i < o.size(); i++) {
            float[] a = o.get(i);
            float[] b = o.get((i + 1) % o.size());
            d.line(a[0], a[1], b[0], b[1], width, line);
         }
      }
   }

   private static List<float[]> hull(List<float[]> in) {
      List<float[]> p = new ArrayList<>(in);
      p.sort((a, b) -> a[0] != b[0] ? Float.compare(a[0], b[0]) : Float.compare(a[1], b[1]));
      List<float[]> out = new ArrayList<>();

      for (int pass = 0; pass < 2; pass++) {
         int start = out.size();

         for (int i = 0; i < p.size(); i++) {
            float[] q = p.get(pass == 0 ? i : p.size() - 1 - i);

            while (out.size() >= start + 2 && turn(out.get(out.size() - 2), out.getLast(), q) <= 0.0F) {
               out.removeLast();
            }

            out.add(q);
         }

         if (!out.isEmpty()) {
            out.removeLast();
         }
      }

      return out;
   }

   private static float turn(float[] a, float[] b, float[] c) {
      return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
   }

   private record Piece(Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1) {
   }

   private static List<Piece> pieces(EntityModel<?> model, Matrix4f m) {
      List<Piece> out = new ArrayList<>();
      PoseStack s = new PoseStack();
      s.last().pose().set(m);
      model.root().visit(s, (pose, path, i, q) -> {
         // Zweite Hautschicht liegt nur darüber
         if (!path.endsWith("hat") && !path.endsWith("jacket") && !path.endsWith("sleeve") && !path.endsWith("pants") && !path.endsWith("hat_rim")) {
            out.add(new Piece(new Matrix4f(pose.pose()), q.minX, q.minY, q.minZ, q.maxX, q.maxY, q.maxZ));
         }
      });
      return out;
   }
}
