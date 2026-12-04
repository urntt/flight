package com.urntt.flight.config;

/**
 * Settings that the toggle key binding and the reset rules can change: the mod's own settings and the ones
 * registered with OneConfig.
 */
public interface EditableSettings extends FlightSettings {
	/** Changes and saves the main toggle. */
	void setEnabled(boolean enabled);
}
