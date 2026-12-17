package com.urntt.flight.config;

/**
 * Settings that the toggle keys, the scroll wheel, and the reset rules can change: the mod's own settings and the ones
 * registered with OneConfig.
 */
public interface EditableSettings extends FlightSettings {
	/** Changes and saves which modules are on. */
	void setToggles(ModuleToggles toggles);

	/** Changes and saves the modules' options. */
	void setOptions(ModuleOptions options);

	/** Switches one module and saves; turning an exclusive module on turns the other exclusive modules off. */
	default void setEnabled(final Module module, final boolean enabled) {
		this.setToggles(this.toggles().with(module, enabled));
	}
}
