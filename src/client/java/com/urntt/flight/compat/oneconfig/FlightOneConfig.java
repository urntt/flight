package com.urntt.flight.compat.oneconfig;

import com.urntt.flight.FlightClient;
import com.urntt.flight.config.EditableSettings;
import com.urntt.flight.config.FlightValues;
import com.urntt.flight.config.SceneRules;
import org.jspecify.annotations.Nullable;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle;

/**
 * The settings OneConfig manages in OneConfig mode: the main toggle on the mod's card, off by default. There are no
 * defaults, reset rules, or multiplayer rules; OneConfig's profiles take their place, so once the toggle is on, the
 * player can take off in every game mode in singleplayer and on every server.
 */
public final class FlightOneConfig extends Config implements EditableSettings {
	/**
	 * OneConfig keeps its files in the same config directory as the mod's own {@code flight.json} and watches
	 * them for changes, so its file needs a name of its own.
	 */
	private static final String FILE_NAME = FlightClient.MOD_ID + "-oneconfig.json";

	/** The mod icon, as named in {@code fabric.mod.json}, as a resource path for OneConfig's mod card. */
	private static final String ICON_PATH = "/assets/" + FlightClient.MOD_ID + "/icon.png";

	/** The toggle on the mod's OneConfig card, which is the main toggle. */
	@MasterToggle
	public boolean enabled = FlightValues.ONECONFIG_DEFAULTS.enabled();

	public FlightOneConfig() {
		super(FILE_NAME, ICON_PATH, FlightClient.MOD_ID, Category.UTILITY);
	}

	@Override
	public boolean enabled() {
		return this.enabled;
	}

	@Override
	public void setEnabled(final boolean enabled) {
		this.enabled = enabled;
		this.save();
	}

	/** OneConfig has no scene rules; its profiles take their place. */
	@Override
	public @Nullable SceneRules sceneRules() {
		return FlightValues.ONECONFIG_DEFAULTS.sceneRules();
	}
}
