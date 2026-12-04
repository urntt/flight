package com.urntt.flight.config;

import org.jspecify.annotations.Nullable;

/**
 * The values the mod reads. Implemented by the mod's own configuration, by the OneConfig integration, and by the
 * constant {@link FlightValues} sets.
 */
public interface FlightSettings {
	/** The main toggle: whether the player can take off in every game mode wherever the scene rules allow it. */
	boolean enabled();

	/**
	 * Where the feature may be active and what a reset restores, or {@code null} if it may be active everywhere and
	 * nothing is reset: OneConfig has no such rules, because its profiles take their place.
	 */
	@Nullable SceneRules sceneRules();
}
