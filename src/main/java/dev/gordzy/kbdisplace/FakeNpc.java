package dev.gordzy.kbdisplace;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * A practice dummy that only exists on your screen. The server never hears about it: hits on it are handled here
 * (see NpcManager). It runs away from you using your settings, and takes knockback with vanilla's formulas.
 */
public class FakeNpc extends RemotePlayer {
	private int stun = 0;
	private int sinceJump = 0;

	public FakeNpc(ClientLevel level) {
		super(level, new GameProfile(UUID.randomUUID(), "Dummy"));
	}

	@Override
	public PlayerSkin getSkin() {
		Minecraft mc = Minecraft.getInstance();
		if (KbConfig.get().npcSkinYours && mc.player != null) return mc.player.getSkin();
		return super.getSkin();
	}

	/** You hit it. Same maths as a real hit: 0.4 away from you, plus the sprint / Knockback bonus along your aim. */
	public void hit(Player p) {
		if (invulnerableTime > 10) return; // same hit cooldown as a player has
		invulnerableTime = 20;

		double yaw = Math.toRadians(KbTracker.knockbackYaw()); // the yaw the server would have used
		int bonus = KbTracker.knockbackBonus(p);
		knockback(0.4, p.getX() - getX(), p.getZ() - getZ());
		if (bonus > 0) knockback(bonus * 0.5, Math.sin(yaw), -Math.cos(yaw));
		stun = 8; // knockback plays out before it starts running again

		hurtDuration = 10;
		hurtTime = 10;
		level().playLocalSound(getX(), getY(), getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0f, 1.0f, false);
		if (bonus > 0) {
			level().playLocalSound(getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0f, 1.0f, false);
		}
	}

	@Override
	public void aiStep() {
		npcMove();
		super.aiStep();
	}

	private void npcMove() {
		KbConfig cfg = KbConfig.get();
		Player me = Minecraft.getInstance().player;
		if (me == null) return;

		Vec3 v = getDeltaMovement();
		double vx = v.x, vy = v.y, vz = v.z;
		boolean ground = onGround();

		// which way to run: away from you, turned by the angle you set
		double dx = getX() - me.getX(), dz = getZ() - me.getZ();
		float awayYaw = dx * dx + dz * dz < 1.0E-6
			? me.getYRot()
			: (float) (Mth.atan2(dz, dx) * 57.29577951308232) - 90f;
		float runYaw = awayYaw + cfg.npcAngle;
		double rad = Math.toRadians(runYaw);
		double target = cfg.npcSpeed / 20.0; // blocks per tick

		boolean jump = false;
		if (stun > 0) {
			stun--;
			double f = ground ? 0.546 : 0.91; // knockback just slides and decays
			vx *= f;
			vz *= f;
		} else {
			double gain = ground ? 0.2 : 0.03;
			vx += (-Math.sin(rad) * target - vx) * gain;
			vz += (Math.cos(rad) * target - vz) * gain;
			if (target > 0.001) {
				setYRot(runYaw);
				yBodyRot = runYaw;
				yHeadRot = runYaw;
			}
			sinceJump++;
			if (ground) {
				switch (cfg.npcJump) {
					case ALWAYS -> jump = true;
					case INTERVAL -> jump = sinceJump >= cfg.npcJumpInterval;
					case OVER_BLOCKS -> jump = horizontalCollision;
					default -> { }
				}
			}
		}

		if (jump) {
			vy = 0.42;
			sinceJump = 0;
		} else if (ground && vy < 0) {
			vy = 0;
		}
		if (isInWater()) { // float, slowly
			vx *= 0.8;
			vz *= 0.8;
			vy = Math.min(vy + 0.06, 0.15);
		}

		setDeltaMovement(vx, vy, vz);
		move(MoverType.SELF, getDeltaMovement());

		Vec3 after = getDeltaMovement(); // move() zeroes what hit a wall or floor
		setDeltaMovement(after.x, (after.y - 0.08) * 0.98, after.z);

		if (getY() < -70) discard();
	}
}
