package dev.uranium.client.mixin.entities.items;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.uranium.client.vertex.DirectVertices;
import dev.uranium.client.vertex.ItemFaces;
import dev.uranium.client.vertex.LateModels;
import dev.uranium.compat.StandsInFor;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemFeatureRenderer.class)
@StandsInFor(value = {
		"net.minecraft.client.renderer.feature.ItemFeatureRenderer.getLayerColorSafe",
		"com.mojang.blaze3d.vertex.VertexConsumer.putBakedQuad"
}, middleOf = "net.minecraft.client.renderer.feature.ItemFeatureRenderer.prepareMainSubmit")
abstract class ItemFeatureRendererMixin {
	/** Faces that are already written or noted down don't have to be gone through. */
	@WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
	private Iterator<BakedQuad> uranium$writeTogether(List<BakedQuad> quads, Operation<Iterator<BakedQuad>> original, ItemFeatureRenderer.Submit submit) {
		ItemFaces faces = submit.foilType() == ItemStackRenderState.FoilType.SPECIAL ? null : ItemFaces.of(quads);
		if (faces == null) {
			return original.call(quads);
		}

		boolean glint = submit.foilType() == ItemStackRenderState.FoilType.STANDARD;
		int done = 0;
		LateModels last = null;
		for (ItemFaces.Slice slice : faces.slices()) {
			RenderType renderType = slice.renderType(glint);
			if (!renderType.canConsolidateConsecutiveGeometry()
					|| !(((RenderTypeFeatureRendererAccessor) this).uranium$getVertexBuilder(renderType) instanceof DirectVertices target)
					|| !target.uranium$accepts(DefaultVertexFormat.ENTITY)) {
				return original.call(quads.subList(done, quads.size()));
			}

			LateModels late = target.uranium$late();
			if (late == null) {
				slice.write(submit.pose(), target, submit.tintLayers(), submit.lightCoords(), submit.overlayCoords());
			} else {
				if (late != last) {
					late.addPose(submit.pose());
					last = late;
				}

				late.add(slice, target, submit.tintLayers(), submit.lightCoords(), submit.overlayCoords());
			}

			done += slice.faceCount();
		}

		return Collections.emptyIterator();
	}
}
