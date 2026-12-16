package com.urntt.flight.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.urntt.flight.FlightClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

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
}
