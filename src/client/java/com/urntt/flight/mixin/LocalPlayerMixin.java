package com.urntt.flight.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.urntt.flight.EntityFlight;
import com.urntt.flight.FlightClient;
import com.urntt.flight.FlightController;
import com.urntt.flight.FreeFlight;
import com.urntt.flight.Jetpack;
import com.urntt.flight.config.Module;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	/**
	 * Lets the local player toggle flight by double-tapping jump in every game mode while Creative Flight is active.
	 * Only the check in {@code aiStep} is changed: the {@code mayfly} ability itself keeps the value the game mode and
	 * the server gave it, so everything else that reads it (fall damage, sprinting while hungry, music) stays vanilla.
	 */
	@ModifyExpressionValue(method = "aiStep",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z"))
	private boolean flight$allowFlightToggle(final boolean mayfly) {
		return mayfly || FlightClient.controller().isActive(Module.CREATIVE_FLIGHT);
	}

	/**
	 * Ends a flight that only this mod allowed once Creative Flight is no longer active, for example after its toggle
	 * key turned it off, so the player is never left flying without the {@code mayfly} ability. When Creative Flight
	 * has just been turned on and its take off on enable option is on, starts a flight instead, as double-tapping jump
	 * would: jumping first when on the ground, and not while swimming or riding.
	 */
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void flight$updateCreativeFlight(final CallbackInfo ci) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		Abilities abilities = player.getAbilities();
		FlightController controller = FlightClient.controller();
		boolean justEnabled = controller.creativeFlightJustEnabled();
		if (abilities.flying && !abilities.mayfly && !controller.isActive(Module.CREATIVE_FLIGHT)) {
			abilities.flying = false;
			player.onUpdateAbilities();
		} else if (justEnabled && controller.options().takeOffOnEnable() && !abilities.flying && !player.isSwimming()
				&& !player.isPassenger()) {
			abilities.flying = true;
			if (player.onGround()) {
				player.jumpFromGround();
			}
			player.onUpdateAbilities();
		}
	}

	/**
	 * Keeps the local player from crouching during Free Flight, where sneak sinks, as when flying in Creative mode. The
	 * first read of {@code Abilities.flying} in {@code aiStep} decides whether the player crouches. Only the local
	 * player is affected: the sneak key still reaches the server, which may show the player crouching to others.
	 */
	@ModifyExpressionValue(method = "aiStep", at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z", opcode = Opcodes.GETFIELD, ordinal = 0))
	private boolean flight$noCrouchingDuringFreeFlight(final boolean flying) {
		return flying || FreeFlight.moves((LocalPlayer) (Object) this);
	}

	/**
	 * Pushes the local player up at the speed a jump starts with while the Jetpack thrusts, right before vanilla
	 * applies the player's movement for the tick. Vanilla gravity then pulls the speed down again until the next tick.
	 */
	@Inject(method = "aiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;aiStep()V"))
	private void flight$jetpackThrust(final CallbackInfo ci) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		if (Jetpack.thrusts(player)) {
			Vec3 movement = player.getDeltaMovement();
			player.setDeltaMovement(movement.x, ((LivingEntityAccessor) player).flight$getJumpPower(), movement.z);
		}
	}

	/** Keeps jump from opening the elytra during Free Flight, where it rises. */
	@WrapOperation(method = "aiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;tryToStartFallFlying()Z"))
	private boolean flight$noGlidingDuringFreeFlight(final LocalPlayer player, final Operation<Boolean> original) {
		return !FreeFlight.moves(player) && original.call(player);
	}

	/**
	 * Scales the vertical push of flying up or down by Creative Flight's speed. Spectator mode keeps the vanilla
	 * speed, which its scroll wheel adjusts.
	 */
	@ModifyExpressionValue(method = "aiStep",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
	private float flight$scaleVerticalFlyingSpeed(final float speed) {
		return ((LocalPlayer) (Object) this).isSpectator()
				? speed
				: speed * FlightClient.controller().creativeFlightSpeedFactor();
	}

	/**
	 * Holds back the jump of a vehicle that Entity Flight flies, such as a horse's leap or a camel's dash, as jump is
	 * also the key that raises it. Without a jumpable vehicle, the jump bar is not shown either.
	 */
	@ModifyReturnValue(method = "jumpableVehicle", at = @At("RETURN"))
	private @Nullable PlayerRideableJumping flight$noVehicleJumpDuringEntityFlight(
			final @Nullable PlayerRideableJumping vehicle) {
		Entity controlled = ((LocalPlayer) (Object) this).getControlledVehicle();
		return controlled != null && EntityFlight.flies(controlled) ? null : vehicle;
	}
}
