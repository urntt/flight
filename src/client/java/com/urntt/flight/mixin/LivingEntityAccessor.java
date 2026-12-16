package com.urntt.flight.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	/** The upward speed a jump starts with, including the jump boost effect and the block underfoot. */
	@Invoker("getJumpPower")
	float flight$getJumpPower();
}
