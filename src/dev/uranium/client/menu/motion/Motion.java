package dev.uranium.client.menu.motion;

/**
 * Every movement of the menus as a plain function. Times are seconds of real time, never game ticks. Distances are GUI pixels.
 */
public final class Motion {
	/** Use this for "long ago": everything has come to rest. */
	public static final double LONG_AGO = 9;
	/** One frame never counts for more than this, so that a hitch does not make things jump. */
	public static final double LONGEST_STEP = 0.05;

	private Motion() {
	}

	public static double clamp01(double value) {
		return Math.min(1, Math.max(0, value));
	}

	public static double mod(double a, double b) {
		return ((a % b) + b) % b;
	}

	/** Looks random, but is the same every time. From 0 to 1. */
	public static double hash(double n) {
		double x = Math.sin(n * 127.1 + 11.7) * 43758.5453;
		return x - Math.floor(x);
	}

	// Focus light

	/** The light of a widget one frame later. It comes at 18 per second and goes at 52. */
	public static double stepLight(double light, boolean focused, double seconds, boolean motion) {
		double target = focused ? 1 : 0;
		return motion ? light + (target - light) * Math.min(1, seconds * (focused ? 18 : 52)) : target;
	}

	// Selection dots

	private static final double DOT_FLIGHT = 0.15;
	private static final double DOT_BOUNCE = 0.08;
	private static final double DOT_BOUNCE_HEIGHT = 2.4;
	private static final double DOT_DRIFT = 14;

	/** How far a dot has come, from 0 to 1. */
	public static double dotEase(double sinceFocus) {
		double p = clamp01(sinceFocus / DOT_FLIGHT);
		return 0.5 * p * p * (3 - 2 * p) + 0.5 * (1 - (1 - p) * (1 - p));
	}

	private static double dotBounce(double sinceFocus) {
		double landed = sinceFocus - DOT_FLIGHT;
		return landed > 0 && landed < DOT_BOUNCE ? Math.sin(landed / DOT_BOUNCE * Math.PI) * DOT_BOUNCE_HEIGHT : 0;
	}

	/** Where a dot is, seen from where it rests. Side is -1 for the left dot and 1 for the right one. */
	public static double dotOffset(double sinceFocus, int side, double travel) {
		return side * ((1 - dotEase(sinceFocus)) * travel - dotBounce(sinceFocus));
	}

	public static double dotAlpha(double sinceFocus) {
		return clamp01(clamp01(sinceFocus / DOT_FLIGHT) * 5);
	}

	/** Length of the trail behind a dot. It has a square every two pixels. */
	public static int dotTrail(double sinceFocus, double travel) {
		return (int) Math.floor((1 - dotEase(sinceFocus)) * travel * 0.34 + 0.5);
	}

	public static double dotTrailAlpha(int distance, int trail, double alpha) {
		return (1 - distance / (trail + 2.0)) * 0.75 * alpha;
	}

	/** White flash when a dot has arrived. */
	public static double dotFlash(double sinceFocus) {
		double landed = sinceFocus - DOT_FLIGHT;
		return landed > 0 ? Math.exp(-landed * 10) : 0;
	}

	/** The dot of a widget that has just lost the focus, tied to the light that is left. */
	public static double dotLeaveOffset(double light, int side) {
		return side * (1 - light) * DOT_DRIFT;
	}

	// A screen opens

	/** Seconds since widget number i lit up. Negative while it is still dark. */
	public static double ignition(double age, int i, int count) {
		return age - 0.05 - i * Math.min(0.022, 0.3 / count);
	}

	/** How white a label is: just lit, just focused or just changed. */
	public static double heat(double ignition, boolean focused, double sinceFocus, double sinceChange) {
		double lit = ignition < 0 ? 0 : Math.exp(-ignition * 7) * 0.9;
		return Math.max(Math.max(lit, focused ? 1 - sinceFocus * 2.4 : 0), 1 - sinceChange * 3);
	}

	/** Brightness of a letter of the title. Up to 1 it goes from dark to green, above that from green to white. */
	public static double titleLevel(double age, int i) {
		double lit = age - 0.08 - i * 0.045;
		return lit < 0 ? 0.2 : 0.9 + 1.1 * Math.exp(-lit * 4.5);
	}

	/** Where the particle on the title is, counted in letters. It runs from 0 to seven letters beyond the end. */
	public static double titleRunner(double age) {
		return (age - 0.08) / 0.045;
	}

	public static final int TITLE_RUNNER_OVERSHOOT = 7;

	public static double titleRunnerAlpha(double position, int letters) {
		return position < letters ? 1 : 1 - (position - letters) / TITLE_RUNNER_OVERSHOOT;
	}

	/** White shimmer that runs along the lit cells of a slider when a screen opens. */
	public static double sliderShimmer(double ignition, int cell) {
		return ignition > 0 ? Math.exp(-Math.abs(ignition * 70 - cell * 2) * 0.35) : 0;
	}

	// The logo: a chain reaction every six seconds

	public static final double LOGO_LOOP = 6;
	public static final double LOGO_FIRST_HIT = 0.7;
	public static final double LOGO_LETTER_GAP = 0.17;
	public static final double LOGO_SPARK_LIFE = 1.5;
	private static final int LOGO_LAST_LETTER = 6;

	public static double logoTime(double time) {
		return mod(time, LOGO_LOOP);
	}

	/** When the reaction reaches a letter. */
	public static double logoHit(int letter) {
		return LOGO_FIRST_HIT + letter * LOGO_LETTER_GAP;
	}

	public static double logoLevel(double loopTime, int letter) {
		double since = mod(loopTime - logoHit(letter), LOGO_LOOP);
		return 0.3 + 0.72 * Math.exp(-Math.max(0, since - 0.5) * 0.55) + 1.15 * Math.exp(-since * 5.5);
	}

	/** The neutron that flies in from the left. */
	public static double neutronX(double loopTime, double logoX) {
		double p = loopTime / LOGO_FIRST_HIT;
		double from = Math.max(-logoX, -230);
		return logoX + from - from * p * p * (0.4 + 0.6 * p);
	}

	public static double neutronAlpha(double loopTime) {
		return clamp01(loopTime / LOGO_FIRST_HIT * 4);
	}

	public static final int NEUTRON_TAIL = 22;

	public static double neutronTailAlpha(int square, double loopTime) {
		return (1 - square / 23.0) * 0.7 * neutronAlpha(loopTime);
	}

	public static int logoSparks(int letter) {
		return letter == LOGO_LAST_LETTER ? 16 : 6;
	}

	/** Direction of a spark. The last letter throws its sparks to the right, the others up and down. */
	private static double logoSparkAngle(int letter, int spark) {
		double h = hash(letter * 31 + spark);
		return letter == LOGO_LAST_LETTER ? (h - 0.5) * 2.5 : (spark % 2 == 1 ? 1 : -1) * (1.05 + h * 1.05);
	}

	private static double logoSparkDistance(int letter, int spark, double sinceHit) {
		return (letter == LOGO_LAST_LETTER ? 70 : 34) * (0.5 + hash(letter * 17 + spark + 3)) * (1 - Math.exp(-sinceHit * 2.6));
	}

	/** Seen from the middle of the letter. */
	public static double logoSparkX(int letter, int spark, double sinceHit) {
		boolean last = letter == LOGO_LAST_LETTER;
		return (last ? 8 : 0) + Math.cos(logoSparkAngle(letter, spark)) * logoSparkDistance(letter, spark, sinceHit) * (last ? 1.5 : 1);
	}

	/** Seen from the middle of the logo. */
	public static double logoSparkY(int letter, int spark, double sinceHit) {
		return Math.sin(logoSparkAngle(letter, spark)) * (logoSparkDistance(letter, spark, sinceHit) + (letter == LOGO_LAST_LETTER ? 0 : 12));
	}

	public static double logoSparkAlpha(double sinceHit) {
		return Math.pow(1 - sinceHit / LOGO_SPARK_LIFE, 1.6);
	}

	public static int logoSparkSize(double sinceHit) {
		return sinceHit < 0.35 ? 3 : sinceHit < 0.8 ? 2 : 1;
	}

	public static boolean logoSparkIsWhite(double sinceHit) {
		return sinceHit < 0.25;
	}

	public static boolean logoSparkGlows(int letter, int spark) {
		return letter == LOGO_LAST_LETTER && spark % 4 == 0;
	}

	// Lists

	private static final int[] PICTURE_BLOCKS = {10, 5, 3, 1};
	private static final double PICTURE_STEP = 0.045;

	/** The picture of a world gets sharp in steps. This is the size of its blocks. */
	public static int pictureBlock(double sinceChosen) {
		return PICTURE_BLOCKS[(int) Math.min(PICTURE_BLOCKS.length - 1, sinceChosen / PICTURE_STEP)];
	}

	/** How many of the five bars are lit. */
	public static int pingBars(long milliseconds) {
		return milliseconds <= 0 ? 0 : milliseconds < 50 ? 5 : milliseconds < 100 ? 4 : milliseconds < 150 ? 3 : milliseconds < 250 ? 2 : 1;
	}

	/** A bar runs through the row for this long at least, so that a quick answer does not flicker. */
	public static final double PING_SCAN = 0.7;
	/** The bars are pale for this long after an answer. */
	public static final double PING_PALE = 0.3;

	public static double pingRowTime(double sinceRefresh, int row) {
		return sinceRefresh - row * 0.12;
	}

	public static int pingRunner(double time, int row) {
		return (int) mod(Math.floor(time * 12 + row), 5);
	}

	// Loading a world: 15 by 15 chunks that light up from the middle

	/** Above 0 the cell is lit. */
	public static double chunkCell(double progress, int i, int j) {
		return progress * 1.17 - (Math.hypot(i - 7, j - 7) / 10.6 + hash(i * 3 + j * 41) * 0.16);
	}

	public static boolean chunkCellIsDark(int i, int j) {
		return hash(i + j * 17) > 0.55;
	}

	// The figure on the skin screens

	public static double figureTurn(boolean showBack, double time, boolean motion) {
		return (showBack ? Math.PI - 0.55 : 0.5) + (motion ? Math.sin(time * 0.6) * 0.16 : 0);
	}

	public static double capeAngle(double time, boolean motion) {
		return 0.13 + (motion ? 0.035 * Math.sin(time * 1.3) : 0);
	}
}
