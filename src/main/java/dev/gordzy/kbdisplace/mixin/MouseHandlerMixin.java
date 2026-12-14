package dev.gordzy.kbdisplace.mixin;

import dev.gordzy.kbdisplace.KbTracker;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** While the spoof is on, scrolling sets the angle instead of switching hotbar slot. */
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void kbdisplace$scroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		if (KbTracker.onScroll(yOffset)) ci.cancel();
	}
}
