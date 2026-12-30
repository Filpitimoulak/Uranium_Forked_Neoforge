package dev.uranium.client.vertex;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.UvMapping;
import org.jspecify.annotations.Nullable;

public final class LateParts implements Consumer<ModelPart> {
   private final LateModels late;
   private VertexConsumer builder;
   private DirectVertices target;
   private @Nullable UvMapping mapping;
   private int light;
   private int overlay;
   private int color;
   private int parent;
   private int depth;

   LateParts(LateModels late) {
      this.late = late;
   }

   boolean areUnderWay() {
      return this.depth > 0;
   }

   void reset() {
      this.depth = 0;
   }

   public static boolean add(ModelPart part, PoseStack poses, VertexConsumer builder, int light, int overlay, int color) {
      UvMapping mapping = null;
      VertexConsumer target = builder;
      if (builder instanceof SpriteCoordinateExpander onSprite) {
         mapping = onSprite.mapping();
         target = onSprite.delegate();
      }

      if (target instanceof DirectVertices direct
         && direct.uranium$late() != null
         && direct.uranium$accepts(DefaultVertexFormat.ENTITY)
         && part.getClass() == ModelPart.class) {
         if (part.visible) {
            if (WholeModel.isOn()) {
               LateModels late = direct.uranium$late();
               WholeModel.Look look = WholeModel.of(part, late.upload());
               if (look != null) {
                  late.addModel(look, poses.last(), direct, mapping, light, overlay, color);
                  return true;
               }
            }

            LateParts parts = direct.uranium$late().parts();
            parts.builder = builder;
            parts.target = direct;
            parts.mapping = mapping;
            parts.light = light;
            parts.overlay = overlay;
            parts.color = color;
            parts.parent = parts.late.addPose(poses.last());
            parts.depth++;
            parts.accept(part);
            parts.depth--;
         }

         return true;
      } else {
         return false;
      }
   }

   public void accept(ModelPart part) {
      if (part.getClass() != ModelPart.class) {
         this.leaveTo(part);
      } else {
         LateParts.Part inside = (LateParts.Part)(Object)part;
         List<Cube> cubes = inside.uranium$cubes();
         ModelPart[] children = inside.uranium$childArray();
         if (part.visible && (!cubes.isEmpty() || children.length != 0)) {
            int before = this.parent;
            int pose = this.late.addPose(before, part);
            if (!part.skipDraw && !cubes.isEmpty()) {
               CubeVertices[] cached = inside.uranium$cubeVertices();
               if (cached != null) {
                  this.late.addBoxes(cached, inside.uranium$cubeVertexCount(), this.target, this.mapping, this.light, this.overlay, this.color);
               } else {
                  inside.uranium$compile(this.late.poseNow(pose), this.builder, this.light, this.overlay, this.color);
               }
            }

            if (children.length > 0) {
               this.parent = pose;

               for (int i = 0; i < children.length; i++) {
                  this.accept(children[i]);
               }

               this.parent = before;
            }
         }
      }
   }

   private void leaveTo(ModelPart part) {
      VertexConsumer builder = this.builder;
      DirectVertices target = this.target;
      UvMapping mapping = this.mapping;
      int light = this.light;
      int overlay = this.overlay;
      int color = this.color;
      int parent = this.parent;
      PoseStack poses = new PoseStack();
      poses.last().set(this.late.poseNow(parent));
      part.render(poses, builder, light, overlay, color);
      this.builder = builder;
      this.target = target;
      this.mapping = mapping;
      this.light = light;
      this.overlay = overlay;
      this.color = color;
      this.parent = parent;
   }

   public interface Part {
      List<Cube> uranium$cubes();

      Map<String, ModelPart> uranium$children();

      ModelPart[] uranium$childArray();

      CubeVertices @Nullable [] uranium$cubeVertices();

      int uranium$cubeVertexCount();

      @Nullable WholeModel uranium$whole();

      void uranium$setWhole(WholeModel model);

      void uranium$compile(Pose var1, VertexConsumer var2, int var3, int var4, int var5);
   }
}
