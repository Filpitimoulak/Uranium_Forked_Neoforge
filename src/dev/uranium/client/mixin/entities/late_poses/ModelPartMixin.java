package dev.uranium.client.mixin.entities.late_poses;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.uranium.client.vertex.CubeVertices;
import dev.uranium.client.vertex.LateParts;
import dev.uranium.client.vertex.WholeModel;
import dev.uranium.compat.StandsInFor;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ModelPart.class)
@StandsInFor({"net.minecraft.client.model.geom.ModelPart.render", "net.minecraft.client.model.geom.ModelPart.translateAndRotate"})
abstract class ModelPartMixin implements LateParts.Part {
   @Unique
   private static final ModelPart[] uranium$NO_CHILDREN = new ModelPart[0];
   @Shadow
   @Final
   private List<Cube> cubes;
   @Shadow
   @Final
   private Map<String, ModelPart> children;
   @Unique
   private ModelPart @Nullable [] uranium$childArray;
   @Unique
   private int uranium$childUses;
   @Unique
   private CubeVertices @Nullable [] uranium$cubeVertices;
   @Unique
   private int uranium$cubeVertexCount;
   @Unique
   private int uranium$cubeUses;
   @Unique
   private @Nullable WholeModel uranium$whole;

   @Shadow
   private void compile(Pose pose, VertexConsumer builder, int light, int overlay, int color) {
      throw new AssertionError();
   }

   @WrapMethod(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V")
   private void uranium$noteDownPoses(PoseStack poses, VertexConsumer builder, int light, int overlay, int color, Operation<Void> original) {
      if (!LateParts.add((ModelPart)(Object)this, poses, builder, light, overlay, color)) {
         original.call(new Object[]{poses, builder, light, overlay, color});
      }
   }

   @Override
   public List<Cube> uranium$cubes() {
      return this.cubes;
   }

   @Override
   public Map<String, ModelPart> uranium$children() {
      return this.children;
   }

   @Override
   public ModelPart[] uranium$childArray() {
      ModelPart[] cached = this.uranium$childArray;
      int size = this.children.size();
      if (cached == null || cached.length != size || size != 0 && (++this.uranium$childUses & 63) == 0) {
         cached = size == 0 ? uranium$NO_CHILDREN : this.children.values().toArray(new ModelPart[size]);
         this.uranium$childArray = cached;
      }

      return cached;
   }

   @Override
   public CubeVertices @Nullable [] uranium$cubeVertices() {
      int uses = this.uranium$cubeUses++;
      if (uses < 8 || (uses & 63) == 0 || this.uranium$cubeVertices != null && this.uranium$cubeVertices.length != this.cubes.size()) {
         if (!CubeVertices.haveAll(this.cubes)) {
            this.uranium$cubeVertices = null;
            this.uranium$cubeVertexCount = 0;
            return null;
         }

         int size = this.cubes.size();
         CubeVertices[] boxes = this.uranium$cubeVertices;
         if (boxes == null || boxes.length != size) {
            boxes = new CubeVertices[size];
            this.uranium$cubeVertices = boxes;
         }

         int total = 0;

         for (int i = 0; i < size; i++) {
            CubeVertices vertices = ((CubeVertices.Holder)this.cubes.get(i)).uranium$vertices();
            boxes[i] = vertices;
            total += vertices.vertexCount();
         }

         this.uranium$cubeVertexCount = total;
      }

      return this.uranium$cubeVertices;
   }

   @Override
   public @Nullable WholeModel uranium$whole() {
      return this.uranium$whole;
   }

   @Override
   public void uranium$setWhole(WholeModel model) {
      this.uranium$whole = model;
   }

   @Override
   public int uranium$cubeVertexCount() {
      return this.uranium$cubeVertexCount;
   }

   @Override
   public void uranium$compile(Pose pose, VertexConsumer builder, int light, int overlay, int color) {
      this.compile(pose, builder, light, overlay, color);
   }
}
