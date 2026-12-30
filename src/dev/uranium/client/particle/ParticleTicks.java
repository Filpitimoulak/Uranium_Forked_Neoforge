package dev.uranium.client.particle;

import dev.uranium.client.thread.Helpers;
import dev.uranium.compat.Additions;
import java.util.Arrays;
import java.util.Queue;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.particle.Particle;

/**
 * Lets several threads move a tick's particles. That is only done with kinds that change nothing but themselves. Each has random
 * numbers of its own, and the world stands still meanwhile, so it makes no difference which one comes first.
 */
public final class ParticleTicks implements Helpers.Work {
	private static final int STRETCH = 256;
	/** About how long one thread needs for a particle that has nothing but air around it. */
	private static final int NANOS = 150;
	private static final String PACKAGE = "net.minecraft.client.particle";
	/** The game's kinds that move in their own way without adding other particles, playing sounds or the like. Checked by reading them. */
	private static final Set<String> KEEP_TO_THEMSELVES = Set.of(
			"Particle", "BaseAshSmokeParticle", "CampfireSmokeParticle", "CritParticle", "DustParticleBase", "EndRodParticle", "ExplodeParticle", "FallingDustParticle",
			"FallingParticle", "FlameParticle", "PortalParticle", "ReversePortalParticle", "SimpleAnimatedParticle", "SnowflakeParticle", "WaterDropParticle",
			"SuspendedTownParticle", "GlowParticle", "SquidInkParticle", "BubbleParticle", "BubblePopParticle", "DragonBreathParticle", "EmissiveRisingParticle",
			"FlyTowardsPositionParticle", "AttackSweepParticle", "HugeExplosionParticle", "DustPlumeParticle");
	private static final ClassValue<Boolean> ALONE = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> kind) {
			for (Class<?> type = kind; type != Object.class; type = type.getSuperclass()) {
				boolean known = KEEP_TO_THEMSELVES.contains(type.getSimpleName()) || !movesInItsOwnWay(type);
				if (!type.getPackageName().equals(PACKAGE) || !known || Additions.byOthers(type)) {
					return false;
				}
			}

			return true;
		}
	};

	private Particle[] particles = new Particle[0];
	private int count;
	private Consumer<Particle> tick;

	private static boolean movesInItsOwnWay(Class<?> type) {
		try {
			return Arrays.stream(type.getDeclaredMethods()).anyMatch(method -> method.getName().equals("tick") || method.getName().equals("move") || method.getName().equals("remove"));
		} catch (LinkageError e) {
			return true;
		}
	}

	/** Whether {@link #run} takes care of particles of this kind. */
	public static boolean areAlone(Class<?> kind) {
		return ALONE.get(kind);
	}

	/** Gives false if there are too few for it to be worth it. Then nothing has happened. */
	public boolean run(Queue<? extends Particle> queue, Consumer<Particle> tick) {
		int count = queue.size();
		if (!Helpers.areWorthIt((long) count * NANOS)) {
			return false;
		}

		this.particles = queue.toArray(this.particles);
		this.count = count;
		this.tick = tick;
		try {
			Helpers.run((count + STRETCH - 1) / STRETCH, (long) count * NANOS, this);
		} finally {
			Arrays.fill(this.particles, 0, count, null);
		}

		return true;
	}

	@Override
	public void run(int piece, int worker) {
		for (int i = piece * STRETCH; i < Math.min(this.count, (piece + 1) * STRETCH); i++) {
			Particle particle = this.particles[i];
			if (ALONE.get(particle.getClass())) {
				this.tick.accept(particle);
			}
		}
	}
}
