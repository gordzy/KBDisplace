package dev.gordzy.kbdisplace;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

/** Spawns and removes the practice dummy and keeps its hits and clicks away from the server. */
public final class NpcManager {
	private static FakeNpc npc = null;
	private static int nextId = -1_000_000;

	private NpcManager() {}

	public static void init() {
		// A hit on the dummy is handled here and never sent: the server has no such entity.
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (entity instanceof FakeNpc dummy) {
				dummy.hit(player);
				player.resetAttackStrengthTicker();
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
			entity instanceof FakeNpc ? InteractionResult.FAIL : InteractionResult.PASS);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (npc == null) return;
			if (npc.isRemoved() || client.level == null || npc.level() != client.level) {
				npc = null; // left the world or it was removed
			} else if (client.player != null && npc.distanceToSqr(client.player) > 120.0 * 120.0) {
				remove(); // ran off far enough
			}
		});
	}

	public static boolean exists() {
		return npc != null && !npc.isRemoved();
	}

	public static void remove() {
		if (npc != null) {
			npc.discard();
			npc = null;
		}
	}

	/** Puts a dummy about four blocks in front of you. */
	public static void spawn() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		remove();

		FakeNpc n = new FakeNpc(mc.level);
		n.setId(nextId--);
		double yaw = Math.toRadians(mc.player.getYRot());
		n.setPos(mc.player.getX() - Math.sin(yaw) * 4.0, mc.player.getY(), mc.player.getZ() + Math.cos(yaw) * 4.0);
		n.setYRot(mc.player.getYRot());
		for (int i = 0; i < 3 && !mc.level.noCollision(n); i++) n.setPos(n.getX(), n.getY() + 1.0, n.getZ());
		mc.level.addEntity(n);
		npc = n;
	}

	public static void toggle() {
		if (exists()) remove();
		else spawn();
	}
}
