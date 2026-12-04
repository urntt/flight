package com.urntt.flight.config;

import org.jspecify.annotations.Nullable;

/**
 * An immutable set of settings.
 *
 * @param enabled    the main toggle
 * @param sceneRules where the feature may be active and what a reset restores, or {@code null} for everywhere and
 *                   nothing
 */
public record FlightValues(boolean enabled, @Nullable SceneRules sceneRules) implements FlightSettings {
	/** The defaults of the mod's own settings: the feature is off, and every server is ruled out. */
	public static final FlightValues DEFAULTS = new FlightValues(false, SceneRules.DEFAULTS);

	/**
	 * The defaults of the OneConfig settings: the feature is off until the player turns it on with the toggle on the
	 * mod's OneConfig card, and then applies in singleplayer and on every server.
	 */
	public static final FlightValues ONECONFIG_DEFAULTS = new FlightValues(false, null);

	/** Applied in disabled mode: the feature is off, and nothing would turn it on. */
	public static final FlightValues DISABLED = new FlightValues(false, SceneRules.DEFAULTS);

	/** Copies the current values of {@code settings}. */
	public static FlightValues copyOf(final FlightSettings settings) {
		return new FlightValues(settings.enabled(), settings.sceneRules());
	}
}
