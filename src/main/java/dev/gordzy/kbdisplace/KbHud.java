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
	/** The angle the arrow is currently drawn at; eases toward the real one so it turns smoothly. */
	private static float shownAngle = 0f;

	private KbHud() {}

	public static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kbdisplace", "readout"), KbHud::render);
	}

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		KbConfig cfg = KbConfig.get();
		if (!cfg.enabled || mc.options.hideGui || mc.screen instanceof HudEditScreen) return;

		if (cfg.barsOn) drawBars(g, mc, delta);

		float last = KbTracker.lastSigned();
		if (cfg.showDisplay && !Float.isNaN(last) && !KbTracker.expired(cfg.hideAfter)) {
			drawReadout(g, mc.font, last);
		}
		if (cfg.showIcon && (cfg.spoofOn || cfg.iconWhenOff)) {
			drawArrow(g, mc.font, cfg.spoofAngle, delta.getRealtimeDeltaTicks(), cfg.spoofOn);
		}
	}

	/**
	 * Training bars. Each bar is fixed in the world at some angle either side of your nearest opponent, so it slides
	 * across the screen as you turn and is in the middle when you're looking that many degrees away from them.
	 */
	private static void drawBars(GuiGraphics g, Minecraft mc, DeltaTracker delta) {
		KbConfig cfg = KbConfig.get();
		if (mc.player == null || mc.level == null) return;
		if (cfg.leftBarCount == 0 && cfg.rightBarCount == 0) return;

		float pt = delta.getGameTimeDeltaPartialTick(false);
		double px = net.minecraft.util.Mth.lerp(pt, mc.player.xo, mc.player.getX());
		double pz = net.minecraft.util.Mth.lerp(pt, mc.player.zo, mc.player.getZ());
		double best = (double) cfg.barRange * cfg.barRange;
		double bx = 0, bz = 0;
		boolean found = false;
		for (var other : mc.level.players()) {
			if (other == mc.player || other.isSpectator()) continue;
			double ox = net.minecraft.util.Mth.lerp(pt, other.xo, other.getX());
			double oz = net.minecraft.util.Mth.lerp(pt, other.zo, other.getZ());
			double d = (ox - px) * (ox - px) + (oz - pz) * (oz - pz);
			if (d < best) { best = d; bx = ox - px; bz = oz - pz; found = true; }
		}
		if (!found) return;

		float targetYaw = (float) (Math.atan2(bz, bx) * 57.29577951308232) - 90f;
		float offset = net.minecraft.util.Mth.wrapDegrees(mc.player.getViewYRot(pt) - targetYaw); // + = looking right of them

		int W = g.guiWidth(), H = g.guiHeight();
		double fovRad = Math.toRadians(mc.options.fov().get());
		double f = (H / 2.0) / Math.tan(fovRad / 2.0); // GUI pixels per unit of tan(angle)
		int half = Math.max(1, cfg.barWidth) / 2;
		int bh = H * cfg.barHeight / 100;
		int y0 = (H - bh) / 2;

		for (int side = 0; side < 2; side++) {
			int count = side == 0 ? cfg.leftBarCount : cfg.rightBarCount;
			for (int i = 0; i < count; i++) {
				int angle = side == 0 ? cfg.leftBarAngle[i] : cfg.rightBarAngle[i];
				String col = side == 0 ? cfg.leftBarColor[i] : cfg.rightBarColor[i];
				float signedAngle = side == 0 ? -angle : angle;
				float d = net.minecraft.util.Mth.wrapDegrees(signedAngle - offset); // + = bar is to the right of where you look
				if (Math.abs(d) >= 88f) continue;
				int x = Math.round((float) (W / 2.0 + Math.tan(Math.toRadians(d)) * f));
				if (x < -half || x > W + half) continue;
				g.fill(x - half, y0, x - half + Math.max(1, cfg.barWidth), y0 + bh, KbConfig.parseArgb(col, 0xA0FFFFFF));
			}
		}
	}

	private static String num(float v, int decimals) {
		return decimals == 0 ? Integer.toString(Math.round(v)) : String.format("%.1f", v);
	}

	/** The number text for a signed angle (negative = left, positive = right). The arrow is drawn separately. */
	public static String format(KbConfig cfg, float signed) {
		float mag = Math.abs(signed);
		if (cfg.format == KbConfig.Format.UNDER_OVER) {
			return num(signed < 0 || mag == 0 ? mag : 360f - mag, cfg.decimals) + "°";
		}
		return num(mag, cfg.decimals) + "°";
	}

	/** Draws the last-hit readout. The number never moves; the side arrow sits left or right of it. */
	public static void drawReadout(GuiGraphics g, Font font, float signed) {
		KbConfig cfg = KbConfig.get();
		String text = (cfg.showLabel ? cfg.label : "") + format(cfg, signed);
		boolean arrows = cfg.format == KbConfig.Format.ARROWS && Math.round(Math.abs(signed) * 10) != 0;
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
	public static float ease(float target, float ticks) {
		shownAngle += (target - shownAngle) * (1f - (float) Math.exp(-ticks * 0.9f));
		if (Math.abs(target - shownAngle) < 0.05f) shownAngle = target;
		return shownAngle;
	}

	/** The spoof arrow: stays in place and turns to point the way your hits will send them. Red = left, blue = right. */
	public static void drawArrow(GuiGraphics g, Font font, int angle, float ticks, boolean on) {
		KbConfig cfg = KbConfig.get();
		float shown = ease(angle, ticks);
		int colour = on ? cfg.colourFor(shown) : 0xFF888888;
		float scale = 2.5f * cfg.iconScale;
		String arrow = "↑";

		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(cfg.iconX * g.guiWidth(), cfg.iconY * g.guiHeight());
		pose.scale(scale, scale);
		pose.rotate((float) Math.toRadians(shown)); // up = straight, clockwise = right
		g.drawString(font, arrow, -font.width(arrow) / 2, -font.lineHeight / 2, colour, cfg.shadow);
		pose.popMatrix();
	}
}
