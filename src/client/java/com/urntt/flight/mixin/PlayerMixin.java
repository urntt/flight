package com.urntt.flight.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.urntt.flight.FlightClient;
import com.urntt.flight.FreeFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/**
	 * Scales the local player's horizontal flying speed, sprinting or not, by Creative Flight's speed. Other players
	 * and Spectator mode, whose scroll wheel adjusts the speed, keep the vanilla speed.
	 */
	@ModifyExpressionValue(method = "getFlyingSpeed",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
	private float flight$scaleHorizontalFlyingSpeed(final float speed) {
		return (Object) this instanceof LocalPlayer player && !player.isSpectator()
				? speed * FlightClient.controller().creativeFlightSpeedFactor()
				: speed;
	}

	/**
	 * Moves the local player with Free Flight's velocity in place of every vanilla way of moving: walking, flying,
	 * swimming, and gliding. The velocity replaces the motion gravity, jumping, and fluid currents gave the player
	 * this tick.
	 */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void flight$freeFlight(final Vec3 input, final CallbackInfo ci) {
		if (!FreeFlight.moves((Player) (Object) this)) {
			return;
		}
		LocalPlayer player = (LocalPlayer) (Object) this;
		Vec3 velocity = FreeFlight.velocity(player, FlightClient.controller().options());
		player.setDeltaMovement(velocity);
		player.move(MoverType.SELF, velocity);
		ci.cancel();
	}

	/**
	 * Keeps the local player standing during Free Flight when sneak is held, as when flying in Creative mode. Sneaking
	 * on the ground still stops the player at edges: the server, which sees sneak held and the player not flying,
	 * applies that rule to the movement it receives and would move the player back.
	 */
	@ModifyExpressionValue(method = "getDesiredPose",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z"))
	private boolean flight$standDuringFreeFlight(final boolean flying) {
		return flying || FreeFlight.moves((Player) (Object) this);
	}

	/** Keeps the local player from swimming during Free Flight, as when flying in Creative mode. */
	@ModifyExpressionValue(method = "updateSwimming",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z"))
	private boolean flight$noSwimmingDuringFreeFlight(final boolean flying) {
		return flying || FreeFlight.moves((Player) (Object) this);
	}
}
