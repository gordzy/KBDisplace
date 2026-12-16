package dev.gordzy.kbdisplace;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class KbMod implements ClientModInitializer {
	private static KeyMapping spoofKey;

	@Override
	public void onInitializeClient() {
		KbConfig.load();
		KbTracker.init();
		KbHud.init();
		NpcManager.init();

		KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("kbdisplace", "main"));
		spoofKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.kbdisplace.spoof",
			InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, cat));

		KeyMapping npcKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.kbdisplace.npc",
			InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, cat));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (npcKey.consumeClick()) NpcManager.toggle();
			while (spoofKey.consumeClick()) {
				KbConfig c = KbConfig.get();
				c.spoofOn = !c.spoofOn;
				KbConfig.save();
			}
		});

		// /kbd           settings menu
		// /kbd hud       move the readout and icon
		// /kbd toggle    mod on/off
		// /kbd spoof [on|off|<angle>]   spoof on/off, or set the angle (-180 left .. 180 right)
		// /kbd clear     wipe the readout
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(ClientCommandManager.literal("kbd")
				.executes(ctx -> { KbTracker.requestScreen(SettingsScreen::new); return Command.SINGLE_SUCCESS; })
				.then(ClientCommandManager.literal("hud").executes(ctx -> {
					KbTracker.requestScreen(() -> new HudEditScreen(null));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommandManager.literal("toggle").executes(ctx -> {
					KbConfig c = KbConfig.get();
					c.enabled = !c.enabled;
					KbConfig.save();
					ctx.getSource().sendFeedback(Component.literal("KB Displace " + (c.enabled ? "enabled" : "disabled")));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommandManager.literal("spoof")
					.then(ClientCommandManager.literal("on").executes(ctx -> setSpoof(ctx.getSource(), true)))
					.then(ClientCommandManager.literal("off").executes(ctx -> setSpoof(ctx.getSource(), false)))
					.then(ClientCommandManager.argument("angle", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-180, 180))
						.executes(ctx -> {
							KbConfig c = KbConfig.get();
							c.spoofAngle = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "angle");
							KbConfig.save();
							ctx.getSource().sendFeedback(Component.literal("Spoof angle: " + KbTracker.describeAngle(c.spoofAngle)));
							return Command.SINGLE_SUCCESS;
						})))
				.then(ClientCommandManager.literal("npc")
					.executes(ctx -> { NpcManager.toggle(); return Command.SINGLE_SUCCESS; })
					.then(ClientCommandManager.literal("spawn").executes(ctx -> { NpcManager.spawn(); return Command.SINGLE_SUCCESS; }))
					.then(ClientCommandManager.literal("remove").executes(ctx -> { NpcManager.remove(); return Command.SINGLE_SUCCESS; })))
				.then(ClientCommandManager.literal("clear").executes(ctx -> {
					KbTracker.clear();
					return Command.SINGLE_SUCCESS;
				}))));
	}

	public static String keyName() {
		return spoofKey.getTranslatedKeyMessage().getString();
	}

	/** Rebinds the toggle key (same binding as in Options > Controls). */
	public static void rebind(int glfwKey) {
		spoofKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(glfwKey));
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	private static int setSpoof(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource src, boolean on) {
		KbConfig c = KbConfig.get();
		c.spoofOn = on;
		KbConfig.save();
		src.sendFeedback(Component.literal("Spoof " + (on ? "ON" : "OFF")));
		return Command.SINGLE_SUCCESS;
	}
}
