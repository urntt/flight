package com.urntt.flight.config;

import org.jspecify.annotations.Nullable;

/**
 * An immutable set of settings.
 *
 * @param toggles    which modules are on
 * @param options    the modules' options besides their toggles
 * @param sceneRules where the modules may be active and what a reset restores, or {@code null} for everywhere and
 *                   nothing
 */
public record FlightValues(ModuleToggles toggles, ModuleOptions options, @Nullable SceneRules sceneRules)
		implements FlightSettings {
	/** The defaults of the mod's own settings: every module is off, and every server is ruled out. */
	public static final FlightValues DEFAULTS =
			new FlightValues(ModuleToggles.NONE, ModuleOptions.DEFAULTS, SceneRules.DEFAULTS);

	/**
	 * The defaults of the OneConfig settings: every module is off until the player turns it on with the toggle on the
	 * mod's OneConfig card, and then applies in singleplayer and on every server.
	 */
	public static final FlightValues ONECONFIG_DEFAULTS =
			new FlightValues(ModuleToggles.NONE, ModuleOptions.DEFAULTS, null);

	/** Applied in disabled mode: every module is off, and nothing would turn one on. */
	public static final FlightValues DISABLED =
			new FlightValues(ModuleToggles.NONE, ModuleOptions.DEFAULTS, SceneRules.DEFAULTS);

	/** Copies the current values of {@code settings}. */
	public static FlightValues copyOf(final FlightSettings settings) {
		return new FlightValues(settings.toggles(), settings.options(), settings.sceneRules());
	}
}
