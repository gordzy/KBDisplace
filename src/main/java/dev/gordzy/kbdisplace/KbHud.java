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
}
