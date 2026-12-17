package com.urntt.flight;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.Speed;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Adjusting speeds with the scroll wheel: while the speed key is held, each notch changes the speeds of the module
 * that moves the player by about a tenth of their defaults, as scrolling changes the flying speed in Spectator mode.
 * The new speeds are saved and shown on the action bar.
 */
public final class SpeedScroll {
	public static final String KEY_NAME = "key.flight.adjust_speed";
	/** Action bar message after scrolling: the module's name and its new speeds. */
	public static final String MESSAGE_KEY = "message.flight.speed";

	private static @Nullable KeyMapping key;

	private SpeedScroll() {
	}

	/** Registers the speed key, unbound by default. */
	static void registerKey(final KeyMapping.Category category) {
		key = KeyMappingHelper.registerKeyMapping(
				new KeyMapping(KEY_NAME, InputConstants.UNKNOWN.getValue(), category));
	}

	/**
	 * The module whose speeds the scroll wheel adjusts: Entity Flight while it flies the vehicle the player controls,
	 * else Free Flight while it moves the player, else Creative Flight while the player flies with it active. None in
	 * Spectator mode, whose scroll wheel keeps adjusting its own flying speed.
	 */
	public static Optional<Module> target(final LocalPlayer player) {
		FlightController controller = FlightClient.controller();
		Entity vehicle = player.getControlledVehicle();
		if (vehicle != null && EntityFlight.flies(vehicle)) {
			return Optional.of(Module.ENTITY_FLIGHT);
		}
		if (FreeFlight.moves(player)) {
			return Optional.of(Module.FREE_FLIGHT);
		}
		if (player.getAbilities().flying && !player.isSpectator() && controller.isActive(Module.CREATIVE_FLIGHT)) {
			return Optional.of(Module.CREATIVE_FLIGHT);
		}
		return Optional.empty();
	}

	/**
	 * Adjusts the speeds of the module that moves the player by {@code notches} notches, if the speed key is held,
	 * and shows them on the action bar. Returns whether it did; otherwise the scroll wheel keeps its vanilla use.
	 */
	public static boolean scroll(final Minecraft client, final int notches) {
		LocalPlayer player = client.player;
		if (key == null || !key.isDown() || player == null) {
			return false;
		}
		Optional<Module> target = target(player);
		Optional<ModuleOptions> options = target.flatMap(module -> FlightClient.controller().scroll(module, notches));
		options.ifPresent(adjusted -> player.sendOverlayMessage(message(target.get(), adjusted)));
		return options.isPresent();
	}

	/** The action bar message for {@code module}'s adjustable speeds, for example "Free Flight: 12.1 / 8.3 blocks/s". */
	public static Component message(final Module module, final ModuleOptions options) {
		List<Speed> speeds = Speed.scrollable(module);
		String values = speeds.stream()
				.map(speed -> speed.formatNumber(options.speed(speed)))
				.collect(Collectors.joining(" / "));
		return Component.translatable(MESSAGE_KEY, module.displayName(), speeds.getFirst().unit().format(values));
	}
}
