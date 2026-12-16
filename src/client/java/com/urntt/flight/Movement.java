package com.urntt.flight;

import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/** Turns the movement keys into a horizontal velocity, as Free Flight and Entity Flight move. */
public final class Movement {
	private Movement() {
	}

	/**
	 * The horizontal velocity, in blocks per tick, for the pressed movement keys and the view's yaw. Forward and
	 * sideways movement add up to {@code speed}, so moving diagonally is not faster.
	 */
	public static Vec3 horizontal(final Input keys, final float yRot, final double speed) {
		double forward = axis(keys.forward(), keys.backward());
		double left = axis(keys.left(), keys.right());
		double length = Math.hypot(forward, left);
		double scale = length == 0.0 ? 0.0 : speed / length;
		double yaw = Math.toRadians(yRot);
		double sin = Math.sin(yaw);
		double cos = Math.cos(yaw);
		return new Vec3((left * cos - forward * sin) * scale, 0.0, (forward * cos + left * sin) * scale);
	}

	/** One for {@code positive} alone, minus one for {@code negative} alone, and zero for both or neither. */
	public static double axis(final boolean positive, final boolean negative) {
		return (positive ? 1.0 : 0.0) - (negative ? 1.0 : 0.0);
	}
}
