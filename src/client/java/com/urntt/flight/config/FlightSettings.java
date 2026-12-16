package com.urntt.flight.config;

import org.jspecify.annotations.Nullable;

/**
 * The values the mod reads. Implemented by the mod's own configuration, by the OneConfig integration, and by the
 * constant {@link FlightValues} sets.
 */
public interface FlightSettings {
	/** Which modules are on, wherever the scene rules allow them. */
	ModuleToggles toggles();

	/** The modules' options besides their toggles, such as their speeds. */
	ModuleOptions options();

	/**
	 * Where the modules may be active and what a reset restores, or {@code null} if they may be active everywhere and
	 * nothing is reset: OneConfig has no such rules, because its profiles take their place.
	 */
	@Nullable SceneRules sceneRules();
}
