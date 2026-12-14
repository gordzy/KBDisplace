package dev.gordzy.kbdisplace;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the number where you want it. Scroll to resize it. */
public class HudEditScreen extends Screen {
	private final Screen parent;

	public HudEditScreen(Screen parent) {
		super(Component.literal("KB Displace HUD"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
			KbConfig c = KbConfig.get(), d = new KbConfig();
			c.dispX = d.dispX; c.dispY = d.dispY; c.dispScale = d.dispScale;
		}).bounds(width / 2 - 105, height - 30, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(width / 2 + 5, height - 30, 100, 20).build());
	}

	/** No dim or blur so you see exactly where it sits. */
	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		float sample = Float.isNaN(KbTracker.lastSigned()) ? -90f : KbTracker.lastSigned();
		KbHud.drawReadout(g, font, sample);
		g.drawCenteredString(font, Component.literal("Drag to move, scroll to resize"), width / 2, 20, 0xFFFFFFFF);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (super.mouseDragged(event, dragX, dragY)) return true;
		KbConfig c = KbConfig.get();
		c.dispX = clamp01(c.dispX + (float) (dragX / width));
		c.dispY = clamp01(c.dispY + (float) (dragY / height));
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		KbConfig c = KbConfig.get();
		c.dispScale = Math.max(0.25f, Math.min(6f, c.dispScale + (float) scrollY * 0.1f));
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
