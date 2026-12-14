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
	/** Scrolling changes the angle instead of the hotbar while the spoof is on. */
	public boolean scrollWhenOn = true;

	// --- angle display (the "last hit" readout) ---
	public boolean showDisplay = true;
	public Format format = Format.ARROWS;
	public boolean colourByDirection = true;
	public String leftColor = "#FF5555";
	public String rightColor = "#4D8DFF";
	public String neutralColor = "#FFFFFF";
	public int decimals = 0;
	public boolean showLabel = false;
	public String label = "Angle: ";
	public boolean shadow = true;
	public boolean background = false;
	public float dispX = 0.5f;
	public float dispY = 0.62f;
	public float dispScale = 1.0f;
	/** Seconds before the readout disappears. 0 = keep showing the last hit. */
	public int hideAfter = 0;

	// --- spoof arrow (rotates with the angle; sits between hotbar and crosshair by default) ---
	public boolean showIcon = true;
	public boolean iconWhenOff = false;
	public float iconX = 0.5f;
	public float iconY = 0.78f;
	public float iconScale = 1.0f;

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
		decimals = Math.max(0, Math.min(1, decimals));
		hideAfter = Math.max(0, Math.min(30, hideAfter));
		dispScale = Math.max(0.25f, Math.min(6f, dispScale));
		iconScale = Math.max(0.25f, Math.min(6f, iconScale));
		dispX = Math.max(0f, Math.min(1f, dispX));
		dispY = Math.max(0f, Math.min(1f, dispY));
		iconX = Math.max(0f, Math.min(1f, iconX));
		iconY = Math.max(0f, Math.min(1f, iconY));
	}

	public static int parse(String hex, int fallback) {
		try {
			String s = hex.startsWith("#") ? hex.substring(1) : hex;
			return 0xFF000000 | Integer.parseInt(s, 16);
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
