package dev.uranium.client.mixin.chunks.visibility;

import dev.uranium.client.mesh.SectionVisibility;
import dev.uranium.compat.StandsInFor;
import java.util.BitSet;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@StandsInFor("net.minecraft.client.renderer.chunk.VisGraph.*")
@Mixin(VisGraph.class)
abstract class VisGraphMixin {
	@Unique
	private static final ThreadLocal<SectionVisibility> URANIUM$PER_THREAD = ThreadLocal.withInitial(SectionVisibility::new);

	/** Below this many opaque blocks vanilla assumes everything can see everything. */
	@Unique
	private static final int URANIUM$MIN_OPAQUE = 256;

	@Shadow
	@Final
	private BitSet bitSet;

	@Shadow
	private int empty;

	@Inject(method = "resolve", at = @At("HEAD"), cancellable = true)
	private void uranium$resolveByRows(CallbackInfoReturnable<VisibilitySet> cir) {
		if (4096 - this.empty >= URANIUM$MIN_OPAQUE && this.empty != 0) {
			VisibilitySet result = new VisibilitySet();
			URANIUM$PER_THREAD.get().resolve(this.bitSet, result::add);
			cir.setReturnValue(result);
		}
	}
}
