package dev.gordzy.kbdisplace;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.Command;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.network.chat.Component;

public class KbMod implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KbConfig.load();
		KbTracker.init();
		KbHud.init();
		NpcManager.init();

		KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("kbdisplace", "main"));
		KeyMapping npcKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.kbdisplace.npc",
			InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, cat));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (npcKey.consumeClick()) NpcManager.toggle();
		});

		// /kbd or /kbdisplace   settings menu
		// /kbd hud       move the number
		// /kbd toggle    mod on/off
		// /kbd npc [spawn|remove]   practice dummy
		// /kbd clear     wipe the readout
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(root("kbd"));
			dispatcher.register(root("kbdisplace"));
		});
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> root(String name) {
		return ClientCommandManager.literal(name)
				.executes(ctx -> { KbTracker.requestScreen(SettingsScreen::new); return Command.SINGLE_SUCCESS; })
				.then(ClientCommandManager.literal("hud").executes(ctx -> {
					KbTracker.requestScreen(() -> new HudEditScreen(null));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommandManager.literal("toggle").executes(ctx -> {
					KbConfig c = KbConfig.get();
					c.enabled = !c.enabled;
					KbConfig.save();
					ctx.getSource().sendFeedback(Component.literal("Popper's KB Displace Indicator " + (c.enabled ? "enabled" : "disabled")));
					return Command.SINGLE_SUCCESS;
				}))
				.then(ClientCommandManager.literal("npc")
					.executes(ctx -> { NpcManager.toggle(); return Command.SINGLE_SUCCESS; })
					.then(ClientCommandManager.literal("spawn").executes(ctx -> { NpcManager.spawn(); return Command.SINGLE_SUCCESS; }))
					.then(ClientCommandManager.literal("remove").executes(ctx -> { NpcManager.remove(); return Command.SINGLE_SUCCESS; })))
				.then(ClientCommandManager.literal("clear").executes(ctx -> {
					KbTracker.clear();
					return Command.SINGLE_SUCCESS;
				}));
	}
}
