package com.urntt.flight.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.urntt.flight.EntityFlight;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/**
	 * Flies a ridden mob, such as a saddled horse or a happy ghast, with Entity Flight in place of its own travel. The
	 * mob still turns as the rider looks in {@code tickRidden}, which runs before.
	 */
	@WrapOperation(method = "travelRidden",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"))
	private void flight$flyRiddenMob(final LivingEntity vehicle, final Vec3 input, final Operation<Void> original) {
		if (EntityFlight.flies(vehicle)) {
			EntityFlight.move(vehicle);
		} else {
			original.call(vehicle, input);
		}
	}
}
