package dev.gordzy.kbdisplace;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** /kbd opens this. Four tabs: Spoof, Readout, Arrow, Bars. Everything saves when you close it. */
public class SettingsScreen extends Screen {
	private enum Tab { SPOOF("Spoof"), READOUT("Readout"), ARROW("Arrow"), BARS("Bars");
		final String label;
		Tab(String l) { label = l; }
	}

	private static final int W = 150, H = 20, GAP = 22;
	private static Tab tab = Tab.SPOOF;
	private int colA, colB, top, hintY;
	private boolean listening = false;
	private final List<int[]> swatches = new ArrayList<>(); // x, y, rgb

	public SettingsScreen() {
		super(Component.literal("KB Displace"));
	}

	@Override
	protected void init() {
		colA = width / 2 - W - 3;
		colB = width / 2 + 3;
		top = Math.max(4, (height - 230) / 2);
		swatches.clear();

		int tx = width / 2 - 153;
		for (Tab t : Tab.values()) {
			Button b = Button.builder(Component.literal(t.label), x -> { tab = t; listening = false; rebuildWidgets(); })
				.bounds(tx, top, 74, H).build();
			b.active = t != tab;
			addRenderableWidget(b);
			tx += 77;
		}

		int y = top + GAP + 6;
		switch (tab) {
			case SPOOF -> y = spoof(y);
			case READOUT -> y = readout(y);
			case ARROW -> y = arrow(y);
			case BARS -> y = bars(y);
		}
		hintY = y + 2;

		KbConfig c = KbConfig.get();
		int by = Math.max(height - 26, y + 18);
		addRenderableWidget(Button.builder(onOff("Mod", c.enabled), b -> {
			c.enabled = !c.enabled;
			b.setMessage(onOff("Mod", c.enabled));
		}).bounds(colA, by, W, H).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(colB, by, W, H).build());
	}

	// ---------------------------------------------------------------- tabs

	private int spoof(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Spoof", c.spoofOn, v -> c.spoofOn = v,
			"Sends a fake rotation just before each hit so the knockback bonus goes where you set. You still look straight.");
		addRenderableWidget(Button.builder(Component.literal(listening ? "Press a key..." : "Toggle key: " + KbMod.keyName()), b -> {
			listening = true;
			rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("Click, then press the key you want. Esc cancels."))).bounds(colB, y, W, H).build());
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W * 2 + 6, H, "Angle", -180, 180, c.spoofAngle, 1,
			v -> KbTracker.describeAngle((int) Math.round(v)), v -> c.spoofAngle = (int) Math.round(v)));
		y += GAP;

		int qw = (W * 2 + 6 - 9) / 4;
		String[] names = {"Left 90", "Straight", "Right 90", "Behind"};
		int[] vals = {-90, 0, 90, 180};
		for (int i = 0; i < 4; i++) {
			final int val = vals[i];
			addRenderableWidget(Button.builder(Component.literal(names[i]), b -> { c.spoofAngle = val; rebuildWidgets(); })
				.bounds(colA + i * (qw + 3), y, qw, H).build());
		}
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W, H, "Scroll step", 1, 180, c.scrollStep, 1,
			v -> (int) Math.round(v) + "°", v -> c.scrollStep = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Degrees per scroll notch, up to 180.")));
		toggle(colB, y, "Scroll sets angle", c.scrollWhenOn, v -> c.scrollWhenOn = v,
			"While the spoof is on, the scroll wheel changes the angle instead of your hotbar slot. Up = right, down = left. It stops at 180° each way.");
		return y + GAP;
	}

	private int readout(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Show number", c.showDisplay, v -> c.showDisplay = v, "The angle of your last hit.");
		addRenderableWidget(Button.builder(Component.literal("Format: " + c.format.label), b -> {
			var v = KbConfig.Format.values();
			c.format = v[(c.format.ordinal() + 1) % v.length];
			b.setMessage(Component.literal("Format: " + c.format.label));
		}).tooltip(Tooltip.create(Component.literal(
			"0-180 with arrow: the arrow sits on the side you aimed.  Under/over 180: left shows under 180, right shows over 180 (right 90 = 270).  Plain: just the number.")))
			.bounds(colB, y, W, H).build());
		y += GAP;

		toggle(colA, y, "Colour by side", c.colourByDirection, v -> c.colourByDirection = v, "Left and right get their own colour.");
		addRenderableWidget(Button.builder(Component.literal("Decimals: " + (c.decimals == 0 ? "off" : "1")), b -> {
			c.decimals = c.decimals == 0 ? 1 : 0;
			b.setMessage(Component.literal("Decimals: " + (c.decimals == 0 ? "off" : "1")));
		}).bounds(colB, y, W, H).build());
		y += GAP;

		colour(colA, y, "Left colour", c.leftColor, 0xFF5555, s -> c.leftColor = s);
		colour(colB, y, "Right colour", c.rightColor, 0x4D8DFF, s -> c.rightColor = s);
		y += GAP;
		colour(colA, y, "Straight colour", c.neutralColor, 0xFFFFFF, s -> c.neutralColor = s);
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Min angle", 0, 180, c.minAngle, 1,
			v -> (int) Math.round(v) == 0 ? "all" : (int) Math.round(v) + "°", v -> c.minAngle = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Only hits above this angle count as a displacement. 0 shows everything.")));
		y += GAP;

		toggle(colA, y, "Bonus hits only", c.onlyBonusHits, v -> c.onlyBonusHits = v,
			"Only count hits that carry bonus knockback (sprint hit or Knockback enchant). The spoof isn't affected.");
		toggle(colB, y, "Label", c.showLabel, v -> c.showLabel = v, "Shows \"Angle:\" in front.");
		y += GAP;
		toggle(colA, y, "Shadow", c.shadow, v -> c.shadow = v, "Text shadow.");
		toggle(colB, y, "Background", c.background, v -> c.background = v, "Dark box behind the number.");
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Scale", 0.25, 4.0, c.dispScale, 0.05,
			v -> String.format("%.2f", v), v -> c.dispScale = (float) v));
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Hide after", 0, 30, c.hideAfter, 1,
			v -> v == 0 ? "never" : (int) Math.round(v) + "s", v -> c.hideAfter = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Hide the number this many seconds after your last hit. Never keeps the last one.")));
		y += GAP;
		moveButton(colA, y);
		return y + GAP;
	}

	private int arrow(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Show arrow", c.showIcon, v -> c.showIcon = v, "An arrow that turns to point the way your spoofed hits will send them. Red = left, blue = right.");
		toggle(colB, y, "Show when spoof off", c.iconWhenOff, v -> c.iconWhenOff = v, "Greyed out arrow while the spoof is off.");
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Arrow scale", 0.25, 4.0, c.iconScale, 0.05,
			v -> String.format("%.2f", v), v -> c.iconScale = (float) v));
		moveButton(colB, y);
		return y + GAP;
	}

	private int bars(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Training bars", c.barsOn, v -> c.barsOn = v,
			"Bars fixed in the world around your nearest opponent. They slide as you turn, and sit in the middle of your screen when you're looking that many degrees away from them.");
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Thickness", 1, 12, c.barWidth, 1,
			v -> (int) Math.round(v) + "px", v -> c.barWidth = (int) Math.round(v)));
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Height", 5, 100, c.barHeight, 5,
			v -> (int) Math.round(v) + "%", v -> c.barHeight = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("How tall the bars are, as a share of the screen. Centred.")));
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Opponent range", 3, 120, c.barRange, 1,
			v -> (int) Math.round(v) + " blocks", v -> c.barRange = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Bars follow the nearest player within this distance.")));
		y += GAP;
		addRenderableWidget(Button.builder(Component.literal("Left bars: " + c.leftBarCount), b -> {
			c.leftBarCount = (c.leftBarCount + 1) % 4;
			rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("Bars for looking left of your opponent. Click to change how many (0-3)."))).bounds(colA, y, W, H).build());
		addRenderableWidget(Button.builder(Component.literal("Right bars: " + c.rightBarCount), b -> {
			c.rightBarCount = (c.rightBarCount + 1) % 4;
			rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("Bars for looking right of your opponent. Click to change how many (0-3)."))).bounds(colB, y, W, H).build());
		y += GAP;
		for (int i = 0; i < 3; i++) {
			final int idx = i;
			if (i < c.leftBarCount) barRow(colA, y, "Left " + (i + 1), c.leftBarAngle, c.leftBarColor, idx);
			if (i < c.rightBarCount) barRow(colB, y, "Right " + (i + 1), c.rightBarAngle, c.rightBarColor, idx);
			if (i < Math.max(c.leftBarCount, c.rightBarCount)) y += GAP;
		}
		return y;
	}

	/** An angle slider plus a swatch button that opens the colour picker (with opacity). */
	private void barRow(int x, int y, String name, int[] angles, String[] colours, int i) {
		addRenderableWidget(new ValueSlider(x, y, W - 26, H, name, 0, 180, angles[i], 1,
			v -> (int) Math.round(v) + "\u00B0", v -> angles[i] = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("The bar is in the middle of your screen when you look this many degrees away from your opponent.")));
		int argb = KbConfig.parseArgb(colours[i], 0xA0FFFFFF);
		swatches.add(new int[] {x + W - 22, y + 3, argb & 0xFFFFFF});
		addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.setScreen(
			new ColourPickerScreen(this, name + " colour", argb, true, v -> colours[i] = String.format("#%08X", v))))
			.tooltip(Tooltip.create(Component.literal("Colour and opacity")))
			.bounds(x + W - 22, y, 22, H).build());
	}

	// ---------------------------------------------------------------- helpers

	private void moveButton(int x, int y) {
		addRenderableWidget(Button.builder(Component.literal("Move HUD..."), b -> minecraft.setScreen(new HudEditScreen(this)))
			.tooltip(Tooltip.create(Component.literal("Drag the number and the arrow wherever you want them.")))
			.bounds(x, y, W, H).build());
	}

	private void toggle(int x, int y, String name, boolean value, Consumer<Boolean> set, String tip) {
		addRenderableWidget(Button.builder(onOff(name, value), b -> {
			boolean now = !b.getMessage().getString().endsWith("ON");
			set.accept(now);
			b.setMessage(onOff(name, now));
		}).tooltip(Tooltip.create(Component.literal(tip))).bounds(x, y, W, H).build());
	}

	/** A button with a colour swatch that opens the RGB picker. */
	private void colour(int x, int y, String name, String hex, int fallback, Consumer<String> set) {
		int rgb = KbConfig.parse(hex, 0xFF000000 | fallback) & 0xFFFFFF;
		swatches.add(new int[] {x + W - 22, y + 3, rgb});
		addRenderableWidget(Button.builder(Component.literal(name), b -> minecraft.setScreen(
			new ColourPickerScreen(this, name, rgb, v -> set.accept(String.format("#%06X", v)))))
			.bounds(x, y, W, H).build());
	}

	private static Component onOff(String name, boolean on) {
		return Component.literal(name + ": " + (on ? "ON" : "OFF"));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listening) {
			listening = false;
			if (event.key() != GLFW.GLFW_KEY_ESCAPE) KbMod.rebind(event.key());
			rebuildWidgets();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		for (int[] s : swatches) g.fill(s[0], s[1], s[0] + 18, s[1] + 14, 0xFF000000 | s[2]);
		String hint = switch (tab) {
			case SPOOF -> "Scroll up = right (blue), down = left (red). Left 90 sends them 90° to their right.";
			case READOUT -> "Click a colour to open the RGB picker.";
			case ARROW -> "Drag the arrow with Move HUD. It sits between your hotbar and crosshair by default.";
			case BARS -> "Turn away from your opponent and watch the bars slide. Pick colours and opacity with the swatches.";
		};
		g.drawCenteredString(font, hint, width / 2, hintY, 0xFFAAAAAA);
	}

	@Override
	public void onClose() {
		KbConfig.save();
		super.onClose();
	}
}
