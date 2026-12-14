package dev.gordzy.kbdisplace;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;

/**
 * Works out the displacement angle of each hit and (optionally) spoofs the rotation sent with it.
 *
 * The server gives a hit its bonus knockback along the yaw from the last movement packet it got. Your click is
 * sent at the start of a client tick, before that tick's movement packet, so the yaw that counts is the one the
 * client sent at the end of the previous tick. We remember that yaw at END_CLIENT_TICK.
 */
public final class KbTracker {
	private static float sentYaw = 0f;
	/** Signed angle of the last hit: negative = aimed left of the target, positive = right. NaN = none yet. */
	private static float lastSigned = Float.NaN;
	private static long lastTimeMs = 0L;
	private static boolean spoofedThisHit = false;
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

	/** Seconds since the last hit, for the optional auto-hide. */
	public static boolean expired(int hideAfterSeconds) {
		return hideAfterSeconds > 0 && System.currentTimeMillis() - lastTimeMs > hideAfterSeconds * 1000L;
	}

	public static void clear() {
		lastSigned = Float.NaN;
	}

	private static boolean hasBonus(Player p) {
		if (p.isSprinting() && p.getAttackStrengthScale(0.5f) > 0.9f) return true;
		try {
			var reg = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			var kb = reg.getOrThrow(Enchantments.KNOCKBACK);
			return EnchantmentHelper.getItemEnchantmentLevel(kb, p.getMainHandItem()) > 0;
		} catch (Throwable t) {
			return false;
		}
	}

	private static void send(float yaw, Player p) {
		ClientPacketListener conn = Minecraft.getInstance().getConnection();
		if (conn != null) {
			conn.send(new ServerboundMovePlayerPacket.Rot(yaw, p.getXRot(), p.onGround(), p.horizontalCollision));
		}
	}

	/** Called right before the attack packet is sent. */
	public static void beforeAttack(Player p, Entity target) {
		spoofedThisHit = false;
		KbConfig cfg = KbConfig.get();
		if (!cfg.enabled || !(target instanceof LivingEntity)) return;
		if (p != Minecraft.getInstance().player) return;

		double dx = target.getX() - p.getX();
		double dz = target.getZ() - p.getZ();
		float targetYaw = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * 57.29577951308232) - 90f);

		float signed;
		if (cfg.spoofOn) { // spoofs every hit, bonus or not
			send(targetYaw + cfg.spoofAngle, p);
			spoofedThisHit = true;
			signed = cfg.spoofAngle;
		} else {
			signed = Mth.wrapDegrees(sentYaw - targetYaw);
		}

		// The readout only counts hits above the threshold (and bonus hits, if that's on).
		boolean bigEnough = cfg.minAngle == 0 || Math.abs(signed) > cfg.minAngle;
		if (bigEnough && (!cfg.onlyBonusHits || hasBonus(p))) {
			lastSigned = signed;
			lastTimeMs = System.currentTimeMillis();
		} else {
			lastSigned = Float.NaN; // not a displacement: the readout goes away
		}
	}

	/** Called right after the attack packet is sent: puts the real rotation back on the server. */
	public static void afterAttack(Player p) {
		if (spoofedThisHit) {
			send(p.getYRot(), p);
			spoofedThisHit = false;
		}
	}

	/** Scroll handling. Returns true if the scroll was used (so the hotbar must not change). */
	public static boolean onScroll(double amount) {
		KbConfig cfg = KbConfig.get();
		if (!cfg.enabled || !cfg.spoofOn || amount == 0) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen != null || mc.player == null) return false;
		int next = cfg.spoofAngle + (amount > 0 ? 1 : -1) * cfg.scrollStep; // up = right, down = left
		if (cfg.lock180) {
			next = Math.max(-180, Math.min(180, next));
		} else {
			while (next > 180) next -= 360; // carry on round to the other side
			while (next < -180) next += 360;
		}
		cfg.spoofAngle = next;
		KbConfig.save();
		return true;
	}

	public static String describeAngle(int a) {
		if (a == 0) return "straight";
		return Math.abs(a) + "° " + (a < 0 ? "left" : "right");
	}
}
