package dev.gordzy.kbdisplace;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** /kbd opens this. Four tabs: Spoof, Readout, Arrow, Binds. Everything saves when you close it. */
public class SettingsScreen extends Screen {
	private enum Tab { SPOOF("Spoof"), READOUT("Readout"), ARROW("Arrow"), BINDS("Binds"), DUMMY("Dummy");
		final String label;
		Tab(String l) { label = l; }
	}

	private static final int W = 150, H = 20, GAP = 22;
	private static Tab tab = Tab.SPOOF;
	private int colA, colB, top;
	private boolean listening = false;          // waiting for the spoof toggle key
	private KbConfig.Input listenTarget = null; // waiting for an input for this one
	private boolean listenMod = false;          // ...as its modifier key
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

		int tx = width / 2 - 157;
		for (Tab t : Tab.values()) {
			Button b = Button.builder(Component.literal(t.label), x -> { tab = t; listening = false; listenTarget = null; rebuildWidgets(); })
				.bounds(tx, top, 60, H).build();
			b.active = t != tab;
			addRenderableWidget(b);
			tx += 63;
		}

		int y = top + GAP + 6;
		switch (tab) {
			case SPOOF -> y = spoof(y);
			case READOUT -> y = readout(y);
			case ARROW -> y = arrow(y);
			case BINDS -> y = binds(y);
			case DUMMY -> y = dummy(y);
		}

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
			listenTarget = null;
			rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("Click, then press the key you want. Esc cancels."))).bounds(colB, y, W, H).build());
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W * 2 + 6, H, "Angle", -180, 180, c.spoofAngle, 1,
			v -> KbTracker.describeAngle((int) Math.round(v)), v -> c.spoofAngle = (int) Math.round(v)));
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W, H, "Scroll step", 1, 180, c.scrollStep, 1,
			v -> (int) Math.round(v) + "°", v -> c.scrollStep = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Degrees each turn moves the angle, up to 180.")));
		toggle(colB, y, "180 Lock", c.lock180, v -> c.lock180 = v,
			"On: the angle stops at 180° each way. Off: going past 180° carries on round to the other side.");
		y += GAP;

		inputRow(y, "Turn right", c.turnRight,
			"What turns the angle right while the spoof is on. Click, then press a key, mouse button or scroll. If a bind uses the same scroll, give this a modifier such as Shift.");
		y += GAP;
		inputRow(y, "Turn left", c.turnLeft,
			"What turns the angle left while the spoof is on. Click, then press a key, mouse button or scroll.");
		return y + GAP;
	}

	/** An input button (left) and its modifier button (right). */
	private void inputRow(int y, String name, KbConfig.Input in, String tip) {
		boolean lt = listenTarget == in && !listenMod, lm = listenTarget == in && listenMod;
		addRenderableWidget(Button.builder(Component.literal(lt ? "Press input..." : name + ": " + triggerName(in)), btn -> {
			listenTarget = in; listenMod = false; listening = false; rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal(tip))).bounds(colA, y, W, H).build());
		addRenderableWidget(Button.builder(Component.literal(lm ? "Press key..." : in.mod == -1 ? "+ none" : "+ " + keyName(in.mod)), btn -> {
			listenTarget = in; listenMod = true; listening = false; rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("Optional second key held together with it, like Shift. Click, then press a key. Backspace clears it.")))
			.bounds(colB, y, W, H).build());
	}

	private int arrow(int y) {
		KbConfig c = KbConfig.get();
		toggle(colA, y, "Show arrow", c.showIcon, v -> c.showIcon = v,
			"An arrow that turns to point the way your spoofed hits will send them. Red = left, blue = right.");
		toggle(colB, y, "Show when spoof off", c.iconWhenOff, v -> c.iconWhenOff = v, "Greyed out arrow while the spoof is off.");
		y += GAP;
		addRenderableWidget(new ValueSlider(colA, y, W, H, "Arrow scale", 0.25, 4.0, c.iconScale, 0.05,
			v -> String.format("%.2f", v), v -> c.iconScale = (float) v));
		addRenderableWidget(Button.builder(Component.literal("Move HUD..."), b -> minecraft.setScreen(new HudEditScreen(this)))
			.tooltip(Tooltip.create(Component.literal("Drag the arrow and the number wherever you want them.")))
			.bounds(colB, y, W, H).build());
		return y + GAP;
	}

	private int binds(int y) {
		KbConfig c = KbConfig.get();
		for (int i = 0; i < c.binds.size(); i++) {
			final int idx = i;
			KbConfig.Bind b = c.binds.get(i);
			int x = colA;
			boolean lt = listenTarget == b && !listenMod, lm = listenTarget == b && listenMod;
			addRenderableWidget(Button.builder(Component.literal(lt ? "Press input..." : triggerName(b)), btn -> {
				listenTarget = b; listenMod = false; listening = false; rebuildWidgets();
			}).tooltip(Tooltip.create(Component.literal(
				"Click, then press a key, a mouse button or scroll. Left click works too: it changes your normal attacks while the modifier is held.")))
				.bounds(x, y, 100, H).build());
			x += 103;
			addRenderableWidget(Button.builder(Component.literal(lm ? "Press key..." : b.mod == -1 ? "+ none" : "+ " + keyName(b.mod)), btn -> {
				listenTarget = b; listenMod = true; listening = false; rebuildWidgets();
			}).tooltip(Tooltip.create(Component.literal("Optional second key held together with the input. Click, then press a key. Backspace clears it.")))
				.bounds(x, y, 80, H).build());
			x += 83;
			addRenderableWidget(new ValueSlider(x, y, 96, H, "", -180, 180, b.angle, 1,
				v -> KbTracker.describeAngle((int) Math.round(v)), v -> b.angle = (int) Math.round(v)))
				.setTooltip(Tooltip.create(Component.literal("The angle this bind sends them. Left is negative, right is positive.")));
			x += 99;
			addRenderableWidget(Button.builder(Component.literal("X"), btn -> { c.binds.remove(idx); listenTarget = null; rebuildWidgets(); })
				.tooltip(Tooltip.create(Component.literal("Delete this bind"))).bounds(x, y, 20, H).build());
			y += GAP;
		}
		Button add = Button.builder(Component.literal("Add bind"), btn -> {
			c.binds.add(new KbConfig.Bind());
			rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("A bind swings and attacks what you're looking at with a preset angle, whether or not the spoof is on. It swings even with nobody there.")))
			.bounds(colA, y, W, H).build();
		add.active = c.binds.size() < KbConfig.MAX_BINDS;
		addRenderableWidget(add);
		addRenderableWidget(new ValueSlider(colB, y, W, H, "Scroll delay", 0, 1500, c.scrollBindDelayMs, 50,
			v -> String.format("%.2fs", v / 1000.0), v -> c.scrollBindDelayMs = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Minimum time between hits from scroll binds, so one flick of the wheel only hits once.")));
		return y + GAP;
	}

	private int dummy(int y) {
		KbConfig c = KbConfig.get();
		addRenderableWidget(Button.builder(Component.literal(NpcManager.exists() ? "Respawn dummy" : "Spawn dummy"), b -> {
			NpcManager.spawn();
			onClose();
		}).tooltip(Tooltip.create(Component.literal("A fake player that only you can see. It spawns in front of you and runs away. Hits on it never reach the server.")))
			.bounds(colA, y, W, H).build());
		Button remove = Button.builder(Component.literal("Remove dummy"), b -> { NpcManager.remove(); rebuildWidgets(); })
			.bounds(colB, y, W, H).build();
		remove.active = NpcManager.exists();
		addRenderableWidget(remove);
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W * 2 + 6, H, "Runs", -180, 180, c.npcAngle, 1, v -> {
			int a = (int) Math.round(v);
			return a == 0 ? "straight away from you" : Math.abs(a) == 180 ? "towards you"
				: Math.abs(a) + "° to your " + (a > 0 ? "right" : "left");
		}, v -> c.npcAngle = (int) Math.round(v)))
			.setTooltip(Tooltip.create(Component.literal("Which way it runs, measured from straight away from you. It keeps this angle as you move around.")));
		y += GAP;

		addRenderableWidget(new ValueSlider(colA, y, W * 2 + 6, H, "Speed", 0, 12, c.npcSpeed, 0.1,
			v -> String.format("%.1f blocks/s", v), v -> c.npcSpeed = (float) v))
			.setTooltip(Tooltip.create(Component.literal("4.3 is walking, 5.6 is sprinting.")));
		y += GAP;

		addRenderableWidget(Button.builder(Component.literal("Jumps: " + c.npcJump.label), b -> {
			var v = KbConfig.JumpMode.values();
			c.npcJump = v[(c.npcJump.ordinal() + 1) % v.length];
			rebuildWidgets();
		}).tooltip(Tooltip.create(Component.literal("Never.  Over blocks: only to get over what's in its way.  Always: hops the whole time.  Every few ticks: on a timer.")))
			.bounds(colA, y, W, H).build());
		ValueSlider every = new ValueSlider(colB, y, W, H, "Every", 2, 100, c.npcJumpInterval, 1,
			v -> (int) Math.round(v) + " ticks", v -> c.npcJumpInterval = (int) Math.round(v));
		every.active = c.npcJump == KbConfig.JumpMode.INTERVAL;
		addRenderableWidget(every);
		y += GAP;

		toggle(colA, y, "Your skin", c.npcSkinYours, v -> c.npcSkinYours = v, "Wear your skin instead of the default one.");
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

	private static String keyName(int code) {
		return InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString();
	}

	private static String triggerName(KbConfig.Input b) {
		return switch (b.type) {
			case KbConfig.TYPE_SCROLL_UP -> "Scroll up";
			case KbConfig.TYPE_SCROLL_DOWN -> "Scroll down";
			case KbConfig.TYPE_MOUSE -> InputConstants.Type.MOUSE.getOrCreate(b.code).getDisplayName().getString();
			default -> keyName(b.code);
		};
	}

	/** Gives the next input to whatever is waiting for one. Returns true if it used it. */
	private boolean assign(int type, int code) {
		if (listenTarget == null) return false;
		if (listenMod) {
			if (type != KbConfig.TYPE_KEY) return false;
			listenTarget.mod = code == GLFW.GLFW_KEY_BACKSPACE ? -1 : code;
		} else {
			listenTarget.type = type;
			listenTarget.code = code;
		}
		listenTarget = null;
		rebuildWidgets();
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (listenTarget != null && !listenMod && assign(KbConfig.TYPE_MOUSE, event.button())) return true;
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (listenTarget != null && !listenMod && scrollY != 0
			&& assign(scrollY > 0 ? KbConfig.TYPE_SCROLL_UP : KbConfig.TYPE_SCROLL_DOWN, 0)) return true;
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listenTarget != null) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) { listenTarget = null; rebuildWidgets(); return true; }
			if (assign(KbConfig.TYPE_KEY, event.key())) return true;
		}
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
