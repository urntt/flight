package com.urntt.flight;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.flight.config.FlightConfig;
import com.urntt.flight.config.FlightConfigScreen;
import com.urntt.flight.config.Module;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class FlightClient implements ClientModInitializer {
	public static final String MOD_ID = "flight";
	public static final String OPEN_SETTINGS_KEY_NAME = "key.flight.open_settings";

	/** Action bar message shown when a toggle key is pressed on a server the multiplayer rules rule out. */
	public static final Component BLOCKED_MESSAGE = Component.translatable("message.flight.blocked");
	/** Action bar message shown when a toggle key is pressed while disabled mode is selected. */
	public static final Component UNAVAILABLE_MESSAGE = Component.translatable("message.flight.unavailable");
	/** Action bar message shown when a toggle key is pressed while the master toggle on the OneConfig card is off. */
	public static final Component MASTER_OFF_MESSAGE = Component.translatable("message.flight.master_off");

	private static FlightConfig config;
	private static FlightController controller;

	@Override
	public void onInitializeClient() {
		config = FlightConfig.load(FlightConfig.defaultPath());
		controller = new FlightController(config::effective, config::editable);

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "general"));
		Map<Module, KeyMapping> toggleKeys = new EnumMap<>(Module.class);
		for (Module module : Module.values()) {
			toggleKeys.put(module, KeyMappingHelper.registerKeyMapping(
					new KeyMapping(module.toggleKeyName(), InputConstants.UNKNOWN.getValue(), category)));
		}
		KeyMapping openSettingsKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping(OPEN_SETTINGS_KEY_NAME, InputConstants.UNKNOWN.getValue(), category));
		EntityFlight.registerKeys(category);
		SpeedScroll.registerKey(category);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			toggleKeys.forEach((module, key) -> {
				while (key.consumeClick()) {
					toggle(client, module);
				}
			});
			while (openSettingsKey.consumeClick()) {
				FlightConfigScreen.open(client);
			}
		});

		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> controller.onJoin(Scene.of(client)));
		// The disconnect event may arrive on the network thread; the controller is only used on the client thread.
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(controller::onDisconnect));
	}

	public static FlightConfig config() {
		return config;
	}

	public static FlightController controller() {
		return controller;
	}

	/**
	 * Flips the toggle of {@code module} in the settings of the configuration mode and shows the outcome on the action
	 * bar.
	 */
	private static void toggle(final Minecraft client, final Module module) {
		Component message = switch (controller.toggle(module)) {
			case ENABLED -> CommonComponents.optionStatus(module.displayName(), true);
			case DISABLED -> CommonComponents.optionStatus(module.displayName(), false);
			case BLOCKED -> BLOCKED_MESSAGE;
			case UNAVAILABLE -> UNAVAILABLE_MESSAGE;
			case MASTER_OFF -> MASTER_OFF_MESSAGE;
		};
		if (client.player != null) {
			client.player.sendOverlayMessage(message);
		}
	}
}
