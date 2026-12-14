package dev.gordzy.kbdisplace;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the readout or the spoof icon where you want them. Scroll over the one you're dragging to resize it. */
public class HudEditScreen extends Screen {
	private final Screen parent;
	private boolean editingIcon = false;

	public HudEditScreen(Screen parent) {
		super(Component.literal("KB Displace HUD"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
			KbConfig c = KbConfig.get(), d = new KbConfig();
			c.dispX = d.dispX; c.dispY = d.dispY; c.dispScale = d.dispScale;
			c.iconX = d.iconX; c.iconY = d.iconY; c.iconScale = d.iconScale;
		}).bounds(width / 2 - 105, height - 30, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(width / 2 + 5, height - 30, 100, 20).build());
	}

	/** No dim or blur so you see exactly where things sit. */
	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		KbConfig c = KbConfig.get();
		float sample = Float.isNaN(KbTracker.lastSigned()) ? -90f : KbTracker.lastSigned();
		KbHud.drawReadout(g, font, sample);
		KbHud.drawArrow(g, font, c.spoofAngle == 0 ? 45 : c.spoofAngle, minecraft.getDeltaTracker().getRealtimeDeltaTicks(), true);
		// underline whichever one is selected
		float x = (editingIcon ? c.iconX : c.dispX) * width, y = (editingIcon ? c.iconY : c.dispY) * height;
		g.fill((int) x - 30, (int) y + 14, (int) x + 30, (int) y + 15, 0xFFFFFFFF);
		g.drawCenteredString(font, Component.literal("Drag the number or the arrow. Scroll to resize the selected one."),
			width / 2, 20, 0xFFFFFFFF);
		g.drawCenteredString(font, Component.literal(editingIcon ? "Selected: spoof arrow" : "Selected: angle number"),
			width / 2, 32, 0xFFAAAAAA);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		KbConfig c = KbConfig.get();
		double dRead = Math.hypot(event.x() - c.dispX * width, event.y() - c.dispY * height);
		double dIcon = Math.hypot(event.x() - c.iconX * width, event.y() - c.iconY * height);
		editingIcon = dIcon < dRead;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (super.mouseDragged(event, dragX, dragY)) return true;
		KbConfig c = KbConfig.get();
		if (editingIcon) {
			c.iconX = clamp01(c.iconX + (float) (dragX / width));
			c.iconY = clamp01(c.iconY + (float) (dragY / height));
		} else {
			c.dispX = clamp01(c.dispX + (float) (dragX / width));
			c.dispY = clamp01(c.dispY + (float) (dragY / height));
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		KbConfig c = KbConfig.get();
		float d = (float) scrollY * 0.1f;
		if (editingIcon) c.iconScale = Math.max(0.25f, Math.min(6f, c.iconScale + d));
		else c.dispScale = Math.max(0.25f, Math.min(6f, c.dispScale + d));
		return true;
	}

	@Override
	public void onClose() {
		KbConfig.save();
		minecraft.setScreen(parent);
	}

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
