package dev.uranium.world;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.AxisCycle;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.OffsetDoubleList;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A full block somewhere in the world, by far the most common thing to bump into. The game describes it with a grid and three
 * lists of coordinates and searches through those. Here the same comparisons are made directly on the six sides.
 */
public final class MovedBlock extends VoxelShape {
	private static final DiscreteVoxelShape ONE_CELL = oneCell();
	private static final double EPSILON = 1.0E-7;

	private final double x;
	private final double y;
	private final double z;

	/** The same shape as {@code Shapes.block().move(x, y, z)}. */
	public MovedBlock(double x, double y, double z) {
		super(ONE_CELL);
		this.x = x;
		this.y = y;
		this.z = z;
	}

	private static DiscreteVoxelShape oneCell() {
		DiscreteVoxelShape shape = new BitSetDiscreteVoxelShape(1, 1, 1);
		shape.fill(0, 0, 0);
		return shape;
	}

	private double offset(Axis axis) {
		return switch (axis) {
			case X -> this.x;
			case Y -> this.y;
			case Z -> this.z;
		};
	}

	@Override
	public DoubleList getCoords(Axis axis) {
		return new OffsetDoubleList(Shapes.block().getCoords(axis), this.offset(axis));
	}

	@Override
	protected double get(Axis axis, int i) {
		// Any other index is an error in the game too, and it has a message for that.
		return i == 0 ? 0.0 + this.offset(axis) : i == 1 ? 1.0 + this.offset(axis) : super.get(axis, i);
	}

	@Override
	public double min(Axis axis) {
		return 0.0 + this.offset(axis);
	}

	@Override
	public double max(Axis axis) {
		return 1.0 + this.offset(axis);
	}

	@Override
	public boolean isEmpty() {
		return false;
	}

	/** -1 before the block, 0 inside, 1 behind it. */
	@Override
	protected int findIndex(Axis axis, double coord) {
		return coord < this.min(axis) ? -1 : coord < this.max(axis) ? 0 : 1;
	}

	@Override
	protected double collideX(AxisCycle transform, AABB moving, double distance) {
		if (Math.abs(distance) < EPSILON) {
			return 0.0;
		}

		AxisCycle inverse = transform.inverse();
		Axis along = inverse.cycle(Axis.X);
		if (distance > 0.0) {
			double front = moving.max(along);
			if (front - EPSILON < this.min(along) && this.isInTheWay(inverse, moving)) {
				double room = this.min(along) - front;
				return room >= -EPSILON ? Math.min(distance, room) : distance;
			}
		} else if (distance < 0.0) {
			double front = moving.min(along);
			if (this.findIndex(along, front + EPSILON) == 1 && this.isInTheWay(inverse, moving)) {
				double room = this.max(along) - front;
				return room <= EPSILON ? Math.max(distance, room) : distance;
			}
		}

		return distance;
	}

	/** Whether the box overlaps this block on both axes across the movement. */
	private boolean isInTheWay(AxisCycle inverse, AABB moving) {
		return this.overlaps(inverse.cycle(Axis.Y), moving) && this.overlaps(inverse.cycle(Axis.Z), moving);
	}

	private boolean overlaps(Axis axis, AABB moving) {
		return moving.min(axis) + EPSILON < this.max(axis) && !(moving.max(axis) - EPSILON < this.min(axis));
	}
}
