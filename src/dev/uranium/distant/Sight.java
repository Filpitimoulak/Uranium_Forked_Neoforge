package dev.uranium.distant;

import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * What the camera really has in view, however far away. The game itself always asks for at least the usual angle, also through a zoom,
 * and it gets lost in rounding far away.
 */
public final class Sight {
	public static final int SIDES = 4;

	/** The four sides of the view, each as a direction that points inwards. */
	private final double[] sides = new double[3 * SIDES];

	/**
	 * @param matrix from the direction seen from the camera to the screen
	 * @param wider  1 for exactly the screen, 1.2 for a fifth more in each direction
	 */
	public Sight(Matrix4fc matrix, double wider) {
		Vector4f end = matrix.getRow(3, new Vector4f());
		Vector4f row = new Vector4f();
		for (int side = 0; side < 4; side++) {
			matrix.getRow(side >> 1, row);
			double sign = (side & 1) == 0 ? 1 : -1;
			double x = end.x * wider + sign * row.x;
			double y = end.y * wider + sign * row.y;
			double z = end.z * wider + sign * row.z;
			double length = Math.sqrt(x * x + y * y + z * z);
			this.sides[side * 3] = x / length;
			this.sides[side * 3 + 1] = y / length;
			this.sides[side * 3 + 2] = z / length;
		}
	}

	public double x(int side) {
		return this.sides[side * 3];
	}

	public double y(int side) {
		return this.sides[side * 3 + 1];
	}

	public double z(int side) {
		return this.sides[side * 3 + 2];
	}

	/** Whether any part of this box may be in view. All of it is measured from the camera. */
	public boolean canSee(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		for (int i = 0; i < 12; i += 3) {
			double x = this.sides[i];
			double y = this.sides[i + 1];
			double z = this.sides[i + 2];
			if (x * (x > 0 ? maxX : minX) + y * (y > 0 ? maxY : minY) + z * (z > 0 ? maxZ : minZ) < 0) {
				return false;
			}
		}

		return true;
	}
}
