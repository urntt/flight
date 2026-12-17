package com.urntt.flight.config;

import org.jspecify.annotations.Nullable;

/**
 * An immutable set of settings.
 *
 * @param masterEnabled whether the modules may be active at all; see {@link FlightSettings#masterEnabled()}
 * @param toggles       which modules are on
 * @param options       the modules' options besides their toggles
 * @param sceneRules    where the modules may be active and what a reset restores, or {@code null} for everywhere and
 *                      nothing
 */
public record FlightValues(boolean masterEnabled, ModuleToggles toggles, ModuleOptions options,
		@Nullable SceneRules sceneRules) implements FlightSettings {
	/** The defaults of the mod's own settings: every module is off, and every server is ruled out. */
	public static final FlightValues DEFAULTS =
			new FlightValues(true, ModuleToggles.NONE, ModuleOptions.DEFAULTS, SceneRules.DEFAULTS);

	/**
	 * The defaults of the OneConfig settings: the master toggle on the mod's OneConfig card is off, so every module is
	 * off until the player turns it on, and then the modules apply in singleplayer and on every server. Creative
	 * Flight is on, so that turning the card on works as it did in 1.x, when the card only switched Creative Flight.
	 */
	public static final FlightValues ONECONFIG_DEFAULTS =
			new FlightValues(false, ModuleToggles.of(Module.CREATIVE_FLIGHT), ModuleOptions.DEFAULTS, null);

	/** Applied in disabled mode: every module is off, and nothing would turn one on. */
	public static final FlightValues DISABLED =
			new FlightValues(true, ModuleToggles.NONE, ModuleOptions.DEFAULTS, SceneRules.DEFAULTS);

	/** Copies the current values of {@code settings}. */
	public static FlightValues copyOf(final FlightSettings settings) {
		return new FlightValues(settings.masterEnabled(), settings.toggles(), settings.options(), settings.sceneRules());
	}
}
