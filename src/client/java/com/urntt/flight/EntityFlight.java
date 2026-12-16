package com.urntt.flight;

import com.mojang.blaze3d.platform.InputConstants;
import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.Speed;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entity Flight: the vehicle the local player controls moves at the set speeds. The movement keys move it in the
 * directions they point from the player's view, the vehicle keys raise and lower it, and without them it sinks at the
 * descent speed, which hovers by default. The velocity is set every tick instead of being added to, so gravity,
 * friction, and fluids have no effect, and the vehicle's own jumps are held back.
 */
public final class EntityFlight {
	public static final String ASCEND_KEY_NAME = "key.flight.vehicle_ascend";
	public static final String DESCEND_KEY_NAME = "key.flight.vehicle_descend";

	private static @Nullable KeyMapping ascendKey;
	private static @Nullable KeyMapping descendKey;

	private EntityFlight() {
	}

	/**
	 * Registers the vehicle keys: Space, as jump, raises the vehicle, and Left Control, as sprint, lowers it, so that
	 * sneak still dismounts. Vanilla lets several key bindings share a key and does not mark defaults that do.
	 */
	static void registerKeys(final KeyMapping.Category category) {
		ascendKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(ASCEND_KEY_NAME, InputConstants.KEY_SPACE, category));
		descendKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping(DESCEND_KEY_NAME, InputConstants.KEY_LCONTROL, category));
	}

	/**
	 * Whether Entity Flight moves {@code vehicle}: it is the vehicle the local player controls, and Entity Flight is
	 * active. The player controls a vehicle that follows the player's input on this client, such as a boat, a
	 * saddled horse, or a pig steered with a carrot on a stick, but not a minecart.
	 */
	public static boolean flies(final Entity vehicle) {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && vehicle == player.getControlledVehicle()
				&& FlightClient.controller().isActive(Module.ENTITY_FLIGHT);
	}

	/** Moves the vehicle the player controls one tick at the velocity Entity Flight gives it. */
	public static void move(final Entity vehicle) {
		vehicle.setDeltaMovement(velocity());
		vehicle.move(MoverType.SELF, vehicle.getDeltaMovement());
	}

	/** The velocity for this tick, in blocks per tick, from the player's keys, view, and the speed settings. */
	public static Vec3 velocity() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return Vec3.ZERO;
		}
		ModuleOptions options = FlightClient.controller().options();
		return velocity(player.input.keyPresses, isDown(ascendKey), isDown(descendKey), player.getYRot(),
				Speed.perTick(options.speed(Speed.ENTITY_FLIGHT_HORIZONTAL)),
				Speed.perTick(options.speed(Speed.ENTITY_FLIGHT_VERTICAL)),
				Speed.perTick(options.speed(Speed.ENTITY_FLIGHT_DESCENT)));
	}

	/**
	 * The velocity for the pressed keys and the view's yaw, in blocks per tick: the movement keys move horizontally
	 * as {@link Movement#horizontal} does, the vehicle keys rise and sink at {@code vertical}, holding both stays at
	 * the same height, and holding neither sinks at {@code descent}.
	 */
	public static Vec3 velocity(final Input keys, final boolean ascend, final boolean descend, final float yRot,
			final double horizontal, final double vertical, final double descent) {
		double y = ascend || descend ? Movement.axis(ascend, descend) * vertical : -descent;
		return Movement.horizontal(keys, yRot, horizontal).add(0.0, y, 0.0);
	}

	private static boolean isDown(final @Nullable KeyMapping key) {
		return key != null && key.isDown();
	}
}
