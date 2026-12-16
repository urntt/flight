package com.urntt.flight;

import com.urntt.flight.config.Module;
import com.urntt.flight.config.ModuleOptions;
import com.urntt.flight.config.Speed;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * Free Flight's movement: the local player moves at the set speeds in the directions the movement keys point, and
 * hovers without input. The velocity is set every tick instead of being added to, so gravity, friction, and fluids,
 * including their currents, have no effect.
 */
public final class FreeFlight {
	private FreeFlight() {
	}

	/**
	 * Whether Free Flight moves {@code entity}: it is the local player, Free Flight is active, and the player neither
	 * rides nor is in Spectator mode, which keeps its own flight.
	 */
	public static boolean moves(final Entity entity) {
		return entity instanceof LocalPlayer player && !player.isSpectator() && !player.isPassenger()
				&& FlightClient.controller().isActive(Module.FREE_FLIGHT);
	}

	/** The velocity for this tick, in blocks per tick, from the player's keys, view, and the speed settings. */
	public static Vec3 velocity(final LocalPlayer player, final ModuleOptions options) {
		return velocity(player.input.keyPresses, player.getYRot(),
				Speed.perTick(options.speed(Speed.FREE_FLIGHT_HORIZONTAL)),
				Speed.perTick(options.speed(Speed.FREE_FLIGHT_VERTICAL)));
	}

	/**
	 * The velocity for the pressed keys and the view's yaw, in blocks per tick. Forward and sideways movement add up
	 * to the horizontal speed, so moving diagonally is not faster; jump rises and sneak sinks.
	 */
	public static Vec3 velocity(final Input keys, final float yRot, final double horizontal, final double vertical) {
		double forward = axis(keys.forward(), keys.backward());
		double left = axis(keys.left(), keys.right());
		double length = Math.hypot(forward, left);
		double scale = length == 0.0 ? 0.0 : horizontal / length;
		double yaw = Math.toRadians(yRot);
		double sin = Math.sin(yaw);
		double cos = Math.cos(yaw);
		return new Vec3((left * cos - forward * sin) * scale, axis(keys.jump(), keys.shift()) * vertical,
				(forward * cos + left * sin) * scale);
	}

	private static double axis(final boolean positive, final boolean negative) {
		return (positive ? 1.0 : 0.0) - (negative ? 1.0 : 0.0);
	}
}
