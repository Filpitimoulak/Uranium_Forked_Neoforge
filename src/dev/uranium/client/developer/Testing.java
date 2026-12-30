package dev.uranium.client.developer;

/** Switches for looking for mistakes. None of them is saved, so after a restart everything looks as it should. */
public final class Testing {
	/** Everything behind the land gets this color, so that holes cannot hide. */
	private static boolean loudSky;
	/** Distant land gets one color for each size of its columns. */
	private static boolean showsDetail;
	/** No other distant land is chosen, no matter where the player goes. */
	private static boolean landStandsStill;

	private Testing() {
	}

	public static boolean isSkyLoud() {
		return loudSky;
	}

	public static void setSkyLoud(boolean loud) {
		loudSky = loud;
	}

	public static boolean showsDetail() {
		return showsDetail;
	}

	public static void showDetail(boolean show) {
		showsDetail = show;
	}

	public static boolean isLandStill() {
		return landStandsStill;
	}

	public static void holdLand(boolean still) {
		landStandsStill = still;
	}
}
