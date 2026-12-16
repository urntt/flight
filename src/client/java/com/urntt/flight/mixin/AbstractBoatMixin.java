package com.urntt.flight.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.urntt.flight.EntityFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractBoat.class)
public abstract class AbstractBoatMixin {
	@Shadow
	private float deltaRotation;

	/**
	 * Flies a boat with Entity Flight in place of its floating, which applies gravity, buoyancy, and friction and pulls
	 * a boat that comes down onto water up to the surface. The boat faces where the player looks, since the sideways
	 * keys strafe instead of turning it, and it stops turning, as its turn also turns the player. The boat's tick then
	 * moves it by the velocity set here.
	 */
	@WrapOperation(method = "tick",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;floatBoat()V"))
	private void flight$flyBoat(final AbstractBoat boat, final Operation<Void> original) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !EntityFlight.flies(boat)) {
			original.call(boat);
			return;
		}
		this.deltaRotation = 0.0F;
		boat.setYRot(player.getYRot());
		boat.setDeltaMovement(EntityFlight.velocity());
	}

	/** Keeps the movement keys from paddling and turning a boat that Entity Flight flies. */
	@WrapOperation(method = "tick",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;controlBoat()V"))
	private void flight$noPaddlingDuringEntityFlight(final AbstractBoat boat, final Operation<Void> original) {
		if (EntityFlight.flies(boat)) {
			boat.setPaddleState(false, false);
		} else {
			original.call(boat);
		}
	}
}
