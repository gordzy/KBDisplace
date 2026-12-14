package dev.gordzy.kbdisplace;

import com.mojang.brigadier.Command;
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

		// /kbd or /kbdisplace   settings menu
		// /kbd hud       move the number
		// /kbd toggle    mod on/off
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
				.then(ClientCommandManager.literal("clear").executes(ctx -> {
					KbTracker.clear();
					return Command.SINGLE_SUCCESS;
				}));
	}
}
