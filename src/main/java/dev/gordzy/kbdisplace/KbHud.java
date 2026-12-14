package dev.gordzy.kbdisplace;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

public final class KbHud {
	private static final int PAD = 3;

	private KbHud() {}

	public static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kbdisplace", "readout"), KbHud::render);
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		KbConfig cfg = KbConfig.get();
		if (!cfg.enabled || mc.options.hideGui || mc.screen instanceof HudEditScreen) return;

		float last = KbTracker.lastSigned();
		if (cfg.showDisplay && !Float.isNaN(last) && !KbTracker.expired(cfg.hideAfter)) {
			drawReadout(g, mc.font, last);
		}
		if (cfg.showIcon && (cfg.spoofOn || cfg.iconWhenOff)) {
			drawIcon(g, mc.font, cfg.spoofAngle, cfg.spoofOn);
		}
	}

	private static String num(float v, int decimals) {
		return decimals == 0 ? Integer.toString(Math.round(v)) : String.format("%.1f", v);
	}

	/** Text for a signed angle (negative = left, positive = right) in the chosen format. */
	public static String format(KbConfig cfg, float signed) {
		float mag = Math.abs(signed);
		switch (cfg.format) {
			case UNDER_OVER:
				return num(signed < 0 || mag == 0 ? mag : 360f - mag, cfg.decimals) + "°";
			case PLAIN:
				return num(mag, cfg.decimals) + "°";
			default:
				if (Math.round(mag * 10) == 0) return num(0, cfg.decimals) + "°";
				return num(mag, cfg.decimals) + "° " + (signed < 0 ? "←" : "→");
		}
	}

	/** Draws the last-hit readout centred on its position. */
	public static void drawReadout(GuiGraphics g, Font font, float signed) {
		KbConfig cfg = KbConfig.get();
		String text = (cfg.showLabel ? cfg.label : "") + format(cfg, signed);
		box(g, font, text, cfg.dispX, cfg.dispY, cfg.dispScale, cfg.colourFor(signed), cfg.background);
	}

	/** Draws the spoof icon: an arrow and the angle. Red = left, blue = right. */
	public static void drawIcon(GuiGraphics g, Font font, int angle, boolean on) {
		KbConfig cfg = KbConfig.get();
		String arrow = angle == 0 ? "↑" : angle < 0 ? "←" : "→";
		int colour = on ? cfg.colourFor(angle) : 0xFF888888;
		box(g, font, arrow + " " + Math.abs(angle) + "°", cfg.iconX, cfg.iconY, cfg.iconScale, colour, true);
	}

	private static void box(GuiGraphics g, Font font, String text, float x, float y, float scale, int colour, boolean bg) {
		KbConfig cfg = KbConfig.get();
		int w = font.width(text), h = font.lineHeight;
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x * g.guiWidth(), y * g.guiHeight());
		pose.scale(scale, scale);
		int left = -(w / 2);
		if (bg) g.fill(left - PAD, -PAD, left + w + PAD, h + PAD, 0x80000000);
		g.drawString(font, text, left, 0, colour, cfg.shadow);
		pose.popMatrix();
	}

	/** Approximate hit box in GUI pixels, for the editor to tell which element you grabbed. */
	public static float[] centre(GuiGraphics g, float x, float y) {
		return new float[] {x * g.guiWidth(), y * g.guiHeight()};
	}
}
