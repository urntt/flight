package com.urntt.flight.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.urntt.flight.SpeedScroll;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/**
	 * While the speed key is held and a module moves the player, lets the scroll wheel adjust that module's speeds
	 * instead of switching the hotbar slot. Spectator mode never gets here: its scroll wheel adjusts its own flying
	 * speed.
	 */
	@WrapOperation(method = "onScroll",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
	private void flight$adjustSpeed(final Inventory inventory, final int slot, final Operation<Void> original,
			@Local final int wheel) {
		if (!SpeedScroll.scroll(Minecraft.getInstance(), wheel)) {
			original.call(inventory, slot);
		}
	}
}
