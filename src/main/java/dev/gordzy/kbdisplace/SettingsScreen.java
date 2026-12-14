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

/** /kbd opens this. Two tabs: Spoof and Readout. Everything saves when you close it. */
public class SettingsScreen extends Screen {
	private enum Tab { SPOOF("Spoof"), READOUT("Readout");
		final String label;
		Tab(String l) { label = l; }
	}

	private static final int W = 150, H = 20, GAP = 22;
	private static Tab tab = Tab.SPOOF;
	private int colA, colB, top;
	private boolean listening = false;
	private final List<int[]> swatches = new ArrayList<>(); // x, y, rgb

	public SettingsScreen() {
		super(Component.literal("KB Displace"));
	}

	@Override
	protected void init() {
		colA = width / 2 - W - 3;
		colB = width / 2 + 3;
		top = Math.max(4, (height - 220) / 2);
		swatches.clear();

		int tx = colA;
		for (Tab t : Tab.values()) {
			Button b = Button.builder(Component.literal(t.label), x -> { tab = t; listening = false; rebuildWidgets(); })
				.bounds(tx, top, W, H).build();
			b.active = t != tab;
			addRenderableWidget(b);
			tx += W + 6;
		}

		int y = top + GAP + 6;
		y = tab == Tab.SPOOF ? spoof(y) : readout(y);

		KbConfig c = KbConfig.get();
		int by = Math.max(height - 26, y + 10);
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
			v -> KbTracker.describeAngle((int) Math.round(v)), v -> c.spoofAngle = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("While the spoof is on, scroll up = right and scroll down = left.")));
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W, H, "Scroll step", 1, 180, c.scrollStep, 1,
			v -> (int) Math.round(v) + "°", v -> c.scrollStep = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Degrees per scroll notch, up to 180.")));
		toggle(colB, y, "180 Lock", c.lock180, v -> c.lock180 = v,
			"On: scrolling stops at 180° each way. Off: scrolling past 180° carries on round to the other side.");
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
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Min angle", 0, 180, c.minAngle, 1,
			v -> (int) Math.round(v) == 0 ? "all" : (int) Math.round(v) + "°", v -> c.minAngle = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Only hits above this angle count as a displacement. 0 shows everything.")));
		y += GAP;

		colour(colA, y, "Left colour", c.leftColor, 0xFF5555, s -> c.leftColor = s);
		colour(colB, y, "Right colour", c.rightColor, 0x4D8DFF, s -> c.rightColor = s);
		y += GAP;
		colour(colA, y, "Straight colour", c.neutralColor, 0xFFFFFF, s -> c.neutralColor = s);
		toggle(colB, y, "Bonus hits only", c.onlyBonusHits, v -> c.onlyBonusHits = v,
			"Only count hits that carry bonus knockback (sprint hit or Knockback enchant). The spoof isn't affected.");
		y += GAP;

		toggle(colA, y, "Label", c.showLabel, v -> c.showLabel = v, "Shows \"Angle:\" in front.");
		toggle(colB, y, "Shadow", c.shadow, v -> c.shadow = v, "Text shadow.");
		y += GAP;
		toggle(colA, y, "Background", c.background, v -> c.background = v, "Dark box behind the number.");
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Scale", 0.25, 4.0, c.dispScale, 0.05,
			v -> String.format("%.2f", v), v -> c.dispScale = (float) v));
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Hide after", 0, 30, c.hideAfter, 1,
			v -> v == 0 ? "never" : (int) Math.round(v) + "s", v -> c.hideAfter = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Hide the number this many seconds after your last hit. Never keeps the last one.")));
		addRenderableWidget(Button.builder(Component.literal("Move HUD..."), b -> minecraft.setScreen(new HudEditScreen(this)))
			.tooltip(Tooltip.create(Component.literal("Drag the number wherever you want it.")))
			.bounds(colB, y, W, H).build());
		return y + GAP;
	}

	// ---------------------------------------------------------------- helpers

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
	}

	@Override
	public void onClose() {
		KbConfig.save();
		super.onClose();
	}
}
