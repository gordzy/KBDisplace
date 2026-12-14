package dev.gordzy.kbdisplace;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** Slider with a label, a range, a step and a custom text for the current value. */
public class ValueSlider extends AbstractSliderButton {
	private final String label;
	private final double min, max, step;
	private final DoubleFunction<String> text;
	private final DoubleConsumer onChange;

	public ValueSlider(int x, int y, int w, int h, String label, double min, double max, double current, double step,
					   DoubleFunction<String> text, DoubleConsumer onChange) {
		super(x, y, w, h, Component.empty(), (current - min) / (max - min));
		this.label = label;
		this.min = min;
		this.max = max;
		this.step = step;
		this.text = text;
		this.onChange = onChange;
		updateMessage();
	}

	private double actual() {
		double raw = min + value * (max - min);
		return Math.max(min, Math.min(max, Math.round(raw / step) * step));
	}

	public void setActual(double v) {
		this.value = Math.max(0.0, Math.min(1.0, (v - min) / (max - min)));
		updateMessage();
	}

	@Override
	protected void updateMessage() {
		if (label == null) return; // super constructor calls this before our fields exist
		setMessage(Component.literal(label.isEmpty() ? text.apply(actual()) : label + ": " + text.apply(actual())));
	}

	@Override
	protected void applyValue() {
		onChange.accept(actual());
	}
}
