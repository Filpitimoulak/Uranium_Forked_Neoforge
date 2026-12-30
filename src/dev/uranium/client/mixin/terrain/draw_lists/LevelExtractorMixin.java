package dev.uranium.client.mixin.terrain.draw_lists;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.uranium.client.terrain.ChangeLog;
import dev.uranium.client.terrain.PickedSections;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game's own loops go on as before, but only see the sections they have something to do for. */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	@Shadow
	@Final
	private LevelRenderer levelRenderer;

	@Shadow
	private @Nullable SectionUpdateTracker sectionUpdateTracker;

	@Unique
	private final PickedSections uranium$withBlockEntities = new PickedSections(section -> !section.getSectionMesh().getRenderableBlockEntities().isEmpty());

	@Unique
	private final PickedSections uranium$dirty = new PickedSections(this::uranium$isDirty, ChangeLog.DIRTY, this::uranium$sectionOf);

	@Unique
	private @Nullable SectionUpdateTracker uranium$lastTracker;

	@Unique
	private boolean uranium$isDirty(RenderSection section) {
		SectionUpdateTracker.SectionDirtyState state = this.sectionUpdateTracker == null ? null : this.sectionUpdateTracker.getDirtyState(section.getSectionNode());
		return state != null && state.isDirty();
	}

	/** Null if it does not exist yet. Then it soon moves there, which is written down as well. */
	@Unique
	private @Nullable Object uranium$sectionOf(Object dirtyState) {
		ViewArea sections = this.levelRenderer.viewArea();
		return sections == null ? null : sections.getSections().getValue(((SectionUpdateTracker.SectionDirtyState) dirtyState).getSectionNode());
	}

	@Inject(method = "setLevel", at = @At("RETURN"))
	private void uranium$forget(@Nullable ClientLevel level, CallbackInfo ci) {
		this.uranium$withBlockEntities.forget();
		this.uranium$dirty.forget();
		this.uranium$lastTracker = null;
	}

	@WrapOperation(
			method = "extract",
			at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;")
	)
	private ObjectListIterator<RenderSection> uranium$onlyDirty(ObjectArrayList<RenderSection> visible, Operation<ObjectListIterator<RenderSection>> original) {
		if (this.sectionUpdateTracker != this.uranium$lastTracker) {
			// In a new one, everything is marked from the start.
			this.uranium$lastTracker = this.sectionUpdateTracker;
			this.uranium$dirty.forget();
		}

		return original.call(this.uranium$dirty.pick(visible.elements(), visible.size()));
	}

	@WrapOperation(
			method = "extractVisibleBlockEntities",
			at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;")
	)
	private ObjectListIterator<RenderSection> uranium$onlyWithBlockEntities(ObjectArrayList<RenderSection> visible, Operation<ObjectListIterator<RenderSection>> original) {
		return original.call(this.uranium$withBlockEntities.pick(visible.elements(), visible.size()));
	}
}
