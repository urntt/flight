package com.urntt.flight.config;

import net.minecraft.network.chat.Component;

/**
 * The mod's modules. Each has its own toggle and toggle key. The modules that move the player themselves exclude each
 * other: turning one of them on turns the others off.
 */
public enum Module {
	/** Lets the player toggle vanilla Creative flight by double-tapping jump in every game mode. */
	CREATIVE_FLIGHT(SettingKeys.CREATIVE_FLIGHT, "key.flight.toggle", true),
	/**
	 * Moves the player at set speeds in every direction, ignoring gravity, friction, and fluids, and hovers without
	 * input.
	 */
	FREE_FLIGHT(SettingKeys.FREE_FLIGHT, "key.flight.toggle_free_flight", true),
	/** Pushes the player up at the speed of a jump while jump is held; the player falls when it is let go. */
	JETPACK(SettingKeys.JETPACK, "key.flight.toggle_jetpack", true),
	/**
	 * Flies the vehicle the player controls at set speeds: the movement keys move it, the vehicle keys raise and
	 * lower it, and without them it sinks at the set descent speed. It moves the vehicle, not the player, so it
	 * combines with the other modules.
	 */
	ENTITY_FLIGHT(SettingKeys.ENTITY_FLIGHT, "key.flight.toggle_entity_flight", false);

	private final String key;
	private final String toggleKeyName;
	private final boolean exclusive;

	Module(final String key, final String toggleKeyName, final boolean exclusive) {
		this.key = key;
		this.toggleKeyName = toggleKeyName;
		this.exclusive = exclusive;
	}

	/** The translation key of the module's name; with {@link SettingKeys#DESCRIPTION}, of its description. */
	public String key() {
		return this.key;
	}

	public Component displayName() {
		return Component.translatable(this.key);
	}

	/** The name of the module's toggle key binding, which is also its translation key. */
	public String toggleKeyName() {
		return this.toggleKeyName;
	}

	/** Whether the module moves the player itself, so that at most one such module is on at a time. */
	public boolean isExclusive() {
		return this.exclusive;
	}
}
