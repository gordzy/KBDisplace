package dev.gordzy.kbdisplace;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.function.Supplier;

/**
 * Measures the displacement angle of each hit. Display only: it reads your own aim and sends nothing extra.
 *
 * The server gives a hit its bonus knockback along the yaw from the last movement packet it got. Your click is
 * sent at the start of a client tick, before that tick's movement packet, so the yaw that counts is the one the
 * client sent at the end of the previous tick. We remember that yaw at END_CLIENT_TICK.
 */
public final class KbTracker {
	private static float sentYaw = 0f;
	/** Signed angle of the last hit: negative = aimed left of the target, positive = right. NaN = none. */
	private static float lastSigned = Float.NaN;
	private static long lastTimeMs = 0L;
	private static Supplier<Screen> pendingScreen = null;

	private KbTracker() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player != null) sentYaw = client.player.getYRot();
			if (pendingScreen != null && client.screen == null) {
				client.setScreen(pendingScreen.get());
				pendingScreen = null;
			}
		});
	}

	public static void requestScreen(Supplier<Screen> s) {
		pendingScreen = s;
	}

	public static float lastSigned() {
		return lastSigned;
	}

	public static boolean expired(int hideAfterSeconds) {
		return hideAfterSeconds > 0 && System.currentTimeMillis() - lastTimeMs > hideAfterSeconds * 1000L;
	}

	public static void clear() {
		lastSigned = Float.NaN;
	}

	/** The yaw the server would use for the bonus knockback of a hit right now. */
	public static float sentYaw() {
		return sentYaw;
	}

	/** Extra knockback levels a hit would carry: 1 for a sprint hit, plus the Knockback enchant level. */
	public static int knockbackBonus(Player p) {
		int bonus = p.isSprinting() && p.getAttackStrengthScale(0.5f) > 0.9f ? 1 : 0;
		try {
			var reg = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			var kb = reg.getOrThrow(Enchantments.KNOCKBACK);
			bonus += EnchantmentHelper.getItemEnchantmentLevel(kb, p.getMainHandItem());
		} catch (Throwable t) {
			// no enchant info: just the sprint part
		}
		return bonus;
	}

	private static boolean hasBonus(Player p) {
		return knockbackBonus(p) > 0;
	}

	/** Called when you attack something. */
	public static void onAttack(Player p, Entity target) {
		KbConfig cfg = KbConfig.get();
		if (!cfg.enabled || !(target instanceof LivingEntity)) return;
		if (p != Minecraft.getInstance().player) return;

		double dx = target.getX() - p.getX();
		double dz = target.getZ() - p.getZ();
		float targetYaw = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * 57.29577951308232) - 90f);
		float signed = Mth.wrapDegrees(sentYaw - targetYaw);

		boolean bigEnough = cfg.minAngle == 0 || Math.abs(signed) > cfg.minAngle;
		if (bigEnough && (!cfg.onlyBonusHits || hasBonus(p))) {
			lastSigned = signed;
			lastTimeMs = System.currentTimeMillis();
		} else {
			lastSigned = Float.NaN; // not a displacement: the readout goes away
		}
	}
}
