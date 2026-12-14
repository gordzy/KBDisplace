package dev.gordzy.kbdisplace;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** RGB sliders (plus opacity if asked for), a hex box and a row of presets. Changes apply live. */
public class ColourPickerScreen extends Screen {
	private static final int[] PRESETS = {0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x4D8DFF, 0xAA55FF, 0xFF55FF, 0xFFFFFF, 0x888888};

	private final Screen parent;
	private final String name;
	private final IntConsumer onChange;
	private final boolean withAlpha;
	private int rgb;
	private int alpha;
	private ValueSlider sr, sg, sb;
	private EditBox hex;
	private boolean syncing;
	private int previewY, presetY;

	/** RGB only: the callback gets 0xRRGGBB. */
	public ColourPickerScreen(Screen parent, String name, int rgb, IntConsumer onChange) {
		this(parent, name, 0xFF000000 | rgb, false, onChange);
	}

	/** With opacity: pass and receive 0xAARRGGBB. */
	public ColourPickerScreen(Screen parent, String name, int argb, boolean withAlpha, IntConsumer onChange) {
		super(Component.literal(name));
		this.parent = parent;
		this.name = name;
		this.rgb = argb & 0xFFFFFF;
		this.alpha = (argb >>> 24) & 255;
		this.withAlpha = withAlpha;
		this.onChange = onChange;
	}

	private void emit() {
		onChange.accept(withAlpha ? (alpha << 24) | rgb : rgb);
	}

	@Override
	protected void init() {
		int cx = width / 2;
		int y = Math.max(8, (height - (withAlpha ? 215 : 190)) / 2) + 14;
		previewY = y;
		y += 26;
		sr = addRenderableWidget(new ValueSlider(cx - 100, y, 200, 20, "Red", 0, 255, (rgb >> 16) & 255, 1,
			v -> Integer.toString((int) Math.round(v)), v -> set(((int) Math.round(v) << 16) | (rgb & 0x00FFFF))));
		y += 22;
		sg = addRenderableWidget(new ValueSlider(cx - 100, y, 200, 20, "Green", 0, 255, (rgb >> 8) & 255, 1,
			v -> Integer.toString((int) Math.round(v)), v -> set(((int) Math.round(v) << 8) | (rgb & 0xFF00FF))));
		y += 22;
		sb = addRenderableWidget(new ValueSlider(cx - 100, y, 200, 20, "Blue", 0, 255, rgb & 255, 1,
			v -> Integer.toString((int) Math.round(v)), v -> set((int) Math.round(v) | (rgb & 0xFFFF00))));
		y += 22;
		if (withAlpha) {
			addRenderableWidget(new ValueSlider(cx - 100, y, 200, 20, "Opacity", 0, 100, Math.round(alpha * 100f / 255f), 1,
				v -> (int) Math.round(v) + "%", v -> { alpha = Math.round((float) v * 255f / 100f); emit(); }));
			y += 22;
		}
		hex = new EditBox(font, cx - 100, y, 200, 20, Component.literal("Hex"));
		hex.setMaxLength(7);
		hex.setValue(String.format("#%06X", rgb));
		hex.setResponder(t -> {
			if (syncing || !t.matches("#?[0-9a-fA-F]{6}")) return;
			rgb = Integer.parseInt(t.startsWith("#") ? t.substring(1) : t, 16);
			sync(false);
			emit();
		});
		addRenderableWidget(hex);
		y += 26;
		presetY = y;
		for (int i = 0; i < PRESETS.length; i++) {
			final int c = PRESETS[i];
			addRenderableWidget(Button.builder(Component.empty(), b -> { rgb = c; sync(true); emit(); })
				.bounds(cx - 100 + i * 20, y, 18, 18).build());
		}
		y += 28;
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(cx - 100, y, 200, 20).build());
	}

	private void set(int v) {
		rgb = v & 0xFFFFFF;
		syncing = true;
		hex.setValue(String.format("#%06X", rgb));
		syncing = false;
		emit();
	}

	private void sync(boolean updateHex) {
		sr.setActual((rgb >> 16) & 255);
		sg.setActual((rgb >> 8) & 255);
		sb.setActual(rgb & 255);
		if (updateHex) {
			syncing = true;
			hex.setValue(String.format("#%06X", rgb));
			syncing = false;
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int cx = width / 2;
		g.drawCenteredString(font, name, cx, previewY - 12, 0xFFFFFFFF);
		g.fill(cx - 100, previewY, cx + 100, previewY + 20, 0xFF202020);
		g.fill(cx - 100, previewY, cx + 100, previewY + 20, (withAlpha ? alpha << 24 : 0xFF000000) | rgb);
		for (int i = 0; i < PRESETS.length; i++) {
			g.fill(cx - 100 + i * 20 + 2, presetY + 2, cx - 100 + i * 20 + 16, presetY + 16, 0xFF000000 | PRESETS[i]);
		}
	}

	@Override
	public void onClose() {
		KbConfig.save();
		minecraft.setScreen(parent);
	}
}
