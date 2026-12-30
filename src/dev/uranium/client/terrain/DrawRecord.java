package dev.uranium.client.terrain;

import java.util.List;

/**
 * Everything needed to draw one chunk section, packed into one array. All visible sections are gone through in every frame, and most
 * of that time is spent waiting for memory. In here everything about a section lies side by side.
 */
final class DrawRecord {
	/** For sections with nothing to draw. Compared by identity, so nobody has to look into it. */
	static final int[] NOTHING = {};

	/** Which numbering of the buffers the record uses. See {@link DrawCollector#epoch}. */
	static final int EPOCH = 0;
	static final int X = 1;
	static final int Y = 2;
	static final int Z = 3;
	/** The end of the first draw's part and so on, up to the end of the array. */
	static final int FIRST_DRAW = 4;

	/** The number of the layer in the lowest two bits, and the two flags. */
	static final int KIND = 0;
	static final int LAYER = 3;
	static final int SORTED = 4;
	static final int OWN_INDICES = 8;
	/** The number of the buffers it is drawn from. */
	static final int BUFFERS = 1;
	static final int VERTEX_START = 2;
	static final int BAKED_FACE_START = 3;
	static final int INDEX_COUNT = 4;
	static final int FIRST_INDEX = 5;
	/** With {@link #SORTED}, {@code FaceGroups.COUNT + 1} numbers follow: where each group of faces starts. */
	static final int GROUPS = 6;

	private DrawRecord() {
	}

	static int[] pack(int epoch, int x, int y, int z, List<SectionLayerDraw> draws, int[] buffers) {
		int size = FIRST_DRAW;
		for (SectionLayerDraw draw : draws) {
			size += size(draw);
		}

		int[] record = new int[size];
		record[EPOCH] = epoch;
		record[X] = x;
		record[Y] = y;
		record[Z] = z;
		int at = FIRST_DRAW;
		for (int i = 0; i < draws.size(); i++) {
			SectionLayerDraw draw = draws.get(i);
			int[] groups = draw.faceGroups();
			record[at + KIND] = draw.layer().ordinal() | (groups == null ? 0 : SORTED) | (draw.indexBuffer() == null ? 0 : OWN_INDICES);
			record[at + BUFFERS] = buffers[i];
			record[at + VERTEX_START] = draw.vertexStart();
			record[at + BAKED_FACE_START] = draw.bakedFaceStart();
			record[at + INDEX_COUNT] = draw.indexCount();
			record[at + FIRST_INDEX] = draw.firstIndex();
			if (groups != null) {
				System.arraycopy(groups, 0, record, at + GROUPS, FaceGroups.COUNT + 1);
			}

			at += size(draw);
		}

		return record;
	}

	private static int size(SectionLayerDraw draw) {
		return draw.faceGroups() == null ? GROUPS : GROUPS + FaceGroups.COUNT + 1;
	}
}
