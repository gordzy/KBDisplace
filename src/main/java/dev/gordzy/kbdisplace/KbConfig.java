package dev.gordzy.kbdisplace;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Everything editable. Saved to config/kbdisplace.json. Positions are fractions of the screen (0..1). */
public final class KbConfig {
	public enum Format {
		ARROWS("0-180 with arrow"),
		UNDER_OVER("Under/over 180"),
		PLAIN("Plain number");

		public final String label;

		Format(String label) {
			this.label = label;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("kbdisplace.json");
	private static KbConfig instance = new KbConfig();

	// --- practice dummy ---
	public enum JumpMode {
		NEVER("Never"), OVER_BLOCKS("Over blocks"), ALWAYS("Always"), INTERVAL("Every few ticks");

		public final String label;

		JumpMode(String label) {
			this.label = label;
		}
	}

	/** Direction it runs, relative to the line from you to it. 0 = straight away, positive = your right, 180 = towards you. */
	public int npcAngle = 0;
	/** Blocks per second. 4.3 = walking, 5.6 = sprinting. */
	public float npcSpeed = 5.6f;
	public JumpMode npcJump = JumpMode.OVER_BLOCKS;
	/** Ticks between jumps in INTERVAL mode. */
	public int npcJumpInterval = 20;
	/** Wear your own skin instead of the default one. */
	public boolean npcSkinYours = false;

	// --- general ---
	public boolean enabled = true;
	/** Readout only: only count hits that carry bonus knockback (sprint hit or Knockback enchant). The spoof ignores this. */
	public boolean onlyBonusHits = true;
	/** A hit only counts as a displacement above this many degrees. 0 = everything counts. */
	public int minAngle = 35;

	// --- spoof ---
	/** The spoof itself. Toggled with the keybind (X by default). */
	public boolean spoofOn = false;
	/** Signed angle in degrees. Negative = left (red), positive = right (blue), 0 = straight. */
	public int spoofAngle = 0;
	/** Degrees per scroll notch. */
	public int scrollStep = 15;
	/**
	 * Off: scrolling past 180 carries on round to the other side (180 -> -165 with a 15 degree step).
	 * On: the angle stops at 180 each way.
	 */
	public boolean lock180 = false;

	// --- angle display (the "last hit" readout) ---
	public boolean showDisplay = true;
	public Format format = Format.ARROWS;
	public boolean colourByDirection = true;
	public String leftColor = "#FF5555";
	public String rightColor = "#4D8DFF";
	public String neutralColor = "#FFFFFF";
	public boolean showLabel = false;
	public String label = "Angle: ";
	public boolean shadow = true;
	public boolean background = false;
	public float dispX = 0.5f;
	public float dispY = 0.62f;
	public float dispScale = 1.0f;
	/** Seconds before the readout disappears. 0 = keep showing the last hit. */
	public int hideAfter = 0;

	// --- spoof arrow (turns to point the way your spoofed hits go; sits between hotbar and crosshair by default) ---
	public boolean showIcon = true;
	public boolean iconWhenOff = false;
	public float iconX = 0.5f;
	public float iconY = 0.78f;
	public float iconScale = 1.0f;

	// --- KB binds: press an input, attack with a preset angle ---
	public static final int TYPE_KEY = 0, TYPE_MOUSE = 1, TYPE_SCROLL_UP = 2, TYPE_SCROLL_DOWN = 3;
	public static final int MAX_BINDS = 6;

	/** An input: a key, mouse button or scroll direction, optionally with a second key held. */
	public static class Input {
		public int type = TYPE_SCROLL_UP;
		/** GLFW key code or mouse button (unused for scroll). */
		public int code = 0;
		/** Optional second key that must be held (GLFW key code), -1 = none. */
		public int mod = -1;

		public Input() {}

		public Input(int type) {
			this.type = type;
		}
	}

	public static class Bind extends Input {
		/** Signed degrees: negative = left, positive = right. */
		public int angle = -90;

		public Bind() {
			super(TYPE_SCROLL_DOWN);
		}
	}

	/** How the spoof angle is turned. Default is plain scroll; set e.g. Shift + scroll if scroll is used by a bind. */
	public Input turnRight = new Input(TYPE_SCROLL_UP);
	public Input turnLeft = new Input(TYPE_SCROLL_DOWN);
	/** Minimum time between scroll-bind hits, so one flick of the wheel doesn't hit several times. */
	public int scrollBindDelayMs = 500;

	public java.util.List<Bind> binds = new java.util.ArrayList<>();

	public static KbConfig get() {
		return instance;
	}

	public static void load() {
		try {
			if (Files.exists(FILE)) {
				KbConfig loaded = GSON.fromJson(Files.readString(FILE), KbConfig.class);
				if (loaded != null) instance = loaded;
			}
		} catch (Exception e) {
			System.err.println("[kbdisplace] could not read config, using defaults: " + e);
		}
		if (instance.format == null) instance.format = Format.ARROWS;
		if (instance.npcJump == null) instance.npcJump = JumpMode.OVER_BLOCKS;
		if (instance.binds == null) instance.binds = new java.util.ArrayList<>();
		if (instance.turnRight == null) instance.turnRight = new Input(TYPE_SCROLL_UP);
		if (instance.turnLeft == null) instance.turnLeft = new Input(TYPE_SCROLL_DOWN);
		save();
	}

	public static void save() {
		try {
			instance.clamp();
			Files.writeString(FILE, GSON.toJson(instance));
		} catch (Exception e) {
			System.err.println("[kbdisplace] could not save config: " + e);
		}
	}

	public void clamp() {
		spoofAngle = Math.max(-180, Math.min(180, spoofAngle));
		scrollStep = Math.max(1, Math.min(180, scrollStep));
		minAngle = Math.max(0, Math.min(180, minAngle));
		hideAfter = Math.max(0, Math.min(30, hideAfter));
		npcAngle = Math.max(-180, Math.min(180, npcAngle));
		npcSpeed = Math.max(0f, Math.min(15f, npcSpeed));
		npcJumpInterval = Math.max(2, Math.min(100, npcJumpInterval));
		dispScale = Math.max(0.25f, Math.min(6f, dispScale));
		iconScale = Math.max(0.25f, Math.min(6f, iconScale));
		iconX = Math.max(0f, Math.min(1f, iconX));
		iconY = Math.max(0f, Math.min(1f, iconY));
		scrollBindDelayMs = Math.max(0, Math.min(3000, scrollBindDelayMs));
		for (Bind b : binds) b.angle = Math.max(-180, Math.min(180, b.angle));
		dispX = Math.max(0f, Math.min(1f, dispX));
		dispY = Math.max(0f, Math.min(1f, dispY));
	}

	public static int parse(String hex, int fallback) {
		try {
			String s = hex.startsWith("#") ? hex.substring(1) : hex;
			return 0xFF000000 | Integer.parseInt(s, 16);
		} catch (Exception e) {
			return fallback;
		}
	}

	/** Parses #RRGGBB or #AARRGGBB into an ARGB int. */
	public static int parseArgb(String hex, int fallback) {
		try {
			String t = hex.startsWith("#") ? hex.substring(1) : hex;
			long v = Long.parseLong(t, 16);
			if (t.length() <= 6) v |= 0xFF000000L;
			return (int) v;
		} catch (Exception e) {
			return fallback;
		}
	}

	/** Colour for a signed angle (negative = left, positive = right). */
	public int colourFor(float signed) {
		if (!colourByDirection || Math.abs(signed) < 0.05f) return parse(neutralColor, 0xFFFFFFFF);
		return signed < 0 ? parse(leftColor, 0xFFFF5555) : parse(rightColor, 0xFF4D8DFF);
	}
}
