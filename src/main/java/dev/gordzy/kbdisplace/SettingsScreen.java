package dev.gordzy.kbdisplace;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** /kbd opens this. Three tabs: Spoof, Readout, Icon. Everything saves when you close it. */
public class SettingsScreen extends Screen {
	private enum Tab { SPOOF("Spoof"), READOUT("Readout"), ICON("Icon");
		final String label;
		Tab(String l) { label = l; }
	}

	private static final int W = 150, H = 20, GAP = 22;
	private static Tab tab = Tab.SPOOF;
	private int colA, colB, top;
	private int leftSwatchY = -1, rightSwatchY = -1;
	private int hintY;

	public SettingsScreen() {
		super(Component.literal("KB Displace"));
	}

	@Override
	protected void init() {
		colA = width / 2 - W - 3;
		colB = width / 2 + 3;
		top = Math.max(4, (height - 220) / 2);
		leftSwatchY = rightSwatchY = -1;

		int tx = width / 2 - 153;
		for (Tab t : Tab.values()) {
			Button b = Button.builder(Component.literal(t.label), x -> { tab = t; rebuildWidgets(); })
				.bounds(tx, top, 100, H).build();
			b.active = t != tab;
			addRenderableWidget(b);
			tx += 103;
		}

		int y = top + GAP + 6;
		switch (tab) {
			case SPOOF -> y = spoof(y);
			case READOUT -> y = readout(y);
			case ICON -> y = icon(y);
		}
		hintY = y + 4;

		KbConfig c = KbConfig.get();
		int by = height - 26 < y + 20 ? y + 20 : height - 26;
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
			"Sends a fake rotation just before each hit so the knockback bonus goes where you set. You still look straight. Key: X (change it in Controls).");
		toggle(colB, y, "Bonus hits only", c.onlyBonusHits, v -> c.onlyBonusHits = v,
			"Only spoof and measure hits that carry bonus knockback (sprint hit or Knockback enchant).");
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W * 2 + 6, H, "Angle", -180, 180, c.spoofAngle, 1,
			v -> KbTracker.describeAngle((int) Math.round(v)), v -> c.spoofAngle = (int) Math.round(v)));
		y += GAP;

		int qx = colA, qw = (W * 2 + 6 - 9) / 4;
		String[] names = {"Left 90", "Straight", "Right 90", "Behind"};
		int[] vals = {-90, 0, 90, 180};
		for (int i = 0; i < 4; i++) {
			final int val = vals[i];
			addRenderableWidget(Button.builder(Component.literal(names[i]), b -> { c.spoofAngle = val; rebuildWidgets(); })
				.bounds(qx + i * (qw + 3), y, qw, H).build());
		}
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W, H, "Scroll step", 1, 90, c.scrollStep, 1,
			v -> (int) Math.round(v) + "°", v -> c.scrollStep = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("How many degrees each scroll notch moves the angle.")));
		toggle(colB, y, "Scroll sets angle", c.scrollWhenOn, v -> c.scrollWhenOn = v,
			"While the spoof is on, the scroll wheel changes the angle instead of your hotbar slot. Up = right, down = left.");
		return y + GAP;
	}

	private int readout(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Show readout", c.showDisplay, v -> c.showDisplay = v, "The angle of your last hit.");
		addRenderableWidget(Button.builder(Component.literal("Format: " + c.format.label), b -> {
			var v = KbConfig.Format.values();
			c.format = v[(c.format.ordinal() + 1) % v.length];
			b.setMessage(Component.literal("Format: " + c.format.label));
		}).tooltip(Tooltip.create(Component.literal(
			"0-180 with arrow: 90° ← or 90° →.  Under/over 180: left shows under 180, right shows over 180 (right 90 = 270).  Plain: just the number, use colour for direction.")))
			.bounds(colB, y, W, H).build());
		y += GAP;

		toggle(colA, y, "Colour by side", c.colourByDirection, v -> c.colourByDirection = v, "Left and right get their own colour.");
		addRenderableWidget(Button.builder(Component.literal("Decimals: " + (c.decimals == 0 ? "off" : "1")), b -> {
			c.decimals = c.decimals == 0 ? 1 : 0;
			b.setMessage(Component.literal("Decimals: " + (c.decimals == 0 ? "off" : "1")));
		}).bounds(colB, y, W, H).build());
		y += GAP;

		leftSwatchY = y;
		hex(colA + 24, y, 100, c.leftColor, s -> c.leftColor = s);
		hex(colB + 24, y, 100, c.rightColor, s -> c.rightColor = s);
		rightSwatchY = y;
		y += GAP;

		toggle(colA, y, "Label", c.showLabel, v -> c.showLabel = v, "Shows \"Angle:\" in front.");
		toggle(colB, y, "Shadow", c.shadow, v -> c.shadow = v, "Text shadow.");
		y += GAP;
		toggle(colA, y, "Background", c.background, v -> c.background = v, "Dark box behind the readout.");
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Scale", 0.25, 4.0, c.dispScale, 0.05,
			v -> String.format("%.2f", v), v -> c.dispScale = (float) v));
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Hide after", 0, 30, c.hideAfter, 1,
			v -> v == 0 ? "never" : (int) Math.round(v) + "s", v -> c.hideAfter = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Hide the readout this many seconds after your last hit. Never = keep the last one.")));
		moveButton(colB, y);
		return y + GAP;
	}

	private int icon(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Show icon", c.showIcon, v -> c.showIcon = v, "Arrow and number for the angle you've set. Red = left, blue = right.");
		toggle(colB, y, "Show when spoof off", c.iconWhenOff, v -> c.iconWhenOff = v, "Greyed out icon while the spoof is off.");
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Icon scale", 0.25, 4.0, c.iconScale, 0.05,
			v -> String.format("%.2f", v), v -> c.iconScale = (float) v));
		moveButton(colB, y);
		return y + GAP;
	}

	// ---------------------------------------------------------------- helpers

	private void moveButton(int x, int y) {
		addRenderableWidget(Button.builder(Component.literal("Move HUD..."), b -> minecraft.setScreen(new HudEditScreen(this)))
			.bounds(x, y, W, H).build());
	}

	private void toggle(int x, int y, String name, boolean value, Consumer<Boolean> set, String tip) {
		addRenderableWidget(Button.builder(onOff(name, value), b -> {
			boolean now = !b.getMessage().getString().endsWith("ON");
			set.accept(now);
			b.setMessage(onOff(name, now));
		}).tooltip(Tooltip.create(Component.literal(tip))).bounds(x, y, W, H).build());
	}

	private void hex(int x, int y, int w, String value, Consumer<String> set) {
		EditBox box = new EditBox(font, x, y, w, H, Component.literal("Colour"));
		box.setMaxLength(7);
		box.setValue(value);
		box.setResponder(t -> {
			if (t.matches("#?[0-9a-fA-F]{6}")) set.accept(t.startsWith("#") ? t : "#" + t);
		});
		addRenderableWidget(box);
	}

	private static Component onOff(String name, boolean on) {
		return Component.literal(name + ": " + (on ? "ON" : "OFF"));
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		KbConfig c = KbConfig.get();
		if (tab == Tab.READOUT && leftSwatchY >= 0) {
			g.fill(colA, leftSwatchY + 2, colA + 20, leftSwatchY + 18, KbConfig.parse(c.leftColor, 0xFFFF5555));
			g.fill(colB, rightSwatchY + 2, colB + 20, rightSwatchY + 18, KbConfig.parse(c.rightColor, 0xFF4D8DFF));
		}
		String hint = switch (tab) {
			case SPOOF -> "X toggles the spoof. Scroll up = right (blue), down = left (red). Left 90 sends them 90° to their right.";
			case READOUT -> "Left colour on the left box, right colour on the right box (hex).";
			case ICON -> "The icon sits between your hotbar and crosshair. Drag it with Move HUD.";
		};
		g.drawCenteredString(font, hint, width / 2, hintY, 0xFFAAAAAA);
	}

	@Override
	public void onClose() {
		KbConfig.save();
		super.onClose();
	}
}
