package com.urntt.flight;

import com.urntt.flight.config.Module;
import net.minecraft.client.player.LocalPlayer;

/**
 * The Jetpack: while jump is held, the local player rises at the speed a jump starts with, and falls as usual once it
 * is let go. Walking stays vanilla.
 */
public final class Jetpack {
	private Jetpack() {
	}

	/**
	 * Whether the Jetpack pushes the local player up this tick: it is active and jump is held, and the player is not
	 * flying with the flight ability, gliding, riding, climbing, or in a liquid, which all move the player their own
	 * way.
	 */
	public static boolean thrusts(final LocalPlayer player) {
		return player.input.keyPresses.jump() && !player.getAbilities().flying && !player.isFallFlying()
				&& !player.isPassenger() && !player.onClimbable() && !player.isInLiquid()
				&& FlightClient.controller().isActive(Module.JETPACK);
	}
}
