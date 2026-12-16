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

	// --- general ---
	public boolean enabled = true;
	/** Readout only: only count hits that carry bonus knockback (sprint hit or Knockback enchant). */
	public boolean onlyBonusHits = true;
	/** A hit only counts as a displacement above this many degrees. 0 = everything counts. */
	public int minAngle = 35;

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
		minAngle = Math.max(0, Math.min(180, minAngle));
		hideAfter = Math.max(0, Math.min(30, hideAfter));
		npcAngle = Math.max(-180, Math.min(180, npcAngle));
		npcSpeed = Math.max(0f, Math.min(15f, npcSpeed));
		npcJumpInterval = Math.max(2, Math.min(100, npcJumpInterval));
		dispScale = Math.max(0.25f, Math.min(6f, dispScale));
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
