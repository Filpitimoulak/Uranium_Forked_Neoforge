package dev.uranium.generation.water;

/**
 * Underground, every place belongs to the closest of the pools around it, which decides how high the water stands there. The game
 * looks at twelve pools for each block. Up and down a column only the height changes, so the rest is kept here.
 */
public final class NearbyPools {
	public static final int COUNT = 12;
	private static final int ORDER = 15;

	private final int[] slots = new int[COUNT];
	/** How far away each pool is without the height, squared. */
	private final int[] aside = new int[COUNT];
	private final int[] heights = new int[COUNT];
	private boolean ready;
	private int x;
	private int z;
	private int row;

	/** The distance and the number of the closest pools in one, so that the smallest is the closest. */
	private int first;
	private int second;
	private int third;
	private int fourth;

	/** Whether the pools for this part of a column are in here. */
	public boolean isFor(int x, int row, int z) {
		return this.ready && this.x == x && this.z == z && this.row == row;
	}

	/** Has to be followed by all twelve pools. */
	public void start(int x, int row, int z) {
		this.ready = true;
		this.x = x;
		this.z = z;
		this.row = row;
	}

	/**
	 * @param number from 0 to 11, in the order in which the game goes through them
	 * @param slot   where the game keeps what it knows about the pool
	 */
	public void put(int number, int slot, int x, int y, int z) {
		int sideX = x - this.x;
		int sideZ = z - this.z;
		this.slots[number] = slot;
		this.aside[number] = sideX * sideX + sideZ * sideZ;
		this.heights[number] = y;
	}

	/** If two pools are equally far away, the later one counts as closer, as in the game. */
	private int rank(int number, int y) {
		int up = this.heights[number] - y;
		return this.aside[number] + up * up << 4 | ORDER - number;
	}

	/** Finds the closest two pools. */
	public void findTwo(int y) {
		int first = Integer.MAX_VALUE;
		int second = Integer.MAX_VALUE;
		for (int i = 0; i < COUNT; i++) {
			int next = this.rank(i, y);
			second = Math.min(second, Math.max(first, next));
			first = Math.min(first, next);
		}

		this.first = first;
		this.second = second;
	}

	/** Finds the third and fourth closest. */
	public void findMore(int y) {
		int third = Integer.MAX_VALUE;
		int fourth = Integer.MAX_VALUE;
		for (int i = 0; i < COUNT; i++) {
			int next = this.rank(i, y);
			if (next > this.second) {
				fourth = Math.min(fourth, Math.max(third, next));
				third = Math.min(third, next);
			}
		}

		this.third = third;
		this.fourth = fourth;
	}

	private int slot(int rank) {
		return this.slots[ORDER - (rank & ORDER)];
	}

	public int first() {
		return this.slot(this.first);
	}

	public int second() {
		return this.slot(this.second);
	}

	public int third() {
		return this.slot(this.third);
	}

	public int fourth() {
		return this.slot(this.fourth);
	}

	public int firstDistance() {
		return this.first >> 4;
	}

	public int secondDistance() {
		return this.second >> 4;
	}

	public int thirdDistance() {
		return this.third >> 4;
	}

	public int fourthDistance() {
		return this.fourth >> 4;
	}
}
