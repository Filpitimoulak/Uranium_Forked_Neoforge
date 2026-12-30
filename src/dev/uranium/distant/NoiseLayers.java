package dev.uranium.distant;

import net.minecraft.world.level.levelgen.synth.Noise;
import net.minecraft.world.level.levelgen.synth.NoiseStack;

/**
 * Several layers of noise, each half as wide and half as strong as the one before. The strongest come first, so that it is often
 * clear after a few of them where the sum will end up.
 */
record NoiseLayers(Noise[] noise, double[] wide, double[] tall, float[] strength, float all) {
	/**
	 * @param count   how many layers the stack has, finest first
	 * @param leftOut how many of the finest to leave out
	 * @param sum     how strong all of them are together
	 */
	static NoiseLayers of(NoiseStack stack, int count, int leftOut, double sum, double wide, double tall) {
		int size = count - leftOut;
		float[] strength = new float[size];
		float all = 0;
		Noise[] noise = new Noise[size];
		double[] wider = new double[size];
		double[] taller = new double[size];
		for (int i = 0; i < size; i++) {
			int layer = count - 1 - i;
			noise[i] = stack.getLayer(layer);
			wider[i] = wide * Math.pow(0.5, layer);
			taller[i] = tall * Math.pow(0.5, layer);
			strength[i] = (float) (sum / (Math.pow(2, count) - 1) * Math.pow(2, layer));
			all += strength[i];
		}

		return new NoiseLayers(noise, wider, taller, strength, all);
	}

	/** The start value plus all layers. It stops early once the result is sure to stay below or above these limits. */
	float add(float start, float lowest, float highest, int x, int y, int z) {
		float value = start;
		float rest = this.all;
		for (int i = 0; i < this.noise.length; i++) {
			if (value + rest <= lowest || value - rest >= highest) {
				return value;
			}

			value += this.strength[i] * this.noise[i].get(x * this.wide[i], y * this.tall[i], z * this.wide[i]);
			rest -= this.strength[i];
		}

		return value;
	}
}
