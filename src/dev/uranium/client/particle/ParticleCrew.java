package dev.uranium.client.particle;

import dev.uranium.client.thread.Helpers;
import dev.uranium.compat.Additions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.jspecify.annotations.Nullable;

/**
 * Collects a frame's particles with several threads. Each takes a stretch of the queue, and the stretches are put together in
 * order, so the result is the same as if one thread had gone through all of them.
 */
public final class ParticleCrew implements Helpers.Work {
	private static final int STRETCH = 512;
	/**
	 * About how long one thread needs to collect a particle in a real frame, where little of it is left in the fast memory near the
	 * processor. Particles out of view hardly count: several threads would only wait for that memory together.
	 */
	private static final int NANOS_TO_CHECK = 10;
	private static final int NANOS_TO_COLLECT = 100;
	/** Whether particles of this kind are the game's alone. What other mods bring or add might not be made for several threads. */
	private static final ClassValue<Boolean> FROM_THE_GAME = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> kind) {
			for (Class<?> type = kind; type != SingleQuadParticle.class; type = type.getSuperclass()) {
				if (!type.getPackageName().equals("net.minecraft.client.particle") || Additions.byOthers(type)) {
					return false;
				}
			}

			return true;
		}
	};

	private final List<Stretch> stretches = new ArrayList<>();
	private SingleQuadParticle[] particles = new SingleQuadParticle[0];
	private int count;
	private ParticleRenderType type;
	private Frustum frustum;
	private Camera camera;
	private float partialTick;

	/** @param shown how many of the particles are in view, which nobody knows yet. The last frame's number is good enough. */
	public static long nanos(int count, int shown) {
		return (long) count * NANOS_TO_CHECK + (long) shown * NANOS_TO_COLLECT;
	}

	public void collect(Queue<SingleQuadParticle> queue, ParticleRenderType type, QuadParticleRenderState output, Frustum frustum, Camera camera, float partialTick, int shown) {
		this.particles = queue.toArray(this.particles);
		this.count = queue.size();
		this.type = type;
		this.frustum = frustum;
		this.camera = camera;
		this.partialTick = partialTick;
		int needed = (this.count + STRETCH - 1) / STRETCH;
		while (this.stretches.size() < needed) {
			this.stretches.add(new Stretch());
		}

		Helpers.run(needed, nanos(this.count, shown), this);
		for (int i = 0; i < needed; i++) {
			Stretch stretch = this.stretches.get(i);
			if (stretch.next < this.end(i)) {
				this.collect(stretch, this.end(i), true);
			}

			stretch.moveTo(output);
		}
	}

	private int end(int stretch) {
		return Math.min(this.count, (stretch + 1) * STRETCH);
	}

	@Override
	public void run(int piece, int worker) {
		Stretch stretch = this.stretches.get(piece);
		stretch.next = piece * STRETCH;
		this.collect(stretch, this.end(piece), false);
	}

	/** Goes on where the stretch was left, up to its end or to the first particle that only the render thread may touch. */
	private void collect(Stretch stretch, int end, boolean onRenderThread) {
		for (; stretch.next < end; stretch.next++) {
			SingleQuadParticle particle = this.particles[stretch.next];
			if (!onRenderThread && !FROM_THE_GAME.get(particle.getClass())) {
				return;
			}

			if (this.frustum.pointInFrustum(particle.x, particle.y, particle.z)) {
				try {
					particle.extract(stretch, this.camera, this.partialTick);
				} catch (Throwable e) {
					CrashReport report = CrashReport.forThrowable(e, "Rendering Particle");
					CrashReportCategory category = report.addCategory("Particle being rendered");
					category.setDetail("Particle", particle::toString);
					category.setDetail("Particle Type", this.type::toString);
					throw new ReportedException(report);
				}
			}
		}
	}

	/** What one stretch of the queue looks like, layer by layer. */
	private static final class Stretch extends QuadParticleRenderState {
		private static final int FLOATS = 12;
		private static final int INTS = 2;

		private int next;
		/** In the order they were first needed. */
		private SingleQuadParticle.Layer[] layers = new SingleQuadParticle.Layer[4];
		private Storage[] storages = new Storage[4];
		private int layerCount;
		private SingleQuadParticle.@Nullable Layer lastLayer;
		private @Nullable Storage lastStorage;

		@Override
		public void add(SingleQuadParticle.Layer layer, float x, float y, float z, float xRot, float yRot, float zRot, float wRot, float scale,
				float u0, float u1, float v0, float v1, int color, int light) {
			if (layer != this.lastLayer) {
				this.lastStorage = this.storageOf(layer);
				this.lastLayer = layer;
			}

			this.lastStorage.add(x, y, z, xRot, yRot, zRot, wRot, scale, u0, u1, v0, v1, color, light);
		}

		private Storage storageOf(SingleQuadParticle.Layer layer) {
			for (int i = 0; i < this.layerCount; i++) {
				if (this.layers[i].equals(layer)) {
					return this.storages[i];
				}
			}

			int at = this.layerCount++;
			if (at == this.layers.length) {
				this.layers = Arrays.copyOf(this.layers, at * 2);
				this.storages = Arrays.copyOf(this.storages, at * 2);
			}

			this.layers[at] = layer;
			if (this.storages[at] == null) {
				this.storages[at] = new Storage();
			}

			return this.storages[at];
		}

		private void moveTo(QuadParticleRenderState output) {
			for (int i = 0; i < this.layerCount; i++) {
				Storage from = this.storages[i];
				Storage to = output.particles.computeIfAbsent(this.layers[i], layer -> new Storage());
				int count = from.currentParticleIndex;
				while (to.currentParticleIndex + count > to.capacity) {
					to.grow();
				}

				System.arraycopy(from.floatValues, 0, to.floatValues, to.currentParticleIndex * FLOATS, count * FLOATS);
				System.arraycopy(from.intValues, 0, to.intValues, to.currentParticleIndex * INTS, count * INTS);
				to.currentParticleIndex += count;
				output.particleCount += count;
				from.clear();
			}

			this.layerCount = 0;
			this.lastLayer = null;
			this.lastStorage = null;
		}
	}
}
