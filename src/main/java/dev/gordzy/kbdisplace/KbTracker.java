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

import org.lwjgl.glfw.GLFW;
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
	/** Set while a KB bind is making its attack: the angle to send. */
	private static Integer oneShotAngle = null;
	private static boolean[] wasDown = new boolean[0];

	private KbTracker() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player != null) sentYaw = client.player.getYRot();
			pollBinds(client);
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

	private static float dummyYaw = 0f;

	/** The yaw a hit on the practice dummy uses for its bonus knockback (your spoofed yaw if you're spoofing). */
	public static float knockbackYaw() {
		return dummyYaw;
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
		Integer forced = oneShotAngle != null ? oneShotAngle : attackBindAngle();
		if (forced != null || cfg.spoofOn) { // spoofs every hit, bonus or not
			int angle = forced != null ? forced : cfg.spoofAngle;
			boolean dummy = target instanceof FakeNpc; // the dummy isn't on the server: nothing to send
			if (!dummy) {
				send(targetYaw + angle, p);
				spoofedThisHit = true;
			}
			dummyYaw = targetYaw + angle;
			signed = angle;
		} else {
			dummyYaw = sentYaw;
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

	private static long lastScrollBindMs = 0L;
	private static final boolean[] ctlDown = new boolean[2];

	/** Moves the spoof angle one step: dir +1 = right, -1 = left. */
	private static void stepAngle(int dir) {
		KbConfig cfg = KbConfig.get();
		int next = cfg.spoofAngle + dir * cfg.scrollStep;
		if (cfg.lock180) {
			next = Math.max(-180, Math.min(180, next));
		} else {
			while (next > 180) next -= 360; // carry on round to the other side
			while (next < -180) next += 360;
		}
		cfg.spoofAngle = next;
		KbConfig.save();
	}

	/** Scroll handling. Returns true if the scroll was used (so the hotbar must not change). */
	public static boolean onScroll(double amount) {
		KbConfig cfg = KbConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.enabled || amount == 0 || mc.screen != null || mc.player == null) return false;
		boolean up = amount > 0;
		int type = up ? KbConfig.TYPE_SCROLL_UP : KbConfig.TYPE_SCROLL_DOWN;

		KbConfig.Bind bind = find(type, 0);
		KbConfig.Input ctl = up ? cfg.turnRight : cfg.turnLeft;
		boolean ctlOk = cfg.spoofOn && ctl.type == type && (ctl.mod == -1 || down(ctl.mod));
		int bindScore = bind == null ? -1 : bind.mod != -1 ? 1 : 0;
		int ctlScore = !ctlOk ? -1 : ctl.mod != -1 ? 1 : 0;
		if (bindScore < 0 && ctlScore < 0) return false;

		if (ctlScore > bindScore) { // the more specific one wins, e.g. Shift + scroll beats plain scroll
			stepAngle(up ? 1 : -1);
		} else {
			long now = System.currentTimeMillis();
			if (now - lastScrollBindMs >= cfg.scrollBindDelayMs) {
				lastScrollBindMs = now;
				attackWith(bind.angle);
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- KB binds

	private static boolean down(int key) {
		long w = Minecraft.getInstance().getWindow().handle();
		return GLFW.glfwGetKey(w, key) == GLFW.GLFW_PRESS;
	}

	private static boolean mouseDown(int button) {
		long w = Minecraft.getInstance().getWindow().handle();
		return GLFW.glfwGetMouseButton(w, button) == GLFW.GLFW_PRESS;
	}

	/** The bind for this trigger whose modifier is held. A bind with a modifier beats one without. */
	private static KbConfig.Bind find(int type, int code) {
		KbConfig.Bind best = null;
		for (KbConfig.Bind b : KbConfig.get().binds) {
			if (b.type != type) continue;
			if ((type == KbConfig.TYPE_KEY || type == KbConfig.TYPE_MOUSE) && b.code != code) continue;
			if (b.mod != -1 && !down(b.mod)) continue;
			if (best == null || (b.mod != -1 && best.mod == -1)) best = b;
		}
		return best;
	}

	/** Left-click binds ride on your normal attack: with the modifier held, that attack uses the bind's angle. */
	private static Integer attackBindAngle() {
		KbConfig.Bind b = find(KbConfig.TYPE_MOUSE, 0);
		return b == null ? null : b.angle;
	}

	/** Attacks whatever you're looking at, sending the given angle with the hit. */
	private static void attackWith(int angle) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gameMode == null || mc.screen != null) return;
		if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit) {
			oneShotAngle = angle;
			try {
				mc.gameMode.attack(mc.player, hit.getEntity());
			} finally {
				oneShotAngle = null;
			}
			mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		} else {
			// nobody there: still swing, like a normal miss
			mc.player.resetAttackStrengthTicker();
			mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		}
	}

	private static boolean inputDown(KbConfig.Input in) {
		if (in.type == KbConfig.TYPE_KEY) return down(in.code);
		if (in.type == KbConfig.TYPE_MOUSE) return mouseDown(in.code);
		return false;
	}

	/** Key and mouse-button binds, checked every tick. (Scroll binds are handled in onScroll; left click rides on attacks.) */
	private static void pollBinds(Minecraft mc) {
		KbConfig cfg = KbConfig.get();
		var binds = cfg.binds;
		if (wasDown.length != binds.size()) wasDown = new boolean[binds.size()];
		for (int i = 0; i < binds.size(); i++) {
			KbConfig.Bind b = binds.get(i);
			boolean now;
			if (b.type == KbConfig.TYPE_KEY) now = down(b.code);
			else if (b.type == KbConfig.TYPE_MOUSE && b.code != 0) now = mouseDown(b.code);
			else continue;
			boolean modOk = b.mod == -1 || down(b.mod);
			if (now && !wasDown[i] && modOk && cfg.enabled && mc.screen == null && mc.player != null) attackWith(b.angle);
			wasDown[i] = now;
		}

		// keys / mouse buttons that turn the spoof angle (scroll ones are handled in onScroll)
		KbConfig.Input[] ctls = {cfg.turnRight, cfg.turnLeft};
		for (int i = 0; i < 2; i++) {
			KbConfig.Input in = ctls[i];
			boolean now = inputDown(in);
			boolean modOk = in.mod == -1 || down(in.mod);
			if (now && !ctlDown[i] && modOk && cfg.enabled && cfg.spoofOn && mc.screen == null && mc.player != null) {
				stepAngle(i == 0 ? 1 : -1);
			}
			ctlDown[i] = now;
		}
	}

	public static String describeAngle(int a) {
		if (a == 0) return "straight";
		return Math.abs(a) + "° " + (a < 0 ? "left" : "right");
	}
}
