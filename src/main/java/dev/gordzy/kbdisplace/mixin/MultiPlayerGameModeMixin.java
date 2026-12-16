package dev.gordzy.kbdisplace.mixin;

import dev.gordzy.kbdisplace.FakeNpc;
import dev.gordzy.kbdisplace.KbTracker;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void kbdisplace$onAttack(Player player, Entity target, CallbackInfo ci) {
		KbTracker.onAttack(player, target);
		if (target instanceof FakeNpc dummy) { // client-only dummy: handle it here, send nothing
			dummy.hit(player);
			player.resetAttackStrengthTicker();
			ci.cancel();
		}
	}
}
