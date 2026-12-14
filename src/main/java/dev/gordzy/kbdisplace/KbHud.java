package dev.gordzy.kbdisplace;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

public final class KbHud {
	private static final int PAD = 3;
	private static final int GAP = 4;

	/** The angle the arrow is drawn at; eases toward the real one so it turns smoothly. */
	private static float shownAngle = 0f;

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
			drawArrow(g, mc.font, cfg.spoofAngle, delta.getRealtimeDeltaTicks(), cfg.spoofOn);
		}
	}

	/** The number text for a signed angle (negative = left, positive = right). The arrow is drawn separately. */
	public static String format(KbConfig cfg, float signed) {
		float mag = Math.abs(signed);
		int v = Math.round(signed < 0 || mag == 0 ? mag : cfg.format == KbConfig.Format.UNDER_OVER ? 360f - mag : mag);
		if (cfg.format != KbConfig.Format.UNDER_OVER) v = Math.round(mag);
		return v + "°";
	}

	/** Draws the last-hit readout. The number never moves; the side arrow sits left or right of it. */
	public static void drawReadout(GuiGraphics g, Font font, float signed) {
		KbConfig cfg = KbConfig.get();
		String text = (cfg.showLabel ? cfg.label : "") + format(cfg, signed);
		boolean arrows = cfg.format == KbConfig.Format.ARROWS && Math.round(Math.abs(signed)) != 0;
		int w = font.width(text), h = font.lineHeight;
		int arrowW = font.width("←");
		int colour = cfg.colourFor(signed);

		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(cfg.dispX * g.guiWidth(), cfg.dispY * g.guiHeight());
		pose.scale(cfg.dispScale, cfg.dispScale);
		int left = -(w / 2);
		if (cfg.background) {
			int reach = cfg.format == KbConfig.Format.ARROWS ? GAP + arrowW : 0; // same box either side, so it doesn't jump
			g.fill(left - reach - PAD, -PAD, left + w + reach + PAD, h + PAD, 0x80000000);
		}
		g.drawString(font, text, left, 0, colour, cfg.shadow);
		if (arrows) {
			if (signed < 0) g.drawString(font, "←", left - GAP - arrowW, 0, colour, cfg.shadow);
			else g.drawString(font, "→", left + w + GAP, 0, colour, cfg.shadow);
		}
		pose.popMatrix();
	}

	/** Eases the drawn angle toward the target. ticks = time since last frame in ticks. */
	private static float ease(float target, float ticks) {
		// shortest way round, so going past 180 carries on in the same direction instead of spinning back
		float diff = net.minecraft.util.Mth.wrapDegrees(target - shownAngle);
		shownAngle = net.minecraft.util.Mth.wrapDegrees(shownAngle + diff * (1f - (float) Math.exp(-ticks * 0.9f)));
		if (Math.abs(diff) < 0.05f) shownAngle = target;
		return shownAngle;
	}

	/** The spoof arrow: stays in place and turns to point the way your hits will send them. Red = left, blue = right. */
	public static void drawArrow(GuiGraphics g, Font font, int angle, float ticks, boolean on) {
		KbConfig cfg = KbConfig.get();
		float shown = ease(angle, ticks);
		int colour = on ? cfg.colourFor(angle) : 0xFF888888;
		float scale = 2.5f * cfg.iconScale;
		String arrow = "\u2191";

		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(cfg.iconX * g.guiWidth(), cfg.iconY * g.guiHeight());
		pose.scale(scale, scale);
		pose.rotate((float) Math.toRadians(shown)); // up = straight, clockwise = right
		g.drawString(font, arrow, -font.width(arrow) / 2, -font.lineHeight / 2, colour, cfg.shadow);
		pose.popMatrix();
	}
}
